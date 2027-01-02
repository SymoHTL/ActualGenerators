package dev.symo.actualgenerators.processing;

import net.minecraft.util.StringRepresentable;

/** What a blast furnace is set to: its own recipes, or what any furnace smelts. */
public enum BlastMode implements StringRepresentable {
    ALLOYS("alloys"),
    SMELTING("smelting");

    private final String word;

    BlastMode(String word) {
        this.word = word;
    }

    public BlastMode other() {
        return this == ALLOYS ? SMELTING : ALLOYS;
    }

    /** The mode of this word; a furnace saved before it had one makes alloys. */
    static BlastMode of(String word) {
        return SMELTING.word.equals(word) ? SMELTING : ALLOYS;
    }

    @Override
    public String getSerializedName() {
        return word;
    }
}
