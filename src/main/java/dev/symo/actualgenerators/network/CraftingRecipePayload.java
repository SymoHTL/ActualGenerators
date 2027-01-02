package dev.symo.actualgenerators.network;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.menu.CraftingAddOnMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * "Mark what this recipe takes", from a recipe viewer: its id and nothing else. Which items lie where is the server's to
 * read out of its own recipe.
 */
public record CraftingRecipePayload(int containerId, ResourceLocation recipe) implements CustomPacketPayload {
    public static final Type<CraftingRecipePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "crafting_recipe"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CraftingRecipePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CraftingRecipePayload::containerId,
            ResourceLocation.STREAM_CODEC, CraftingRecipePayload::recipe,
            CraftingRecipePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Applied on the server, and only through the window the player has open. */
    public static void handle(CraftingRecipePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            CraftingAddOnMenu menu = ModNetwork.openWindow(context.player(), payload.containerId(), CraftingAddOnMenu.class);
            if (menu != null) {
                menu.markRecipe(payload.recipe());
            }
        });
    }
}
