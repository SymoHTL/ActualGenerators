package dev.symo.actualgenerators.compat.ae2;

import appeng.api.AECapabilities;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/**
 * Applied Energistics 2, when it is installed: a pad is a crafting machine to a pattern provider
 * ({@link PadCraftingMachine}). Loaded only behind {@code ModList.isLoaded("ae2")}, so nothing of
 * AE2 is touched without it; the gate is {@code ./gradlew runGameTestServer -Pbare}.
 */
public final class Ae2Compat {
    private Ae2Compat() {
    }

    public static void init(IEventBus modEventBus) {
        modEventBus.addListener(Ae2Compat::registerCapabilities);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(AECapabilities.CRAFTING_MACHINE, ModBlockEntities.LOGIC_PAD.get(), (padBlock, side) -> {
            PadFace pad = side == null ? null : padBlock.face(side);
            return pad == null ? null : new PadCraftingMachine(pad);
        });
    }
}
