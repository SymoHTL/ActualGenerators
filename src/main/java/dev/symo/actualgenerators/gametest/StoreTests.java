package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.menu.DepotList;
import dev.symo.actualgenerators.menu.DepotMenu;
import dev.symo.actualgenerators.menu.FluxVaultMenu;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.menu.MultiblockControllerMenu;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.StoreMenu;
import dev.symo.actualgenerators.menu.StratumTankMenu;
import dev.symo.actualgenerators.menu.WindowAnswer;
import dev.symo.actualgenerators.menu.WindowBlock;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.CrateBlock;
import dev.symo.actualgenerators.storage.CrateBlockEntity;
import dev.symo.actualgenerators.storage.CrateContents;
import dev.symo.actualgenerators.storage.DepotBlockEntity;
import dev.symo.actualgenerators.storage.DepotStock;
import dev.symo.actualgenerators.storage.FluidLayer;
import dev.symo.actualgenerators.storage.FluxRackBlockEntity;
import dev.symo.actualgenerators.storage.FluxVaultBlockEntity;
import dev.symo.actualgenerators.storage.ItemFamily;
import dev.symo.actualgenerators.storage.KeepsContents;
import dev.symo.actualgenerators.storage.LayeredTank;
import dev.symo.actualgenerators.storage.StorageRing;
import dev.symo.actualgenerators.storage.StoreAddOn;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import dev.symo.actualgenerators.storage.StratumTankBlockEntity;
import dev.symo.actualgenerators.storage.TankLayers;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import java.util.Set;

