package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * One piece of the Arc Suit. By itself it is leather; the Flux Crystal in the worn chestplate makes
 * all four pieces what they are ({@link ArcSuit}). Each piece takes modules of its own.
 */
public class ArcSuitItem extends ArmorItem implements Gear {
    private final GearModule.Host host;

    public ArcSuitItem(Holder<ArmorMaterial> material, Type type, Properties properties) {
        super(material, type, properties.stacksTo(1));
        this.host = GearModule.Host.of(type);
    }

    @Override
    public boolean takesCrystal() {
        return getType() == Type.CHESTPLATE;
    }

    @Override
    public GearModule.Host host() {
        return host;
    }

    /** How much of its speed the Servo in these leggings uses, in per cent. Leggings that say nothing of a sprint sprint as they walk. */
    public static int servoLevel(ItemStack piece, Gait gait) {
        int walk = Math.clamp(piece.getOrDefault(ModDataComponents.SERVO_LEVEL.get(), 100), 0, 100);
        return gait == Gait.WALK ? walk : Math.clamp(piece.getOrDefault(ModDataComponents.SERVO_SPRINT.get(), walk), 0, 100);
    }

    /** Sets the one and leaves the other where it is. */
    public static void setServoLevel(ItemStack piece, Gait gait, int percent) {
        int to = Math.clamp(percent, 0, 100);
        int walk = gait == Gait.WALK ? to : servoLevel(piece, Gait.WALK);
        int sprint = gait == Gait.SPRINT ? to : servoLevel(piece, Gait.SPRINT);
        set(piece, ModDataComponents.SERVO_LEVEL.get(), walk, 100);
        set(piece, ModDataComponents.SERVO_SPRINT.get(), sprint, walk);
    }

    /** What goes without saying is not written down, so two leggings that are set alike are alike. */
    private static void set(ItemStack piece, DataComponentType<Integer> kind, int value, int unsaid) {
        if (value == unsaid) {
            piece.remove(kind);
        } else {
            piece.set(kind, value);
        }
    }

    /** Whether the Servo in these is set to another speed for a sprint than for a walk. */
    static boolean hasTwoSpeeds(ItemStack piece) {
        return piece.has(ModDataComponents.SERVO_SPRINT.get());
    }

    /** How high the Spring in these boots jumps, in tenths of a block one can jump on to: from one block, the game's own jump, to the most there is. */
    public static int springHeight(ItemStack boots) {
        return Math.clamp(boots.getOrDefault(ModDataComponents.SPRING_HEIGHT.get(), Spring.UNSAID), Spring.OWN, GearStats.springBlocks() * 10);
    }

    public static void setSpringHeight(ItemStack boots, int tenths) {
        set(boots, ModDataComponents.SPRING_HEIGHT.get(), Math.clamp(tenths, Spring.OWN, GearStats.springBlocks() * 10), Spring.UNSAID);
    }

    // ---- its window

    /** Used crouched at nothing it opens its window; any other use puts it on. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ArcToolItem.opensWindow(level, player, hand)
                ? InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide)
                : super.use(level, player, hand);
    }

    /** A crystal or a module on the cursor goes in, and what was there comes out. */
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack stack, ItemStack other, Slot slot, ClickAction action, Player player, SlotAccess access) {
        return GearPower.clickedWith(stack, other, slot, action, player, access);
    }

    // ---- what it lives off

    /** The chestplate keeps the suit going, from the one that is worn. */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (takesCrystal() && entity instanceof ServerPlayer player && player.getItemBySlot(EquipmentSlot.CHEST) == stack) {
            ArcSuit.tick(player, stack);
        }
    }

    // ---- enchanting

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return true;
    }

    @Override
    public int getEnchantmentValue(ItemStack stack) {
        return GearStats.enchantability();
    }

    @Override
    public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
        return super.supportsEnchantment(stack, enchantment) && !ArcToolItem.isForWhatWearsOut(enchantment);
    }

    // ---- how it looks

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return !GearPower.crystal(stack).isEmpty();
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return GearPower.barWidth(stack);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return GearPower.BAR_COLOUR;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !oldStack.is(newStack.getItem());
    }

    /** Worn, every piece shines in the colour of the crystal in the chestplate, and is dark without one. The boxes: {@link SuitShape}. */
    @Override
    public ResourceLocation getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, ArmorMaterial.Layer layer, boolean innerModel) {
        return SuitShape.texture(SuitLook.of(stack), wornCrystal(entity));
    }

    /** The crystal in the chestplate this one wears, by its place in the ladder; -1 for none. */
    public static int wornCrystal(@Nullable Entity entity) {
        ItemStack chest = entity instanceof LivingEntity wearer ? wearer.getItemBySlot(EquipmentSlot.CHEST) : ItemStack.EMPTY;
        return chest.getItem() instanceof ArcSuitItem ? GearPower.grade(chest) : -1;
    }

    /**
     * The crystal the picture of this piece shows ({@link GearPower#SHOWN_CRYSTAL}): a chestplate its own, any other the one in
     * the chestplate that is worn by whoever has the picture in front of them.
     */
    public static float shownCrystal(ItemStack piece, @Nullable LivingEntity looks) {
        return piece.getItem() instanceof ArcSuitItem suit && suit.takesCrystal() ? GearPower.shownValue(piece) : wornCrystal(looks) + 1;
    }

    @Override
    public Component costs(ItemStack gear) {
        return Component.translatable("gui.actualgenerators.gear.costs.suit", GearPower.saysPrice(gear, GearCost.DAMAGE));
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        return Optional.of(GearWords.takes(this));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (flag.hasShiftDown()) {
            // The modules it takes stand here now, by their pictures.
            GearModules.tooltip(stack, tooltip);
            return;
        }
        if (takesCrystal()) {
            tooltip.add(GearPower.saysCharge(stack).copy().withStyle(ChatFormatting.GRAY));
            GearWords.tooltip(stack, tooltip);
            tooltip.add(costs(stack).copy().withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(Component.translatable("gui.actualgenerators.gear.fed").withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable(takesCrystal() ? "gui.actualgenerators.gear.lightning.charges" : "gui.actualgenerators.gear.lightning")
                .withStyle(ChatFormatting.GRAY));
        GearModules.tooltip(stack, tooltip);
        hints().forEach(hint -> tooltip.add(hint.copy().withStyle(ChatFormatting.GRAY)));
    }
}
