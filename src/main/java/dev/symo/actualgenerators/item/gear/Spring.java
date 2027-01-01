package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.ActualGenerators;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;

/**
 * The Spring module: a higher jump, as high as its slider says. A crouched jump is the game's own.
 *
 * <p>Heights are in tenths of a block one can jump on to. The game's own jump is good for one block and rises a quarter more,
 * and so does every other here.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public final class Spring {
    /** The game's own jump, where the slider begins. */
    public static final int OWN = 10;
    /** What boots nobody has set jump. */
    static final int UNSAID = 20;
    private static final double OVER = 0.25;
    /** What a tick does to whoever is in the air, in the Overworld. */
    private static final double GRAVITY = 0.08;
    /** Where next to nothing pulls down a leap has no top. */
    private static final double LEAST_GRAVITY = 0.005;
    private static final double DRAG = 0.98;
    /** How fast the game's own jump leaves the ground, wherever that is. */
    private static final double OWN_SPEED = speedFor(1 + OVER, GRAVITY);

    private Spring() {
    }

    /** The client jumps, and the server hears of it once the player leaves the ground: both ask here, the server is paid. */
    @SubscribeEvent
    static void onJump(LivingEvent.LivingJumpEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        Wearer known = player instanceof ServerPlayer server ? Wearer.known(server) : null;
        if (known != null) {
            known.leapt = 0;
        }
        if (player.isShiftKeyDown() || !ArcSuit.works(player, GearModule.SPRING)) {
            return;
        }
        double more = (ArcSuitItem.springHeight(player.getItemBySlot(EquipmentSlot.FEET)) - OWN) / 10.0;
        ItemStack chest = ArcSuit.chestOf(player);
        long fe = (long) Math.ceil(GearPower.cost(chest, GearCost.LEAP) * more);
        if (more <= 0 || !GearPower.canPay(player, chest, fe)) {
            return;
        }
        double gravity = Math.max(player.getGravity(), LEAST_GRAVITY);
        player.setDeltaMovement(player.getDeltaMovement().add(0, speedFor(rise(OWN_SPEED, gravity) + more, gravity) - OWN_SPEED, 0));
        if (player instanceof ServerPlayer server) {
            GearPower.pay(server, chest, fe);
            Wearer.of(server).leapt = more;
        }
    }

    /** How many blocks one rises who leaves the ground as fast as that. */
    private static double rise(double speed, double gravity) {
        double rises = 0;
        for (double now = speed; now > 0; now = (now - gravity) * DRAG) {
            rises += now;
        }
        return rises;
    }

    /** How fast one has to leave the ground to rise this many blocks. */
    private static double speedFor(double blocks, double gravity) {
        double slow = 0;
        double fast = 1 + blocks;
        for (int halving = 0; halving < 30; halving++) {
            double speed = (slow + fast) / 2;
            if (rise(speed, gravity) < blocks) {
                slow = speed;
            } else {
                fast = speed;
            }
        }
        return fast;
    }

    /** Down again from a jump: what the Spring added to it does not count as a fall. Before the Damper, so that it takes nothing for it. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onFall(LivingFallEvent event) {
        Wearer wearer = event.getEntity() instanceof ServerPlayer player ? Wearer.known(player) : null;
        if (wearer != null && wearer.leapt > 0) {
            event.setDistance((float) Math.max(0, event.getDistance() - wearer.leapt));
            wearer.leapt = 0;
        }
    }

    /** Once a second: whoever came down in water, or flew off, is in that jump no more. */
    static void pass(ServerPlayer player) {
        Wearer wearer = Wearer.known(player);
        if (wearer != null && (player.onGround() || player.isInWater() || player.getAbilities().flying)) {
            wearer.leapt = 0;
        }
    }
}
