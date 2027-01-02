package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.CrateContents;
import dev.symo.actualgenerators.storage.FluidLayer;
import dev.symo.actualgenerators.storage.FluxRackBlockEntity;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What a block of ours that came off carries says so on its item, under the name: a line a fluid
 * ({@link FluidLayer#onItem}: a fluid hatch's tank, a plant's lot that had nowhere to go, a Stratum Tank's layers),
 * how many materials a Resonance Crusher is tuned to ({@code CALIBRATIONS}), a Flux Vault's charge,
 * a Flux Rack's crystals and a Crate's items.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
public final class CarriedTooltip {
    private CarriedTooltip() {
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        List<ResourceLocation> tuned = event.getItemStack().getOrDefault(ModDataComponents.CALIBRATIONS.get(), List.of());
        int at = Math.min(1, event.getToolTip().size());
        if (!tuned.isEmpty()) {
            // A Resonance Crusher knows materials and a Block Shifter kinds of block.
            event.getToolTip().add(at++, (event.getItemStack().is(ModItems.BLOCK_SHIFTER)
                    ? Component.translatable(Counted.key("item.actualgenerators.knows_kinds", tuned.size()), Numbers.grouped(tuned.size()))
                    : Component.translatable(Counted.key("item.actualgenerators.tuned_to", tuned.size()), Numbers.grouped(tuned.size())))
                    .withStyle(ChatFormatting.GRAY));
        }
        if (event.getItemStack().has(ModDataComponents.BLOCKS_LEFT.get())) {
            int left = BlockShifterBlockEntity.blocksLeft(event.getItemStack());
            event.getToolTip().add(at++, Component.translatable(Counted.key("item.actualgenerators.blocks_left", left),
                    Numbers.grouped(left)).withStyle(ChatFormatting.GRAY));
        }
        for (Component line : ofAStore(event.getItemStack())) {
            event.getToolTip().add(at++, line.copy().withStyle(ChatFormatting.GRAY));
        }
        for (FluidLayer layer : FluidLayer.onItem(event.getItemStack())) {
            event.getToolTip().add(at++, Component.translatable("item.actualgenerators.holds_fluid",
                    Numbers.grouped(layer.amount()), layer.name()).withStyle(ChatFormatting.GRAY));
        }
    }

    /** What a store's block holds that came off the wall: its charge, its crystals a line a metal, its items. */
    private static List<Component> ofAStore(ItemStack stack) {
        List<Component> lines = new ArrayList<>();
        if (stack.is(ModItems.FLUX_VAULT)) {
            long charge = stack.getOrDefault(ModDataComponents.ENERGY.get(), 0L);
            if (charge > 0) {
                lines.add(Component.translatable("item.actualgenerators.holds_energy", Numbers.grouped(charge)));
            }
        } else if (stack.is(ModItems.FLUX_RACK)) {
            Map<Item, Integer> crystals = new LinkedHashMap<>();
            for (ItemStack crystal : FluxRackBlockEntity.crystalsIn(stack)) {
                if (!crystal.isEmpty()) {
                    crystals.merge(crystal.getItem(), 1, Integer::sum);
                }
            }
            crystals.forEach((crystal, count) -> lines.add(Component.translatable("item.actualgenerators.holds_crystals",
                    Numbers.grouped(count), crystal.getDescription())));
            if (crystals.isEmpty()) {
                lines.add(Component.translatable("item.actualgenerators.flux_rack.hint"));
            }
        } else if (stack.has(ModDataComponents.CRATE.get())) {
            CrateContents contents = stack.get(ModDataComponents.CRATE.get());
            lines.add(Component.translatable("item.actualgenerators.holds_items",
                    Numbers.grouped(contents.shownCount()), contents.shown().getHoverName()));
            if (contents.odd() > 0) {
                lines.add(Component.translatable("gui.actualgenerators.depot.odd", Numbers.grouped(contents.odd()), contents.item().getHoverName()));
            }
        }
        return lines;
    }
}
