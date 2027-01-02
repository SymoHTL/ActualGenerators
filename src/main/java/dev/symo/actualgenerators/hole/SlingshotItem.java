package dev.symo.actualgenerators.hole;

import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

/** Held to draw it, let go to shoot: a Compound Pebble, or a Flint to practice with. Drawn further it shoots faster ({@link PebbleFlight}). */
public class SlingshotItem extends Item {
    private static final int HELD_AT_MOST = 72_000;
    /** Drawn less than that it was let go by mistake, and keeps what is in it. */
    private static final float LEAST = 0.1F;

    public SlingshotItem(Properties properties) {
        super(properties);
    }

    public static boolean shoots(ItemStack stack) {
        return stack.is(ModItems.COMPOUND_PEBBLE.get()) || stack.is(Items.FLINT);
    }

    /** What it shoots next, as a bow looks for its arrow: in the other hand, then the first there is. Somebody who uses nothing up has a pebble. */
    private static ItemStack next(Player player) {
        for (InteractionHand hand : new InteractionHand[] {InteractionHand.OFF_HAND, InteractionHand.MAIN_HAND}) {
            if (shoots(player.getItemInHand(hand))) {
                return player.getItemInHand(hand);
            }
        }
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (shoots(player.getInventory().getItem(slot))) {
                return player.getInventory().getItem(slot);
            }
        }
        return player.hasInfiniteMaterials() ? new ItemStack(ModItems.COMPOUND_PEBBLE.get()) : ItemStack.EMPTY;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (next(player).isEmpty()) {
            return InteractionResultHolder.fail(held);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(held);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity shooter, int left) {
        float drawn = PebbleFlight.drawn(getUseDuration(stack, shooter) - left);
        if (!(shooter instanceof Player player) || !(level instanceof ServerLevel server) || drawn < LEAST) {
            return;
        }
        ItemStack shot = next(player);
        if (shot.isEmpty()) {
            return;
        }
        server.addFreshEntity(new ShotPebble(server, player, shot, PebbleFlight.speed(drawn), player.hasInfiniteMaterials()));
        shot.consume(1, player);
        server.playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.SLINGSHOT_SHOT.get(), SoundSource.PLAYERS, 1, 0.85F + 0.3F * drawn);
        player.awardStat(Stats.ITEM_USED.get(this));
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return HELD_AT_MOST;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId(stack) + ".hint").withStyle(ChatFormatting.GRAY));
    }
}
