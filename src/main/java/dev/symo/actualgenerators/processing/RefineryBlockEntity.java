package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.EnergyTier;
import dev.symo.actualgenerators.menu.ChemicalPlantMenu;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Refinery (Symo's call 1 A): a column {@code 2N+1} square and {@code 2N+5} tall, casing in
 * its two bottom and two top courses and casing and Distillation Tray courses in turn between
 * them, a tray course first above the casing. Stop 1 has two tray courses, stop 3 four; the lot
 * is the interior, 5, 63 and 225. Splits: sugar to ethanol, ethanol to ethylene, brine to
 * sludge, salt and lithium, water to salt ({@code actualgenerators:refining}).
 */
public class RefineryBlockEntity extends ChemicalPlantBlockEntity {

    public RefineryBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.REFINERY.get(), pos, state,
                () -> ServerConfig.valueOr(ServerConfig.REFINERY_CAPACITY, 1_600_000L));
    }

    @Override
    public ChemicalRecipe.Kind recipeKind() {
        return ChemicalRecipe.Kind.REFINING;
    }

    @Override
    public int energyPerOperationTick() {
        return EnergyTier.perTick(ServerConfig.REFINERY_ENERGY_TIER, 3);
    }

    public static int side(int stop) {
        return 2 * stop + 1;
    }

    public static int tall(int stop) {
        return 2 * stop + 5;
    }

    @Override
    public int sideAt(int stop) {
        return side(stop);
    }

    @Override
    public int tallAt(int stop) {
        return tall(stop);
    }

    @Override
    public Block ownBlock() {
        return ModBlocks.DISTILLATION_TRAY.get();
    }

    /** Whether a course of the wall, counted up from the bottom one, is trays: every even one between the casing pairs. */
    public static boolean trayCourse(int fromBottom, int tall) {
        return fromBottom > 1 && fromBottom < tall - 2 && fromBottom % 2 == 0;
    }

    /** Casing in the bottom two and the top two courses and every other one between, trays in the rest, air inside. */
    @Override
    public Requirement requirementAt(BlockPos min, BlockPos max, BlockPos pos) {
        if (!Structure.onSurface(min, max, pos)) {
            return Requirement.INTERIOR;
        }
        return trayCourse(pos.getY() - min.getY(), max.getY() - min.getY() + 1) ? Requirement.SPECIAL : Requirement.SHELL;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.actualgenerators.refinery");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new ChemicalPlantMenu(ModMenus.REFINERY.get(), containerId, playerInventory, this);
    }
}
