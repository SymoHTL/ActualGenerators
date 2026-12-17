package dev.symo.actualgenerators.generator;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.registry.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;

/**
 * Corium in the world. It burns whatever lives and stands in it, ten times as hard as lava as
 * shipped ({@code corium.damagePerHit}), and does nothing else of lava's: it lights no block,
 * it does not meet water, and what is dropped into it stays (Symo, 2026-12-17: "can we make
 * corium do like 10x the damage lava does? (still fire damange no fire spreading and no lava x
 * water behaviour jsut damange)").
 *
 * <p>The game hurts by lava only what stands in the lava fluid TYPE, which Corium is not, so
 * until this class Corium hurt nothing. The hit is lava's own: the lava damage source (fire
 * damage, so Fire Resistance and fire-immune mobs take none), fifteen seconds alight, and the
 * game's half second between two hits.
 *
 * <p>Cost: nothing while nothing stands in it. The game calls this for every block a moving
 * entity overlaps, and it is one map lookup (the height of Corium the entity stands in, which
 * the game keeps for every fluid type) for each Corium block a living thing touches a tick.
 */
public class CoriumBlock extends LiquidBlock {
    /** How long lava leaves what it touched alight, in seconds. */
    private static final float ALIGHT_SECONDS = 15.0F;

    public CoriumBlock(FlowingFluid fluid, Properties properties) {
        super(fluid, properties);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (level.isClientSide || !(entity instanceof LivingEntity living) || living.fireImmune()
                || !living.isInFluidType(ModFluids.CORIUM_TYPE.get())) {
            return;
        }
        int damage = ServerConfig.coriumDamage();
        if (damage <= 0) {
            return;
        }
        living.igniteForSeconds(ALIGHT_SECONDS);
        if (living.hurt(level.damageSources().lava(), damage)) {
            living.playSound(SoundEvents.GENERIC_BURN, 0.4F, 2.0F + level.random.nextFloat() * 0.4F);
        }
    }
}
