package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.world.ArcPylonBlockEntity;
import dev.symo.actualgenerators.world.WorkArea;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/**
 * A dark room as large as an Arc Pylon with the last tier reaches, full of spawners that are set as a pack lets one upgrade
 * them, and one Arc Pylon in its middle with every upgrade. A pad under it brings its power and takes what it gathers: the loot
 * into a Depot, the experience into a Stratum Tank.
 *
 * <p>The lever works the other way round here: with it on the lamps in the ceiling are lit, nothing spawns and the pylon
 * stands still, and that is how it is laid. Pulled, the room goes dark and both begin. Kinds that leave no worn tools, each of which
 * would take a Crate of its own, and that do not teleport out: no spider either, since one in a hundred brings a skeleton with a bow.
 */
public final class ExtremeMobFarm extends ExtremeBuild {
    public static final String MOB_FARM = "extreme_mob_farm";
    private static final int LOOT = 1;
    private static final int EXPERIENCE = 2;
    private static final int LEVER_CHANNEL = 3;
    private static final List<EntityType<? extends Mob>> KINDS = List.of(EntityType.CREEPER, EntityType.CAVE_SPIDER,
            EntityType.WITCH);

    /** What an upgraded spawner does: so many at once, so many ticks apart, until so many of a kind are near it. */
    private static final int AT_ONCE = 16;
    private static final int SPAWN_EVERY = 10;
    private static final int NEARBY = 32;
    private static final int SPAWNERS = 24;
    /** With so many mobs in the room no spawner makes another. */
    static final int ROOM_FOR = SPAWNERS * NEARBY;
    /** How near a player has to be: north of the window it is less. */
    private static final int PLAYER_WITHIN = 64;
    /** Once the lamps are lit. */
    private static final int FIRST_SPAWN = 100;

    // ------------------------------------------------------------------ the plan, seen from above: x east, z south; y 1 is the ground

    /** Inside the walls: the area of an Arc Pylon with an Ultimate Tier Upgrade. */
    static final int EDGE = 33;
    private static final int HIGH = 6;
    /** The corner of the walls. */
    private static final BlockPos ROOM = new BlockPos(0, 2, 3);
    private static final int FAR_WALL = EDGE + 1;
    private static final int ROOF = ROOM.getY() + HIGH;
    private static final int MIDDLE = EDGE / 2 + 1;
    private static final BlockPos PYLON = ROOM.offset(MIDDLE, 1, MIDDLE);
    /** From the walls and from each other. A spawner throws its mobs up to four blocks far, also through a wall. */
    private static final int SPAWNERS_FROM = 5;
    private static final int SPAWNERS_APART = 6;
    private static final int SPAWNER_HIGH = 2;
    private static final int LAMPS_FROM = 5;
    private static final int LAMPS_BETWEEN = 8;

    private static final int STORES = FAR_WALL + 4;
    private static final int STORE_SIZE = 7;
    private static final BlockPos DEPOT = new BlockPos(STORES, 2, 4);
    private static final BlockPos TANK = new BlockPos(STORES, 2, 15);
    private static final int VAULT_SIZE = 5;
    private static final BlockPos VAULT = new BlockPos(STORES, 2, 26);
    private static final Vec3i SIZE = withAnArray(new Vec3i(STORES + STORE_SIZE + 2, 12, ROOM.getZ() + FAR_WALL + 1));
    /** The lever's pad is on the outside of the north wall, where one looks in. */
    private static final BlockPos LEVER_PAD_ON = ROOM.offset(MIDDLE, 0, 0);
    private static final BlockPos LEVER = LEVER_PAD_ON.offset(1, 0, -1);
    /** Past the extreme farm and the Crushers. */
    private static final int FROM_THE_BASE = 150;

    private final List<BlockPos> lamps = new ArrayList<>();
    private final List<BlockPos> spawners = new ArrayList<>();

    public ExtremeMobFarm() {
        super(MOB_FARM, "Extreme Mob Farm", 0x8A4FD0, "Power", "Loot", "Experience", "Lever");
    }

    public static BlockPos originBeside(BlockPos baseOrigin) {
        return westOf(baseOrigin, FROM_THE_BASE, SIZE);
    }

    @Override
    public Vec3i claim() {
        return SIZE;
    }

