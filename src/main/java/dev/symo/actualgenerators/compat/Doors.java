package dev.symo.actualgenerators.compat;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;

/**
 * The way to every class here that calls into another mod: asked when that mod is in the game, and left out with a line in
 * the log when its version lacks what the class asks for. Our jar names no version of any of them, so the loader lets every
 * one through, and an error in the setup stops the whole game.
 */
public final class Doors {
    private static final Logger LOGGER = LogUtils.getLogger();

    private Doors() {
    }

    /**
     * @param door a lambda and no method reference: the class behind it is not to be touched before the mod is known to be there
     * @return whether the mod is there and has all that was asked for
     */
    public static boolean ask(String mod, Runnable door) {
        if (!ModList.get().isLoaded(mod)) {
            return false;
        }
        try {
            door.run();
            return true;
        } catch (LinkageError moved) {
            LOGGER.warn("{} is in this game in a version that lacks something asked of it: what works together with it is left out", mod, moved);
            return false;
        }
    }
}
