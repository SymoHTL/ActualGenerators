package dev.symo.actualgenerators.network;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.menu.StratumTankMenu;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** What is in a Stratum Tank, for the player who has its window open: the heaviest first. */
public record TankFluidsPayload(int containerId, List<FluidStack> fluids) implements CustomPacketPayload {
    public static final Type<TankFluidsPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "tank_fluids"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TankFluidsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TankFluidsPayload::containerId,
            FluidStack.STREAM_CODEC.apply(ByteBufCodecs.list()), TankFluidsPayload::fluids,
            TankFluidsPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Applied on the client, and only to the window it was sent for. */
    public static void handle(TankFluidsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof StratumTankMenu menu && menu.containerId == payload.containerId()) {
                menu.setFluids(payload.fluids());
            }
        });
    }
}
