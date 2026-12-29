package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.menu.GearMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/** What the Tuning Drill, the Arc Cutter and the Arc Caster do the same way. */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public abstract class ArcToolItem extends Item implements Gear {
    protected ArcToolItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public long least(ItemStack gear) {
        return Math.max(1, GearPower.cost(gear, GearCost.BLOCK));
    }

    // ---- the moment a block is hit

    /** In creative the block goes at once and {@link #mineBlock} is never asked: what goes with it goes here. */
    protected void hitInCreative(ServerPlayer player, ItemStack stack, BlockPos pos, @Nullable Direction face) {
    }

    /** In every other mode a tool that cannot dig says why. The Caster never digs and has nothing to say. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onHit(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START || !(event.getEntity() instanceof ServerPlayer player)
                || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        // The event comes before the game asks how far away the block is.
        if (!LiveChunks.isThere(player.serverLevel(), event.getPos()) || !player.canInteractWithBlock(event.getPos(), 1.0)) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof ArcToolItem tool) || tool instanceof ArcCasterItem) {
            return;
        }
        if (!GearPower.works(player, stack)) {
            player.displayClientMessage(GearPower.saysWhyNot(stack), true);
        } else if (player.isCreative()) {
            tool.hitInCreative(player, stack, event.getPos(), event.getFace());
        }
    }

    /** What does not go into a tool or a piece of the suit any more comes back the first time it is held or worn. */
    @SubscribeEvent
    static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getTo().getItem() instanceof Gear) {
            GearModules.giveBackWhatIsNoneOfIts(player, player.getItemBySlot(event.getSlot()));
        }
    }

    /** Nothing here goes on by itself but the Uplink. */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (entity instanceof ServerPlayer player) {
            Uplink.tick(player, stack);
        }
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

    /** Without charge a blow is a blow with the hand, costs nothing and says why. */
    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        boolean live = GearPower.liveGrade(stack) >= 0;
        if (!live && attacker instanceof ServerPlayer player) {
            player.displayClientMessage(GearPower.saysWhyNot(stack), true);
        }
        return live;
    }

    @Override
    public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker instanceof ServerPlayer player) {
            GearPower.pay(player, stack, GearPower.cost(stack, GearCost.BLOCK));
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
        if (flag.hasShiftDown()) {
            // The modules it takes stand here now, by their pictures.
            GearModules.tooltip(stack, tooltip);
            return;
        }
        says(stack, tooltip);
        GearWords.tooltip(stack, tooltip);
        tooltip.add(costs(stack).copy().withStyle(ChatFormatting.GRAY));
        GearModules.tooltip(stack, tooltip);
        hints().forEach(hint -> tooltip.add(hint.copy().withStyle(ChatFormatting.GRAY)));
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        return Optional.of(GearWords.takes(this));
    }

    /** What this tool has to say of itself, between its charge and what its crystal makes of it. */
    protected void says(ItemStack stack, List<Component> tooltip) {
    }
}
