package dev.symo.actualgenerators.item;

import dev.symo.actualgenerators.menu.Windows;
import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.logistics.ChemicalStore;
import dev.symo.actualgenerators.logistics.Chemicals;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.FilterRule;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.menu.FilterMenu;
import dev.symo.actualgenerators.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;

/**
 * A filter: two rows that pass and two rows that never do, on an item a pad holds.
 *
 * <p>Use it to open it. A left click with something on the cursor writes that item into a slot, a
 * right click writes the fluid (or, with a mod that has them, the chemical) inside it, an empty
 * hand clears the slot. Crouch and use it on a
 * chest, a tank or a machine to put every item, fluid and chemical in it on the list, or on a pad to put the
 * pad's filter on the end of it. Craft a set one with a blank one to copy it onto both; craft a set
 * one on its own to blank it.
 */
public class FilterItem extends Item {

    public FilterItem(Properties properties) {
        super(properties.stacksTo(16));
    }

    public static FilterContents contents(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.FILTER.get(), FilterContents.EMPTY);
    }

    /** A blank filter carries no component at all, so a fresh one and a cleared one stack. */
    public static void setContents(ItemStack stack, FilterContents contents) {
        if (contents.isBlank()) {
            stack.remove(ModDataComponents.FILTER.get());
        } else {
            stack.set(ModDataComponents.FILTER.get(), contents);
        }
    }

    public static boolean isConfigured(ItemStack stack) {
        return stack.getItem() instanceof FilterItem && !contents(stack).isBlank();
    }

    /** What a filter says about an item; anything that is no filter lets everything through. */
    public static FilterRule itemRule(ItemStack filter, ItemStack stack, PadAction action) {
        return filter.getItem() instanceof FilterItem ? contents(filter).itemRule(stack, action) : FilterRule.PASS;
    }

    public static FilterRule fluidRule(ItemStack filter, FluidStack fluid, PadAction action) {
        return filter.getItem() instanceof FilterItem ? contents(filter).fluidRule(fluid, action) : FilterRule.PASS;
    }

    public static FilterRule chemicalRule(ItemStack filter, ResourceLocation chemical, PadAction action) {
        return filter.getItem() instanceof FilterItem ? contents(filter).chemicalRule(chemical, action) : FilterRule.PASS;
    }

    public static boolean allowsItem(ItemStack filter, ItemStack stack, PadAction action) {
        return itemRule(filter, stack, action).passes();
    }

    public static boolean allowsFluid(ItemStack filter, FluidStack fluid, PadAction action) {
        return fluidRule(filter, fluid, action).passes();
    }

    public static boolean allowsChemical(ItemStack filter, ResourceLocation chemical, PadAction action) {
        return !(filter.getItem() instanceof FilterItem) || contents(filter).allowsChemical(chemical, action);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            int slot = hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : Inventory.SLOT_OFFHAND;
            Windows.open(serverPlayer,
                    new SimpleMenuProvider((id, inventory, viewer) -> new FilterMenu(id, inventory, slot),
                            stack.getHoverName()),
                    buffer -> buffer.writeVarInt(slot));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /**
     * Crouch and use on a chest, a tank or a machine: every item, fluid and chemical in it goes on
     * the list as an exact entry, each once and none the list already lets through by an exact
     * entry, up to {@link FilterContents#MAX_ENTRIES}. The block is read through its item and fluid
     * capabilities, the whole of it where it has one for no side. On a pad, the pad's filter goes on
     * the end ({@link #filterOn}), for a player who may use the pad. The list grows and is never
     * written over; held as a stack, one filter comes off it with the list and the rest stay as they
     * were.
     */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos pos = MachineBlock.clicked(context);
        if (player == null || !player.isSecondaryUseActive()) {
            return InteractionResult.PASS;
        }
        ItemStack held = context.getItemInHand();
        FilterContents before = contents(held);
        FilterContents after;
        boolean empty;
        if (level.getBlockEntity(pos) instanceof LogicPadBlockEntity padBlock) {
            PadFace face = padBlock.faceFor(context.getClickedFace());
            if (face == null) {
                return InteractionResult.PASS;
            }
            if (level.isClientSide) {
                return InteractionResult.SUCCESS;
            }
            if (!(player instanceof ServerPlayer serverPlayer) || !LinkNetworkManager.admits(serverPlayer, face)) {
                return InteractionResult.CONSUME;
            }
            ItemStack onPad = filterOn(face);
            empty = onPad.isEmpty();
            after = before.withEntriesOf(contents(onPad));
        } else {
            IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
            if (items == null) {
                items = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, context.getClickedFace());
            }
            IFluidHandler fluids = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
            if (fluids == null) {
                fluids = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, context.getClickedFace());
            }
            ChemicalStore chemicals = Chemicals.at(level, pos, context.getClickedFace());
            if (items == null && fluids == null && chemicals == null) {
                return InteractionResult.PASS;
            }
            if (level.isClientSide) {
                return InteractionResult.SUCCESS;
            }
            fillAsIfOpened(level, pos, player);
            List<ItemStack> inside = new ArrayList<>();
            for (int slot = 0; items != null && slot < items.getSlots(); slot++) {
                ItemStack stack = items.getStackInSlot(slot);
                if (!stack.isEmpty()) {
                    inside.add(stack);
                }
            }
            List<FluidStack> tanks = new ArrayList<>();
            for (int tank = 0; fluids != null && tank < fluids.getTanks(); tank++) {
                FluidStack fluid = fluids.getFluidInTank(tank);
                if (!fluid.isEmpty()) {
                    tanks.add(fluid);
                }
            }
            List<ResourceLocation> gases = new ArrayList<>();
            for (int tank = 0; chemicals != null && tank < chemicals.tanks(); tank++) {
                ResourceLocation chemical = chemicals.chemicalIn(tank);
                if (chemical != null) {
                    gases.add(chemical);
                }
            }
            empty = inside.isEmpty() && tanks.isEmpty() && gases.isEmpty();
            after = before.withItemsOf(inside).withFluidsOf(tanks).withChemicalsOf(gases).keptShallow(level.registryAccess());
        }

        int added = after.size() - before.size();
        boolean tooHeavy = added > 0 && !after.fits(level.registryAccess());
        if (added > 0 && !tooHeavy) {
            if (held.getCount() > 1) {
                ItemStack one = held.split(1);
                setContents(one, after);
                PadSnapshot.giveBack(player, one);
            } else {
                setContents(held, after);
            }
        }
        Component said;
        if (tooHeavy) {
            said = Component.translatable("item.actualgenerators.filter.too_heavy").withStyle(ChatFormatting.RED);
        } else if (added > 0) {
            said = Component.translatable("item.actualgenerators.filter.took", Numbers.sent(added), Numbers.sent(after.size()), Numbers.sent(FilterContents.MAX_ENTRIES));
            level.playSound(null, pos, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.PLAYERS, 0.6F, 1.4F);
        } else if (empty) {
            said = Component.translatable(level.getBlockEntity(pos) instanceof LogicPadBlockEntity
                    ? "item.actualgenerators.filter.pad_has_none"
                    : "item.actualgenerators.filter.took_nothing").withStyle(ChatFormatting.RED);
        } else if (after.size() >= FilterContents.MAX_ENTRIES) {
            said = Component.translatable(Counted.key("item.actualgenerators.filter.full", FilterContents.MAX_ENTRIES),
                    Numbers.sent(FilterContents.MAX_ENTRIES)).withStyle(ChatFormatting.RED);
        } else {
            said = Component.translatable("item.actualgenerators.filter.has_all");
        }
        player.displayClientMessage(said, true);
        return InteractionResult.CONSUME;
    }

    /**
     * A chest nobody has opened yet makes its loot at the first look, and for nobody where nobody is named: without the
     * luck of the player who looks, and without the advancement. So it is opened by them, both halves of it.
     */
    private static void fillAsIfOpened(Level level, BlockPos pos, Player player) {
        if (level.getBlockEntity(pos) instanceof RandomizableContainer chest) {
            chest.unpackLootTable(player);
        }
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE
                && level.getBlockEntity(pos.relative(ChestBlock.getConnectedDirection(state))) instanceof RandomizableContainer half) {
            half.unpackLootTable(player);
        }
    }

    /**
     * The filter a crouch-used filter reads off a pad: the one under the channel and kind the
     * pad's window last showed, else the pad's first set one in channel order, else nothing.
     */
    private static ItemStack filterOn(PadFace face) {
        if (face.lastChannel() >= 0 && face.lastKind() != null && isConfigured(face.filter(face.lastChannel(), face.lastKind()))) {
            return face.filter(face.lastChannel(), face.lastKind());
        }
        for (int slot = 0; slot < face.filterHandler().getSlots(); slot++) {
            if (isConfigured(face.filterHandler().getStackInSlot(slot))) {
                return face.filterHandler().getStackInSlot(slot);
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        FilterContents contents = contents(stack);
        tooltip.add(contents.isBlank()
                ? Component.translatable("item.actualgenerators.filter.blank").withStyle(ChatFormatting.GRAY)
                : Component.translatable("item.actualgenerators.filter.summary",
                Numbers.sent(contents.count(PadAction.IN)), Numbers.sent(contents.count(PadAction.OUT)),
                Numbers.sent(contents.count(PadAction.PUSH))).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.actualgenerators.filter.hint").withStyle(ChatFormatting.GRAY));
    }
}
