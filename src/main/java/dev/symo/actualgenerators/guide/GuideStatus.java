package dev.symo.actualgenerators.guide;

import dev.symo.actualgenerators.machine.Halt;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Why a machine stands still and what to do about it, for the "Troubleshooting" of a guide page: the very words the machine's
 * window and its tooltip use ({@link Halt}), so that nothing is written twice. {@code no_room} is a reason; where a machine has
 * words of its own for what to do, {@code no_room.hatch} names them. Gate: {@code GuideTests.everyReasonOfTheGuideIsOneAMachineGives}.
 *
 * @param reason the reason it names
 * @param title  what the window says
 * @param help   what to do about it
 */
public record GuideStatus(Halt reason, Component title, Component help) {
    private static final String KEYS = "gui.actualgenerators.halt.";

    /** The reasons of a list such as {@code "no_light, buffer_full"}. Throws an {@link IllegalArgumentException} that names a wrong one. */
    public static List<GuideStatus> of(String ids) {
        List<GuideStatus> all = new ArrayList<>();
        for (String id : ids.split(",")) {
            all.add(one(id.trim()));
        }
        return all;
    }

    private static GuideStatus one(String id) {
        int dot = id.indexOf('.');
        String title = KEYS + (dot < 0 ? id : id.substring(0, dot));
        String help = title + ".help" + (dot < 0 ? "" : id.substring(dot));
        for (Halt reason : Halt.values()) {
            if (reason.key().equals(title)) {
                if (!Language.getInstance().has(help)) {
                    throw new IllegalArgumentException("nothing says what to do about \"" + id + "\" (" + help + ")");
                }
                // One title has a number in it, which no page can know, and what has to collide faster or slower has its speed in the sentence.
                return new GuideStatus(reason, Component.translatable(title, "..."),
                        Component.translatable(help, Component.translatable("gui.actualgenerators.collider.tev", "...")));
            }
        }
        throw new IllegalArgumentException("no machine gives the reason \"" + id + "\"");
    }
}
