package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Crumbs of the ore that fall between the prongs of every Resonance Crusher at work near the player: the game's own particles of
 * an item, so its slider for particles has a say in them, and they wear what the ore wears in a resource pack.
 *
 * <p>Cost: a look at the crushers the client knows each tick, and one to three particles a tick for each that works within
 * {@link #NEAR} blocks; the game draws none farther off.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
public final class CrusherCrumbs {
    private static final double NEAR = 32;

    private CrusherCrumbs() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.isPaused() || !level.tickRateManager().runsNormally()) {
            return;
        }
        Vec3 eye = minecraft.gameRenderer.getMainCamera().getPosition();
        for (ResonanceCrusherBlockEntity crusher : MultiblockControllerBlockEntity.clientControllers(level, ResonanceCrusherBlockEntity.class)) {
            BlockPos[] gap = crusher.isLit() ? crusher.gap() : null;
            if (gap == null || AABB.encapsulatingFullBlocks(gap[0], gap[1]).distanceToSqr(eye) > NEAR * NEAR) {
                continue;
            }
            ItemStack ore = crusher.crushing();
            if (ore.isEmpty()) {
                continue;
            }
            ItemParticleOption crumb = new ItemParticleOption(ParticleTypes.ITEM, ore);
            float due = ResonanceCrusherBlockEntity.crumbsATick(crusher.stop());
            for (; due > 0 && (due >= 1 || level.random.nextFloat() < due); due--) {
                Vec3 from = ResonanceCrusherBlockEntity.crumb(gap, level.random);
                level.addParticle(crumb, from.x, from.y, from.z, 0, 0, 0);
            }
        }
    }
}
