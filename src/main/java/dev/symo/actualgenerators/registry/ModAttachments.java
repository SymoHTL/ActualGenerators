package dev.symo.actualgenerators.registry;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.gear.UndyingRest;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** What is kept with a player and not with a thing they carry. A world saves each by its id. */
public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ActualGenerators.MODID);

    /** How long the Undying Module still rests for this player; a death that it did not prevent does not end it. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<UndyingRest>> UNDYING_REST =
            ATTACHMENT_TYPES.register("undying_rest", () -> AttachmentType.serializable(holder -> new UndyingRest((Player) holder)).copyOnDeath().build());

    private ModAttachments() {
    }

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
    }
}
