package dev.symo.actualgenerators.compat.ae2;

import appeng.api.AECapabilities;
import dev.symo.actualgenerators.compat.Doors;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.SystemStores;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/**
 * Applied Energistics 2, when it is installed: a pad is a crafting machine to a pattern provider
 * ({@link PadCraftingMachine}), a pad on an ME Interface works on the whole ME system ({@link MeSystems}), and a Config Card is
 * linked to one ({@link MeCardLinks}). A Storage Bus is told of a store of ours in longs ({@link StoreInLongs}). Loaded only behind {@code ModList.isLoaded("ae2")}, so nothing of
 * AE2 is touched without it; the gate is {@code ./gradlew runGameTestServer -Pbare}.
 */
public final class Ae2Compat {
    private Ae2Compat() {
    }

    public static void init(IEventBus modEventBus) {
        modEventBus.addListener(Ae2Compat::registerCapabilities);
        SystemStores.ask(new MeSystems());
    }

    /** A Config Card is linked to an ME system in a Wireless Access Point ({@link MeCardLinks}): asked when AE2 stands. */
    public static void linkCards() {
        MeCardLinks.init();
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        Doors.ask("ae2", () -> event.registerBlockEntity(AECapabilities.CRAFTING_MACHINE, ModBlockEntities.LOGIC_PAD.get(), (padBlock, side) -> {
            PadFace pad = side == null ? null : padBlock.face(side);
            return pad == null ? null : new PadCraftingMachine(pad);
        }));
        Doors.ask("ae2", () -> {
            event.registerBlockEntity(AECapabilities.ME_STORAGE, ModBlockEntities.HATCH.get(), StoreInLongs::at);
            event.registerBlockEntity(AECapabilities.ME_STORAGE, ModBlockEntities.DEPOT.get(), StoreInLongs::at);
            event.registerBlockEntity(AECapabilities.ME_STORAGE, ModBlockEntities.STRATUM_TANK.get(), StoreInLongs::at);
        });
    }
}
