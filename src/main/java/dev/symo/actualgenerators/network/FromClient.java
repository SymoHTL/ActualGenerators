package dev.symo.actualgenerators.network;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.nbt.CollectionTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.SnbtPrinterTagVisitor;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;

/**
 * What the server keeps of a thing a client sent, as far as its shape goes: an item with any
 * components at all, written into a Filter or pasted from the clipboard. The game reads a save no
 * deeper than 512, so what comes in at that depth is saved a few levels deeper and never read again;
 * a name made of names is taken apart anew each frame by everybody who looks at it. Such things are
 * no player's, and nothing of them is kept.
 */
public final class FromClient {
    /** The most levels one inside the other; an item in a box in a box needs about twenty. */
    public static final int DEEPEST = 64;
    /** The most one entry's picture may weigh, as {@link CompoundTag#sizeInBytes} counts: a tool with everything on it weighs three thousand. */
    public static final int MOST = 1 << 15;
    /** How many names made of other names, and how many places for them, a thing may have in all. */
    private static final int MOST_NAMES = 8;
    private static final String NAME_OF_NAMES = "translate";
    private static final SimpleCommandExceptionType TOO_DEEP =
            new SimpleCommandExceptionType(Component.translatable("gui.actualgenerators.filter.entry.data.too_deep"));

    private FromClient() {
    }

    /** Whether the server may keep it: not too deep, not too heavy, and no name that grows as it is read. */
    public static boolean isSound(Tag tag) {
        return isShallow(tag) && tag.sizeInBytes() <= MOST && isReadable(tag);
    }

    /** Whether nothing in it is too deep, a text that holds another structure included. */
    public static boolean isShallow(Tag tag) {
        return isShallow(tag, DEEPEST);
    }

    private static boolean isShallow(Tag tag, int left) {
        if (left <= 0) {
            return false;
        }
        switch (tag) {
            case CompoundTag compound -> {
                for (String key : compound.getAllKeys()) {
                    Tag inside = compound.get(key);
                    if (inside != null && !isShallow(inside, left - 1)) {
                        return false;
                    }
                }
            }
            case CollectionTag<?> list -> {
                for (Tag inside : list) {
                    if (!isShallow(inside, left - 1)) {
                        return false;
                    }
                }
            }
            case StringTag text -> {
                return isShallow(text.getAsString());
            }
            default -> {
            }
        }
        return true;
    }

    /** A typed or pasted text as data. The game's own reader goes a call deeper for every bracket, so that is asked before it. */
    public static CompoundTag read(String text) throws CommandSyntaxException {
        if (!isShallow(text)) {
            throw TOO_DEEP.create();
        }
        return TagParser.parseTag(text);
    }

    /** Data as a text to read and to change, a line each, which {@link #read} makes the same data of. */
    public static String write(Tag tag) {
        return new SnbtPrinterTagVisitor().visit(tag);
    }

    /** The same of a text before anything reads it: how deep its brackets go, those in quotes left out. */
    public static boolean isShallow(String text) {
        int depth = 0;
        char quote = 0;
        for (int index = 0; index < text.length(); index++) {
            char at = text.charAt(index);
            if (quote != 0) {
                if (at == '\\') {
                    index++;
                } else if (at == quote) {
                    quote = 0;
                }
                continue;
            }
            switch (at) {
                case '"', '\'' -> quote = at;
                case '{', '[' -> depth++;
                case '}', ']' -> depth--;
                default -> {
                }
            }
            if (depth > DEEPEST) {
                return false;
            }
        }
        return true;
    }

    private static boolean isReadable(Tag tag) {
        int[] found = new int[2];
        count(tag, found);
        return found[0] <= MOST_NAMES && (found[0] == 0 || found[1] <= MOST_NAMES);
    }

    /** How many names made of other names there are, and how many places such a name has for others. */
    private static void count(Tag tag, int[] found) {
        switch (tag) {
            case CompoundTag compound -> compound.getAllKeys().forEach(key -> {
                Tag inside = compound.get(key);
                if (inside != null) {
                    count(inside, found);
                }
            });
            case CollectionTag<?> list -> list.forEach(inside -> count(inside, found));
            case StringTag text -> {
                String said = text.getAsString();
                int names = 0;
                for (int at = said.indexOf(NAME_OF_NAMES); at >= 0; at = said.indexOf(NAME_OF_NAMES, at + 1)) {
                    names++;
                }
                if (names > 0) {
                    found[0] += names;
                    found[1] += (int) said.chars().filter(each -> each == '%').count();
                }
            }
            default -> {
            }
        }
    }
}
