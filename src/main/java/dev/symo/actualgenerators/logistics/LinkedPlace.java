package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.menu.WindowAnswer;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * What a window about a network was opened at: a pad, by its block and the side it is on, or an Energy Injector, with
 * no side. Every question about it is asked of the world as it is now, since either may be gone by then.
 */
public record LinkedPlace(BlockPos pos, @Nullable Direction face) {
    public static final StreamCodec<ByteBuf, LinkedPlace> STREAM_CODEC = StreamCodec.of(
            (buffer, place) -> {
                BlockPos.STREAM_CODEC.encode(buffer, place.pos);
                buffer.writeByte(place.face == null ? -1 : place.face.get3DDataValue());
            },
            buffer -> {
                BlockPos pos = BlockPos.STREAM_CODEC.decode(buffer);
                byte face = buffer.readByte();
                return new LinkedPlace(pos, face < 0 ? null : Direction.from3DDataValue(face));
            });

    public @Nullable PadFace pad(Level level) {
        return face == null ? null : PadFace.at(level, pos, face);
    }

    public @Nullable EnergyInjectorBlockEntity injector(Level level) {
        return face != null ? null : LiveChunks.entityAt(level, pos, EnergyInjectorBlockEntity.class);
    }

    /** The network it is on now; null on none, and with nothing there. */
    public @Nullable UUID network(Level level) {
        PadFace pad = pad(level);
        EnergyInjectorBlockEntity injector = injector(level);
        return pad != null ? pad.networkId() : injector != null ? injector.networkId() : null;
    }

    /** Whether its network lets the player use it; they are told where it does not. With nothing there it is nobody's. */
    public boolean admits(ServerPlayer player) {
        PadFace pad = pad(player.level());
        EnergyInjectorBlockEntity injector = injector(player.level());
        return pad != null ? LinkNetworkManager.admits(player, pad) : injector == null || LinkNetworkManager.admits(player, injector);
    }

    /** Whether a window opened here stays open: the pad or the injector still stands, and the player by it. The server's to say. */
    public boolean isBy(Player player) {
        Level level = player.level();
        return player.canInteractWithBlock(pos, 4.0) && (level.isClientSide || pad(level) != null || injector(level) != null);
    }

    /**
     * Whether it is not this player's to move ({@link LinkNetworkManager#mayMove}); they are told so. A pad is everybody's who may
     * use its network.
     */
    public boolean refuses(ServerLevel level, Player by) {
        EnergyInjectorBlockEntity injector = injector(level);
        if (injector == null || LinkNetworkManager.get(level.getServer()).mayMove(injector, by)) {
            return false;
        }
        WindowAnswer.tell(by, WindowAnswer.NOT_YOURS);
        return true;
    }

    /** Puts it on a network at a player's word, and lets it be heard. Nothing happens where it {@link #refuses} them. */
    public void join(ServerLevel level, UUID network, Player by) {
        if (refuses(level, by)) {
            return;
        }
        change(level, (manager, pad) -> manager.join(pad, network, by), (manager, injector) -> {
            manager.joinInjector(injector, network, by);
            if (injector.fitting().unbound() && manager.hasOtherCard(injector.networkId(), injector.globalPos())) {
                // It goes on: the card that does nothing now is the player's to take out.
                by.displayClientMessage(Component.translatable("item.actualgenerators.unbound_link_card.taken").withStyle(ChatFormatting.RED), true);
            }
        });
    }

    /** Takes it off its network at a player's word, and lets that be heard. Nothing happens where it {@link #refuses} them. */
    public void leave(ServerLevel level, Player by) {
        if (refuses(level, by)) {
            return;
        }
        change(level, LinkNetworkManager::leave, LinkNetworkManager::leaveInjector);
    }

    private interface Change<T> {
        void on(LinkNetworkManager manager, T linked);
    }

    private void change(ServerLevel level, Change<PadFace> ofPad, Change<EnergyInjectorBlockEntity> ofInjector) {
        LinkNetworkManager manager = LinkNetworkManager.get(level.getServer());
        PadFace pad = pad(level);
        EnergyInjectorBlockEntity injector = injector(level);
        UUID before = network(level);
        if (pad != null) {
            ofPad.on(manager, pad);
        } else if (injector != null) {
            ofInjector.on(manager, injector);
        }
        LinkSound.answer(level, pos, before, network(level));
    }
}
