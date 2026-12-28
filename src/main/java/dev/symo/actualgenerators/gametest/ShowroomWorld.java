package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.world.ArcPylonBlockEntity;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import dev.symo.actualgenerators.world.HarvesterBlockEntity;
import dev.symo.actualgenerators.world.WorkArea;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The showroom's station for the machines that work an area, west of the base and on its network:
 * a Block Shifter in front of a cobblestone generator, whose stone feeds the Annihilation
 * Furnace; a Harvester in the middle of a field, water under it; and an Arc Pylon in a dark room
 * with a zombie spawner, its area as wide as the room by an Iron Tier Upgrade. What the last two
 * bring in goes into the base's product chest. The fourth, the Pump, stands among the plants and
 * gives the Refinery its water ({@link ShowroomPlants}).
 *
 * <p>Built once and left alone. The crops are laid ripe, and three zombies stand in the room, as a
 * player finds a spawner: after that the field grows and the spawner turns while somebody is near.
 */
public final class ShowroomWorld extends BenchStations.Station {
    public static final String WORLD = "showroom_world";

    // The trough, from the west: water, the hole it runs into, the stone, lava.
    private static final BlockPos WATER = new BlockPos(3, 2, 4);
    private static final BlockPos HOLE = WATER.east();
    private static final BlockPos STONE = HOLE.east();
    private static final BlockPos LAVA = STONE.east();
    private static final BlockPos SHIFTER = STONE.south();

    private static final BlockPos HARVESTER = new BlockPos(16, 2, 5);
    private static final List<Block> ROWS = List.of(Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS, Blocks.WHEAT);

    /** The spawner stands in the middle of the room: a mob appears up to four blocks from it. */
    private static final BlockPos SPAWNER = new BlockPos(11, 2, 15);
    private static final int REACH = 4;
    private static final BlockPos PYLON = pylonOf(SPAWNER);

    private final ShowroomStations.Base base;
    private final ShowroomStations.Watch watch = new ShowroomStations.Watch();
    private final List<PadFace> pads = new ArrayList<>();
    private boolean stoneTaken;

    public ShowroomWorld(ShowroomStations.Base base) {
        super(WORLD, "running");
        this.base = base;
    }

    /** Where its corner goes: west of the base, a gap of two between them. */
    public static BlockPos originBeside(BlockPos baseOrigin) {
        return baseOrigin.offset(-(size().getX() + 2), 0, 0);
    }

    private static Vec3i size() {
        return new Vec3i(22, 8, 21);
    }

    @Override
    public Vec3i claim() {
        return size();
    }

    /** Where a player gets all three in view: north of them, a little up. */
    @Override
    public BlockPos viewpoint() {
        return new BlockPos(size().getX() / 2, 8, -7);
    }

    @Override
    void raise(GameTestHelper helper) {
        UUID network = base.network();
        if (network == null) {
            throw new GameTestAssertException("the rig: the world machines are built after the base, whose network they stand on");
        }
        watch.start(helper.getLevel().getGameTime());
        cobblestone(helper, network);
        field(helper, network);
        PadFace pylon = pad(helper, darkRoom(helper, SPAWNER).south(), Direction.NORTH, network);
        ShowroomStations.take(pylon, ShowroomStations.POWER, TransferKind.ENERGY, 0);
        ShowroomStations.send(pylon, ShowroomStations.PRODUCTS, TransferKind.ITEM);
        LogicPadTests.manager(helper).wake(network);
    }

