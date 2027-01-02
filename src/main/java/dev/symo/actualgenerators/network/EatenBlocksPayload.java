package dev.symo.actualgenerators.network;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.client.ClientHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/** A few of the blocks a black hole ate just now, for whoever sees them fly in. A picture and nothing else: a lost one changes nothing. */
public record EatenBlocksPayload(int hole, List<Eaten> blocks) implements CustomPacketPayload {
    public record Eaten(BlockPos pos, BlockState state) {
        private static final StreamCodec<RegistryFriendlyByteBuf, Eaten> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Eaten::pos, ByteBufCodecs.idMapper(Block.BLOCK_STATE_REGISTRY), Eaten::state, Eaten::new);
    }

    public static final Type<EatenBlocksPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "eaten_blocks"));

    public static final StreamCodec<RegistryFriendlyByteBuf, EatenBlocksPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, EatenBlocksPayload::hole, Eaten.STREAM_CODEC.apply(ByteBufCodecs.list()), EatenBlocksPayload::blocks,
            EatenBlocksPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Runs on the client only: this payload is never sent the other way. */
    public static void handle(EatenBlocksPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientHooks.showEatenBlocks(payload));
    }
}
