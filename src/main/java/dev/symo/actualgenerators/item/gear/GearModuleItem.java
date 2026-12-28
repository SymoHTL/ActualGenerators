package dev.symo.actualgenerators.item.gear;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** One {@link GearModule} as an item. Its tooltip says what it does, what it costs and what takes it. */
public class GearModuleItem extends Item {
    private final GearModule module;

    public GearModuleItem(GearModule module, Properties properties) {
        super(properties);
        this.module = module;
    }

    public GearModule module() {
        return module;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(module.tells().copy().withStyle(ChatFormatting.GRAY));
        Component price = module.price();
        if (price != null) {
            tooltip.add(price.copy().withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("item.actualgenerators.gear_module.hint",
                module.goesInto()).withStyle(ChatFormatting.DARK_GRAY));
    }
}