    /** Lava that runs up to water turns to cobblestone; the glass lets a player see it do so. */
    private void cobblestone(GameTestHelper helper, UUID network) {
        for (BlockPos at : List.of(WATER, HOLE, STONE, LAVA)) {
            helper.setBlock(at.below(2), Blocks.STONE);
            helper.setBlock(at.below(), Blocks.STONE);
            helper.setBlock(at.north(), Blocks.GLASS);
            helper.setBlock(at.south(), Blocks.GLASS);
        }
        helper.setBlock(WATER.west(), Blocks.GLASS);
        helper.setBlock(LAVA.east(), Blocks.GLASS);
        helper.setBlock(HOLE.below(), Blocks.AIR);
        helper.setBlock(SHIFTER, ModBlocks.BLOCK_SHIFTER.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        helper.setBlock(STONE, Blocks.COBBLESTONE);
        helper.setBlock(WATER, Blocks.WATER);
        helper.setBlock(LAVA, Blocks.LAVA);
        ShowroomStations.send(onTop(helper, SHIFTER, network), ShowroomStations.COBBLE, TransferKind.ITEM);
    }

    private void field(GameTestHelper helper, UUID network) {
        helper.setBlock(HARVESTER.below(2), Blocks.STONE);
        helper.setBlock(HARVESTER.below(), Blocks.WATER);
        helper.setBlock(HARVESTER, ModBlocks.HARVESTER.get());
        for (BlockPos at : crops()) {
            helper.setBlock(at.below(2), Blocks.DIRT);
            helper.setBlock(at.below(), Blocks.FARMLAND);
            CropBlock crop = (CropBlock) ROWS.get(at.getZ() - HARVESTER.getZ() + 2);
            helper.setBlock(at, crop.getStateForAge(crop.getMaxAge()));
        }
        ShowroomStations.send(onTop(helper, HARVESTER, network), ShowroomStations.PRODUCTS, TransferKind.ITEM);
    }

    private static List<BlockPos> crops() {
        return WorldMachineRigs.around(HARVESTER);
    }

    /**
     * A room round a zombie spawner, three zombies in it, and an Arc Pylon whose area is the whole room by an Iron Tier
     * Upgrade; hands back the pylon's place. Tinted glass in front: a player looks in and no light gets in, or the
     * spawner would stand still.
     */
    static BlockPos darkRoom(GameTestHelper helper, BlockPos spawner) {
        BlockPos low = spawner.offset(-REACH - 1, -1, -REACH - 1);
        BlockPos high = spawner.offset(REACH + 1, 3, REACH + 1);
        for (BlockPos at : BlockPos.betweenClosed(low, high)) {
            boolean wall = at.getX() == low.getX() || at.getX() == high.getX() || at.getZ() == low.getZ() || at.getZ() == high.getZ();
            boolean window = at.getZ() == low.getZ() && at.getY() > low.getY() && at.getY() < high.getY()
                    && Math.abs(at.getX() - spawner.getX()) < REACH;
            if (wall || at.getY() == low.getY() || at.getY() == high.getY()) {
                helper.setBlock(at, window ? Blocks.TINTED_GLASS : Blocks.STONE_BRICKS);
            }
        }
        helper.setBlock(spawner, Blocks.SPAWNER);
        EnergyBalanceTests.at(helper, spawner, SpawnerBlockEntity.class).setEntityId(EntityType.ZOMBIE, helper.getLevel().getRandom());
        for (int across = -1; across <= 1; across++) {
            helper.spawn(EntityType.ZOMBIE, spawner.offset(across * 2, 0, -2));
        }

        BlockPos at = pylonOf(spawner);
        helper.setBlock(at, ModBlocks.ARC_PYLON.get());
        ArcPylonBlockEntity pylon = EnergyBalanceTests.at(helper, at, ArcPylonBlockEntity.class);
        pylon.tierSlot().setStackInSlot(0, new ItemStack(ModItems.IRON_TIER_UPGRADE.get()));
        int wide = 2 * REACH + 1;
        pylon.setArea(new WorkArea(wide, 3, wide, 0, 1, spawner.getZ() - at.getZ()));
        return at;
    }

    static BlockPos pylonOf(BlockPos spawner) {
        return spawner.south(2);
    }

    /** A pad on a machine's top, which lets its items out there, and the power it takes. */
    private PadFace onTop(GameTestHelper helper, BlockPos at, UUID network) {
        ShowroomStations.openTop(helper, at, IoMode.OUTPUT);
        PadFace pad = pad(helper, at.above(), Direction.DOWN, network);
        ShowroomStations.take(pad, ShowroomStations.POWER, TransferKind.ENERGY, 0);
        return pad;
    }

    private PadFace pad(GameTestHelper helper, BlockPos at, Direction towards, UUID network) {
        PadFace face = ShowroomStations.pad(helper, at, towards, network, false);
        pads.add(face);
        return face;
    }

    @Override
    String report() {
        return watch.report();
    }

    @Override
    @Nullable String fault() {
        GameTestHelper helper = helper();
        long now = helper.getLevel().getGameTime();
        watch.see("every pad of the world machines in reach", !pads.isEmpty() && pads.stream().allMatch(PadFace::inReach), now);

        boolean stone = helper.getBlockState(STONE).is(Blocks.COBBLESTONE);
        BlockShifterBlockEntity shifter = EnergyBalanceTests.at(helper, SHIFTER, BlockShifterBlockEntity.class);
        stoneTaken |= !stone && shifter.knows(Blocks.COBBLESTONE);
        watch.see("new cobblestone where the Block Shifter took some", stoneTaken && stone, now);

        HarvesterBlockEntity harvester = EnergyBalanceTests.at(helper, HARVESTER, HarvesterBlockEntity.class);
        watch.see("the Harvester's field sown again", crops().stream().map(helper::getBlockState).allMatch(ShowroomWorld::isYoung), now,
                "it says " + harvester.halt());
        IItemHandler products = base.products();
        watch.see("the Harvester's wheat in the product chest", products != null && ShowroomStations.holds(products, Items.WHEAT), now);

        ArcPylonBlockEntity pylon = EnergyBalanceTests.at(helper, PYLON, ArcPylonBlockEntity.class);
        watch.see("a zombie's experience in the Arc Pylon's tank", pylon.tank().getFluidAmount() > 0, now, "it says " + pylon.halt());
        return watch.missing(now);
    }

    private static boolean isYoung(BlockState state) {
        return state.getBlock() instanceof CropBlock crop && !crop.isMaxAge(state);
    }

    @Override
    void clear() {
        pads.clear();
        stoneTaken = false;
    }
}
