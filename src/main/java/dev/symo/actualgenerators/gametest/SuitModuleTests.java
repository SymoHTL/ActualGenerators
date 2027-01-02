package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.gear.ArcSuit;
import dev.symo.actualgenerators.item.gear.ArcSuitItem;
import dev.symo.actualgenerators.item.gear.Gear;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.item.gear.GearModules;
import dev.symo.actualgenerators.item.gear.GearPower;
import dev.symo.actualgenerators.menu.GearMenu;
import dev.symo.actualgenerators.menu.InventoryNews;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SculkSensorBlock;
import net.minecraft.world.level.block.state.properties.SculkSensorPhase;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static dev.symo.actualgenerators.gametest.ArcSuitTests.chest;
import static dev.symo.actualgenerators.gametest.ArcSuitTests.value;
import static dev.symo.actualgenerators.gametest.ArcSuitTests.wearing;
import static dev.symo.actualgenerators.gametest.GearRigs.DARMSTADTIUM;
import static dev.symo.actualgenerators.gametest.GearRigs.LEAD;
import static dev.symo.actualgenerators.gametest.GearRigs.box;
import static dev.symo.actualgenerators.gametest.GearRigs.crystal;
import static dev.symo.actualgenerators.gametest.GearRigs.full;
import static dev.symo.actualgenerators.gametest.GearRigs.stand;

