package dev.symo.actualgenerators.compat.guideme;

import dev.symo.actualgenerators.ActualGenerators;
import guideme.Guide;
import guideme.GuideItemSettings;
import guideme.GuidesCommon;
import guideme.PageAnchor;
import guideme.compiler.TagCompiler;
import guideme.indices.ItemIndex;
import guideme.scene.element.SceneElementTagCompiler;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

import java.util.List;
import java.util.Optional;

/**
 * The mod's guide, which GuideME shows: its pages are data ({@code assets/actualgenerators/guides}), and what GuideME has no
 * tag for is drawn by the classes of this package ({@code design/guide.md} lists the tags).
 *
 * <p>Asked for only behind {@code ModList.isLoaded("guideme")} and only on a client, so a game without GuideME never loads
 * a class of this package, and a server never does.
 */
public final class GuideCompat {
    private static final ResourceLocation GUIDE = id("guide");
    /** The space GuideME leaves below every block of a page. */
    static final int BELOW = 5;

    private GuideCompat() {
    }

    /** Tells GuideME of the guide; before the game reads its resources for the first time, since the pages are read with them. */
    public static void register() {
        Guide.builder(GUIDE)
                .folder("guides/" + ActualGenerators.MODID + "/guide")
                .itemSettings(new GuideItemSettings(Optional.of(Component.translatable("guide.actualgenerators.title")),
                        List.of(Component.translatable("guide.actualgenerators.tooltip")), Optional.empty()))
                .index(ItemIndex.class, new ItemSections())
                .extension(TagCompiler.EXTENSION_POINT, new NumberTag())
                .extension(TagCompiler.EXTENSION_POINT, new FactsTag())
                .extension(TagCompiler.EXTENSION_POINT, new StatusTag())
                .extension(TagCompiler.EXTENSION_POINT, new RecipesTag())
                .extension(TagCompiler.EXTENSION_POINT, new MultiblockTag())
                .extension(SceneElementTagCompiler.EXTENSION_POINT, new PadElement())
                .build();
    }

    /**
     * Opens the guide at {@code page}, a file of the guide's folder. GuideME keeps the screen it was opened over and goes back
     * to it when the guide is shut, so the window is still there.
     */
    public static void open(Player player, String page) {
        GuidesCommon.openGuide(player, GUIDE, PageAnchor.page(id(page)));
    }

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, path);
    }
}
