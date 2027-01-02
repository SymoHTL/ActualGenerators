package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.storage.DepotBlockEntity;
import dev.symo.actualgenerators.storage.DepotStock;
import dev.symo.actualgenerators.storage.FluidLayer;
import dev.symo.actualgenerators.storage.FluxVaultBlockEntity;
import dev.symo.actualgenerators.storage.ItemFamily;
import dev.symo.actualgenerators.storage.StoreAddOn;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import dev.symo.actualgenerators.storage.StratumTankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Whole stores as this version leaves them in a world, written down for later ones to stand up again
 * ({@link StoresOfBeforeTests}). What a store holds is in many blocks at once and its room comes out of their number,
 * so a later version may cut it although it reads every single block right ({@link SavesOfBeforeTests}).
 *
 * <p>Written by {@code ./gradlew runGameTestServer -Precordsaves=<name>} into {@code saves_of_before/standing/<name>.nbt}:
 * for each store its blocks as a building, where its near corner stood and what was in it.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class StandingStores {
    static final String FOLDER = "standing";
    static final String STORES = "Stores";
    static final String CONTROLLER = "Controller";
    static final String CORNER = "Corner";
    static final String SIZE = "Size";
    static final String BUILDING = "Building";
    static final String HOLDS = "Holds";

    private static final String FILE = System.getProperty("actualgenerators.recordSaves", "");
    /** Where each of the three stands in the largest template. */
    static final BlockPos VAULT = new BlockPos(0, 1, 0);
    static final BlockPos TANK = new BlockPos(11, 1, 0);
    static final BlockPos DEPOT = new BlockPos(18, 1, 0);

    private StandingStores() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        if (!FILE.isEmpty()) {
            event.register(StandingStores.class);
        }
    }

    /** A 9 wide vault full of charge, a 5 wide tank full of two fluids, and a 5 wide Depot with Crates filled to the top, with the add-ons each takes. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = "field", timeoutTicks = 200)
    public static void threeStoresAreWrittenDown(GameTestHelper helper) {
        StoreRigs.Store vault = StoreRigs.vault(helper, VAULT, 9);
        StoreRigs.Store tank = StoreRigs.tank(helper, TANK, 5).with(StoreAddOn.VOID);
        StoreRigs.Store depot = StoreRigs.depot(helper, DEPOT, 5).with(StoreAddOn.values());
        vault.inside().forEach(rack -> StoreRigs.rack(helper, rack.immutable(), 0));
        depot.inside().forEach(crate -> StoreRigs.crate(helper, crate.immutable(), ItemStack.EMPTY, 0));
        vault.lay(HatchKind.ENERGY);
        tank.lay(HatchKind.FLUID);
        depot.lay(HatchKind.ITEM);
        helper.startSequence()
                .thenExecuteAfter(20, () -> {
                    vault.vault().energyStorage().setEnergy(vault.vault().energyStorage().capacity());
                    int lava = 5_500_000;
                    helper.assertValueEqual(tank.tank().tank().fill(new FluidStack(Fluids.LAVA, lava), FluidAction.EXECUTE), lava, "the rig: lava that went in");
                    tank.tank().tank().fill(new FluidStack(Fluids.WATER, Integer.MAX_VALUE), FluidAction.EXECUTE);
                    helper.assertValueEqual(tank.tank().tank().room(), 0L, "the rig: room left in the tank");
                    put(helper, depot, Items.IRON_INGOT, 300_000);
                    put(helper, depot, Items.IRON_BLOCK, 1_000);
                    put(helper, depot, Items.IRON_NUGGET, 7);
                    put(helper, depot, Items.REDSTONE, 64_000);
                    put(helper, depot, Items.REDSTONE_BLOCK, 500);
                    put(helper, depot, Items.COBBLESTONE, 120_000);
                    put(helper, depot, Items.DIAMOND_PICKAXE, 1);
                })
                .thenExecuteAfter(20, () -> write(helper, vault, tank, depot))
                .thenSucceed();
    }

    private static void put(GameTestHelper helper, StoreRigs.Store depot, Item item, int count) {
        helper.assertValueEqual(depot.depot().stock().insert(new ItemStack(item), count, false), count, "the rig: " + item + " that went in");
    }

    /** Stores as they stand, each as {@link #stand} takes it. */
    static ListTag written(GameTestHelper helper, StoreRigs.Store... stores) {
        ServerLevel level = helper.getLevel();
        ListTag all = new ListTag();
        for (StoreRigs.Store store : stores) {
            StructureTemplate building = new StructureTemplate();
            BlockPos corner = helper.absolutePos(store.corner());
            building.fillFromWorld(level, corner, new Vec3i(store.size(), store.size(), store.size()), false, null);
            CompoundTag one = new CompoundTag();
            one.putString(CONTROLLER, BuiltInRegistries.BLOCK.getKey(store.controller()).toString());
            one.putLong(CORNER, corner.asLong());
            one.putInt(SIZE, store.size());
            one.put(BUILDING, building.save(new CompoundTag()));
            CompoundTag holds = new CompoundTag();
            holds(store.at(StoreBlockEntity.class)).forEach(holds::putLong);
            one.put(HOLDS, holds);
            all.add(one);
        }
        return all;
    }

    private static void write(GameTestHelper helper, StoreRigs.Store... stores) {
        CompoundTag whole = new CompoundTag();
        NbtUtils.addCurrentDataVersion(whole);
        whole.put(STORES, written(helper, stores));
        Path samples = Path.of(FILE);
        Path file = samples.resolveSibling(FOLDER).resolve(samples.getFileName());
        try {
            Files.createDirectories(file.getParent());
            NbtIo.writeCompressed(whole, file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** What is in a store, by name: FE, millibuckets of each fluid, and of each kind of item its smallest form. */
    static Map<String, Long> holds(StoreBlockEntity store) {
        Map<String, Long> holds = new TreeMap<>();
        switch (store) {
            case FluxVaultBlockEntity vault -> holds.put("FE", vault.energyStorage().stored());
            case StratumTankBlockEntity tank -> {
                for (FluidLayer layer : tank.tank().layers()) {
                    holds.merge(BuiltInRegistries.FLUID.getKey(layer.fluid().getFluid()).toString(), layer.amount(), Long::sum);
                }
            }
            case DepotBlockEntity depot -> {
                for (DepotStock.Holding holding : depot.stock().holdings()) {
                    // Whether it counts the forms of a metal as one or not, here they are.
                    ItemFamily kind = ItemFamily.of((ServerLevel) depot.getLevel(), holding.family().forms().getFirst());
                    String smallest = BuiltInRegistries.ITEM.getKey(kind.forms().getFirst().getItem()).toString();
                    holds.merge(smallest, holding.count() * kind.unit(kind.formOf(holding.family().forms().getFirst())) + holding.odd(), Long::sum);
                }
            }
            default -> throw new GameTestAssertException("the rig: " + store + " is no store it knows");
        }
        return holds;
    }

    /**
     * Stands one up again with its near corner at a place, as the chunk it was saved in would: every block as it was,
     * and every block entity out of its save. What a save knows by its place in the world is moved along.
     */
    static StoreRigs.Store stand(GameTestHelper helper, CompoundTag one, BlockPos corner) {
        ServerLevel level = helper.getLevel();
        BlockPos to = helper.absolutePos(corner);
        BlockPos moved = to.subtract(BlockPos.of(one.getLong(CORNER)));
        CompoundTag building = one.getCompound(BUILDING);
        ListTag palette = building.getList("palette", Tag.TAG_COMPOUND);
        ListTag blocks = building.getList("blocks", Tag.TAG_COMPOUND);
        for (Tag entry : blocks) {
            CompoundTag block = (CompoundTag) entry;
            level.setBlock(at(to, block), state(palette, block), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        for (Tag entry : blocks) {
            CompoundTag block = (CompoundTag) entry;
            if (block.contains("nbt")) {
                BlockPos pos = at(to, block);
                level.removeBlockEntity(pos);
                CompoundTag saved = block.getCompound("nbt").copy();
                move(saved, moved);
                BlockEntity entity = BlockEntity.loadStatic(pos, state(palette, block), saved, level.registryAccess());
                helper.assertTrue(entity != null, saved.getString("id") + " of an older save does not load (the log has why)");
                level.setBlockEntity(entity);
            }
        }
        Block controller = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(one.getString(CONTROLLER)));
        return new StoreRigs.Store(helper, corner, controller, one.getInt(SIZE), null);
    }

    private static BlockPos at(BlockPos corner, CompoundTag block) {
        ListTag pos = block.getList("pos", Tag.TAG_INT);
        return corner.offset(pos.getInt(0), pos.getInt(1), pos.getInt(2));
    }

    private static BlockState state(ListTag palette, CompoundTag block) {
        return NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), palette.getCompound(block.getInt("state")));
    }

    /** The places in a store's save: its box, its hatches and its add-ons in the controller's, the controller in a hatch's and the store in an add-on's. */
    private static void move(CompoundTag saved, BlockPos by) {
        for (String key : saved.getAllKeys().toArray(String[]::new)) {
            Tag tag = saved.get(key);
            if (key.equals("Structure") && tag instanceof CompoundTag box) {
                move(box, by);
            } else if (key.equals("AddOnsAtWork") && tag instanceof CompoundTag places) {
                places.getAllKeys().forEach(kind -> places.putLong(kind, BlockPos.of(places.getLong(kind)).offset(by).asLong()));
            } else if (tag instanceof LongTag place && Set.of("Controller", "Store", "Min", "Max").contains(key)) {
                saved.putLong(key, BlockPos.of(place.getAsLong()).offset(by).asLong());
            } else if (tag instanceof LongArrayTag places && Set.of("Hatches", "Redstone", "AddOns", "Opened", "HalfDown", "LastFloor").contains(key)) {
                saved.putLongArray(key, Arrays.stream(places.getAsLongArray()).map(place -> BlockPos.of(place).offset(by).asLong()).toArray());
            }
        }
    }
}
