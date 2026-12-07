package dev.symo.actualgenerators.machine.multiblock;

import dev.symo.actualgenerators.machine.IoMode;

/**
 * Which way a hatch goes: into the structure or out of it. One block per direction, so a wall
 * of hatches reads from across the room (Symo, 2026-09-09: "we dont know where input or output
 * is"); the two are crafted into each other. An open face of an input hatch lets things in and
 * nothing out, and the other way round.
 */
public enum HatchDirection {
    INPUT("input", IoMode.INPUT),
    OUTPUT("output", IoMode.OUTPUT);

    private final String id;
    private final IoMode mode;

    HatchDirection(String id, IoMode mode) {
        this.id = id;
        this.mode = mode;
    }

    /** The word in the block's id and its texture's name. */
    public String id() {
        return id;
    }

    /** The one mode an open face of this hatch has. */
    public IoMode mode() {
        return mode;
    }

    public HatchDirection other() {
        return this == INPUT ? OUTPUT : INPUT;
    }
}
