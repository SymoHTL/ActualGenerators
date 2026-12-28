package dev.symo.actualgenerators.network;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.client.ClientHooks;
import dev.symo.actualgenerators.menu.InventoryNewsText;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/**
 * What something of ours took out of the player's inventory and what came back into it, for the text over the hotbar that says so
 * ({@code menu/InventoryNews}). The items alone and never what is on them: a Filter can weigh half a megabyte.
 *
 * @param fell how many found no room and lie on the ground
 */
public record InventoryNewsPayload(Told taken, Told back, int fell) implements CustomPacketPayload {
    public static final Type<InventoryNewsPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "inventory_news"));

    /** @param name what an anvil named it, or empty for the item's own name */
    public record Kind(Item item, String name, int count) {
        /** As long as an anvil lets a name be; a command's may be longer. */
        private static final int LONGEST_NAME = 50;

        public static final StreamCodec<RegistryFriendlyByteBuf, Kind> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.registry(Registries.ITEM), Kind::item,
                ByteBufCodecs.stringUtf8(LONGEST_NAME), Kind::name,
                ByteBufCodecs.VAR_INT, Kind::count, Kind::new);

        public static String shortened(Component name) {
            return name.getString(LONGEST_NAME);
        }
    }

    /** @param more how many kinds there are besides those */
    public record Told(List<Kind> kinds, int more) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Told> STREAM_CODEC = StreamCodec.composite(
                Kind.STREAM_CODEC.apply(ByteBufCodecs.list(InventoryNewsText.MOST_KINDS)), Told::kinds,
                ByteBufCodecs.VAR_INT, Told::more, Told::new);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, InventoryNewsPayload> STREAM_CODEC = StreamCodec.composite(
            Told.STREAM_CODEC, InventoryNewsPayload::taken,
            Told.STREAM_CODEC, InventoryNewsPayload::back,
            ByteBufCodecs.VAR_INT, InventoryNewsPayload::fell, InventoryNewsPayload::new);

    public boolean isEmpty() {
        return taken.kinds().isEmpty() && back.kinds().isEmpty() && fell == 0;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Runs on the client only: this payload is never sent the other way. */
    public static void handle(InventoryNewsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientHooks.tellOfTheInventory(payload));
    }
}
