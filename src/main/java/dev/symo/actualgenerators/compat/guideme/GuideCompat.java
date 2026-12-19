package dev.symo.actualgenerators.compat.guideme;

import dev.symo.actualgenerators.ActualGenerators;
import guideme.GuidesCommon;
import guideme.PageAnchor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * The one call the mod makes into GuideME: a window's Guide tab opens the page on what the
 * window is for. The guide itself is data and needs none of this.
 *
 * <p>Asked for only behind {@code ModList.isLoaded("guideme")} and only by a screen, so a game
 * without GuideME never loads this class. GuideME keeps the screen it was opened over and goes
 * back to it when the guide is shut, so the window is still there.
 */
public final class GuideCompat {
    /** The guide of {@code assets/actualgenerators/guideme_guides/guide.json}. */
    private static final ResourceLocation GUIDE =
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "guide");

    private GuideCompat() {
    }

    /** Opens the guide at {@code page}, a file name of the guide's folder. */
    public static void open(Player player, String page) {
        GuidesCommon.openGuide(player, GUIDE,
                PageAnchor.page(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, page)));
    }
}
