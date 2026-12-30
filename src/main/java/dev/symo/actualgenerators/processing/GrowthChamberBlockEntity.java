package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.EnergyTier;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.menu.ChemicalPlantMenu;
import dev.symo.actualgenerators.processing.PlantShape.Part;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.machine.WorkSound;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModMenus;
import dev.symo.actualgenerators.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.BlockPositionSource;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.GameEventListener;
import net.minecraft.world.level.gameevent.PositionSource;
import net.minecraft.world.phys.Vec3;

/**
 * The Growth Chamber: a vessel of Pressure Casing that
 * grows crystals round a seed of their own kind in hot brine ({@code actualgenerators:growing}).
 * It holds as many operations as it has blocks of room: 2, 36 and 126.
 *
 * <p>It wants quiet. A piston moving, an explosion, a falling block landing or a Drilling Rig at
 * work within {@code quietRadius} blocks sets the growth back by a share, at most once in a few
 * seconds, whoever caused it; nothing that went in is ever lost. It hears them the way a sculk
 * sensor does, through the game's own events, which reach it only from the chunk sections round
 * it: it looks at nothing and costs nothing while it is quiet.
 */
public class GrowthChamberBlockEntity extends ShapedPlantBlockEntity
        implements GameEventListener, GameEventListener.Provider<GrowthChamberBlockEntity> {
    private static final String KEY_QUIET_UNTIL = "QuietUntil";

    /** The game time until which another shake changes nothing, and the window says there was one. */
    private long quietUntil;

    public GrowthChamberBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GROWTH_CHAMBER.get(), pos, state,
                () -> ServerConfig.valueOr(ServerConfig.CHAMBER_CAPACITY, 4_000_000L));
    }

    @Override
    public ChemicalRecipe.Kind recipeKind() {
        return ChemicalRecipe.Kind.GROWING;
    }

    @Override
    public int energyPerOperationTick() {
        return EnergyTier.perTick(ServerConfig.CHAMBER_ENERGY_TIER, 4);
    }

    @Override
    public PlantShape shape(int stop) {
        return PlantShape.chamber(stop);
    }

    @Override
    public Block shellCasing() {
        return ModBlocks.PRESSURE_CASING.get();
    }

    @Override
    public Block ownBlock() {
        return ModBlocks.REACTOR_GLASS.get();
    }

    @Override
    protected Block blockOf(Part part) {
        return ownBlock();
    }

    /** The brine goes in and nothing but crystals comes out. */
    @Override
    public boolean acceptsHatch(HatchKind kind, HatchDirection direction) {
        return super.acceptsHatch(kind, direction) && (kind != HatchKind.FLUID || direction == HatchDirection.INPUT);
    }

    // ------------------------------------------------------------------ quiet

    @Override
    public WorkSound workSound() {
        return WorkSound.of(ModSounds.CHAMBER_WORK, 0.4F);
    }

    @Override
    public GrowthChamberBlockEntity getListener() {
        return this;
    }

    @Override
    public PositionSource getListenerSource() {
        return new BlockPositionSource(worldPosition);
    }

    @Override
    public int getListenerRadius() {
        return ServerConfig.valueOr(ServerConfig.CHAMBER_QUIET_RADIUS, 16);
    }

    @Override
    public boolean handleGameEvent(ServerLevel level, Holder<GameEvent> event, GameEvent.Context context, Vec3 from) {
        if (!shakes(event.value(), context)) {
            return false;
        }
        return shake(level.getGameTime(), ServerConfig.valueOr(ServerConfig.CHAMBER_SHAKE_PERCENT, 10));
    }

    /**
     * Sets the growth back by so many per cent of the whole; false when it was shaken a moment ago or nothing was lost. What its
     * redstone holds stands still both ways.
     */
    public boolean shake(long now, int percent) {
        if (!mayRun() || now < quietUntil || !setBack(percent / 100.0)) {
            return false;
        }
        quietUntil = now + ServerConfig.valueOr(ServerConfig.CHAMBER_SHAKE_INTERVAL, 100);
        strike(ModSounds.CHAMBER_CRACK, 0.5F, 1.0F);
        return true;
    }

    private static boolean shakes(GameEvent event, GameEvent.Context context) {
        if (event == GameEvent.EXPLODE.value()) {
            return true;
        }
        if (event == GameEvent.HIT_GROUND.value()) {
            return context.sourceEntity() instanceof FallingBlockEntity;
        }
        BlockState state = context.affectedState();
        // A piston on its way back says so as the moving block it is by then, not as a piston.
        return (event == GameEvent.BLOCK_ACTIVATE.value() || event == GameEvent.BLOCK_DEACTIVATE.value()) && state != null
                && (state.getBlock() instanceof PistonBaseBlock || state.is(Blocks.MOVING_PISTON)
                || state.getBlock() instanceof DrillingRigBlock);
    }

    @Override
    public Note note() {
        return level != null && level.getGameTime() < quietUntil ? Note.SHAKEN : Note.NONE;
    }

    // ------------------------------------------------------------------ persistence and window

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong(KEY_QUIET_UNTIL, quietUntil);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        quietUntil = tag.getLong(KEY_QUIET_UNTIL);
        holdQuietToNow();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        holdQuietToNow();
    }

    /** The quiet it was saved with is no longer than a whole one: the clock may have been set back since, or be another world's. */
    private void holdQuietToNow() {
        if (level != null) {
            quietUntil = Math.min(quietUntil, level.getGameTime() + ServerConfig.valueOr(ServerConfig.CHAMBER_SHAKE_INTERVAL, 100));
        }
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new ChemicalPlantMenu(ModMenus.GROWTH_CHAMBER.get(), containerId, playerInventory, this);
    }
}
