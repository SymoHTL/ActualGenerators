package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.Locale;

/**
 * One Resonance Crusher of the largest size with every upgrade: {@link #BATCH} ores every {@link #TICKS} ticks. Two pads carry it
 * all: one at the west end of its beam brings the ore out of a Depot, one at the east end sends the dust into another.
 *
 * <p>The lever starts it. Until then it fills up with power and ore and waits.
 */
public final class ExtremeCrushers extends ExtremeBuild {
    public static final String CRUSHERS = "extreme_crushers";
    /** Ores it takes at once with every Stack Upgrade, and the ticks an ore it knows takes with every Speed and Overclock Upgrade once they are warm. */
    static final int BATCH = 1_575;
    static final int TICKS = 9;

    private static final int DUST = 1;
    private static final int ORES = 2;

    // ------------------------------------------------------------------ the plan, seen from above: x east, z south; y 1 is the ground

    private static final int STORE_SIZE = 9;
    private static final BlockPos ORE = new BlockPos(1, 2, 5);
    private static final MultiblockRigs.Fork FORK = new MultiblockRigs.Fork(new BlockPos(13, 2, 5), ResonanceCrusherBlockEntity.MAX_STOP);
    private static final BlockPos DUSTS = new BlockPos(FORK.far().getX() + 4, 2, 5);
    private static final BlockPos VAULT = new BlockPos(FORK.corner().getX() - 1, 2, FORK.far().getZ() + 3);
    /** Beside the controller, the lever in front of it. */
    private static final BlockPos STARTS = FORK.controller().west();
    private static final BlockPos LEVER = STARTS.north();
    private static final Vec3i SIZE = new Vec3i(DUSTS.getX() + STORE_SIZE + 1, FORK.far().getY() + 3, VAULT.getZ() + STORE_SIZE + 2);
    /** Past the extreme farm. */
    private static final int FROM_THE_BASE = 100;

    public ExtremeCrushers() {
        super(CRUSHERS, "Extreme Crusher", 0xC98B5A, "Power", "Into the Depot", "Ore");
    }

    public static BlockPos originBeside(BlockPos baseOrigin) {
        return westOf(baseOrigin, FROM_THE_BASE, SIZE);
    }

    @Override
    public Vec3i claim() {
        return SIZE;
    }

    /** North of it, the lever within reach. */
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

    ResonanceCrusherBlockEntity crusher() {
        return FORK.crusher(helper());
    }

    @Override
    void lay(GameTestHelper helper) {
        fork(helper);
        StoreRigs.Store ore = ore();
        ItemStack kind = new ItemStack(Items.IRON_ORE);
        ore.inside().forEach(at -> StoreRigs.crate(helper, at, kind, 1));
        crates(helper, ore);
        ShowroomStations.send(ultimate("Ore out", ore.floor(), Direction.EAST), ORES, TransferKind.ITEM);
        StoreRigs.Store dust = dust();
        crates(helper, dust);
        ShowroomStations.take(ultimate("Dust in", dust.crown(), Direction.UP), DUST, TransferKind.ITEM, 0);
        power(helper, DARMSTADTIUM);
        fedByACreativeSource(helper, FORK.controller().offset(4, 0, -1));
        lever(helper, LEVER, Direction.SOUTH, false);
        signs(helper);
        lights(helper);
    }

    private void fork(GameTestHelper helper) {
        FORK.build(helper, MachineTier.NETHERITE);
        helper.setBlock(STARTS, ModBlocks.REDSTONE_HATCH.get());
        ResonanceCrusherBlockEntity crusher = crusher();
        for (UpgradeType type : UpgradeType.values()) {
            ShowroomStations.upgrade(helper, FORK.controller(), type, crusher.upgradeInventory().getSlotLimit(type.ordinal()));
        }
        crusher.setRedstoneMode(RedstoneMode.WITH_SIGNAL);
        ShowroomStations.take(ultimate("Ore in", FORK.itemIn(), Direction.WEST), ORES, TransferKind.ITEM, 0);
        ShowroomStations.send(ultimate("Dust out", FORK.itemOut(), Direction.EAST), DUST, TransferKind.ITEM);
        ShowroomStations.take(pad("Crusher", FORK.power(), Direction.SOUTH), POWER, TransferKind.ENERGY, 0);
    }

    private static void signs(GameTestHelper helper) {
        // Read by one who stands north of them.
        int north = 8;
        ShowroomStations.sign(helper, FORK.controller().offset(-4, 0, -1), north, "Extreme crusher:", "pull the lever", "to start it,", "again to stop");
        ShowroomStations.sign(helper, FORK.controller().offset(2, 0, -1), north, "Largest size,", "all upgrades,",
                String.format(Locale.ROOT, "%,d ores", BATCH), "in " + TICKS + " ticks");
        ShowroomStations.sign(helper, ORE.offset(STORE_SIZE / 2 + 1, 0, -1), north, "Depot:", "iron ore for", "the crusher", "");
        ShowroomStations.sign(helper, DUSTS.offset(STORE_SIZE / 2 + 1, 0, -1), north, "Depot:", "the dust it", "makes of it", "");
    }

    private void lights(GameTestHelper helper) {
        lightRoof(helper, ore());
        lightRoof(helper, dust());
        lightRoof(helper, vault());
        // On the tip of each prong.
        for (int x : new int[] {FORK.corner().getX(), FORK.far().getX()}) {
            helper.setBlock(new BlockPos(x, FORK.far().getY() + 1, FORK.corner().getZ() + 1), Blocks.SEA_LANTERN);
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
        ResonanceCrusherBlockEntity crusher = crusher();
        watch.stands("the Resonance Crusher", crusher, now);
        long power = crusher.energyStorage().stored();
        int ores = crusher.inputItems().count();
        watch.see("the Crusher full of power, with ore, waiting for the lever",
                crusher.halt() == Halt.REDSTONE && ores >= BATCH && power >= crusher.energyStorage().capacity(), now,
                crusher.halt() + " with " + ores + " ores and " + power + " FE");
    }
}
