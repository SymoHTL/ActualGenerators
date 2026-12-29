package dev.symo.actualgenerators.item;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.Nullable;

/**
 * An Ore Map, crafted together with the ore: in a Drilling Rig, which takes several, it makes one ore of the chunk
 * come up more often. One item for every ore there is or a pack adds: which one it is for is the component
 * {@code actualgenerators:ore}, an item's id, and nothing else, so a modpack adds one easily. Crafted by
 * {@code recipe/OreMapRecipe}, read by {@code processing/ChunkOres#mapped}.
 */
public class OreMapItem extends Item {

    public OreMapItem(Properties properties) {
        super(properties);
    }

    /** The map of this ore. */
    public static ItemStack of(Item ore) {
        ItemStack map = new ItemStack(ModItems.ORE_MAP.get());
        map.set(ModDataComponents.ORE.get(), BuiltInRegistries.ITEM.getKey(ore));
        return map;
    }

    /** The ore a map is for; null for one that names none, or one whose mod is gone. */
    public static @Nullable Item ore(ItemStack map) {
        ResourceLocation id = map.get(ModDataComponents.ORE.get());
        Item ore = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
        return ore == Items.AIR ? null : ore;
    }

    @Override
    public Component getName(ItemStack stack) {
        Item ore = ore(stack);
        return ore == null ? super.getName(stack)
                : Component.translatable("item.actualgenerators.ore_map.of", new ItemStack(ore).getHoverName());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (ServerConfig.valueOr(ServerConfig.RIG_ORE_MAP_BONUS, 1.0) == 0) {
            // It promises nothing here that the rig's window takes back.
            tooltip.add(Component.translatable("gui.actualgenerators.rig.map.off").withStyle(ChatFormatting.GOLD));
            return;
        }
        tooltip.add(Component.translatable(ore(stack) == null ? "item.actualgenerators.ore_map.blank" : "item.actualgenerators.ore_map.hint")
                .withStyle(ChatFormatting.GRAY));
    }
}
