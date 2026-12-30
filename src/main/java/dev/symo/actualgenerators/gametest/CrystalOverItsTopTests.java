package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.item.FluxCouplerItem;
import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.item.gear.Gear;
import dev.symo.actualgenerators.item.gear.GearPower;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.CrystalChargerBlockEntity;
import dev.symo.actualgenerators.storage.FluxRackBlockEntity;
import dev.symo.actualgenerators.storage.FluxVaultBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A server turns down what a Flux Crystal holds, and every full one in the world has more on it than its kind holds now. That
 * is the player's to use up: whoever takes from it gets all of it, nobody puts more in, and no FE is made or lost on the way.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class CrystalOverItsTopTests {
    private static final String PLATFORM = "platform";
    private static final String ARENA = "arena";
    private static final BlockPos MACHINE = new BlockPos(2, 1, 2);
    private static final int CELLS = FluxRackBlockEntity.CELLS;
    private static final int STANDS = 5;

    private CrystalOverItsTopTests() {
    }

    /** What each kind of crystal holds, the smallest kind first. */
    private static List<ModConfigSpec.LongValue> capacities() {
        return List.of(ServerConfig.LEAD_FLUX_CRYSTAL_CAPACITY, ServerConfig.NICKEL_FLUX_CRYSTAL_CAPACITY, ServerConfig.SILVER_FLUX_CRYSTAL_CAPACITY,
                ServerConfig.LITHIUM_FLUX_CRYSTAL_CAPACITY, ServerConfig.DARMSTADTIUM_FLUX_CRYSTAL_CAPACITY);
    }

    private static void holds(int kind, long capacity) {
        capacities().get(kind).set(capacity);
        ServerConfig.invalidate();
    }

    private static ItemStack coupler(int slot, ItemStack crystal) {
        ItemStack coupler = ModItems.FLUX_COUPLER.toStack();
        FluxCouplerItem.slots(coupler).setStackInSlot(slot, crystal);
        return coupler;
    }

    /** The crystal, and everything it can be in that is an item. */
    private static Map<String, ItemStack> holders(ItemStack crystal) {
        Map<String, ItemStack> holders = new LinkedHashMap<>();
        holders.put("a crystal", crystal.copy());
        for (var entry : ModItems.ITEMS.getEntries()) {
            Item item = entry.get();
            ItemStack gear = new ItemStack(item);
            if (item instanceof Gear kind && kind.slotFor(gear, crystal) >= 0) {
                holders.put(entry.getId().getPath(), GearRigs.fitted(gear, crystal.copy()));
            }
        }
        holders.put("flux_coupler", coupler(FluxCouplerItem.SLOT_WORKING, crystal.copy()));
        return holders;
    }

    private static long energyIn(ItemStack holder) {
        return holder.getItem() instanceof FluxCouplerItem ? FluxCouplerItem.chargeHeld(holder)
                : holder.getItem() instanceof Gear ? GearPower.energy(holder) : FluxCrystalItem.energyOf(holder);
    }

    /** All that reads or writes the charge of a crystal in a bag, for every kind of crystal, with a little too much on it and with very much. */
    @GameTest(template = PLATFORM, batch = "crystals_over_their_top")
    public static void whatIsOnACrystalOverItsTopIsUsedUpAndNoMoreGoesIn(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        List<String> wrong = new ArrayList<>();
        int looked = 0;
        for (int kind = 0; kind < capacities().size(); kind++) {
            long shipped = capacities().get(kind).get();
            for (long[] turned : new long[][]{{shipped, shipped / 4}, {shipped + 7_488_000_000L, shipped}, {Long.MAX_VALUE, 1}}) {
                try {
                    holds(kind, turned[0]);
                    ItemStack full = GearRigs.full(kind);
                    holds(kind, turned[1]);
                    for (var holder : holders(full).entrySet()) {
                        ItemStack stack = holder.getValue();
                        String what = holder.getKey() + " with " + turned[0] + " FE on a crystal of now " + turned[1] + ": ";
                        looked++;
                        if (energyIn(stack) != turned[0]) {
                            wrong.add(what + "says it has " + energyIn(stack));
                        }
                        if (stack.getBarWidth() < 0 || stack.getBarWidth() > Item.MAX_BAR_WIDTH) {
                            wrong.add(what + "its bar is " + stack.getBarWidth() + " of " + Item.MAX_BAR_WIDTH + " wide");
                        }
                        IEnergyStorage door = stack.getCapability(Capabilities.EnergyStorage.ITEM);
                        if (door != null) {
                            int would = door.receiveEnergy(1_000, true);
                            int took = door.receiveEnergy(1_000, false);
                            if (would != 0 || took != 0 || energyIn(stack) != turned[0]) {
                                wrong.add(what + "of 1000 FE a charger offers it would take " + would + ", says it took " + took + " and has " + energyIn(stack));
                            }
                            if (door.getEnergyStored() < 0 || door.getEnergyStored() > door.getMaxEnergyStored()) {
                                wrong.add(what + "tells a charger " + door.getEnergyStored() + " of " + door.getMaxEnergyStored());
                            }
                        }
                        long given = takeSome(player, stack, kind);
                        if (given <= 0 || energyIn(stack) != turned[0] - given) {
                            wrong.add(what + "gave " + given + " and has " + energyIn(stack) + " left");
                        }
                    }
                } finally {
                    holds(kind, shipped);
                }
            }
        }
        helper.assertTrue(looked >= 5 * 3 * 6, "the rig: only " + looked + " crystals and things with one in them were looked at");
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " faults in " + looked + " looks at a crystal over its top: " + wrong.stream().limit(4).toList());
        helper.succeed();
    }

    /** Uses some of what is in it, the way that kind of thing is used; how much came of it. */
    private static long takeSome(ServerPlayer player, ItemStack stack, int kind) {
        if (stack.getItem() instanceof FluxCouplerItem) {
            ItemStack other = GearRigs.crystal(kind == GearRigs.LEAD ? GearRigs.NICKEL : GearRigs.LEAD, 0);
            FluxCouplerItem.run(stack, List.of(other));
            return FluxCrystalItem.energyOf(other);
        }
        if (stack.getItem() instanceof Gear) {
            return GearPower.pay(player, stack, 1_000);
        }
        IEnergyStorage door = stack.getCapability(Capabilities.EnergyStorage.ITEM);
        return door == null ? 0 : door.extractEnergy(1_000, false);
    }

    /** A pile of crystals that hold more together than a number counts is a full coupler, and no empty one. */
    @GameTest(template = PLATFORM, batch = "crystals_past_a_long")
    public static void aCouplerFullPastWhatANumberCountsShowsAFullBar(GameTestHelper helper) {
        long shipped = capacities().getFirst().get();
        try {
            holds(GearRigs.LEAD, Long.MAX_VALUE);
            List<String> wrong = new ArrayList<>();
            // Every size of pile: what an odd number of them adds up to past the largest number is above nothing again by chance.
            for (int count = 1; count <= 64; count++) {
                ItemStack coupler = coupler(FluxCouplerItem.SLOT_INPUT, GearRigs.full(GearRigs.LEAD).copyWithCount(count));
                if (!coupler.isBarVisible() || coupler.getBarWidth() != Item.MAX_BAR_WIDTH) {
                    wrong.add(count + " crystals: " + (coupler.isBarVisible() ? "a bar of " + coupler.getBarWidth() : "no bar"));
                }
            }
            helper.assertTrue(wrong.isEmpty(), "a coupler of full crystals with the largest number there is on each shows no full bar with "
                    + wrong.size() + " sizes of pile: " + wrong.stream().limit(3).toList());
        } finally {
            holds(GearRigs.LEAD, shipped);
        }
        helper.succeed();
    }

    /** So many crystals of the least kind with so many times what one holds on each. */
    private static ItemStack over(int count, int times) {
        ItemStack stack = GearRigs.crystal(GearRigs.LEAD, 0).copyWithCount(count);
        stack.set(ModDataComponents.ENERGY.get(), times * top());
        return stack;
    }

    private static long top() {
        return ModItems.LEAD_FLUX_CRYSTAL.get().capacity();
    }

    /** The Crystal Charger empties them to the last FE, and one that fills leaves them in its slot as they are. */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void aChargerTakesAllOfItOutAndPutsNothingIn(GameTestHelper helper) {
        BlockPos other = MACHINE.east(2);
        long held = 2 * 3 * top();
        helper.startSequence()
                .thenExecute(() -> {
                    CrystalChargerBlockEntity empties = charger(helper, MACHINE);
                    empties.toggleMode();
                    empties.inputHandler().insertItem(0, over(2, 3), false);
                    helper.assertTrue(empties.energyStorage().room() >= held, "the rig: a charger with room for it all");
                    CrystalChargerBlockEntity fills = charger(helper, other);
                    fills.energyStorage().setEnergy(fills.energyStorage().capacity());
                    fills.inputHandler().insertItem(0, over(2, 3), false);
                })
                .thenExecuteAfter(200, () -> {
                    CrystalChargerBlockEntity empties = EnergyBalanceTests.at(helper, MACHINE, CrystalChargerBlockEntity.class);
                    ItemStack out = empties.outputHandler().getStackInSlot(0);
                    helper.assertTrue(out.getCount() == 2 && FluxCrystalItem.energyOf(out) == 0, "two emptied crystals come out, not " + out + " with "
                            + FluxCrystalItem.energyOf(out) + " FE");
                    helper.assertValueEqual(empties.energyStorage().stored(), held, "FE a charger got out of two crystals with three times their top on them");
                    CrystalChargerBlockEntity fills = EnergyBalanceTests.at(helper, other, CrystalChargerBlockEntity.class);
                    ItemStack in = fills.inputHandler().getStackInSlot(0);
                    helper.assertTrue(in.getCount() == 2 && fills.processing().isEmpty() && fills.halt() == Halt.NO_INPUT,
                            "a charger that fills leaves crystals over their top in its slot, not " + in + ", and says " + fills.halt());
                    helper.assertValueEqual(FluxCrystalItem.energyOf(in), 3 * top(), "FE on each of them");
                    helper.assertValueEqual(fills.energyStorage().stored(), fills.energyStorage().capacity(), "FE in the charger that had nothing to fill");
                })
                .thenSucceed();
    }

    private static CrystalChargerBlockEntity charger(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.CRYSTAL_CHARGER.get());
        return EnergyBalanceTests.at(helper, pos, CrystalChargerBlockEntity.class);
    }

    /** A Flux Vault round racks of them takes what it has room for, and gives it back when a wall is gone; the rest stays where it is. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aVaultMovesItAndLosesNothing(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.vault(helper, new BlockPos(1, 1, 1), 5);
        BlockPos wall = rig.inside(1, 0, -1).above();
        for (int place = 0; place < 2; place++) {
            helper.setBlock(rig.inside(place, 0, 0), ModBlocks.FLUX_RACK.get());
            FluxRackBlockEntity rack = EnergyBalanceTests.at(helper, rig.inside(place, 0, 0), FluxRackBlockEntity.class);
            for (int cell = 0; cell < CELLS; cell++) {
                rack.put(cell, over(1, 100));
            }
        }
        rig.lay(HatchKind.ENERGY);
        // More than a vault makes of them, so that some stays on the crystals.
        long all = 2 * CELLS * 100 * top();
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    helper.assertTrue(rig.vault().energyStorage().capacity() < all, "the rig: a vault that holds less than is on its crystals");
                    helper.assertValueEqual(rig.vault().energyStorage().stored(), rig.vault().energyStorage().capacity(), "FE in a vault round eight crystals over their top");
                    helper.assertValueEqual(rig.vault().energyStorage().stored() + onCrystals(helper, rig), all, "FE in the vault and on its crystals");
                    helper.setBlock(wall, Blocks.AIR);
                })
                .thenExecuteAfter(STANDS, () -> {
                    helper.assertValueEqual(inController(helper, rig) + onCrystals(helper, rig), all, "FE in the vault and on its crystals with a wall gone");
                    helper.setBlock(wall, ModBlocks.FLUX_GLASS.get());
                })
                .thenExecuteAfter(STANDS, () -> helper.assertValueEqual(rig.vault().energyStorage().stored() + onCrystals(helper, rig), all,
                        "FE in the vault and on its crystals with the wall back"))
                .thenSucceed();
    }

    private static long inController(GameTestHelper helper, StoreRigs.Store rig) {
        return EnergyBalanceTests.at(helper, rig.controllerPos(), FluxVaultBlockEntity.class).energyStorage().stored();
    }

    private static long onCrystals(GameTestHelper helper, StoreRigs.Store rig) {
        long charge = 0;
        for (int place = 0; place < 2; place++) {
            FluxRackBlockEntity rack = EnergyBalanceTests.at(helper, rig.inside(place, 0, 0), FluxRackBlockEntity.class);
            for (int cell = 0; cell < CELLS; cell++) {
                charge += FluxCrystalItem.energyOf(rack.crystal(cell));
            }
        }
        return charge;
    }
}
