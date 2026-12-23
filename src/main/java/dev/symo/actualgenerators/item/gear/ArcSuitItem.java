package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.menu.GearMenu;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One piece of the Arc Suit. By itself it is leather; the Flux Crystal in the worn chestplate makes
 * all four pieces what they are ({@link ArcSuit}). Each piece takes modules of its own.
 */
public class ArcSuitItem extends ArmorItem implements Gear {
    /** What the suit looks like worn, by the crystal in the chestplate (none, then the ladder) and the layer. */
    private static final Map<Integer, ResourceLocation> WORN = new ConcurrentHashMap<>();

    private final List<GearModule> modules;

    public ArcSuitItem(Holder<ArmorMaterial> material, Type type, Properties properties) {
        super(material, type, properties.stacksTo(1));
        this.modules = Arrays.stream(GearModule.values()).filter(module -> module.piece() == type).toList();
    }

    @Override
    public boolean takesCrystal() {
        return getType() == Type.CHESTPLATE;
    }

    @Override
    public List<GearModule> modules() {
        return modules;
    }

    // ---- its modules

    /** This module is in the piece and not switched off. */
    public static boolean isOn(ItemStack piece, GearModule module) {
        int place = piece.getItem() instanceof ArcSuitItem suit ? suit.modules.indexOf(module) : -1;
        return place >= 0 && isSwitchedOn(piece, place)
                && GearPower.in(piece, 1 + place).getItem() instanceof GearModuleItem item && item.module() == module;
    }

    public static boolean isSwitchedOn(ItemStack piece, int place) {
        return (piece.getOrDefault(ModDataComponents.GEAR_SETTING.get(), 0) >> place & 1) == 0;
    }

    public static void flip(ItemStack piece, int place) {
        int off = piece.getOrDefault(ModDataComponents.GEAR_SETTING.get(), 0) ^ 1 << place;
        if (off == 0) {
            piece.remove(ModDataComponents.GEAR_SETTING.get());
        } else {
            piece.set(ModDataComponents.GEAR_SETTING.get(), off);
        }
    }

    // ---- its window

    /** Used crouched at nothing it opens its window; any other use puts it on. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ArcToolItem.opensWindow(level, player, hand)
                ? InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide)
                : super.use(level, player, hand);
    }

    /** A crystal or a module on the cursor goes in; an empty cursor on a piece that is worn opens its window. */
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack stack, ItemStack other, Slot slot, ClickAction action, Player player, SlotAccess access) {
        if (GearPower.clickedWith(stack, other, slot, action, player, access)) {
            return true;
        }
        int place = slot.getContainerSlot();
        if (action != ClickAction.SECONDARY || !other.isEmpty() || slot.container != player.getInventory() || player.isCreative()
                || place < Inventory.INVENTORY_SIZE || place >= Inventory.SLOT_OFFHAND) {
            return false;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            // Not from inside the click: the window it was made in is still working on it.
            serverPlayer.server.tell(new TickTask(serverPlayer.server.getTickCount(), () -> GearMenu.open(serverPlayer, place)));
        }
        return true;
    }

    // ---- what it lives off

    /** The chestplate keeps the suit going: once a second, from the one that is worn. */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (takesCrystal() && entity instanceof ServerPlayer player && (level.getGameTime() + player.getId()) % ArcSuit.PASS_TICKS == 0
                && player.getItemBySlot(EquipmentSlot.CHEST) == stack) {
            ArcSuit.pass(player, stack);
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

    /** Worn, every piece glows in the colour of the crystal in the chestplate, and is dark without one. */
    @Override
    public @Nullable ResourceLocation getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, ArmorMaterial.Layer layer, boolean innerModel) {
        ItemStack chest = entity instanceof LivingEntity wearer ? wearer.getItemBySlot(EquipmentSlot.CHEST) : ItemStack.EMPTY;
        int grade = chest.getItem() instanceof ArcSuitItem ? GearPower.grade(chest) : -1;
        return WORN.computeIfAbsent((grade + 1) * 2 + (innerModel ? 1 : 0), key -> {
            String colour = grade < 0 ? "empty" : ModItems.fluxCrystals().get(grade).getId().getPath().replace("_flux_crystal", "");
            return ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID,
                    "textures/models/armor/arc_suit_" + colour + "_layer_" + (innerModel ? 2 : 1) + ".png");
        });
    }

    @Override
    public Component costs() {
        return Component.translatable("gui.actualgenerators.gear.costs.suit", Numbers.grouped(GearStats.energyPerDamage()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (takesCrystal()) {
            tooltip.add(GearPower.saysCharge(stack).copy().withStyle(ChatFormatting.GRAY));
            if (GearPower.grade(stack) >= 0) {
                tooltip.add(gives(GearPower.grade(stack)).copy().withStyle(ChatFormatting.GRAY));
            }
            tooltip.add(costs().copy().withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(Component.translatable("gui.actualgenerators.gear.fed").withStyle(ChatFormatting.GRAY));
        }
        for (int place = 0; place < modules.size(); place++) {
            ItemStack module = GearPower.in(stack, 1 + place);
            if (!module.isEmpty()) {
                tooltip.add(Component.translatable(isSwitchedOn(stack, place) ? "gui.actualgenerators.gear.module.on"
                        : "gui.actualgenerators.gear.module.off", module.getHoverName()).withStyle(ChatFormatting.GRAY));
            }
        }
        tooltip.add(hint().copy().withStyle(ChatFormatting.DARK_GRAY));
    }

    /** What the whole suit gives with this crystal. */
    public static Component gives(int grade) {
        return Component.translatable("gui.actualgenerators.gear.suit", Numbers.sent(Math.round(GearStats.armour(grade))), Numbers.sent(Math.round(GearStats.toughness(grade))),
                Numbers.sent(Math.round(GearStats.standsFirm(grade) * 100)));
    }
}
