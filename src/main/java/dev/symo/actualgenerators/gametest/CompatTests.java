package dev.symo.actualgenerators.gametest;

import com.mojang.authlib.GameProfileRepository;
import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import io.netty.channel.embedded.EmbeddedChannel;
import dev.symo.actualgenerators.gametest.ForeignInventories.Battery;
import dev.symo.actualgenerators.gametest.ForeignInventories.DeepSlots;
import dev.symo.actualgenerators.gametest.ForeignInventories.Tanks;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LinkPortBlockEntity;
import dev.symo.actualgenerators.logistics.LinkTransfer;
import dev.symo.actualgenerators.logistics.PortChannel;
import dev.symo.actualgenerators.logistics.PortFace;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.Services;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.GameProfileCache;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.io.File;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.behindAPad;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.netherite;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.onTheFloor;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.send;
import static dev.symo.actualgenerators.gametest.LinkPortTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LinkPortTests.NEAR;
import static dev.symo.actualgenerators.gametest.LinkPortTests.NEAR_PORT;
import static dev.symo.actualgenerators.gametest.LinkPortTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LinkPortTests.SOURCE_PORT;
import static dev.symo.actualgenerators.gametest.LinkPortTests.face;

/**
 * The pads against the pack's own mods, on a server that has them loaded: {@code ./gradlew
 * runGameTestServer -Pcompat} (the jars are {@code compat_mods} in gradle.properties). Nothing
 * here is compiled against another mod: a block is fetched by its registry id, placed by a
 * player's click (a block set into the world without its item is not the block a player gets:
 * Mekanism's sides come from the item) and spoken to through the capabilities a pad uses.
 *
 * <p>The class has no {@code @GameTestHolder} on purpose. It is registered by hand and only
 * where the compat switch is set, so a plain run does not carry tests that could only pass by
 * looking away; and where it IS registered, a test whose mod is missing fails.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class CompatTests {
    /** Set by the {@code -Pcompat} run in build.gradle. */
    static final String SWITCH = "actualgenerators.compat";
    private static final String PLATFORM = "platform";
    private static final Logger LOGGER = LogUtils.getLogger();

    /** Every mod the run is expected to carry; the sentinel below fails for each one that is missing. */
    private static final List<String> MODS = List.of("sophisticatedstorage", "functionalstorage", "ae2",
            "refinedstorage", "mekanism", "create", "powah", "enderio", "pipez");

    private static final BlockPos BEHIND_NEAR = NEAR.north();
    private static final BlockPos BESIDE_NEAR = NEAR.east();
    /**
     * A place that does not touch {@code SOURCE}. A Powah cell hands what it holds to every
     * neighbour that takes energy, and the stand-in takes it on every side: beside each other the
     * charge is back where it came from before anything can be counted.
     */
    private static final BlockPos APART = new BlockPos(3, 1, 1);
    private static final BlockPos APART_PORT = APART.south();
    /** Blocks whose item does something else on a plain click and is placed with a crouch. */
    private static final Set<String> PLACED_CROUCHING = Set.of("mekanism:personal_barrel", "mekanism:personal_chest");

    private CompatTests() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        if (Boolean.getBoolean(SWITCH)) {
            event.register(CompatTests.class);
        }
    }

    /** A compat run without the mods would be a plain run with a better name. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM)
    public static void everyModOfThePackIsInTheRoom(GameTestHelper helper) {
        List<String> missing = MODS.stream().filter(mod -> !ModList.get().isLoaded(mod)).toList();
        helper.assertTrue(missing.isEmpty(), "not loaded: " + missing);
        helper.succeed();
    }

    /**
     * What each block puts behind its faces once a player has placed it facing south, one
     * {@code [compat]} row a block: which faces carry items, fluid and energy, how many slots or
     * tanks and how deep. The rigs below are built on these rows, and a row that changes with a
     * mod's version is the first thing to read.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 800)
    public static void theTableOfWhatEachBlockPutsBehindAFace(GameTestHelper helper) {
        List<String> ids = List.of(
                "sophisticatedstorage:barrel", "sophisticatedstorage:chest", "sophisticatedstorage:netherite_barrel",
                "sophisticatedstorage:limited_barrel_1", "sophisticatedstorage:shulker_box",
                "sophisticatedstorage:controller", "sophisticatedstorage:storage_io",
                "functionalstorage:oak_1", "functionalstorage:oak_2", "functionalstorage:oak_4",
                "functionalstorage:compacting_drawer", "functionalstorage:simple_compacting_drawer",
                "functionalstorage:fluid_1", "functionalstorage:fluid_2", "functionalstorage:fluid_4",
                "functionalstorage:storage_controller", "functionalstorage:ender_drawer",
                "functionalstorage:armory_cabinet",
                "mekanism:basic_bin", "mekanism:ultimate_bin", "mekanism:basic_energy_cube",
                "mekanism:ultimate_energy_cube", "mekanism:basic_fluid_tank", "mekanism:personal_barrel",
                "mekanism:personal_chest", "mekanism:enrichment_chamber", "mekanism:crusher",
                "mekanism:energized_smelter", "mekanism:electric_pump", "mekanism:rotary_condensentrator",
                "mekanism:electrolytic_separator", "mekanism:pressurized_reaction_chamber",
                "mekanism:quantum_entangloporter",
                "create:fluid_tank", "create:item_vault", "create:depot", "create:basin", "create:creative_crate",
                "create:chute", "create:item_drain", "create:spout", "create:millstone",
                "powah:energy_cell_starter", "powah:energy_cell_nitro", "powah:energy_cell_creative",
                "powah:ender_cell_starter", "powah:furnator_starter", "powah:thermo_generator_starter",
                "powah:energy_hopper_starter",
                "enderio:fluid_tank", "enderio:pressurized_fluid_tank", "enderio:vacuum_chest",
                "enderio:basic_capacitor_bank", "enderio:vibrant_capacitor_bank", "enderio:alloy_smelter",
                "enderio:sag_mill", "enderio:stirling_generator", "enderio:vat", "enderio:creative_power",
                "enderio:xp_obelisk",
                "ae2:interface", "ae2:drive", "ae2:chest", "ae2:creative_energy_cell", "ae2:energy_cell",
                "ae2:energy_acceptor", "ae2:pattern_provider", "ae2:condenser", "ae2:inscriber", "ae2:charger",
                "ae2:io_port", "ae2:vibration_chamber", "ae2:molecular_assembler", "ae2:sky_stone_chest",
                "ae2:sky_stone_tank",
                "refinedstorage:creative_controller", "refinedstorage:controller", "refinedstorage:interface",
                "refinedstorage:disk_drive", "refinedstorage:1k_storage_block",
                "refinedstorage:creative_storage_block", "refinedstorage:64b_fluid_storage_block",
                "refinedstorage:importer", "refinedstorage:exporter", "refinedstorage:external_storage",
                "refinedstorage:disk_interface",
                "pipez:item_pipe", "pipez:universal_pipe");
        List<String> wrong = new ArrayList<>();
        int tick = 1;
        for (String id : ids) {
            helper.runAtTickTime(tick, () -> {
                try {
                    place(helper, SOURCE, id, Direction.SOUTH);
                } catch (RuntimeException thrown) {
                    wrong.add(id + ": " + thrown.getMessage());
                }
            });
            helper.runAtTickTime(tick + 3, () -> {
                LOGGER.info("[compat] {} {}", id, describe(helper, SOURCE));
                helper.setBlock(SOURCE, Blocks.AIR);
            });
            tick += 5;
        }
        helper.runAtTickTime(tick, () -> {
            helper.assertTrue(wrong.isEmpty(), "not placed: " + wrong);
            helper.succeed();
        });
    }

    // ------------------------------------------------------------------ items: stores

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aSophisticatedChestTakesASendAndGivesItBack(GameTestHelper helper) {
        itemsThereAndBack(helper, "sophisticatedstorage:chest");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aSophisticatedBarrelTakesASendAndGivesItBack(GameTestHelper helper) {
        itemsThereAndBack(helper, "sophisticatedstorage:barrel");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aSophisticatedShulkerBoxTakesASendAndGivesItBack(GameTestHelper helper) {
        itemsThereAndBack(helper, "sophisticatedstorage:shulker_box");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aCreateItemVaultTakesASendAndGivesItBack(GameTestHelper helper) {
        itemsThereAndBack(helper, "create:item_vault");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void anAe2SkyStoneChestTakesASendAndGivesItBack(GameTestHelper helper) {
        itemsThereAndBack(helper, "ae2:sky_stone_chest");
    }

    /**
     * The real version of the store that answers for the whole of itself on every slot: a
     * Sophisticated barrel with room for ten more, fed from a face that only gives. Ten go in and
     * fifty-four never leave.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aSophisticatedBarrelWithRoomForTenCostsNoItems(GameTestHelper helper) {
        DeepSlots output = behindAPad(helper, SOURCE, new DeepSlots(1, 64, true).with(0, new ItemStack(Items.TUFF), 64));
        output.givesOnly = true;
        helper.startSequence()
                .thenExecute(() -> store(helper, NEAR, "sophisticatedstorage:barrel", Direction.SOUTH))
                .thenIdle(2)
                .thenExecute(() -> {
                    IItemHandler barrel = itemsOf(helper, NEAR);
                    for (int slot = 0; slot < barrel.getSlots() - 1; slot++) {
                        barrel.insertItem(slot, new ItemStack(Items.COBBLESTONE, 64), false);
                    }
                    barrel.insertItem(barrel.getSlots() - 1, new ItemStack(Items.TUFF, 54), false);
                    helper.assertValueEqual(held(helper, NEAR, Items.COBBLESTONE), (barrel.getSlots() - 1) * 64L,
                            "the rig: every slot but one full of cobblestone");
                    helper.assertValueEqual(held(helper, NEAR, Items.TUFF), 54L, "the rig: and the last ten short of full");
                    send(helper, TransferKind.ITEM);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertValueEqual(held(helper, NEAR, Items.TUFF), 64L, "the barrel takes the ten it has room for");
                    helper.assertValueEqual(output.total(), 54L, "and every other item is still in the machine");
                    helper.assertValueEqual(onTheFloor(helper, Items.TUFF), 0, "none of it on the floor");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ items: deep slots

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aFunctionalDrawerGivesAWholeSendEverySend(GameTestHelper helper) {
        aDeepSlotGives(helper, "functionalstorage:oak_1", 2_048);
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aFunctionalDrawerTakesAWholeSendEverySend(GameTestHelper helper) {
        aDeepSlotTakes(helper, "functionalstorage:oak_1", 2_048);
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aMekanismBinGivesAWholeSendEverySend(GameTestHelper helper) {
        aDeepSlotGives(helper, "mekanism:basic_bin", 4_096);
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aMekanismBinTakesAWholeSendEverySend(GameTestHelper helper) {
        aDeepSlotTakes(helper, "mekanism:basic_bin", 4_096);
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aSophisticatedLimitedBarrelGivesAWholeSendEverySend(GameTestHelper helper) {
        aDeepSlotGives(helper, "sophisticatedstorage:limited_barrel_1", 2_048);
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aSophisticatedLimitedBarrelTakesAWholeSendEverySend(GameTestHelper helper) {
        aDeepSlotTakes(helper, "sophisticatedstorage:limited_barrel_1", 2_048);
    }

    /**
     * Four thousand and ninety-six slots of one item each, the goods in the last: what a send has
     * to walk past in the largest inventory the pack has. Logged for the report; the bound only
     * catches a walk that got worse by an order of magnitude.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aSendOutOfAnArmoryCabinetStaysCheap(GameTestHelper helper) {
        behindAPad(helper, NEAR, new DeepSlots(1, Integer.MAX_VALUE, true));
        helper.startSequence()
                .thenExecute(() -> store(helper, SOURCE, "functionalstorage:armory_cabinet", Direction.SOUTH))
                .thenIdle(2)
                .thenExecute(() -> {
                    IItemHandler cabinet = face(helper, SOURCE_PORT).targetItems();
                    helper.assertTrue(cabinet != null, "the pad sees the cabinet");
                    int last = cabinet.getSlots() - 1;
                    // No network: the mover is called by hand, and a pad left sending would walk the cabinet for the rest of the run.
                    PortChannel sender = LinkPortTests.items(helper, SOURCE_PORT);
                    List<PortFace> receivers = List.of(face(helper, NEAR_PORT));
                    long best = Long.MAX_VALUE;
                    for (int round = 0; round < 30; round++) {
                        helper.assertTrue(cabinet.insertItem(last, new ItemStack(Items.IRON_SWORD), false).isEmpty(),
                                "the rig: a sword in the last slot");
                        long started = System.nanoTime();
                        int moved = LinkTransfer.moveItems(sender, Distribution.NEAREST_FIRST, cabinet, receivers, ITEMS, 32);
                        best = Math.min(best, System.nanoTime() - started);
                        helper.assertValueEqual(moved, 1, "a send out of the last slot");
                    }
                    LOGGER.info("[perf] a send out of the {} slots of an armory cabinet, its goods in the last: {} us",
                            cabinet.getSlots(), best / 1_000);
                    helper.assertTrue(best < 5_000_000, "one send walked " + cabinet.getSlots() + " slots in " + best / 1_000 + " us");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ fluid

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aMekanismTankTakesASendAndGivesItBack(GameTestHelper helper) {
        fluidThereAndBack(helper, "mekanism:basic_fluid_tank");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aCreateTankTakesASendAndGivesItBack(GameTestHelper helper) {
        fluidThereAndBack(helper, "create:fluid_tank");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void anEnderIoTankTakesASendAndGivesItBack(GameTestHelper helper) {
        fluidThereAndBack(helper, "enderio:fluid_tank");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void anAe2SkyStoneTankTakesASendAndGivesItBack(GameTestHelper helper) {
        fluidThereAndBack(helper, "ae2:sky_stone_tank");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aFunctionalFluidDrawerTakesASendAndGivesItBack(GameTestHelper helper) {
        fluidThereAndBack(helper, "functionalstorage:fluid_1");
    }

    /** The real block with two tanks behind one face: water in the first, lava in the second, a pad told to send lava. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aLavaFilterFindsTheLavaBehindTheWaterInAFluidDrawer(GameTestHelper helper) {
        Tanks tank = behindAPad(helper, NEAR, new Tanks(8_000, FluidStack.EMPTY));
        helper.startSequence()
                .thenExecute(() -> store(helper, SOURCE, "functionalstorage:fluid_2", Direction.SOUTH))
                .thenIdle(2)
                .thenExecute(() -> {
                    IFluidHandler drawer = fluidOf(helper, SOURCE);
                    drawer.fill(new FluidStack(Fluids.WATER, 4_000), IFluidHandler.FluidAction.EXECUTE);
                    drawer.fill(new FluidStack(Fluids.LAVA, 4_000), IFluidHandler.FluidAction.EXECUTE);
                    helper.assertTrue(drawer.getFluidInTank(0).is(Fluids.WATER) && drawer.getFluidInTank(1).is(Fluids.LAVA),
                            "the rig: water in the first tank and lava in the second, but " + drawer.getFluidInTank(0)
                                    + " and " + drawer.getFluidInTank(1));
                    send(helper, TransferKind.FLUID);
                    ItemStack filter = ModItems.FILTER.toStack();
                    FilterItem.setContents(filter, FilterContents.EMPTY.add(
                            FilterContents.Entry.ofFluid(new FluidStack(Fluids.LAVA, 1_000))));
                    face(helper, SOURCE_PORT).filterHandler().setStackInSlot(PortFace.filterSlot(ITEMS, TransferKind.FLUID), filter);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(tank.amountOf(Fluids.LAVA), 4_000, "the lava behind the water is sent, all of it");
                    helper.assertValueEqual(tank.amountOf(Fluids.WATER), 0, "the water the filter refuses is not");
                    helper.assertValueEqual(fluidHeld(helper, SOURCE, Fluids.WATER), 4_000L, "and stays where it was");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ energy

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aPowahCellTakesChargeAndGivesItBack(GameTestHelper helper) {
        energyThereAndBack(helper, "powah:energy_cell_starter");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void anEnderIoCapacitorBankTakesChargeAndGivesItBack(GameTestHelper helper) {
        energyThereAndBack(helper, "enderio:basic_capacitor_bank");
    }

    /**
     * Mekanism's cube gives from its front and takes everywhere else, so two of them: a pad on
     * the front of a charged one, a pad on the back of an empty one. Mekanism counts joules, so a
     * figure read back as FE may be one off; more than that would be charge gone missing.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aMekanismCubeGivesFromItsFrontAndTakesOnItsBack(GameTestHelper helper) {
        long[] charged = new long[1];
        helper.startSequence()
                .thenExecute(() -> {
                    store(helper, SOURCE, "mekanism:basic_energy_cube", Direction.SOUTH);
                    store(helper, NEAR, "mekanism:basic_energy_cube", Direction.NORTH);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    IEnergyStorage back = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                            helper.absolutePos(SOURCE), Direction.NORTH);
                    helper.assertTrue(back != null && back.canReceive(), "the rig: a cube takes charge on its back");
                    for (int call = 0; call < 200 && energyHeld(helper, SOURCE) < 200_000; call++) {
                        back.receiveEnergy(100_000, false);
                    }
                    charged[0] = energyHeld(helper, SOURCE);
                    helper.assertTrue(charged[0] >= 200_000, "the rig: the first cube is charged, but holds " + charged[0]);
                    send(helper, TransferKind.ENERGY);
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    long arrived = energyHeld(helper, NEAR);
                    long left = energyHeld(helper, SOURCE);
                    helper.assertTrue(arrived > 0, "charge crosses from the front of one cube to the back of the other");
                    helper.assertTrue(Math.abs(charged[0] - left - arrived) <= 2,
                            "what left one cube is in the other: " + (charged[0] - left) + " left, " + arrived + " arrived");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the door: blocks that push by themselves

    /**
     * A Powah cell hands its charge to every neighbour that takes energy, with nobody asking it
     * to: the pad's door. What it pushes crosses the network and none of it is lost on the way.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aPowahCellPushesItsChargeThroughAPadsDoor(GameTestHelper helper) {
        aBlockPushesItsChargeThroughTheDoor(helper, "powah:energy_cell_starter", null, 0);
    }

    /**
     * Mekanism's cube ejects from its front, and it is the pusher the promise rule is for: it
     * asks what would be taken and then sends that. Joules read back as FE may be off by one.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aMekanismCubePushesItsChargeThroughAPadsDoor(GameTestHelper helper) {
        aBlockPushesItsChargeThroughTheDoor(helper, "mekanism:basic_energy_cube", Direction.NORTH, 2);
    }

    // ------------------------------------------------------------------ a machine

    /**
     * The whole use of pads on another mod's machine: a pad on five faces of an Energized
     * Smelter, every one told both to take what the first channel brings and to send on the
     * second. The ore finds the face that takes it, the ingot is found behind the face that gives
     * it, the ore is not pulled back out, and none of it is anywhere it should not be.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 900)
    public static void aMekanismSmelterIsFedAndEmptiedThroughPadsOnItsFaces(GameTestHelper helper) {
        BlockPos machine = new BlockPos(2, 1, 2);
        BlockPos ore = new BlockPos(0, 1, 0);
        BlockPos ingots = new BlockPos(4, 1, 0);
        int out = ITEMS + 1;
        helper.startSequence()
                .thenExecute(() -> place(helper, machine, "mekanism:energized_smelter", Direction.SOUTH))
                .thenIdle(2)
                .thenExecute(() -> {
                    LinkPortTests.barrel(helper, ore).setItem(0, new ItemStack(Items.RAW_IRON, 8));
                    LinkPortTests.barrel(helper, ingots);
                    // Through a face: what Mekanism hands out for no side at all can be read and not written.
                    IEnergyStorage power = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                            helper.absolutePos(machine), Direction.DOWN);
                    helper.assertTrue(power != null && power.canReceive(), "the rig: the smelter takes power from below");
                    for (int call = 0; call < 200 && power.getEnergyStored() < power.getMaxEnergyStored(); call++) {
                        if (power.receiveEnergy(100_000, false) <= 0) {
                            break;
                        }
                    }
                    helper.assertTrue(power.getEnergyStored() >= 4_000, "the rig: the smelter has power for an ingot, but holds "
                            + power.getEnergyStored());
                    LinkPortTests.linkAll(helper, ore.south(), ingots.south());
                    LinkNetworkManager manager = LinkPortTests.manager(helper);
                    UUID network = face(helper, ore.south()).networkId();
                    manager.setChannelKind(network, ITEMS, TransferKind.ITEM, true);
                    manager.setChannelKind(network, out, TransferKind.ITEM, true);
                    face(helper, ore.south()).link(ITEMS, TransferKind.ITEM).setRole(false, true);
                    face(helper, ingots.south()).link(out, TransferKind.ITEM).setRole(true, false);
                    for (Direction side : List.of(Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP)) {
                        PortFace pad = padOn(helper, machine, side);
                        manager.join(pad, network);
                        pad.link(ITEMS, TransferKind.ITEM).setRole(true, false);
                        pad.link(out, TransferKind.ITEM).setRole(false, true);
                    }
                })
                .thenWaitUntil(() -> helper.assertTrue(LinkPortTests.count(helper, ingots, Items.IRON_INGOT) >= 1,
                        "an ingot arrives in the barrel at the other end"))
                .thenExecute(() -> {
                    IItemHandler inside = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                            helper.absolutePos(machine), null);
                    helper.assertTrue(inside != null, "the rig: the smelter can be looked into");
                    int oreInside = 0;
                    int ingotsInside = 0;
                    for (int slot = 0; slot < inside.getSlots(); slot++) {
                        ItemStack stack = inside.getStackInSlot(slot);
                        oreInside += stack.is(Items.RAW_IRON) ? stack.getCount() : 0;
                        ingotsInside += stack.is(Items.IRON_INGOT) ? stack.getCount() : 0;
                    }
                    int oreLeft = LinkPortTests.count(helper, ore, Items.RAW_IRON);
                    int made = LinkPortTests.count(helper, ingots, Items.IRON_INGOT);
                    LOGGER.info("[compat] the smelter: {} ore still in the barrel, {} in the machine, {} ingots in the machine, {} delivered",
                            oreLeft, oreInside, ingotsInside, made);
                    helper.assertValueEqual(oreLeft + oreInside + ingotsInside + made, 8,
                            "every piece of ore is in the barrel, in the machine or an ingot");
                    helper.assertValueEqual(LinkPortTests.count(helper, ingots, Items.RAW_IRON), 0, "no ore is carried past the machine");
                    helper.assertValueEqual(LinkPortTests.count(helper, ore, Items.IRON_INGOT), 0, "and no ingot back to the ore");
                    helper.assertValueEqual(onTheFloor(helper, Items.RAW_IRON) + onTheFloor(helper, Items.IRON_INGOT), 0,
                            "none of it on the floor");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ networks

    /**
     * An ME interface with no network behind it is nine slots, and what a pad sends lies in them.
     * It is also what makes the next test mean something: there the slots are empty afterwards.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 300)
    public static void anAe2InterfaceWithNoNetworkKeepsWhatItIsSent(GameTestHelper helper) {
        Container barrel = LinkPortTests.barrel(helper, SOURCE);
        barrel.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        barrel.setItem(1, new ItemStack(Items.COBBLESTONE, 64));
        barrel.setItem(2, new ItemStack(Items.COBBLESTONE, 64));
        helper.startSequence()
                .thenExecute(() -> store(helper, NEAR, "ae2:interface", Direction.SOUTH))
                .thenIdle(40)
                .thenExecute(() -> {
                    netherite(helper, SOURCE_PORT);
                    netherite(helper, NEAR_PORT);
                    send(helper, TransferKind.ITEM);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    long there = held(helper, NEAR, Items.COBBLESTONE);
                    long here = LinkPortTests.count(helper, SOURCE, Items.COBBLESTONE);
                    LOGGER.info("[compat] an ae2:interface with no network: {} of 192 in its slots, {} still in the barrel", there, here);
                    helper.assertValueEqual(there + here, 192L, "every item is in the interface or still in the barrel");
                    helper.assertValueEqual(onTheFloor(helper, Items.COBBLESTONE), 0, "none of it on the floor");
                })
                .thenSucceed();
    }

    /**
     * The use a pad has beside AE2: an interface on a powered network with a cell in a drive. A
     * send goes into the interface and from there into the cell, which is read off the drive's
     * own save data, the only place it shows without AE2's API.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void anAe2InterfaceTakesASendIntoItsNetwork(GameTestHelper helper) {
        Container barrel = LinkPortTests.barrel(helper, SOURCE);
        barrel.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        barrel.setItem(1, new ItemStack(Items.COBBLESTONE, 64));
        barrel.setItem(2, new ItemStack(Items.COBBLESTONE, 64));
        helper.startSequence()
                .thenExecute(() -> {
                    store(helper, NEAR, "ae2:interface", Direction.SOUTH);
                    place(helper, BEHIND_NEAR, "ae2:creative_energy_cell", Direction.SOUTH);
                    place(helper, BESIDE_NEAR, "ae2:drive", Direction.SOUTH);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    ItemStack cell = new ItemStack(item("ae2:item_storage_cell_1k"));
                    helper.assertTrue(itemsOf(helper, BESIDE_NEAR).insertItem(0, cell, false).isEmpty(),
                            "the rig: a 1k cell goes into the drive");
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    netherite(helper, SOURCE_PORT);
                    netherite(helper, NEAR_PORT);
                    send(helper, TransferKind.ITEM);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(LinkPortTests.count(helper, SOURCE, Items.COBBLESTONE), 0, "the barrel is emptied");
                    helper.assertValueEqual(held(helper, NEAR, Items.COBBLESTONE), 0L, "nothing is left lying in the interface");
                    helper.assertValueEqual(onTheFloor(helper, Items.COBBLESTONE), 0, "none of it on the floor");
                    String saved = saved(helper, BESIDE_NEAR);
                    helper.assertTrue(saved.contains("minecraft:cobblestone"),
                            "and the cell in the drive holds cobblestone, but the drive saves as " + saved);
                })
                .thenSucceed();
    }

    /**
     * The same for Refined Storage: a creative controller, a storage block and an interface, laid
     * ticks apart as a player lays them. A network block set beside one placed in the same tick is
     * refused ("no permission"): the neighbour has no network yet to ask.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aRefinedStorageInterfaceTakesASendIntoItsNetwork(GameTestHelper helper) {
        Container barrel = LinkPortTests.barrel(helper, SOURCE);
        barrel.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        barrel.setItem(1, new ItemStack(Items.COBBLESTONE, 64));
        barrel.setItem(2, new ItemStack(Items.COBBLESTONE, 64));
        helper.startSequence()
                .thenExecute(() -> store(helper, NEAR, "refinedstorage:interface", Direction.SOUTH))
                .thenIdle(10)
                .thenExecute(() -> place(helper, BEHIND_NEAR, "refinedstorage:creative_controller", Direction.SOUTH))
                .thenIdle(10)
                .thenExecute(() -> place(helper, BESIDE_NEAR, "refinedstorage:1k_storage_block", Direction.SOUTH))
                .thenIdle(60)
                .thenExecute(() -> {
                    netherite(helper, SOURCE_PORT);
                    netherite(helper, NEAR_PORT);
                    send(helper, TransferKind.ITEM);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(LinkPortTests.count(helper, SOURCE, Items.COBBLESTONE), 0, "the barrel is emptied");
                    helper.assertValueEqual(held(helper, NEAR, Items.COBBLESTONE), 0L, "nothing is left lying in the interface");
                    helper.assertValueEqual(onTheFloor(helper, Items.COBBLESTONE), 0, "none of it on the floor");
                })
                .thenSucceed();
    }

    /** And without a network: what the interface does not take stays in the barrel. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 300)
    public static void aRefinedStorageInterfaceWithNoNetworkLosesNothing(GameTestHelper helper) {
        Container barrel = LinkPortTests.barrel(helper, SOURCE);
        barrel.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        barrel.setItem(1, new ItemStack(Items.COBBLESTONE, 64));
        barrel.setItem(2, new ItemStack(Items.COBBLESTONE, 64));
        helper.startSequence()
                .thenExecute(() -> store(helper, NEAR, "refinedstorage:interface", Direction.SOUTH))
                .thenIdle(40)
                .thenExecute(() -> {
                    netherite(helper, SOURCE_PORT);
                    netherite(helper, NEAR_PORT);
                    send(helper, TransferKind.ITEM);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    long there = held(helper, NEAR, Items.COBBLESTONE);
                    long here = LinkPortTests.count(helper, SOURCE, Items.COBBLESTONE);
                    LOGGER.info("[compat] a refinedstorage:interface with no network: {} of 192 in its slots, {} still in the barrel", there, here);
                    helper.assertValueEqual(there + here, 192L, "every item is in the interface or still in the barrel");
                    helper.assertValueEqual(onTheFloor(helper, Items.COBBLESTONE), 0, "none of it on the floor");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the rigs

    /** Three stacks out of a barrel into the store and, the roles turned round, back again. */
    private static void itemsThereAndBack(GameTestHelper helper, String id) {
        Container barrel = LinkPortTests.barrel(helper, SOURCE);
        barrel.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        barrel.setItem(1, new ItemStack(Items.COBBLESTONE, 64));
        barrel.setItem(2, new ItemStack(Items.COBBLESTONE, 64));
        helper.startSequence()
                .thenExecute(() -> store(helper, NEAR, id, Direction.SOUTH))
                .thenIdle(5)
                .thenExecute(() -> {
                    netherite(helper, SOURCE_PORT);
                    netherite(helper, NEAR_PORT);
                    send(helper, TransferKind.ITEM);
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    helper.assertValueEqual(held(helper, NEAR, Items.COBBLESTONE), 192L, "all of it arrives in the " + id);
                    helper.assertValueEqual(LinkPortTests.count(helper, SOURCE, Items.COBBLESTONE), 0, "and none stays behind");
                    turnRound(helper, TransferKind.ITEM);
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    helper.assertValueEqual(LinkPortTests.count(helper, SOURCE, Items.COBBLESTONE), 192, "all of it comes back");
                    helper.assertValueEqual(held(helper, NEAR, Items.COBBLESTONE), 0L, "out of the " + id);
                    helper.assertValueEqual(onTheFloor(helper, Items.COBBLESTONE), 0, "none of it on the floor");
                })
                .thenSucceed();
    }

    /** A netherite pad on a real deep slot: twenty ticks are twenty sends of 512, so all of it is across. */
    private static void aDeepSlotGives(GameTestHelper helper, String id, int count) {
        DeepSlots bin = behindAPad(helper, NEAR, new DeepSlots(1, 1_000_000, false));
        helper.startSequence()
                .thenExecute(() -> store(helper, SOURCE, id, Direction.SOUTH))
                .thenIdle(5)
                .thenExecute(() -> {
                    fill(helper, SOURCE, Items.COBBLESTONE, count);
                    netherite(helper, SOURCE_PORT);
                    netherite(helper, NEAR_PORT);
                    send(helper, TransferKind.ITEM);
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertValueEqual(bin.total(), (long) count, "every one of the " + count + " is out of the " + id);
                    helper.assertValueEqual(held(helper, SOURCE, Items.COBBLESTONE), 0L, "which is empty");
                })
                .thenSucceed();
    }

    private static void aDeepSlotTakes(GameTestHelper helper, String id, int count) {
        DeepSlots bin = behindAPad(helper, SOURCE, new DeepSlots(1, 1_000_000, false).with(0, new ItemStack(Items.COBBLESTONE), count));
        helper.startSequence()
                .thenExecute(() -> store(helper, NEAR, id, Direction.SOUTH))
                .thenIdle(5)
                .thenExecute(() -> {
                    netherite(helper, SOURCE_PORT);
                    netherite(helper, NEAR_PORT);
                    send(helper, TransferKind.ITEM);
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertValueEqual(held(helper, NEAR, Items.COBBLESTONE), (long) count, "every one of the " + count + " is in the " + id);
                    helper.assertValueEqual(bin.total(), 0L, "and none stays behind");
                    helper.assertValueEqual(onTheFloor(helper, Items.COBBLESTONE), 0, "none of it on the floor");
                })
                .thenSucceed();
    }

    /** Four buckets of water into the tank and, the roles turned round, back again. */
    private static void fluidThereAndBack(GameTestHelper helper, String id) {
        Tanks ours = behindAPad(helper, SOURCE, new Tanks(8_000, new FluidStack(Fluids.WATER, 4_000)));
        helper.startSequence()
                .thenExecute(() -> store(helper, NEAR, id, Direction.SOUTH))
                .thenIdle(5)
                .thenExecute(() -> send(helper, TransferKind.FLUID))
                .thenIdle(100)
                .thenExecute(() -> {
                    helper.assertValueEqual(fluidHeld(helper, NEAR, Fluids.WATER), 4_000L, "all of it arrives in the " + id);
                    helper.assertValueEqual(ours.amountOf(Fluids.WATER), 0, "and none stays behind");
                    turnRound(helper, TransferKind.FLUID);
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    helper.assertValueEqual(ours.amountOf(Fluids.WATER), 4_000, "all of it comes back");
                    helper.assertValueEqual(fluidHeld(helper, NEAR, Fluids.WATER), 0L, "out of the " + id);
                })
                .thenSucceed();
    }

    /**
     * A charged block with a pad on its south face that only has its door open: nothing is
     * scheduled to draw from it, so whatever arrives at the other end the block pushed.
     *
     * @param chargedFrom the side the rig charges it through, or null for no side
     * @param slack       FE a read-back may be off by
     */
    private static void aBlockPushesItsChargeThroughTheDoor(GameTestHelper helper, String id,
                                                             @Nullable Direction chargedFrom, int slack) {
        Battery ours = behindAPad(helper, SOURCE, new Battery(10_000_000, 0, 100_000));
        long[] charged = new long[1];
        helper.startSequence()
                .thenExecute(() -> place(helper, APART, id, Direction.SOUTH))
                .thenIdle(2)
                .thenExecute(() -> {
                    IEnergyStorage in = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                            helper.absolutePos(APART), chargedFrom);
                    helper.assertTrue(in != null && in.canReceive(), "the rig: the " + id + " takes charge");
                    for (int call = 0; call < 2_000 && energyHeld(helper, APART) < 50_000; call++) {
                        if (in.receiveEnergy(50_000, false) <= 0) {
                            break;
                        }
                    }
                    charged[0] = energyHeld(helper, APART);
                    helper.assertTrue(charged[0] > 0, "the rig: the " + id + " is charged");
                    // The pad only now: the block pushes from the tick it has a neighbour that takes.
                    LinkPortTests.pad(helper, APART_PORT, Direction.NORTH);
                    LinkPortTests.linkAll(helper, SOURCE_PORT, APART_PORT);
                    LinkPortTests.carry(helper, ITEMS, TransferKind.ENERGY);
                    face(helper, SOURCE_PORT).link(ITEMS, TransferKind.ENERGY).setRole(true, false);
                    PortChannel door = face(helper, APART_PORT).link(ITEMS, TransferKind.ENERGY);
                    door.setRole(false, false);
                    door.setPush(true);
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    long left = energyHeld(helper, APART);
                    LOGGER.info("[compat] the door of a pad on a {}: {} FE charged, {} left in it, {} at the other end",
                            id, charged[0], left, ours.stored());
                    helper.assertTrue(ours.stored() > 0, "what the " + id + " pushes into the pad arrives at the other end");
                    helper.assertTrue(Math.abs(charged[0] - left - ours.stored()) <= slack,
                            "and none is lost: " + (charged[0] - left) + " left the " + id + ", " + ours.stored() + " arrived");
                })
                .thenSucceed();
    }

    /** Charge into the cell and back, with every FE at one end or the other at each stop. */
    private static void energyThereAndBack(GameTestHelper helper, String id) {
        Battery ours = behindAPad(helper, SOURCE, new Battery(10_000_000, 1_000_000, 100_000));
        long[] midway = new long[1];
        helper.startSequence()
                .thenExecute(() -> store(helper, APART, id, Direction.SOUTH))
                .thenIdle(5)
                .thenExecute(() -> sendTo(helper, TransferKind.ENERGY, APART_PORT))
                .thenIdle(100)
                .thenExecute(() -> {
                    long arrived = energyHeld(helper, APART);
                    helper.assertTrue(arrived > 0, "charge arrives in the " + id);
                    helper.assertValueEqual(ours.stored() + arrived, 1_000_000L, "and every FE is at one end or the other");
                    midway[0] = ours.stored();
                    turnRound(helper, TransferKind.ENERGY, APART_PORT);
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    helper.assertTrue(ours.stored() > midway[0], "charge comes back out of the " + id);
                    helper.assertValueEqual(ours.stored() + energyHeld(helper, APART), 1_000_000L, "and still none is missing");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ helpers

    /** The block of that id, from a mod that has to be here: a missing mod fails the test that wanted it. */
    static Block block(String id) {
        ResourceLocation key = ResourceLocation.parse(id);
        if (!ModList.get().isLoaded(key.getNamespace())) {
            throw new GameTestAssertException(key.getNamespace() + " is not loaded, and this test is about it");
        }
        return BuiltInRegistries.BLOCK.getOptional(key)
                .orElseThrow(() -> new GameTestAssertException("no block " + id));
    }

    static Item item(String id) {
        ResourceLocation key = ResourceLocation.parse(id);
        if (!ModList.get().isLoaded(key.getNamespace())) {
            throw new GameTestAssertException(key.getNamespace() + " is not loaded, and this test is about it");
        }
        return BuiltInRegistries.ITEM.getOptional(key)
                .orElseThrow(() -> new GameTestAssertException("no item " + id));
    }

    /**
     * Places the block as a player does: its item in hand, standing two blocks off on the side
     * the block is to face, a click on a plain block next to the spot. What the item carries
     * (Mekanism's side configuration) and what the block does when it is placed by someone both
     * happen. The rigs stand IN the platform's floor (a helper's y 1 is the template's y 0), so
     * the spot is emptied first and the block clicked is a floor block beside it, the one behind
     * the spot where there is one.
     */
    static void place(GameTestHelper helper, BlockPos pos, String id, Direction front) {
        Block block = block(id);
        ItemStack stack = new ItemStack(block.asItem());
        if (stack.isEmpty()) {
            throw new GameTestAssertException(id + " has no item to place it with");
        }
        ServerLevel level = helper.getLevel();
        aProfileCacheAsOnARealServer(level.getServer());
        ServerPlayer player = aPlayerWhoCanBeToldThings(helper);
        helper.setBlock(pos, Blocks.AIR);
        Direction towards = null;
        for (Direction side : List.of(front.getOpposite(), Direction.DOWN, front.getClockWise(),
                front.getCounterClockWise(), front, Direction.UP)) {
            BlockState beside = helper.getBlockState(pos.relative(side));
            if (beside.isSolidRender(level, helper.absolutePos(pos.relative(side))) && !beside.hasBlockEntity()) {
                towards = side;
                break;
            }
        }
        if (towards == null) {
            throw new GameTestAssertException("the rig: no plain block beside " + pos + " to place " + id + " against");
        }
        BlockPos clicked = helper.absolutePos(pos.relative(towards));
        Vec3 stance = Vec3.atBottomCenterOf(helper.absolutePos(pos)).relative(front, 2);
        player.moveTo(stance.x, stance.y, stance.z, front.getOpposite().toYRot(), 0);
        player.setYHeadRot(front.getOpposite().toYRot());
        player.setShiftKeyDown(PLACED_CROUCHING.contains(id));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(clicked).relative(towards.getOpposite(), 0.5),
                towards.getOpposite(), clicked, false);
        try {
            player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND, hit);
        } catch (RuntimeException thrown) {
            // NeoForge collects what a click places and lets go of it after the click. A click that
            // dies in between leaves the level collecting for good, and every later test with it.
            level.captureBlockSnapshots = false;
            level.capturedBlockSnapshots.clear();
            LOGGER.error("[compat] {} threw when a player placed it", id, thrown);
            throw new GameTestAssertException(id + " threw when a player placed it: " + thrown);
        }
        if (!helper.getBlockState(pos).is(block)) {
            throw new GameTestAssertException(id + " was not placed at " + pos + ", there is " + helper.getBlockState(pos));
        }
    }

    /**
     * The test player of the other suites has no connection at all, which is a null where a real
     * player never has one: Refined Storage and Mekanism both tell whoever places a block
     * something. This one has a connection, and what is sent down it goes nowhere.
     */
    private static ServerPlayer aPlayerWhoCanBeToldThings(GameTestHelper helper) {
        ServerPlayer player = LinkPortTests.testPlayer(helper, "compat");
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        // The listener makes itself the player's connection in its constructor.
        new ServerGamePacketListenerImpl(helper.getLevel().getServer(), connection, player,
                CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override
            public void send(Packet<?> packet) {
            }

            @Override
            public void send(Packet<?> packet, @Nullable PacketSendListener listener) {
            }
        };
        if (player.connection == null) {
            throw new GameTestAssertException("the rig: the test player has no connection");
        }
        return player;
    }

    /**
     * A gametest server is built without a profile cache ({@code GameTestServer.NO_SERVICES}) and
     * a real server never is. Mekanism asks it for the owner's name whenever a player places one
     * of its blocks, and the server dies of the null. So the compat run, and only it, gets an
     * empty cache behind a repository that finds nobody and never goes online. The field is final
     * and has no setter, hence the reflection; when that fails the test says so.
     */
    private static void aProfileCacheAsOnARealServer(MinecraftServer server) {
        if (server.getProfileCache() != null) {
            return;
        }
        try {
            Field field = MinecraftServer.class.getDeclaredField("services");
            field.setAccessible(true);
            Services bare = (Services) field.get(server);
            GameProfileRepository nobody = (names, callback) -> {
            };
            field.set(server, new Services(bare.sessionService(), bare.servicesKeySet(), nobody,
                    new GameProfileCache(nobody, new File("usercache.json"))));
        } catch (ReflectiveOperationException | RuntimeException thrown) {
            throw new GameTestAssertException("the gametest server could not be given a profile cache: " + thrown);
        }
        if (server.getProfileCache() == null) {
            throw new GameTestAssertException("the gametest server still has no profile cache");
        }
    }

    /** The block placed by a player, with a pad on its south face, as every pad rig is laid. */
    private static void store(GameTestHelper helper, BlockPos pos, String id, Direction front) {
        place(helper, pos, id, front);
        LinkPortTests.pad(helper, pos.south(), Direction.NORTH);
    }

    /** A pad on that side of a block, looking at it. */
    private static PortFace padOn(GameTestHelper helper, BlockPos host, Direction side) {
        BlockPos at = host.relative(side);
        LinkPortTests.pad(helper, at, side.getOpposite());
        PortFace pad = helper.getBlockEntity(at) instanceof LinkPortBlockEntity port ? port.face(side.getOpposite()) : null;
        if (pad == null) {
            throw new GameTestAssertException("the rig: no pad at " + at + " looking " + side.getOpposite());
        }
        return pad;
    }

    /** Swaps who sends and who receives on the first channel. */
    private static void turnRound(GameTestHelper helper, TransferKind kind) {
        turnRound(helper, kind, NEAR_PORT);
    }

    private static void turnRound(GameTestHelper helper, TransferKind kind, BlockPos other) {
        face(helper, SOURCE_PORT).link(ITEMS, kind).setRole(true, false);
        face(helper, other).link(ITEMS, kind).setRole(false, true);
    }

    /** {@code send}, to a pad that is not the one next door. */
    private static void sendTo(GameTestHelper helper, TransferKind kind, BlockPos receiver) {
        LinkPortTests.linkAll(helper, SOURCE_PORT, receiver);
        LinkPortTests.carry(helper, ITEMS, kind);
        face(helper, SOURCE_PORT).link(ITEMS, kind).setRole(false, true);
        face(helper, receiver).link(ITEMS, kind).setRole(true, false);
    }

    /** What a pad on the south face is given, which is what every rig here has. */
    private static IItemHandler itemsOf(GameTestHelper helper, BlockPos pos) {
        IItemHandler handler = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(pos), Direction.SOUTH);
        if (handler == null) {
            throw new GameTestAssertException("nothing at " + pos + " holds items on its south face: " + helper.getBlockState(pos));
        }
        return handler;
    }

    private static IFluidHandler fluidOf(GameTestHelper helper, BlockPos pos) {
        IFluidHandler handler = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(pos), Direction.SOUTH);
        if (handler == null) {
            throw new GameTestAssertException("nothing at " + pos + " holds fluid on its south face: " + helper.getBlockState(pos));
        }
        return handler;
    }

    private static long held(GameTestHelper helper, BlockPos pos, Item item) {
        IItemHandler handler = itemsOf(helper, pos);
        long found = 0;
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack stack = handler.getStackInSlot(slot);
            if (stack.is(item)) {
                found += stack.getCount();
            }
        }
        return found;
    }

    private static long fluidHeld(GameTestHelper helper, BlockPos pos, Fluid fluid) {
        IFluidHandler handler = fluidOf(helper, pos);
        long found = 0;
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            FluidStack stack = handler.getFluidInTank(tank);
            if (stack.is(fluid)) {
                found += stack.getAmount();
            }
        }
        return found;
    }

    /** Read with no side, which every block answers whatever its faces are set to. */
    private static long energyHeld(GameTestHelper helper, BlockPos pos) {
        IEnergyStorage handler = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(pos), null);
        if (handler == null) {
            throw new GameTestAssertException("nothing at " + pos + " holds energy: " + helper.getBlockState(pos));
        }
        return handler.getEnergyStored();
    }

    /** Puts {@code count} of an item in, a stack a call, the way a pipe would. */
    private static void fill(GameTestHelper helper, BlockPos pos, Item item, int count) {
        IItemHandler handler = itemsOf(helper, pos);
        int left = count;
        while (left > 0) {
            ItemStack stack = new ItemStack(item, Math.min(left, 64));
            ItemStack refused = stack;
            for (int slot = 0; slot < handler.getSlots() && !refused.isEmpty(); slot++) {
                refused = handler.insertItem(slot, refused, false);
            }
            if (!refused.isEmpty()) {
                throw new GameTestAssertException("the rig: " + helper.getBlockState(pos) + " took only "
                        + (count - left + stack.getCount() - refused.getCount()) + " of " + count);
            }
            left -= stack.getCount();
        }
    }

    /** The block entity as it would be written to disk, for what a mod shows nowhere else. */
    private static String saved(GameTestHelper helper, BlockPos pos) {
        BlockEntity blockEntity = helper.getBlockEntity(pos);
        return blockEntity == null ? "nothing" : blockEntity.saveWithoutMetadata(helper.getLevel().registryAccess()).toString();
    }

    /** One row of the table: the state's facing, then per kind which faces carry what. */
    private static String describe(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(pos);
        BlockState state = level.getBlockState(at);
        Map<String, List<String>> rows = new LinkedHashMap<>();
        for (int index = -1; index < Direction.values().length; index++) {
            @Nullable Direction side = index < 0 ? null : Direction.values()[index];
            String name = side == null ? "-" : side.getName().substring(0, 1).toUpperCase();
            String found;
            try {
                found = items(level.getCapability(Capabilities.ItemHandler.BLOCK, at, side))
                        + fluid(level.getCapability(Capabilities.FluidHandler.BLOCK, at, side))
                        + energy(level.getCapability(Capabilities.EnergyStorage.BLOCK, at, side));
            } catch (RuntimeException thrown) {
                found = " THREW " + thrown;
            }
            rows.computeIfAbsent(found.isEmpty() ? " nothing" : found, key -> new ArrayList<>()).add(name);
        }
        StringBuilder line = new StringBuilder();
        state.getValues().forEach((property, value) -> {
            if (property.getName().contains("facing") || property.getName().equals("axis")) {
                line.append(property.getName()).append('=').append(value).append(' ');
            }
        });
        rows.forEach((found, sides) -> line.append("| ").append(String.join("", sides)).append(':').append(found).append(' '));
        return line.toString().trim();
    }

    private static String items(@Nullable IItemHandler handler) {
        if (handler == null) {
            return "";
        }
        int deepest = 0;
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            deepest = Math.max(deepest, handler.getSlotLimit(slot));
        }
        return " items " + handler.getSlots() + " slots to " + deepest;
    }

    private static String fluid(@Nullable IFluidHandler handler) {
        if (handler == null) {
            return "";
        }
        int deepest = 0;
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            deepest = Math.max(deepest, handler.getTankCapacity(tank));
        }
        return " fluid " + handler.getTanks() + " tanks to " + deepest;
    }

    private static String energy(@Nullable IEnergyStorage handler) {
        if (handler == null) {
            return "";
        }
        return " energy " + handler.getEnergyStored() + "/" + handler.getMaxEnergyStored()
                + (handler.canReceive() ? " in" : "") + (handler.canExtract() ? " out" : "");
    }
}
