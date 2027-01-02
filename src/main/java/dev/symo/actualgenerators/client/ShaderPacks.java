package dev.symo.actualgenerators.client;

import java.lang.reflect.Method;

/**
 * Whether a shader pack draws the world just now. It draws it its own way, into pictures of its own, and a shader of ours would be drawn
 * into nothing or over everything.
 *
 * <p>The mods that load such packs share one small interface for this question. It is asked by its name, so none of them has to be there.
 */
final class ShaderPacks {
    private static final Object API;
    private static final Method IN_USE;

    static {
        Object api = null;
        Method inUse = null;
        try {
            Class<?> type = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            api = type.getMethod("getInstance").invoke(null);
            inUse = type.getMethod("isShaderPackInUse");
        } catch (ReflectiveOperationException | LinkageError none) {
            // Nobody here loads shader packs.
        }
        API = api;
        IN_USE = inUse;
    }

    private ShaderPacks() {
    }

    static boolean inUse() {
        if (API == null || IN_USE == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(IN_USE.invoke(API));
        } catch (ReflectiveOperationException | RuntimeException failed) {
            return true;
        }
    }
}
