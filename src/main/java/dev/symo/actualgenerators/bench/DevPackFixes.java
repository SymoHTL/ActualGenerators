package dev.symo.actualgenerators.bench;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import org.slf4j.Logger;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * A dev client among the pack's mods (`runClient -Pcompat`, `runClient -Pbench`) gets a resource
 * pack from {@code src/devrun/resources} that names what those mods leave unnamed.
 *
 * <p>Jade checks every plugin setting for a translation the first time a title screen opens, in
 * a dev run only ({@code CommonProxy.isDevEnv()}), and throws when one is missing. Pipez 1.2.31
 * has none for {@code config.jade.plugin_pipez.pipe}: the first bench run crashed on Save and
 * Quit, and a compat client meets a title screen at launch. Supplying the name keeps Jade's check
 * running for every other mod's settings, ours included. Never in the jar (package bench,
 * {@code checkJarHasNoBenchWorld}); build.gradle sets the path only for those two runs.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
public final class DevPackFixes {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String PROPERTY = "actualgenerators.devresources";

    private DevPackFixes() {
    }

    @SubscribeEvent
    public static void addPack(AddPackFindersEvent event) {
        String root = System.getProperty(PROPERTY);
        if (root == null || event.getPackType() != PackType.CLIENT_RESOURCES) {
            return;
        }
        Path path = Path.of(root);
        if (!Files.isRegularFile(path.resolve("pack.mcmeta"))) {
            LOGGER.warn("dev run: no pack.mcmeta under {}, the pack's mods stay unnamed", path);
            return;
        }
        PackLocationInfo info = new PackLocationInfo("actualgenerators_devrun",
                Component.literal("Names the pack's mods leave out (dev runs)"), PackSource.BUILT_IN, Optional.empty());
        Pack pack = Pack.readMetaAndCreate(info, new PathPackResources.PathResourcesSupplier(path),
                PackType.CLIENT_RESOURCES, new PackSelectionConfig(true, Pack.Position.TOP, false));
        if (pack == null) {
            LOGGER.warn("dev run: the pack under {} did not read", path);
            return;
        }
        event.addRepositorySource(consumer -> consumer.accept(pack));
    }
}
