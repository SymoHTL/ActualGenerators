package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.generator.TeslaArrayBlockEntity.SeedMode;
import dev.symo.actualgenerators.machine.RedstoneMode;

/**
 * The pictures the windows' square buttons wear, as data a server can read: a button that is a
 * bare square in its colour says nothing about what a press does (Symo, 2026-12-19: "also we
 * have many UI buttons (side config, flux coupler UI) which have 0 icons at all and are just
 * plain squares, we need icons"). A menu says which picture a button wears as the window stands
 * ({@code MachineMenu.icon}, {@code FluxCouplerMenu.icon}) and the screen draws that one and no
 * other, in the ink that reads on the button's colour.
 *
 * <p>The pictures are the agent's, his to change; the redstone ones are the pad window's own
 * (a torch, and a line, a lit dot or an unlit ring for the mode).
 */
public final class Icons {
    private Icons() {
    }

    /** A picture as rows of characters, one a pixel: '#' is ink, anything else nothing. */
    public record Icon(String name, String... rows) {
        public int width() {
            int width = 0;
            for (String row : rows) {
                width = Math.max(width, row.length());
            }
            return width;
        }

        public int height() {
            return rows.length;
        }

        /** How many pixels of ink it has. */
        public int ink() {
            int ink = 0;
            for (String row : rows) {
                for (int column = 0; column < row.length(); column++) {
                    if (row.charAt(column) == '#') {
                        ink++;
                    }
                }
            }
            return ink;
        }

        /** Where the picture stands on a button: in its middle. */
        public MachineLayout.Box in(MachineLayout.Box button) {
            return new MachineLayout.Box(button.name() + "'s picture", button.x() + (button.width() - width()) / 2,
                    button.y() + (button.height() - height()) / 2, width(), height());
        }

        /** The picture as one text, so two can be told apart. */
        public String drawn() {
            return String.join("\n", rows);
        }
    }

    /** A block seen from a corner: its sides are what the button sets up. */
    public static final Icon SIDES = new Icon("a block seen from a corner",
            "....###....",
            "..##...##..",
            "##.......##",
            "#.##...##.#",
            "#...###...#",
            "#....#....#",
            "#....#....#",
            "#....#....#",
            "##...#...##",
            "..##.#.##..",
            "....###....");

    private static final Icon REDSTONE_IGNORED = new Icon("a torch and a line",
            ".###........",
            "#####.......",
            "#####.......",
            ".###........",
            "..#....#####",
            "..#.........",
            "..#.........",
            "..#.........",
            "..#.........");
    private static final Icon REDSTONE_WITH_SIGNAL = new Icon("a torch and a lit dot",
            ".###........",
            "#####.......",
            "#####...###.",
            ".###...#####",
            "..#....#####",
            "..#....#####",
            "..#.....###.",
            "..#.........",
            "..#.........");
    private static final Icon REDSTONE_WITHOUT_SIGNAL = new Icon("a torch and an unlit ring",
            ".###........",
            "#####.......",
            "#####...###.",
            ".###...#...#",
            "..#....#...#",
            "..#....#...#",
            "..#.....###.",
            "..#.........",
            "..#.........");

    /** The redstone button's picture for a mode. */
    public static Icon redstone(RedstoneMode mode) {
        return switch (mode) {
            case ALWAYS -> REDSTONE_IGNORED;
            case WITH_SIGNAL -> REDSTONE_WITH_SIGNAL;
            case WITHOUT_SIGNAL -> REDSTONE_WITHOUT_SIGNAL;
        };
    }

    /** An arrow into a crystal: the Crystal Charger filling. */
    public static final Icon CHARGING = new Icon("an arrow into a crystal",
            "........#..",
            ".......###.",
            "..#....###.",
            "..##..#####",
            "#####.#####",
            "..##..#####",
            "..#....###.",
            ".......###.",
            "........#..");

    /** An arrow out of a crystal: the Crystal Charger emptying. */
    public static final Icon DISCHARGING = new Icon("an arrow out of a crystal",
            "..#........",
            ".###.......",
            ".###...#...",
            "#####..##..",
            "#####.#####",
            "#####..##..",
            ".###...#...",
            ".###.......",
            "..#........");

    /** The power mark: a switch that is on or off, its colour saying which. */
    public static final Icon POWER = new Icon("the power mark",
            "....#....",
            "..#.#.#..",
            ".#..#..#.",
            "#...#...#",
            "#...#...#",
            "#.......#",
            "#.......#",
            ".#.....#.",
            "..#####..");

    /** An eye: the hologram shown or hidden. */
    public static final Icon EYE = new Icon("an eye",
            ".....####.....",
            "...##....##...",
            "..#...##...#..",
            ".#...####...#.",
            "..#...##...#..",
            "...##....##...",
            ".....####.....");

    /** An arrow out of a box: opens the window of the thing on the row. */
    public static final Icon OPEN = new Icon("an arrow out of a box",
            "####.####",
            "#......##",
            "#.....#.#",
            "#....#..#",
            "#...#....",
            "#.......#",
            "#.......#",
            "#########");

    /** A pickaxe: a Block Shifter that breaks. */
    public static final Icon BREAK = new Icon("a pickaxe",
            "..#######..",
            ".##..#..##.",
            "##...#...##",
            "#....#....#",
            ".....#.....",
            ".....#.....",
            ".....#.....",
            ".....#.....",
            ".....#.....");

    /** An arrow down onto a block: a Block Shifter that places. */
    public static final Icon PLACE = new Icon("an arrow onto a block",
            "....#....",
            "....#....",
            "..#####..",
            "...###...",
            "....#....",
            ".........",
            ".#######.",
            ".#.....#.",
            ".#.....#.",
            ".#.....#.",
            ".#######.");

