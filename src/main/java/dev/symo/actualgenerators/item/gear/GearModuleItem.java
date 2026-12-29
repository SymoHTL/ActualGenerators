package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.item.Fits;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.ArrayList;
import java.util.List;

/** One {@link GearModule} as an item. Its tooltip says what takes it, what it does there and what it costs. */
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
        says().forEach(line -> tooltip.add(line.copy().withStyle(ChatFormatting.GRAY)));
    }

    /** What it goes into, what it does there, and what that costs; the recipe viewer's page says the same. */
    public List<Component> says() {
        List<Component> lines = new ArrayList<>(module.isRetired() ? List.of() : List.of(Fits.line(module.into())));
        lines.addAll(module.says());
        Component price = module.price();
        if (price != null) {
            lines.add(price);
        }
        return lines;
    }
}
