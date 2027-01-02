package dev.symo.actualgenerators.world;

import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * An arc of our own, out of an Arc Caster or an Arc Pylon. To the game it is lightning like any other. The Arc Suit, which
 * lightning does nothing to, tells it by this class and lets it through ({@code LightningGuard}).
 */
public class ArcDamage extends DamageSource {
    public ArcDamage(Holder<DamageType> lightning, @Nullable Entity from, @Nullable Entity by) {
        super(lightning, from, by);
    }
}
