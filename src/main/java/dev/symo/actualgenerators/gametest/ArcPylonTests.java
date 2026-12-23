package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.menu.ArcPylonMenu;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.world.ArcPylonBlock;
import dev.symo.actualgenerators.world.ArcPylonBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** The Arc Pylon: whom it strikes and how hard, what of the dead it keeps, and that its two blocks are one machine. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class ArcPylonTests {
    private static final String ARENA = "arena";
    private static final BlockPos FLOOR = new BlockPos(4, 1, 4);
    private static final BlockPos FOOT = FLOOR.above();
    private static final BlockPos BALL = FOOT.above();
    /** One arc is charged and thrown, and the second is not. */
    private static final int ONE_ARC = 32;

    private ArcPylonTests() {
    }

    private static ArcPylonBlockEntity pylon(GameTestHelper helper) {
        return EnergyBalanceTests.at(helper, FOOT, ArcPylonBlockEntity.class);
    }

    private static ArcPylonBlockEntity stand(GameTestHelper helper, String mode) {
        WorldMachineRigs.raisePylon(helper, FOOT);
        WorldMachineRigs.power(pylon(helper));
        WorldMachineRigs.setMode(pylon(helper), mode);
        return pylon(helper);
    }

    private static FluidStack experience(int amount) {
        return new FluidStack(ModFluids.LIQUID_EXPERIENCE.source().get(), amount);
    }

    private static void assertHealth(GameTestHelper helper, Mob mob, double lost, String who) {
        double gone = mob.getMaxHealth() - mob.getHealth();
        helper.assertTrue(Math.abs(gone - lost) < 0.01, who + " lost " + gone + " health, and should have lost " + lost);
    }

    // ------------------------------------------------------------------ whom it strikes

    /** Hostile only: the creeper and nobody else. All: the grown cow as well, never one that is young, named or somebody's. */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void itStrikesOnlyWhomItsButtonSays(GameTestHelper helper) {
        List<Mob> spared = new ArrayList<>();
        Mob[] struck = new Mob[2];
        helper.startSequence()
                .thenExecute(() -> {
                    stand(helper, "hostile");
                    struck[0] = WorldMachineRigs.creeper(helper, FOOT.offset(-2, 0, -2), true);
                    struck[1] = WorldMachineRigs.still(helper, EntityType.COW, FOOT.offset(2, 0, -2), true);
                    Mob calf = WorldMachineRigs.still(helper, EntityType.COW, FOOT.offset(-2, 0, 2), true);
                    calf.setBaby(true);
                    Mob named = WorldMachineRigs.creeper(helper, FOOT.offset(2, 0, 2), true);
                    named.setCustomName(Component.literal("Boom"));
                    Wolf wolf = WorldMachineRigs.still(helper, EntityType.WOLF, FOOT.offset(0, 0, 2), true);
                    wolf.tame(LogicPadTests.testPlayer(helper));
                    wolf.setHealth(wolf.getMaxHealth());
                    Mob outside = WorldMachineRigs.creeper(helper, FOOT.offset(4, 0, 0), true);
                    spared.addAll(List.of(calf, named, wolf, outside));
                })
                .thenIdle(70)
                .thenExecute(() -> {
                    helper.assertTrue(struck[0].getHealth() < struck[0].getMaxHealth(), "the creeper was struck");
                    assertHealth(helper, struck[1], 0, "a cow beside a pylon that strikes hostile mobs");
                    spared.forEach(mob -> assertHealth(helper, mob, 0, mob.getType() + " that is spared"));
                    WorldMachineRigs.setMode(pylon(helper), "all");
                })
                .thenIdle(70)
                .thenExecute(() -> {
                    helper.assertTrue(struck[1].getHealth() < struck[1].getMaxHealth(), "the cow was struck");
                    spared.forEach(mob -> assertHealth(helper, mob, 0, mob.getType() + " that is spared"));
                    struck[0].discard();
                    struck[1].discard();
                })
                .thenIdle(30)
                .thenExecute(() -> WorldMachineRigs.assertHalt(helper, pylon(helper), Halt.NO_TARGET, "among mobs it spares"))
                .thenSucceed();
    }

    /** One arc: ten to the nearest, and a fifth less with every jump, on to the nearest it has not struck. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void anArcJumpsFromMobToMobAndWeakens(GameTestHelper helper) {
        List<Mob> row = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    row.add(WorldMachineRigs.creeper(helper, FOOT.offset(1, 0, 0), true));
                    row.add(WorldMachineRigs.creeper(helper, FOOT.offset(2, 0, 0), true));
                    row.add(WorldMachineRigs.creeper(helper, FOOT.offset(2, 0, 2), true));
                    stand(helper, "hostile");
                })
                .thenIdle(ONE_ARC)
                .thenExecute(() -> {
                    assertHealth(helper, row.get(0), 10, "the nearest creeper");
                    assertHealth(helper, row.get(1), 8, "the second creeper");
                    assertHealth(helper, row.get(2), 6.4, "the third creeper");
                    helper.assertValueEqual(pylon(helper).energyStorage().capacity() - 2_000L >= pylon(helper).energyStorage().stored(), true,
                            "an arc takes 2,000 FE");
                })
                .thenSucceed();
    }

    /** A mob that walks in is struck within two seconds, by a pylon that stood idle. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void whoeverWalksInIsStruck(GameTestHelper helper) {
        Mob[] late = new Mob[1];
        helper.startSequence()
                .thenExecute(() -> stand(helper, "hostile"))
                .thenIdle(50)
                .thenExecute(() -> {
                    WorldMachineRigs.assertHalt(helper, pylon(helper), Halt.NO_TARGET, "with nobody there");
                    late[0] = WorldMachineRigs.creeper(helper, FOOT.offset(2, 0, 0), true);
                })
                .thenIdle(45)
                .thenExecute(() -> helper.assertTrue(late[0].getHealth() < late[0].getMaxHealth(), "the creeper that came was not struck"))
                .thenSucceed();
    }

    /**
     * A mob an arc did not kill has nobody to go for, and neither do those it calls. The arc was the
     * placer's stand-in's, who stood at the ball: whatever survived walked up to the pylon and brought
     * its kind along, and piglins held it against the placer (Symo, 2026-12-23: "why does the arc
     * pylon attrakt mobs?").
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void nobodyItStrikesGoesForIt(GameTestHelper helper) {
        List<Mob> struck = new ArrayList<>();
        Mob[] called = new Mob[1];
        helper.startSequence()
                .thenExecute(() -> {
                    struck.add(awake(helper, EntityType.HUSK, FOOT.offset(-2, 0, -2)));
                    struck.add(awake(helper, EntityType.ZOMBIFIED_PIGLIN, FOOT.offset(2, 0, -2)));
                    Piglin piglin = awake(helper, EntityType.PIGLIN, FOOT.offset(-2, 0, 2));
                    piglin.setImmuneToZombification(true);
                    struck.add(piglin);
                    struck.add(awake(helper, EntityType.WARDEN, FOOT.offset(2, 0, 2)));
                    called[0] = awake(helper, EntityType.ZOMBIFIED_PIGLIN, FOOT.offset(4, 0, 0));
                    stand(helper, "all");
                })
                .thenIdle(ONE_ARC)
                .thenExecuteFor(40, () -> {
                    struck.forEach(mob -> assertGoesForNobody(helper, mob));
                    assertGoesForNobody(helper, called[0]);
                })
                .thenExecute(() -> struck.forEach(mob ->
                        helper.assertTrue(mob.getHealth() < mob.getMaxHealth(), mob.getType() + " was struck")))
                .thenSucceed();
    }

    /** A mob with its wits about it that cannot walk off. */
    private static <M extends Mob> M awake(GameTestHelper helper, EntityType<M> type, BlockPos at) {
        M mob = WorldMachineRigs.still(helper, type, at, true);
        mob.setNoAi(false);
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        return mob;
    }

    private static void assertGoesForNobody(GameTestHelper helper, Mob mob) {
        String who = mob.getType() + " that an arc struck, or that was called,";
        helper.assertTrue(!(mob.getTarget() instanceof FakePlayer), who + " goes for the pylon");
        helper.assertTrue(!(mob.getLastHurtByMob() instanceof FakePlayer), who + " holds it against the pylon");
        helper.assertTrue(mob.getBrain().getMemoryInternal(MemoryModuleType.ANGRY_AT) == null
                || mob.getBrain().getMemoryInternal(MemoryModuleType.ANGRY_AT).isEmpty(), who + " is angry with the placer");
    }

    // ------------------------------------------------------------------ what it keeps

    /** What the dead leave goes into its slots and its tank and none of it onto the ground: a creeper is five points, a hundred mB. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void whatTheDeadLeaveIsInItsSlotsAndItsTank(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    helmeted(helper, FOOT.offset(1, 0, 0));
                    stand(helper, "hostile");
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(helper.getEntities(EntityType.CREEPER, FOOT, 6).size(), 0, "the creepers left alive");
                    helper.assertValueEqual(WorldMachineRigs.count(pylon(helper).outputHandler(), Items.DIAMOND_HELMET), 1, "the helmets it got");
                    helper.assertTrue(FluidStack.matches(pylon(helper).tank().getFluid(), experience(100)),
                            "its tank holds " + pylon(helper).tank().getFluid());
                    WorldMachineRigs.assertNothingLies(helper, FOOT, 6, "a creeper struck down");
                    helper.assertValueEqual(helper.getEntities(EntityType.EXPERIENCE_ORB, FOOT, 6).size(), 0, "the orbs on the ground");
                })
                .thenSucceed();
    }

    /** A creeper in a helmet that it drops for certain, and that adds nothing to its experience. */
    private static Mob helmeted(GameTestHelper helper, BlockPos at) {
        Mob creeper = WorldMachineRigs.creeper(helper, at, false);
        creeper.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        creeper.setDropChance(EquipmentSlot.HEAD, 2.0F);
        return creeper;
    }

    /**
     * Full slots: what the first leaves lies on the ground and the next mob is let be, from the next
     * tick on, or a fitted pylon would cover the floor before it looked down; with room it picks that
     * up and goes on.
     */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void withFullSlotsItStrikesNobodyAndGoesOnOnceThereIsRoom(GameTestHelper helper) {
        Mob[] next = new Mob[1];
        helper.startSequence()
                .thenExecute(() -> {
                    // Next to it, not at the area's edge: what falls rolls most of a block.
                    helmeted(helper, FOOT.offset(1, 0, 0));
                    ArcPylonBlockEntity pylon = stand(helper, "hostile");
                    EnergyBalanceTests.fit(pylon, true);
                    WorldMachineRigs.power(pylon);
                    EnergyBalanceTests.fill(pylon.outputHandler(), Items.DIRT);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(helper.getEntities(EntityType.CREEPER, FOOT, 6).size(), 0,
                        "the rig: the creepers left alive"))
                .thenExecute(() -> {
                    helper.assertTrue(helper.getEntities(EntityType.ITEM, FOOT, 6).stream()
                            .anyMatch(lying -> lying.getItem().is(Items.DIAMOND_HELMET)), "its helmet lies on the ground");
                    next[0] = WorldMachineRigs.creeper(helper, FOOT.offset(-2, 0, 0), true);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    assertHealth(helper, next[0], 0, "a creeper beside a pylon with full slots");
                    WorldMachineRigs.assertHalt(helper, pylon(helper), Halt.NO_ROOM, "with full slots");
                    helper.assertTrue(helper.getEntities(EntityType.ITEM, FOOT, 6).stream().anyMatch(lying ->
                            lying.getItem().is(Items.DIAMOND_HELMET) && pylon(helper).box().isInside(lying.blockPosition())),
                            "the rig: the helmet rolled out of the area");
                    WorldMachineRigs.power(pylon(helper));
                    EnergyBalanceTests.empty(pylon(helper).outputHandler());
                })
                .thenIdle(50)
                .thenExecute(() -> {
                    helper.assertValueEqual(WorldMachineRigs.count(pylon(helper).outputHandler(), Items.DIAMOND_HELMET), 1, "the helmets it got");
                    helper.assertTrue(next[0].getHealth() < next[0].getMaxHealth(), "with room again it strikes");
                })
                .thenSucceed();
    }

    /** A full tank is no reason to let a mob live: the experience is left as orbs. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void withAFullTankTheExperienceLiesThereAndItGoesOn(GameTestHelper helper) {
        Mob[] tough = new Mob[1];
        helper.startSequence()
                .thenExecute(() -> {
                    helmeted(helper, FOOT.offset(2, 0, 0));
                    tough[0] = WorldMachineRigs.creeper(helper, FOOT.offset(-2, 0, 0), true);
                    stand(helper, "hostile").tank().fill(experience(Integer.MAX_VALUE), IFluidHandler.FluidAction.EXECUTE);
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    helper.assertValueEqual(helper.getEntities(EntityType.CREEPER, FOOT, 6).size(), 1, "the creepers left alive");
                    helper.assertTrue(!helper.getEntities(EntityType.EXPERIENCE_ORB, FOOT, 6).isEmpty(), "the experience is nowhere");
                    helper.assertTrue(tough[0].getMaxHealth() - tough[0].getHealth() >= 30, "it went on striking: "
                            + (tough[0].getMaxHealth() - tough[0].getHealth()) + " health in five seconds");
                })
                .thenSucceed();
    }

    /** A click on the tank with an empty hand is a drink: fifty points out of a thousand mB, and none of it twice. */
    @GameTest(template = ARENA)
    public static void aClickOnItsTankGivesTheExperience(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        stand(helper, "hostile").tank().fill(experience(1_010), IFluidHandler.FluidAction.EXECUTE);
        LogicPadTests.rightClick(helper, player, BALL, false);
        if (!(player.containerMenu instanceof ArcPylonMenu window)) {
            helper.fail("a click on the ball opened " + player.containerMenu);
            return;
        }
        helper.assertTrue(window.clickMenuButton(player, MachineMenu.BUTTON_TANK), "the tank takes the click");
        helper.assertValueEqual(player.totalExperience, 50, "the points the player got");
        helper.assertValueEqual(pylon(helper).tank().getFluidAmount(), 10, "the mB left, less than a point");
        window.clickMenuButton(player, MachineMenu.BUTTON_TANK);
        helper.assertValueEqual(player.totalExperience, 50, "the points after another click on less than a point");
        helper.succeed();
    }

    // ------------------------------------------------------------------ whom it asks

    /** A mob its placer may not hit is not struck; the claim is asked once and not every second. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void itStrikesNobodyItsPlacerMayNotHit(GameTestHelper helper) {
        int[] asked = new int[1];
        Mob[] guarded = new Mob[1];
        List<Runnable> over = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    ServerPlayer placer = LogicPadTests.testPlayer(helper, "pylon-claim");
                    guarded[0] = WorldMachineRigs.creeper(helper, FOOT.offset(2, 0, 0), true);
                    WorldMachineRigs.placedBy(helper, placer, ModBlocks.ARC_PYLON.get(), FLOOR, ArcPylonBlockEntity.class);
                    Consumer<AttackEntityEvent> listener = event -> {
                        if (event.getTarget() == guarded[0] && event.getEntity().getUUID().equals(placer.getUUID())) {
                            asked[0]++;
                            event.setCanceled(true);
                        }
                    };
                    NeoForge.EVENT_BUS.addListener(AttackEntityEvent.class, listener);
                    over.add(() -> NeoForge.EVENT_BUS.unregister(listener));
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    over.forEach(Runnable::run);
                    assertHealth(helper, guarded[0], 0, "a creeper in somebody's claim");
                    helper.assertValueEqual(asked[0], 1, "how often the claim was asked");
                    WorldMachineRigs.assertHalt(helper, pylon(helper), Halt.CLAIMED, "with nobody it may strike");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ two blocks, one machine

    /** Symo, 2026-12-23: "maybe we make the arc pylon 2 high?" One click sets both halves, and under a block it sets none. */
    @GameTest(template = ARENA)
    public static void onePlacesBothHalvesOrNone(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, ModBlocks.ARC_PYLON.toStack());
        helper.setBlock(BALL, Blocks.STONE);
        LogicPadTests.rightClick(helper, player, FLOOR, false);
        helper.assertBlockPresent(Blocks.AIR, FOOT);
        helper.assertBlockPresent(Blocks.STONE, BALL);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "the pylons in the hand after a click that set none");
        helper.setBlock(BALL, Blocks.AIR);
        LogicPadTests.rightClick(helper, player, FLOOR, false);
        assertStands(helper);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 0, "the pylons in the hand after a click that set one");
        helper.succeed();
    }

    private static void assertStands(GameTestHelper helper) {
        for (BlockPos half : List.of(FOOT, BALL)) {
            helper.assertBlockPresent(ModBlocks.ARC_PYLON.get(), half);
            helper.assertBlockProperty(half, ArcPylonBlock.HALF, half.equals(FOOT) ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
        }
        helper.assertValueEqual(helper.getBlockState(BALL).getValue(MachineBlock.FACING),
                helper.getBlockState(FOOT).getValue(MachineBlock.FACING), "the way its upper half looks");
    }

    /** Broken at either half: both go, one item and what was in it lie there; in creative no item, and still what was in it. */
    @GameTest(template = ARENA)
    public static void brokenAtEitherHalfItIsGoneAndGivesOneItem(GameTestHelper helper) {
        for (BlockPos half : List.of(FOOT, BALL)) {
            for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
                String how = "broken at " + (half.equals(FOOT) ? "the foot" : "the ball") + " in " + mode.getName();
                ServerPlayer player = LogicPadTests.testPlayer(helper);
                player.setGameMode(mode);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
                stand(helper, "hostile");
                putInto(helper, new ItemStack(Items.GUNPOWDER, 5));
                player.gameMode.destroyBlock(helper.absolutePos(half));
                helper.assertBlockPresent(Blocks.AIR, FOOT);
                helper.assertBlockPresent(Blocks.AIR, BALL);
                helper.assertValueEqual(lying(helper, ModBlocks.ARC_PYLON.asItem()), mode == GameType.CREATIVE ? 0 : 1, "the pylons that lie there, " + how);
                helper.assertValueEqual(lying(helper, Items.GUNPOWDER), 5, "the gunpowder that lies there, " + how);
                helper.getEntities(EntityType.ITEM, FOOT, 4).forEach(ItemEntity::discard);
            }
        }
        helper.succeed();
    }

    private static void putInto(GameTestHelper helper, ItemStack stack) {
        ((net.neoforged.neoforge.items.IItemHandlerModifiable) pylon(helper).outputHandler()).setStackInSlot(0, stack);
    }

    private static int lying(GameTestHelper helper, Item item) {
        return helper.getEntities(EntityType.ITEM, FOOT, 4).stream().map(ItemEntity::getItem)
                .filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    /** Every item of ours that is used on a machine, used on the ball: it reaches the machine in the foot. */
    @GameTest(template = ARENA)
    public static void everyToolReachesThePylonThroughItsBall(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        ArcPylonBlockEntity pylon = stand(helper, "all");
        use(helper, player, ModItems.SPEED_UPGRADE.toStack(), true);
        helper.assertValueEqual(pylon.upgradeInventory().getStackInSlot(UpgradeType.SPEED.ordinal()).getCount(), 1, "the speed upgrades in it");
        use(helper, player, ModItems.IRON_TIER_UPGRADE.toStack(), true);
        helper.assertTrue(pylon.tierSlot().getStackInSlot(0).is(ModItems.IRON_TIER_UPGRADE.get()), "a tier upgrade goes in");

        ItemStack card = ModItems.CONFIG_CARD.toStack();
        use(helper, player, card, true);
        WorldMachineRigs.setMode(pylon, "hostile");
        use(helper, player, card, false);
        helper.assertValueEqual(pylon.mode(), ArcPylonBlockEntity.ALL, "the mode off the card that copied it");

        putInto(helper, new ItemStack(Items.GUNPOWDER, 5));
        use(helper, player, ModItems.FILTER.toStack(), true);
        helper.assertValueEqual(FilterItem.contents(player.getMainHandItem()).size(), 1, "the entries a Filter took from it");

        use(helper, player, ModItems.LIQUID_EXPERIENCE_BUCKET.toStack(), false);
        helper.assertTrue(player.getMainHandItem().is(Items.BUCKET) && pylon.tank().getFluidAmount() == 1_000,
                "a bucket emptied on it leaves " + pylon.tank().getFluid() + " and " + player.getMainHandItem());

        Direction front = helper.getBlockState(FOOT).getValue(MachineBlock.FACING);
        use(helper, player, ModItems.WRENCH.toStack(), false);
        assertStands(helper);
        helper.assertTrue(helper.getBlockState(FOOT).getValue(MachineBlock.FACING) != front, "a wrench turns it");

        use(helper, player, ItemStack.EMPTY, false);
        helper.assertTrue(player.containerMenu instanceof ArcPylonMenu, "an empty hand opened " + player.containerMenu);
        player.closeContainer();

        use(helper, player, ModItems.WRENCH.toStack(), true);
        helper.assertBlockPresent(Blocks.AIR, FOOT);
        helper.assertBlockPresent(Blocks.AIR, BALL);
        helper.assertTrue(player.getInventory().contains(stack -> stack.is(ModBlocks.ARC_PYLON.asItem())), "a wrench hands it over");
        helper.succeed();
    }

    private static void use(GameTestHelper helper, ServerPlayer player, ItemStack held, boolean crouching) {
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        LogicPadTests.rightClick(helper, player, BALL, crouching);
    }
}
