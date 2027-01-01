package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.world.HarvesterBlockEntity;
import dev.symo.actualgenerators.world.WorkArea;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The showroom's extreme farm: the largest harvest area with Mystical Agriculture seeds, as many lilypads
 * of fertility below as help, red fertilizer on the soil and a growth accelerator from AE2 for each crop.
 * The same build is timed by {@link ExtremesBenchmark}.
 *
 * <p>Seen from the side, from the ground up: ice, Fertile Lily Pads, ice, Fertile Lily Pads, the soil, the crops, a Growth
 * Accelerator over each. A lily pad reaches four blocks up and four to every side, so two layers of them lie within reach of a
 * crop and no third, and both go on for four blocks past the field. They stand on ice, since water would run down onto the lower layer.
 * Every row is another kind of seed, for a crop beside its own kind grows at half the speed.
 *
 * <p>One Harvester and no more, its area the whole field, which is as wide as one with the last tier
 * reaches. Its pad stands on Push: what it cuts goes straight into the Depot and never waits in its slots.
 *
 * <p>One lever: it lets the power into the accelerators and starts the Harvester. The lily pads know no lever. With it off every
 * crop is ripe and nothing of the field changes any more.
 */
public final class ExtremeFarm extends BenchStations.Station {
    public static final String FARM = "extreme_farm";
    /** What the network is called in the Linking Tool's list. */
    public static final String NETWORK = "Extreme Farm";
    private static final int COLOUR = 0x6FCB3F;
    private static final List<String> NEEDS = List.of("mysticalagriculture", "farmingforblockheads", "reliquary", "ae2");

    private static final int POWER = 0;
    private static final int STORE = 1;
    private static final int LEVER_CHANNEL = 2;

    private static final String LILY_PAD = "reliquary:fertile_lily_pad";
    /** What red fertilizer makes of farmland, the kind nobody tramples. */
    private static final String SOIL_BLOCK = "farmingforblockheads:fertilized_farmland_healthy_stable";
    private static final String ACCELERATOR = "ae2:growth_accelerator";
    /** One a row, from the north. Seeds of the lower tiers: the last ones want a block of their own under the soil. */
    private static final List<String> SEEDS = List.of("inferium", "air", "earth", "water", "fire", "nature", "dye", "nether", "coal",
            "coral", "honey", "amethyst", "pig", "chicken", "cow", "sheep", "squid", "slime", "iron", "copper", "nether_quartz",
            "glowstone", "redstone", "obsidian", "prismarine", "zombie", "skeleton", "creeper", "spider", "gold", "lapis_lazuli",
            "diamond", "emerald");

    /** The field's edge: the area of a Harvester with an Ultimate Tier Upgrade. */
    static final int EDGE = 33;
    /** How far to a side a lily pad reaches. */
    private static final int REACH = 4;
    /** Ticks between two times a lily pad works, as its own config says by default. */
    private static final int LILY_PAD_EVERY = 50;
    /** They start once there is light on the field: a crop that grows in the dark falls out of the soil. */
    private static final int LILY_PADS_FROM = 100;
    /** Shares no divisor with the ticks above, so that those of one tick lie far apart. */
    private static final int SCATTER = 77;
    /** Water, which wets four blocks round it, with a lamp over it, and the lamps between them. */
    private static final int WATER_FROM = 4;
    private static final int APART = 8;

    // ------------------------------------------------------------------ the plan, seen from above: x east, z south; y 1 is the ground

    /** The glass round the lily pads, both walls in it. */
    private static final int BASIN = EDGE + 2 * REACH + 2;
    /** The field's first column and its first row. */
    private static final int FIELD = REACH + 1;
    private static final int PAST_FIELD = FIELD + EDGE;
    private static final int LOW_ICE = 2;
    private static final int LOW_LILY_PADS = 3;
    private static final int HIGH_ICE = 4;
    private static final int HIGH_LILY_PADS = 5;
    private static final int SOIL = 6;
    private static final int CROPS = 7;
    private static final int OVER_CROPS = 8;
    private static final int LAMPS_ON_TOP = 11;
    /** On a lamp in the middle of the west side. */
    private static final BlockPos HARVESTER = new BlockPos(FIELD - 1, OVER_CROPS, FIELD + EDGE / 2);

