package dev.symo.actualgenerators.network;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.menu.CraftingAddOnMenu;
import dev.symo.actualgenerators.storage.CraftingGrid.Look;
import dev.symo.actualgenerators.storage.CraftingGrid.State;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/** What is marked in the crafting grid of the player who has it open, what is missing and what comes of it: sent when it is another than before. */
public record CraftingGridPayload(int containerId, Look look) implements CustomPacketPayload {
    public static final Type<CraftingGridPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "crafting_grid"));

    private static final StreamCodec<RegistryFriendlyByteBuf, List<ItemStack>> STACKS = ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list());
    private static final StreamCodec<RegistryFriendlyByteBuf, List<Integer>> NUMBERS = ByteBufCodecs.VAR_INT.<RegistryFriendlyByteBuf>cast().apply(ByteBufCodecs.list());

    public static final StreamCodec<RegistryFriendlyByteBuf, CraftingGridPayload> STREAM_CODEC = StreamCodec.of(CraftingGridPayload::write, CraftingGridPayload::read);

    private static void write(RegistryFriendlyByteBuf buffer, CraftingGridPayload payload) {
        Look look = payload.look;
        buffer.writeVarInt(payload.containerId);
        STACKS.encode(buffer, look.shown());
        NUMBERS.encode(buffer, look.missing());
        buffer.writeVarInt(look.anyOf());
        STACKS.encode(buffer, look.results());
        buffer.writeVarInt(look.picked());
        buffer.writeVarInt(look.state().ordinal());
        buffer.writeVarLong(look.enough());
        buffer.writeBoolean(look.depotFirst());
        buffer.writeBoolean(look.intoInventory());
    }

    private static CraftingGridPayload read(RegistryFriendlyByteBuf buffer) {
        int containerId = buffer.readVarInt();
        List<ItemStack> shown = STACKS.decode(buffer);
        List<Integer> missing = NUMBERS.decode(buffer);
        int anyOf = buffer.readVarInt();
        List<ItemStack> results = STACKS.decode(buffer);
        int picked = buffer.readVarInt();
        State state = State.values()[buffer.readVarInt()];
        return new CraftingGridPayload(containerId, new Look(shown, missing, anyOf, results, picked, state, buffer.readVarLong(), buffer.readBoolean(), buffer.readBoolean()));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Applied on the client, and only to the window it was sent for. */
    public static void handle(CraftingGridPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof CraftingAddOnMenu menu && menu.containerId == payload.containerId()) {
                menu.setLook(payload.look());
            }
        });
    }
}
