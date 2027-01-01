package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * One of our machines at the most it can do, set up as well as a player can, in the showroom and timed by
 * {@link ExtremesBenchmark}. Each has a network, a Flux Vault, an Energy Injector and one lever of its own.
 */
abstract class ExtremeBuild extends BenchStations.Station {
    /** The channel the vault's power is on; what the others carry is each build's own. */
    static final int POWER = 0;
    /** What the crystals in a vault are of, counted from Lead: Silver, and the last there is. */
    static final int SILVER = 2;
    static final int DARMSTADTIUM = 4;
    /** Nobody is told: what is laid first knows nothing yet of what belongs beside it. */
    static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int RANGE = 3;
    /** Light falls by one a block, so that lamps this far apart leave no spot dark. */
    private static final int LAMPS_APART = 7;

    final ShowroomStations.Watch watch = new ShowroomStations.Watch();
    private final Map<PadFace, String> pads = new LinkedHashMap<>();
    private final String title;
    private final int colour;
    private final List<String> channels;
    private @Nullable UUID network;

    /** {@code title} is what its network is called; the channels are named from the first on, "Power" among them. */
    ExtremeBuild(String name, String title, int colour, String... channels) {
        super(name, "running");
        this.title = title;
        this.colour = colour;
        this.channels = List.of(channels);
    }

    // ------------------------------------------------------------------ what each says of itself

    abstract void lay(GameTestHelper helper);

    abstract BlockPos lever();

    abstract StoreRigs.Store vault();

    /** What has to be seen of it beside what every one of them has to show; the lever is as it was laid. */
    abstract void look(GameTestHelper helper, long now);

    // ------------------------------------------------------------------ the build

    @Override
    final void raise(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        watch.start(level.getGameTime());
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        UUID made = manager.create(title, level.dimension());
        network = made;
        manager.setColour(made, colour);
        for (int channel = 0; channel < channels.size(); channel++) {
            manager.setChannelName(made, channel, channels.get(channel));
        }
        lay(helper);
        pads.forEach((pad, label) -> manager.relabel(pad, label, true, null));
        manager.wake(made);
    }

    final PadFace pad(String label, BlockPos on, Direction side) {
        PadFace pad = ShowroomStations.pad(helper(), on.relative(side), side.getOpposite(), network);
        pads.put(pad, label);
        return pad;
    }

