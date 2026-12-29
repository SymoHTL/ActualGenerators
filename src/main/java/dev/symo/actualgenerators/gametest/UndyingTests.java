package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.gear.ArcSuit;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.item.gear.GearModules;
import dev.symo.actualgenerators.item.gear.GearPower;
import dev.symo.actualgenerators.item.gear.UndyingRest;
import dev.symo.actualgenerators.menu.GearMenu;
import dev.symo.actualgenerators.registry.ModAttachments;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingUseTotemEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import static dev.symo.actualgenerators.gametest.ArcSuitTests.chest;
import static dev.symo.actualgenerators.gametest.ArcSuitTests.wearing;
import static dev.symo.actualgenerators.gametest.GearRigs.LEAD;
import static dev.symo.actualgenerators.gametest.GearRigs.crystal;
import static dev.symo.actualgenerators.gametest.GearRigs.full;
import static dev.symo.actualgenerators.gametest.SuitModuleTests.fe;

/**
 * The Undying Module. The suit protects its wearer and gives no extra hearts: a hit that would kill leaves its wearer
 * standing for a quarter of the crystal, once a minute.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class UndyingTests {
    private static final String EMPTY = "empty";
    private static final String TOLD = "message.actualgenerators.gear.undying";
    private static final long PRICE = 250_000;

    private UndyingTests() {
    }

    private static ServerPlayer wearer(GameTestHelper helper) {
        return wearing(helper, full(LEAD), GearModule.SHIELD);
    }

    private static long charge(ServerPlayer player) {
        return GearPower.energy(chest(player));
    }

    private static void refill(ServerPlayer player) {
        GearPower.slots(chest(player)).setStackInSlot(GearPower.SLOT_CRYSTAL, full(LEAD));
    }

    /** A blow of magic no armour helps against, whatever was a moment ago. It takes nearly all of the charge along, if there is any. */
    private static void blow(ServerPlayer player) {
        player.invulnerableTime = 0;
        player.hurt(player.damageSources().magic(), 1_000);
    }

    /** How long it rests for this player, as it is written down with them. */
    private static int rests(GameTestHelper helper, ServerPlayer player) {
        UndyingRest rest = player.getExistingDataOrNull(ModAttachments.UNDYING_REST);
        IntTag written = rest == null ? null : rest.serializeNBT(helper.getLevel().registryAccess());
        return written == null ? 0 : written.getAsInt();
    }

    private static void restsFor(GameTestHelper helper, ServerPlayer player, int ticks) {
        UndyingRest rest = new UndyingRest(player);
        rest.deserializeNBT(helper.getLevel().registryAccess(), IntTag.valueOf(ticks));
        player.setData(ModAttachments.UNDYING_REST, rest);
    }

    private static void standsAgain(GameTestHelper helper, ServerPlayer player, String after) {
        helper.assertTrue(!player.isDeadOrDying(), "it does not save its wearer from " + after);
        helper.assertValueEqual(player.getHealth(), 8.0F, "health after " + after);
    }

    /** Everything that hurts, so much of it that nobody lives, and endless amounts too. What goes past a Totem kills: the void and /kill. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void whateverWouldKillLeavesFourHearts(GameTestHelper helper) {
        List<Holder.Reference<DamageType>> types = helper.getLevel().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).holders()
                .filter(type -> Set.of("minecraft", ActualGenerators.MODID).contains(type.key().location().getNamespace())).toList();
        helper.assertTrue(types.size() > 40, "the rig: only " + types.size() + " kinds of damage");
        ServerPlayer player = wearer(helper);
        ItemStack crystal = full(LEAD);
        int kills = 0;
        for (Holder.Reference<DamageType> type : types) {
            for (float amount : new float[] {200, 1.0E9F, Float.MAX_VALUE, Float.POSITIVE_INFINITY}) {
                String what = amount + " of " + type.key().location();
                player.setHealth(20);
                player.invulnerableTime = 0;
                player.removeData(ModAttachments.UNDYING_REST);
                GearPower.slots(chest(player)).setStackInSlot(GearPower.SLOT_CRYSTAL, crystal.copy());
                DamageSource source = new DamageSource(type);
                player.hurt(source, amount);
                if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                    kills++;
                    helper.assertTrue(player.isDeadOrDying(), what + " kills whatever one wears");
                    player = wearer(helper);
                } else {
                    standsAgain(helper, player, what);
                    helper.assertTrue(charge(player) <= fe(1_000_000 - PRICE), "what " + what + " left in the crystal: " + charge(player));
                    helper.assertValueEqual(rests(helper, player), 1_200, "ticks it rests after " + what);
                }
            }
        }
        helper.assertValueEqual(kills, 8, "the rig: blows of the void and of /kill");
        helper.succeed();
    }

    /** What it costs, what it takes off its wearer besides, and what they read. */
    @GameTest(template = EMPTY)
    public static void beingSavedCostsAQuarterOfTheCrystal(GameTestHelper helper) {
        ServerPlayer player = wearer(helper);
        player.setRemainingFireTicks(200);
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 600));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 600));
        helper.assertTrue(CommonHooks.onLivingDeath(player, player.damageSources().starve()), "the death is prevented");
        helper.assertValueEqual(fe(1_000_000) - charge(player), fe(PRICE), "FE for a death that was prevented");
        helper.assertValueEqual(player.getHealth(), 8.0F, "health after it");
        helper.assertTrue(!player.isOnFire(), "it burns no more");
        helper.assertValueEqual(player.getActiveEffects().size(), 0, "effects left, of which a Totem leaves none");
        helper.assertValueEqual(LogicPadTests.heard(player), List.of(TOLD), "what its wearer is told");

        // The suit takes its share of the same blow for charge too, and leaves what saves its wearer from it.
        for (long more : new long[] {0, 1, fe(1_000)}) {
            ServerPlayer poor = wearing(helper, crystal(LEAD, fe(PRICE) + more), GearModule.SHIELD);
            blow(poor);
            standsAgain(helper, poor, "a blow with " + more + " FE more than its price in the crystal");
            helper.assertValueEqual(charge(poor), 0L, "FE left of its price and " + more);
        }
        helper.succeed();
    }

    /** Where it saves its wearer nobody dies: nothing is told of a death, which is heard and counted before anybody can refuse it. */
    @GameTest(template = EMPTY)
    public static void nobodyHearsOfADeathThatDidNotCome(GameTestHelper helper) {
        ServerPlayer player = wearer(helper);
        List<String> deaths = new ArrayList<>();
        Consumer<LivingDeathEvent> hears = event -> {
            if (event.getEntity() == player) {
                deaths.add(event.getSource().getMsgId());
            }
        };
        Consumer<LivingUseTotemEvent> refuses = event -> {
            if (event.getEntity() == player) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, hears);
        NeoForge.EVENT_BUS.addListener(refuses);
        try {
            for (float amount : new float[] {1_000, Float.POSITIVE_INFINITY}) {
                player.removeData(ModAttachments.UNDYING_REST);
                refill(player);
                player.invulnerableTime = 0;
                player.hurt(player.damageSources().magic(), amount);
                standsAgain(helper, player, "a blow of " + amount);
                helper.assertTrue(deaths.isEmpty(), "a blow of " + amount + " that did not kill was told as a death: " + deaths);
            }

            // A Totem that somebody forbids is left in the hand, and the module does it.
            player.removeData(ModAttachments.UNDYING_REST);
            refill(player);
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            blow(player);
            standsAgain(helper, player, "a blow with a Totem that is forbidden");
            helper.assertTrue(!player.getOffhandItem().isEmpty(), "the forbidden Totem is used up");
        } finally {
            NeoForge.EVENT_BUS.unregister(hears);
            NeoForge.EVENT_BUS.unregister(refuses);
        }
        helper.succeed();
    }

    /** The yellow hearts of a golden apple count: what they hold off does not use the module up. */
    @GameTest(template = EMPTY)
    public static void aBlowThatYellowHeartsHoldOffLeavesItReady(GameTestHelper helper) {
        ServerPlayer player = wearer(helper);
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 600, 4));
        helper.assertValueEqual(player.getAbsorptionAmount(), 20.0F, "the rig: yellow health");
        player.invulnerableTime = 0;
        player.hurt(player.damageSources().magic(), 38);
        float left = player.getHealth() + player.getAbsorptionAmount();
        helper.assertTrue(left > 0 && left < 20, "the rig: the blow is between the red hearts and all of them, " + left + " left of 40");
        helper.assertValueEqual(rests(helper, player), 0, "ticks it rests after a blow the yellow hearts held off");
        helper.succeed();
    }

    /** It does nothing switched off, without the chestplate or with less charge than it takes. */
    @GameTest(template = EMPTY)
    public static void withoutChargeSwitchOrChestplateOneDies(GameTestHelper helper) {
        for (SuitModuleTests.Without what : SuitModuleTests.Without.values()) {
            ServerPlayer player = SuitModuleTests.without(helper, what, GearModule.SHIELD, fe(PRICE));
            blow(player);
            helper.assertTrue(player.isDeadOrDying(), "one dies without the " + what + ", and is at " + player.getHealth() + " health");
            helper.assertTrue(!LogicPadTests.heard(player).contains(TOLD), "one is told of being saved without the " + what);
        }
        helper.succeed();
    }

    /** A Totem in a hand is used first, as the game does, and leaves the module ready; the one after that is the module's. */
    @GameTest(template = EMPTY)
    public static void aTotemInAHandGoesFirst(GameTestHelper helper) {
        for (InteractionHand hand : InteractionHand.values()) {
            ServerPlayer player = wearer(helper);
            player.setItemInHand(hand, new ItemStack(Items.TOTEM_OF_UNDYING));
            blow(player);
            helper.assertTrue(player.getItemInHand(hand).isEmpty(), "the Totem in the " + hand + " is used up");
            helper.assertValueEqual(player.getHealth(), 1.0F, "health a Totem in the " + hand + " leaves");
            helper.assertValueEqual(rests(helper, player), 0, "ticks the module rests after the Totem in the " + hand);
            blow(player);
            standsAgain(helper, player, "the blow after the Totem in the " + hand);
        }
        helper.succeed();
    }

    /**
     * Once a minute, and nothing makes the minute shorter: another chestplate, this one off and on again, leaving the world and
     * coming back, a death the module did not prevent.
     */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void nothingShortensItsRest(GameTestHelper helper) {
        ServerPlayer first = wearer(helper);
        blow(first);
        standsAgain(helper, first, "the first blow");
        refill(first);
        blow(first);
        helper.assertTrue(first.isDeadOrDying(), "the blow after it kills, whatever the charge");

        ServerPlayer changes = wearer(helper);
        blow(changes);
        ItemStack second = GearRigs.fitted(chest(changes).getItem().getDefaultInstance(), full(LEAD), GearRigs.module(GearModule.SHIELD));
        changes.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        changes.doTick();
        changes.setItemSlot(EquipmentSlot.CHEST, second);
        changes.doTick();
        blow(changes);
        helper.assertTrue(changes.isDeadOrDying(), "a second chestplate rests as well");

        ServerPlayer leaves = wearer(helper);
        blow(leaves);
        refill(leaves);
        CompoundTag saved = leaves.saveWithoutId(new CompoundTag());
        ServerPlayer back = LogicPadTests.testPlayer(helper);
        back.load(saved);
        for (int tick = 0; tick < 61; tick++) {
            back.tick();
        }
        helper.assertValueEqual(rests(helper, back), 1_200, "ticks it still rests for a player who comes back");
        blow(back);
        helper.assertTrue(back.isDeadOrDying(), "it rests on for a player who comes back");
        ServerPlayer respawned = LogicPadTests.testPlayer(helper);
        respawned.restoreFrom(back, false);
        helper.assertValueEqual(rests(helper, respawned), 1_200, "ticks it still rests after a death");

        // Over it is over, and is written down no more.
        ServerPlayer waits = wearer(helper);
        restsFor(helper, waits, 3);
        helper.startSequence()
                .thenExecuteAfter(1, () -> helper.assertTrue(rests(helper, waits) > 0, "it rests after one tick of three"))
                .thenExecuteAfter(3, () -> {
                    helper.assertValueEqual(rests(helper, waits), 0, "ticks it rests after more than three");
                    CompoundTag clean = waits.saveWithoutId(new CompoundTag());
                    helper.assertTrue(!clean.toString().contains("undying_rest"), "a rest that is over is saved with the player: " + clean.get("neoforge:attachments"));
                    blow(waits);
                    standsAgain(helper, waits, "a blow after its rest");
                })
                .thenSucceed();
    }

    /** The window of the chestplate says whether it would save its wearer now, for how long it still rests, or that there is too little charge. */
    @GameTest(template = EMPTY)
    public static void theWindowSaysWhetherItIsReady(GameTestHelper helper) {
        ServerPlayer player = wearer(helper);
        helper.assertValueEqual(row(player), "undying.ready []", "what the window says before anything happened");
        restsFor(helper, player, 1_200);
        helper.assertValueEqual(row(player), "undying.rests [60]", "what the window says after it saved its wearer");
        restsFor(helper, player, 21);
        helper.assertValueEqual(row(player), "undying.rests [2]", "what the window says when a second and a bit is left");
        player.removeData(ModAttachments.UNDYING_REST);
        GearPower.slots(chest(player)).setStackInSlot(GearPower.SLOT_CRYSTAL, crystal(LEAD, fe(PRICE) - 1));
        helper.assertValueEqual(row(player), "undying.low []", "what the window says with too little charge");
        GearModules.flip(chest(player), GearModule.SHIELD);
        helper.assertValueEqual(row(player), "module.shield.short []", "what the window says when it is switched off");
        helper.succeed();
    }

    private static String row(ServerPlayer player) {
        GearMenu.open(player, 38);
        GearMenu menu = (GearMenu) player.containerMenu;
        menu.broadcastChanges();
        List<String> found = new ArrayList<>();
        menu.lines().stream().map(line -> line.forms().getFirst().apply(Component.empty())).forEach(line -> {
            if (line.getContents() instanceof TranslatableContents says && (says.getKey().contains("gear.undying") || says.getKey().endsWith("module.shield.short"))) {
                found.add(says.getKey().replace("gui.actualgenerators.gear.", "") + " " + List.of(says.getArgs()));
            }
        });
        player.closeContainer();
        return String.join(", ", found);
    }

    /** Until 2026-12-29 the module gave yellow hearts. Whoever left the world with some has none of them left after a second, and all of an apple's. */
    @GameTest(template = EMPTY)
    public static void theYellowHeartsFromBeforeGo(GameTestHelper helper) {
        for (boolean ate : new boolean[] {false, true}) {
            ServerPlayer before = wearer(helper);
            if (ate) {
                before.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 2_400));
            }
            CompoundTag saved = before.saveWithoutId(new CompoundTag());
            saved.putFloat("AbsorptionAmount", ate ? 12 : 8);
            ServerPlayer player = LogicPadTests.testPlayer(helper);
            player.load(saved);
            helper.assertValueEqual(player.getAbsorptionAmount(), ate ? 12.0F : 8.0F, "the rig: yellow half hearts out of the save");
            ArcSuit.pass(player, chest(player));
            helper.assertValueEqual(player.getAbsorptionAmount(), ate ? 4.0F : 0.0F, "yellow half hearts a second later, with an apple's " + ate);
        }
        helper.succeed();
    }
}
