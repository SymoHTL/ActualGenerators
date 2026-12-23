package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** What a player hears when a press puts a pad or an injector on a network, or takes it off one. */
public final class LinkSound {
    private static final float VOLUME = 0.6F;

    private LinkSound() {
    }

    /** Nothing is heard of a press that changed nothing. */
    public static void answer(ServerLevel level, BlockPos pos, @Nullable UUID before, @Nullable UUID after) {
        if (after == null ? before != null : !after.equals(before)) {
            level.playSound(null, pos, (after == null ? ModSounds.TOOL_UNLINK : ModSounds.TOOL_LINK).get(),
                    SoundSource.BLOCKS, VOLUME, 1.0F);
        }
    }
}
