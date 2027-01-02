package dev.symo.actualgenerators.storage;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * In which form each kind of a Depot is shown to whatever reads its slots, a pipe, a pad or a storage system: the one people
 * work with ({@link ItemFamily#main}) until a player chooses another one, or all of them.
 *
 * <p>Kept by the names of the items, each kind by its main form, and only where it is not that one: a choice stays while there is
 * no Compression Add-on, and comes back with a mod that was away.
 */
public final class ShownForms {
    /** Every form in a slot of its own, each with what the larger ones have not counted. */
    public static final int ALL = -1;
    private static final String ALL_FORMS = "all";
    /** What a Config Card carries of them: so many texts at the most, each of fewer letters than one may have. */
    public static final int CARD_LINES = 16;
    private static final int CARD_LINE = 900;
    private static final String NEXT = " ";
    private static final String IS = "=";

    /** By name, so what is written of it is the same whoever chose first. */
    private final Map<ResourceLocation, String> chosen = new TreeMap<>();

    /** The form a kind is shown in, or {@link #ALL}. */
    int of(ItemFamily family) {
        String name = chosen.get(nameOf(family, family.main()));
        if (ALL_FORMS.equals(name)) {
            return ALL;
        }
        for (int form = 0; name != null && form < family.forms().size(); form++) {
            if (nameOf(family, form).toString().equals(name)) {
                return form;
            }
        }
        return family.main();
    }

    /** Whether it is another one than before. */
    boolean choose(ItemFamily family, int form) {
        if (of(family) == form) {
            return false;
        }
        ResourceLocation kind = nameOf(family, family.main());
        if (form == family.main()) {
            chosen.remove(kind);
        } else {
            chosen.put(kind, form == ALL ? ALL_FORMS : nameOf(family, form).toString());
        }
        return true;
    }

    /**
     * The one a click goes to: the main form, the larger ones, the smaller ones as a window lists them, then all of them, and round.
     *
     * @param step how many on, or back with a minus
     */
    public static int next(int shown, int step, int main, int forms) {
        int place = shown == ALL ? forms : shown >= main ? shown - main : forms - 1 - shown;
        int next = Math.floorMod(place + step, forms + 1);
        return next == forms ? ALL : ItemFamily.formAt(next, main, forms);
    }

    private static ResourceLocation nameOf(ItemFamily family, int form) {
        ItemStack one = family.forms().get(form);
        return BuiltInRegistries.ITEM.getKey(one.getItem());
    }

    // ------------------------------------------------------------------ save and card

    boolean isEmpty() {
        return chosen.isEmpty();
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        chosen.forEach((kind, form) -> tag.putString(kind.toString(), form));
        return tag;
    }

    void load(CompoundTag tag) {
        chosen.clear();
        for (String kind : tag.getAllKeys()) {
            if (tag.contains(kind, Tag.TAG_STRING)) {
                read(kind, tag.getString(kind));
            }
        }
    }

    /** Only what names something there could be: a save and a card are anybody's. */
    private void read(String kind, String form) {
        ResourceLocation named = ResourceLocation.tryParse(kind);
        if (named != null && (form.equals(ALL_FORMS) || ResourceLocation.tryParse(form) != null)) {
            chosen.put(named, form);
        }
    }

    /** All of it as texts a card carries; what goes past {@link #CARD_LINES} of them stays behind. */
    List<String> lines() {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (Map.Entry<ResourceLocation, String> each : chosen.entrySet()) {
            String said = each.getKey() + IS + each.getValue();
            if (!line.isEmpty() && line.length() + said.length() >= CARD_LINE) {
                lines.add(line.toString());
                line.setLength(0);
            }
            line.append(line.isEmpty() ? "" : NEXT).append(said);
        }
        if (!line.isEmpty()) {
            lines.add(line.toString());
        }
        return lines;
    }

    /** @param afresh whether what was chosen before is forgotten: the first of a card's texts */
    void read(String line, boolean afresh) {
        if (afresh) {
            chosen.clear();
        }
        for (String each : line.split(NEXT)) {
            int is = each.indexOf(IS);
            if (is > 0) {
                read(each.substring(0, is), each.substring(is + 1));
            }
        }
    }
}
