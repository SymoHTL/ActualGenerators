package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.CarriedClock;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlimeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The Fins module: whatever slows a step, a stroke or the digging because of WHERE its wearer is does not. What they
 * do to themselves stays: sneaking, using an item, and what an effect does.
 *
 * <p>Water has numbers of the game's own for it, which the server sets. Everything else is taken out again on both sides at the
 * end of the tick it was put in, since the game has no number for it and the client is the one that moves its player.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
final class Fins {
    /** What the game makes of digging in the air. */
    private static final float IN_THE_AIR = 5;
    /** What lava leaves of a tick's speed, and what water leaves of it upwards. */
    private static final double LAVA = 0.5;
    private static final double WATER_UP = 0.8;
    /** What stone leaves of a tick's speed, and what a tick pushes in lava, where on stone it is all of the walker's speed. */
    private static final double STONE = 0.6 * 0.91;
    private static final float LAVA_PUSH = 0.02F;
    /**
     * What a slime block leaves of a step ({@code SlimeBlock.stepOn}), and for how much worse one pushes off from it than from stone.
     * It also throws whoever walks on it a hair up, and there they push off worse still: so they are held down ({@link #REST}).
     */
    private static final double SLIME = (0.4 + 0.2 * 0.0784) * 0.8 * 0.91 / (1 - (1 - 0.6 * 0.91) * 0.6 * 0.6 * 0.6 / (0.8 * 0.8 * 0.8));
    /** What the fall of a tick makes of whoever stands. */
    private static final double REST = -0.0784;
    private static final ResourceLocation FROST = ResourceLocation.withDefaultNamespace("powder_snow");

    private Fins() {
    }

    static void refresh(ServerPlayer player) {
        ArcSuit.set(player, Attributes.WATER_MOVEMENT_EFFICIENCY, ArcSuit.works(player, GearModule.FINS) ? 1 : 0, AttributeModifier.Operation.ADD_VALUE);
        swims(player);
    }

    /** Faster than the game's own stroke, and only for a stroke: whoever walks on the ground of a lake goes as on land. */
    private static void swims(ServerPlayer player) {
        ArcSuit.set(player, NeoForgeMod.SWIM_SPEED, player.isSwimming() && ArcSuit.works(player, GearModule.FINS) ? GearStats.finsSpeed() : 0,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    }

    /** Whether they took something away in the last second. */
    static boolean isBusy(ServerPlayer player) {
        Wearer wearer = Wearer.known(player);
        return wearer != null && CarriedClock.now(player) - wearer.finsAt < ArcSuit.PASS_TICKS;
    }

    private static void did(Player player) {
        if (player instanceof ServerPlayer server) {
            Wearer.of(server).finsAt = CarriedClock.now(server);
        }
    }

    @SubscribeEvent
    static void onDig(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        boolean inTheAir = !player.onGround();
        double water = player.isEyeInFluid(FluidTags.WATER) ? player.getAttributeValue(Attributes.SUBMERGED_MINING_SPEED) : 1;
        if ((inTheAir || water < 1) && ArcSuit.works(player, GearModule.FINS)) {
            event.setNewSpeed((float) (event.getNewSpeed() * (inTheAir ? IN_THE_AIR : 1) / (water > 0 && water < 1 ? water : 1)));
            did(player);
        }
    }

    /** Every tick of every player, so what they wear is asked first, and the module only where something slows. */
    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!(player.getItemBySlot(EquipmentSlot.LEGS).getItem() instanceof ArcSuitItem) || player.level().isClientSide && !player.isLocalPlayer()) {
            return;
        }
        if (player instanceof ServerPlayer server) {
            swims(server);
        }
        boolean stuck = player.stuckSpeedMultiplier.lengthSqr() > 0;
        boolean free = player.getAbilities().flying || player.isPassenger();
        boolean lava = !free && player.isInLava();
        boolean frozen = player.getTicksFrozen() > 0;
        double ground = free ? 1 : ground(player);
        if ((stuck || lava || frozen || ground < 1 || player.isInWater()) && ArcSuit.works(player, GearModule.FINS)) {
            player.stuckSpeedMultiplier = Vec3.ZERO;
            AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
            if (frozen && speed != null) {
                speed.removeModifier(FROST);
            }
            if (lava || ground < 1) {
                boolean rises = lava && player.getFluidHeight(FluidTags.LAVA) > player.getFluidJumpThreshold() && player.getDeltaMovement().y > 0;
                double across = (lava ? STONE / LAVA : 1) / ground;
                Vec3 way = player.getDeltaMovement().multiply(across, rises ? WATER_UP / LAVA : 1, across);
                player.setDeltaMovement(way.x, onSlime(player) && Math.abs(way.y) < -REST ? REST : way.y, way.z);
                if (lava) {
                    // Lava only lets go more slowly to make up for its weak push, and a pace held up by that takes a second to get to
                    // and slides on for blocks. So the push the next tick is short of is given here, by the keys as they are held.
                    player.moveRelative(Math.max(0, player.getSpeed() - LAVA_PUSH), new Vec3(player.xxa, 0, player.zza));
                }
            }
            if (player.isSwimming() || player.getKnownMovement().horizontalDistanceSqr() > ArcSuit.STANDS) {
                did(player);
            }
        }
    }

    /** What the ground leaves of a step, as the game asks it ({@code Entity.getBlockSpeedFactor}): soul sand and honey 0.4. A road that makes faster is left alone. */
    private static double ground(Player player) {
        if (player.isFallFlying()) {
            return 1;
        }
        BlockState in = player.getInBlockState();
        float factor = in.getBlock().getSpeedFactor();
        BlockState on = player.level().getBlockState(player.getBlockPosBelowThatAffectsMyMovement());
        if (factor == 1 && !in.is(Blocks.WATER) && !in.is(Blocks.BUBBLE_COLUMN)) {
            factor = on.getBlock().getSpeedFactor();
        }
        double left = Mth.lerp(player.getAttributeValue(Attributes.MOVEMENT_EFFICIENCY), factor, 1);
        left *= onSlime(player) ? SLIME : 1;
        return left > 0 && left < 1 ? left : 1;
    }

    private static boolean onSlime(Player player) {
        return player.onGround() && !player.isSteppingCarefully() && player.level().getBlockState(player.getOnPos()).getBlock() instanceof SlimeBlock;
    }
}
