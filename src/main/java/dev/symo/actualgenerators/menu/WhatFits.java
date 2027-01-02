package dev.symo.actualgenerators.menu;

import net.minecraft.network.chat.Component;

import java.util.List;

/** What a box to type in takes, said at the box while it is red: a few texts that fit it. */
public enum WhatFits {
    NUMBER("number", "64", "4k", "3*64"),
    PRIORITY("whole", "5", "-2"),
    TICKS("ticks", "5", "3*20"),
    PERCENT("percent", "10", "50"),
    SLOTS("slots", "1-9", "1, 3, 5"),
    MOD("mod", "minecraft"),
    TAG("tag", "#c:ingots"),
    MOB("mob", "wither"),
    NAME("name", "*ingot*");

    private final String key;
    private final List<String> examples;

    WhatFits(String key, String... examples) {
        this.key = "gui.actualgenerators.fits." + key;
        this.examples = List.of(examples);
    }

    /** Every text it names; each one fits. */
    public List<String> examples() {
        return examples;
    }

    public Component line() {
        return Component.translatable(key, examples.toArray());
    }
}
