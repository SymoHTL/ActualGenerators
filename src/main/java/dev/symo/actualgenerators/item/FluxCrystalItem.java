package dev.symo.actualgenerators.item;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.item.gear.GearWords;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;

/**
 * Energy in a bottle: a stackable item holding a fixed amount of FE.
 *
 * <p>There are five of them, one class: the Lead, the Nickel, the Silver, the Lithium and the Darmstadtium Flux
 * Crystal. What a crystal holds and how fast it moves charge are its own, read from its own section of the server
 * config, so nothing asks for the size of "a crystal" without the stack in hand.
 *
 * <p>It is deliberately not a proprietary cell. The charge lives in a plain number data
 * component and is exposed through the <em>standard</em> FE item capability, so any other mod's
 * battery slot drains a crystal and any other mod's charger fills one, with no integration code
 * on either side. The same goes for automation: crystals are items, so anything that moves items
 * moves energy.
 *
 * <p>Two rules make that work in practice. The capability is only offered at a stack size of one,
 * which is the convention every battery item follows and which stops a charger from filling a
 * stack of sixty-four through a single slot. And because a crystal's charge is its only component,
 * crystals at the same charge carry identical components and therefore stack — full ones together,
 * empty ones together — so a chest or an ME cell holds them by the stack rather than one per slot.
 *
 * <p>Crystals are never mandatory. Energy transport is the job of Logic Pads; this is the big
 * dumb battery for the cases where an item is more convenient than a network.
 */
public class FluxCrystalItem extends Item implements StackedBar {
    /** A charge bar in the mod's own flux colour, so a glance at the hotbar tells you the state. */
    private static final int BAR_COLOUR = 0x4FD8E8;

    private final LongSupplier capacity;
    private final IntSupplier transferRate;

    /**
     * @param capacity     FE one crystal of this kind holds when full
     * @param transferRate FE/t one moves through the standard capability
     */
    public FluxCrystalItem(Properties properties, LongSupplier capacity, IntSupplier transferRate) {
        // A default of zero, so an empty crystal carries no component at all and stacks with every
        // other empty one; a charged crystal carries the one number and stacks with its equals.
        super(properties.component(ModDataComponents.ENERGY.get(), 0L));
        this.capacity = capacity;
        this.transferRate = transferRate;
    }

    /** FE a single crystal of this kind holds when full. */
    public long capacity() {
        return Math.max(1L, capacity.getAsLong());
    }

    /** FE a crystal of this kind takes or gives per tick through the standard capability. */
    public int transferRate() {
        return Math.max(0, transferRate.getAsInt());
    }

    /** FE one crystal of a stack holds when full. Zero for anything that is not a crystal. */
    public static long capacity(ItemStack stack) {
        return stack.getItem() instanceof FluxCrystalItem crystal ? crystal.capacity() : 0;
    }

    /**
     * The rate a particular crystal moves charge at.
     *
     * <p>It takes the stack because the crystal is what sets the pace, not whatever is holding
     * it: a better crystal is a faster one everywhere it is used, without anything that draws on
     * one having to learn which kinds there are.
     */
    public static int transferRate(ItemStack stack) {
        return stack.getItem() instanceof FluxCrystalItem crystal ? crystal.transferRate() : 0;
    }

    /** Its place in {@link ModItems#fluxCrystals()} from 1, or 0 for anything that is not a crystal. */
    public static int rung(ItemStack stack) {
        var crystals = ModItems.fluxCrystals();
        for (int place = 0; place < crystals.size(); place++) {
            if (stack.is(crystals.get(place).get())) {
                return place + 1;
            }
        }
        return 0;
    }

    /** FE in a stack's crystals, per crystal. Zero for anything that is not a crystal. */
    public static long energyOf(ItemStack stack) {
        return stack.getItem() instanceof FluxCrystalItem crystal
                ? Math.clamp(stack.getOrDefault(ModDataComponents.ENERGY.get(), 0L), 0, crystal.capacity())
                : 0;
    }

    /** The same stack at a different charge. Mutates in place — components are per-stack. */
    public static void setEnergy(ItemStack stack, long energy) {
        if (stack.getItem() instanceof FluxCrystalItem crystal) {
            stack.set(ModDataComponents.ENERGY.get(), Math.clamp(energy, 0, crystal.capacity()));
        }
    }

    /** A crystal, or a stack of them, at the given charge. */
    public static ItemStack withEnergy(ItemStack template, int count, long energy) {
        ItemStack stack = template.copyWithCount(count);
        setEnergy(stack, energy);
        return stack;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        // Always: the charge is the whole point of the item, not an exception like damage. A stack has it at its head.
        return StackedBar.atTheFoot(stack);
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return (int) Math.round(13.0 * energyOf(stack) / capacity());
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return BAR_COLOUR;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("gui.actualgenerators.energy",
                        formatNumber(energyOf(stack)), formatNumber(capacity()))
                .withStyle(ChatFormatting.GRAY));
        int grade = rung(stack) - 1;
        if (grade >= 0) {
            tooltip.add(Component.translatable("gui.actualgenerators.gear.level_in_tools", GearWords.miningLevel(grade))
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    private static String formatNumber(long value) {
        return Numbers.grouped(value);
    }
}
