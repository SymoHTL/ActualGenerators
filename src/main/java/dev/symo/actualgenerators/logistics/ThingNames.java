package dev.symo.actualgenerators.logistics;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.TooltipProvider;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * What one item, fluid, chemical, block or mob is called, in small letters, for {@link NamePattern}: its id, the name a
 * player reads and what is written on it. Each is read when the first entry asks for it and once
 * only, however many entries ask.
 *
 * <p>The name is the one this side of the game shows: a dedicated server reads every name in English, a
 * single-player world in the language the player has set.
 */
final class ThingNames {
    private final ResourceLocation id;
    private final Supplier<Component> called;
    private final Supplier<List<String>> written;
    private List<String> idsRead;
    private String nameRead;
    private List<String> writtenRead;

    private ThingNames(ResourceLocation id, Supplier<Component> called, Supplier<List<String>> written) {
        this.id = id;
        this.called = called;
        this.written = written;
    }

    static ThingNames of(ItemStack stack) {
        return new ThingNames(BuiltInRegistries.ITEM.getKey(stack.getItem()), stack::getHoverName, () -> writtenOn(stack));
    }

    static ThingNames of(FluidStack fluid) {
        return new ThingNames(BuiltInRegistries.FLUID.getKey(fluid.getFluid()), fluid::getHoverName, List::of);
    }

    static ThingNames of(ResourceLocation chemical) {
        return new ThingNames(chemical, () -> Chemicals.name(chemical), List::of);
    }

    /** What stands in the world and is no item: a block, a mob. */
    static ThingNames of(ResourceLocation id, Supplier<Component> called) {
        return new ThingNames(id, called, List::of);
    }

    ResourceLocation id() {
        return id;
    }

    /** The id with its mod, without it, and as words. */
    List<String> ids() {
        if (idsRead == null) {
            idsRead = List.of(id.toString(), id.getPath(), id.getPath().replace('_', ' '));
        }
        return idsRead;
    }

    String name() {
        if (nameRead == null) {
            nameRead = read(called);
        }
        return nameRead;
    }

    List<String> written() {
        if (writtenRead == null) {
            writtenRead = written.get();
        }
        return writtenRead;
    }

    /**
     * The lines a thing's own data writes under its name: enchantments, a potion's effects, lore. Of the data
     * only and never the item's whole tooltip, which most mods write in a client's code: a server that ran
     * it would stop on the first such item.
     */
    private static List<String> writtenOn(ItemStack stack) {
        List<String> lines = new ArrayList<>();
        PotionContents potion = stack.get(DataComponents.POTION_CONTENTS);
        if (potion != null) {
            potion.getAllEffects().forEach(effect -> lines.add(read(() -> effect.getEffect().value().getDisplayName())));
        }
        for (TypedDataComponent<?> component : stack.getComponents()) {
            if (component.value() instanceof TooltipProvider tooltip) {
                try {
                    tooltip.addToTooltip(Item.TooltipContext.EMPTY, line -> add(lines, line), TooltipFlag.NORMAL);
                } catch (RuntimeException | LinkageError notOnAServer) {
                    // Another mod's data that can only be read on a client: it says nothing here.
                    continue;
                }
            }
        }
        return lines;
    }

    private static String read(Supplier<Component> called) {
        try {
            return called.get().getString().toLowerCase(Locale.ROOT);
        } catch (RuntimeException | LinkageError notOnAServer) {
            // Another mod's item that can only be named on a client: no name pattern finds it by its name.
            return "";
        }
    }

    private static void add(List<String> lines, Component line) {
        lines.add(line.getString().toLowerCase(Locale.ROOT));
    }
}
