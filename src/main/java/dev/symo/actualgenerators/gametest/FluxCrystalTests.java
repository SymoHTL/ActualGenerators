package dev.symo.actualgenerators.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.item.FluxCouplerItem;
import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.item.StackedBar;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.CrystalChargerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Every Flux Crystal there is, found by a walk over the registry: the Lead, the Nickel, the
 * Silver, the Lithium and the Darmstadtium one today.
 *
 * <p>Until 2026-12-18 there was one crystal, and everything that held one asked the class for "the"
 * capacity. What these tests guard is that nothing still does: a crystal is a battery of ITS size
 * and rate in the capability another mod sees, in the Crystal Charger and in the Flux Coupler, and
 * two kinds never merge into one stack or one lot. A crystal added later is walked too, and is red
 * until it has its line in {@link #CONFIG}.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class FluxCrystalTests {
    private static final String EMPTY = "empty";
    private static final String PLATFORM = "platform";

    /** A crystal's own two config values. A crystal with no line here is red. */
    private record Figures(ModConfigSpec.LongValue capacity, ModConfigSpec.IntValue transferRate) {
    }

    private static final Map<String, Figures> CONFIG = Map.of(
            "lead_flux_crystal",
            new Figures(ServerConfig.LEAD_FLUX_CRYSTAL_CAPACITY, ServerConfig.LEAD_FLUX_CRYSTAL_TRANSFER),
            "nickel_flux_crystal",
            new Figures(ServerConfig.NICKEL_FLUX_CRYSTAL_CAPACITY, ServerConfig.NICKEL_FLUX_CRYSTAL_TRANSFER),
            "silver_flux_crystal",
            new Figures(ServerConfig.SILVER_FLUX_CRYSTAL_CAPACITY, ServerConfig.SILVER_FLUX_CRYSTAL_TRANSFER),
            "lithium_flux_crystal",
            new Figures(ServerConfig.LITHIUM_FLUX_CRYSTAL_CAPACITY, ServerConfig.LITHIUM_FLUX_CRYSTAL_TRANSFER),
            "darmstadtium_flux_crystal",
            new Figures(ServerConfig.DARMSTADTIUM_FLUX_CRYSTAL_CAPACITY, ServerConfig.DARMSTADTIUM_FLUX_CRYSTAL_TRANSFER));

    /** The step from one crystal to the next, four times, and what each moves a tick of what it holds. */
    private static final long STEP = 4;
    private static final long TICKS_TO_EMPTY = 100;

    /** Where the chargers of the charger test stand: nine places on each of two floors, none touching another. */
    private static final List<BlockPos> PLACES = places();

    private FluxCrystalTests() {
    }

    /**
     * A crystal holds what its own config section says and moves it at its own rate, in the standard
     * FE item capability too, which is all another mod's charger ever sees of it.
     */
    @GameTest(template = EMPTY)
    public static void everyCrystalIsAnFeBatteryOfItsOwnSizeAndRate(GameTestHelper helper) {
        List<FluxCrystalItem> crystals = crystals();
        long below = 0;
        int rateBelow = 0;
        long madeBelow = 0;
        for (FluxCrystalItem crystal : crystals) {
            String name = name(crystal);
            Figures figures = CONFIG.get(name);
            if (figures == null) {
                throw new GameTestAssertException(name + " is a Flux Crystal with no line in FluxCrystalTests.CONFIG");
            }
            long capacity = figures.capacity().get();
            int rate = figures.transferRate().get();
            check(crystal.capacity() == capacity,
                    name + " holds " + crystal.capacity() + " FE, its config section says " + capacity);
            check(crystal.transferRate() == rate,
                    name + " moves " + crystal.transferRate() + " FE/t, its config section says " + rate);
            check(capacity > below && rate > rateBelow,
                    name + " (" + capacity + " FE, " + rate + " FE/t) is no larger than the crystal below it ("
                            + below + " FE, " + rateBelow + " FE/t)");
            // The ladder, off the values the config ships with, whatever a run has set.
            long made = figures.capacity().getDefault();
            check(madeBelow == 0 || made == madeBelow * STEP,
                    name + " holds " + made + " FE as shipped, not " + STEP + " times the " + madeBelow + " of the crystal below it");
            check(figures.transferRate().getDefault() == made / TICKS_TO_EMPTY,
                    name + " moves " + figures.transferRate().getDefault() + " FE/t as shipped, not a hundredth of its " + made);
            madeBelow = made;
            below = capacity;
            rateBelow = rate;

            ItemStack one = new ItemStack(crystal);
            check(FluxCrystalItem.capacity(one) == capacity,
                    "a stack of " + name + " is said to hold " + FluxCrystalItem.capacity(one) + " FE, not " + capacity);
            check(FluxCrystalItem.transferRate(one) == rate,
                    "a stack of " + name + " is said to move " + FluxCrystalItem.transferRate(one) + " FE/t, not " + rate);

            IEnergyStorage battery = one.getCapability(Capabilities.EnergyStorage.ITEM);
            if (battery == null) {
                throw new GameTestAssertException(name + " does not offer the standard FE item capability");
            }
            long shown = Math.min(capacity, Integer.MAX_VALUE);
            check(battery.getMaxEnergyStored() == shown,
                    name + " offers a battery of " + battery.getMaxEnergyStored() + " FE, not its own " + shown);
            long expected = Math.min(rate, capacity);
            int accepted = battery.receiveEnergy(Integer.MAX_VALUE, false);
            check(accepted == expected,
                    name + " took " + accepted + " FE in one call, its own rate gives " + expected);
            check(FluxCrystalItem.energyOf(one) == accepted,
                    name + " took " + accepted + " FE and holds " + FluxCrystalItem.energyOf(one));
            int given = battery.extractEnergy(Integer.MAX_VALUE, false);
            check(given == accepted && FluxCrystalItem.energyOf(one) == 0,
                    name + " gave back " + given + " of the " + accepted + " FE it took");

            check(new ItemStack(crystal, 2).getCapability(Capabilities.EnergyStorage.ITEM) == null,
                    "a stack of two " + name + " charges as though it were one crystal");

            // Past the top: the charge stops at this crystal's own size, never at another's.
            ItemStack over = new ItemStack(crystal);
            FluxCrystalItem.setEnergy(over, Long.MAX_VALUE);
            check(FluxCrystalItem.energyOf(over) == capacity,
                    name + " set past its top holds " + FluxCrystalItem.energyOf(over) + " FE, not " + capacity);

            ItemStack full = FluxCrystalItem.withEnergy(one, 1, capacity);
            ItemStack fullToo = FluxCrystalItem.withEnergy(one, 1, capacity);
            check(ItemStack.isSameItemSameComponents(full, fullToo), "two full " + name + " do not stack");
            check(ItemStack.isSameItemSameComponents(one, new ItemStack(crystal)), "two empty " + name + " do not stack");
            check(!ItemStack.isSameItemSameComponents(one, full), "a full and an empty " + name + " stack");

            ItemStack back = OversizedStacks.read(
                    OversizedStacks.write(full, helper.getLevel().registryAccess()), helper.getLevel().registryAccess());
            check(ItemStack.isSameItemSameComponents(back, full) && FluxCrystalItem.energyOf(back) == capacity,
                    "a full " + name + " came back from a save holding " + FluxCrystalItem.energyOf(back) + " FE");
        }
        // No two kinds are one stack, whatever they hold.
        for (FluxCrystalItem one : crystals) {
            for (FluxCrystalItem other : crystals) {
                if (one != other) {
                    check(!ItemStack.isSameItemSameComponents(new ItemStack(one), new ItemStack(other)),
                            name(one) + " and " + name(other) + " stack");
                }
            }
        }
        helper.succeed();
    }

    /**
     */
    @GameTest(template = EMPTY)
    public static void noBarLiesOnTheNumberOfAStack(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int seen = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack one = new ItemStack(item);
            if (!BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(ActualGenerators.MODID) || one.getMaxStackSize() == 1 || !one.isBarVisible()) {
                continue;
            }
            seen++;
            if (one.copyWithCount(2).isBarVisible()) {
                wrong.add(item + " has its bar on the number of a stack");
            }
            if (!(item instanceof StackedBar)) {
                wrong.add(item + " stacks, has a bar and nothing draws it on a stack");
            }
        }
        if (StackedBar.TOP + StackedBar.HEIGHT > StackedBar.NUMBER_TOP) {
            wrong.add("the bar of a stack reaches into its number");
        }
        helper.assertValueEqual(seen, crystals().size(), "items that stack and have a bar");
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + String.join("; ", wrong));
        helper.succeed();
    }

    /**
     */
    @GameTest(template = EMPTY)
    public static void aStackHasADarkFootUnderItsNumber(GameTestHelper helper) {
        for (FluxCrystalItem crystal : crystals()) {
            String name = name(crystal);
            ItemStack one = new ItemStack(crystal);
            JsonObject model = PadLookTests.json("models/item/" + name + ".json");
            String property = StackedBar.STACKED.toString();
            check(picked(model, property, StackedBar.stacked(one)) == null, "one " + name + " is not drawn as itself");
            for (int count : new int[]{2, one.getMaxStackSize()}) {
                String drawn = picked(model, property, StackedBar.stacked(one.copyWithCount(count)));
                String stack = ActualGenerators.MODID + ":item/flux_crystal/stack_" + name;
                check(stack.equals(drawn), count + " of the " + name + " are drawn as " + drawn);
                check(stack.equals(PadLookTests.json("models/" + stack.substring(stack.indexOf(':') + 1) + ".json")
                        .getAsJsonObject("textures").get("layer0").getAsString()), "a stack of the " + name + " wears another texture than its own");
                check(StackedBar.stacked(StackedBar.picture(one, count)) == 1, "a window that writes " + count + " on a " + name + " draws one");
            }
            check(StackedBar.picture(one, 1) == one, "a window that shows one " + name + " draws a stack");

            java.awt.image.BufferedImage single = PadLookTests.image("textures/item/" + name + ".png");
            java.awt.image.BufferedImage stacked = PadLookTests.image("textures/item/flux_crystal/stack_" + name + ".png");
            int darker = 0;
            for (int y = 0; y < single.getHeight(); y++) {
                for (int x = 0; x < single.getWidth(); x++) {
                    java.awt.Color was = new java.awt.Color(single.getRGB(x, y), true);
                    java.awt.Color is = new java.awt.Color(stacked.getRGB(x, y), true);
                    if (!was.equals(is)) {
                        check(y >= StackedBar.NUMBER_TOP && was.getAlpha() == is.getAlpha() && is.getGreen() * 2 < was.getGreen(),
                                "the pixel " + x + ", " + y + " of a stack of the " + name + " is " + is + ", one has " + was);
                        darker++;
                    }
                }
            }
            check(darker >= 15, "only " + darker + " pixels of the foot of a stack of the " + name + " are dark");
        }
        helper.succeed();
    }

    /**
     * The Crystal Charger fills every crystal to its own top and empties it to nothing, the buffer
     * paying and getting exactly what the crystals gained and gave.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void theChargerFillsEveryCrystalToItsOwnTopAndEmptiesIt(GameTestHelper helper) {
        List<FluxCrystalItem> crystals = crystals();
        int count = 4;
        long missing = 5_001;
        long carried = 20_000;
        if (crystals.size() * 2 > PLACES.size()) {
            throw new GameTestAssertException(crystals.size() + " Flux Crystals and room for "
                    + PLACES.size() / 2 + " on the platform: give this test more places");
        }
        helper.startSequence()
                .thenExecute(() -> {
                    for (int index = 0; index < crystals.size(); index++) {
                        FluxCrystalItem crystal = crystals.get(index);
                        // Nearly full to start with, so the lot finishes inside the charger's own buffer.
                        CrystalChargerBlockEntity filling = place(helper, PLACES.get(index * 2));
                        filling.energyStorage().setEnergy(filling.energyStorage().getMaxEnergyStored());
                        filling.inputHandler().insertItem(0, FluxCrystalItem.withEnergy(
                                new ItemStack(crystal), count, crystal.capacity() - missing), false);

                        CrystalChargerBlockEntity emptying = place(helper, PLACES.get(index * 2 + 1));
                        emptying.toggleMode();
                        emptying.energyStorage().setEnergy(0);
                        emptying.inputHandler().insertItem(0, FluxCrystalItem.withEnergy(
                                new ItemStack(crystal), count, carried), false);
                    }
                })
                .thenIdle(200)
                .thenExecute(() -> {
                    for (int index = 0; index < crystals.size(); index++) {
                        FluxCrystalItem crystal = crystals.get(index);
                        String name = name(crystal);

                        CrystalChargerBlockEntity filling = charger(helper, PLACES.get(index * 2));
                        ItemStack filled = filling.outputHandler().getStackInSlot(0);
                        check(filled.is(crystal) && filled.getCount() == count,
                                count + " " + name + " went into a charger and " + filled + " came out");
                        check(FluxCrystalItem.energyOf(filled) == crystal.capacity(),
                                "a charged " + name + " holds " + FluxCrystalItem.energyOf(filled)
                                        + " FE, its own top is " + crystal.capacity());
                        long spent = filling.energyStorage().capacity() - filling.energyStorage().stored();
                        check(spent == missing * count,
                                "the charger paid " + spent + " FE for " + count + " " + name
                                        + " that were " + missing + " FE short each");

                        CrystalChargerBlockEntity emptying = charger(helper, PLACES.get(index * 2 + 1));
                        ItemStack emptied = emptying.outputHandler().getStackInSlot(0);
                        check(emptied.is(crystal) && emptied.getCount() == count,
                                count + " " + name + " went into a discharger and " + emptied + " came out");
                        check(FluxCrystalItem.energyOf(emptied) == 0,
                                "an emptied " + name + " still holds " + FluxCrystalItem.energyOf(emptied) + " FE");
                        check(emptying.energyStorage().stored() == carried * count,
                                "the discharger got " + emptying.energyStorage().stored() + " FE out of " + count
                                        + " " + name + " carrying " + carried + " FE each");
                    }
                })
                .thenSucceed();
    }

    /**
     * A lot is crystals of one kind: with finished crystals of another kind in the output slot the
     * charger waits for room and says so, and what stands in its input keeps its charge.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void aChargerWithAnotherKindInItsOutputWaitsForRoom(GameTestHelper helper) {
        List<FluxCrystalItem> crystals = crystals();
        FluxCrystalItem first = crystals.get(1);
        FluxCrystalItem second = crystals.get(0);
        long missing = 5_001;
        BlockPos at = PLACES.get(4);
        helper.startSequence()
                .thenExecute(() -> {
                    CrystalChargerBlockEntity machine = place(helper, at);
                    machine.energyStorage().setEnergy(machine.energyStorage().getMaxEnergyStored());
                    machine.inputHandler().insertItem(0,
                            FluxCrystalItem.withEnergy(new ItemStack(first), 1, first.capacity() - missing), false);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    CrystalChargerBlockEntity machine = charger(helper, at);
                    check(machine.outputHandler().getStackInSlot(0).is(first),
                            "the first crystal should be done and in the output, which holds "
                                    + machine.outputHandler().getStackInSlot(0));
                    machine.inputHandler().insertItem(0,
                            FluxCrystalItem.withEnergy(new ItemStack(second), 1, second.capacity() - missing), false);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    CrystalChargerBlockEntity machine = charger(helper, at);
                    ItemStack output = machine.outputHandler().getStackInSlot(0);
                    ItemStack input = machine.inputHandler().getStackInSlot(0);
                    check(output.is(first) && output.getCount() == 1,
                            "a " + name(second) + " was charged into an output holding a " + name(first)
                                    + ", which now holds " + output);
                    check(input.is(second) && input.getCount() == 1
                                    && FluxCrystalItem.energyOf(input) == second.capacity() - missing,
                            "the " + name(second) + " waiting for room is " + input + " holding "
                                    + FluxCrystalItem.energyOf(input) + " FE");
                    check(machine.processing().isEmpty(), "a crystal was taken in with no room to put it down");
                    check(machine.halt() == Halt.NO_ROOM,
                            "a charger whose output holds another kind of crystal says " + machine.halt());
                })
                .thenSucceed();
    }

    /**
     * The Flux Coupler hands out charge at the rate of the crystal it draws on, whichever that is,
     * and retires its empty as the crystal it was.
     */
    @GameTest(template = EMPTY)
    public static void theCouplerDrawsOnEveryCrystalAtThatCrystalsRate(GameTestHelper helper) {
        List<FluxCrystalItem> crystals = crystals();
        // The gear is the largest crystal, empty: it takes whatever a pass can hand over.
        FluxCrystalItem largest = crystals.get(crystals.size() - 1);
        for (FluxCrystalItem crystal : crystals) {
            String name = name(crystal);
            ItemStack coupler = ModItems.FLUX_COUPLER.toStack();
            IItemHandlerModifiable slots = FluxCouplerItem.slots(coupler);
            slots.setStackInSlot(FluxCouplerItem.SLOT_INPUT,
                    FluxCrystalItem.withEnergy(new ItemStack(crystal), 1, crystal.capacity()));

            check(FluxCouplerItem.baseRatePerTick(coupler) == crystal.transferRate(),
                    "a coupler drawing on a " + name + " quotes " + FluxCouplerItem.baseRatePerTick(coupler)
                            + " FE/t, the crystal's own rate is " + crystal.transferRate());
            check(FluxCouplerItem.chargeCapacity(coupler) == crystal.capacity(),
                    "a coupler holding one " + name + " says it holds up to "
                            + FluxCouplerItem.chargeCapacity(coupler) + " FE, not " + crystal.capacity());

            long pass = Math.min((long) FluxCouplerItem.ratePerTick(coupler) * FluxCouplerItem.intervalTicks(),
                    crystal.capacity());
            ItemStack gear = new ItemStack(largest);
            FluxCouplerItem.run(coupler, List.of(gear));
            check(FluxCrystalItem.energyOf(gear) == pass,
                    "one pass out of a " + name + " handed over " + FluxCrystalItem.energyOf(gear)
                            + " FE, its rate gives " + pass);
            check(FluxCouplerItem.chargeHeld(coupler) == crystal.capacity() - pass,
                    "after it the coupler holds " + FluxCouplerItem.chargeHeld(coupler) + " FE of the "
                            + name + "'s " + crystal.capacity());

            // Down to nothing: the empty in the output slot is the crystal that went in.
            ItemStack drained = ModItems.FLUX_COUPLER.toStack();
            FluxCouplerItem.slots(drained).setStackInSlot(FluxCouplerItem.SLOT_INPUT,
                    FluxCrystalItem.withEnergy(new ItemStack(crystal), 1, 1_000));
            FluxCouplerItem.run(drained, List.of(new ItemStack(largest)));
            ItemStack retired = FluxCouplerItem.slots(drained).getStackInSlot(FluxCouplerItem.SLOT_OUTPUT);
            check(retired.is(crystal) && retired.getCount() == 1 && FluxCrystalItem.energyOf(retired) == 0,
                    "a spent " + name + " was retired as " + retired);
        }
        helper.succeed();
    }

    /**
     * Empties of two kinds do not share the output slot: the spent crystal stays in hand, the
     * coupler stops there, and no crystal and no FE is lost.
     */
    @GameTest(template = EMPTY)
    public static void anEmptyOfAnotherKindInTheOutputStopsTheCouplerAndLosesNothing(GameTestHelper helper) {
        List<FluxCrystalItem> crystals = crystals();
        FluxCrystalItem largest = crystals.get(crystals.size() - 1);
        for (FluxCrystalItem inTheWay : crystals) {
            for (FluxCrystalItem crystal : crystals) {
                if (crystal == inTheWay) {
                    continue;
                }
                String story = "a " + name(crystal) + " spent with an empty " + name(inTheWay) + " in the output: ";
                long charge = 1_000;
                ItemStack coupler = ModItems.FLUX_COUPLER.toStack();
                IItemHandlerModifiable slots = FluxCouplerItem.slots(coupler);
                slots.setStackInSlot(FluxCouplerItem.SLOT_OUTPUT, new ItemStack(inTheWay));
                slots.setStackInSlot(FluxCouplerItem.SLOT_INPUT,
                        FluxCrystalItem.withEnergy(new ItemStack(crystal), 2, charge));

                ItemStack gear = new ItemStack(largest);
                FluxCouplerItem.run(coupler, List.of(gear));
                FluxCouplerItem.run(coupler, List.of(gear));

                slots = FluxCouplerItem.slots(coupler);
                ItemStack output = slots.getStackInSlot(FluxCouplerItem.SLOT_OUTPUT);
                ItemStack working = slots.getStackInSlot(FluxCouplerItem.SLOT_WORKING);
                ItemStack input = slots.getStackInSlot(FluxCouplerItem.SLOT_INPUT);
                check(output.is(inTheWay) && output.getCount() == 1, story + "the output holds " + output);
                check(working.is(crystal) && working.getCount() == 1 && FluxCrystalItem.energyOf(working) == 0,
                        story + "in hand is " + working + " holding " + FluxCrystalItem.energyOf(working) + " FE");
                check(input.is(crystal) && input.getCount() == 1 && FluxCrystalItem.energyOf(input) == charge,
                        story + "the next one is " + input + " holding " + FluxCrystalItem.energyOf(input) + " FE");
                check(FluxCrystalItem.energyOf(gear) == charge,
                        story + "the gear got " + FluxCrystalItem.energyOf(gear) + " FE of the first crystal's " + charge);
            }
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------ the walk and the rig

    /**
     * Each crystal is made out of two of the one before, on the
     * table and in the Growth Chamber, and out of no other crystal; the first out of none.
     */
    @GameTest(template = EMPTY)
    public static void everyCrystalIsMadeOutOfTwoOfTheOneBefore(GameTestHelper helper) {
        FluxCrystalItem before = null;
        for (FluxCrystalItem crystal : crystals()) {
            int onTheTable = 0;
            int grown = 0;
            for (RecipeHolder<?> held : helper.getLevel().getRecipeManager().getRecipes()) {
                if (!ActualGenerators.MODID.equals(held.id().getNamespace())) {
                    continue;
                }
                List<SizedIngredient> takes;
                if (held.value() instanceof ChemicalRecipe recipe) {
                    if (recipe.results().stream().noneMatch(result -> result.is(crystal))) {
                        continue;
                    }
                    grown++;
                    takes = recipe.ingredients();
                } else if (held.value().getResultItem(helper.getLevel().registryAccess()).is(crystal)) {
                    onTheTable++;
                    takes = held.value().getIngredients().stream().filter(one -> !one.isEmpty()).map(one -> new SizedIngredient(one, 1)).toList();
                } else {
                    continue;
                }
                for (FluxCrystalItem other : crystals()) {
                    int asked = takes.stream().filter(one -> one.ingredient().test(new ItemStack(other))).mapToInt(SizedIngredient::count).sum();
                    int wanted = other == before ? 2 : 0;
                    check(asked == wanted, held.id() + " takes " + asked + " of " + name(other) + " for " + name(crystal) + ", not " + wanted);
                }
            }
            check(onTheTable == 1, name(crystal) + " has " + onTheTable + " crafting recipes, not one");
            check(grown == (before == null ? 0 : 1), name(crystal) + " is grown by " + grown + " recipes");
            before = crystal;
        }
        helper.succeed();
    }

    /**
     * A coupler shows the crystal it holds, with that crystal's texture inside it. Every crystal the
     * registry holds, in the working, the waiting and the spent slot in turn: the coupler says it
     * shows that crystal, and its item model, read the way the game picks an override (the last
     * one whose value the property reaches), is the one picture of the coupler holding THAT
     * crystal: the empty coupler's bar with not a pixel changed, nothing on it but the
     * coupler's own colors and a crystal in colors that crystal's own picture has, and no two
     * pictures alike, the empty one among them. It was the crystal's own picture under the
     * clip, a squat gem where a tall shard belongs. The jaws are not held to the empty coupler's:
     * empty they stand taller with an arc between them; that both pictures are right pixel for pixel
     * is the texture script's check. An empty coupler reaches no override, and the crystal it
     * draws on is shown before one that waits, one that waits before a spent one. That the
     * client hands the model that property is client code and not seen here.
     */
    @GameTest(template = EMPTY)
    public static void theCouplerShowsEveryCrystalItHolds(GameTestHelper helper) {
        JsonObject model = PadLookTests.json("models/item/flux_coupler.json");
        String property = FluxCouplerItem.SHOWN_CRYSTAL.toString();
        ItemStack empty = ModItems.FLUX_COUPLER.toStack();
        check(FluxCouplerItem.shownValue(empty) == 0 && picked(model, property, 0) == null,
                "a coupler with nothing in it is drawn as " + picked(model, property, FluxCouplerItem.shownValue(empty)));

        List<FluxCrystalItem> crystals = crystals();
        java.util.Set<Integer> values = new java.util.HashSet<>();
        int[] slots = {FluxCouplerItem.SLOT_WORKING, FluxCouplerItem.SLOT_INPUT, FluxCouplerItem.SLOT_OUTPUT};
        for (FluxCrystalItem crystal : crystals) {
            String name = name(crystal);
            for (int slot : slots) {
                ItemStack coupler = ModItems.FLUX_COUPLER.toStack();
                FluxCouplerItem.slots(coupler).setStackInSlot(slot, new ItemStack(crystal));
                String where = "a coupler with a " + name + " in slot " + slot;
                check(FluxCouplerItem.shownCrystal(coupler).is(crystal),
                        where + " shows " + FluxCouplerItem.shownCrystal(coupler));
                int value = FluxCouplerItem.shownValue(coupler);
                check(value > 0, where + " hands its model " + value + ", an empty coupler's");
                values.add(value);
                String holding = picked(model, property, value);
                check(holding != null, "the coupler's model has no model for " + where + " (the property reads "
                        + value + ")");
                JsonObject textures = PadLookTests.json("models/" + holding.substring(holding.indexOf(':') + 1) + ".json")
                        .getAsJsonObject("textures");
                String picture = ActualGenerators.MODID + ":item/flux_coupler/holding_" + name;
                check(textures.size() == 1 && textures.has("layer0") && picture.equals(textures.get("layer0").getAsString()),
                        where + " is drawn with " + textures + ", not with the one picture " + picture);
            }
        }
        check(values.size() == crystals.size(), crystals.size() + " crystals hand the coupler's model " + values);

        java.awt.image.BufferedImage clip = PadLookTests.image("textures/item/flux_coupler.png");
        java.util.Set<Integer> ofTheCoupler = new java.util.HashSet<>();
        List<Integer> emptyPixels = new ArrayList<>();
        // The bar: the rows the empty coupler fills from side to side.
        List<Integer> bar = new ArrayList<>();
        for (int y = 0; y < clip.getHeight(); y++) {
            int filled = 0;
            int first = -1;
            int last = -1;
            for (int x = 0; x < clip.getWidth(); x++) {
                emptyPixels.add(clip.getRGB(x, y));
                if (clip.getRGB(x, y) >>> 24 != 0) {
                    ofTheCoupler.add(clip.getRGB(x, y));
                    filled++;
                    first = first < 0 ? x : first;
                    last = x;
                }
            }
            if (filled >= clip.getWidth() / 2 && filled == last - first + 1) {
                bar.add(y);
            }
        }
        check(!bar.isEmpty(), "the empty coupler's picture has no row filled from side to side, so no bar");
        java.util.Set<List<Integer>> pictures = new java.util.HashSet<>();
        pictures.add(emptyPixels);
        for (FluxCrystalItem crystal : crystals) {
            String name = name(crystal);
            java.awt.image.BufferedImage own = PadLookTests.image("textures/item/" + name + ".png");
            java.awt.image.BufferedImage held = PadLookTests.image("textures/item/flux_coupler/holding_" + name + ".png");
            String what = "the picture of a coupler holding a " + name;
            check(held.getWidth() == clip.getWidth() && held.getHeight() == clip.getHeight(), what + " is "
                    + held.getWidth() + " by " + held.getHeight() + ", the empty coupler's " + clip.getWidth() + " by " + clip.getHeight());
            java.util.Set<Integer> colours = new java.util.HashSet<>();
            for (int y = 0; y < own.getHeight(); y++) {
                for (int x = 0; x < own.getWidth(); x++) {
                    if (own.getRGB(x, y) >>> 24 != 0) {
                        colours.add(own.getRGB(x, y));
                    }
                }
            }
            List<Integer> pixels = new ArrayList<>();
            int ofTheCrystal = 0;
            for (int y = 0; y < held.getHeight(); y++) {
                for (int x = 0; x < held.getWidth(); x++) {
                    int shown = held.getRGB(x, y);
                    pixels.add(shown);
                    if (bar.contains(y)) {
                        check(shown == clip.getRGB(x, y), what + " is not the empty coupler's bar at " + x + ", " + y);
                    } else if (shown >>> 24 != 0 && colours.contains(shown)) {
                        ofTheCrystal++;
                    } else if (shown >>> 24 != 0) {
                        check(ofTheCoupler.contains(shown), what + " has a colour at " + x + ", " + y
                                + " that neither the picture of the " + name + " nor the empty coupler has");
                    }
                }
            }
            check(ofTheCrystal >= SHOWN_OF_A_CRYSTAL, what + " shows " + ofTheCrystal + " pixels of the crystal, under "
                    + SHOWN_OF_A_CRYSTAL);
            pictures.add(pixels);
        }
        check(pictures.size() == crystals.size() + 1, "the empty coupler and one holding each of " + crystals.size()
                + " crystals are " + pictures.size() + " pictures: two look alike");

        if (crystals.size() > 1) {
            FluxCrystalItem one = crystals.get(0);
            FluxCrystalItem other = crystals.get(crystals.size() - 1);
            ItemStack coupler = ModItems.FLUX_COUPLER.toStack();
            FluxCouplerItem.slots(coupler).setStackInSlot(FluxCouplerItem.SLOT_OUTPUT, new ItemStack(other));
            FluxCouplerItem.slots(coupler).setStackInSlot(FluxCouplerItem.SLOT_INPUT, new ItemStack(one));
            check(FluxCouplerItem.shownCrystal(coupler).is(one), "a coupler with a " + name(one) + " waiting and a spent "
                    + name(other) + " shows " + FluxCouplerItem.shownCrystal(coupler));
            FluxCouplerItem.slots(coupler).setStackInSlot(FluxCouplerItem.SLOT_WORKING, new ItemStack(other));
            check(FluxCouplerItem.shownCrystal(coupler).is(other), "a coupler drawing on a " + name(other) + " with a "
                    + name(one) + " waiting shows " + FluxCouplerItem.shownCrystal(coupler));
        }
        helper.succeed();
    }

    /** The least of a crystal a coupler holding one shows, in pixels of a picture of 256. */
    private static final int SHOWN_OF_A_CRYSTAL = 30;

    /** The model the game picks for a property's value: the last override whose every value is reached. */
    private static String picked(JsonObject model, String property, float value) {
        String picked = null;
        if (!model.has("overrides")) {
            return null;
        }
        for (JsonElement element : model.getAsJsonArray("overrides")) {
            JsonObject override = element.getAsJsonObject();
            boolean reached = true;
            for (var asked : override.getAsJsonObject("predicate").entrySet()) {
                // A property nobody registered reads nought.
                float has = asked.getKey().equals(property) ? value : 0;
                reached &= has >= asked.getValue().getAsFloat();
            }
            if (reached) {
                picked = override.get("model").getAsString();
            }
        }
        return picked;
    }

    /** A file of the mod's assets is there. */
    private static void there(String path) {
        try (java.io.InputStream stream = PadLookTests.open(path)) {
            check(stream.read() >= 0, path + " is empty");
        } catch (java.io.IOException failed) {
            throw new GameTestAssertException("cannot read " + path + ": " + failed);
        }
    }

    /** Every Flux Crystal registered, the smallest first. Fewer than five is red. */
    private static List<FluxCrystalItem> crystals() {
        List<FluxCrystalItem> found = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (item instanceof FluxCrystalItem crystal
                    && ActualGenerators.MODID.equals(BuiltInRegistries.ITEM.getKey(item).getNamespace())) {
                found.add(crystal);
            }
        }
        found.sort((one, other) -> Long.compare(one.capacity(), other.capacity()));
        if (found.size() < 5) {
            throw new GameTestAssertException("the walk found " + found.size() + " Flux Crystals, there are five");
        }
        List<FluxCrystalItem> listed = ModItems.fluxCrystals().stream().map(crystal -> (FluxCrystalItem) crystal.get()).toList();
        if (!listed.equals(found)) {
            throw new GameTestAssertException("ModItems.fluxCrystals() lists " + listed.stream().map(FluxCrystalTests::name).toList()
                    + ", the registry holds, smallest first, " + found.stream().map(FluxCrystalTests::name).toList());
        }
        return found;
    }

    private static String name(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).getPath();
    }

    private static List<BlockPos> places() {
        List<BlockPos> places = new ArrayList<>();
        for (int y = 1; y <= 3; y += 2) {
            for (int x = 0; x <= 4; x += 2) {
                for (int z = 0; z <= 4; z += 2) {
                    places.add(new BlockPos(x, y, z));
                }
            }
        }
        return List.copyOf(places);
    }

    private static CrystalChargerBlockEntity place(GameTestHelper helper, BlockPos at) {
        helper.setBlock(at, ModBlocks.CRYSTAL_CHARGER.get());
        return charger(helper, at);
    }

    private static CrystalChargerBlockEntity charger(GameTestHelper helper, BlockPos at) {
        if (helper.getBlockEntity(at) instanceof CrystalChargerBlockEntity machine) {
            return machine;
        }
        throw new GameTestAssertException("no crystal charger at " + at);
    }

    private static void check(boolean holds, String otherwise) {
        if (!holds) {
            throw new GameTestAssertException(otherwise);
        }
    }
}
