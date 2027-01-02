package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.Movers;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A wall of Resonance Crushers, each with every upgrade and an Ultimate Tier Upgrade: one operation a tick. A crusher has no
 * size, so the wall is what makes it extreme. One pad on the back of each brings power and ore and pushes the dust out; the ore
 * comes out of one Depot through one pad, a channel for every column, for a column takes nearly all a channel carries.
 *
 * <p>The lever starts them. Until then they fill up with power and ore and wait.
 */
public final class ExtremeCrushers extends ExtremeBuild {
    public static final String CRUSHERS = "extreme_crushers";
    static final int COLUMNS = 12;
    static final int ROWS = 9;
    /** Ore one of them takes a tick. */
    static final int ORE_EACH = 54;

    private static final int DUST = 1;
    private static final int LEVER_CHANNEL = 2;
    private static final int FIRST_COLUMN = 3;

    // ------------------------------------------------------------------ the plan, seen from above: x east, z south; y 1 is the ground

    private static final int STORE_SIZE = 9;
    private static final BlockPos ORE = new BlockPos(1, 2, 5);
    private static final BlockPos WALL = new BlockPos(13, 2, 5);
    private static final BlockPos DUSTS = new BlockPos(WALL.getX() + COLUMNS + 3, 2, 5);
    private static final BlockPos VAULT = new BlockPos(WALL.getX() + 1, 2, WALL.getZ() + 5);
    private static final BlockPos LEVER = WALL.offset(-1, 0, -1);
    private static final Vec3i SIZE = new Vec3i(DUSTS.getX() + STORE_SIZE + 1, 13, VAULT.getZ() + STORE_SIZE + 2);
    /** Past the extreme farm. */
    private static final int FROM_THE_BASE = 100;

    private final List<BlockPos> crushers = new ArrayList<>();

    public ExtremeCrushers() {
        super(CRUSHERS, "Extreme Crushers", 0xC98B5A, channels());
    }

    private static String[] channels() {
        List<String> names = new ArrayList<>(List.of("Power", "Into the Depot", "Lever"));
        for (int column = 1; column <= COLUMNS; column++) {
            names.add("Ore, column " + column);
        }
        return names.toArray(String[]::new);
    }

    public static BlockPos originBeside(BlockPos baseOrigin) {
        return westOf(baseOrigin, FROM_THE_BASE, SIZE);
    }

    @Override
    public Vec3i claim() {
        return SIZE;
    }