    /** Two arrows past each other: a Block Shifter that swaps one block for another. */
    public static final Icon SWAP = new Icon("two arrows past each other",
            ".......#...",
            ".......##..",
            "##########.",
            ".......##..",
            "...#...#...",
            "..##.......",
            ".##########",
            "..##.......",
            "...#.......");

    /** A barred ring: the pads that stand there are left as they are. */
    public static final Icon LEFT_ALONE = new Icon("a barred ring",
            "..#####..",
            ".#.....#.",
            "#.....#.#",
            "#....#..#",
            "#...#...#",
            "#..#....#",
            "#.#.....#",
            ".#.....#.",
            "..#####..");

    /** A drop that never ends: a Pump on water that comes back. */
    public static final Icon ENDLESS = new Icon("a drop over the sign for endless",
            "....#....",
            "...###...",
            "..#####..",
            "..#####..",
            "...###...",
            ".........",
            ".##...##.",
            "#..#.#..#",
            "#...#...#",
            "#..#.#..#",
            ".##...##.");

    /** A drop going down: a Pump that takes the pool away. */
    public static final Icon DRAIN = new Icon("a drop over an arrow down",
            "....#....",
            "...###...",
            "..#####..",
            "..#####..",
            "...###...",
            ".........",
            "....#....",
            "....#....",
            "..#####..",
            "...###...",
            "....#....");

    /** A face with a mouth that turns down: an Arc Pylon that strikes what is hostile. */
    public static final Icon HOSTILE = new Icon("a hostile face",
            "##########",
            "##########",
            "#..####..#",
            "#..####..#",
            "####..####",
            "###....###",
            "###....###",
            "###.##.###",
            "##########");

    /** A paw print: an Arc Pylon that strikes animals as well. */
    public static final Icon ALL_MOBS = new Icon("a paw print",
            "...#...#...",
            "..###.###..",
            "..###.###..",
            "#..#...#..#",
            "##.......##",
            "##..###..##",
            "...#####...",
            "..#######..",
            "..#######..",
            "...##.##...");

    /** A skull: an Arc Pylon that strikes whatever lives. */
    public static final Icon EVERYTHING = new Icon("a skull",
            "..######..",
            ".########.",
            "##########",
            "#...##...#",
            "#...##...#",
            "#...##...#",
            "####..####",
            ".########.",
            "..#.##.#..",
            "..#.##.#..");

    /** Head and shoulders: an Arc Pylon that strikes players. */
    public static final Icon PLAYERS = new Icon("a player",
            "...####...",
            "..######..",
            "..######..",
            "..######..",
            "...####...",
            "..........",
            ".########.",
            "##########",
            "##########",
            "##########");

    /** One block: a drill that takes what it hits. */
    public static final Icon ONE_BLOCK = new Icon("one block",
            "........",
            ".######.",
            ".######.",
            ".######.",
            ".######.",
            ".######.",
            ".######.",
            "........");

    /** Nine blocks, three by three. */
    public static final Icon NINE_BLOCKS = new Icon("nine blocks",
            "###.###.###",
            "###.###.###",
            "###.###.###",
            "...........",
            "###.###.###",
            "###.###.###",
            "###.###.###",
            "...........",
            "###.###.###",
            "###.###.###",
            "###.###.###");

    /** Pieces of ore that touch at a corner or an edge. */
    public static final Icon VEIN = new Icon("a vein of ore",
            "##.........",
            "####.......",
            ".###...##..",
            "...##.####.",
            "...######..",
            "....####...",
            "..####.....",
            ".####..###.",
            ".###..####.",
            "......###..");

    /** Bubbles that rise: the Breather. */
    public static final Icon BUBBLES = new Icon("bubbles",
            ".......##..",
            ".......##..",
            "..###......",
            ".#...#.....",
            ".#...#..##.",
            ".#...#.#..#",
            "..###..#..#",
            "........##.",
            "...##......",
            "...##......");

    /** A wing: the Flight module. */
    public static final Icon WING = new Icon("a wing",
            "......#####",
            "...########",
            "..#########",
            ".########..",
            ".#######...",
            "########...",
            "##.####....",
            "#..###.....",
            "...##......",
            "...#.......");

    /** Two arrowheads, one behind the other: the Servo. */
    public static final Icon FASTER = new Icon("two arrowheads",
            "##...##....",
            ".##...##...",
            "..##...##..",
            "...##...##.",
            "....##...##",
            "...##...##.",
            "..##...##..",
            ".##...##...",
            "##...##....");

    /** A spring under a plate: the Damper. */
    public static final Icon SPRING = new Icon("a spring under a plate",
            "#########",
            "#########",
            ".......##",
            "...####..",
            "##.......",
            "..####...",
            "......##.",
            "...####..",
            "##.......",
            "#########");

    /** A bolt: the Tesla Array's cloud seeding. */
    public static final Icon BOLT = new Icon("a bolt",
            "...##",
            "..##.",
            ".##..",
            "#####",
            "..##.",
            ".##..",
            "##...");

    private static final Icon SEED_OFF = new Icon("a line",
            ".....",
            ".....",
            "#####",
            ".....",
            ".....");
    private static final Icon SEED_WHEN_READY = new Icon("a ring",
            ".###.",
            "#...#",
            "#...#",
            "#...#",
            ".###.");
    private static final Icon SEED_WITH_SIGNAL = new Icon("a torch",
            "..#..",
            ".###.",
            "..#..",
            "..#..",
            "..#..");

    /** The seed mode button's picture for a mode. */
    public static Icon seed(SeedMode mode) {
        return switch (mode) {
            case OFF -> SEED_OFF;
            case WHEN_READY -> SEED_WHEN_READY;
            case WITH_SIGNAL -> SEED_WITH_SIGNAL;
        };
    }
}
