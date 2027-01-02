package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.FluxVaultBlockEntity;
import dev.symo.actualgenerators.storage.ItemFamily;
import dev.symo.actualgenerators.storage.StorageRing;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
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
