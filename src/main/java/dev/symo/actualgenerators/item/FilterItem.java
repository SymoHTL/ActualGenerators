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
import dev.symo.actualgenerators.logistics.WorldThing;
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
 * hand clears the slot. Sneak and use it on a
 * chest, a tank or a machine to put every item, fluid and chemical in it on the list, on a pad to put the
 * pad's filter on the end of it, and on a block that holds nothing or on a mob to put that itself on the
 * list, for the machines that work on the world. Craft a set one with a blank one to copy it onto both; craft a set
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
     * Sneak and use on a chest, a tank or a machine: every item, fluid and chemical in it goes on
     * the list as an exact entry, each once and none the list already lets through by an exact
     * entry, up to {@link FilterContents#MAX_ENTRIES}. The block is read through its item and fluid
     * capabilities, the whole of it where it has one for no side. On a pad, the pad's filter goes on
     * the end ({@link #filterOn}), for a player who may use the pad. A block that holds nothing of the
     * kind goes on the list itself ({@link WorldThing#entryOf}). The list grows and is never written
     * over; held as a stack, one filter comes off it with the list and the rest stay as they were.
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
        String nothingThere;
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
            nothingThere = onPad.isEmpty() ? "item.actualgenerators.filter.pad_has_none" : "";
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
                BlockState state = level.getBlockState(pos);
                return learns(player, held, pos, WorldThing.entryOf(level, pos, state), state.getBlock().getName());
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
            nothingThere = inside.isEmpty() && tanks.isEmpty() && gases.isEmpty() ? "item.actualgenerators.filter.took_nothing" : "";
            after = before.withItemsOf(inside).withFluidsOf(tanks).withChemicalsOf(gases).keptShallow(level.registryAccess());
        }

        grow(player, held, pos, before, after, false, Numbers.sent(after.size() - before.size()), nothingThere.isEmpty()
                ? nothingNew(after, Component.translatable("item.actualgenerators.filter.has_all")) : Component.translatable(nothingThere).withStyle(ChatFormatting.RED));
        return InteractionResult.CONSUME;
    }

    /** The thing itself goes on the list: a block that holds nothing, or a mob. */
    static InteractionResult learns(Player player, ItemStack held, BlockPos pos, FilterContents.Entry entry, Component name) {
        if (player.level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        FilterContents before = contents(held);
        FilterContents after = before.withOne(entry);
        // The next click is at the next of them, and adds to the same list.
        grow(player, held, pos, before, after, true, name, nothingNew(after, Component.translatable("item.actualgenerators.filter.has_it", name)));
        return InteractionResult.CONSUME;
    }

    /** Why nothing came on the list: it is full, else it has all there is. */
    private static Component nothingNew(FilterContents after, Component hasIt) {
        return after.size() < FilterContents.MAX_ENTRIES ? hasIt : Component.translatable(Counted.key("item.actualgenerators.filter.full", FilterContents.MAX_ENTRIES),
                Numbers.sent(FilterContents.MAX_ENTRIES)).withStyle(ChatFormatting.RED);
    }

    /**
     * Writes the longer list on the Filter in the hand and says so, or says why it is no longer.
     *
     * @param stays whether of a stack the one with the list stays in the hand, or the others do
     * @param what  how many came on it, or which one
     * @param none  what it says when none did
     */
    private static void grow(Player player, ItemStack held, BlockPos pos, FilterContents before, FilterContents after, boolean stays, Object what,
            Component none) {
        Level level = player.level();
        int added = after.size() - before.size();
        boolean tooHeavy = added > 0 && !after.fits(level.registryAccess());
        if (added > 0 && !tooHeavy) {
            ItemStack others = held.split(stays ? held.getCount() - 1 : 0);
            ItemStack one = held.getCount() > 1 ? held.split(1) : held;
            setContents(one, after);
            PadSnapshot.giveBack(player, one == held ? others : one);
        }
        Component said;
        if (tooHeavy) {
            said = Component.translatable("item.actualgenerators.filter.too_heavy").withStyle(ChatFormatting.RED);
        } else if (added > 0) {
            said = Component.translatable("item.actualgenerators.filter.took", what, Numbers.sent(after.size()), Numbers.sent(FilterContents.MAX_ENTRIES));
            level.playSound(null, pos, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.PLAYERS, 0.6F, 1.4F);
        } else {
            said = none;
        }
        player.displayClientMessage(said, true);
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
     * The filter that a filter used by a sneaking player reads off a pad: the one under the channel and kind the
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