    private static final int DEPOT_SIZE = 7;
    private static final BlockPos DEPOT = new BlockPos(BASIN + 2, 2, 1);
    private static final int VAULT_SIZE = 5;
    private static final BlockPos VAULT = new BlockPos(BASIN + 2, 2, 11);
    /** Silver Flux Crystals, as in the Factory's vault. */
    private static final int CRYSTALS = 2;
    private static final BlockPos INJECTOR = VAULT.offset(VAULT_SIZE / 2, 0, VAULT_SIZE);
    private static final int RANGE = 3;
    private static final Vec3i SIZE = new Vec3i(BASIN + 2 + DEPOT_SIZE + 1, 12, BASIN);

    /** The way up, three wide, in the middle of the east side. */
    private static final int STAIRS = BASIN / 2;
    private static final BlockPos ACCEPTOR = new BlockPos(PAST_FIELD + 1, OVER_CROPS, STAIRS);
    private static final BlockPos LEVER = ACCEPTOR.north(2);

    /** Nobody is told: what is laid first knows nothing yet of what belongs beside it. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private final ShowroomStations.Watch watch = new ShowroomStations.Watch();
    private final Map<PadFace, String> pads = new LinkedHashMap<>();
    private final List<BlockPos> crops = new ArrayList<>();
    private final List<BlockPos> ice = new ArrayList<>();
    private final List<BlockPos> lilyPads = new ArrayList<>();
    private @Nullable UUID network;

    public ExtremeFarm() {
        super(FARM, "running");
    }

    /** Where its corner goes: west of the machines that work an area. */
    public static BlockPos originBeside(BlockPos baseOrigin) {
        return baseOrigin.offset(-(SIZE.getX() + 30), 0, 0);
    }

    @Override
    public Vec3i claim() {
        return SIZE;
    }

    @Override
    public @Nullable String unavailable() {
        for (String mod : NEEDS) {
            if (!ModList.get().isLoaded(mod)) {
                return "needs " + mod;
            }
        }
        return null;
    }

    /** At the top of the stairs, the lever within reach, looking in between the soil and the accelerators. */
    @Override
    public BlockPos viewpoint() {
        return new BlockPos(BASIN - 2, CROPS, STAIRS);
    }

    @Override
    public float viewPitch() {
        return 20;
    }

    // ------------------------------------------------------------------ what the gate and the benchmark ask

    BlockPos lever() {
        return LEVER;
    }

    List<BlockPos> crops() {
        return List.copyOf(crops);
    }

    int lilyPads() {
        return lilyPads.size();
    }

    HarvesterBlockEntity harvester() {
        return EnergyBalanceTests.at(helper(), HARVESTER, HarvesterBlockEntity.class);
    }

    StoreRigs.Store depot() {
        return StoreRigs.depot(helper(), DEPOT, DEPOT_SIZE);
    }

    StoreRigs.Store vault() {
        return StoreRigs.vault(helper(), VAULT, VAULT_SIZE);
    }

    /** How old the crop at a place is, or below nought where none stands. */
    int ageAt(BlockPos crop) {
        BlockState state = helper().getBlockState(crop);
        return state.getBlock() instanceof CropBlock block ? block.getAge(state) : -1;
    }

    boolean isRipe(BlockPos crop) {
        BlockState state = helper().getBlockState(crop);
        return state.getBlock() instanceof CropBlock block && block.isMaxAge(state);
    }

    // ------------------------------------------------------------------ the build

    @Override
    void raise(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        watch.start(level.getGameTime());
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        network = manager.create(NETWORK, level.dimension());
        manager.setColour(network, COLOUR);
        manager.setChannelName(network, POWER, "Power");
        manager.setChannelName(network, STORE, "Into the Depot");
        manager.setChannelName(network, LEVER_CHANNEL, "Lever");

        basin(helper);
        field(helper);
        accelerators(helper);
        harvester(helper);
        stores(helper);
        lever(helper);
        stairs(helper);
        lights(helper);
        signs(helper);
        pads.forEach((pad, label) -> manager.relabel(pad, label, true, null));
        manager.wake(network);
    }