    /** North of the lever, within its reach, the wall to the left. */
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
        return StoreRigs.vault(helper(), VAULT, STORE_SIZE);
    }

    StoreRigs.Store ore() {
        return StoreRigs.depot(helper(), ORE, STORE_SIZE);
    }

    StoreRigs.Store dust() {
        return StoreRigs.depot(helper(), DUSTS, STORE_SIZE);
    }

    List<ResonanceCrusherBlockEntity> crushers() {
        return crushers.stream().map(at -> EnergyBalanceTests.at(helper(), at, ResonanceCrusherBlockEntity.class)).toList();
    }

    @Override
    void lay(GameTestHelper helper) {
        for (int column = 0; column < COLUMNS; column++) {
            for (int row = 0; row < ROWS; row++) {
                crusher(helper, WALL.offset(column, row, 0), column);
            }
        }
        StoreRigs.Store ore = ore();
        ItemStack kind = new ItemStack(Items.IRON_ORE);
        ore.inside().forEach(at -> StoreRigs.crate(helper, at, kind, 1));
        crates(helper, ore);
        PadFace out = ultimate("Ore out", ore.floor(), Direction.EAST);
        for (int column = 0; column < COLUMNS; column++) {
            ShowroomStations.send(out, FIRST_COLUMN + column, TransferKind.ITEM);
            out.link(FIRST_COLUMN + column, TransferKind.ITEM).setDistribution(PadAction.OUT, Distribution.EVEN_SPLIT);
        }
        StoreRigs.Store dust = dust();
        crates(helper, dust);
        ShowroomStations.take(pad("Dust in", dust.crown(), Direction.UP), DUST, TransferKind.ITEM, 0);
        power(helper, DARMSTADTIUM);
        fedByACreativeSource(helper, LEVER.east(3));

        PadFace starts = pad("Lever", WALL, Direction.WEST);
        ShowroomStations.send(starts, LEVER_CHANNEL, TransferKind.REDSTONE);
        lever(helper, LEVER, Direction.SOUTH, false);
        signs(helper);
        lights(helper);
    }

    private void crusher(GameTestHelper helper, BlockPos at, int column) {
        helper.setBlock(at, ModBlocks.RESONANCE_CRUSHER.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        ResonanceCrusherBlockEntity crusher = EnergyBalanceTests.at(helper, at, ResonanceCrusherBlockEntity.class);
        crusher.tierSlot().setStackInSlot(0, new ItemStack(ModItems.ULTIMATE_TIER_UPGRADE.get()));
        for (UpgradeType type : UpgradeType.values()) {
            ShowroomStations.upgrade(helper, at, type, crusher.upgradeInventory().getSlotLimit(type.ordinal()));
        }
        crusher.setRedstoneMode(RedstoneMode.WITH_SIGNAL);
        // As a Crusher comes, ore goes in at its top and dust comes out below: into the next one of the column, which has no use for it.
        crusher.sideConfig().set(TransferKind.ITEM, RelativeSide.TOP, IoMode.DISABLED);
        crusher.sideConfig().set(TransferKind.ITEM, RelativeSide.BOTTOM, IoMode.DISABLED);
        crusher.sideConfig().set(TransferKind.ITEM, RelativeSide.BACK, IoMode.BOTH);
        crusher.sideConfig().set(TransferKind.ENERGY, RelativeSide.BACK, IoMode.INPUT);
        crusher.sideConfig().setAuto(TransferKind.ITEM, true, true);
        crusher.invalidateCapabilitiesOnSideChange();
        PadFace pad = pad("Crusher " + (crushers.size() + 1), at, Direction.SOUTH);
        ShowroomStations.take(pad, POWER, TransferKind.ENERGY, 0);
        ShowroomStations.take(pad, FIRST_COLUMN + column, TransferKind.ITEM, 0);
        ShowroomStations.door(pad, DUST, TransferKind.ITEM);
        ShowroomStations.take(pad, LEVER_CHANNEL, TransferKind.REDSTONE, 0);
        crushers.add(at);
    }

    private static void signs(GameTestHelper helper) {
        // Read by one who stands north of them.
        int north = 8;
        ShowroomStations.sign(helper, LEVER.west(), north, "Extreme crushers:", "pull the lever", "to start them,", "again to stop");
        ShowroomStations.sign(helper, LEVER.east(), north, COLUMNS * ROWS + " Crushers,", "all upgrades,",
                String.format(Locale.ROOT, "%,d ore", COLUMNS * ROWS * ORE_EACH), "a tick");
        ShowroomStations.sign(helper, ORE.offset(STORE_SIZE / 2 + 1, 0, -1), north, "Depot:", "iron ore for", "the Crushers", "");
        ShowroomStations.sign(helper, DUSTS.offset(STORE_SIZE / 2 + 1, 0, -1), north, "Depot:", "the dust they", "make of it", "");
    }

    private void lights(GameTestHelper helper) {
        lightRoof(helper, ore());
        lightRoof(helper, dust());
        lightRoof(helper, vault());
        for (int column = 0; column < COLUMNS; column += COLUMNS - 1) {
            helper.setBlock(WALL.offset(column, ROWS, 0), Blocks.SEA_LANTERN);
        }
        lightGround(helper, at -> true);
    }

    @Override
    public boolean finishes() {
        return true;
    }

    /** As much ore as the Depot holds: its Crates hold more together than each alone, and that they stand together they find out first. */
    @Override
    public void finish() {
        ItemStack kind = new ItemStack(Items.IRON_ORE);
        while (ore().depot().stock().insert(kind, Integer.MAX_VALUE, false) > 0) {
            // A long's worth goes in by ints.
        }
    }

    @Override
    void look(GameTestHelper helper, long now) {
        watch.stands("the ore's Depot", ore().depot(), now);
        watch.stands("the dust's Depot", dust().depot(), now);
        List<String> waiting = crushers().stream().filter(crusher -> crusher.halt() != Halt.REDSTONE || Movers.isEmpty(crusher.inputHandler())
                        || crusher.energyStorage().stored() < crusher.energyStorage().capacity())
                .map(crusher -> crusher.getBlockPos().subtract(helper.absolutePos(BlockPos.ZERO)).toShortString() + " " + crusher.halt()).toList();
        watch.see("every Crusher full of power, with ore, waiting for the lever", !crushers.isEmpty() && waiting.isEmpty(), now,
                waiting.size() + " are not: " + waiting.stream().limit(5).toList());
    }

    @Override
    void clear() {
        super.clear();
        crushers.clear();
    }
}