    /** Before the window, the lever within reach. */
    @Override
    public BlockPos viewpoint() {
        return LEVER.north(2);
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

    StoreRigs.Store depot() {
        return StoreRigs.depot(helper(), DEPOT, STORE_SIZE);
    }

    StoreRigs.Store tank() {
        return StoreRigs.tank(helper(), TANK, STORE_SIZE);
    }

    ArcPylonBlockEntity pylon() {
        return EnergyBalanceTests.at(helper(), PYLON, ArcPylonBlockEntity.class);
    }

    /** Everything in the room that is a mob, those among them that are falling over dead. */
    List<Mob> mobs() {
        return helper().getLevel().getEntitiesOfClass(Mob.class, inside());
    }

    private AABB inside() {
        return AABB.encapsulatingFullBlocks(helper().absolutePos(ROOM), helper().absolutePos(ROOM.offset(FAR_WALL, HIGH, FAR_WALL)));
    }

    // ------------------------------------------------------------------ the build

    @Override
    void lay(GameTestHelper helper) {
        walls(helper);
        pylon(helper);
        for (int column = SPAWNERS_FROM; column < FAR_WALL; column += SPAWNERS_APART) {
            for (int row = SPAWNERS_FROM; row < FAR_WALL; row += SPAWNERS_APART) {
                if (column != MIDDLE || row != MIDDLE) {
                    spawner(helper, ROOM.offset(column, SPAWNER_HIGH, row), KINDS.get(spawners.size() % KINDS.size()));
                }
            }
        }
        for (int column = LAMPS_FROM; column < FAR_WALL; column += LAMPS_BETWEEN) {
            for (int row = LAMPS_FROM; row < FAR_WALL; row += LAMPS_BETWEEN) {
                lamp(helper, new BlockPos(ROOM.getX() + column, ROOF, ROOM.getZ() + row));
            }
        }
        StoreRigs.Store depot = depot();
        crates(helper, depot);
        ShowroomStations.take(pad("Depot in", depot.crown(), Direction.UP), LOOT, TransferKind.ITEM, 0);
        StoreRigs.Store tank = tank();
        ShowroomStores.fill(helper, tank, HatchSignal.ITEMS);
        tank.lay(HatchKind.FLUID);
        ShowroomStations.take(pad("Tank in", tank.crown(), Direction.UP), EXPERIENCE, TransferKind.FLUID, 0);
        power(helper, DARMSTADTIUM);
        fedByAnArray(helper);
        ShowroomStations.send(pad("Lever", LEVER_PAD_ON, Direction.NORTH), LEVER_CHANNEL, TransferKind.REDSTONE);
        lever(helper, LEVER, Direction.SOUTH, true);
        signs(helper);
        for (StoreRigs.Store store : List.of(depot, tank, vault())) {
            lightRoof(helper, store);
        }
        lightGround(helper, at -> at.getX() > ROOM.getX() + FAR_WALL || at.getZ() > ROOM.getZ() + FAR_WALL);
        // The strip in front of the window is too narrow for a row of that grid.
        for (int x : new int[] {3, 10, 24, 31}) {
            helper.setBlock(new BlockPos(x, ROOM.getY(), ROOM.getZ() - 2), Blocks.LANTERN);
        }
    }

    private static void walls(GameTestHelper helper) {
        BlockState wall = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        BlockState window = Blocks.TINTED_GLASS.defaultBlockState();
        for (int column = 0; column <= FAR_WALL; column++) {
            for (int row = 0; row <= FAR_WALL; row++) {
                quietly(helper, ROOM.offset(column, -1, row), wall);
                quietly(helper, ROOM.offset(column, HIGH, row), wall);
                boolean north = row == 0;
                if (north || row == FAR_WALL || column == 0 || column == FAR_WALL) {
                    for (int y = 0; y < HIGH; y++) {
                        // One walks up to the window, and the lever's pad is on stone.
                        boolean sill = y == 0 || column == 0 || column == FAR_WALL;
                        quietly(helper, ROOM.offset(column, y, row), north && !sill ? window : wall);
                    }
                }
            }
        }
    }

    private void pylon(GameTestHelper helper) {
        helper.setBlock(PYLON, ModBlocks.ARC_PYLON.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        ArcPylonBlockEntity pylon = pylon();
        ShowroomMiner.fit(helper, PYLON, pylon);
        pylon.setRedstoneMode(RedstoneMode.WITHOUT_SIGNAL);
        pylon.setArea(new WorkArea(EDGE, HIGH, EDGE, 0, (HIGH - 1) / 2 + ROOM.getY() - PYLON.getY(), 0));
        pylon.sideConfig().setAuto(TransferKind.ITEM, true, true);
        pylon.sideConfig().setAuto(TransferKind.FLUID, true, true);
        pylon.invalidateCapabilitiesOnSideChange();
        PadFace pad = pad("Arc Pylon", PYLON, Direction.DOWN);
        ShowroomStations.take(pad, POWER, TransferKind.ENERGY, 0);
        ShowroomStations.door(pad, LOOT, TransferKind.ITEM);
        ShowroomStations.door(pad, EXPERIENCE, TransferKind.FLUID);
        ShowroomStations.take(pad, LEVER_CHANNEL, TransferKind.REDSTONE, 0);
    }

    private void spawner(GameTestHelper helper, BlockPos at, EntityType<? extends Mob> kind) {
        for (BlockPos under = at.below(); under.getY() >= ROOM.getY(); under = under.below()) {
            helper.setBlock(under, Blocks.POLISHED_DEEPSLATE_WALL);
        }
        helper.setBlock(at, Blocks.SPAWNER);
        SpawnerBlockEntity spawner = EnergyBalanceTests.at(helper, at, SpawnerBlockEntity.class);
        spawner.setEntityId(kind, helper.getLevel().getRandom());
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        CompoundTag tag = spawner.saveWithoutMetadata(registries);
        tag.putShort("SpawnCount", (short) AT_ONCE);
        tag.putShort("MinSpawnDelay", (short) SPAWN_EVERY);
        tag.putShort("MaxSpawnDelay", (short) SPAWN_EVERY);
        tag.putShort("MaxNearbyEntities", (short) NEARBY);
        tag.putShort("RequiredPlayerRange", (short) PLAYER_WITHIN);
        // Not all in one tick for ever.
        tag.putShort("Delay", (short) (FIRST_SPAWN + spawners.size() % SPAWN_EVERY));
        spawner.loadWithComponents(tag, registries);
        spawners.add(at);
    }

    private void lamp(GameTestHelper helper, BlockPos at) {
        helper.setBlock(at, Blocks.REDSTONE_LAMP);
        ShowroomStations.take(pad("Lamp " + (lamps.size() + 1), at, Direction.UP), LEVER_CHANNEL, TransferKind.REDSTONE, 0);
        lamps.add(at);
    }

    private static void signs(GameTestHelper helper) {
        int north = 8;
        ShowroomStations.sign(helper, LEVER.offset(1, 0, 0), north, "Extreme mob", "farm: pull the", "lever and the", "lamps go out");
        ShowroomStations.sign(helper, LEVER_PAD_ON.offset(-1, 0, -1), north, SPAWNERS + " spawners,", "one Arc Pylon,", EDGE + " x " + EDGE + ",", "all upgrades");
        ShowroomStations.sign(helper, DEPOT.offset(STORE_SIZE / 2 + 1, 0, -1), north, "Depot:", "what they", "leave behind", "");
        ShowroomStations.sign(helper, TANK.offset(STORE_SIZE / 2 + 1, 0, -1), north, "Stratum Tank:", "their", "experience", "");
    }

    // ------------------------------------------------------------------ what it shows

    @Override
    void look(GameTestHelper helper, long now) {
        watch.stands("the loot's Depot", depot().depot(), now);
        watch.stands("the experience's Stratum Tank", tank().tank(), now);
        long dark = lamps.stream().filter(at -> !helper.getBlockState(at).getValue(RedstoneLampBlock.LIT)).count();
        int mobs = mobs().size();
        watch.see("every lamp lit and nobody in the room", !lamps.isEmpty() && dark == 0 && mobs == 0, now,
                dark + " of " + lamps.size() + " lamps dark, " + mobs + " mobs");
        ArcPylonBlockEntity pylon = pylon();
        watch.see("the Arc Pylon full of power, waiting for the lever", pylon.halt() == Halt.REDSTONE
                && pylon.energyStorage().stored() == pylon.energyStorage().capacity(), now, pylon.halt() + ", " + pylon.energyStorage().stored()
                + " of " + pylon.energyStorage().capacity() + " FE");
    }

    @Override
    void clear() {
        super.clear();
        lamps.clear();
        spawners.clear();
    }
}