/**
 * The modules the Arc Suit got on 2026-12-29, but for the one that saves from death ({@link UndyingTests}). Each does what its one sentence says, is paid for what happened and for
 * nothing else, and does nothing without charge, with its switch off or with its piece off. Prices are in millionths of the Lead
 * crystal's most ({@link #fe}).
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class SuitModuleTests {
    private static final String EMPTY = "empty";
    private static final String ARENA = "arena";
    /** 34 by 35 with a floor: a lane of thirty blocks. */
    private static final String RING = "ring";

    private SuitModuleTests() {
    }

    /** What a module does nothing without. */
    enum Without {
        SWITCH, CHARGE, PIECE
    }

    /** Wears every module of the suit's that this test is about, with one of the three missing. {@code price} is what the first thing it does costs. */
    static ServerPlayer without(GameTestHelper helper, Without what, GearModule module, long price) {
        ServerPlayer player = wearing(helper, what == Without.CHARGE ? crystal(LEAD, price - 1) : full(LEAD), module);
        ItemStack piece = player.getItemBySlot(slotOf(module));
        if (what == Without.SWITCH) {
            GearModules.flip(piece, module);
        } else if (what == Without.PIECE) {
            player.setItemSlot(slotOf(module), ItemStack.EMPTY);
        }
        player.doTick();
        ArcSuit.refresh(player);
        return player;
    }

    private static EquipmentSlot slotOf(GearModule module) {
        if (module.piece() == null) {
            throw new GameTestAssertException("the rig: " + module + " goes into no piece");
        }
        return module.piece().getSlot();
    }

    /** So many millionths of what a Lead crystal holds, in FE. */
    static long fe(long millionths) {
        return ModItems.fluxCrystals().get(LEAD).get().capacity() / 1_000_000 * millionths;
    }

    private static long charge(ServerPlayer player) {
        return GearPower.energy(chest(player));
    }

    /** A second of the suit's, however the game's clock stands. */
    private static void second(ServerPlayer player) {
        ArcSuit.pass(player, chest(player));
    }

    // ---- the Feeder

    private static void carries(ServerPlayer player, Item... food) {
        player.getInventory().items.replaceAll(stack -> ItemStack.EMPTY);
        for (int place = 0; place < food.length; place++) {
            player.getInventory().setItem(9 + place, new ItemStack(food[place], food[place].getDefaultMaxStackSize() == 1 ? 1 : 3));
        }
    }

    /** Food is eaten out of the inventory when the wearer is hungry, and never more than fits. */
    @GameTest(template = EMPTY)
    public static void theFeederEatsWhatFitsAndLeavesTheRest(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, full(LEAD), GearModule.FEEDER);
        Item[] all = {Items.GOLDEN_APPLE, Items.CHORUS_FRUIT, Items.ROTTEN_FLESH, Items.SUSPICIOUS_STEW, Items.BREAD, Items.COOKED_BEEF, Items.MUSHROOM_STEW};
        record Meal(int hunger, Item eats) {
        }
        // Beef gives eight, the stew six, bread five.
        for (Meal meal : List.of(new Meal(12, Items.COOKED_BEEF), new Meal(13, Items.MUSHROOM_STEW), new Meal(14, Items.MUSHROOM_STEW),
                new Meal(15, Items.BREAD), new Meal(16, Items.AIR), new Meal(20, Items.AIR))) {
            carries(player, all);
            LogicPadTests.forgetNews(player);
            player.getFoodData().setFoodLevel(meal.hunger());
            long before = charge(player);
            second(player);
            for (Item food : all) {
                int had = food.getDefaultMaxStackSize() == 1 ? 1 : 3;
                helper.assertValueEqual(player.getInventory().countItem(food), had - (food == meal.eats() ? 1 : 0), food + " left with the hunger at " + meal.hunger());
            }
            boolean ate = meal.eats() != Items.AIR;
            helper.assertValueEqual(before - charge(player), ate ? fe(200) : 0L, "FE for a meal with the hunger at " + meal.hunger());
            helper.assertTrue(player.getFoodData().getFoodLevel() <= 20 && player.getFoodData().getFoodLevel() > meal.hunger() == ate,
                    "the hunger went from " + meal.hunger() + " to " + player.getFoodData().getFoodLevel());
            boolean stew = meal.eats() == Items.MUSHROOM_STEW;
            helper.assertValueEqual(player.getInventory().getItem(9 + 6).is(Items.BOWL), stew, "whether the bowl lies where the stew was, at " + meal.hunger());
            InventoryNews.ofThePress(player).tell();
            helper.assertValueEqual(ate ? LogicPadTests.newsOf(player, meal.eats()) : 0, ate ? -1 : 0, "of its food the player is told at " + meal.hunger());
        }

        // What one eats for another reason, or what harms, is left alone however hungry the wearer is.
        carries(player, Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE, Items.CHORUS_FRUIT, Items.ROTTEN_FLESH, Items.SPIDER_EYE, Items.PUFFERFISH, Items.POISONOUS_POTATO, Items.CHICKEN);
        player.getFoodData().setFoodLevel(1);
        second(player);
        helper.assertValueEqual(player.getFoodData().getFoodLevel(), 1, "the hunger with nothing but golden apples, chorus fruit and what harms");

        // Not out of a hand that eats already, and never for nothing.
        carries(player, Items.BREAD);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.APPLE));
        player.startUsingItem(InteractionHand.OFF_HAND);
        second(player);
        helper.assertValueEqual(player.getFoodData().getFoodLevel(), 1, "the hunger while the wearer eats by hand");
        player.stopUsingItem();
        player.setGameMode(GameType.CREATIVE);
        second(player);
        helper.assertValueEqual(player.getInventory().countItem(Items.BREAD), 3, "bread of one in creative mode");
        for (Without what : Without.values()) {
            ServerPlayer hungry = without(helper, what, GearModule.FEEDER, fe(200));
            carries(hungry, Items.BREAD);
            hungry.getFoodData().setFoodLevel(1);
            long before = charge(hungry);
            second(hungry);
            helper.assertValueEqual(hungry.getFoodData().getFoodLevel(), 1, "the hunger without the " + what);
            helper.assertValueEqual(charge(hungry), before, "FE without the " + what);
        }
        helper.succeed();
    }

    // ---- the Purifier

    private static final List<Holder<MobEffect>> HARM = List.of(MobEffects.POISON, MobEffects.WITHER, MobEffects.BLINDNESS, MobEffects.CONFUSION, MobEffects.HUNGER);

    private static List<String> effects(ServerPlayer player) {
        return player.getActiveEffects().stream().map(effect -> effect.getEffect().getRegisteredName()).sorted().toList();
    }

    /** Poison, Wither, Blindness, Nausea and Hunger are taken off the wearer for charge. */
    @GameTest(template = EMPTY)
    public static void thePurifierKeepsFiveEffectsOffAndNoOther(GameTestHelper helper) {
        Set<Holder<MobEffect>> tagged = BuiltInRegistries.MOB_EFFECT.getTag(ModTags.Effects.PURIFIED).orElseThrow().stream().collect(Collectors.toSet());
        helper.assertValueEqual(tagged, Set.copyOf(HARM), "what the tag holds");

        List<Holder<MobEffect>> stay = List.of(MobEffects.MOVEMENT_SLOWDOWN, MobEffects.REGENERATION, MobEffects.DIG_SLOWDOWN);
        List<String> kept = stay.stream().map(Holder::getRegisteredName).sorted().toList();
        // What was there before the helmet went on is taken off within a second, and what comes after it never gets there.
        for (boolean there : new boolean[] {true, false}) {
            ServerPlayer player = wearing(helper, full(LEAD), GearModule.PURIFIER);
            ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
            player.setItemSlot(EquipmentSlot.HEAD, there ? ItemStack.EMPTY : helmet);
            stay.forEach(effect -> player.addEffect(new MobEffectInstance(effect, 600)));
            HARM.forEach(effect -> player.addEffect(new MobEffectInstance(effect, 600)));
            String when = there ? "were there before the helmet" : "came after it";
            helper.assertValueEqual(player.getActiveEffects().size(), stay.size() + (there ? HARM.size() : 0), "effects at once, of those that " + when);
            player.setItemSlot(EquipmentSlot.HEAD, helmet);
            long before = there ? charge(player) : fe(1_000_000);
            second(player);
            helper.assertValueEqual(effects(player), kept, "effects that are left of those that " + when);
            helper.assertValueEqual(before - charge(player), fe(5_000), "FE for five effects that " + when);
            second(player);
            helper.assertValueEqual(before - charge(player), fe(5_000), "FE after a second in which there was nothing to keep off, of those that " + when);
        }

        // With charge for one it keeps one off.
        ServerPlayer poor = wearing(helper, crystal(LEAD, fe(1_500)), GearModule.PURIFIER);
        HARM.forEach(effect -> poor.addEffect(new MobEffectInstance(effect, 600)));
        helper.assertValueEqual(poor.getActiveEffects().size(), 4, "effects that come with charge for one");
        helper.assertValueEqual(charge(poor), fe(500), "FE left with charge for one");
        for (Without what : Without.values()) {
            ServerPlayer ill = without(helper, what, GearModule.PURIFIER, fe(1_000));
            long had = charge(ill);
            ill.addEffect(new MobEffectInstance(MobEffects.WITHER, 600));
            helper.assertTrue(ill.hasEffect(MobEffects.WITHER), "the Wither comes without the " + what);
            second(ill);
            helper.assertTrue(ill.hasEffect(MobEffects.WITHER), "the Wither goes on without the " + what);
            helper.assertValueEqual(charge(ill), had, "FE without the " + what);
        }

        // What something else keeps off is not paid for.
        ServerPlayer immune = wearing(helper, full(LEAD), GearModule.PURIFIER);
        Consumer<MobEffectEvent.Applicable> other = event -> {
            if (event.getEntity() == immune) {
                event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
            }
        };
        NeoForge.EVENT_BUS.addListener(MobEffectEvent.Applicable.class, other);
        try {
            immune.addEffect(new MobEffectInstance(MobEffects.POISON, 600));
        } finally {
            NeoForge.EVENT_BUS.unregister(other);
        }
        helper.assertValueEqual(charge(immune), fe(1_000_000), "FE for a Poison something else keeps off");
        helper.succeed();
    }

    /**
     * No tick of damage gets through: every effect of the tag, at levels from the lowest to where it hurts every
     * tick, for two seconds, and a source that tries again every tick, as a Wither Rose does.
     */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void whatThePurifierKeepsOffTakesNoHealth(GameTestHelper helper) {
        int[] levels = {0, 1, 2, 3, 4, 5, 9, 127};
        List<Holder<MobEffect>> hurting = List.of(MobEffects.POISON, MobEffects.WITHER);
        Map<String, ServerPlayer> guarded = new LinkedHashMap<>();
        Map<String, ServerPlayer> bare = new LinkedHashMap<>();
        Map<String, Float> lowest = new LinkedHashMap<>();
        for (Holder<MobEffect> effect : BuiltInRegistries.MOB_EFFECT.getTag(ModTags.Effects.PURIFIED).orElseThrow()) {
            for (int level : levels) {
                // Two hundred is a time at which Poison and Wither hurt in their first tick.
                String name = effect.getRegisteredName() + " " + (level + 1);
                ServerPlayer player = wearing(helper, full(LEAD), GearModule.PURIFIER);
                player.addEffect(new MobEffectInstance(effect, 200, level));
                guarded.put(name, player);
                if (hurting.contains(effect)) {
                    ServerPlayer other = LogicPadTests.testPlayer(helper);
                    IntStream.range(0, 61).forEach(tick -> other.tick());
                    other.addEffect(new MobEffectInstance(effect, 200, level));
                    bare.put(name, other);
                }
            }
        }
        ServerPlayer among = wearing(helper, full(LEAD), GearModule.PURIFIER);
        Runnable lookAt = () -> {
            guarded.forEach((name, player) -> {
                player.doTick();
                lowest.merge(name, player.getHealth(), Math::min);
            });
            bare.forEach((name, player) -> {
                player.doTick();
                lowest.merge("without it " + name, player.getHealth(), Math::min);
            });
            among.addEffect(new MobEffectInstance(MobEffects.WITHER, 40));
            among.doTick();
            lowest.merge("among Wither Roses", among.getHealth(), Math::min);
        };
        helper.startSequence()
                .thenExecuteFor(41, lookAt)
                .thenExecute(() -> {
                    bare.keySet().forEach(name -> helper.assertTrue(lowest.get("without it " + name) < 20, "the rig: " + name + " hurts who has no helmet on"));
                    List<String> hurt = lowest.entrySet().stream().filter(entry -> !entry.getKey().startsWith("without it") && entry.getValue() < 20)
                            .map(entry -> entry.getKey() + " down to " + entry.getValue()).toList();
                    helper.assertTrue(hurt.isEmpty(), "health lost under a Purifier: " + hurt);
                    long paid = fe(1_000_000) - charge(among);
                    helper.assertTrue(paid >= fe(2_000) && paid <= fe(3_000), "FE for two seconds among Wither Roses, at " + fe(1_000) + " a second: " + paid);
                })
                .thenSucceed();
    }

    // ---- the Long Reach

    private static boolean hits(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        player.gameMode.handleBlockBreakAction(helper.absolutePos(pos), ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, Direction.WEST,
                helper.getLevel().getMaxBuildHeight(), 0);
        return helper.getBlockState(pos).isAir();
    }

    /** Building and breaking reach a few blocks further. What only the module reaches is paid for, by the block. */
    @GameTest(template = ARENA)
    public static void theLongReachBuildsAndBreaksFartherAway(GameTestHelper helper) {
        BlockPos near = new BlockPos(4, 2, 1);
        BlockPos far = new BlockPos(8, 2, 1);
        ServerPlayer player = wearing(helper, full(LEAD), GearModule.LONG_REACH);
        stand(helper, player, new Vec3(1.5, 2, 1.5), far);
        helper.assertValueEqual(value(player, Attributes.BLOCK_INTERACTION_RANGE), 7.5, "how far it reaches for blocks");
        helper.assertValueEqual(value(player, Attributes.ENTITY_INTERACTION_RANGE), 6.0, "how far it reaches for mobs");
        long before = charge(player);
        for (BlockPos pos : List.of(near, far)) {
            helper.setBlock(pos, Blocks.SLIME_BLOCK);
            helper.assertTrue(hits(helper, player, pos), "a block at " + pos + " breaks");
            helper.assertValueEqual(before - charge(player), pos == near ? 0L : fe(50), "FE after a block at " + pos);
        }
        // A click on a block that far away builds against it.
        player.getAbilities().instabuild = false;
        for (BlockPos pos : List.of(near, far)) {
            helper.setBlock(pos, Blocks.STONE);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT, 2));
            LogicPadTests.rightClick(helper, player, pos, false);
            helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "dirt left after a click on " + pos);
            helper.assertValueEqual(before - charge(player), pos == near ? fe(50) : fe(100), "FE after dirt was built at " + pos);
            BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 2, 1)).forEach(at -> helper.setBlock(at.immutable(), Blocks.AIR));
        }

        // A claim that keeps the block keeps the charge too.
        helper.setBlock(far, Blocks.SLIME_BLOCK);
        Consumer<BlockEvent.BreakEvent> claim = event -> event.setCanceled(event.getPos().equals(helper.absolutePos(far)));
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, claim);
        try {
            helper.assertTrue(!hits(helper, player, far), "the rig: a claim keeps the block");
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
        helper.assertValueEqual(before - charge(player), fe(100), "FE after a block a claim kept");
        for (Without what : Without.values()) {
            ServerPlayer other = without(helper, what, GearModule.LONG_REACH, fe(50));
            stand(helper, other, new Vec3(1.5, 2, 1.5), far);
            helper.assertValueEqual(value(other, Attributes.BLOCK_INTERACTION_RANGE), 4.5, "how far it reaches without the " + what);
            helper.assertTrue(!hits(helper, other, far), "the block stays without the " + what);
        }
        helper.succeed();
    }

    /** What the hand of a player does to a mob, with what in it, and how one sees that it did. */
    private record Deed(String name, EntityType<? extends Mob> to, Item with, boolean hits, Predicate<Mob> done) {
    }

    private static final List<Deed> DEEDS = List.of(
            new Deed("a hit", EntityType.COW, Items.AIR, true, mob -> mob.getHealth() < mob.getMaxHealth()),
            new Deed("a hit with a sword", EntityType.ZOMBIE, Items.DIAMOND_SWORD, true, mob -> mob.getHealth() < mob.getMaxHealth()),
            new Deed("wheat", EntityType.COW, Items.WHEAT, false, mob -> ((Animal) mob).isInLove()),
            new Deed("shears", EntityType.SHEEP, Items.SHEARS, false, mob -> ((Sheep) mob).isSheared()),
            new Deed("dye", EntityType.SHEEP, Items.RED_DYE, false, mob -> ((Sheep) mob).getColor() == DyeColor.RED),
            new Deed("a lead", EntityType.COW, Items.LEAD, false, Mob::isLeashed),
            new Deed("a saddle", EntityType.PIG, Items.SADDLE, false, mob -> ((Pig) mob).isSaddled()),
            new Deed("a trade", EntityType.WANDERING_TRADER, Items.AIR, false, mob -> ((AbstractVillager) mob).isTrading()));

    /** What the client sends when the player clicks a mob: the server looks at how far away it is before it does anything. */
    private static void clicks(ServerPlayer player, Mob mob, Deed deed) {
        player.connection.handleInteract(deed.hits() ? ServerboundInteractPacket.createAttackPacket(mob, false)
                : ServerboundInteractPacket.createInteractionPacket(mob, false, InteractionHand.MAIN_HAND));
    }

    /**
     * The longer reach holds for entities too: it hits, feeds and leads as far as it builds, and is paid for what
     * only it reaches. A mob farther away than that is refused, and so is a far one without the module.
     */
    @GameTest(template = RING, timeoutTicks = 100)
    public static void theLongReachGoesOutToMobsToo(GameTestHelper helper) {
        Vec3 feet = new Vec3(2.5, 2, 10.5);
        // The game's own three blocks and the one the server gives on top; then the three more; and past all of them.
        BlockPos near = new BlockPos(4, 2, 10);
        BlockPos far = new BlockPos(7, 2, 10);
        BlockPos beyond = new BlockPos(11, 2, 10);
        for (Deed deed : DEEDS) {
            for (BlockPos at : List.of(near, far, beyond)) {
                String where = deed.name() + " " + (at == near ? "near by" : at == far ? "farther away" : "beyond its reach");
                Mob mob = helper.spawnWithNoFreeWill(deed.to(), at);
                ServerPlayer player = wearing(helper, full(LEAD), GearModule.LONG_REACH);
                stand(helper, player, feet, at);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(deed.with()));
                long before = charge(player);
                clicks(player, mob, deed);
                helper.assertValueEqual(deed.done().test(mob), at != beyond, "whether it did something: " + where);
                helper.assertValueEqual(before - charge(player), at == far ? fe(50) : 0L, "FE for " + where);
                mob.discard();
            }
            for (Without what : Without.values()) {
                Mob mob = helper.spawnWithNoFreeWill(deed.to(), far);
                ServerPlayer other = without(helper, what, GearModule.LONG_REACH, fe(50));
                stand(helper, other, feet, far);
                other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(deed.with()));
                long before = charge(other);
                clicks(other, mob, deed);
                helper.assertTrue(!deed.done().test(mob), deed.name() + " farther away does nothing without the " + what);
                helper.assertValueEqual(charge(other), before, "FE for " + deed.name() + " without the " + what);
                mob.discard();
            }
        }
        helper.succeed();
    }

    /** Nothing is paid where nothing was done: a claim, a mob that was hit a moment ago, an empty hand on a cow; nor for an arc, which goes by itself. */
    @GameTest(template = RING, timeoutTicks = 100)
    public static void aFarMobThatWasLeftAloneCostsNothing(GameTestHelper helper) {
        BlockPos far = new BlockPos(7, 2, 10);
        Vec3 feet = new Vec3(2.5, 2, 10.5);
        Mob cow = GearTests.target(helper, EntityType.COW, far);
        ServerPlayer player = wearing(helper, full(LEAD), GearModule.LONG_REACH);
        stand(helper, player, feet, far);
        Deed hit = DEEDS.getFirst();
        Deed use = new Deed("a use", EntityType.COW, Items.AIR, false, mob -> true);
        long before = charge(player);
        clicks(player, cow, use);
        helper.assertValueEqual(before - charge(player), 0L, "FE for an empty hand on a cow");
        Consumer<AttackEntityEvent> noHit = event -> event.setCanceled(event.getTarget() == cow);
        Consumer<PlayerInteractEvent.EntityInteract> noUse = event -> event.setCanceled(event.getTarget() == cow);
        NeoForge.EVENT_BUS.addListener(AttackEntityEvent.class, noHit);
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.EntityInteract.class, noUse);
        try {
            clicks(player, cow, hit);
            for (Item item : List.of(Items.WHEAT, Items.LEAD)) {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
                clicks(player, cow, use);
                helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "the rig: a claim keeps the cow from " + item);
            }
        } finally {
            NeoForge.EVENT_BUS.unregister(noHit);
            NeoForge.EVENT_BUS.unregister(noUse);
        }
        helper.assertValueEqual(GearTests.lost(cow), 0.0, "the rig: a claim keeps the cow from a hit");
        helper.assertValueEqual(before - charge(player), 0L, "FE for what a claim forbade");

        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        clicks(player, cow, hit);
        helper.assertValueEqual(before - charge(player), fe(50), "FE for the first hit");
        clicks(player, cow, hit);
        helper.assertValueEqual(before - charge(player), fe(50), "FE after a second one in the same moment, which hurts nobody");

        ItemStack caster = GearRigs.fitted(ModItems.ARC_CASTER.toStack(), full(LEAD));
        player.setItemInHand(InteractionHand.MAIN_HAND, caster);
        cow.discard();
        Mob zombie = GearTests.target(helper, EntityType.ZOMBIE, far);
        stand(helper, player, feet, far);
        before = charge(player);
        GearRigs.useInTheAir(helper, player, false);
        helper.assertTrue(GearTests.lost(zombie) > 0, "the rig: the arc hits it");
        helper.assertValueEqual(before - charge(player), 0L, "FE of the suit's for an arc that hits a far monster");
        helper.succeed();
    }

    // ---- the Fins

    private static final BlockPos LANE = new BlockPos(2, 1, 5);

    /** Lays a lane of thirty blocks: what one walks on, and what one walks through. */
    private static void lane(GameTestHelper helper, Block floor, Block through) {
        box(helper, LANE.offset(0, 0, -1), LANE.offset(29, 0, 1), floor);
        box(helper, LANE.offset(0, 1, -1), LANE.offset(29, 2, 1), through);
    }

    /** Blocks a tick of whoever goes along the lane with the key held, once they are as fast as they get. */
    private static double pace(GameTestHelper helper, ServerPlayer player, boolean sprints) {
        player.setPos(helper.absoluteVec(new Vec3(LANE.getX() + 0.5, 2, LANE.getZ() + 0.5)));
        player.setDeltaMovement(Vec3.ZERO);
        player.setYRot(-90);
        player.setXRot(0);
        // Without Fins lava takes a while to get going in; and a swimmer is at the end of the lane before that.
        for (int tick = 0; tick < (sprints ? 25 : 60); tick++) {
            step(player, sprints);
        }
        double from = player.getX();
        for (int tick = 0; tick < 10; tick++) {
            step(player, sprints);
        }
        return (player.getX() - from) / 10;
    }

    /** A tick in which the forward key is held; the server hears of the way it took. */
    private static void step(ServerPlayer player, boolean sprints) {
        step(player, sprints, 1);
    }

    private static void step(ServerPlayer player, boolean sprints, float key) {
        Vec3 before = player.position();
        player.zza = key;
        player.setSprinting(sprints);
        player.doTick();
        player.setKnownMovement(player.position().subtract(before));
    }

    /**
     * The Fins take away what slows walking and digging, in the water and in the air as well: whatever one walks on
     * or through, the pace is the one on stone.
     */
    @GameTest(template = RING, timeoutTicks = 200, batch = "fins")
    public static void withFinsNothingSlowsAStep(GameTestHelper helper) {
        Map<String, List<Block>> lanes = new LinkedHashMap<>();
        lanes.put("soul sand", List.of(Blocks.SOUL_SAND, Blocks.AIR));
        lanes.put("honey", List.of(Blocks.HONEY_BLOCK, Blocks.AIR));
        lanes.put("slime", List.of(Blocks.SLIME_BLOCK, Blocks.AIR));
        lanes.put("a cobweb", List.of(Blocks.STONE, Blocks.COBWEB));
        lanes.put("a berry bush", List.of(Blocks.GRASS_BLOCK, Blocks.SWEET_BERRY_BUSH));
        lanes.put("powder snow", List.of(Blocks.STONE, Blocks.POWDER_SNOW));
        lanes.put("water", List.of(Blocks.STONE, Blocks.WATER));
        lanes.put("lava", List.of(Blocks.STONE, Blocks.LAVA));
        List<String> wrong = new ArrayList<>();
        List<String> seen = new ArrayList<>();
        lane(helper, Blocks.STONE, Blocks.AIR);
        ServerPlayer bare = wearing(helper, full(LEAD));
        double stone = pace(helper, bare, false);
        helper.assertTrue(Math.abs(stone - 0.2158) < 0.001, "the rig: a walk on stone makes " + stone + " blocks a tick");
        ServerPlayer finned = wearing(helper, full(LEAD), GearModule.FINS);
        long before = charge(finned);
        helper.assertTrue(Math.abs(pace(helper, finned, false) - stone) < 0.001, "Fins change nothing of a walk on stone");
        second(finned);
        helper.assertValueEqual(charge(finned), before, "FE after a walk on stone");
        lanes.forEach((name, blocks) -> {
            lane(helper, blocks.getFirst(), Blocks.AIR);
            lane(helper, blocks.getFirst(), blocks.getLast());
            for (ServerPlayer player : List.of(bare, finned)) {
                player.setHealth(20);
                player.setTicksFrozen(0);
                player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 6_000));
            }
            double slow = pace(helper, bare, false);
            double free = pace(helper, finned, false);
            seen.add(String.format(Locale.ROOT, "%s %.3f to %.3f", name, slow, free));
            if (slow > stone * 0.9) {
                wrong.add("the rig: " + name + " slows nobody: " + slow);
            }
            if (Math.abs(free - stone) > stone * 0.02) {
                wrong.add(name + ": " + free + " blocks a tick with Fins and not " + stone);
            }
            long had = charge(finned);
            second(finned);
            if (had - charge(finned) != fe(200)) {
                wrong.add(name + ": " + (had - charge(finned)) + " FE for a second and not " + fe(200));
            }
            lane(helper, Blocks.STONE, Blocks.AIR);
        });
        ActualGenerators.LOGGER.info("[fins] blocks a tick on stone {}, without and with Fins: {}", stone, seen);

        // Nothing of it without charge, switched off or without the leggings.
        for (Without what : Without.values()) {
            lane(helper, Blocks.SOUL_SAND, Blocks.AIR);
            ServerPlayer player = without(helper, what, GearModule.FINS, 1);
            double slow = pace(helper, player, false);
            if (slow > stone * 0.9) {
                wrong.add("soul sand without the " + what + ": " + slow + " blocks a tick");
            }
        }
        // What the wearer does to themselves still slows.
        lane(helper, Blocks.SOUL_SAND, Blocks.AIR);
        finned.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 600));
        double slowed = pace(helper, finned, false);
        if (Math.abs(slowed - stone * 0.85) > stone * 0.03) {
            wrong.add("with Slowness " + slowed + " blocks a tick and not " + stone * 0.85);
        }
        lane(helper, Blocks.POLISHED_ANDESITE, Blocks.AIR);
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + wrong);
        helper.succeed();
    }

    /**
     * The pace alone is not enough: with a pace kept up by lava that lets go slowly, whoever let go of the key slid on for
     * two blocks from a walk and for fifteen from a sprint with a full Servo, and stood still for a second before they got going.
     */
    @GameTest(template = RING, timeoutTicks = 200, batch = "fins")
    public static void withFinsLavaIsEnteredAndLeftAsStoneIs(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        List<String> seen = new ArrayList<>();
        for (boolean sprints : new boolean[] {false, true}) {
            ServerPlayer player = sprints ? wearing(helper, full(LEAD), GearModule.FINS, GearModule.SERVO) : wearing(helper, full(LEAD), GearModule.FINS);
            second(player);
            double[][] ways = new double[2][];
            for (Block through : List.of(Blocks.AIR, Blocks.LAVA)) {
                lane(helper, Blocks.STONE, Blocks.AIR);
                lane(helper, Blocks.STONE, through);
                player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 6_000));
                player.setPos(helper.absoluteVec(new Vec3(LANE.getX() + 0.5, 2, LANE.getZ() + 0.5)));
                player.setDeltaMovement(Vec3.ZERO);
                player.setYRot(-90);
                player.setXRot(0);
                double from = player.getX();
                for (int tick = 0; tick < 10; tick++) {
                    step(player, sprints);
                }
                double started = player.getX() - from;
                double last = 0;
                for (int tick = 0; tick < 20; tick++) {
                    last = player.getX();
                    step(player, sprints);
                }
                last = player.getX() - last;
                double letGo = player.getX();
                for (int tick = 0; tick < 40; tick++) {
                    step(player, false, 0);
                }
                ways[through == Blocks.LAVA ? 1 : 0] = new double[] {started, player.getX() - letGo, last};
            }
            String how = sprints ? "a sprint with a full Servo" : "a walk";
            double pace = ways[0][2];
            helper.assertTrue(pace > (sprints ? 0.4 : 0.2), "the rig: " + how + " on stone makes " + pace + " blocks a tick");
            seen.add(String.format(Locale.ROOT, "%s: 10 ticks %.2f and %.2f, letting go %.2f and %.2f", how, ways[0][0], ways[1][0], ways[0][1], ways[1][1]));
            // A step more or less: the push for the tick in which the key is let go was already given.
            if (Math.abs(ways[1][0] - ways[0][0]) > pace) {
                wrong.add(how + " gets " + ways[1][0] + " blocks far in its first 10 ticks in lava and not " + ways[0][0]);
            }
            if (Math.abs(ways[1][1] - ways[0][1]) > pace * 1.1) {
                wrong.add(how + " slides on for " + ways[1][1] + " blocks in lava and not " + ways[0][1]);
            }
        }
        lane(helper, Blocks.POLISHED_ANDESITE, Blocks.AIR);
        ActualGenerators.LOGGER.info("[fins] on stone and in lava, {}", seen);
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + wrong);
        helper.succeed();
    }

    /** "You swim much faster": two and a half times the game's own stroke. */
    @GameTest(template = RING, timeoutTicks = 200, batch = "fins")
    public static void finsSwimMuchFaster(GameTestHelper helper) {
        box(helper, LANE.offset(0, 1, -1), LANE.offset(29, 4, 1), Blocks.WATER);
        double[] paces = new double[2];
        ServerPlayer finned = wearing(helper, full(LEAD), GearModule.FINS);
        ServerPlayer bare = wearing(helper, full(LEAD));
        for (ServerPlayer player : List.of(bare, finned)) {
            paces[player == finned ? 1 : 0] = pace(helper, player, true);
            helper.assertTrue(player.isSwimming(), "the rig: it swims");
        }
        ActualGenerators.LOGGER.info("[fins] swimming: {} blocks a second, with Fins {}", paces[0] * 20, paces[1] * 20);
        helper.assertTrue(paces[1] > 2.3 * paces[0] && paces[1] < 3 * paces[0], "a stroke with Fins makes " + paces[1] + " blocks a tick, one without " + paces[0]);
        long before = charge(finned);
        second(finned);
        helper.assertValueEqual(before - charge(finned), fe(200), "FE for a second of swimming");
        // Out of the water there is no stroke left to be faster.
        lane(helper, Blocks.POLISHED_ANDESITE, Blocks.AIR);
        box(helper, LANE.offset(0, 1, -1), LANE.offset(29, 4, 1), Blocks.AIR);
        finned.setSprinting(false);
        finned.doTick();
        finned.doTick();
        helper.assertValueEqual(value(finned, NeoForgeMod.SWIM_SPEED), 1.0, "the speed of a stroke on land");
        helper.succeed();
    }

    /** The same number on the ground, in the air, under water and swimming, which without is a fifth and a fifth of that. */
    @GameTest(template = ARENA, batch = "fins")
    public static void withFinsAPickaxeIsAsFastEverywhere(GameTestHelper helper) {
        box(helper, new BlockPos(5, 2, 5), new BlockPos(7, 5, 7), Blocks.WATER);
        Map<GearModule, List<Double>> speeds = new LinkedHashMap<>();
        for (GearModule module : new GearModule[] {GearModule.SERVO, GearModule.FINS}) {
            ServerPlayer player = wearing(helper, full(LEAD), module);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
            List<Double> of = new ArrayList<>();
            for (boolean water : new boolean[] {false, true}) {
                stand(helper, player, water ? new Vec3(6.5, 2, 6.5) : new Vec3(1.5, 2, 1.5), new BlockPos(3, 2, 3));
                player.doTick();
                helper.assertValueEqual(player.isEyeInFluid(FluidTags.WATER), water, "the rig: its eyes are under water");
                for (boolean ground : new boolean[] {true, false}) {
                    player.setOnGround(ground);
                    of.add(Math.round(player.getDigSpeed(Blocks.STONE.defaultBlockState(), helper.absolutePos(new BlockPos(3, 2, 3))) * 1_000) / 1_000.0);
                }
            }
            speeds.put(module, of);
        }
        // A diamond pickaxe digs at 8.
        helper.assertValueEqual(speeds.get(GearModule.SERVO), List.of(8.0, 1.6, 1.6, 0.32), "without Fins: on the ground, in the air, under water, swimming");
        helper.assertValueEqual(speeds.get(GearModule.FINS), List.of(8.0, 8.0, 8.0, 8.0), "with Fins: on the ground, in the air, under water, swimming");

        ServerPlayer digs = wearing(helper, full(LEAD), GearModule.FINS);
        digs.setOnGround(true);
        long before = charge(digs);
        digs.getDigSpeed(Blocks.STONE.defaultBlockState(), null);
        second(digs);
        helper.assertValueEqual(charge(digs), before, "FE for digging on the ground");
        digs.setOnGround(false);
        digs.getDigSpeed(Blocks.STONE.defaultBlockState(), null);
        second(digs);
        helper.assertValueEqual(before - charge(digs), fe(200), "FE for a second of digging in the air");
        for (Without what : Without.values()) {
            ServerPlayer other = without(helper, what, GearModule.FINS, 1);
            other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
            other.setOnGround(false);
            helper.assertValueEqual(Math.round(other.getDigSpeed(Blocks.STONE.defaultBlockState(), null) * 100) / 100.0, 1.6, "in the air without the " + what);
        }
        helper.succeed();
    }

    // ---- the Heat Guard

    /** What the Heat Guard takes for so many half hearts. */
    private static long heat(float halfHearts) {
        return (long) Math.ceil(fe(500) * (double) halfHearts);
    }

    /**
     * Burns the player, and says how much of it came as far as the guard: another mod may make a fire worse or weaker before it.
     * With one that adds a fifth the test counted 4,801 FE for the 4,000 of four half hearts (2026-12-29).
     */
    private static float burns(ServerPlayer player, DamageSource fire, float amount) {
        float[] came = {amount};
        Consumer<LivingIncomingDamageEvent> looks = event -> {
            if (event.getEntity() == player) {
                came[0] = event.getAmount();
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, LivingIncomingDamageEvent.class, looks);
        try {
            player.hurt(fire, amount);
        } finally {
            NeoForge.EVENT_BUS.unregister(looks);
        }
        return came[0];
    }

    /** Fire, lava and magma blocks cost charge and no hearts. */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void theHeatGuardPaysForFireLavaAndMagma(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, full(LEAD), GearModule.HEAT_GUARD);
        long before = charge(player);
        player.setRemainingFireTicks(200);
        float lava = burns(player, player.damageSources().lava(), 4);
        helper.assertValueEqual(player.getHealth(), 20.0F, "health after lava");
        helper.assertValueEqual(before - charge(player), heat(lava), "FE for lava that comes to " + lava + " half hearts");
        helper.assertTrue(!player.isOnFire(), "it burns no more");
        // Lava asks every tick, and the game itself takes one hit of it every half second.
        burns(player, player.damageSources().lava(), 4);
        burns(player, player.damageSources().hotFloor(), 1);
        helper.assertValueEqual(before - charge(player), heat(lava), "FE for the same lava in the same moment");
        float worse = burns(player, player.damageSources().lava(), 6);
        helper.assertTrue(worse > lava, "the rig: six are more than four, " + worse + " and " + lava);
        helper.assertValueEqual(before - charge(player), heat(lava) + heat(worse - lava), "FE for what a worse one is worse");
        List<DamageSource> fires = List.of(player.damageSources().inFire(), player.damageSources().onFire(), player.damageSources().hotFloor());
        for (DamageSource fire : fires) {
            ServerPlayer other = wearing(helper, full(LEAD), GearModule.HEAT_GUARD);
            long had = charge(other);
            float came = burns(other, fire, 1);
            helper.assertValueEqual(other.getHealth(), 20.0F, "health after " + fire.getMsgId());
            helper.assertValueEqual(had - charge(other), heat(came), "FE for " + came + " half hearts of " + fire.getMsgId());
        }
        ServerPlayer hit = wearing(helper, full(LEAD), GearModule.HEAT_GUARD);
        hit.hurt(hit.damageSources().magic(), 4);
        helper.assertTrue(hit.getHealth() < 20, "what is no fire hurts as ever: " + hit.getHealth());
        for (Without what : Without.values()) {
            ServerPlayer other = without(helper, what, GearModule.HEAT_GUARD, heat(lava));
            other.hurt(other.damageSources().lava(), 4);
            helper.assertTrue(other.getHealth() < 20, "lava hurts without the " + what + ": " + other.getHealth());
        }

        // In real lava, tick by tick: no heart in two seconds, and as much as the game would have taken.
        box(helper, new BlockPos(1, 2, 1), new BlockPos(1, 3, 1), Blocks.LAVA);
        ServerPlayer bathes = wearing(helper, full(LEAD), GearModule.HEAT_GUARD);
        long full = charge(bathes);
        helper.startSequence()
                .thenExecuteFor(40, () -> {
                    stand(helper, bathes, new Vec3(1.5, 2, 1.5), new BlockPos(1, 2, 3));
                    bathes.doTick();
                })
                .thenExecute(() -> {
                    helper.assertValueEqual(bathes.getHealth(), 20.0F, "health after two seconds in lava");
                    long paid = full - charge(bathes);
                    helper.assertTrue(paid >= 4 * heat(lava) && paid <= 5 * heat(lava), "FE for two seconds in lava, " + lava + " half hearts every half second: " + paid);
                    box(helper, new BlockPos(1, 2, 1), new BlockPos(1, 3, 1), Blocks.AIR);
                })
                .thenSucceed();
    }

    /**
     * A small fire first and lava in the same half second: the lava costs what it is worse by, and the half second is still the
     * small fire's. Lava paid for in the first moment of it would else come free for a second.
     */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void aWorseFireDoesNotBeginTheHalfSecondAnew(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, full(LEAD), GearModule.HEAT_GUARD);
        long[] before = {charge(player)};
        long[] at = {helper.getTick()};
        float[] small = new float[1];
        helper.startSequence()
                .thenExecute(() -> {
                    at[0] = helper.getTick();
                    before[0] = charge(player);
                    small[0] = burns(player, player.damageSources().hotFloor(), 1);
                    helper.assertValueEqual(before[0] - charge(player), heat(small[0]), "FE for the small fire");
                })
                .thenExecuteAfter(5, () -> {
                    before[0] = charge(player);
                    float lava = burns(player, player.damageSources().lava(), 4);
                    helper.assertValueEqual(before[0] - charge(player), heat(lava - small[0]), "FE for what the lava is worse, " + (helper.getTick() - at[0]) + " ticks later");
                })
                .thenExecuteAfter(6, () -> {
                    helper.assertTrue(helper.getTick() - at[0] >= 10 && helper.getTick() - at[0] < 15, "the rig: ticks since the small fire, " + (helper.getTick() - at[0]));
                    before[0] = charge(player);
                    float lava = burns(player, player.damageSources().lava(), 4);
                    helper.assertValueEqual(before[0] - charge(player), heat(lava), "FE for lava in the next half second");
                    helper.assertValueEqual(player.getHealth(), 20.0F, "health after it all");
                })
                .thenSucceed();
    }

    // ---- the Spring

    /** Jumps where it stands, and how high it got; it lands again and falls as the server lets a player fall. */
    private static double jump(ServerPlayer player, boolean crouched) {
        double ground = player.getY();
        double top = ground;
        player.setHealth(20);
        player.invulnerableTime = 0;
        player.setShiftKeyDown(crouched);
        player.setDeltaMovement(0, -0.0784, 0);
        player.doTick();
        player.jumpFromGround();
        // The server hears of a jump with the packet that says the player is off the ground.
        player.setOnGround(false);
        for (int tick = 0; tick < 80; tick++) {
            Vec3 before = player.position();
            player.doTick();
            Vec3 way = player.position().subtract(before);
            player.doCheckFallDamage(way.x, way.y, way.z, player.onGround());
            top = Math.max(top, player.getY());
            if (tick > 2 && player.onGround()) {
                player.setShiftKeyDown(false);
                return top - ground;
            }
        }
        throw new GameTestAssertException("the rig: it never landed, " + player.position());
    }

    /** The jump is higher, set from 1 to 4 blocks. Each quarter over the block it is set to, as the game's own is. */
    @GameTest(template = ARENA, batch = "spring")
    public static void theSpringJumpsAsHighAsItIsSet(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, full(LEAD), GearModule.SPRING, GearModule.DAMPER);
        stand(helper, player, new Vec3(4.5, 2, 4.5), new BlockPos(4, 2, 8));
        player.doTick();
        player.inventoryMenu.broadcastChanges();
        ItemStack boots = player.getItemBySlot(EquipmentSlot.FEET);
        helper.assertValueEqual(ArcSuitItem.springHeight(boots), 20, "tenths of a block nobody has set");
        GearMenu menu = new GearMenu(1, player.getInventory(), bootsSlot(player));
        List<String> wrong = new ArrayList<>();
        for (int step = 0; step <= GearMenu.Slider.HEIGHT.steps(); step++) {
            helper.assertTrue(menu.clickMenuButton(player, GearMenu.Slider.HEIGHT.button(step)), "the slider takes step " + step);
            double set = 1 + step / 2.0;
            helper.assertValueEqual(ArcSuitItem.springHeight(boots) / 10.0, set, "blocks at step " + step);
            helper.assertValueEqual(boots.has(ModDataComponents.SPRING_HEIGHT.get()), set != 2, "whether the boots say so at " + set);
            long before = charge(player);
            double high = jump(player, false);
            long paid = before - charge(player);
            if (Math.abs(high - set - 0.25) > 0.02) {
                wrong.add("set to " + set + " it rises " + high);
            }
            if (paid != fe(Math.round(100 * (set - 1)))) {
                wrong.add("set to " + set + " a jump costs " + paid + " FE, the Damper's part included");
            }
            if (player.getHealth() < 20) {
                wrong.add("set to " + set + " a jump hurts on the way down: " + player.getHealth());
            }
        }
        helper.assertTrue(!menu.clickMenuButton(player, GearMenu.Slider.HEIGHT.button(GearMenu.Slider.HEIGHT.steps() + 1)), "there is no step past the top");
        helper.assertValueEqual(ArcSuitItem.springHeight(boots), 40, "tenths of a block at the top");
        long before = charge(player);
        double crouched = jump(player, true);
        if (Math.abs(crouched - 1.25) > 0.02 || charge(player) != before) {
            wrong.add("crouched it rises " + crouched + " for " + (before - charge(player)) + " FE");
        }
        for (Without what : Without.values()) {
            ServerPlayer other = without(helper, what, GearModule.SPRING, fe(100));
            stand(helper, other, new Vec3(4.5, 2, 4.5), new BlockPos(4, 2, 8));
            other.doTick();
            long had = charge(other);
            double high = jump(other, false);
            if (Math.abs(high - 1.25) > 0.02 || charge(other) != had) {
                wrong.add("without the " + what + " it rises " + high + " for " + (had - charge(other)) + " FE");
            }
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + wrong);

        // Down a cliff only the jump itself is taken off the fall, and once.
        ServerPlayer faller = wearing(helper, full(LEAD), GearModule.SPRING);
        ArcSuitItem.setSpringHeight(faller.getItemBySlot(EquipmentSlot.FEET), 40);
        ServerPlayer plain = wearing(helper, full(LEAD));
        faller.jumpFromGround();
        faller.causeFallDamage(14.25F, 1, faller.damageSources().fall());
        plain.causeFallDamage(11.25F, 1, plain.damageSources().fall());
        helper.assertTrue(plain.getHealth() < 20, "the rig: a fall of eleven blocks hurts");
        helper.assertValueEqual(faller.getHealth(), plain.getHealth(), "health after a leap of four blocks and ten down");
        faller.setHealth(20);
        faller.invulnerableTime = 0;
        faller.causeFallDamage(11.25F, 1, faller.damageSources().fall());
        helper.assertValueEqual(faller.getHealth(), plain.getHealth(), "health after the next fall, without a jump");
        helper.succeed();
    }

    /** Where less pulls down the game's own jump is higher, and the Spring's is so by the blocks it is set to and hurts nobody who jumps up and down. */
    @GameTest(template = ARENA, batch = "spring")
    public static void theSpringAddsItsBlocksUnderAnyGravity(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (double gravity : new double[]{0.04, 0.06, 0.12}) {
            ServerPlayer plain = wearing(helper, full(LEAD));
            ServerPlayer player = wearing(helper, full(LEAD), GearModule.SPRING);
            ArcSuitItem.setSpringHeight(player.getItemBySlot(EquipmentSlot.FEET), 40);
            double[] high = new double[2];
            for (ServerPlayer one : List.of(plain, player)) {
                one.getAttribute(Attributes.GRAVITY).setBaseValue(gravity);
                stand(helper, one, new Vec3(4.5, 2, 4.5), new BlockPos(4, 2, 8));
                one.doTick();
                high[one == plain ? 0 : 1] = jump(one, false);
            }
            if (Math.abs(high[1] - high[0] - 3) > 0.05) {
                wrong.add("under " + gravity + " it rises " + high[1] + " where the game's own jump rises " + high[0]);
            }
            if (player.getHealth() < 20) {
                wrong.add("under " + gravity + " the landing hurts: " + player.getHealth());
            }
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + wrong);
        helper.succeed();
    }

    /** The slot of the boots that are worn. */
    private static int bootsSlot(Player player) {
        return player.getInventory().items.size() + EquipmentSlot.FEET.getIndex();
    }

    // ---- the Soft Soles

    /** Sculk sensors and the Warden do not hear the wearer's steps. What else the wearer does is heard. */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "soft_soles")
    public static void softSolesAreNotHeard(GameTestHelper helper) {
        BlockPos ear = new BlockPos(5, 2, 7);
        ServerPlayer loud = wearing(helper, full(LEAD));
        ServerPlayer soft = wearing(helper, full(LEAD), GearModule.SOFT_SOLES);
        List<ServerPlayer> idle = Arrays.stream(Without.values()).map(what -> without(helper, what, GearModule.SOFT_SOLES, fe(20))).toList();
        helper.setBlock(ear, Blocks.SCULK_SENSOR);
        long before = charge(soft);
        for (Holder<GameEvent> step : List.of(GameEvent.STEP, GameEvent.HIT_GROUND, GameEvent.SWIM, GameEvent.SPLASH)) {
            soft.level().gameEvent(soft, step, helper.absolutePos(ear.north(2)));
        }
        helper.assertValueEqual(before - charge(soft), fe(80), "FE for a step, a landing, a stroke and a splash");
        // Whoever crouches is not heard anyway.
        soft.setShiftKeyDown(true);
        soft.level().gameEvent(soft, GameEvent.STEP, helper.absolutePos(ear.north(2)));
        soft.setShiftKeyDown(false);
        helper.assertValueEqual(before - charge(soft), fe(80), "FE after a crouched step");
        long walked = charge(soft);
        // Kept from tick to tick: a sensor set where one stood goes quiet when that one's time is over.
        Set<ServerPlayer> heard = new HashSet<>();
        var sequence = helper.startSequence()
                .thenExecuteFor(25, () -> walkPast(helper, soft, heard))
                .thenExecuteAfter(1, () -> {
                    helper.assertTrue(!heard.contains(soft), "nobody hears Soft Soles");
                    helper.assertTrue(charge(soft) < walked, "the steps past the sensor are paid for");
                    soft.level().gameEvent(soft, GameEvent.BLOCK_PLACE, helper.absolutePos(ear.north(2)));
                })
                .thenExecuteAfter(5, () -> {
                    helper.assertTrue(!isDeaf(helper, ear), "what they build is heard");
                    helper.setBlock(ear, Blocks.AIR);
                });
        List<ServerPlayer> others = new ArrayList<>(List.of(loud));
        others.addAll(idle);
        for (ServerPlayer player : others) {
            String who = player == loud ? "without the module" : "without the " + Without.values()[idle.indexOf(player)];
            sequence = sequence.thenExecuteAfter(1, () -> helper.setBlock(ear, Blocks.SCULK_SENSOR))
                    .thenExecuteFor(25, () -> walkPast(helper, player, heard))
                    .thenExecuteAfter(1, () -> {
                        helper.assertTrue(heard.contains(player), "steps are heard " + who);
                        helper.setBlock(ear, Blocks.AIR);
                    });
        }
        sequence.thenSucceed();
    }

    /** Whoever crouches steps and swims unheard, but the game lets a splash be heard: not that of Soft Soles, which are paid for that and for nothing else. */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "soft_soles_crouched")
    public static void aCrouchedSplashInSoftSolesIsNotHeard(GameTestHelper helper) {
        BlockPos ear = new BlockPos(5, 2, 7);
        ServerPlayer soft = wearing(helper, full(LEAD), GearModule.SOFT_SOLES);
        ServerPlayer loud = wearing(helper, full(LEAD));
        List<String> wrong = new ArrayList<>();
        var sequence = helper.startSequence();
        for (ServerPlayer player : List.of(soft, loud)) {
            for (Holder<GameEvent> what : List.of(GameEvent.STEP, GameEvent.HIT_GROUND, GameEvent.SWIM, GameEvent.SPLASH)) {
                String told = " " + what.getRegisteredName() + " of a crouched player " + (player == soft ? "in" : "without") + " Soft Soles";
                boolean splash = what == GameEvent.SPLASH;
                sequence = sequence.thenExecuteAfter(1, () -> helper.setBlock(ear, Blocks.SCULK_SENSOR))
                        .thenExecuteAfter(1, () -> {
                            long before = charge(player);
                            player.setShiftKeyDown(true);
                            player.level().gameEvent(player, what, helper.absolutePos(ear.north(2)));
                            player.setShiftKeyDown(false);
                            long paid = before - charge(player);
                            if (paid != (splash && player == soft ? fe(20) : 0)) {
                                wrong.add(paid + " FE are paid for the" + told);
                            }
                        })
                        .thenExecuteAfter(5, () -> {
                            if (isDeaf(helper, ear) == (splash && player == loud)) {
                                wrong.add("the" + told + (splash && player == loud ? " is not heard" : " is heard"));
                            }
                            helper.setBlock(ear, Blocks.AIR);
                        });
            }
        }
        sequence.thenExecute(() -> helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong))).thenSucceed();
    }

    private static boolean isDeaf(GameTestHelper helper, BlockPos ear) {
        return helper.getBlockState(ear).getValue(SculkSensorBlock.PHASE) == SculkSensorPhase.INACTIVE;
    }

    /** A tick of a walk beside the sensor at 5, 2, 7. */
    private static void walkPast(GameTestHelper helper, ServerPlayer player, Set<ServerPlayer> heard) {
        if (player.distanceToSqr(helper.absoluteVec(new Vec3(4.5, 2, 5.5))) > 9) {
            player.setPos(helper.absoluteVec(new Vec3(3.5, 2, 5.5)));
            player.setYRot(-90);
        }
        step(player, false);
        if (!isDeaf(helper, new BlockPos(5, 2, 7))) {
            heard.add(player);
        }
    }

    // ---- what it costs the server

    /** Every module of the suit has a place of its own in its piece, and goes into no other: the window has a row for each. */
    @GameTest(template = RING)
    public static void everySuitModuleGoesIntoItsOwnPlace(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int asked = 0;
        for (ItemStack piece : List.of(ModItems.ARC_HELMET.toStack(), ModItems.ARC_CHESTPLATE.toStack(), ModItems.ARC_LEGGINGS.toStack(), ModItems.ARC_BOOTS.toStack())) {
            for (GearModule module : GearModule.forTheSuit()) {
                int goes = 0;
                for (int slot = 1; slot <= GearModule.values().length; slot++) {
                    goes += GearModules.whyNotInto(piece, module, slot) == null ? 1 : 0;
                    asked++;
                }
                if (goes != (piece.getItem() instanceof Gear kind && kind.modules().contains(module) ? 1 : 0)) {
                    wrong.add(module + " goes into " + goes + " places of " + piece);
                }
            }
        }
        helper.assertTrue(asked > 100 && wrong.isEmpty(), "of " + asked + " places asked: " + wrong);
        helper.succeed();
    }

    /** Everything in, everything on, in the middle of a walk: what a tick of its wearer costs over one in plain armour. */
    @GameTest(template = RING, timeoutTicks = 200, batch = "perf_suit")
    public static void aWearerOfEverythingCostsMicroseconds(GameTestHelper helper) {
        lane(helper, Blocks.SOUL_SAND, Blocks.AIR);
        ServerPlayer all = wearing(helper, full(DARMSTADTIUM), GearModule.forTheSuit());
        ServerPlayer none = wearing(helper, full(DARMSTADTIUM));
        double[] best = {Double.MAX_VALUE, Double.MAX_VALUE};
        double pass = Double.MAX_VALUE;
        for (int round = 0; round < 30; round++) {
            for (ServerPlayer player : List.of(none, all)) {
                player.setPos(helper.absoluteVec(new Vec3(LANE.getX() + 0.5, 2, LANE.getZ() + 0.5)));
                long start = System.nanoTime();
                for (int tick = 0; tick < 30; tick++) {
                    step(player, false);
                }
                int which = player == all ? 1 : 0;
                best[which] = Math.min(best[which], (System.nanoTime() - start) / 30.0 / 1e3);
            }
            long start = System.nanoTime();
            for (int time = 0; time < 20; time++) {
                second(all);
            }
            pass = Math.min(pass, (System.nanoTime() - start) / 20.0 / 1e3);
        }
        lane(helper, Blocks.POLISHED_ANDESITE, Blocks.AIR);
        ActualGenerators.LOGGER.info("[perf] a tick of a walk in the Arc Suit takes {} us, with all {} modules on {} us; their pass once a second {} us",
                String.format(Locale.ROOT, "%.1f", best[0]), GearModule.forTheSuit().length, String.format(Locale.ROOT, "%.1f", best[1]), String.format(Locale.ROOT, "%.1f", pass));
        helper.assertTrue(best[1] - best[0] < 200, "the modules add " + (best[1] - best[0]) + " us to a tick");
        helper.succeed();
    }
}
