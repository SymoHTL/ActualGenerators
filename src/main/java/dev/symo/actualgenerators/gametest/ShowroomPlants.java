package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.item.OreMapItem;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity;
import dev.symo.actualgenerators.processing.ChunkOres;
import dev.symo.actualgenerators.processing.DrillingRigBlockEntity;
import dev.symo.actualgenerators.processing.ParticleColliderBlockEntity;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.recipe.ChemicalRecipe.Kind;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModOres;
import dev.symo.actualgenerators.storage.CrystalChargerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * The showroom's third station: the five plants at their first stop, south of the base beside the
 * other mods' rigs, each at work on what the others and the chests give it. The Refinery boils
 * the water a Pump brings up down to salt; the Chemical Reactor makes Drilling Mud out of clay and water; the Drilling
 * Rig drills down and brings its chunk's ores up on that mud; the Growth Chamber grows quartz in
 * the brine the Geothermal Tap brings up; the Particle Collider makes Darmstadtium.
 *
 * <p>Power comes off the base's network, but for the collider's: the base makes some 100,000 FE a tick
 * and its Crystal Charger takes as much, so a second charger here empties a chest of filled Lithium
 * Flux Crystals into the collider. Everything else runs on a network of its own, {@link #NETWORK}. The chamber stands at the far end from the rig, which would shake it. Built
 * once and then left alone, as the base is: the reactor's hatch of water is poured in full, as a
 * player pours buckets, and holds a thousand buckets.
 */
public final class ShowroomPlants extends BenchStations.Station {
    public static final String PLANTS = "showroom_plants";
    public static final String NETWORK = "Showroom Plants";

    /** The channel of the base's network the tap sends its brine on. */
    static final int BRINE = 15;

    // The channels of the plants' own network.
    private static final int SEEDS = 0;
    private static final int CLAY = 1;
    private static final int MUD = 2;
    private static final int METALS = 3;
    private static final int PRODUCTS = 4;
    private static final int CRYSTALS = 5;
    private static final int RING_POWER = 6;
    private static final int WATER = 7;

    private static final int STOP = ChemicalPlantBlockEntity.MIN_STOP;
    private static final Map<Kind, BlockPos> CORNERS = new EnumMap<>(Map.of(
            Kind.GROWING, new BlockPos(3, 2, 6),
            Kind.REFINING, new BlockPos(10, 2, 6),
            Kind.REACTING, new BlockPos(17, 2, 6),
            Kind.COLLIDING, new BlockPos(23, 2, 6),
            Kind.DRILLING, new BlockPos(42, 2, 6)));

    private static final BlockPos SEED_CHEST = new BlockPos(3, 2, 2);
    private static final BlockPos CLAY_CHEST = new BlockPos(17, 2, 2);
    private static final BlockPos METAL_CHEST = new BlockPos(28, 2, 2);
    private static final BlockPos PRODUCT_CHEST = new BlockPos(33, 2, 2);
    private static final BlockPos CRYSTAL_CHEST = new BlockPos(36, 2, 2);
    private static final BlockPos DISCHARGER = new BlockPos(39, 2, 2);
    private static final BlockPos BANK = new BlockPos(10, 2, 13);
    private static final BlockPos PUMP = new BlockPos(11, 2, 2);
    private static final BlockPos INJECTOR = BANK.east();

    private final ShowroomStations.Base base;
    private final ShowroomStations.Watch watch = new ShowroomStations.Watch();
    private final List<PadFace> pads = new ArrayList<>();
    private final Map<Kind, BlockPos> lamps = new EnumMap<>(Kind.class);
    private @Nullable UUID network;

    public ShowroomPlants(ShowroomStations.Base base) {
        super(PLANTS, "running");
        this.base = base;
    }

    /** Where its corner goes: south of the base, past the room the other mods' rigs take. */
    public static BlockPos originBeside(BlockPos baseOrigin, Vec3i baseClaim) {
        return baseOrigin.offset(32, 0, baseClaim.getZ() + 2);
    }

    @Override
    public Vec3i claim() {
        return new Vec3i(50, 12, 24);
    }

    /** Where a player gets all five in view: south of them, above the ring, looking north. */
    @Override
    public BlockPos viewpoint() {
        return new BlockPos(25, 14, 32);
    }

    @Override
    void raise(GameTestHelper helper) {
        UUID showroom = base.network();
        if (showroom == null) {
            throw new GameTestAssertException("the rig: the plants are built after the base, whose power they run on");
        }
        watch.start(helper.getLevel().getGameTime());
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        network = manager.create(NETWORK, helper.getLevel().dimension());

        injector(helper, showroom);
        CORNERS.forEach((kind, corner) -> plant(helper, kind, corner, showroom));
        roads(helper, showroom);
        pump(helper, showroom);
        chests(helper);
        discharger(helper);
        manager.wake(showroom);
        manager.wake(network);
    }

    /** The network's injector, fed by a bank on the base's power, with reach for the whole row. */
    private void injector(GameTestHelper helper, UUID showroom) {
        EnergyInjectorBlockEntity injector = ShowroomStations.machine(helper, INJECTOR, ModBlocks.ENERGY_INJECTOR.get(),
                EnergyInjectorBlockEntity.class);
        injector.linkUpgrades().setStackInSlot(EnergyInjectorBlockEntity.SLOT_RANGE,
                new ItemStack(ModItems.LINK_RANGE_UPGRADE.get(), 2));
        if (LogicPadTests.manager(helper).joinInjector(injector, network) == null) {
            throw new GameTestAssertException("the rig: the plants' injector could not join " + network);
        }
        helper.setBlock(BANK, ModBlocks.SURGE_BANK.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.EAST));
        ShowroomStations.take(pad(helper, BANK.above(), Direction.DOWN, showroom), ShowroomStations.POWER, TransferKind.ENERGY, 0);
    }

    /** A plant with a hatch of every kind it takes, a lamp behind the redstone one, and its power. */
    private void plant(GameTestHelper helper, Kind kind, BlockPos corner, UUID showroom) {
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(corner, kind, STOP);
        lamps.put(kind, plant(helper, kind, corner, STOP));
        if (kind == Kind.DRILLING) {
            maps(helper, corner, STOP);
        }
        if (kind == Kind.REACTING && hatches.fluidIn() != null) {
            // Poured in once, so it goes into the grade that holds a thousand buckets.
            helper.setBlock(hatches.fluidIn(), ModBlocks.hatch(HatchKind.FLUID, HatchDirection.INPUT, MachineTier.NETHERITE).get());
            HatchBlockEntity tank = EnergyBalanceTests.at(helper, hatches.fluidIn(), HatchBlockEntity.class);
            tank.tank().fill(new FluidStack(Fluids.WATER, tank.tank().getCapacity()), IFluidHandler.FluidAction.EXECUTE);
        }
        boolean ring = kind == Kind.COLLIDING;
        ShowroomStations.take(pad(helper, hatches.power().relative(hatches.powerAway()), hatches.powerAway().getOpposite(),
                ring ? network : showroom), ring ? RING_POWER : ShowroomStations.POWER, TransferKind.ENERGY, 0);
    }

    /** A plant with a hatch of every kind it takes, and a lamp behind the redstone one; hands back the lamp. */
    static BlockPos plant(GameTestHelper helper, Kind kind, BlockPos corner, int stop) {
        MultiblockRigs.buildPlant(helper, corner, kind, stop, pos -> true);
        for (MultiblockRigs.PlantDoor door : MultiblockRigs.PlantHatches.of(corner, kind, stop).doors()) {
            helper.setBlock(door.at(), ModBlocks.hatch(door.kind(), door.direction(), MachineTier.NONE).get());
        }
        BlockPos signal = signalOf(kind, corner, stop);
        return ShowroomStations.signal(helper, signal, kind == Kind.COLLIDING ? signal.above() : signal.south());
    }

    /** Two Ore Maps in a rig, for the two ores its chunk has the least of. */
    static void maps(GameTestHelper helper, BlockPos corner, int stop) {
        DrillingRigBlockEntity rig = EnergyBalanceTests.at(helper, MultiblockRigs.plantController(corner, Kind.DRILLING, stop), DrillingRigBlockEntity.class);
        int middle = MultiblockRigs.plantSide(Kind.DRILLING, stop) / 2;
        List<ChunkOres.Ore> ores = ChunkOres.under(helper.getLevel(), new ChunkPos(helper.absolutePos(corner.offset(middle, 0, middle))));
        for (int index = 0; index < Math.min(2, ores.size()); index++) {
            rig.maps().setStackInSlot(index, OreMapItem.of(ores.get(ores.size() - 1 - index).recipe().value().results().getFirst().getItem()));
        }
    }

    /** Over four sources of water in the ground, which never run dry; what the Refinery boils down is theirs. */
    private void pump(GameTestHelper helper, UUID showroom) {
        List<BlockPos> pool = new ArrayList<>();
        BlockPos.betweenClosed(PUMP.offset(1, -1, 0), PUMP.offset(2, -1, 1)).forEach(at -> pool.add(at.immutable()));
        WorldMachineRigs.pool(helper, PUMP, pool, Blocks.WATER);
        helper.setBlock(PUMP, ModBlocks.PUMP.get());
        ShowroomStations.send(pad(helper, PUMP.above(), Direction.DOWN, network), WATER, TransferKind.FLUID);
        ShowroomStations.take(pad(helper, PUMP.west(), Direction.EAST, showroom), ShowroomStations.POWER, TransferKind.ENERGY, 0);
    }

    /** A Crystal Charger set to empty what it gets, a pad on top for the crystals both ways and the power out. */
    private void discharger(GameTestHelper helper) {
        ShowroomStations.stock(ShowroomStations.chest(helper, CRYSTAL_CHEST), 0, 54, () -> FluxCrystalItem.withEnergy(
                ModItems.DARMSTADTIUM_FLUX_CRYSTAL.toStack(), 1, ModItems.DARMSTADTIUM_FLUX_CRYSTAL.get().capacity()));
        ShowroomStations.send(pad(helper, CRYSTAL_CHEST.south(), Direction.NORTH, network), CRYSTALS, TransferKind.ITEM);
        CrystalChargerBlockEntity charger = ShowroomStations.machine(helper, DISCHARGER, ModBlocks.CRYSTAL_CHARGER.get(),
                CrystalChargerBlockEntity.class);
        charger.toggleMode();
        charger.sideConfig().set(TransferKind.ITEM, RelativeSide.TOP, IoMode.BOTH);
        charger.sideConfig().set(TransferKind.ENERGY, RelativeSide.TOP, IoMode.OUTPUT);
        charger.invalidateCapabilitiesOnSideChange();
        PadFace top = pad(helper, DISCHARGER.above(), Direction.DOWN, network);
        ShowroomStations.take(top, CRYSTALS, TransferKind.ITEM, 0);
        ShowroomStations.send(top, PRODUCTS, TransferKind.ITEM);
        ShowroomStations.send(top, RING_POWER, TransferKind.ENERGY);
    }

    /** A block of casing no door is in: the back of the top course, the back of the derrick's floor, the box's front edge. */
    private static BlockPos signalOf(Kind kind, BlockPos corner, int stop) {
        int side = MultiblockRigs.plantSide(kind, stop);
        return switch (kind) {
            case DRILLING -> corner.offset(1, 0, side - 1);
            case COLLIDING -> corner.offset(side / 2 + 1, MultiblockRigs.plantTall(kind, stop) - 1, 0);
            default -> corner.offset(side / 2, MultiblockRigs.plantTall(kind, stop) - 1, side - 1);
        };
    }

    /** What goes from one plant to the next, and what each hands on. */
    private void roads(GameTestHelper helper, UUID showroom) {
        MultiblockRigs.PlantHatches chamber = MultiblockRigs.PlantHatches.of(CORNERS.get(Kind.GROWING), Kind.GROWING, STOP);
        MultiblockRigs.PlantHatches refinery = MultiblockRigs.PlantHatches.of(CORNERS.get(Kind.REFINING), Kind.REFINING, STOP);
        MultiblockRigs.PlantHatches reactor = MultiblockRigs.PlantHatches.of(CORNERS.get(Kind.REACTING), Kind.REACTING, STOP);
        MultiblockRigs.PlantHatches rig = MultiblockRigs.PlantHatches.of(CORNERS.get(Kind.DRILLING), Kind.DRILLING, STOP);
        MultiblockRigs.PlantHatches ring = MultiblockRigs.PlantHatches.of(CORNERS.get(Kind.COLLIDING), Kind.COLLIDING, STOP);

        ShowroomStations.take(at(helper, chamber.itemIn(), chamber.inAway(), network), SEEDS, TransferKind.ITEM, ShowroomStations.KEEP);
        ShowroomStations.take(at(helper, chamber.fluidIn(), chamber.inAway(), showroom), BRINE, TransferKind.FLUID, 0);
        ShowroomStations.take(at(helper, refinery.fluidIn(), refinery.inAway(), network), WATER, TransferKind.FLUID, 0);
        ShowroomStations.take(at(helper, reactor.itemIn(), reactor.inAway(), network), CLAY, TransferKind.ITEM, ShowroomStations.KEEP);
        ShowroomStations.send(at(helper, reactor.fluidOut(), reactor.outAway(), network), MUD, TransferKind.FLUID);
        ShowroomStations.take(at(helper, rig.fluidIn(), rig.inAway(), network), MUD, TransferKind.FLUID, 0);
        ShowroomStations.take(at(helper, ring.itemIn(), ring.inAway(), network), METALS, TransferKind.ITEM, ShowroomStations.KEEP);
        for (MultiblockRigs.PlantHatches plant : List.of(chamber, refinery, rig, ring)) {
            ShowroomStations.send(at(helper, plant.itemOut(), plant.outAway(), network), PRODUCTS, TransferKind.ITEM);
        }
    }

    private void chests(GameTestHelper helper) {
        IItemHandler seeds = ShowroomStations.chest(helper, SEED_CHEST);
        ShowroomStations.stock(seeds, 0, 14, () -> new ItemStack(Items.QUARTZ, 64));
        ShowroomStations.stock(seeds, 14, 54, () -> new ItemStack(Items.SAND, 64));
        ShowroomStations.stock(ShowroomStations.chest(helper, CLAY_CHEST), 0, 54, () -> new ItemStack(Items.CLAY_BALL, 64));
        IItemHandler metals = ShowroomStations.chest(helper, METAL_CHEST);
        ShowroomStations.stock(metals, 0, 27, () -> new ItemStack(ModOres.LEAD.ingot().get(), 64));
        ShowroomStations.stock(metals, 27, 54, () -> new ItemStack(ModOres.NICKEL.ingot().get(), 64));
        ShowroomStations.send(pad(helper, SEED_CHEST.south(), Direction.NORTH, network), SEEDS, TransferKind.ITEM);
        ShowroomStations.send(pad(helper, CLAY_CHEST.south(), Direction.NORTH, network), CLAY, TransferKind.ITEM);
        ShowroomStations.send(pad(helper, METAL_CHEST.south(), Direction.NORTH, network), METALS, TransferKind.ITEM);
        ShowroomStations.chest(helper, PRODUCT_CHEST);
        ShowroomStations.take(pad(helper, PRODUCT_CHEST.south(), Direction.NORTH, network), PRODUCTS, TransferKind.ITEM, 0);
    }

    /** The pad on a door's outside. */
    private PadFace at(GameTestHelper helper, BlockPos door, Direction away, @Nullable UUID on) {
        return pad(helper, door.relative(away), away.getOpposite(), on);
    }

    private PadFace pad(GameTestHelper helper, BlockPos at, Direction towards, @Nullable UUID on) {
        PadFace face = ShowroomStations.pad(helper, at, towards, on);
        pads.add(face);
        return face;
    }

    @Override
    String report() {
        ParticleColliderBlockEntity ring = EnergyBalanceTests.at(helper(),
                MultiblockRigs.plantController(CORNERS.get(Kind.COLLIDING), Kind.COLLIDING, STOP), ParticleColliderBlockEntity.class);
        return watch.report() + String.format(Locale.ROOT, "; the collider holds %,d FE, a batch of %d, %.0f %% done, its particle:"
                + " %s, saying %s and %s", ring.energyStorage().stored(), ring.lot(), 100 * ring.progressFraction(), ring.particle(),
                ring.halt(), ring.note());
    }

    @Override
    @Nullable String fault() {
        GameTestHelper helper = helper();
        long now = helper.getLevel().getGameTime();
        CORNERS.forEach((kind, corner) -> {
            ChemicalPlantBlockEntity plant = EnergyBalanceTests.at(helper, MultiblockRigs.plantController(corner, kind, STOP),
                    ChemicalPlantBlockEntity.class);
            String name = plant.getBlockState().getBlock().getName().getString();
            watch.stands(name, plant, now);
            watch.lit(name, helper, lamps.get(kind), now);
        });
        watch.see("every pad of the plants in reach", !pads.isEmpty() && pads.stream().allMatch(PadFace::inReach), now);
        IItemHandler products = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(PRODUCT_CHEST), null);
        watch.see("salt of the Refinery in the chest", products != null && ShowroomStations.holds(products, ModOres.SALT.get()), now);
        watch.see("quartz of the Growth Chamber in the chest", products != null && ShowroomStations.holds(products, Items.QUARTZ), now);
        watch.see("an ore of the Drilling Rig in the chest", products != null && helper.getLevel().getRecipeManager()
                .getAllRecipesFor(ChemicalRecipe.Kind.DRILLING.type()).stream().map(holder -> holder.value().results().getFirst().getItem())
                .filter(item -> item != Items.QUARTZ).anyMatch(item -> ShowroomStations.holds(products, item)), now);
        watch.see("Darmstadtium of the Particle Collider in the chest",
                products != null && ShowroomStations.holds(products, ModItems.DARMSTADTIUM_INGOT.get()), now);
        return watch.missing(now);
    }

    @Override
    void clear() {
        pads.clear();
        lamps.clear();
        UUID gone = network;
        network = null;
        if (gone != null) {
            LogicPadTests.manager(helper()).delete(gone, LogicPadTests.testPlayer(helper(), "showroom", 2));
        }
    }
}
