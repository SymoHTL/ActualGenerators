package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.DepotStock;
import dev.symo.actualgenerators.storage.FluxVaultBlockEntity;
import dev.symo.actualgenerators.storage.ItemFamily;
import dev.symo.actualgenerators.storage.StorageRing;
import dev.symo.actualgenerators.storage.StoreAddOn;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Stores that an older version filled to their top stand in this one with everything in them, and it stays there
 * whatever room this version gives them: the files {@link StandingStores} wrote back then. A file is only ever added.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class StoresOfBeforeTests {
    private static final String FOLDER = "saves_of_before/" + StandingStores.FOLDER;

    /** Ticks after which a store has looked at a change round it. */
    private static final int LOOKED = 30;

    private StoresOfBeforeTests() {
    }

    /** Every store of every file, three after each other and then out of the save of this version as well. */
    @GameTest(template = "field", timeoutTicks = 600)
    public static void aStoreOfAnOlderVersionStandsWithAllThatWasInIt(GameTestHelper helper) {
        List<CompoundTag> stores = new ArrayList<>();
        files(helper).forEach((file, whole) -> whole.getList(StandingStores.STORES, Tag.TAG_COMPOUND).forEach(one -> {
            ((CompoundTag) one).putString("File", file.substring(file.lastIndexOf('/') + 1));
            stores.add((CompoundTag) one);
        }));
        helper.assertTrue(stores.size() >= 3, "only " + stores.size() + " stores of older versions in " + FOLDER);
        BlockPos corner = new BlockPos(7, 1, 7);
        var sequence = helper.startSequence();
        for (CompoundTag one : stores) {
            String name = one.getString("File") + ": a " + one.getInt(StandingStores.SIZE) + " wide " + one.getString(StandingStores.CONTROLLER) + " ";
            Map<String, Long> held = new TreeMap<>();
            CompoundTag holds = one.getCompound(StandingStores.HOLDS);
            holds.getAllKeys().forEach(key -> held.put(key, holds.getLong(key)));
            StoreRigs.Store[] rig = new StoreRigs.Store[1];
            sequence.thenExecute(() -> {
                        helper.assertFalse(held.isEmpty(), "the rig: " + name + "had nothing in it");
                        rig[0] = StandingStores.stand(helper, one, corner);
                    })
                    .thenExecuteAfter(1, () -> compare(helper, name + "one tick after it was loaded holds", rig[0], held))
                    .thenExecuteAfter(30, () -> compare(helper, name + "that has stood a while holds", rig[0], held))
                    .thenExecute(() -> Saves.reload(helper, rig[0].controllerPos()))
                    .thenExecuteAfter(30, () -> compare(helper, name + "saved by this version and loaded again holds", rig[0], held))
                    .thenExecute(() -> clear(helper, rig[0]))
                    .thenIdle(2);
        }
        sequence.thenSucceed();
    }

    /**
     * A Depot of an older version had all forms of a metal in one Crate. Every piece of it comes out of its front again, without a
     * Compression Add-on, with one that was put in, and with one that was put in and taken out.
     */
    @GameTest(template = "field", timeoutTicks = 600)
    public static void anOldDepotGivesEveryPieceBackWithAndWithoutACompressionAddOn(GameTestHelper helper) {
        List<CompoundTag> depots = new ArrayList<>();
        files(helper).values().forEach(whole -> whole.getList(StandingStores.STORES, Tag.TAG_COMPOUND).forEach(one -> {
            if (((CompoundTag) one).getString(StandingStores.CONTROLLER).endsWith(":depot")) {
                depots.add((CompoundTag) one);
            }
        }));
        helper.assertFalse(depots.isEmpty(), "the rig: no Depot of an older version");
        var sequence = helper.startSequence();
        for (CompoundTag one : depots) {
            for (List<Boolean> steps : List.of(List.<Boolean>of(), List.of(true), List.of(true, false))) {
                String when = " out of an old Depot with the add-on " + (steps.isEmpty() ? "never in it" : steps.size() == 1 ? "in it" : "in it and out of it again");
                StoreRigs.Store[] rig = new StoreRigs.Store[1];
                sequence.thenExecute(() -> rig[0] = StandingStores.stand(helper, one, new BlockPos(7, 1, 7))).thenIdle(LOOKED);
                for (boolean in : steps) {
                    sequence.thenExecute(() -> helper.setBlock(rig[0].addOnPos(StoreAddOn.COMPRESSION),
                            in ? ModBlocks.STORE_ADD_ONS.get(StoreAddOn.COMPRESSION).get() : ModBlocks.MACHINE_CASING.get())).thenIdle(LOOKED);
                }
                sequence.thenExecute(() -> {
                    DepotStock stock = rig[0].depot().stock();
                    helper.assertValueEqual(stock.compresses(), steps.equals(List.of(true)), "the rig: whether it compresses," + when);
                    Map<String, Long> out = new TreeMap<>();
                    Map<Item, Integer> pieces = new LinkedHashMap<>();
                    IItemHandler front = StoreTests.items(helper, rig[0].controllerPos(), Direction.NORTH);
                    boolean more = true;
                    while (more) {
                        more = false;
                        for (int slot = 0; slot < front.getSlots(); slot++) {
                            ItemStack taken = front.extractItem(slot, Integer.MAX_VALUE, false);
                            if (!taken.isEmpty()) {
                                more = true;
                                ItemFamily kind = ItemFamily.of(helper.getLevel(), taken);
                                out.merge(BuiltInRegistries.ITEM.getKey(kind.forms().getFirst().getItem()).toString(), taken.getCount() * kind.unit(kind.formOf(taken)), Long::sum);
                                pieces.merge(taken.getItem(), taken.getCount(), Integer::sum);
                            }
                        }
                    }
                    // With the add-on a door gives whole ingots: what is less than one comes out over the window, or through a Filter.
                    for (DepotStock.Holding holding : List.copyOf(stock.holdings())) {
                        ItemStack small = holding.family().forms().getFirst();
                        int taken = holding.count() <= 0 ? 0 : stock.extract(holding, 0, Integer.MAX_VALUE, false);
                        if (taken > 0) {
                            ItemFamily kind = ItemFamily.of(helper.getLevel(), small);
                            out.merge(BuiltInRegistries.ITEM.getKey(kind.forms().getFirst().getItem()).toString(), taken * kind.unit(kind.formOf(small)), Long::sum);
                            pieces.merge(small.getItem(), taken, Integer::sum);
                        }
                    }
                    Map<String, Long> held = new TreeMap<>();
                    CompoundTag holds = one.getCompound(StandingStores.HOLDS);
                    holds.getAllKeys().forEach(key -> held.put(key, holds.getLong(key)));
                    // Another mod may have a smaller form of it than the file's: both are counted in the smallest there is here.
                    Map<String, Long> smallest = new TreeMap<>();
                    held.forEach((key, count) -> {
                        ItemStack written = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(key)));
                        ItemFamily kind = ItemFamily.of(helper.getLevel(), written);
                        smallest.merge(BuiltInRegistries.ITEM.getKey(kind.forms().getFirst().getItem()).toString(), count * kind.unit(kind.formOf(written)), Long::sum);
                    });
                    helper.assertValueEqual(out, smallest, "everything," + when);
                    helper.assertTrue(pieces.containsKey(Items.IRON_INGOT) && !pieces.containsKey(Items.IRON_BLOCK), "iron comes as ingots," + when + ": " + pieces);
                    helper.assertValueEqual(pieces.getOrDefault(Items.IRON_NUGGET, 0), (int) (held.get("minecraft:iron_nugget") % 9),
                            "nuggets that make no whole ingot," + when);
                    helper.assertValueEqual(stock.emptyCrates(), stock.crateCount(), "empty Crates," + when);
                    clear(helper, rig[0]);
                }).thenIdle(2);
            }
        }
        sequence.thenSucceed();
    }

    /** A tank and a Depot of this version with the add-ons each takes, written down and stood up again elsewhere: each works, and nothing is lost. */
    @GameTest(template = "field", timeoutTicks = 200)
    public static void aStoreStandsAgainWithItsAddOns(GameTestHelper helper) {
        StoreRigs.Store tank = StoreRigs.tank(helper, new BlockPos(1, 1, 1), 5).with(StoreAddOn.VOID);
        StoreRigs.Store depot = StoreRigs.depot(helper, new BlockPos(8, 1, 1), 5).with(StoreAddOn.values());
        depot.inside().forEach(crate -> StoreRigs.crate(helper, crate.immutable(), ItemStack.EMPTY, 0));
        tank.lay(HatchKind.FLUID);
        depot.lay(HatchKind.ITEM);
        Map<StoreRigs.Store, Map<String, Long>> held = new LinkedHashMap<>();
        helper.startSequence()
                .thenExecuteAfter(LOOKED, () -> {
                    tank.tank().tank().fill(new FluidStack(Fluids.LAVA, 12_345), IFluidHandler.FluidAction.EXECUTE);
                    for (Item item : List.of(Items.IRON_NUGGET, Items.IRON_INGOT, Items.IRON_BLOCK, Items.DIRT)) {
                        helper.assertValueEqual(depot.depot().stock().insert(new ItemStack(item), 100, false), 100, "the rig: " + item + " that went in");
                    }
                    depot.addOn(StoreAddOn.VOID).setKeep(777);
                    depot.addOn(StoreAddOn.VOID).setAbove(true);
                    ListTag written = StandingStores.written(helper, tank, depot);
                    held.put(StandingStores.stand(helper, written.getCompound(0), new BlockPos(1, 1, 12)), StandingStores.holds(tank.tank()));
                    held.put(StandingStores.stand(helper, written.getCompound(1), new BlockPos(8, 1, 12)), StandingStores.holds(depot.depot()));
                })
                .thenExecuteAfter(LOOKED, () -> held.forEach((rig, holds) -> {
                    StoreBlockEntity store = rig.at(StoreBlockEntity.class);
                    compare(helper, rig.controller() + " with add-ons that stands again holds", rig, holds);
                    for (StoreAddOn kind : StoreAddOn.values()) {
                        BlockPos at = store.acceptsAddOn(kind) ? helper.absolutePos(rig.addOnPos(kind)) : null;
                        helper.assertValueEqual(String.valueOf(store.placeOf(kind)), String.valueOf(at), "where the " + kind + " Add-on works in " + rig.controller());
                        helper.assertTrue(at == null || rig.addOn(kind).store() == store, "the " + kind + " Add-on of " + rig.controller() + " works for it");
                    }
                    if (rig.controller() == ModBlocks.DEPOT.get()) {
                        helper.assertTrue(rig.addOn(StoreAddOn.VOID).isAbove() && rig.addOn(StoreAddOn.VOID).keep(store) == 777, "what the Void Add-on was set to");
                    }
                }))
                .thenSucceed();
    }

    /**
     * A vault an older version filled further than it has room for now. A rack taken out of it takes with it what it would have taken
     * then and not all there is no room for, and a ring that was round it for a while and was too weak to give it room seals nothing as it
     * goes. Nor is anything sealed where there is less room for another reason, a config that gives less for one. Mutations: {@code olderRoom} always 1,
     * {@code settle} that seals without a ring that left.
     */
    @GameTest(template = "field", timeoutTicks = 400)
    public static void anOldVaultOverItsRoomLosesNoMoreThanItWouldHaveThen(GameTestHelper helper) {
        List<CompoundTag> vaults = new ArrayList<>();
        files(helper).values().forEach(whole -> whole.getList(StandingStores.STORES, Tag.TAG_COMPOUND).forEach(one -> {
            if (((CompoundTag) one).getString(StandingStores.CONTROLLER).endsWith(":flux_vault")) {
                vaults.add((CompoundTag) one);
            }
        }));
        helper.assertFalse(vaults.isEmpty(), "the rig: no vault of an older version");
        var sequence = helper.startSequence();
        for (CompoundTag one : vaults) {
            StoreRigs.Store[] rig = new StoreRigs.Store[1];
            long[] held = new long[1];
            sequence.thenExecute(() -> rig[0] = StandingStores.stand(helper, one, new BlockPos(7, 1, 7)))
                    .thenExecuteAfter(LOOKED, () -> {
                        FluxVaultBlockEntity vault = rig[0].vault();
                        held[0] = vault.held();
                        helper.assertTrue(held[0] > vault.energyStorage().capacity() * 3, "the rig: it holds more than a steel ring gives it room for");
                        helper.destroyBlock(rig[0].inside(0, 0, 0));
                    })
                    .thenExecuteAfter(LOOKED, () -> {
                        FluxVaultBlockEntity vault = rig[0].vault();
                        int left = vault.crystalCount();
                        helper.assertTrue(vault.isFormed() && left > 0 && left == vault.crystals(0), "the rig: it stands, with crystals of one kind: " + left);
                        double then = FluxVaultBlockEntity.crystalWorth(ModItems.fluxCrystals().getFirst().get()) * left * Math.pow(2, left / 200.0);
                        helper.assertTrue(vault.held() >= then * 0.999 && vault.held() < held[0],
                                "FE left once one rack of an old vault is gone: " + vault.held() + ", and the crystals left held " + then + " then");
                        held[0] = vault.held();
                        rig[0].band().forEach(pos -> helper.setBlock(pos, ModBlocks.STORAGE_RINGS.get(StorageRing.STEEL).get()));
                    })
                    .thenExecuteAfter(LOOKED, () -> {
                        helper.assertTrue(rig[0].vault().ring() == StorageRing.STEEL, "the rig: a steel ring is round it");
                        helper.setBlock(rig[0].band().getFirst(), ModBlocks.FLUX_GLASS.get());
                    })
                    .thenExecuteAfter(LOOKED, () -> {
                        keepsAllOpen(helper, rig[0], held[0], "once a steel ring was round it and is gone");
                        Saves.reload(helper, rig[0].controllerPos(), saved -> saved.putDouble("OlderRoom", 1));
                    })
                    .thenExecuteAfter(LOOKED, () -> keepsAllOpen(helper, rig[0], held[0], "that no older version left and no ring"))
                    .thenExecute(() -> clear(helper, rig[0]))
                    .thenIdle(2);
        }
        sequence.thenSucceed();
    }

    /** All of it can be drawn or lies on the crystals that took it while the wall was open. */
    private static void keepsAllOpen(GameTestHelper helper, StoreRigs.Store rig, long held, String which) {
        FluxVaultBlockEntity vault = rig.vault();
        helper.assertTrue(vault.isFormed() && vault.ring() == null, "the rig: it stands without a ring");
        helper.assertValueEqual(vault.sealed(), 0L, "FE sealed in a vault with more than its room " + which);
        helper.assertValueEqual(vault.held() + VaultChargeTests.inRacks(helper, rig), held, "FE in a vault with more than its room " + which);
    }

    private static void compare(GameTestHelper helper, String what, StoreRigs.Store rig, Map<String, Long> held) {
        helper.assertValueEqual(StandingStores.holds(rig.at(StoreBlockEntity.class)), counted(helper, held), what);
    }

    /** The same in the smallest forms of this game: another mod's tiny dust makes nine of every dust a file tells of. */
    private static Map<String, Long> counted(GameTestHelper helper, Map<String, Long> held) {
        Map<String, Long> counted = new TreeMap<>();
        held.forEach((name, count) -> {
            // A vault's charge and a tank's fluids are in the same list, under names no item has.
            ResourceLocation id = ResourceLocation.tryParse(name);
            Item item = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
            if (item == Items.AIR) {
                counted.put(name, count);
                return;
            }
            ItemFamily family = ItemFamily.of(helper.getLevel(), new ItemStack(item));
            counted.merge(BuiltInRegistries.ITEM.getKey(family.forms().getFirst().getItem()).toString(),
                    count * family.unit(family.formOf(new ItemStack(item))), Long::sum);
        });
        return counted;
    }

    private static void clear(GameTestHelper helper, StoreRigs.Store rig) {
        int last = rig.size() - 1;
        helper.setBlock(rig.controllerPos(), Blocks.AIR);
        BlockPos.betweenClosed(rig.corner(), rig.corner().offset(last, last, last)).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
    }

    /** What is in the folder, by file. */
    static Map<String, CompoundTag> files(GameTestHelper helper) {
        Map<String, CompoundTag> files = new TreeMap<>();
        Map<ResourceLocation, Resource> there = helper.getLevel().getServer().getResourceManager()
                .listResources(FOLDER, file -> file.getNamespace().equals(ActualGenerators.MODID));
        there.forEach((file, resource) -> {
            try (InputStream in = resource.open()) {
                files.put(file.getPath(), NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap()));
            } catch (IOException e) {
                throw new GameTestAssertException(file + " is not to be read: " + e.getMessage());
            }
        });
        return files;
    }
}
