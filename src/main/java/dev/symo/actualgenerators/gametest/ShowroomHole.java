package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.hole.BlackHoles;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity;
import dev.symo.actualgenerators.processing.ParticleColliderBlockEntity;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The largest Particle Collider, ready to make a black hole: its slider at the far right, both blocks for several goes in its hatch, and
 * the power of a Flux Vault that stays full. One lever starts it. In a chest beside that lies what one needs to catch the hole and to feed it.
 *
 * <p>The hole eats the front of the ring and the ground under it. Where a visitor stands nothing is eaten and nobody is pulled: the lever, the
 * chest and the vault are further away than a hole reaches, and so is every other site. A button beside them lays it all anew
 * ({@link dev.symo.actualgenerators.bench.Showroom#again}), the eaten ground as well, whatever has become of the hole.
 */
public final class ShowroomHole extends ExtremeBuild {
    /** What {@code /showroom go} calls it. */
    public static final String PLACE = "black_hole";
    /** What the button says to the game. */
    public static final String AGAIN = "showroom rebuild";
    private static final int LEVER_CHANNEL = 1;
    private static final int STOP = ChemicalPlantBlockEntity.MAX_STOP;
    /** Black holes that the blocks in the hatch are for, and the spare ones in the chest. */
    static final int GOES = 4;

    // ------------------------------------------------------------------ the plan, seen from above: x east, z south; y 1 is the ground

    private static final int SIDE = MultiblockRigs.plantSide(ChemicalRecipe.Kind.COLLIDING, STOP);
    private static final BlockPos RING = new BlockPos(1, 2, 30);
    private static final BlockPos CONTROLLER = MultiblockRigs.plantController(RING, ChemicalRecipe.Kind.COLLIDING, STOP);
    private static final MultiblockRigs.PlantHatches DOORS = MultiblockRigs.PlantHatches.of(RING, ChemicalRecipe.Kind.COLLIDING, STOP);
    /** Beside the energy hatch, over the one the blocks come out of. */
    private static final BlockPos SIGNAL = DOORS.power().offset(2, 0, 0);
    /** The hatch both blocks go into. */
    static final BlockPos BLOCKS_IN = DOORS.itemIn();
    /** Where the particles meet and the hole opens: in the detector, behind the controller and above it. */
    static final BlockPos MIDDLE = CONTROLLER.offset(0, 1, 1);

    /** A hole pulls within 24 blocks: whoever stays on this side of the line stands still. */
    private static final int LINE = 6;
    private static final int ROW = LINE - 2;
    private static final BlockPos LEVER_PAD_ON = new BlockPos(MIDDLE.getX(), 2, ROW + 1);
    private static final BlockPos LEVER = new BlockPos(MIDDLE.getX() + 1, 2, ROW);
    private static final BlockPos CHEST = new BlockPos(MIDDLE.getX() - 5, 2, ROW);
    private static final BlockPos BUTTON_ON = new BlockPos(MIDDLE.getX() + 5, 2, ROW);
    private static final int VAULT_SIZE = 5;
    private static final BlockPos VAULT = new BlockPos(26, 2, 9);

    private static final Vec3i SIZE = new Vec3i(SIDE + 2, 17, RING.getZ() + SIDE + 1);
    /** From the corner of the base to that of this one: south of the extreme builds, west of the generators. */
    private static final Vec3i FROM_THE_BASE = new Vec3i(-136, 0, 52);
    /** How many blocks round a lantern need no other. */
    private static final int LIGHTS_UP = 12;
    /** Soil under the grass, as the showroom lays it, and the rest is stone. */
    private static final int SOIL = 4;
    /** How far round the middle the ground is looked after: a hole eats eleven blocks far. */
    static final int ROUND = 13;

    public ShowroomHole() {
        super("showroom_" + PLACE, "Black Hole", 0x9B6BFF, "Power", "Lever");
    }

    public static BlockPos originBeside(BlockPos baseOrigin) {
        return baseOrigin.offset(FROM_THE_BASE);
    }

    /** The corner of the one a visitor stands in front of at the viewpoint. */
    public BlockPos originFrom(BlockPos viewpoint) {
        return viewpoint.subtract(viewpoint());
    }

    @Override
    public Vec3i claim() {
        return SIZE;
    }

    /** North of everything, the lever within reach and the ring behind it. */
    @Override
    public BlockPos viewpoint() {
        return LEVER.north(3);
    }

    @Override
    public float viewPitch() {
        return 0;
    }

    @Override
    BlockPos lever() {
        return LEVER;
    }

    @Override
    StoreRigs.Store vault() {
        return StoreRigs.vault(helper(), VAULT, VAULT_SIZE);
    }

    ParticleColliderBlockEntity ring() {
        return NewMachineTests.ring(helper(), CONTROLLER);
    }

    // ------------------------------------------------------------------ the build

    @Override
    void lay(GameTestHelper helper) {
        sweep(helper);
        ChemicalRecipe recipe = recipe(helper);
        ring(helper, recipe);
        power(helper, DARMSTADTIUM);
        fedByACreativeSource(helper, VAULT.offset(VAULT_SIZE / 2, 0, -1));
        helper.setBlock(LEVER_PAD_ON, Blocks.CHISELED_STONE_BRICKS);
        ShowroomStations.send(pad("Lever", LEVER_PAD_ON, Direction.NORTH), LEVER_CHANNEL, TransferKind.REDSTONE);
        lever(helper, LEVER, Direction.SOUTH, false);
        chest(helper, recipe);
        button(helper);
        for (int x = 0; x < SIZE.getX(); x++) {
            quietly(helper, x, 1, LINE, Blocks.RED_CONCRETE.defaultBlockState());
        }
        signs(helper, recipe);
        lightRoof(helper, vault());
        lightRing(helper);
        lightGround(helper, at -> true);
    }

    /** A lantern on the ring's magnets every few blocks: those on the ground do not shine up there. */
    private static void lightRing(GameTestHelper helper) {
        List<BlockPos> lit = new ArrayList<>();
        int roof = MIDDLE.getY() + 2;
        for (BlockPos at : BlockPos.betweenClosed(RING.getX(), roof, RING.getZ(), RING.getX() + SIDE - 1, roof, RING.getZ() + SIDE - 1)) {
            if (!helper.getBlockState(at.below()).isAir() && lit.stream().allMatch(lamp -> lamp.distManhattan(at) > LIGHTS_UP)) {
                lit.add(at.immutable());
                helper.setBlock(at, Blocks.LANTERN);
            }
        }
    }

    private void ring(GameTestHelper helper, ChemicalRecipe recipe) {
        NewMachineTests.build(helper, RING, ChemicalRecipe.Kind.COLLIDING, STOP, false);
        // It lets the ring work for as long as the pad on it has the lever's signal.
        helper.setBlock(SIGNAL, ModBlocks.REDSTONE_HATCH.get());
        MultiblockRigs.collideAt(helper, CONTROLLER, recipe.beam());
        ring().setRedstoneMode(RedstoneMode.WITH_SIGNAL);
        IItemHandler hatch = EnergyBalanceTests.at(helper, BLOCKS_IN, HatchBlockEntity.class).items();
        for (SizedIngredient ingredient : recipe.ingredients()) {
            for (int left = ingredient.count() * GOES; left > 0; left--) {
                insert(hatch, new ItemStack(item(ingredient)));
            }
        }
        ShowroomStations.take(pad("Power in", DOORS.power(), Direction.NORTH), POWER, TransferKind.ENERGY, 0);
        ShowroomStations.take(pad("Starts it", SIGNAL, Direction.NORTH), LEVER_CHANNEL, TransferKind.REDSTONE, 0);
    }

    private static void insert(IItemHandler into, ItemStack stack) {
        ItemStack rest = stack;
        for (int slot = 0; slot < into.getSlots() && !rest.isEmpty(); slot++) {
            rest = into.insertItem(slot, rest, false);
        }
        if (!rest.isEmpty()) {
            throw new GameTestAssertException("the rig: no room for " + rest);
        }
    }

    private static Item item(SizedIngredient ingredient) {
        return ingredient.getItems()[0].getItem();
    }

    /** The recipe that makes one: what it takes, how long and at what speed stands there and nowhere else. */
    static ChemicalRecipe recipe(GameTestHelper helper) {
        return helper.getLevel().getRecipeManager().getAllRecipesFor(ChemicalRecipe.Kind.COLLIDING.type()).stream().map(holder -> holder.value())
                .filter(one -> one.outcome() == ChemicalRecipe.Outcome.BLACK_HOLE).findFirst()
                .orElseThrow(() -> new GameTestAssertException("no recipe makes a black hole"));
    }

    private static void chest(GameTestHelper helper, ChemicalRecipe recipe) {
        IItemHandler chest = ShowroomStations.chest(helper, CHEST);
        insert(chest, new ItemStack(ModItems.CONTAINMENT_CELL.get(), GOES));
        insert(chest, new ItemStack(ModItems.SLINGSHOT.get()));
        insert(chest, new ItemStack(ModItems.COMPOUND_PEBBLE.get(), 64));
        insert(chest, new ItemStack(Items.FLINT, 64));
        recipe.ingredients().forEach(ingredient -> insert(chest, new ItemStack(item(ingredient), ingredient.count() * 2 * GOES)));
    }

    /** What lays it all anew, this block too: the showroom's own command, so that it can be typed as well. */
    private static void button(GameTestHelper helper) {
        helper.setBlock(BUTTON_ON, Blocks.COMMAND_BLOCK.defaultBlockState());
        if (helper.getBlockEntity(BUTTON_ON) instanceof CommandBlockEntity command) {
            command.getCommandBlock().setCommand(AGAIN);
            command.getCommandBlock().setTrackOutput(false);
        }
        helper.setBlock(BUTTON_ON.north(), Blocks.STONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.WALL)
                .setValue(ButtonBlock.FACING, Direction.NORTH));
    }

    private static void signs(GameTestHelper helper, ChemicalRecipe recipe) {
        int north = 8;
        ShowroomStations.sign(helper, LEVER.east(), north, "Black hole:", "pull the lever,", "wait " + recipe.ticks() / 1_200 + " minutes", "and stay here");
        ShowroomStations.sign(helper, LEVER.east(2), north, "Stay in front", "of the red line:", "the black hole", "pulls you in");
        ShowroomStations.sign(helper, CHEST.east(2), north, "To catch it:", "go closer, look", "at it and use", "the Cell");
        ShowroomStations.sign(helper, CHEST.west(), north, "To feed it:", "Slingshot and", "pebbles. More", "blocks are here");
        ShowroomStations.sign(helper, BUTTON_ON.east(), north, "Once more:", "push the button", "and everything", "stands again");
    }

    // ------------------------------------------------------------------ the ground

    /**
     * The room as it was before anything stood in it: no block over the ground, no hole, nothing that lies about, and the ground whole. What lies
     * about goes last: a cell, whose foot is as deep as the grass, lets its hole out when it comes down.
     */
    private void sweep(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LinkNetworkManager networks = LogicPadTests.manager(helper);
        UUID last = level.getBlockEntity(helper.absolutePos(injector())) instanceof EnergyInjectorBlockEntity injector ? injector.networkId() : null;
        for (int y = SIZE.getY(); y >= 2; y--) {
            for (int x = 0; x < SIZE.getX(); x++) {
                for (int z = 0; z < SIZE.getZ(); z++) {
                    BlockPos at = helper.absolutePos(new BlockPos(x, y, z));
                    if (!level.getBlockState(at).isAir()) {
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
        }
        if (last != null) {
            networks.delete(last, LogicPadTests.testPlayer(helper, "showroom", 2));
        }
        for (BlockPos at : BlockPos.betweenClosed(0, 1, 0, SIZE.getX() - 1, 1, SIZE.getZ() - 1)) {
            ground(level, helper.absolutePos(at), 1);
        }
        for (BlockPos at : BlockPos.betweenClosed(MIDDLE.offset(-ROUND, -ROUND, -ROUND), MIDDLE.offset(ROUND, -MIDDLE.getY(), ROUND))) {
            BlockPos pos = helper.absolutePos(at);
            if (at.distSqr(MIDDLE) <= ROUND * ROUND && !level.isOutsideBuildHeight(pos)) {
                ground(level, pos, at.getY());
            }
        }
        level.getEntitiesOfClass(Entity.class, room(), one -> !(one instanceof Player)).forEach(Entity::discard);
    }

    private static void ground(ServerLevel level, BlockPos pos, int y) {
        BlockState there = level.getBlockState(pos);
        boolean whole = there.getFluidState().isEmpty() && there.isCollisionShapeFullBlock(level, pos);
        Block meant = y == 1 ? Blocks.GRASS_BLOCK : y >= 1 - SOIL ? Blocks.DIRT : Blocks.STONE;
        if (y == 1 ? !there.is(meant) : !whole) {
            level.setBlock(pos, meant.defaultBlockState(), QUIET);
        }
    }

    /** South of the vault, as {@link #power} sets it. */
    private static BlockPos injector() {
        return VAULT.offset(VAULT_SIZE / 2, 0, VAULT_SIZE);
    }

    @Override
    void clear() {
        sweep(helper());
        super.clear();
    }

    // ------------------------------------------------------------------ what it shows

    @Override
    void look(GameTestHelper helper, long now) {
        ParticleColliderBlockEntity ring = ring();
        watch.stands("the Particle Collider", ring, now);
        long power = ring.energyStorage().stored();
        watch.see("the Collider full of power, both blocks in it, waiting for the lever",
                ring.halt() == Halt.REDSTONE && power >= ring.energyStorage().capacity(), now, ring.halt() + " with " + power + " FE");
        watch.see("the slider at the far right", ring.foretold() == ParticleColliderBlockEntity.Foretold.BLACK_HOLE, now, "it foretells " + ring.foretold());
        watch.see("no black hole yet", BlackHoles.in(helper.getLevel()).stream().noneMatch(hole ->
                hole.middle().distanceTo(helper.absolutePos(MIDDLE).getCenter()) < ROUND), now);
    }
}