    /** A pad that has to carry what a whole store gives. */
    final PadFace ultimate(String label, BlockPos on, Direction side) {
        PadFace pad = pad(label, on, side);
        pad.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, new ItemStack(ModItems.ULTIMATE_TIER_UPGRADE.get()));
        return pad;
    }

    static void quietly(GameTestHelper helper, BlockPos at, BlockState state) {
        helper.getLevel().setBlock(helper.absolutePos(at), state, QUIET);
    }

    static void quietly(GameTestHelper helper, int x, int y, int z, BlockState state) {
        quietly(helper, new BlockPos(x, y, z), state);
    }

    /** The vault, full, its pad on the power's channel, and the injector south of it that pays for what the network moves. */
    final void power(GameTestHelper helper, int crystals) {
        StoreRigs.Store vault = vault();
        ShowroomMiner.fullRacks(helper, vault, crystals);
        ShowroomStores.fill(helper, vault, HatchSignal.ENERGY);
        vault.lay(HatchKind.ENERGY);
        ShowroomStations.send(ultimate("Vault out", vault.floor(), Direction.EAST), POWER, TransferKind.ENERGY);
        BlockPos at = vault.corner().offset(vault.size() / 2, 0, vault.size());
        helper.setBlock(at.north(), ModBlocks.hatch(HatchKind.ENERGY, HatchDirection.OUTPUT, MachineTier.NONE).get());
        vault.hatch(at.north()).setAuto(true);
        EnergyInjectorBlockEntity injector = ShowroomStations.machine(helper, at, ModBlocks.ENERGY_INJECTOR.get(), EnergyInjectorBlockEntity.class);
        injector.linkUpgrades().setStackInSlot(EnergyInjectorBlockEntity.SLOT_RANGE, new ItemStack(ModItems.LINK_RANGE_UPGRADE.get(), RANGE));
        if (LogicPadTests.manager(helper).joinInjector(injector, network) == null) {
            throw new GameTestAssertException("the rig: the injector could not join the network " + title);
        }
    }

    /** A Depot of Crates as the class that lays it has filled them, for one that has: every spot left open gets an empty one. */
    static void crates(GameTestHelper helper, StoreRigs.Store depot) {
        for (BlockPos at : depot.inside()) {
            if (!helper.getBlockState(at).is(ModBlocks.CRATE.get())) {
                helper.setBlock(at, ModBlocks.CRATE.get());
            }
        }
        ShowroomStores.fill(helper, depot, HatchSignal.ITEMS);
        depot.lay(HatchKind.ITEM);
    }

    /** The lever, on the ground beside the pad that hears it, as one finds it: pulled or not. */
    static void lever(GameTestHelper helper, BlockPos at, Direction towards, boolean pulled) {
        helper.setBlock(at.below(), Blocks.CHISELED_STONE_BRICKS);
        helper.setBlock(at, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR)
                .setValue(LeverBlock.FACING, towards).setValue(LeverBlock.POWERED, pulled));
    }

    /** A lamp on each corner of a store's roof. */
    static void lightRoof(GameTestHelper helper, StoreRigs.Store store) {
        int far = store.size() - 1;
        for (BlockPos corner : List.of(BlockPos.ZERO, new BlockPos(far, 0, 0), new BlockPos(0, 0, far), new BlockPos(far, 0, far))) {
            helper.setBlock(store.corner().offset(corner).above(store.size()), Blocks.SEA_LANTERN);
        }
    }

    /** A lantern on the ground at every few blocks where nothing stands and one may: what is laid before is not in their way. */
    final void lightGround(GameTestHelper helper, Predicate<BlockPos> may) {
        for (int x = LAMPS_APART / 2; x < claim().getX(); x += LAMPS_APART) {
            for (int z = LAMPS_APART / 2; z < claim().getZ(); z += LAMPS_APART) {
                BlockPos at = new BlockPos(x, 2, z);
                if (helper.getBlockState(at).isAir() && may.test(at)) {
                    helper.setBlock(at, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
                }
            }
        }
    }

    // ------------------------------------------------------------------ what it shows

    @Override
    String report() {
        return watch.report();
    }

    @Override
    final @Nullable String fault() {
        GameTestHelper helper = helper();
        long now = helper.getLevel().getGameTime();
        watch.see("every pad in reach", !pads.isEmpty() && pads.keySet().stream().allMatch(PadFace::inReach), now,
                ShowroomStations.outOfReach(helper, List.copyOf(pads.keySet())));
        List<String> shut = new ArrayList<>();
        pads.forEach((pad, label) -> {
            String nothing = ShowroomMods.nothingBehind(pad);
            if (nothing != null) {
                shut.add(label + ": " + nothing);
            }
        });
        watch.see("a block behind every pad that takes and gives what the pad moves", shut.isEmpty(), now,
                shut.size() + ": " + String.join(", ", shut.subList(0, Math.min(shut.size(), 5))));
        watch.stands("the Flux Vault", vault().vault(), now);
        look(helper, now);
        BlockPos spot = darkSpot(helper);
        watch.see("light on every spot", spot == null, now, spot == null ? "" : "none at " + spot.toShortString());
        return watch.missing(now);
    }

    /** A spot a monster could appear on, or null. */
    final @Nullable BlockPos darkSpot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (BlockPos at : BlockPos.betweenClosed(0, 2, 0, claim().getX() - 1, claim().getY(), claim().getZ() - 1)) {
            BlockPos below = at.below();
            if (helper.getBlockState(at).isAir() && helper.getBlockState(below).isSolidRender(level, helper.absolutePos(below))
                    && level.getBrightness(LightLayer.BLOCK, helper.absolutePos(at)) == 0) {
                return at.immutable();
            }
        }
        return null;
    }

    final AABB room() {
        return AABB.encapsulatingFullBlocks(helper().absolutePos(BlockPos.ZERO), helper().absolutePos(new BlockPos(claim())));
    }

    /** What lives or lies in it goes with it, whoever is there to look at it stays. */
    @Override
    void clear() {
        GameTestHelper helper = helper();
        helper.getLevel().getEntitiesOfClass(Entity.class, room(), one -> !(one instanceof Player)).forEach(Entity::discard);
        pads.clear();
        UUID gone = network;
        network = null;
        if (gone != null) {
            LogicPadTests.manager(helper).delete(gone, LogicPadTests.testPlayer(helper, "showroom", 2));
        }
    }

    /** The corner of a build that ends so many blocks west of the base and no nearer: they stand in a row, each in its own sight. */
    static BlockPos westOf(BlockPos baseOrigin, int blocks, Vec3i size) {
        return baseOrigin.offset(-(size.getX() + blocks), 0, 0);
    }
}
