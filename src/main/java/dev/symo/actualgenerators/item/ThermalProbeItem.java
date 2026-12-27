package dev.symo.actualgenerators.item;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.generator.HeatPockets;
import dev.symo.actualgenerators.processing.ChunkOres;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Reads the heat pocket under the chunk the player stands in, before a single casing is placed:
 * how much is down there, how full it is, and how deep a tap has to go for the whole rating.
 * Use it anywhere; the reading is a line on the action bar. A second line, in the chat, says what
 * a Drilling Rig over the chunk would bring up ({@link ChunkOres}).
 */
public class ThermalProbeItem extends Item {

    public ThermalProbeItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level instanceof ServerLevel server) {
            ChunkPos chunk = new ChunkPos(player.blockPosition());
            player.displayClientMessage(reading(server, chunk), true);
            // In the chat and not on the action bar: four ores do not fit there, and it is a list to go back to.
            player.displayClientMessage(ores(ChunkOres.under(server, chunk)), false);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    /** What the probe says about a chunk: the pocket's fill and the depth that earns it, or that there is none. */
    public static Component reading(ServerLevel level, ChunkPos chunk) {
        HeatPockets pockets = HeatPockets.get(level);
        long capacity = pockets.capacity(level, chunk);
        if (capacity <= 0) {
            return Component.translatable("item.actualgenerators.thermal_probe.none").withStyle(ChatFormatting.RED);
        }
        long remaining = pockets.remaining(level, chunk, level.getGameTime());
        int fullBelow = level.getMinBuildHeight() + ServerConfig.valueOr(ServerConfig.GEOTHERMAL_FULL_DEPTH, 8);
        return Component.translatable("item.actualgenerators.thermal_probe.pocket",
                compact(remaining), compact(capacity), Numbers.sent(share(remaining, capacity)), Numbers.sent(fullBelow));
    }

    /** Percent of a pocket that is left, rounded down. Not multiplied as a whole number: a pocket may be as big as a long. */
    public static int share(long remaining, long capacity) {
        return capacity <= 0 ? 0 : (int) (100.0 * remaining / capacity);
    }

    /** What a Drilling Rig over a chunk brings up, the most of one ore first, each with its share, or that there is nothing. */
    public static Component ores(List<ChunkOres.Ore> ores) {
        if (ores.isEmpty()) {
            return Component.translatable("item.actualgenerators.thermal_probe.no_ores");
        }
        int whole = ores.stream().mapToInt(ChunkOres.Ore::share).sum();
        return Component.translatable("item.actualgenerators.thermal_probe.ores", ComponentUtils.formatList(ores,
                Component.literal(", "), ore -> Component.translatable("item.actualgenerators.thermal_probe.ore",
                        ore.recipe().value().results().getFirst().getHoverName(), Numbers.sent(Math.round(100.0 * ore.share() / whole)))));
    }

    /** 34.2M, 820k, 999: what fits on an action bar. */
    private static Component compact(long value) {
        if (value >= 1_000_000) {
            return Numbers.sent(value / 1_000_000.0, 1).append("M");
        }
        if (value >= 1_000) {
            return Numbers.sent(value / 1_000.0, 0).append("k");
        }
        return Numbers.sent(value);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.actualgenerators.thermal_probe.hint").withStyle(ChatFormatting.GRAY));
    }
}