    private static void quietly(GameTestHelper helper, int x, int y, int z, BlockState state) {
        helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, y, z)), state, QUIET);
    }

    /** Ice and lily pads, twice, glass on three sides of them, and the walk on top of them round the field. */
    private void basin(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockState lilyPad = CompatTests.block(LILY_PAD).defaultBlockState();
        BlockState frame = ModBlocks.POLYMER_DECKING.get().defaultBlockState();
        for (int x = 0; x < BASIN; x++) {
            for (int z = 0; z < BASIN; z++) {
                boolean edgeX = x == 0 || x == BASIN - 1;
                boolean edgeZ = z == 0 || z == BASIN - 1;
                // A floor of its own: over a hollow the light of the stores would come in from below and melt the ice.
                quietly(helper, x, LOW_ICE - 1, z, Blocks.STONE.defaultBlockState());
                for (int y = LOW_ICE; y < SOIL; y++) {
                    if (edgeX || edgeZ) {
                        // None on the side of the stores: their light would melt the ice.
                        quietly(helper, x, y, z, edgeX && edgeZ || x == BASIN - 1 ? frame : Blocks.GLASS.defaultBlockState());
                    } else if (y == LOW_ICE || y == HIGH_ICE) {
                        quietly(helper, x, y, z, Blocks.ICE.defaultBlockState());
                        ice.add(new BlockPos(x, y, z));
                    } else if (y == HIGH_LILY_PADS && isWater(x - FIELD, z - FIELD)) {
                        quietly(helper, x, y, z, Blocks.STONE_BRICKS.defaultBlockState());
                    } else {
                        quietly(helper, x, y, z, lilyPad);
                        lilyPads.add(new BlockPos(x, y, z));
                    }
                }
                if (!isField(x, z)) {
                    quietly(helper, x, SOIL, z, frame);
                }
            }
        }
        // Laid in one tick, all of them would work in one tick for ever. By hand they come one after the other.
        level.getBlockTicks().clearArea(BoundingBox.fromCorners(helper.absolutePos(new BlockPos(0, LOW_ICE, 0)),
                helper.absolutePos(new BlockPos(BASIN, HIGH_LILY_PADS, BASIN))));
        for (int index = 0; index < lilyPads.size(); index++) {
            level.scheduleTick(helper.absolutePos(lilyPads.get(index)), lilyPad.getBlock(), LILY_PADS_FROM + index * SCATTER % LILY_PAD_EVERY);
        }
    }

    private static boolean isField(int x, int z) {
        return x >= FIELD && x < PAST_FIELD && z >= FIELD && z < PAST_FIELD;
    }

    /** Counted from the field's first column and row, as the two after it are. */
    private static boolean isWater(int column, int row) {
        return isEvery(column, WATER_FROM) && isEvery(row, WATER_FROM);
    }

    /** A lamp where the light of those over the water and round the field does not reach. */
    private static boolean isLamp(int column, int row) {
        return isEvery(column, APART) && isEvery(row, APART);
    }

    private static boolean isEvery(int at, int from) {
        return at >= from && at < EDGE - 1 && (at - from) % APART == 0;
    }

    private void field(GameTestHelper helper) {
        BlockState soil = CompatTests.block(SOIL_BLOCK).defaultBlockState().setValue(FarmBlock.MOISTURE, FarmBlock.MAX_MOISTURE);
        BlockState lamp = Blocks.SEA_LANTERN.defaultBlockState();
        for (int row = 0; row < EDGE; row++) {
            for (int column = 0; column < EDGE; column++) {
                boolean water = isWater(column, row);
                boolean dry = isLamp(column, row);
                quietly(helper, FIELD + column, SOIL, FIELD + row, water ? Blocks.WATER.defaultBlockState()
                        : dry ? Blocks.STONE_BRICKS.defaultBlockState() : soil);
                if (water || dry) {
                    quietly(helper, FIELD + column, CROPS, FIELD + row, lamp);
                } else {
                    crops.add(new BlockPos(FIELD + column, CROPS, FIELD + row));
                }
            }
        }
        for (int at = 0; at < EDGE; at++) {
            boolean lit = at % APART == 0;
            BlockState beside = lit ? lamp : Blocks.AIR.defaultBlockState();
            quietly(helper, FIELD + at, CROPS, FIELD - 1, beside);
            quietly(helper, FIELD + at, CROPS, PAST_FIELD, beside);
            quietly(helper, PAST_FIELD, CROPS, FIELD + at, beside);
            quietly(helper, FIELD - 1, CROPS, FIELD + at, beside);
        }
        for (BlockPos crop : crops) {
            quietly(helper, crop.getX(), crop.getY(), crop.getZ(),
                    CompatTests.block("mysticalagriculture:" + SEEDS.get(crop.getZ() - FIELD) + "_crop").defaultBlockState());
        }
    }

    /** One over every crop and every lamp, each row a chain, for they take power at both ends only, and a cable along the rows' ends. */
    private void accelerators(GameTestHelper helper) {
        BlockState accelerator = CompatTests.block(ACCELERATOR).defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST);
        for (int row = 0; row < EDGE; row++) {
            for (int column = 0; column < EDGE; column++) {
                quietly(helper, FIELD + column, OVER_CROPS, FIELD + row, accelerator);
            }
        }
        ServerPlayer player = CompatTests.aPlayerWhoCanBeToldThings(helper);
        CompatTests.place(helper, player, ACCEPTOR.below(), "ae2:energy_cell", Direction.EAST);
        CompatTests.place(helper, player, ACCEPTOR, "ae2:energy_acceptor", Direction.EAST);
        for (int row = 0; row < EDGE; row++) {
            BlockPos end = new BlockPos(PAST_FIELD - 1, OVER_CROPS, FIELD + row);
            CompatTests.click(helper, player, new ItemStack(CompatTests.item("ae2:fluix_glass_cable")), end, Direction.EAST, true);
            if (!helper.getBlockState(end.east()).is(CompatTests.block("ae2:cable_bus"))) {
                throw new GameTestAssertException("the rig: no cable at " + end.east() + " but " + helper.getBlockState(end.east()));
            }
        }
        player.discard();
    }

    private void harvester(GameTestHelper helper) {
        helper.setBlock(HARVESTER, ModBlocks.HARVESTER.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.EAST));
        HarvesterBlockEntity harvester = harvester();
        ShowroomMiner.fit(helper, HARVESTER, harvester);
        harvester.setArea(new WorkArea(EDGE, 1, EDGE, 1 + (EDGE - 1) / 2, CROPS - OVER_CROPS, 0));
        harvester.sideConfig().set(TransferKind.ITEM, RelativeSide.BACK, IoMode.OUTPUT);
        harvester.sideConfig().setAuto(TransferKind.ITEM, true, true);
        harvester.invalidateCapabilitiesOnSideChange();
        PadFace pad = pad("Harvester", HARVESTER, Direction.WEST);
        ShowroomStations.take(pad, POWER, TransferKind.ENERGY, 0);
        ShowroomStations.door(pad, STORE, TransferKind.ITEM);
        ShowroomStations.take(pad, LEVER_CHANNEL, TransferKind.REDSTONE, 0);
    }

    private void stores(GameTestHelper helper) {
        StoreRigs.Store depot = depot();
        depot.inside().forEach(at -> helper.setBlock(at, ModBlocks.CRATE.get()));
        ShowroomStores.fill(helper, depot, HatchSignal.ITEMS);
        depot.lay(HatchKind.ITEM);
        ShowroomStations.take(pad("Depot in", depot.crown(), Direction.UP), STORE, TransferKind.ITEM, 0);

        StoreRigs.Store vault = vault();
        ShowroomMiner.fullRacks(helper, vault, CRYSTALS);
        ShowroomStores.fill(helper, vault, HatchSignal.ENERGY);
        vault.lay(HatchKind.ENERGY);
        ShowroomStations.send(pad("Vault out", vault.floor(), Direction.EAST), POWER, TransferKind.ENERGY);
        helper.setBlock(INJECTOR.north(), ModBlocks.hatch(HatchKind.ENERGY, HatchDirection.OUTPUT, MachineTier.NONE).get());
        vault.hatch(INJECTOR.north()).setAuto(true);
        EnergyInjectorBlockEntity injector = ShowroomStations.machine(helper, INJECTOR, ModBlocks.ENERGY_INJECTOR.get(),
                EnergyInjectorBlockEntity.class);
        injector.linkUpgrades().setStackInSlot(EnergyInjectorBlockEntity.SLOT_RANGE, new ItemStack(ModItems.LINK_RANGE_UPGRADE.get(), RANGE));
        if (LogicPadTests.manager(helper).joinInjector(injector, network) == null) {
            throw new GameTestAssertException("the rig: the farm's injector could not join its network");
        }
    }

    /** Beside the pad at the Energy Acceptor, which hands its signal to the Harvester and takes power only while it has it. */
    private void lever(GameTestHelper helper) {
        PadFace pad = pad("Lever and accelerators", ACCEPTOR, Direction.NORTH);
        ShowroomStations.send(pad, LEVER_CHANNEL, TransferKind.REDSTONE);
        ShowroomStations.take(pad, POWER, TransferKind.ENERGY, 0);
        pad.link(POWER, TransferKind.ENERGY).setRedstoneMode(PadAction.IN, RedstoneMode.WITH_SIGNAL);
        helper.setBlock(LEVER.below(), Blocks.CHISELED_STONE_BRICKS);
        helper.setBlock(LEVER, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR)
                .setValue(LeverBlock.FACING, Direction.WEST));
    }

    private static void stairs(GameTestHelper helper) {
        BlockState step = Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST);
        for (int y = 2; y <= SOIL; y++) {
            for (int z = STAIRS - 1; z <= STAIRS + 1; z++) {
                int x = BASIN + SOIL - y;
                helper.setBlock(new BlockPos(x, y, z), step);
                for (int under = 2; under < y; under++) {
                    helper.setBlock(new BlockPos(x, under, z), Blocks.STONE_BRICKS);
                }
            }
        }
    }

    /** So far apart that no monster finds a dark spot, and none where it would melt the ice. */
    private static void lights(GameTestHelper helper) {
        for (int column = 5; column < EDGE; column += LAMPS_ON_TOP) {
            for (int row = 5; row < EDGE; row += LAMPS_ON_TOP) {
                helper.setBlock(new BlockPos(FIELD + column, OVER_CROPS + 1, FIELD + row), Blocks.SEA_LANTERN);
            }
        }
        helper.setBlock(DEPOT.above(DEPOT_SIZE), Blocks.SEA_LANTERN);
        helper.setBlock(VAULT.above(VAULT_SIZE), Blocks.SEA_LANTERN);
        for (BlockPos at : List.of(new BlockPos(SIZE.getX() - 1, 2, 9), new BlockPos(SIZE.getX() - 1, 2, 18), new BlockPos(SIZE.getX() - 1, 2, 27),
                new BlockPos(SIZE.getX() - 1, 2, 36), new BlockPos(BASIN + 1, 2, 32), new BlockPos(BASIN + 1, 2, 41))) {
            helper.setBlock(at, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
        }
    }

    private void signs(GameTestHelper helper) {
        // Read by one who comes up the stairs and looks west.
        int east = 12;
        ShowroomStations.sign(helper, LEVER.offset(1, -1, 0), east, "Extreme farm:", "pull the lever", "to start it,", "again to stop");
        ShowroomStations.sign(helper, new BlockPos(ACCEPTOR.getX() + 1, CROPS, STAIRS + 2), east, crops.size() + " crops,", "one Harvester,",
                EDGE + " x " + EDGE + ", all", "upgrades");
        ShowroomStations.sign(helper, new BlockPos(BASIN + 1, 2, STAIRS + 3), east, "Under the soil:", lilyPads.size() + " Fertile", "Lily Pads in", "two layers");
        ShowroomStations.sign(helper, new BlockPos(DEPOT.getX() + DEPOT_SIZE / 2, 2, DEPOT.getZ() + DEPOT_SIZE), 0, "Depot:", "all that was", "harvested", "");
    }

    private PadFace pad(String label, BlockPos on, Direction side) {
        PadFace pad = ShowroomStations.pad(helper(), on.relative(side), side.getOpposite(), network);
        pads.put(pad, label);
        return pad;
    }

    // ------------------------------------------------------------------ what it shows

    @Override
    String report() {
        return watch.report() + "; " + crops.size() + " crops, " + crops.stream().filter(this::isRipe).count() + " of them ripe, "
                + lilyPads.size() + " lily pads";
    }

    /** That it stands whole, the lever off. What it does once somebody pulls that is {@link ExtremeFarmTests}'. */
    @Override
    @Nullable String fault() {
        GameTestHelper helper = helper();
        ServerLevel level = helper.getLevel();
        long now = level.getGameTime();
        watch.see("every pad of the farm in reach", !pads.isEmpty() && pads.keySet().stream().allMatch(PadFace::inReach), now,
                ShowroomStations.outOfReach(helper, List.copyOf(pads.keySet())));
        List<String> shut = new ArrayList<>();
        pads.forEach((pad, label) -> {
            String nothing = ShowroomMods.nothingBehind(pad);
            if (nothing != null) {
                shut.add(label + ": " + nothing);
            }
        });
        watch.see("a block behind every pad of the farm that takes and gives what the pad moves", shut.isEmpty(), now, String.join(", ", shut));
        watch.stands("the farm's Depot", depot().depot(), now);
        watch.stands("the farm's Flux Vault", vault().vault(), now);
        List<String> gone = crops.stream().filter(crop -> ageAt(crop) < 0).map(BlockPos::toShortString).toList();
        List<String> dark = crops.stream().filter(crop -> level.getBrightness(LightLayer.BLOCK, helper.absolutePos(crop)) < 9)
                .map(BlockPos::toShortString).toList();
        watch.see("a crop on all of the soil, with the light to grow", gone.isEmpty() && dark.isEmpty(), now, "none at " + gone + ", too dark at " + dark);
        List<String> melts = ice.stream().filter(at -> !helper.getBlockState(at).is(Blocks.ICE)
                || level.getBrightness(LightLayer.BLOCK, helper.absolutePos(at)) >= 10).map(BlockPos::toShortString).limit(5).toList();
        watch.see("ice that does not melt under the farm's lily pads", melts.isEmpty(), now, "at " + melts);
        Block lilyPad = CompatTests.block(LILY_PAD);
        List<String> idle = lilyPads.stream().filter(at -> !helper.getBlockState(at).is(lilyPad)
                || !level.getBlockTicks().hasScheduledTick(helper.absolutePos(at), lilyPad)).map(BlockPos::toShortString).toList();
        watch.see("every lily pad of the farm at work", idle.isEmpty(), now, idle.size() + " of " + lilyPads.size() + " are not, "
                + idle.stream().limit(5).toList());
        List<String> young = crops.stream().filter(crop -> !isRipe(crop)).map(crop -> SEEDS.get(crop.getZ() - FIELD) + " " + ageAt(crop)
                + " at " + crop.toShortString()).toList();
        watch.see("the farm's crops ripe", young.isEmpty(), now, young.size() + " are not: " + young.stream().limit(12).toList());
        BlockPos spot = darkSpot(helper);
        watch.see("light on every spot of the farm", spot == null, now, spot == null ? "" : "none at " + spot.toShortString());
        return watch.missing(now);
    }

    /** A spot a monster could appear on, or null. */
    @Nullable BlockPos darkSpot(GameTestHelper helper) {
        for (BlockPos at : BlockPos.betweenClosed(0, 2, 0, SIZE.getX() - 1, OVER_CROPS + 1, SIZE.getZ() - 1)) {
            BlockPos below = at.below();
            if (helper.getBlockState(at).isAir() && helper.getBlockState(below).isSolidRender(helper.getLevel(), helper.absolutePos(below))
                    && helper.getLevel().getBrightness(LightLayer.BLOCK, helper.absolutePos(at)) == 0) {
                return at.immutable();
            }
        }
        return null;
    }

    @Override
    void clear() {
        GameTestHelper helper = helper();
        helper.getLevel().getEntitiesOfClass(ItemEntity.class, AABB.encapsulatingFullBlocks(helper.absolutePos(BlockPos.ZERO),
                helper.absolutePos(new BlockPos(SIZE)))).forEach(ItemEntity::discard);
        pads.clear();
        crops.clear();
        ice.clear();
        lilyPads.clear();
        UUID gone = network;
        network = null;
        if (gone != null) {
            LogicPadTests.manager(helper).delete(gone, LogicPadTests.testPlayer(helper, "showroom", 2));
        }
    }
}
