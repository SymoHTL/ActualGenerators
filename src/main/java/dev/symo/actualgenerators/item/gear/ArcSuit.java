package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.CarriedClock;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingBreatheEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;

import java.util.List;
import java.util.Map;

/**
 * The Arc Suit on its wearer. The four pieces are leather on their own; what the crystal in the
 * chestplate adds is put on the player as attribute modifiers, worked out again when a piece or
 * the crystal changes and never otherwise.
 *
 * <p>Armour stops counting where the game caps it, and fire, falls, magic and most of an explosion pass it by. So the suit
 * takes a share off whatever gets past it as well ({@link #onDamage}), of everything but the void and /kill.
 *
 * <p>A hit and a fall are paid for when they come, and what draws all the time once a second ({@link #pass}). Every tick only
 * one thing is asked here, of leggings with a speed of their own for a sprint: whether their wearer sprints ({@link #tick}). The
 * modules that do more than set a number have a class each beside this one, and {@link Fins} look every tick too.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public final class ArcSuit {
    static final int PASS_TICKS = 20;
    /** As long as the game shows night vision without the flicker of its last ten seconds, and the next pass on top. */
    private static final int SIGHT_TICKS = 300;
    /** What each piece has of the whole: the game's own shares of a full set of 20. */
    private static final Map<ArmorItem.Type, Integer> SHARE = Map.of(ArmorItem.Type.HELMET, 3, ArmorItem.Type.CHESTPLATE, 8,
            ArmorItem.Type.LEGGINGS, 6, ArmorItem.Type.BOOTS, 3);
    private static final double WHOLE = 20;
    /** Slower than this, squared and in blocks a tick, nobody is walking. */
    static final double STANDS = 1.0E-4;

    private static final List<GearModule> SUIT = List.of(GearModule.forTheSuit());
    private static final ResourceLocation MODIFIER = ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "arc_suit");

    private ArcSuit() {
    }

    /** The worn chestplate of the suit, or nothing. */
    static ItemStack chestOf(LivingEntity wearer) {
        ItemStack chest = wearer.getItemBySlot(EquipmentSlot.CHEST);
        return chest.getItem() instanceof ArcSuitItem ? chest : ItemStack.EMPTY;
    }

    /** The crystal every piece this player wears lives off, or -1. */
    public static int feeding(Player wearer) {
        return gradeOf(wearer, chestOf(wearer));
    }

    /** The crystal that counts, or -1: nothing in it, or nothing left. */
    private static int gradeOf(Player wearer, ItemStack chest) {
        return chest.isEmpty() || !GearPower.canPay(wearer, chest, 0) ? -1 : GearPower.grade(chest);
    }

    /** This module is worn, switched on and has something to run on. */
    public static boolean works(Player wearer, GearModule module) {
        return module.piece() != null && GearModules.isOn(wearer.getItemBySlot(module.piece().getSlot()), module) && gradeOf(wearer, chestOf(wearer)) >= 0;
    }

    /** Puts on the player what the suit gives now. Cheap when nothing changed: eleven numbers compared. */
    public static void refresh(ServerPlayer player) {
        int grade = gradeOf(player, chestOf(player));
        double armour = 0;
        int pieces = 0;
        if (grade >= 0) {
            for (ArmorItem.Type type : SHARE.keySet()) {
                if (player.getItemBySlot(type.getSlot()).getItem() instanceof ArcSuitItem piece) {
                    pieces++;
                    armour += Math.max(0, GearStats.armour(grade) * SHARE.get(type) / WHOLE - piece.getDefense());
                }
            }
        }
        double share = pieces / 4.0;
        set(player, Attributes.ARMOR, armour, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.ARMOR_TOUGHNESS, grade < 0 ? 0 : GearStats.toughness(grade) * share, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.KNOCKBACK_RESISTANCE, grade < 0 ? 0 : GearStats.standsFirm(grade) * share, AttributeModifier.Operation.ADD_VALUE);
        boolean steps = works(player, GearModule.SERVO) && GearModules.stepsUp(player.getItemBySlot(EquipmentSlot.LEGS));
        set(player, Attributes.STEP_HEIGHT, steps ? GearStats.servoStep() : 0, AttributeModifier.Operation.ADD_VALUE);
        hurry(player, grade);
        set(player, NeoForgeMod.CREATIVE_FLIGHT, works(player, GearModule.FLIGHT) ? 1 : 0, AttributeModifier.Operation.ADD_VALUE);
        LongReach.refresh(player);
        Fins.refresh(player);
        MobEffectInstance sight = player.getEffect(MobEffects.NIGHT_VISION);
        if (sight != null && isOurs(sight) && !works(player, GearModule.SIGHT)) {
            player.removeEffect(MobEffects.NIGHT_VISION);
        }
    }

    /** The Servo's speed, for a walk or for a sprint, whichever it is now. */
    private static void hurry(ServerPlayer player, int grade) {
        double faster = works(player, GearModule.SERVO) ? GearStats.servoSpeed(grade) * servoLevel(player, Gait.of(player)) / 100 : 0;
        set(player, Attributes.MOVEMENT_SPEED, faster, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    }

    /** How much of an attribute the suit gives this player now. */
    static double given(ServerPlayer player, Holder<Attribute> attribute) {
        AttributeInstance instance = player.getAttribute(attribute);
        AttributeModifier there = instance == null ? null : instance.getModifier(MODIFIER);
        return there == null ? 0 : there.amount();
    }

    static void set(ServerPlayer player, Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null || given(player, attribute) == amount) {
            return;
        }
        instance.removeModifier(MODIFIER);
        if (amount != 0) {
            instance.addTransientModifier(new AttributeModifier(MODIFIER, amount, operation));
        }
    }

    /** Sight's own: it shows no bubbles and never lasts longer than one is given. A potion's or a beacon's is left alone. */
    private static boolean isOurs(MobEffectInstance sight) {
        return sight.isAmbient() && !sight.isVisible() && !sight.showIcon() && !sight.isInfiniteDuration() && sight.getDuration() <= SIGHT_TICKS;
    }

    /** Every tick of whoever wears this chestplate. The game tells nobody that a player starts to sprint, so the Servo looks. */
    static void tick(ServerPlayer player, ItemStack chest) {
        if ((CarriedClock.now(player) + player.getId()) % PASS_TICKS == 0) {
            pass(player, chest);
        } else if (ArcSuitItem.hasTwoSpeeds(player.getItemBySlot(EquipmentSlot.LEGS))) {
            hurry(player, gradeOf(player, chest));
        }
    }

    /** Once a second: what works is paid for, and what ran out of charge stops. */
    public static void pass(ServerPlayer player, ItemStack chest) {
        if (player.isSpectator() || !player.isAlive()) {
            // The game goes on ticking what a spectator wears, and what the dead do until they are gone.
            return;
        }
        long due = 0;
        for (GearModule module : SUIT) {
            GearCost cost = module.draws();
            if (cost != null && works(player, module) && isBusy(player, module)) {
                due += Math.ceilDiv(GearPower.cost(chest, cost) * PASS_TICKS * (module == GearModule.SERVO ? servoLevel(player, Gait.of(player)) : 100), 100);
            }
        }
        if (due > 0) {
            GearPower.pay(player, chest, due);
        }
        if (works(player, GearModule.SIGHT)) {
            MobEffectInstance there = player.getEffect(MobEffects.NIGHT_VISION);
            if (there == null || isOurs(there)) {
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, SIGHT_TICKS, 0, true, false, false));
            }
        }
        Feeder.pass(player, chest);
        Purifier.pass(player, chest);
        Spring.pass(player);
        Undying.dropOldHearts(player);
        refresh(player);
    }

    /** How much of itself the Servo gives and costs, in per cent: it has a slider for each gait. */
    private static int servoLevel(Player wearer, Gait gait) {
        return ArcSuitItem.servoLevel(wearer.getItemBySlot(EquipmentSlot.LEGS), gait);
    }

    /**
     * What the field of view a player's speed makes is to be multiplied by, so that the Servo's part of that speed does not
     * show in it: 1 where it may, and where there is none. The game widens it by half of what the speed is over a walk's
     * ({@code AbstractClientPlayer.getFieldOfViewModifier}); a sprint's own part, a potion's and any other stay.
     */
    public static float steadiesTheView(Player wearer) {
        AttributeInstance speed = wearer.getAttribute(Attributes.MOVEMENT_SPEED);
        AttributeModifier servo = speed == null ? null : speed.getModifier(MODIFIER);
        double walk = wearer.getAbilities().getWalkingSpeed();
        if (servo == null || walk <= 0 || GearModules.widensTheView(wearer.getItemBySlot(EquipmentSlot.LEGS))) {
            return 1;
        }
        double times = 1;
        for (AttributeModifier modifier : speed.getModifiers()) {
            if (modifier.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_BASE) {
                times += modifier.amount();
            }
        }
        if (times <= 0) {
            return 1;
        }
        double without = speed.getValue() * Math.max(0, times - servo.amount()) / times;
        return (float) ((without / walk + 1) / (speed.getValue() / walk + 1));
    }

    /** What the modules that are switched on cost in a tick in which every one of them is at work, in millionths of the crystal. */
    public static double drawAtMost(Player wearer) {
        double share = 0;
        for (GearModule module : SUIT) {
            GearCost cost = module.draws();
            if (cost != null && works(wearer, module)) {
                share += cost.share() * (module == GearModule.SERVO ? Math.max(servoLevel(wearer, Gait.WALK), servoLevel(wearer, Gait.SPRINT)) : 100) / 100.0;
            }
        }
        return share;
    }

    /** Whether a module does something this second: only then does it draw. */
    private static boolean isBusy(ServerPlayer player, GearModule module) {
        return switch (module) {
            case SIGHT -> true;
            case BREATHER -> player.getEyeInFluidType().canDrownIn(player);
            // A passenger moves with what they ride, and the suit has no part in it.
            case SERVO -> player.getKnownMovement().horizontalDistanceSqr() > STANDS && !player.getAbilities().flying && !player.isPassenger();
            case FLIGHT -> player.getAbilities().flying && !player.isCreative() && !player.isPassenger();
            case FINS -> Fins.isBusy(player);
            default -> false;
        };
    }

    // ---- when something happens to the wearer

    @SubscribeEvent
    static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
                && (event.getFrom().getItem() instanceof ArcSuitItem || event.getTo().getItem() instanceof ArcSuitItem)) {
            refresh(player);
        }
    }

    /**
     * Whatever hurts its wearer, after armour, enchantments and effects: the suit takes its share off what is left, as far as
     * the charge pays for it. Paid for with it is what its armour took, its part of all the armour the player has on.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDamage(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack chest = chestOf(player);
        int grade = gradeOf(player, chest);
        if (grade < 0) {
            return;
        }
        Wearer.of(player).struckAt = CarriedClock.now(player);
        if (!Float.isFinite(event.getNewDamage())) {
            // Of endless damage there is no share to take off. Armour makes no number at all of it, which would leave the
            // wearer with a health that is none either: neither alive nor dead.
            event.setNewDamage(Float.MAX_VALUE);
            Undying.takes(player, event);
            return;
        }
        double armour = 0;
        double worn = 0;
        for (ArmorItem.Type type : SHARE.keySet()) {
            if (player.getItemBySlot(type.getSlot()).getItem() instanceof ArcSuitItem piece) {
                armour += Math.max(piece.getDefense(), GearStats.armour(grade) * SHARE.get(type) / WHOLE);
                worn += GearStats.shareOf(type);
            }
        }
        double byArmour = event.getContainer().getReduction(DamageContainer.Reduction.ARMOR)
                * Math.min(1, armour / Math.max(1, player.getAttributeValue(Attributes.ARMOR)));
        double off = event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) ? 0
                : Math.max(0, event.getNewDamage()) * GearStats.blocks(grade) * worn;
        long each = GearPower.cost(chest, GearCost.DAMAGE);
        if (each > 0 && !player.hasInfiniteMaterials()) {
            off = Math.clamp(GearPower.energy(chest) / (double) each - byArmour, 0, off);
        }
        float left = off > 0 ? (float) (event.getNewDamage() - off) : event.getNewDamage();
        // Worked out as the game does afterwards, or a rounding decides that it was a deadly one after all.
        boolean kills = player.getHealth() - (left - Math.min(player.getAbsorptionAmount(), left)) <= 0;
        if (kills && Undying.takes(player, event)) {
            return;
        }
        if (byArmour + off > 0) {
            GearPower.pay(player, chest, Math.round((byArmour + off) * each));
        }
        if (off > 0) {
            event.setNewDamage(left);
        }
    }

    /** The Damper takes the blocks of a fall that would hurt, as many as there is charge for. */
    @SubscribeEvent
    static void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !works(player, GearModule.DAMPER)) {
            return;
        }
        double safe = player.getAttributeValue(Attributes.SAFE_FALL_DISTANCE);
        int blocks = (int) Math.ceil(event.getDistance() - safe);
        if (blocks <= 0 || event.getDamageMultiplier() <= 0 || player.getAttributeValue(Attributes.FALL_DAMAGE_MULTIPLIER) <= 0
                || !player.serverLevel().getGameRules().getBoolean(GameRules.RULE_FALL_DAMAGE)) {
            return;
        }
        ItemStack chest = chestOf(player);
        long each = GearPower.cost(chest, GearCost.FALL);
        int taken = player.hasInfiniteMaterials() || each <= 0 ? blocks : (int) Math.min(blocks, GearPower.energy(chest) / each);
        if (taken > 0) {
            GearPower.pay(player, chest, taken * each);
            event.setDistance(taken == blocks ? (float) Math.min(event.getDistance(), safe) : event.getDistance() - taken);
        }
    }

    @SubscribeEvent
    static void onBreathe(LivingBreatheEvent event) {
        if (!event.canBreathe() && event.getEntity() instanceof Player player && works(player, GearModule.BREATHER)) {
            event.setCanBreathe(true);
        }
    }
}
