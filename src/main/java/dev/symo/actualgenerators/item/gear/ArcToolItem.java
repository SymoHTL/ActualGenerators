package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.menu.GearMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

import java.util.List;

/** What the Tuning Drill, the Arc Cutter and the Arc Caster do the same way. */
public abstract class ArcToolItem extends Item implements Gear {
    /** As steel would be: the game's iron tools have 14, its diamond ones 10. */
    public static final int ENCHANTABILITY = 14;

    protected ArcToolItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    // ---- its window

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        return opensWindow(level, player, hand) ? InteractionResultHolder.sidedSuccess(stack, level.isClientSide)
                : InteractionResultHolder.pass(stack);
    }

    /** Crouched and at nothing, a click opens the tool's window. */
    static boolean opensWindow(Level level, Player player, InteractionHand hand) {
        if (!player.isSecondaryUseActive()
                || getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE).getType() != HitResult.Type.MISS) {
            return false;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            GearMenu.open(serverPlayer, hand == InteractionHand.MAIN_HAND ? player.getInventory().selected
                    : Inventory.SLOT_OFFHAND);
        }
        return true;
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack stack, ItemStack other, Slot slot, ClickAction action, Player player, SlotAccess access) {
        return GearPower.clickedWith(stack, other, slot, action, player, access);
    }

    // ---- hitting something with it

    /** What a hit adds to the player's own damage, and to the time between two, at this grade. */
    protected abstract double hit(int grade);

    protected abstract double hitSpeed();

    @Override
    public ItemAttributeModifiers getDefaultAttributeModifiers(ItemStack stack) {
        int grade = GearPower.liveGrade(stack);
        if (grade < 0 || hit(grade) <= 0) {
            return super.getDefaultAttributeModifiers(stack);
        }
        return ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, hit(grade),
                        AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, hitSpeed(),
                        AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .build();
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        return GearPower.liveGrade(stack) >= 0;
    }

    @Override
    public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker instanceof ServerPlayer player) {
            GearPower.pay(player, stack, GearStats.energyPerBlock());
        }
    }

    // ---- enchanting

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return true;
    }

    @Override
    public int getEnchantmentValue(ItemStack stack) {
        return ENCHANTABILITY;
    }

    @Override
    public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
        return super.supportsEnchantment(stack, enchantment) && !isForWhatWearsOut(enchantment);
    }

    /** Unbreaking, Mending and whatever a mod adds beside them: nothing here wears out. */
    static boolean isForWhatWearsOut(Holder<Enchantment> enchantment) {
        return enchantment.value().definition().supportedItems().unwrapKey()
                .filter(ItemTags.DURABILITY_ENCHANTABLE::equals).isPresent();
    }

    // ---- how it looks in the hand and in the bag

    /** Paying out of the crystal changes the stack; the hand stays still and a block half dug stays half dug. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !oldStack.is(newStack.getItem());
    }

    @Override
    public boolean shouldCauseBlockBreakReset(ItemStack oldStack, ItemStack newStack) {
        return !oldStack.is(newStack.getItem());
    }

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
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(GearPower.saysCharge(stack).copy().withStyle(ChatFormatting.GRAY));
        says(stack, tooltip);
        tooltip.add(hint().copy().withStyle(ChatFormatting.DARK_GRAY));
    }

    /** What this tool has to say of itself, between its charge and the hint. */
    protected void says(ItemStack stack, List<Component> tooltip) {
    }
}
