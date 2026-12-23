package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.ActualGenerators;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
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
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingBreatheEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;

import java.util.Map;

/**
 * The Arc Suit on its wearer. The four pieces are leather on their own; what the crystal in the
 * chestplate adds is put on the player as attribute modifiers, worked out again when a piece or
 * the crystal changes and never otherwise.
 *
 * <p>Nothing here runs every tick: a hit and a fall are paid for when they come, and the modules
 * once a second ({@link #pass}).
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
    /** With the player's own 0.6 it is a whole block and what lies on it. */
    private static final double STEP = 0.5;
    /** Slower than this, squared and in blocks a tick, nobody is walking. */
    private static final double STANDS = 1.0E-4;

    private static final ResourceLocation MODIFIER = ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "arc_suit");

    private ArcSuit() {
    }

    /** The worn chestplate of the suit, or nothing. */
    private static ItemStack chestOf(LivingEntity wearer) {
        ItemStack chest = wearer.getItemBySlot(EquipmentSlot.CHEST);
        return chest.getItem() instanceof ArcSuitItem ? chest : ItemStack.EMPTY;
    }

    /** The crystal that counts, or -1: nothing in it, or nothing left. */
    private static int gradeOf(Player wearer, ItemStack chest) {
        return chest.isEmpty() || !GearPower.canPay(wearer, chest, 0) ? -1 : GearPower.grade(chest);
    }

    /** This module is worn, switched on and has something to run on. */
    public static boolean works(Player wearer, GearModule module) {
        return ArcSuitItem.isOn(wearer.getItemBySlot(module.piece().getSlot()), module) && gradeOf(wearer, chestOf(wearer)) >= 0;
    }

    /** Puts on the player what the suit gives now. Cheap when nothing changed: seven numbers compared. */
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
        boolean servo = works(player, GearModule.SERVO);
        set(player, Attributes.STEP_HEIGHT, servo ? STEP : 0, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.MOVEMENT_SPEED, servo ? GearStats.servoSpeed() : 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(player, NeoForgeMod.CREATIVE_FLIGHT, works(player, GearModule.FLIGHT) ? 1 : 0, AttributeModifier.Operation.ADD_VALUE);
        MobEffectInstance sight = player.getEffect(MobEffects.NIGHT_VISION);
        if (sight != null && isOurs(sight) && !works(player, GearModule.SIGHT)) {
            player.removeEffect(MobEffects.NIGHT_VISION);
        }
    }

    private static void set(ServerPlayer player, Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        AttributeModifier there = instance.getModifier(MODIFIER);
        if ((there == null ? 0 : there.amount()) == amount) {
            return;
        }
        instance.removeModifier(MODIFIER);
        if (amount != 0) {
            instance.addTransientModifier(new AttributeModifier(MODIFIER, amount, operation));
        }
    }

    /** Sight's own: it shows no bubbles and never lasts longer than one is given. A potion's or a beacon's is left alone. */
    private static boolean isOurs(MobEffectInstance sight) {
        return sight.isAmbient() && !sight.isVisible() && !sight.showIcon() && sight.getDuration() <= SIGHT_TICKS;
    }

    /** Once a second: what works is paid for, and what ran out of charge stops. */
    static void pass(ServerPlayer player, ItemStack chest) {
        long due = 0;
        for (GearModule module : GearModule.values()) {
            if (works(player, module) && isBusy(player, module)) {
                due += (long) GearStats.moduleEnergy(module) * PASS_TICKS;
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
        refresh(player);
    }

    /** Whether a module does something this second: only then does it draw. */
    private static boolean isBusy(ServerPlayer player, GearModule module) {
        return switch (module) {
            case SIGHT -> true;
            case BREATHER -> player.getEyeInFluidType().canDrownIn(player);
            case SERVO -> player.getKnownMovement().horizontalDistanceSqr() > STANDS && !player.getAbilities().flying;
            case FLIGHT -> player.getAbilities().flying && !player.isCreative() && !player.isSpectator();
            case DAMPER -> false;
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

    /** A hit is paid for by what the suit took off it: its share of all the armour the player has on. */
    @SubscribeEvent
    static void onHurt(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack chest = chestOf(player);
        int grade = gradeOf(player, chest);
        float taken = event.getReduction(DamageContainer.Reduction.ARMOR);
        if (grade < 0 || taken <= 0) {
            return;
        }
        double armour = 0;
        for (ArmorItem.Type type : SHARE.keySet()) {
            if (player.getItemBySlot(type.getSlot()).getItem() instanceof ArcSuitItem piece) {
                armour += Math.max(piece.getDefense(), GearStats.armour(grade) * SHARE.get(type) / WHOLE);
            }
        }
        double share = Math.min(1, armour / Math.max(1, player.getAttributeValue(Attributes.ARMOR)));
        GearPower.pay(player, chest, Math.round(taken * share * GearStats.energyPerDamage()));
    }

    /** The Damper takes the blocks of a fall that would hurt, as many as there is charge for. */
    @SubscribeEvent
    static void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !works(player, GearModule.DAMPER)) {
            return;
        }
        double safe = player.getAttributeValue(Attributes.SAFE_FALL_DISTANCE);
        int blocks = (int) Math.ceil(event.getDistance() - safe);
        if (blocks <= 0 || event.getDamageMultiplier() <= 0) {
            return;
        }
        ItemStack chest = chestOf(player);
        int each = GearStats.damperEnergy();
        int taken = player.hasInfiniteMaterials() || each <= 0 ? blocks : (int) Math.min(blocks, GearPower.energy(chest) / each);
        if (taken > 0) {
            GearPower.pay(player, chest, (long) taken * each);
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
