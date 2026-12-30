package dev.symo.actualgenerators;

import dev.symo.actualgenerators.compat.advancedrocketry.AdvancedRocketryCompat;
import dev.symo.actualgenerators.compat.ae2.Ae2Compat;
import dev.symo.actualgenerators.compat.ftbteams.FtbTeamsCompat;
import dev.symo.actualgenerators.compat.immersiveengineering.IeCompat;
import dev.symo.actualgenerators.compat.mekanism.MekanismCompat;
import dev.symo.actualgenerators.compat.mi.MiCompat;
import dev.symo.actualgenerators.compat.nuclearcraft.NuclearCraftCompat;
import dev.symo.actualgenerators.compat.oritech.OritechCompat;
import dev.symo.actualgenerators.compat.refinedstorage.RefinedStorageCompat;
import dev.symo.actualgenerators.config.ClientConfig;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.registry.ModArmorMaterials;
import dev.symo.actualgenerators.registry.ModAttachments;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModCreativeTabs;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModMenus;
import dev.symo.actualgenerators.registry.ModOres;
import dev.symo.actualgenerators.registry.ModRecipes;
import dev.symo.actualgenerators.registry.ModSounds;
import com.mojang.logging.LogUtils;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import org.slf4j.Logger;

@Mod(ActualGenerators.MODID)
public class ActualGenerators {
    public static final String MODID = "actualgenerators";
    public static final Logger LOGGER = LogUtils.getLogger();

    // FML injects the mod event bus and the mod container based on the parameter types.
    public ActualGenerators(IEventBus modEventBus, ModContainer modContainer) {
        // The ores add themselves to the block and item registers below, so they load first.
        ModOres.init();
        ModFluids.register(modEventBus);
        ModSounds.register(modEventBus);
        ModBlocks.register(modEventBus);
        ModArmorMaterials.register(modEventBus);
        ModItems.register(modEventBus);
        ModBlockEntities.register(modEventBus);
        ModDataComponents.register(modEventBus);
        ModAttachments.register(modEventBus);
        ModMenus.register(modEventBus);
        ModRecipes.register(modEventBus);
        ModCreativeTabs.register(modEventBus);

        modContainer.registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC);
        modContainer.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);

        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(ModBlockEntities::registerCapabilities);
        modEventBus.addListener(ModItems::registerCapabilities);
        // A pattern provider pushes a pattern whole into a pad (compat/ae2); AE2 is never needed.
        if (ModList.get().isLoaded("ae2")) {
            Ae2Compat.init(modEventBus);
        }
        // Its chemicals are a kind the pads carry (compat/mekanism).
        if (ModList.get().isLoaded("mekanism")) {
            MekanismCompat.init(modEventBus);
        }
        modEventBus.addListener(ActualGenerators::onConfigLoad);
        modEventBus.addListener(ActualGenerators::onConfigReload);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        LOGGER.info("{} common setup", MODID);
        event.enqueueWork(ModItems::pourFromDispensers);
        event.enqueueWork(ActualGenerators::askOtherMods);
    }

    /**
     * Whatever calls into another mod waits until every mod has been made. The loader makes them all at the same time, and Refined
     * Storage stops the game when it is asked for something before its own turn. In the constructor above stands only what listens
     * to our own bus.
     */
    private static void askOtherMods() {
        // A pad on an Interface of theirs works on their whole storage (compat/refinedstorage).
        if (ModList.get().isLoaded("refinedstorage")) {
            RefinedStorageCompat.init();
        }
        // Who is in whose team, for a network set to its owner's (compat/ftbteams).
        if (ModList.get().isLoaded("ftbteams")) {
            FtbTeamsCompat.init();
        }
        // The ports of one multiblock of theirs are one machine to such a pattern (compat/StructurePorts).
        if (ModList.get().isLoaded("modern_industrialization")) {
            MiCompat.init();
        }
        if (ModList.get().isLoaded("immersiveengineering")) {
            IeCompat.init();
        }
        if (ModList.get().isLoaded("oritech")) {
            OritechCompat.init();
        }
        if (ModList.get().isLoaded("nuclearcraft")) {
            NuclearCraftCompat.init();
        }
        if (ModList.get().isLoaded("adv_rocketry")) {
            AdvancedRocketryCompat.init();
        }
    }

    private static void onConfigLoad(final ModConfigEvent.Loading event) {
        ServerConfig.invalidate();
    }

    private static void onConfigReload(final ModConfigEvent.Reloading event) {
        ServerConfig.invalidate();
    }

    @EventBusSubscriber(modid = MODID, value = Dist.CLIENT)
    public static class ClientModEvents {
        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            LOGGER.info("{} client setup", MODID);
        }
    }
}
