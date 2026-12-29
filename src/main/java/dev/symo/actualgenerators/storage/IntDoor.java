package dev.symo.actualgenerators.storage;

/**
 * What a store that counts in longs says through the game's handlers, which count in ints. Up to some two
 * billion it says what there is. Above that it says as much as fits, and leaves as much under the largest
 * int as there still is room for: whoever takes the one from the other to see whether anything goes in is
 * told so rightly. What goes in and out is counted by the store itself and is always exact.
 */
final class IntDoor {
    /** The most room that is told of beside an amount an int does not hold: more than one mover carries at once. */
    static final int SPARE = 1 << 24;

    private IntDoor() {
    }

    /** Whether it is said as it is, whatever room there is beside it. */
    static boolean fits(long held) {
        return held <= Integer.MAX_VALUE - SPARE;
    }

    /** How much is there. */
    static int held(long held, long room) {
        return fits(held) ? (int) held : (int) Math.min(held, Integer.MAX_VALUE - Math.min(room, SPARE));
    }

    /** How much there would be with every bit of the room used up. */
    static int most(long held, long room) {
        return (int) Math.min(Integer.MAX_VALUE, Math.min(Integer.MAX_VALUE, held) + Math.min(Integer.MAX_VALUE, room));
    }
}
