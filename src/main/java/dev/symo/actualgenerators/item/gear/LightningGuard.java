package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.world.ArcDamage;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityStruckByLightningEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Lightning and whoever wears a piece of the Arc Suit, any one of the four and with no charge in it: it does no damage, and a bolt
 * charges what is worn to the full. The arcs of our own tools are no such lightning ({@link ArcDamage}) and hurt as they always do.
 * Gates: {@code ArcSuitTests.lightningHurtsNoWearerAndChargesTheSuit}, {@code noOtherLightningHurtsAWearer},
 * {@code anArcCasterHurtsAWearer}, and a line in {@code ArcPylonTests.everythingStrikesWhateverLivesAndPlayersOnlyPlayers}.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
final class LightningGuard {
    private LightningGuard() {
    }

    private static boolean isSuit(ItemStack piece) {
        return piece.getItem() instanceof ArcSuitItem;
    }

    private static boolean wearsSome(Player player) {
        return player.getInventory().armor.stream().anyMatch(LightningGuard::isSuit);
    }

    /** A bolt strikes everybody near it in several ticks in a row: each of them is asked here. */
    @SubscribeEvent
    static void onBolt(EntityStruckByLightningEvent event) {
        if (!(event.getEntity() instanceof Player player) || !(player.level() instanceof ServerLevel level) || !wearsSome(player)) {
            return;
        }
        event.setCanceled(true);
        player.getInventory().armor.stream().filter(LightningGuard::isSuit).forEach(piece -> GearPower.charge(piece, Long.MAX_VALUE));
        if (player instanceof ServerPlayer wearer) {
            ArcSuit.refresh(wearer);
        }
        putOut(level, event.getLightning().blockPosition());
    }

    /**
     * A bolt lays fire up to one block around it right before it strikes, and that would burn whom it spared. Fire that burned there
     * before has nearly always aged, and stays; soul fire has no age and goes too.
     */
    private static void putOut(ServerLevel level, BlockPos struck) {
        for (BlockPos at : BlockPos.betweenClosed(struck.offset(-1, -1, -1), struck.offset(1, 1, 1))) {
            BlockState state = level.getBlockState(at);
            if (state.getBlock() instanceof BaseFireBlock && state.getOptionalValue(FireBlock.AGE).orElse(0) == 0) {
                level.removeBlock(at, false);
            }
        }
    }

    /** Lightning by its damage type, whatever sends it: another mod's spell or machine. */
    @SubscribeEvent
    static void onDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof Player player && !player.level().isClientSide && event.getSource().is(DamageTypeTags.IS_LIGHTNING)
                && !(event.getSource() instanceof ArcDamage) && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) && wearsSome(player)) {
            event.setCanceled(true);
        }
    }
}