/** The Stratum Tank, the Flux Vault and the Depot, and the rack and the Crate that go inside. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public class StoreTests {
    private static final String PLATFORM = "platform";
    private static final String ARENA = "arena";
    private static final String FIELD = "field";
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    private static final BlockPos SPOT = new BlockPos(2, 2, 2);
    /** Ticks a laid structure has had its look at itself after. */
    private static final int STANDS = 5;

    // ------------------------------------------------------------------ the rack and the vault

    /** Ten times each crystal, and the whole of it the more often the nearer it comes to the crystals of a full vault of nine. */
    @GameTest(template = ARENA)
    public static void aVaultHoldsTenTimesItsCrystalsAndMoreTheMoreThereAre(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.vault(helper, CORNER, 5);
        StoreRigs.rack(helper, rig.inside(0, 0, 0), 0);
        StoreRigs.rack(helper, rig.inside(1, 0, 0), 0);
        StoreRigs.rack(helper, rig.inside(2, 2, 2), 4);
        rig.lay(HatchKind.ENERGY);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    FluxVaultBlockEntity vault = rig.vault();
                    helper.assertValueEqual(List.of(vault.crystals(0), vault.crystals(1), vault.crystals(4)), List.of(8, 0, 4),
                            "the Lead, Nickel and Darmstadtium crystals the vault counts");
                    int factor = ServerConfig.valueOr(ServerConfig.VAULT_CRYSTAL_FACTOR, 10);
                    double largest = ServerConfig.valueOr(ServerConfig.STORE_LARGEST_SIZE_FACTOR, 20.0);
                    double alone = factor * (8.0 * crystal(0).capacity() + 4.0 * crystal(4).capacity());
                    helper.assertValueEqual(vault.energyStorage().capacity(), Math.round(alone * Math.pow(largest, 12.0 / 1_372)),
                            "FE a vault holds with eight Lead and four Darmstadtium crystals");
                    double lead = factor * (double) crystal(0).capacity();
                    helper.assertValueEqual(FluxVaultBlockEntity.capacityOf(new int[]{1_372, 0, 0, 0, 0}, null), Math.round(1_372 * lead * largest),
                            "FE of a full vault of nine");
                    helper.assertValueEqual(FluxVaultBlockEntity.capacityOf(new int[]{2_744, 0, 0, 0, 0}, null), Math.round(2_744 * lead * largest),
                            "FE of twice as many: no more a crystal than in one of nine");
                })
                .thenSucceed();
    }

    /** Each quarter of a rack's face is a cell: a crystal goes in there, a second one hands the first back. */
    @GameTest(template = PLATFORM)
    public static void eachCellOfARackIsClickedOnItsOwn(GameTestHelper helper) {
        helper.setBlock(SPOT, ModBlocks.FLUX_RACK.get());
        FluxRackBlockEntity rack = EnergyBalanceTests.at(helper, SPOT, FluxRackBlockEntity.class);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        for (Direction face : Direction.Plane.HORIZONTAL) {
            for (int cell = 0; cell < FluxRackBlockEntity.CELLS; cell++) {
                ItemStack held = new ItemStack(crystal(cell), 2);
                FluxCrystalItem.setEnergy(held, 1_000L * (cell + 1));
                player.setItemInHand(InteractionHand.MAIN_HAND, held);
                click(helper, player, SPOT, face, cell % 2 == 0 ? 0.25 : 0.75, cell < 2 ? 0.75 : 0.25, false);
                helper.assertTrue(rack.crystal(cell).is(crystal(cell)), "the click on the " + face + " face's cell " + cell
                        + " put the crystal in there, but it holds " + rack.crystal(cell));
                helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "crystals left of two in the hand");
                helper.assertValueEqual(FluxCrystalItem.energyOf(rack.crystal(cell)), 1_000L * (cell + 1), "FE on the crystal in the cell");
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(crystal(4)));
            click(helper, player, SPOT, face, 0.25, 0.75, false);
            helper.assertTrue(rack.crystal(0).is(crystal(4)), "a crystal clicked into a full cell takes its place");
            helper.assertValueEqual(count(player, crystal(0)), 1, "and the one that was in there is the player's again");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            click(helper, player, SPOT, face, 0.25, 0.75, false);
            helper.assertTrue(rack.crystal(0).is(crystal(4)), "a click with a stick in the hand takes no crystal out");
            for (int cell = 0; cell < FluxRackBlockEntity.CELLS; cell++) {
                player.getInventory().clearContent();
                click(helper, player, SPOT, face, cell % 2 == 0 ? 0.25 : 0.75, cell < 2 ? 0.75 : 0.25, false);
                helper.assertTrue(rack.crystal(cell).isEmpty(), "an empty hand takes cell " + cell + "'s crystal out");
                helper.assertValueEqual(count(player, crystal(cell == 0 ? 4 : cell)), 1, "and holds it, from cell " + cell);
            }
            player.getInventory().clearContent();
        }
        helper.succeed();
    }

    /** A rack and up to four crystals on a crafting grid, any metals together: the same rack, filled. */
    @GameTest(template = PLATFORM)
    public static void aRackIsFilledOnTheCraftingGrid(GameTestHelper helper) {
        ItemStack charged = new ItemStack(crystal(2));
        FluxCrystalItem.setEnergy(charged, 12_345L);
        ItemStack made = craft(helper, ModBlocks.FLUX_RACK.toStack(), new ItemStack(crystal(0)), charged, new ItemStack(crystal(4)));
        NonNullList<ItemStack> cells = FluxRackBlockEntity.crystalsIn(made);
        helper.assertValueEqual(cells.stream().map(ItemStack::getItem).toList(),
                List.<Item>of(crystal(0), crystal(2), crystal(4), Items.AIR), "the cells of a rack crafted with three crystals");
        helper.assertValueEqual(FluxCrystalItem.energyOf(cells.get(1)), 12_345L, "FE on the crystal that was charged");
        ItemStack more = craft(helper, made, new ItemStack(crystal(1)));
        helper.assertValueEqual(FluxRackBlockEntity.crystalsIn(more).stream().map(ItemStack::getItem).toList(),
                List.<Item>of(crystal(0), crystal(2), crystal(4), crystal(1)), "and once more with a fourth");
        helper.assertTrue(craft(helper, ModBlocks.FLUX_RACK.toStack(), new ItemStack(crystal(0)), new ItemStack(crystal(0)),
                new ItemStack(crystal(0)), new ItemStack(crystal(0)), new ItemStack(crystal(0))).isEmpty(), "five crystals fit no rack");
        helper.succeed();
    }

    /** The charge of the crystals in a rack goes into the vault once. */
    @GameTest(template = ARENA)
    public static void aVaultTakesOverWhatItsCrystalsHold(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.vault(helper, CORNER, 5);
        FluxRackBlockEntity rack = StoreRigs.rack(helper, rig.inside(0, 0, 0), 0);
        ItemStack full = new ItemStack(crystal(0));
        FluxCrystalItem.setEnergy(full, 1_500_000L);
        rack.put(0, full);
        rig.lay(HatchKind.ENERGY);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    helper.assertValueEqual(rig.vault().energyStorage().stored(), 1_500_000L, "FE the vault took over from the crystal");
                    helper.assertValueEqual(FluxCrystalItem.energyOf(rack.crystal(0)), 0L, "FE left on the crystal");
                })
                .thenSucceed();
    }

    /** A vault that holds more than its crystals have room for, as an older version let it, gives of it and takes none. */
    @GameTest(template = ARENA)
    public static void aVaultThatHoldsTooMuchGivesAndTakesNothing(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.vault(helper, CORNER, 5);
        StoreRigs.rack(helper, rig.inside(0, 0, 0), 0);
        rig.lay(HatchKind.ENERGY);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    rig.vault().energyStorage().bring(2 * rig.vault().energyStorage().capacity());
                    IEnergyStorage in = energy(helper, rig.crown(), Direction.UP);
                    IEnergyStorage out = energy(helper, rig.floor(), Direction.EAST);
                    helper.assertValueEqual(in.receiveEnergy(1_000, false), 0, "FE it takes while it holds more than it has room for");
                    helper.assertValueEqual(out.extractEnergy(1_000, false), 1_000, "FE it gives all the same");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the tank

    /** Several fluids in one tank: every open hatch and the controller's front give any of them, a Filter picks. */
    @GameTest(template = ARENA)
    public static void anyDoorOfATankGivesAnyOfItsFluids(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.tank(helper, CORNER, 5).lay(HatchKind.FLUID);
        FluidStack lava = new FluidStack(Fluids.LAVA, 4_000);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    IFluidHandler in = fluids(helper, rig.crown(), Direction.UP);
                    helper.assertValueEqual(in.fill(new FluidStack(Fluids.WATER, 9_000), FluidAction.EXECUTE), 9_000, "mB of water taken");
                    helper.assertValueEqual(in.fill(lava.copyWithAmount(9_000), FluidAction.EXECUTE), 9_000, "mB of lava taken beside it");
                    helper.assertTrue(in.drain(lava, FluidAction.EXECUTE).isEmpty(), "an input hatch gives nothing");

                    IFluidHandler out = fluids(helper, rig.floor(), Direction.EAST);
                    helper.assertValueEqual(out.fill(lava, FluidAction.EXECUTE), 0, "mB an output hatch takes");
                    helper.assertTrue(FluidStack.matches(out.drain(lava, FluidAction.EXECUTE), lava), "it gives the lava asked for by name");
                    helper.assertValueEqual(shown(out), 2, "fluids it shows with no Filter in it");
                    rig.hatch(rig.floor()).filter().setStackInSlot(0, StoreRigs.only(lava));
                    helper.assertValueEqual(shown(out), 1, "fluids it shows with a Filter for lava in it");
                    helper.assertTrue(out.drain(new FluidStack(Fluids.WATER, 1_000), FluidAction.EXECUTE).isEmpty(), "the water it no longer gives");
                    helper.assertTrue(out.drain(500, FluidAction.EXECUTE).is(Fluids.LAVA), "asked for any fluid it gives the Filter's");

                    IFluidHandler front = fluids(helper, rig.controllerPos(), Direction.NORTH);
                    helper.assertValueEqual(front.drain(new FluidStack(Fluids.WATER, 1_000), FluidAction.EXECUTE).getAmount(), 1_000,
                            "mB of water out of the controller's front");
                    helper.assertValueEqual(front.fill(new FluidStack(Fluids.WATER, 1_000), FluidAction.EXECUTE), 1_000, "and into it");
                    helper.assertValueEqual(rig.tank().tank().stored(), 9_000L + 9_000 - 4_500, "mB left in the tank");
                })
                .thenSucceed();
    }

    /** A bucket on a tank's input hatch only pours in, on its output hatch it only takes out. */
    @GameTest(template = ARENA)
    public static void aBucketOnATanksHatchGoesTheHatchsWay(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.tank(helper, CORNER, 5).lay(HatchKind.FLUID);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    LayeredTank tank = rig.tank().tank();
                    tank.fill(new FluidStack(Fluids.WATER, 5_000), FluidAction.EXECUTE);
                    bucket(helper, player, rig.crown(), Direction.UP, Items.LAVA_BUCKET, Items.BUCKET);
                    helper.assertValueEqual(tank.stored(), 6_000L, "mB after a lava bucket on the input hatch");
                    bucket(helper, player, rig.crown(), Direction.UP, Items.BUCKET, Items.BUCKET);
                    bucket(helper, player, rig.floor(), Direction.EAST, Items.LAVA_BUCKET, Items.LAVA_BUCKET);
                    helper.assertValueEqual(tank.stored(), 6_000L, "mB after an empty bucket on the input and a full one on the output hatch");
                    bucket(helper, player, rig.floor(), Direction.EAST, Items.BUCKET, Items.LAVA_BUCKET);
                    helper.assertValueEqual(tank.stored(), 5_000L, "mB after an empty bucket on the output hatch took the lava, the lowest layer");
                })
                .thenSucceed();
    }

    /** So many kinds and no more; the room is shared, and a kind that ran out makes place for another. */
    @GameTest(template = PLATFORM)
    public static void aTankKeepsAFewKindsAtTheMost(GameTestHelper helper) {
        LayeredTank tank = new LayeredTank(() -> 10_000, () -> 2, () -> {
        });
        FluidStack brine = new FluidStack(dev.symo.actualgenerators.registry.ModFluids.THERMAL_BRINE.source().get(), 1_000);
        tank.fill(new FluidStack(Fluids.WATER, 6_000), FluidAction.EXECUTE);
        helper.assertValueEqual(tank.fill(new FluidStack(Fluids.LAVA, 6_000), FluidAction.EXECUTE), 4_000, "mB of lava into the room the water left");
        tank.drain(new FluidStack(Fluids.WATER, 2_000), FluidAction.EXECUTE);
        helper.assertValueEqual(tank.fill(brine, FluidAction.EXECUTE), 0, "mB of a third kind into a tank for two");
        tank.drain(new FluidStack(Fluids.WATER, 4_000), FluidAction.EXECUTE);
        helper.assertValueEqual(tank.fill(brine, FluidAction.EXECUTE), 1_000, "mB of it once the water is gone");
        helper.assertValueEqual(tank.layers().size(), 2, "kinds in the tank");
        helper.succeed();
    }

    /** The layers as they are drawn: as high as there is of each, a drop still seen, and never over the top. */
    @GameTest(template = PLATFORM)
    public static void aTanksLayersFillItsHeight(GameTestHelper helper) {
        List<FluidLayer> fluids = Stream.of(new FluidStack(Fluids.LAVA, 1), new FluidStack(Fluids.WATER, 50_000), new FluidStack(Fluids.WATER, 2)).map(FluidLayer::of).toList();
        float[] half = TankLayers.heights(fluids, 100_000, 7, 0.125F);
        helper.assertTrue(half[0] == 0.125F && half[1] == 3.5F && half[2] == 0.125F,
                "a tank half full of water with a drop below and above it: " + Arrays.toString(half));
        float[] over = TankLayers.heights(fluids, 10_000, 7, 0.125F);
        helper.assertTrue(over[0] == 0.125F && over[1] == 6.75F && over[2] == 0.125F,
                "one that holds five times its room stands full to the top: " + Arrays.toString(over));
        float[] even = TankLayers.heights(List.of(FluidLayer.of(new FluidStack(Fluids.LAVA, 50_000)), FluidLayer.of(new FluidStack(Fluids.WATER, 50_000))),
                10_000, 7, 0.125F);
        helper.assertTrue(even[0] == 3.5F && even[1] == 3.5F, "and of two there is as much of, each has half: " + Arrays.toString(even));
        helper.assertValueEqual(TankLayers.heights(List.of(), 0, 7, 0.125F).length, 0, "layers of an empty tank that does not stand");
        helper.succeed();
    }

    /** The fluids leave on the controller and come back with it; a hatch reports how full the tank is. */
    @GameTest(template = ARENA)
    public static void aTanksFluidsLeaveOnItsController(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.tank(helper, CORNER, 3).lay(HatchKind.FLUID);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    StratumTankBlockEntity tank = rig.tank();
                    helper.assertValueEqual(tank.report(HatchSignal.ITEMS), 0, "the signal of an empty tank");
                    tank.tank().fill(new FluidStack(Fluids.WATER, 3_000), FluidAction.EXECUTE);
                    helper.assertValueEqual(tank.report(HatchSignal.ITEMS), 1, "of one with three buckets in it");
                    tank.tank().fill(new FluidStack(Fluids.LAVA, Integer.MAX_VALUE), FluidAction.EXECUTE);
                    helper.assertValueEqual(tank.report(HatchSignal.ITEMS), 15, "and of a full one");
                    ItemStack controller = takenDown(helper, player, rig.controllerPos());
                    player.setItemInHand(InteractionHand.MAIN_HAND, controller);
                    player.setYRot(0);
                    click(helper, player, rig.controllerPos().west(), Direction.EAST, 0.5, 0.5, true);
                })
                .thenExecuteAfter(STANDS, () -> {
                    LayeredTank tank = rig.tank().tank();
                    helper.assertValueEqual(tank.stored(), tank.capacity(), "mB in the tank that stands again");
                    helper.assertValueEqual(tank.layers().size(), 2, "kinds in it");
                    LogicPadTests.rightClick(helper, player, rig.controllerPos(), false);
                    if (!(player.containerMenu instanceof StratumTankMenu window)) {
                        throw new GameTestAssertException("a click on the tank opens its window");
                    }
                    window.broadcastChanges();
                    int lava = window.fluidAt(0).fluid().is(Fluids.LAVA) ? 0 : 1;
                    window.setCarried(new ItemStack(Items.BUCKET));
                    window.clickMenuButton(player, StratumTankMenu.BUTTON_FLUID + lava);
                    helper.assertTrue(window.getCarried().is(Items.LAVA_BUCKET), "a bucket on the lava's row of the window comes up with lava, not "
                            + window.getCarried());
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the Crate and the Depot

    /** A Crate on its own: a stack goes in by a click, an empty hand takes one, a pipe does both. */
    @GameTest(template = PLATFORM)
    public static void aCrateOnItsOwnIsADrawer(GameTestHelper helper) {
        CrateBlockEntity crate = StoreRigs.crate(helper, SPOT, ItemStack.EMPTY, 0);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_INGOT, 40));
        LogicPadTests.rightClick(helper, player, SPOT, false);
        helper.assertTrue(player.getMainHandItem().isEmpty(), "the click put all forty ingots in");
        helper.assertValueEqual(LogicPadTests.heard(player), List.of("message.actualgenerators.crate.holds"), "and says what is in it");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT, 5));
        LogicPadTests.rightClick(helper, player, SPOT, false);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 5, "dirt still in the hand: a Crate holds one kind");
        helper.assertValueEqual(LogicPadTests.heard(player).getLast(), "message.actualgenerators.crate.another_kind", "and the player is told so");
        helper.assertValueEqual(crate.saysWhyNot(new ItemStack(Items.DIRT)).getString(), "This Crate takes only Iron Ingot", "with what does go in");
        IItemHandler pipe = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(SPOT), Direction.UP);
        helper.assertTrue(pipe != null && ItemHandlerHelper.insertItem(pipe, new ItemStack(Items.IRON_INGOT, 91), false).isEmpty(),
                "a pipe puts ingots in");
        for (Item form : List.of(Items.IRON_BLOCK, Items.IRON_NUGGET)) {
            helper.assertValueEqual(ItemHandlerHelper.insertItemStacked(pipe, new ItemStack(form, 9), false).getCount(), 9, "of nine " + form + ", those a Crate of ingots does not take");
        }
        helper.assertValueEqual(crate.count(), 131L, "ingots in it");
        helper.assertValueEqual(seen(pipe), Map.of(Items.IRON_INGOT, 131), "what a pipe sees in it");
        helper.assertValueEqual(taken(pipe, Items.IRON_INGOT, 1), 1, "ingots a pipe takes");
        helper.assertTrue(helper.getBlockState(SPOT).getValue(CrateBlock.FILL) > 0, "its window shows something in it");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        LogicPadTests.rightClick(helper, player, SPOT, true);
        helper.assertValueEqual(count(player, Items.IRON_INGOT), 0, "a crouched click only asks");
        LogicPadTests.rightClick(helper, player, SPOT, false);
        helper.assertValueEqual(count(player, Items.IRON_INGOT), 64, "ingots an empty hand takes");
        helper.succeed();
    }

    /** A Crate leaves with what is in it, and one that holds something goes into no other: that has no end. */
    @GameTest(template = PLATFORM)
    public static void aFullCrateGoesIntoNoCrate(GameTestHelper helper) {
        StoreRigs.crate(helper, SPOT, new ItemStack(Items.COBBLESTONE), 1_000);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        ItemStack full = takenDown(helper, player, SPOT);
        helper.assertTrue(full.has(ModDataComponents.CRATE.get()), "the thousand cobblestone left in the Crate: " + full);
        CrateBlockEntity other = StoreRigs.crate(helper, SPOT, ItemStack.EMPTY, 0);
        helper.assertValueEqual(other.insert(full, 1, false), 0, "full Crates another Crate takes");
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIRT), full)));
        ItemStack bundle = new ItemStack(Items.BUNDLE);
        bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(List.of(box)));
        helper.assertValueEqual(other.insert(box, 1, true), 0, "shulker boxes with a full Crate in them another Crate takes");
        helper.assertValueEqual(other.insert(bundle, 1, true), 0, "bundles with such a box in them it takes");
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIRT))));
        helper.assertValueEqual(other.insert(box, 1, true), 1, "shulker boxes of dirt it takes");
        player.setItemInHand(InteractionHand.MAIN_HAND, full);
        LogicPadTests.rightClick(helper, player, SPOT, false);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "the full Crate is still in the hand");
        helper.assertValueEqual(LogicPadTests.heard(player).getLast(), "message.actualgenerators.crate.no_filled_ones", "and the player is told why");
        helper.assertValueEqual(other.insert(ModBlocks.CRATE.toStack(), 1, false), 1, "empty ones it does");
        helper.succeed();
    }

    /**
     * What a Crate's item holds stands on it once: as the form it is counted in and the form it is shown
     * in it would be there twice, and four times on a Crate in a box in a Crate.
     */
    @GameTest(template = PLATFORM)
    public static void aCratesItemNamesWhatItHoldsOnce(GameTestHelper helper) {
        String name = "n".repeat(500);
        ItemStack paper = new ItemStack(Items.PAPER);
        paper.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        var registries = helper.getLevel().registryAccess();
        var ops = registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        for (CrateContents held : List.of(new CrateContents(paper, 5, paper.copy(), 1),
                new CrateContents(new ItemStack(Items.IRON_NUGGET), 90, new ItemStack(Items.IRON_INGOT), 9))) {
            var saved = CrateContents.CODEC.encodeStart(ops, held).getOrThrow();
            RegistryFriendlyByteBuf sent = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
            CrateContents.STREAM_CODEC.encode(sent, held);
            helper.assertTrue(saved.toString().split(name, -1).length <= 2 && sent.readableBytes() < 2 * name.length(),
                    "what is in a Crate is written once, but the save says " + (saved.toString().split(name, -1).length - 1)
                            + " times and a client is sent " + sent.readableBytes() + " bytes");
            for (CrateContents read : List.of(CrateContents.CODEC.parse(ops, saved).getOrThrow(), CrateContents.STREAM_CODEC.decode(sent))) {
                helper.assertTrue(read.equals(held) && ItemStack.isSameItemSameComponents(read.shown(), held.shown())
                        && read.each() == held.each(), "and reads as it was: " + read + " of " + held);
            }
        }
        helper.succeed();
    }

    /** One fluid named twice on an item, more of it than a number holds: the tank has as much as it can say. */
    @GameTest(template = PLATFORM)
    public static void aTankNeverHoldsLessThanNothing(GameTestHelper helper) {
        LayeredTank tank = new LayeredTank(() -> 1_000, () -> 4, () -> {
        });
        FluidLayer most = new FluidLayer(new FluidStack(Fluids.WATER, 1), Long.MAX_VALUE - 1);
        tank.set(List.of(most, most));
        helper.assertValueEqual(tank.layers().getFirst().amount(), Long.MAX_VALUE, "mB of water in it");
        helper.assertValueEqual(tank.stored(), Long.MAX_VALUE, "mB in it");
        helper.assertValueEqual(tank.room(), 0L, "and the room it has left");
        tank.save(helper.getLevel().registryAccess());
        helper.succeed();
    }

    /**
     * A metal is one amount in a Depot with a Compression Add-on, and every door shows it once, as ingots: what counts the slots would
     * else have the same iron three times. A Filter in the hatch gives another form.
     */
    @GameTest(template = ARENA)
    public static void aDepotCountsAMetalAsOneAmount(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.depot(helper, CORNER, 5).with(StoreAddOn.COMPRESSION);
        StoreRigs.crate(helper, rig.inside(0, 0, 0), ItemStack.EMPTY, 0);
        StoreRigs.crate(helper, rig.inside(2, 1, 2), new ItemStack(Items.DIRT), 7);
        rig.lay(HatchKind.ITEM);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    DepotStock stock = rig.depot().stock();
                    helper.assertValueEqual(stock.crateCount(), 2, "Crates the Depot counts");
                    helper.assertTrue(ItemHandlerHelper.insertItem(items(helper, rig.crown(), Direction.UP), new ItemStack(Items.IRON_BLOCK, 2), false).isEmpty(),
                            "two blocks of iron go in at the top");
                    IItemHandler out = items(helper, rig.floor(), Direction.EAST);
                    Map<Item, Integer> dirtAndIngots = Map.of(Items.DIRT, 7, Items.IRON_INGOT, 18);
                    helper.assertValueEqual(seen(out), dirtAndIngots, "what the hatch in the floor shows");
                    helper.assertValueEqual(seen(items(helper, rig.crown(), Direction.UP)), dirtAndIngots, "what the hatch in the crown shows");
                    IItemHandler front = items(helper, rig.controllerPos(), Direction.NORTH);
                    helper.assertValueEqual(seen(front), dirtAndIngots, "what the controller's front shows");
                    helper.assertTrue(ItemHandlerHelper.insertItemStacked(front, new ItemStack(Items.IRON_BLOCK), false).isEmpty()
                            && ItemHandlerHelper.insertItem(front, new ItemStack(Items.IRON_NUGGET, 9), false).isEmpty(),
                            "with no Crate empty another block of iron and nine nuggets go in all the same");
                    helper.assertTrue(ItemHandlerHelper.insertItem(front, new ItemStack(Items.GOLD_INGOT), true).getCount() == 1, "gold finds no Crate");
                    helper.assertValueEqual(taken(out, Items.IRON_INGOT, 10), 10, "of the 28 ingots now, taken as ingots");
                    out(rig, Items.IRON_NUGGET);
                    helper.assertValueEqual(seen(out), Map.of(Items.IRON_NUGGET, 162), "what the hatch shows with a Filter for nuggets");
                    // Each of two Crates has 1.02 times the room of one alone.
                    helper.assertValueEqual(out.getSlotLimit(1), 66_691 * 9, "how many nuggets it says there is room for");
                    helper.assertValueEqual(taken(out, Items.IRON_NUGGET, 5), 5, "nuggets out at the foot");
                    out(rig, Items.IRON_BLOCK);
                    helper.assertValueEqual(seen(out), Map.of(Items.IRON_BLOCK, 1), "what it shows with a Filter for blocks, of 157 nuggets");
                    helper.assertValueEqual(taken(out, Items.IRON_BLOCK, 64), 1, "blocks out");
                    out(rig, Items.IRON_NUGGET, Items.IRON_BLOCK, Items.IRON_INGOT);
                    helper.assertValueEqual(seen(out), Map.of(Items.IRON_INGOT, 8), "what it shows with a Filter for all three, of 76 nuggets");
                    helper.assertValueEqual(taken(out, Items.DIRT, 1), 0, "dirt out of a hatch whose Filter names iron");
                    helper.assertValueEqual(taken(out, Items.IRON_INGOT, 64), 8, "ingots out");
                    helper.assertValueEqual(seen(front), Map.of(Items.DIRT, 7), "what a door shows of four nuggets: less than one ingot is none");
                    helper.assertValueEqual(total(stock), 4L + 7, "the four are there all the same");
                    out(rig, Items.IRON_NUGGET);
                    helper.assertValueEqual(taken(out, Items.IRON_NUGGET, 64), 4, "and come out through a Filter for nuggets");
                    helper.assertValueEqual(stock.emptyCrates(), 1, "Crates with nothing in them again");
                    helper.assertTrue(rig.depot().itemsForSide(Direction.EAST) == null, "the controller has no door in its side");
                    helper.assertTrue(ItemHandlerHelper.insertItem(items(helper, rig.controllerPos(), Direction.NORTH), new ItemStack(Items.DIRT), false).isEmpty(),
                            "the controller's front takes dirt");
                })
                .thenSucceed();
    }

    /** The items are the Crates' own: no wall, no controller and no hatch takes one of them with it. */
    @GameTest(template = ARENA)
    public static void aDepotTakenDownLeavesItsItemsInTheCrates(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.depot(helper, CORNER, 5).with(StoreAddOn.COMPRESSION);
        CrateBlockEntity iron = StoreRigs.crate(helper, rig.inside(0, 0, 0), ItemStack.EMPTY, 0);
        CrateBlockEntity dirt = StoreRigs.crate(helper, rig.inside(1, 0, 0), ItemStack.EMPTY, 0);
        helper.setBlock(rig.crown(), ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.NONE).get());
        rig.hatch(rig.crown()).items().insertItem(0, new ItemStack(Items.IRON_INGOT, 5), false);
        rig.lay(HatchKind.ITEM);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    DepotStock stock = rig.depot().stock();
                    helper.assertValueEqual(total(stock), 45L, "nuggets' worth in the Depot: the five ingots that lay in the hatch before it stood");
                    stock.insert(new ItemStack(Items.IRON_INGOT), 95, false);
                    stock.insert(new ItemStack(Items.DIRT), 300, false);
                    helper.assertTrue(iron.drawer() == null && dirt.drawer() == null, "a Crate in a standing Depot has no door of its own");
                    ItemStack controller = takenDown(helper, player, rig.controllerPos());
                    player.setItemInHand(InteractionHand.MAIN_HAND, controller);
                })
                .thenExecuteAfter(STANDS, () -> {
                    helper.assertValueEqual(List.of(iron.count(), dirt.count()), List.of(100L, 300L), "ingots and dirt the two Crates hold with the controller gone");
                    helper.assertTrue(iron.drawer() != null, "and each is a drawer again");
                    player.setYRot(0);
                    click(helper, player, rig.controllerPos().west(), Direction.EAST, 0.5, 0.5, true);
                })
                .thenExecuteAfter(STANDS, () -> helper.assertValueEqual(total(rig.depot().stock()), 1_200L, "what the Depot counts when it stands again"))
                .thenSucceed();
    }

    /** The Depot's window: a click puts the cursor's stack in, a cell gives a stack, half, or fills the bag. */
    @GameTest(template = ARENA)
    public static void aDepotsWindowPutsInAndTakesOut(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.depot(helper, CORNER, 5).with(StoreAddOn.COMPRESSION);
        StoreRigs.crate(helper, rig.inside(0, 0, 0), new ItemStack(Items.IRON_INGOT), 200);
        StoreRigs.crate(helper, rig.inside(1, 0, 0), ItemStack.EMPTY, 0);
        rig.lay(HatchKind.ITEM);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    LogicPadTests.rightClick(helper, player, rig.controllerPos(), false);
                    if (!(player.containerMenu instanceof DepotMenu window)) {
                        throw new GameTestAssertException("a click on the Depot opens its window");
                    }
                    DepotBlockEntity depot = rig.depot();
                    // Named, so that it has no packed form beside it in the cells: a mod pack compresses plain dirt.
                    ItemStack named = new ItemStack(Items.DIRT, 30);
                    named.set(DataComponents.CUSTOM_NAME, Component.literal("Dirt"));
                    window.setCarried(named);
                    window.clickMenuButton(player, DepotMenu.BUTTON_PUT_ONE);
                    helper.assertValueEqual(window.getCarried().getCount(), 29, "dirt on the cursor after one went in");
                    window.clickMenuButton(player, DepotMenu.BUTTON_PUT);
                    helper.assertTrue(window.getCarried().isEmpty(), "and after the rest did");
                    window.broadcastChanges();
                    helper.assertValueEqual(window.refused(), DepotMenu.Refusal.NONE, "what the window says with nothing on the cursor");
                    window.setCarried(new ItemStack(Items.STICK));
                    window.broadcastChanges();
                    helper.assertValueEqual(window.refused(), DepotMenu.Refusal.NO_ROOM, "with a stick, and both Crates taken");
                    ItemStack full = ModBlocks.CRATE.toStack();
                    full.set(ModDataComponents.CRATE.get(), new CrateContents(new ItemStack(Items.DIRT), 3, new ItemStack(Items.DIRT), 1));
                    window.setCarried(full);
                    window.broadcastChanges();
                    helper.assertValueEqual(window.refused(), DepotMenu.Refusal.FILLED_CRATE, "with a Crate that holds something");
                    window.setCarried(new ItemStack(Items.IRON_BLOCK));
                    window.broadcastChanges();
                    helper.assertValueEqual(window.refused(), DepotMenu.Refusal.NONE, "with iron, which has its Crate");
                    window.setCarried(ItemStack.EMPTY);
                    window.broadcastChanges();

                    // What the client hears of it, and what it makes of that.
                    DepotStock.Holding iron = depot.stock().holdings().stream()
                            .filter(holding -> holding.family().formOf(new ItemStack(Items.IRON_INGOT)) >= 0).findFirst().orElseThrow();
                    DepotStock.Holding dirt = depot.stock().holdings().stream().filter(holding -> holding != iron).findFirst().orElseThrow();
                    DepotList shown = window.list();
                    shown.update(List.of(new DepotMenu.Row(0, iron.family().forms(), iron.count()), new DepotMenu.Row(1, dirt.family().forms(), dirt.count())));
                    helper.assertValueEqual(names(shown.cells("")), List.of("30 dirt", "200 iron_ingot", "22 iron_block", "1800 iron_nugget"),
                            "the cells, by name, a metal's forms side by side");
                    helper.assertValueEqual(names(shown.cells("nugget")), List.of("1800 iron_nugget"), "those a search for \"nugget\" leaves");
                    helper.assertTrue(shown.cells("nugget") == shown.cells("Nugget "), "a search is looked for anew every time it is asked, twice a frame");
                    helper.assertValueEqual(shown.cells("@minecraft").size(), 4, "those of the game itself");
                    helper.assertValueEqual(shown.cells("@create").size(), 0, "those of a mod that is not in there");

                    int ingots = -1;
                    for (int row = 0; row < 2 && ingots < 0; row++) {
                        window.clickMenuButton(player, DepotList.takeButton(new DepotMenu.Cell(row, 1, ItemStack.EMPTY, 0), DepotMenu.Take.HALF));
                        ingots = window.getCarried().is(Items.IRON_INGOT) ? row : -1;
                    }
                    helper.assertTrue(ingots >= 0, "a right click on the ingots' cell takes some of them, but the cursor holds " + window.getCarried());
                    helper.assertValueEqual(window.getCarried().getCount(), 32, "half a stack");
                    DepotMenu.Cell cell = new DepotMenu.Cell(ingots, 1, ItemStack.EMPTY, 0);
                    helper.assertTrue(!window.clickMenuButton(player, DepotList.takeButton(cell, DepotMenu.Take.STACK)), "a full cursor takes no more");
                    window.setCarried(ItemStack.EMPTY);
                    window.clickMenuButton(player, DepotList.takeButton(cell, DepotMenu.Take.INTO_INVENTORY));
                    helper.assertValueEqual(count(player, Items.IRON_INGOT), 64, "ingots a shift click brings into the bag");
                    helper.assertValueEqual(depot.stock().holding(iron.family()).count(), (200L - 32 - 64) * 9, "nuggets' worth of iron left");
                })
                .thenSucceed();
    }

    /**
     * Every line of the three standing windows fits its box in every shipped language, at every
     * figure it can come to: the walk over all windows ({@code MachineFrameworkTests}) opens
     * controllers that stand alone, and a standing store draws other lines than those. Charge,
     * flow and room are swept at every power of ten and at the edges the formatter rounds at, the
     * crystals and Crates up to what a config of 15 blocks lets in, the fluids up to a full int.
     */
    @GameTest(template = ARENA)
    public static void everyLineOfAStandingStoresWindowFits(GameTestHelper helper) {
        StoreRigs.Store vault = StoreRigs.vault(helper, CORNER, 3).lay(HatchKind.ENERGY);
        StoreRigs.Store tank = StoreRigs.tank(helper, CORNER.offset(4, 0, 0), 3).lay(HatchKind.FLUID);
        StoreRigs.Store depot = StoreRigs.depot(helper, CORNER.offset(0, 4, 0), 3).lay(HatchKind.ITEM);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    Map<String, String> failures = new LinkedHashMap<>();
                    int[] measured = {0};
                    FluxVaultMenu charge = new FluxVaultMenu(1, player.getInventory(), opened(helper, vault));
                    StratumTankMenu layers = new StratumTankMenu(2, player.getInventory(), opened(helper, tank));
                    DepotMenu list = new DepotMenu(3, player.getInventory(), opened(helper, depot));
                    int first = StoreMenu.STORE_DATA_SIZE;
                    int most = 13 * 13 * 13;
                    List<Fluid> fluids = BuiltInRegistries.FLUID.stream().filter(fluid -> fluid.isSource(fluid.defaultFluidState())).toList();
                    for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
                        for (long figure : figures(Long.MAX_VALUE)) {
                            wide(charge, MachineMenu.DATA_CAPACITY, 4, figure);
                            for (long stored : new long[]{0, figure / 2, figure}) {
                                wide(charge, MachineMenu.DATA_ENERGY, 4, stored);
                                for (long flow : new long[]{figure / 1_000_000, -figure / 1_000, figure, -figure}) {
                                    wide(charge, first, 4, flow);
                                    drawn(charge, language, failures, measured);
                                }
                            }
                        }
                        for (int kind = 0; kind < ModItems.fluxCrystals().size(); kind++) {
                            for (int crystals : new int[]{0, 1, 9, 99, 999, 1_372, most * FluxRackBlockEntity.CELLS}) {
                                charge.setData(first + 4 + kind, crystals);
                                drawn(charge, language, failures, measured);
                            }
                            charge.setData(first + 4 + kind, 0);
                        }
                        // One of its own: the answer stands where the line about the crystals does, for as long as the window is open here.
                        FluxVaultMenu answered = new FluxVaultMenu(4, player.getInventory(), opened(helper, vault));
                        player.containerMenu = answered;
                        WindowAnswer.tell(player, WindowAnswer.CLAIMED);
                        drawn(answered, language, failures, measured);
                        player.containerMenu = player.inventoryMenu;
                        for (long figure : figures(Long.MAX_VALUE)) {
                            wide(layers, StratumTankMenu.DATA_CAPACITY, 4, figure);
                            for (int from = 0; from < fluids.size(); from += 8) {
                                layers.setFluids(fluids.subList(from, Math.min(fluids.size(), from + 8)).stream()
                                        .map(fluid -> new FluidLayer(new FluidStack(fluid, 1), Math.max(1, figure))).toList());
                                drawn(layers, language, failures, measured);
                            }
                        }
                        for (int size = 1; size <= 13; size += 2) {
                            layers.setData(StratumTankMenu.DATA_INSIDE, size * size * size);
                            drawn(layers, language, failures, measured);
                        }
                        for (int crates : new int[]{0, 1, 2, 9, 27, 125, 343, 999, most}) {
                            list.setData(first, crates);
                            list.setData(first + 1, 0);
                            list.setData(first + 2, crates);
                            drawn(list, language, failures, measured);
                        }
                        // The line of the three that names the band, each at its longest without it.
                        charge.setData(first + 4, most * FluxRackBlockEntity.CELLS);
                        for (StoreMenu<?> window : List.of(charge, layers, list)) {
                            for (int width = StoreBlockEntity.SMALLEST; width <= StoreBlockEntity.LONGEST; width += 2) {
                                bands(window, StoreBlockEntity.bandLength(width), () -> drawn(window, language, failures, measured));
                            }
                        }
                        for (long figure : figures(Long.MAX_VALUE)) {
                            wide(charge, FluxVaultMenu.DATA_SEALED, 4, figure);
                            drawn(charge, language, failures, measured);
                        }
                        wide(charge, FluxVaultMenu.DATA_SEALED, 4, 0);
                        charge.setData(first + 4, 0);
                    }
                    if (!failures.isEmpty()) {
                        helper.fail(PadWindowTests.LineCheck.report("the standing stores' windows", failures));
                    }
                    MachineFrameworkTests.assertWindow(helper, "flux_vault, standing", charge);
                    MachineFrameworkTests.assertWindow(helper, "stratum_tank, standing", layers);
                    MachineFrameworkTests.assertWindow(helper, "depot, standing", list);
                    helper.assertTrue(measured[0] > 5_000, "the sweep measured " + measured[0] + " lines, too few to mean anything");
                })
                .thenSucceed();
    }

    /** Every state a band so long can be in: none of it, a gap of any length that reads differently, each grade whole and each grade mixed. */
    private static void bands(StoreMenu<?> window, int band, Runnable look) {
        window.setData(StoreMenu.DATA_BAND, band);
        for (int rings : new int[]{1, band / 2, band - 1, band}) {
            for (int grade = 0; grade <= (rings == band ? StorageRing.values().length : 0); grade++) {
                // Nothing is better than the best, so a band with one of those as its weakest has no other in it.
                for (int weakest : grade == StorageRing.values().length ? new int[]{rings} : new int[]{1, rings}) {
                    window.setData(StoreMenu.DATA_RING, grade);
                    window.setData(StoreMenu.DATA_RINGS, rings);
                    window.setData(StoreMenu.DATA_WEAKEST, weakest);
                    look.run();
                }
            }
        }
        for (int value : new int[]{StoreMenu.DATA_RING, StoreMenu.DATA_RINGS, StoreMenu.DATA_WEAKEST}) {
            window.setData(value, 0);
        }
    }

    /** What the server sends a client that opens this store's window. */
    static RegistryFriendlyByteBuf opened(GameTestHelper helper, StoreRigs.Store rig) {
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        WindowBlock.write(buffer, rig.at(StoreBlockEntity.class));
        return buffer;
    }

    /** Every power of ten up to {@code most}, the number under it, and those that round to one digit more. */
    static List<Long> figures(long most) {
        List<Long> figures = new ArrayList<>(List.of(0L, most));
        for (long power = 1; power <= most / 10; power *= 10) {
            for (long figure : new long[]{power, power * 10 - 1, power / 10 * 99 + power / 100 * 96, power / 1_000 * 1_577}) {
                figures.add(figure);
            }
        }
        return figures;
    }

    /** Puts a number over the data values it travels in, as the wire does. */
    static void wide(MachineMenu<?> menu, int first, int pieces, long value) {
        for (int piece = 0; piece < pieces; piece++) {
            menu.setData(first + piece, (int) (value >> 16 * piece & 0xFFFF));
        }
    }

    private static void drawn(StoreMenu<?> menu, Map.Entry<String, Map<String, String>> language, Map<String, String> failures, int[] measured) {
        PadWindowTests.LineCheck check = new PadWindowTests.LineCheck(language.getKey(), language.getValue(), menu.extraChrome(), failures, measured);
        for (PadWindowText.Line line : menu.storeLines()) {
            check.fitsAsWritten(menu.getClass().getSimpleName() + ", " + line.box().name(), line);
        }
    }

    // ------------------------------------------------------------------ the walls

    /** The walls take no hatch: a crouched swap there would bring the store down, so it says so and does nothing. */
    @GameTest(template = ARENA)
    public static void aStandingStoreTakesHatchesInItsFloorAndTopOnly(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.tank(helper, CORNER, 5).lay(HatchKind.FLUID);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos wall = CORNER.offset(0, 2, 2);
        BlockPos top = CORNER.offset(1, 4, 1);
        ItemStack hatches = ModBlocks.hatch(HatchKind.FLUID, HatchDirection.OUTPUT, MachineTier.NONE).toStack(4);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    rig.tank();
                    player.setItemInHand(InteractionHand.MAIN_HAND, hatches.copy());
                    LogicPadTests.rightClick(helper, player, wall, true);
                    helper.assertBlockPresent(ModBlocks.FLUX_GLASS.get(), wall);
                    helper.assertValueEqual(LogicPadTests.heard(player), List.of("message.actualgenerators.hatch.not_here"), "what the player is told");
                    LogicPadTests.rightClick(helper, player, top, true);
                    helper.assertBlockPresent(ModBlocks.hatch(HatchKind.FLUID, HatchDirection.OUTPUT, MachineTier.NONE).get(), top);
                })
                .thenExecuteAfter(STANDS, () -> helper.assertValueEqual(rig.tank().structure().hatches().size(), 3, "hatches of the standing tank"))
                .thenSucceed();
    }

    /** The glass first, casing where it runs out, a Depot's of either kind in one box, and the Crates carried go inside. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void buildLaysTheGlassCarriedThenCasingAndTheCrates(GameTestHelper helper) {
        // A block higher than the others: Build lays nothing where the template's floor is in the way.
        StoreRigs.Store rig = StoreRigs.depot(helper, CORNER.above(), 5);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        helper.setBlock(rig.controllerPos(), ModBlocks.DEPOT.get().defaultBlockState()
                .setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
        // Floor and crown are 25 each, one of them the controller; the walls are three courses of 16.
        int shell = 49;
        int walls = 48;
        int glass = 20;
        player.getInventory().add(ModBlocks.FLUX_GLASS.toStack(glass));
        int casing = 40;
        player.getInventory().add(ModBlocks.POLYMER_DECKING.toStack(shell + walls - glass - casing));
        player.getInventory().add(ModBlocks.MACHINE_CASING.toStack(casing));
        player.getInventory().add(ModBlocks.CRATE.toStack(4));
        player.setPos(helper.absoluteVec(Vec3.atCenterOf(rig.controllerPos().north())));
        MultiblockControllerBlockEntity controller = EnergyBalanceTests.at(helper, rig.controllerPos(), DepotBlockEntity.class);
        controller.setPreviewSize(MultiblockControllerBlockEntity.Extent.WIDTH, 5);
        List<Component> goes = MultiblockControllerMenu.fillingLines(controller.filling(5, 5, 5), player);
        helper.assertTrue(goes.size() == 1 && goes.getFirst().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents told
                && told.getKey().equals("gui.actualgenerators.multiblock.filling") && told.getArgs()[1].equals("4"),
                "the Build tooltip says that the four Crates go inside, but it says " + goes);
        controller.startBuild(player);
        helper.startSequence()
                .thenExecuteAfter(60, () -> {
                    DepotBlockEntity depot = rig.depot();
                    int laid = 0;
                    int cased = 0;
                    for (BlockPos pos : BlockPos.betweenClosed(rig.corner(), rig.corner().offset(4, 4, 4))) {
                        laid += helper.getBlockState(pos).is(ModBlocks.FLUX_GLASS.get()) ? 1 : 0;
                        cased += helper.getBlockState(pos).is(ModBlocks.MACHINE_CASING.get()) ? 1 : 0;
                    }
                    helper.assertValueEqual(laid, glass, "Flux Glass in the walls");
                    helper.assertValueEqual(cased, casing, "Machine Casing beside the Polymer Decking");
                    helper.assertValueEqual(depot.stock().crateCount(), 4, "Crates inside");
                    helper.assertTrue(player.getInventory().isEmpty(), "nothing is left in the bag: " + player.getInventory().items);
                })
                .thenSucceed();
    }

    /**
     * What a block takes along on its item is not lost in an explosion: no loot table of ours that
     * copies something onto the item asks the dice whether the item survives. A creeper beside a
     * vault, a tank, a Crate or a fitted machine deleted it with everything in it, four times out
     * of five (the judge, 2026-12-23). Mutation: {@code ExplosionCondition.survivesExplosion()} back in
     * {@code ModBlockLootProvider.itselfCarrying}, with {@code runData}.
     */
    @GameTest(template = PLATFORM)
    public static void whatABlockKeepsOnItsItemOutlivesAnExplosion(GameTestHelper helper) {
        var ops = helper.getLevel().registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
        var tables = helper.getLevel().getServer().reloadableRegistries();
        List<String> wrong = new ArrayList<>();
        int keeping = 0;
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            String table = net.minecraft.world.level.storage.loot.LootTable.DIRECT_CODEC
                    .encodeStart(ops, tables.getLootTable(entry.get().getLootTable())).getOrThrow().toString();
            if (table.contains("copy_components")) {
                keeping++;
                if (table.contains("survives_explosion")) {
                    wrong.add(entry.getId().getPath());
                }
            }
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " blocks lose what they keep in an explosion: " + wrong);
        helper.assertTrue(keeping >= 40, "blocks that take something along on their item, only " + keeping);
        helper.succeed();
    }

    /**
     * A creative player who breaks a full Crate, rack or tank gets it with what is in it, as with the
     * game's shulker boxes; an empty one leaves nothing. A vault's charge is not on its item
     * ({@link VaultChargeTests}). The same for somebody who digs it with a bare hand: the game asks no loot table then, and 65,536
     * items went with a Crate. And the Ender Dragon goes round a full one. Mutation: no {@code dropWhereNoLootIs} in one of the three blocks.
     */
    @GameTest(template = PLATFORM)
    public static void aFullStoreIsNotLostWhereNobodyGetsTheBlock(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        EnderDragon dragon = new EnderDragon(EntityType.ENDER_DRAGON, helper.getLevel());
        List<String> wrong = new ArrayList<>();
        int kinds = 0;
        int wrenched = 0;
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            if (!(entry.get() instanceof KeepsContents keeper)) {
                continue;
            }
            kinds++;
            // Three ways to take one down: a bare hand, in creative, and there with the wrench, which picks up machines.
            for (int way = 0; way < (keeper instanceof MachineBlock ? 6 : 4); way++) {
                boolean full = way % 2 == 1;
                boolean byHand = way < 2;
                boolean wrench = way >= 4;
                player.setGameMode(byHand ? GameType.SURVIVAL : GameType.CREATIVE);
                wrenched += wrench && full ? 1 : 0;
                helper.setBlock(SPOT, entry.get());
                if (full) {
                    switch (helper.getBlockEntity(SPOT)) {
                        case CrateBlockEntity crate -> crate.insert(new ItemStack(Items.COBBLESTONE), 100, false);
                        case FluxRackBlockEntity rack -> {
                            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(crystal(0)));
                            click(helper, player, SPOT, Direction.NORTH, 0.25, 0.75, false);
                            helper.assertTrue(!rack.crystal(0).isEmpty(), "the rig: a crystal in the rack");
                        }
                        case StratumTankBlockEntity tank -> {
                            // One that does not stand has no room: it is put down with what it was taken down with.
                            ItemStack carried = new ItemStack(entry.get());
                            carried.set(ModDataComponents.FLUIDS.get(), List.of(
                                    net.neoforged.neoforge.fluids.SimpleFluidContent.copyOf(new FluidStack(Fluids.WATER, 500))));
                            tank.applyComponentsFromItemStack(carried);
                        }
                        default -> throw new GameTestAssertException("the rig: nothing to put into " + entry.getId());
                    }
                }
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                if (helper.getBlockState(SPOT).canEntityDestroy(helper.getLevel(), helper.absolutePos(SPOT), dragon) == full) {
                    wrong.add(entry.getId().getPath() + (full ? " with something in it goes" : " with nothing in it stays") + " where the Ender Dragon flies");
                }
                if (wrench) {
                    player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.WRENCH.toStack());
                    LogicPadTests.rightClick(helper, player, SPOT, true);
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                } else {
                    player.gameMode.destroyBlock(helper.absolutePos(SPOT));
                }
                helper.assertBlockPresent(Blocks.AIR, SPOT);
                List<ItemEntity> dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(SPOT)).inflate(1.5));
                List<ItemStack> got = new ArrayList<>(dropped.stream().map(ItemEntity::getItem).toList());
                player.getInventory().items.stream().filter(stack -> !stack.isEmpty()).forEach(got::add);
                boolean kept = got.size() == 1 && KeepsContents.holds(got.getFirst());
                if (full ? !kept : !got.isEmpty()) {
                    wrong.add(entry.getId().getPath() + (full ? " with something in it" : " with nothing in it")
                            + (wrench ? " under the wrench" : byHand ? " dug by hand" : " in creative") + " left " + got);
                }
                dropped.forEach(ItemEntity::discard);
                player.getInventory().clearContent();
            }
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + wrong);
        helper.assertValueEqual(kinds, 3, "blocks of the mod that keep things on their item");
        helper.assertValueEqual(wrenched, 1, "of those the wrench picks up");
        helper.succeed();
    }

    /**
     * A creative player with a full bag swaps a crystal of a full rack: the one that comes out lies at
     * their feet. {@code Inventory.add} takes what has no room in creative and deletes it. Mutation:
     * {@code Inventory.add} in {@code FluxRackBlock.useItemOn}.
     */
    @GameTest(template = PLATFORM)
    public static void aCrystalSwappedOutWithAFullBagIsNotLost(GameTestHelper helper) {
        helper.setBlock(SPOT, ModBlocks.FLUX_RACK.get());
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setPos(helper.absoluteVec(Vec3.atBottomCenterOf(SPOT.north())));
        // All four cells, or the click finds a free one and nothing comes out.
        for (int cell = 0; cell < 4; cell++) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(crystal(3)));
            click(helper, player, SPOT, Direction.NORTH, 0.25, 0.75, false);
        }
        player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        fillTheBag(player);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(crystal(4)));
        click(helper, player, SPOT, Direction.NORTH, 0.25, 0.75, false);
        List<ItemEntity> lying = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(SPOT)).inflate(3));
        helper.assertTrue(lying.size() == 1 && lying.getFirst().getItem().is(crystal(3)), "the crystal swapped out lies there, but there is "
                + lying.stream().map(item -> item.getItem().toString()).toList());
        lying.forEach(ItemEntity::discard);
        helper.succeed();
    }

    private static void fillTheBag(ServerPlayer player) {
        for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
            player.getInventory().items.set(slot, new ItemStack(Items.STICK, 64));
        }
    }

    /**
     * A Depot made smaller hands its Crates back or lays them again, each with what is in it, in
     * survival and in creative, and the Resize line says how many go inside again. In creative what
     * a rebuild takes out is not handed back; a Crate with something in it is, a full bag or not. Mutations: no
     * {@code KeepsContents.holds} in {@code takeDownFor}, none in {@code buildTick} (the Crate is there
     * twice), and {@code filling} without {@code back}.
     */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aDepotMadeSmallerLosesNoCrate(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        var sequence = helper.startSequence();
        for (int round = 0; round < 3; round++) {
            var mode = round == 0 ? net.minecraft.world.level.GameType.SURVIVAL : net.minecraft.world.level.GameType.CREATIVE;
            boolean fullBag = round == 1;
            String when = mode.getName() + (fullBag ? " with a full bag" : "");
            StoreRigs.Store rig = StoreRigs.depot(helper, CORNER.above(), 5);
            // The three wide one is laid behind the same controller.
            BlockPos near = rig.inside(0, 0, 0);
            BlockPos far = rig.inside(2, 2, 2);
            sequence.thenExecute(() -> {
                        for (BlockPos pos : BlockPos.betweenClosed(rig.corner(), rig.corner().offset(4, 4, 4))) {
                            helper.setBlock(pos, Blocks.AIR);
                        }
                        player.getInventory().clearContent();
                        StoreRigs.crate(helper, near, new ItemStack(Items.COBBLESTONE), 700);
                        StoreRigs.crate(helper, far, new ItemStack(Items.IRON_INGOT), 50);
                        StoreRigs.crate(helper, far.below(), ItemStack.EMPTY, 0);
                        rig.lay(HatchKind.ITEM);
                    })
                    .thenExecuteAfter(STANDS, () -> {
                        DepotBlockEntity depot = rig.depot();
                        helper.assertValueEqual(depot.stock().crateCount(), 3, "the rig: Crates in the Depot");
                        player.setGameMode(mode);
                        player.setPos(helper.absoluteVec(Vec3.atCenterOf(rig.controllerPos().north())));
                        player.getInventory().add(ModBlocks.POLYMER_DECKING.toStack(64));
                        if (fullBag) {
                            fillTheBag(player);
                        }
                        depot.setPreviewSize(MultiblockControllerBlockEntity.Extent.WIDTH, 3);
                        List<String> lines = MultiblockControllerMenu.fillingLines(depot.filling(3, 3, 3), player).stream()
                                .map(line -> line.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents told
                                        ? told.getKey() + " " + told.getArgs()[1] : line.getString()).toList();
                        helper.assertValueEqual(lines, mode == net.minecraft.world.level.GameType.CREATIVE ? List.of()
                                : List.of("gui.actualgenerators.multiblock.filling.one 1"), "what the Resize says goes inside, in " + when);
                        depot.startRebuild(player);
                    })
                    .thenExecuteAfter(80, () -> {
                        DepotBlockEntity depot = rig.depot();
                        long iron = 0;
                        long stone = 0;
                        for (DepotStock.Holding holding : depot.stock().holdings()) {
                            iron += holding.family().formOf(new ItemStack(Items.IRON_INGOT)) >= 0 ? StoreRigs.inSmallest(helper, holding) : 0;
                            stone += holding.family().formOf(new ItemStack(Items.COBBLESTONE)) >= 0 ? holding.count() : 0;
                        }
                        List<ItemStack> handedBack = new ArrayList<>(player.getInventory().items);
                        for (ItemEntity lying : Plot.all(helper, ItemEntity.class)) {
                            handedBack.add(lying.getItem());
                            lying.discard();
                        }
                        for (ItemStack stack : handedBack) {
                            var held = stack.get(ModDataComponents.CRATE.get());
                            if (held != null) {
                                iron += held.item().is(Items.COBBLESTONE) ? 0 : StoreRigs.inSmallest(helper, held.item(), held.count());
                                stone += held.item().is(Items.COBBLESTONE) ? held.count() : 0;
                            }
                        }
                        helper.assertTrue(stone == 700 && iron == 450, "the 700 cobblestone and the 450 nuggets' worth of iron are in the Depot"
                                + " or handed back, once, after a Resize in " + when + ", but there are " + stone + " and " + iron);
                    });
        }
        sequence.thenSucceed();
    }

    // ------------------------------------------------------------------ what it costs

    /**
     * A Depot of the usual size with a kind in every Crate, asked the dearest things: an item it
     * has no Crate for, and a walk past every slot, as a storage bus does. Logged for the report;
     * the bound only catches a walk that got worse by an order of magnitude.
     */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void aFullDepotStaysCheap(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.depot(helper, CORNER, 7);
        List<Item> kinds = BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR && item != Items.STICK).limit(125).toList();
        int next = 0;
        for (BlockPos pos : rig.inside()) {
            StoreRigs.crate(helper, pos.immutable(), new ItemStack(kinds.get(next++)), 1);
        }
        rig.lay(HatchKind.ITEM);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    DepotStock stock = rig.depot().stock();
                    stock.crateCount();
                    long refused = best(() -> stock.insert(new ItemStack(Items.STICK), 64, true));
                    long[] seen = new long[1];
                    long walk = best(() -> {
                        for (int slot = 0; slot < stock.getSlots(); slot++) {
                            seen[0] += stock.getStackInSlot(slot).getCount();
                        }
                    });
                    ActualGenerators.LOGGER.info(String.format(Locale.ROOT,
                            "[perf] a Depot of %d Crates, %d slots: an item it has no room for %,d ns, every slot read %,d us",
                            stock.crateCount(), stock.getSlots(), refused, walk / 1_000));
                    helper.assertTrue(refused < 100_000, "one refused item asked " + refused + " ns of a full Depot");
                    helper.assertTrue(walk < 5_000_000, "a walk past its slots took " + walk / 1_000 + " us");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ rigs

    private static long best(Runnable what) {
        long best = Long.MAX_VALUE;
        for (int round = 0; round < 200; round++) {
            long started = System.nanoTime();
            what.run();
            best = Math.min(best, System.nanoTime() - started);
        }
        return best;
    }

    private static FluxCrystalItem crystal(int rung) {
        return ModItems.fluxCrystals().get(rung).get();
    }

    /** Right-clicks a face at a place on it: from its left and its lower edge, as the player sees it. */
    static void click(GameTestHelper helper, ServerPlayer player, BlockPos pos, Direction face, double across, double up, boolean crouching) {
        player.setShiftKeyDown(crouching);
        BlockPos at = helper.absolutePos(pos);
        Direction right = face.getAxis().isHorizontal() ? face.getCounterClockWise() : Direction.EAST;
        Vec3 spot = at.getCenter().relative(face, 0.5).relative(right, across - 0.5).add(0, face.getAxis().isHorizontal() ? up - 0.5 : 0, 0);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(spot, face, at, false));
    }

    /** Clicks a hatch with one bucket and looks at which one is in the hand after it. */
    private static void bucket(GameTestHelper helper, ServerPlayer player, BlockPos hatch, Direction face, Item held, Item after) {
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(held));
        click(helper, player, hatch, face, 0.5, 0.5, false);
        player.closeContainer();
        helper.assertTrue(player.getMainHandItem().is(after), "a click with " + held + " on the " + (face == Direction.UP ? "input" : "output")
                + " hatch leaves " + after + " in the hand, but there is " + player.getMainHandItem());
    }

    /** Takes a block down as a player does; the one item it left, off the floor. */
    static ItemStack takenDown(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
        player.gameMode.destroyBlock(helper.absolutePos(pos));
        List<ItemEntity> dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(pos)).inflate(1.5));
        helper.assertValueEqual(dropped.size(), 1, "items on the floor after " + pos + " was taken down");
        ItemStack item = dropped.getFirst().getItem().copy();
        dropped.getFirst().discard();
        return item;
    }

    private static ItemStack craft(GameTestHelper helper, ItemStack... on) {
        List<ItemStack> grid = new ArrayList<>(List.of(on));
        while (grid.size() < 9) {
            grid.add(ItemStack.EMPTY);
        }
        CraftingInput input = CraftingInput.of(3, 3, grid);
        return helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .map(recipe -> recipe.value().assemble(input, helper.getLevel().registryAccess())).orElse(ItemStack.EMPTY);
    }

    private static int count(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
    }

    static long total(DepotStock stock) {
        return stock.holdings().stream().mapToLong(DepotStock.Holding::count).sum();
    }

    private static List<String> names(List<DepotMenu.Cell> cells) {
        return cells.stream().map(cell -> cell.count() + " " + BuiltInRegistries.ITEM.getKey(cell.stack().getItem()).getPath()).toList();
    }

    /** How many of an item a handler gives, every slot asked. */
    private static int taken(IItemHandler from, Item item, int amount) {
        int taken = 0;
        for (int slot = 0; slot < from.getSlots() && taken < amount; slot++) {
            if (from.getStackInSlot(slot).is(item)) {
                taken += from.extractItem(slot, amount - taken, false).getCount();
            }
        }
        return taken;
    }

    /** What somebody who counts every slot, as an AE2 network does, takes to be there. */
    private static Map<Item, Integer> seen(IItemHandler door) {
        Map<Item, Integer> seen = new HashMap<>();
        for (int slot = 0; slot < door.getSlots(); slot++) {
            ItemStack stack = door.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                seen.merge(stack.getItem(), stack.getCount(), Integer::sum);
            }
        }
        return seen;
    }

    /** A Filter into the hatch in the floor that lets out these and nothing else. */
    private static void out(StoreRigs.Store rig, Item... items) {
        rig.hatch(rig.floor()).filter().setStackInSlot(0, StoreRigs.only(items));
    }

    private static int shown(IFluidHandler tanks) {
        int shown = 0;
        for (int tank = 0; tank < tanks.getTanks(); tank++) {
            shown += tanks.getFluidInTank(tank).isEmpty() ? 0 : 1;
        }
        return shown;
    }

    static IFluidHandler fluids(GameTestHelper helper, BlockPos pos, Direction side) {
        return there(helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(pos), side), pos);
    }

    static IItemHandler items(GameTestHelper helper, BlockPos pos, Direction side) {
        return there(helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(pos), side), pos);
    }

    private static IEnergyStorage energy(GameTestHelper helper, BlockPos pos, Direction side) {
        return there(helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(pos), side), pos);
    }

    private static <T> T there(T handler, BlockPos pos) {
        if (handler == null) {
            throw new GameTestAssertException("the block at " + pos + " has no door on that side");
        }
        return handler;
    }

    /**
     * What a kind is counted in, and what a door shows, is the item people work with: a mod that packs dirt nine times over
     * does not make a Crate of dirt one of packed dirt with nothing in it (seen among a pack's mods, 2026-12-28). An ingot and its block
     * are one kind by their tags where no recipe takes the block apart.
     */
    @GameTest(template = PLATFORM)
    public static void aKindIsCountedInTheItemPeopleWorkWith(GameTestHelper helper) {
        List<List<Item>> chains = List.of(
                List.of(Items.DIRT, Items.COARSE_DIRT, Items.PODZOL, Items.MYCELIUM, Items.ROOTED_DIRT),
                List.of(Items.IRON_NUGGET, Items.IRON_INGOT, Items.IRON_BLOCK),
                List.of(Items.COPPER_INGOT, Items.COPPER_BLOCK, Items.CUT_COPPER),
                List.of(Items.GOLD_NUGGET, Items.SHEARS),
                List.of(Items.GOLD_NUGGET, Items.GOLD_INGOT),
                List.of(Items.STICK, Items.DIAMOND, Items.DIAMOND_BLOCK),
                List.of(Items.COAL, Items.COAL_BLOCK),
                List.of(Items.RAW_COPPER, Items.RAW_COPPER_BLOCK),
                List.of(Items.EMERALD, Items.EMERALD_BLOCK),
                // A dust that a mod grinds into nine smaller ones is still the dust (redstone, in the showroom, 2027-01-02).
                List.of(Items.SUGAR, Items.REDSTONE, Items.REDSTONE_BLOCK),
                List.of(Items.FLINT, Items.GRAVEL),
                List.of(Items.LAPIS_LAZULI, Items.NETHERITE_BLOCK));
        // Nothing takes these apart: another mod wrote its own recipe over the one that did (copper, in the showroom, 2026-12-28).
        Set<Item> neverApart = Set.of(Items.IRON_INGOT, Items.COPPER_BLOCK, Items.GOLD_INGOT, Items.RAW_COPPER_BLOCK, Items.EMERALD_BLOCK,
                Items.REDSTONE_BLOCK, Items.GRAVEL, Items.NETHERITE_BLOCK);
        List<RecipeHolder<?>> recipes = new ArrayList<>();
        for (List<Item> chain : chains) {
            for (int step = 1; step < chain.size(); step++) {
                Item small = chain.get(step - 1);
                Item large = chain.get(step);
                String name = BuiltInRegistries.ITEM.getKey(large).getPath();
                recipes.add(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "packs_" + name), new ShapelessRecipe("", CraftingBookCategory.MISC,
                        new ItemStack(large), NonNullList.withSize(ItemFamily.TO_ONE, Ingredient.of(small)))));
                if (neverApart.contains(large)) {
                    continue;
                }
                recipes.add(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "unpacks_" + name), new ShapelessRecipe("", CraftingBookCategory.MISC,
                        new ItemStack(small, ItemFamily.TO_ONE), NonNullList.of(Ingredient.EMPTY, Ingredient.of(large)))));
            }
        }
        RecipeManager pack = new RecipeManager(helper.getLevel().registryAccess());
        pack.replaceRecipes(recipes);
        Map<Item, ItemFamily> families = ItemFamily.read(pack, helper.getLevel().registryAccess());
        Map<Item, List<Item>> shown = new LinkedHashMap<>();
        families.values().stream().distinct().forEach(family -> shown.put(family.forms().get(family.main()).getItem(),
                family.inOrder().stream().map(ItemStack::getItem).toList()));
        helper.assertValueEqual(shown, Map.of(
                Items.DIRT, List.of(Items.DIRT, Items.COARSE_DIRT, Items.PODZOL, Items.MYCELIUM, Items.ROOTED_DIRT),
                Items.IRON_INGOT, List.of(Items.IRON_INGOT, Items.IRON_BLOCK, Items.IRON_NUGGET),
                Items.COPPER_INGOT, List.of(Items.COPPER_INGOT, Items.COPPER_BLOCK, Items.CUT_COPPER),
                Items.SHEARS, List.of(Items.SHEARS, Items.GOLD_NUGGET),
                Items.DIAMOND, List.of(Items.DIAMOND, Items.DIAMOND_BLOCK, Items.STICK),
                Items.COAL, List.of(Items.COAL, Items.COAL_BLOCK),
                Items.RAW_COPPER, List.of(Items.RAW_COPPER, Items.RAW_COPPER_BLOCK),
                Items.EMERALD, List.of(Items.EMERALD, Items.EMERALD_BLOCK),
                Items.REDSTONE, List.of(Items.REDSTONE, Items.REDSTONE_BLOCK, Items.SUGAR)), "what each kind is counted in, and its forms as a door shows them");
        // The Depot's window had a rule of its own for this, and so showed redstone where its hatch handed out tiny dusts.
        for (ItemFamily family : Set.copyOf(families.values())) {
            List<ItemStack> forms = family.forms();
            helper.assertValueEqual(DepotMenu.cellsOf(List.of(new DepotMenu.Row(0, forms, family.unit(forms.size())))).stream()
                    .map(cell -> cell.stack().getItem()).toList(), family.inOrder().stream().map(ItemStack::getItem).toList(),
                    "the forms in the Depot's window, beside those at its door");
        }
        helper.succeed();
    }

    /**
     * A pack takes the recipe between a nugget and its ingot away: the Crate that counted both holds the
     * ingots it was given, not nine times as many nuggets that nothing makes ingots of any more. On its own it keeps the
     * odd ones beside them, in a Depot with a Compression Add-on they lie in front of it.
     */
    @GameTest(template = ARENA)
    public static void aCrateHoldsWhatWasPutInWhenItsRecipesAreGone(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.depot(helper, CORNER, 3).with(StoreAddOn.COMPRESSION);
        BlockPos within = rig.inside(0, 0, 0);
        StoreRigs.crate(helper, within, ItemStack.EMPTY, 0);
        rig.lay();
        BlockPos alone = new BlockPos(8, 2, 8);
        CompoundTag saved = StoreRigs.countedInNuggets(helper, alone, 183).saveWithFullMetadata(helper.getLevel().registryAccess());
        // Sticks and planks: as iron would be without its recipes.
        saved.put("Item", new ItemStack(Items.STICK).save(helper.getLevel().registryAccess()));
        saved.put("Main", new ItemStack(Items.OAK_PLANKS).save(helper.getLevel().registryAccess()));
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    helper.assertTrue(rig.depot().stock().compresses(), "the rig: the Depot has its add-on");
                    for (BlockPos pos : List.of(alone, within)) {
                        CrateBlockEntity crate = EnergyBalanceTests.at(helper, pos, CrateBlockEntity.class);
                        crate.loadWithComponents(saved.copy(), helper.getLevel().registryAccess());
                        rig.depot().stock().items();
                        String where = pos.equals(alone) ? " in one that stands alone" : " in one in a Depot";
                        helper.assertValueEqual(crate.family().forms().getFirst().getItem(), Items.OAK_PLANKS, "what is" + where);
                        helper.assertValueEqual(crate.count(), 20L, "how many are" + where);
                        int lie = helper.getEntities(EntityType.ITEM, pos, 2).stream().filter(item -> item.getItem().is(Items.STICK))
                                .mapToInt(item -> item.getItem().getCount()).sum();
                        helper.assertValueEqual(lie + crate.odd(), 3L, "odd ones that make no whole one, lying before it and" + where);
                    }
                })
                .thenSucceed();
    }

    /** Every pack is read again, and nobody's recipes changed: a Crate and a Depot hold what they held, and go on taking and giving. */
    @GameTest(template = "field", timeoutTicks = 200)
    public static void aReloadLeavesACrateAndADepotAsTheyWere(GameTestHelper helper) {
        BlockPos alone = new BlockPos(12, 2, 2);
        CrateBlockEntity crate = StoreRigs.crate(helper, alone, new ItemStack(Items.GOLD_INGOT), 70);
        StoreRigs.Store depot = StoreRigs.depot(helper, new BlockPos(2, 2, 2), 5).with(StoreAddOn.COMPRESSION);
        StoreRigs.crate(helper, depot.inside(0, 0, 0), new ItemStack(Items.IRON_INGOT), 500);
        StoreRigs.crate(helper, depot.inside(1, 0, 0), new ItemStack(Items.DIRT), 40);
        depot.lay(HatchKind.ITEM);
        helper.startSequence().thenExecuteAfter(40, () -> {
            IItemHandler in = items(helper, depot.crown(), Direction.UP);
            helper.assertValueEqual(depot.depot().stock().items(), 540L, "the rig: items in the Depot");
            helper.assertValueEqual(crate.count(), 70L, "the rig: ingots in the Crate");
            for (int time = 1; time <= 3; time++) {
                Reload.recipes(helper.getLevel());
                helper.assertValueEqual(crate.family().forms().get(crate.family().main()).getItem(), Items.GOLD_INGOT, "what the Crate is counted in");
                helper.assertValueEqual(crate.count(), 70L, "ingots in the Crate after reload " + time);
                helper.assertValueEqual(depot.depot().stock().items(), 540L, "items in the Depot after reload " + time);
                helper.assertTrue(ItemHandlerHelper.insertItemStacked(in, new ItemStack(Items.IRON_INGOT, 64), false).isEmpty(), "64 ingots go in after it");
                helper.assertValueEqual(depot.depot().stock().take(new ItemStack(Items.IRON_INGOT), 64, false), 64L, "and 64 come out");
            }
        }).thenSucceed();
    }

    /** A Crate saved before it remembered what it was given has that written at the next save, and not only once it changes. */
    @GameTest(template = PLATFORM)
    public static void aCrateThatLearnsItsIngotIsSaved(GameTestHelper helper) {
        CrateBlockEntity crate = StoreRigs.crate(helper, SPOT, new ItemStack(Items.IRON_INGOT), 20);
        CompoundTag saved = crate.saveWithFullMetadata(helper.getLevel().registryAccess());
        saved.remove("Main");
        saved.remove("Unit");
        crate.loadWithComponents(saved, helper.getLevel().registryAccess());
        var chunk = helper.getLevel().getChunkAt(helper.absolutePos(SPOT));
        chunk.setUnsaved(false);
        crate.family();
        helper.assertTrue(chunk.isUnsaved(), "nothing is saved when the Crate learns what it was given");
        chunk.setUnsaved(false);
        crate.family();
        helper.assertFalse(chunk.isUnsaved(), "a Crate that is only looked at is saved again");
        helper.succeed();
    }

    /**
     * A block and the ingot it comes apart into are one kind, whatever else the tags call the same material: a mod's
     * block of steel became one kind with another mod's ingot, whose name comes first, and its own ingot stood alone.
     */
    @GameTest(template = PLATFORM)
    public static void aBlockBelongsToWhatItComesApartInto(GameTestHelper helper) {
        Item first = ModItems.IRON_DUST.get();
        List<RecipeHolder<?>> recipes = List.of(
                new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "packs"), new ShapelessRecipe("", CraftingBookCategory.MISC,
                        new ItemStack(Items.IRON_BLOCK), NonNullList.withSize(ItemFamily.TO_ONE, Ingredient.of(first, Items.IRON_INGOT)))),
                new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "unpacks"), new ShapelessRecipe("", CraftingBookCategory.MISC,
                        new ItemStack(Items.IRON_INGOT, ItemFamily.TO_ONE), NonNullList.of(Ingredient.EMPTY, Ingredient.of(Items.IRON_BLOCK)))));
        RecipeManager pack = new RecipeManager(helper.getLevel().registryAccess());
        pack.replaceRecipes(recipes);
        Map<Item, ItemFamily> families = ItemFamily.read(pack, helper.getLevel().registryAccess());
        helper.assertTrue(BuiltInRegistries.ITEM.getKey(first).compareTo(BuiltInRegistries.ITEM.getKey(Items.IRON_INGOT)) < 0,
                "the rig: the name of the other one comes first");
        ItemFamily block = families.get(Items.IRON_BLOCK);
        List<Item> forms = block == null ? List.of() : block.forms().stream().map(ItemStack::getItem).toList();
        helper.assertValueEqual(forms, List.of(Items.IRON_INGOT, Items.IRON_BLOCK), "the forms of the block's kind");
        helper.succeed();
    }

    /** A Crate copied out of a Depot said for good that it was in one, and never opened. One in a Depot that stands stays shut. */
    @GameTest(template = ARENA)
    public static void aCrateWithNoDepotRoundItOpens(GameTestHelper helper) {
        BlockPos alone = new BlockPos(8, 2, 8);
        helper.setBlock(alone, ModBlocks.CRATE.get().defaultBlockState().setValue(CrateBlock.FORMED, true));
        ServerPlayer player = LogicPadTests.withAConnection(helper, LogicPadTests.testPlayer(helper));
        CrateBlockEntity crate = EnergyBalanceTests.at(helper, alone, CrateBlockEntity.class);
        helper.assertValueEqual(crate.insert(new ItemStack(Items.COBBLESTONE), 64, false), 64, "the rig: cobblestone the Crate takes");
        LogicPadTests.rightClick(helper, player, alone, false);
        helper.assertValueEqual(player.getInventory().countItem(Items.COBBLESTONE), 64,
                "cobblestone a click takes out of a Crate that says it is in a Depot, with none round it");
        helper.assertTrue(!helper.getBlockState(alone).getValue(CrateBlock.FORMED), "and says so still");

        // An empty hand again: what lies in it would be laid on the next Crate.
        player.getInventory().clearContent();
        StoreRigs.Store rig = StoreRigs.depot(helper, CORNER, 5);
        BlockPos within = rig.inside(0, 0, 0);
        StoreRigs.crate(helper, within, new ItemStack(Items.DIRT), 64);
        rig.lay(HatchKind.ITEM);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    rig.depot();
                    helper.assertTrue(helper.getBlockState(within).getValue(CrateBlock.FORMED), "the rig: the Crate says that it is in a Depot");
                    LogicPadTests.rightClick(helper, player, within, false);
                    helper.assertValueEqual(player.getInventory().countItem(Items.DIRT), 0, "dirt a click takes out of a Crate in a Depot that stands");
                    helper.assertTrue(helper.getBlockState(within).getValue(CrateBlock.FORMED), "a click takes a Crate out of its Depot");
                })
                .thenSucceed();
    }

    /** And for a pipe, which asks once and then waits to be told. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aCrateWithNoDepotRoundItOpensForAPipe(GameTestHelper helper) {
        BlockPos alone = new BlockPos(8, 2, 8);
        helper.setBlock(alone, ModBlocks.CRATE.get().defaultBlockState().setValue(CrateBlock.FORMED, true));
        StoreRigs.Store rig = StoreRigs.depot(helper, CORNER, 5);
        BlockPos within = rig.inside(0, 0, 0);
        StoreRigs.crate(helper, within, new ItemStack(Items.DIRT), 64);
        rig.lay(HatchKind.ITEM);
        List<BlockCapabilityCache<IItemHandler, Direction>> pipes = Stream.of(alone, within)
                .map(at -> BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, helper.getLevel(), helper.absolutePos(at), Direction.UP)).toList();
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    rig.depot();
                    helper.assertTrue(pipes.getFirst().getCapability() == null && pipes.getLast().getCapability() == null,
                            "the rig: both Crates say that they are in a Depot");
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertTrue(pipes.getFirst().getCapability() != null, "a pipe does not get into a Crate that no Depot stands round");
                    helper.assertTrue(pipes.getLast().getCapability() == null && helper.getBlockState(within).getValue(CrateBlock.FORMED),
                            "a pipe's question takes a Crate out of a Depot that stands");
                })
                .thenSucceed();
    }

    /** What goes inside is laid where nobody stands, as a wall is, and the window says how many spots stayed open. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void buildLaysNoCrateThroughWhoeverStandsInside(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.depot(helper, CORNER.above(), 5);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        helper.setBlock(rig.controllerPos(), ModBlocks.DEPOT.get().defaultBlockState()
                .setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
        // The cube's skin without its controller, and three by three by three inside.
        int skin = 97;
        int inside = 27;
        player.getInventory().add(ModBlocks.POLYMER_DECKING.toStack(64));
        player.getInventory().add(ModBlocks.POLYMER_DECKING.toStack(skin - 64));
        player.getInventory().add(ModBlocks.CRATE.toStack(inside));
        player.setPos(helper.absoluteVec(Vec3.atCenterOf(rig.controllerPos().north())));
        BlockPos taken = rig.inside(1, 1, 1);
        Chicken there = helper.spawnWithNoFreeWill(EntityType.CHICKEN, taken);
        there.setNoGravity(true);
        DepotBlockEntity controller = EnergyBalanceTests.at(helper, rig.controllerPos(), DepotBlockEntity.class);
        controller.setPreviewSize(MultiblockControllerBlockEntity.Extent.WIDTH, 5);
        controller.startBuild(player);
        helper.startSequence()
                .thenExecuteAfter(100, () -> {
                    helper.assertTrue(!controller.isBuilding(), "the rig: the build has ended");
                    helper.assertBlockPresent(Blocks.AIR, taken);
                    helper.assertValueEqual(rig.depot().stock().crateCount(), inside - 1, "Crates inside");
                    helper.assertValueEqual(player.getInventory().countItem(ModBlocks.CRATE.get().asItem()), 1, "Crates left in the bag");
                    helper.assertValueEqual(controller.buildBlocked(), 1, "spots the window says something is in the way of");
                    there.discard();
                })
                .thenSucceed();
    }
}
