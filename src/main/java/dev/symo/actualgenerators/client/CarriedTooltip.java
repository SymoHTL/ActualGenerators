package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

import java.util.List;

/**
 * What a block of ours that came off carries says so on its item, under the name: a line a fluid
 * ({@code ModDataComponents.FLUIDS}: a fluid hatch's tank, a plant's lot that had nowhere to go),
 * and how many materials a Resonance Crusher is tuned to ({@code CALIBRATIONS}).
 */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
public final class CarriedTooltip {
    private CarriedTooltip() {
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        List<ResourceLocation> tuned = event.getItemStack().getOrDefault(ModDataComponents.CALIBRATIONS.get(), List.of());
        List<SimpleFluidContent> fluids = event.getItemStack().getOrDefault(ModDataComponents.FLUIDS.get(), List.of());
        int at = Math.min(1, event.getToolTip().size());
        if (!tuned.isEmpty()) {
            event.getToolTip().add(at++, Component.translatable(Counted.key("item.actualgenerators.tuned_to", tuned.size()),
                    Numbers.grouped(tuned.size())).withStyle(ChatFormatting.GRAY));
        }
        for (SimpleFluidContent fluid : fluids) {
            if (fluid.isEmpty()) {
                continue;
            }
            event.getToolTip().add(at++, Component.translatable("item.actualgenerators.holds_fluid",
                    Numbers.grouped(fluid.getAmount()), fluid.copy().getHoverName()).withStyle(ChatFormatting.GRAY));
        }
    }
}
