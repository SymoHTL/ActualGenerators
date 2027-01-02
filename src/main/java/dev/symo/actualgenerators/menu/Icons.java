package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.generator.TeslaArrayBlockEntity.SeedMode;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import org.jetbrains.annotations.Nullable;

/**
 * The pictures the windows' square buttons wear, as data a server can read: a button that is a
 * bare square in its color says nothing about what a press does, in the side panel and the Flux
 * Coupler's window as anywhere else. A menu says which picture a button wears as the window stands
 * ({@code MachineMenu.icon}, {@code FluxCouplerMenu.icon}) and the screen draws that one and no
 * other, in the ink that reads on the button's color.
 *
 * <p>The whole set is drawn in one style: thin light lines, 13 by 13 on a button of 17, a second
 * quieter ink, and a red for redstone. A redstone picture is a lever that is on or off,
 * or the sign for endless when the signal does not matter.
 */
public final class Icons {
    private Icons() {
    }

    /** A picture as rows of characters, one a pixel: '#' is ink, '+' the quieter ink, 'r' redstone's red, '.' nothing. */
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
                    if (row.charAt(column) != '.') {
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
            "......#......",
            "....##+##....",
            "..##+++++##..",
            "##+++++++++##",
            "#.##+++++##.#",
            "#...##+##...#",
            "#.....#.....#",
            "#.....#.....#",
            "#.....#.....#",
            "##....#....##",
            "..##..#..##..",
            "....#####....",
            "......#......");

    private static final Icon REDSTONE_IGNORED = new Icon("the sign for endless",
            ".............",
            ".............",
            ".............",
            ".####...####.",
            "##..##.##..##",
            "#....+++....#",
            "#.....+.....#",
            "#....+++....#",
            "##..##.##..##",
            ".####...####.",
            ".............",
            ".............",
            ".............");

    private static final Icon REDSTONE_WITH_SIGNAL = new Icon("a lever that is on",
            ".........rrr.",
            "........rrrrr",
            "........rrrrr",
            "........rrrrr",
            ".......#.rrr.",
            "......##.....",
            ".....##......",
            "....##.......",
            "...##........",
            "..+++++++....",
            ".+.......+...",
            ".+.......+...",
            ".+++++++++...");

    private static final Icon REDSTONE_WITHOUT_SIGNAL = new Icon("a lever that is off",
            ".###.........",
            "#...#........",
            "#...#........",
            "#...#........",
            ".####........",
            "....##.......",
            ".....##......",
            "......##.....",
            ".......##....",
            "...+++++++...",
            "..+.......+..",
            "..+.......+..",
            "..+++++++++..");

    /** The redstone button's picture for a mode. */
    public static Icon redstone(RedstoneMode mode) {
        return switch (mode) {
            case ALWAYS -> REDSTONE_IGNORED;
            case WITH_SIGNAL -> REDSTONE_WITH_SIGNAL;
            case WITHOUT_SIGNAL -> REDSTONE_WITHOUT_SIGNAL;
        };
    }

    /** The picture of what a pad or a side carries: redstone is the lever that is on. */
    public static Icon kind(TransferKind kind) {
        return switch (kind) {
            case ITEM -> ITEM;
            case FLUID -> FLUID;
            case ENERGY -> ENERGY;
            case REDSTONE -> REDSTONE_WITH_SIGNAL;
            case CHEMICAL -> CHEMICAL;
        };
    }

    /** An arrow into a crystal: the Crystal Charger filling. */
    public static final Icon CHARGING = new Icon("an arrow into a crystal",
            ".........+...",
            "........+#+..",
            "..#.....+#+..",
            "..##...+###+.",
            "...##..+###+.",
            "########+##+.",
            "########+##+.",
            "...##..+###+.",
            "..##...+###+.",
            "..#.....+#+..",
            "........+#+..",
            ".........+...",
            ".............");

    /** An arrow out of a crystal: the Crystal Charger emptying. */
    public static final Icon DISCHARGING = new Icon("an arrow out of a crystal",
            "...+.........",
            "..+#+........",
            "..+#+....#...",
            ".+###+...##..",
            ".+###+....##.",
            ".+##+########",
            ".+##+########",
            ".+###+....##.",
            ".+###+...##..",
            "..+#+....#...",
            "..+#+........",
            "...+.........",
            ".............");

    /** The power mark: a switch that is on or off, its colour saying which. */
    public static final Icon POWER = new Icon("the power mark",
            "......#......",
            "......#......",
            "...+..#..+...",
            "..++..#..++..",
            ".++...#...++.",
            ".+....#....+.",
            ".+....#....+.",
            ".+.........+.",
            ".+.........+.",
            ".++.......++.",
            "..++.....++..",
            "...+++++++...",
            ".............");

    /** An eye: the hologram shown or hidden. */
    public static final Icon EYE = new Icon("an eye",
            ".............",
            ".............",
            "....#####....",
            "..##.....##..",
            ".#...+++...#.",
            "#...++.++...#",
            "#...+...+...#",
            "#...++.++...#",
            ".#...+++...#.",
            "..##.....##..",
            "....#####....",
            ".............",
            ".............");

    /** The same for a key of twelve: what others see. */
    public static final Icon SMALL_EYE = new Icon("a small eye",
            "...####...",
            ".##....##.",
            "#...##...#",
            "#..#++#..#",
            "#...##...#",
            ".##....##.",
            "...####...");

    /** An arrow out of a box: opens the window of the thing on the row. */
    public static final Icon OPEN = new Icon("an arrow out of a box",
            ".......######",
            "...........##",
            "+++++.....#.#",
            "+........#..#",
            "+.......#...#",
            "+......#.....",
            "+.....#......",
            "+....#....+..",
            "+.........+..",
            "+.........+..",
            "+.........+..",
            "+++++++++++..",
            ".............");

    /** A pickaxe, its handle through its head: a Block Shifter that breaks. */
    public static final Icon BREAK = new Icon("a pickaxe",
            "..#####...++",
            ".########.++",
            ".....####+..",
            ".......####.",
            ".......+###.",
            "......++.###",
            ".....++..###",
            "....++....##",
            "...++.....##",
            "..++......##",
            ".++.......#.",
            "++..........");

    /** An arrow down onto a block: a Block Shifter that places. */
    public static final Icon PLACE = new Icon("an arrow onto a block",
            "......#......",
            "......#......",
            "......#......",
            "...#..#..#...",
            "...##.#.##...",
            "....#####....",
            ".....###.....",
            "......#......",
            ".............",
            ".+++++++++++.",
            ".+.........+.",
            ".+.........+.",
            ".+++++++++++.");

    /** Two arrows past each other: a Block Shifter that swaps one block for another. */
    public static final Icon SWAP = new Icon("two arrows past each other",
            ".............",
            "........#....",
            "........##...",
            ".........##..",
            "############.",
            ".........##..",
            "...+....##...",
            "..++....#....",
            ".++..........",
            ".++++++++++++",
            ".++..........",
            "..++.........",
            "...+.........");

    /** A barred ring: the pads that stand there are left as they are. */
    public static final Icon LEFT_ALONE = new Icon("a barred ring",
            ".............",
            "....+++++....",
            "..++.....++..",
            "..+.....##+..",
            ".+.....##..+.",
            ".+....##...+.",
            ".+...##....+.",
            ".+..##.....+.",
            ".+.##......+.",
            "..+##.....+..",
            "..++.....++..",
            "....+++++....",
            ".............");

    /** A drop with an arrow round it: a Pump on water that comes back. */
    public static final Icon ENDLESS = new Icon("a drop and an arrow round it",
            "...#####.....",
            ".##.....##.#.",
            ".#.......###.",
            "#.....+..###.",
            "#....+++.....",
            "#....+++....#",
            "....+++++...#",
            "....+++++...#",
            ".###.+++....#",
            ".###.......#.",
            ".#.##.....##.",
            ".....#####...",
            ".............");

    /** A drop going down: a Pump that takes the pool away. */
    public static final Icon DRAIN = new Icon("a drop over an arrow down",
            "......+......",
            ".....+.+.....",
            "....+...+....",
            "....+...+....",
            "....+...+....",
            ".....+++.....",
            ".............",
            "......#......",
            "......#......",
            "...##.#.##...",
            "....#####....",
            ".....###.....",
            "......#......");

    /** A face with a mouth that turns down: an Arc Pylon that strikes what is hostile. */
    public static final Icon HOSTILE = new Icon("a hostile face",
            ".............",
            ".###########.",
            ".#.........#.",
            ".#.##...##.#.",
            ".#..##.##..#.",
            ".#..#...#..#.",
            ".#.........#.",
            ".#...+++...#.",
            ".#..+...+..#.",
            ".#.+.....+.#.",
            ".#.........#.",
            ".###########.",
            ".............");

    /** A paw print: an Arc Pylon that strikes animals as well. */
    public static final Icon ALL_MOBS = new Icon("a paw print",
            ".............",
            "....##.##....",
            "....##.##....",
            ".##.##.##.##.",
            ".##.......##.",
            ".##..+++..##.",
            "....+++++....",
            "...+++++++...",
            "..+++++++++..",
            "..+++++++++..",
            "...++...++...",
            ".............",
            ".............");

    /** A skull: an Arc Pylon that strikes whatever lives. */
    public static final Icon EVERYTHING = new Icon("a skull",
            "...#######...",
            ".##.......##.",
            ".#.........#.",
            "#...........#",
            "#..++...++..#",
            "#..++...++..#",
            "#.....+.....#",
            ".#...+.+...#.",
            ".##.......##.",
            "...#.....#...",
            "...#+#+#+#...",
            "...#+#+#+#...",
            "...#######...");

    /** Head and shoulders: an Arc Pylon that strikes players. */
    public static final Icon PLAYERS = new Icon("a player",
            ".....###.....",
            "....#...#....",
            "....#...#....",
            "....#...#....",
            ".....###.....",
            ".............",
            "...+++++++...",
            "..+.......+..",
            ".+.........+.",
            ".+.........+.",
            ".+.........+.",
            ".+++++++++++.",
            ".............");

    /** One block: a drill that takes what it hits. */
    public static final Icon ONE_BLOCK = new Icon("one block",
            ".............",
            "+++.......+++",
            "+...........+",
            "+...........+",
            "....#####....",
            "....#####....",
            "....#####....",
            "....#####....",
            "....#####....",
            "+...........+",
            "+...........+",
            "+++.......+++",
            ".............");

    /** Nine blocks, three by three. */
    public static final Icon NINE_BLOCKS = new Icon("nine blocks",
            ".............",
            ".+++.+++.+++.",
            ".+++.+++.+++.",
            ".+++.+++.+++.",
            ".............",
            ".+++.###.+++.",
            ".+++.###.+++.",
            ".+++.###.+++.",
            ".............",
            ".+++.+++.+++.",
            ".+++.+++.+++.",
            ".+++.+++.+++.",
            ".............");

    /** Pieces of ore that touch at a corner or an edge. */
    public static final Icon VEIN = new Icon("a vein of ore",
            ".............",
            ".###.........",
            ".###.........",
            ".###+++......",
            "....+++......",
            "....+++###...",
            ".......###...",
            "....+++###...",
            "....+++...+++",
            "....+++...+++",
            ".......###+++",
            ".......###...",
            ".......###...");

    /** Bubbles that rise: the Breather. */
    public static final Icon BUBBLES = new Icon("bubbles",
            ".........+++.",
            "........+...+",
            "........+...+",
            "..###...+...+",
            ".#...#...+++.",
            "#.....#......",
            "#.....#......",
            "#.....#..++..",
            ".#...#..+..+.",
            "..###...+..+.",
            ".........++..",
            ".............",
            ".............");

    /** A wing: the Flight module. */
    public static final Icon WING = new Icon("a wing",
            ".............",
            ".........###.",
            "......####..#",
            "....##......#",
            "..##...+++..#",
            ".#...++....#.",
            "#..........#.",
            "#...++++..#..",
            ".##......##..",
            "...#..++.#...",
            "....##..#....",
            "......##.....",
            ".............");

    /** Two arrowheads, one behind the other: the Servo. */
    public static final Icon FASTER = new Icon("two arrowheads",
            ".............",
            ".##....++....",
            "..##....++...",
            "...##....++..",
            "....##....++.",
            ".....##....++",
            "......##....+",
            ".....##....++",
            "....##....++.",
            "...##....++..",
            "..##....++...",
            ".##....++....",
            ".............");

    /** An eye that takes in more to both sides: whether the Servo's speed shows in the field of view. */
    public static final Icon VIEW = new Icon("an eye that widens",
            ".............",
            ".............",
            ".............",
            "..+.......+..",
            ".++..###..++.",
            "++..#...#..++",
            "+..#..#..#..+",
            "++..#...#..++",
            ".++..###..++.",
            "..+.......+..",
            ".............",
            ".............",
            ".............");

    /** A stair of three: whether the Servo steps up a block. */
    public static final Icon STAIRS = new Icon("a stair",
            ".............",
            ".............",
            "........#####",
            "........#+++#",
            "........#+++#",
            "....#####+++#",
            "....#+++++++#",
            "....#+++++++#",
            "#####+++++++#",
            "#+++++++++++#",
            "#+++++++++++#",
            "#############",
            ".............");

    /** A spring between two plates: the Damper. */
    public static final Icon SPRING = new Icon("a spring under a plate",
            ".............",
            ".###########.",
            ".............",
            "...+++++++...",
            ".........++..",
            "...+++++++...",
            "..++.........",
            "...+++++++...",
            ".........++..",
            "...+++++++...",
            ".............",
            ".###########.",
            ".............");

    /** A drumstick: the Feeder. */
    public static final Icon DRUMSTICK = new Icon("a drumstick",
            ".............",
            "......####...",
            ".....#....#..",
            "....#..++..#.",
            "...#.....+.#.",
            "...#.....+.#.",
            "...#.......#.",
            "...#......#..",
            "....#...##...",
            "...##.##.....",
            ".##.##.......",
            ".#..#........",
            "..##.........");

    /** A bucket with milk in it, which takes effects off as well: the Purifier. */
    public static final Icon MILK = new Icon("a bucket of milk",
            ".............",
            "...#######...",
            ".##+++++++##.",
            "#+++++++++++#",
            "###+++++++###",
            "#..#######..#",
            ".#.........#.",
            ".#.........#.",
            "..#.......#..",
            "..#.......#..",
            "...#.....#...",
            "...#######...",
            ".............");

    /** A Totem of Undying, its arms out: the module that saves from death. */
    public static final Icon TOTEM = new Icon("a Totem of Undying",
            "...#######...",
            "..#.......#..",
            "..#.##.##.#..",
            "..#..#.#..#..",
            "..#.......#..",
            "..#..+++..#..",
            "###.......###",
            "#..+.....+..#",
            ".##.+++++.##.",
            "...#.....#...",
            "....#.+.#....",
            ".....#.#.....",
            "......#......");

    /** A hand that points at a block: the Long Reach. */
    public static final Icon REACH = new Icon("a hand that points at a block",
            ".............",
            ".............",
            "..###....++++",
            "..#..#...+..+",
            "#.#...##.+..+",
            "#.#.....#+..+",
            "#.#...##.+..+",
            "#.#...#..++++",
            "#.#...#......",
            "..#...#......",
            "..#####......",
            ".............",
            ".............");

    /** A swimmer: the Fins. */
    public static final Icon FINS = new Icon("a swimmer over waves",
            ".............",
            ".........##..",
            "..###....##..",
            ".#...##......",
            ".......##....",
            "....#######..",
            "..###.....##.",
            ".............",
            ".++...++...+.",
            "+..+.+..+.+.+",
            "....+....+...",
            ".............",
            ".............");

    /** A flame struck through: the Heat Guard. */
    public static final Icon NO_FIRE = new Icon("a flame struck through",
            "#......+.....",
            ".#.....++....",
            "..#...+++....",
            "...#..++++...",
            "....#.++++...",
            "..++.#.++++..",
            ".++++.#.+++..",
            ".+++++.#.+++.",
            ".++++++.#.++.",
            ".+++++++.#.+.",
            "..+++++++.#..",
            "...+++++++.#.",
            "....+++++...#");

    /** An arrow up off the ground: the Spring. */
    public static final Icon JUMP = new Icon("an arrow up off the ground",
            "......#......",
            ".....###.....",
            "....#####....",
            "...#######...",
            ".....###.....",
            ".....###.....",
            ".....###.....",
            ".............",
            ".....+++.....",
            ".............",
            ".....+++.....",
            ".............",
            "+++++++++++++");

    /** A boot and a sound that is struck out: the Soft Soles. */
    public static final Icon SILENT = new Icon("a boot without a sound",
            ".............",
            ".#####.......",
            ".#+++#.#...#.",
            ".#+++#..#.#..",
            ".#+++#...#...",
            ".#+++#..#.#..",
            ".#+++#.#...#.",
            ".#+++###.....",
            ".#++++++##...",
            ".#++++++++#..",
            ".##########..",
            ".............",
            ".++++++++++..");

    /** A bolt: the Tesla Array's cloud seeding. */
    public static final Icon BOLT = new Icon("a bolt",
            "........##...",
            ".......##....",
            "......##.....",
            ".....##......",
            "....##.......",
            "...########..",
            "..########...",
            ".......##....",
            "......##.....",
            ".....##......",
            "....##.......",
            "...##........",
            ".............");

    /** The Booster, as on its item; the bolt is energy's sign. */
    public static final Icon ROCKET = new Icon("a rocket",
            "......#......",
            ".....###.....",
            "....#####....",
            "....#...#....",
            "....#...#....",
            "....#####....",
            "....#####....",
            "..#.#####.#..",
            ".##.#####.##.",
            ".##.#####.##.",
            ".#..+++++..#.",
            ".....+++.....",
            "......+......");

    /** A dish that is sent something: the Uplink, as on its item. */
    public static final Icon DISH = new Icon("a dish and two waves",
            "........+++..",
            "...........+.",
            "##......++..+",
            "###.......+.+",
            "####...##.+.+",
            "#####.##.....",
            "#######......",
            "#######......",
            ".#######.....",
            ".########....",
            "..########...",
            "....######...",
            ".............");

    /** A box round a block: the area a machine works. */
    public static final Icon AREA = new Icon("a box round a block",
            "+++.+++++.+++",
            "+...........+",
            "+...........+",
            ".............",
            "+...#####...+",
            "+...#...#...+",
            "+...#...#...+",
            "+...#...#...+",
            "+...#####...+",
            ".............",
            "+...........+",
            "+...........+",
            "+++.+++++.+++");

    /** Two arrowheads up: the upgrades. */
    public static final Icon UPGRADE = new Icon("two arrowheads up",
            "......#......",
            ".....###.....",
            "....##.##....",
            "...##...##...",
            "..##.....##..",
            ".##.......##.",
            "......+......",
            ".....+++.....",
            "....++.++....",
            "...++...++...",
            "..++.....++..",
            ".++.......++.",
            ".............");

    /** A hammer: Build. */
    public static final Icon BUILD = new Icon("blocks and a plus",
            ".............",
            ".+++++.......",
            ".+...+.......",
            ".+...+.......",
            ".+++++++++...",
            ".+...+...+...",
            ".+...+...+...",
            ".+++++++++...",
            ".........#...",
            ".........#...",
            ".......#####.",
            ".........#...",
            ".........#...");

    /** A horseshoe with bright poles: the Magnet module. */
    public static final Icon MAGNET = new Icon("a horseshoe magnet",
            ".............",
            "...#######...",
            "..#########..",
            ".####...####.",
            ".###.....###.",
            ".###.....###.",
            ".###.....###.",
            ".###.....###.",
            ".............",
            ".+++.....+++.",
            ".+++.....+++.",
            ".............",
            ".............");

    /** The foot of a tree, and the tree left alone: a cutter that takes the log it hits. */
    public static final Icon ONE_LOG = new Icon("one log",
            "....+++++....",
            "..++.....++..",
            ".+.........+.",
            ".+.........+.",
            ".+.........+.",
            "..++.....++..",
            "....++.++....",
            ".....+.+.....",
            "....#####....",
            "....#####....",
            "....#####....",
            "....#####....",
            "+++++++++++++");

    /** A tree with its leaves: a cutter that takes all of it. */
    public static final Icon WHOLE_TREE = new Icon("a whole tree",
            "....#####....",
            "..##.....##..",
            ".#...+.+...#.",
            ".#.+.....+.#.",
            ".#...+.+...#.",
            "..##.....##..",
            "....##.##....",
            ".....#.#.....",
            ".....#.#.....",
            ".....#.#.....",
            ".....#.#.....",
            "....#...#....",
            "+++++++++++++");

    /** Two leaves on a stem out of the ground: the Seeder module. */
    public static final Icon SAPLING = new Icon("a sapling",
            ".............",
            ".........###.",
            ".###....####.",
            ".####..####..",
            "..####.###...",
            "...###.#.....",
            ".....###.....",
            "......#......",
            "......#......",
            "......#......",
            "...+++++++...",
            ".+++++++++++.",
            ".............");

    /** Rings round a point: the Focus module. */
    public static final Icon TARGET = new Icon("a target",
            "......#......",
            "......#......",
            "....+++++....",
            "...+.....+...",
            "..+.......+..",
            "..+..###..+..",
            "##+..###..+##",
            "..+..###..+..",
            "..+.......+..",
            "...+.....+...",
            "....+++++....",
            "......#......",
            "......#......");

    /** Two bars that run into one: a blast furnace set to its own recipes. */
    public static final Icon ALLOY = new Icon("two bars that run into one",
            ".............",
            ".####...++++.",
            ".####...++++.",
            ".####...++++.",
            "...#.....+...",
            "....#...+....",
            ".....#.+.....",
            "......#......",
            ".............",
            "..#+#+#+#+#..",
            ".#+#+#+#+#+#.",
            ".+#+#+#+#+#+.",
            ".............");

    /** A flame over a glowing bar: the Smelting Module, and a blast furnace set to smelting. */
    public static final Icon SMELT = new Icon("a flame over a bar",
            "......#......",
            "......##.....",
            ".....###.....",
            "...#.####....",
            "...######.#..",
            "..####.####..",
            "..###...###..",
            "..###...###..",
            "...###.###...",
            ".............",
            "..+++++++++..",
            ".+++++++++++.",
            ".............");

    /** An arrow that goes round: Reset. */
    public static final Icon RESET = new Icon("an arrow that goes round",
            ".............",
            "....#####..#.",
            "..##.....###.",
            ".##......###.",
            ".#......####.",
            "#............",
            "#...........+",
            "#...........+",
            "............+",
            ".+.........+.",
            ".++.......++.",
            "..++.....++..",
            "....+++++....");

    /** An arrow out of a tray: the setup onto a Config Card. */
    public static final Icon EXPORT = new Icon("an arrow out of a tray",
            "......#......",
            ".....###.....",
            "....#####....",
            "...##.#.##...",
            "......#......",
            "......#......",
            "......#......",
            "+.....#.....+",
            "+.....#.....+",
            "+...........+",
            "+...........+",
            "+++++++++++++",
            ".............");

    /** An arrow into a tray: the setup from a Config Card. */
    public static final Icon IMPORT = new Icon("an arrow into a tray",
            "......#......",
            "......#......",
            "......#......",
            "......#......",
            "...##.#.##...",
            "....#####....",
            ".....###.....",
            "+.....#.....+",
            "+...........+",
            "+...........+",
            "+...........+",
            "+++++++++++++",
            ".............");

    /** Two bars: Pause. */
    public static final Icon PAUSE = new Icon("two bars",
            ".............",
            ".............",
            "...###.###...",
            "...###.###...",
            "...###.###...",
            "...###.###...",
            "...###.###...",
            "...###.###...",
            "...###.###...",
            "...###.###...",
            "...###.###...",
            ".............",
            ".............");

    /** An arrowhead: go on. */
    public static final Icon PLAY = new Icon("an arrow to the right",
            ".............",
            "...##........",
            "...####......",
            "...######....",
            "...########..",
            "...#########.",
            "...##########",
            "...#########.",
            "...########..",
            "...######....",
            "...####......",
            "...##........",
            ".............");

    /** Two arrows that press on one plate: several forms of one thing as one number. */
    public static final Icon COMPRESSION = new Icon("two arrows that press on a plate",
            ".....###.....",
            ".....###.....",
            "...#######...",
            "....#####....",
            ".....###.....",
            "......#......",
            "+++++++++++++",
            "......#......",
            ".....###.....",
            "....#####....",
            "...#######...",
            ".....###.....",
            ".....###.....");

    /** A thing that falls into a hole: what comes in and is destroyed. */
    public static final Icon VOID = new Icon("a thing over a hole",
            ".............",
            "....#####....",
            "....#+++#....",
            "....#+++#....",
            "....#####....",
            ".............",
            "......#......",
            "...#######...",
            ".##...#...##.",
            "#...........#",
            "#...........#",
            ".##.......##.",
            "...#######...");

    /** Three by three cells: a crafting grid. */
    public static final Icon CRAFTING = new Icon("a crafting grid",
            "#############",
            "#+++#...#+++#",
            "#+++#...#+++#",
            "#+++#...#+++#",
            "#############",
            "#...#+++#...#",
            "#...#+++#...#",
            "#...#+++#...#",
            "#############",
            "#+++#...#+++#",
            "#+++#...#+++#",
            "#+++#...#+++#",
            "#############");

    /** An open book: the guide. */
    public static final Icon GUIDE = new Icon("an open book",
            ".............",
            ".............",
            ".####...####.",
            "#....#.#....#",
            "#.++..#..++.#",
            "#.....#.....#",
            "#.++..#..++.#",
            "#.....#.....#",
            "#.++..#..++.#",
            "#.....#.....#",
            "#####.#.#####",
            ".....###.....",
            ".............");

    /** Columns that grow: the statistics. */
    public static final Icon STATISTICS = new Icon("columns that grow",
            ".............",
            "..........##.",
            "..........##.",
            "..........##.",
            "......##..##.",
            "......##..##.",
            "..##..##..##.",
            "..##..##..##.",
            "..##..##..##.",
            "..##..##..##.",
            ".............",
            "+++++++++++++",
            ".............");

    /** A vessel that is half full: what there is, and not what goes by. */
    public static final Icon STORED = new Icon("a vessel that is half full",
            ".............",
            ".#.........#.",
            ".#.........#.",
            ".#.........#.",
            ".#.........#.",
            ".#+++++++++#.",
            ".#+++++++++#.",
            ".#+++++++++#.",
            ".#+++++++++#.",
            ".#+++++++++#.",
            ".#+++++++++#.",
            ".###########.",
            ".............");

    /** A chest: items. */
    public static final Icon ITEM = new Icon("a chest",
            ".............",
            ".###########.",
            "#...........#",
            "#...........#",
            "#....+++....#",
            "#####+.+#####",
            "#....+++....#",
            "#...........#",
            "#...........#",
            "#...........#",
            "#...........#",
            ".###########.",
            ".............");

    /** A drop: fluids. */
    public static final Icon FLUID = new Icon("a drop",
            "......#......",
            "......#......",
            ".....#.#.....",
            ".....#.#.....",
            "....#...#....",
            "...#.....#...",
            "...#.....#...",
            "..#.......#..",
            "..#.+.....#..",
            "..#.++....#..",
            "...#.++..#...",
            "....##.##....",
            "......#......");

    /** {@link #FLUID} struck through: fluids stay where they are. */
    public static final Icon NO_FLUID = new Icon("a drop struck through",
            "#.....+......",
            ".#....+......",
            "..#..+.+.....",
            "...#.+.+.....",
            "....#...+....",
            "...+.#...+...",
            "...+..#..+...",
            "..+....#..+..",
            "..+.+...#.+..",
            "..+.++...#...",
            "...+.++...#..",
            "....++.++..#.",
            "......+.....#");

    /** A bolt: energy. */
    public static final Icon ENERGY = new Icon("a bolt",
            "........##...",
            ".......##....",
            "......##.....",
            ".....##......",
            "....##.......",
            "...########..",
            "..########...",
            ".......##....",
            "......##.....",
            ".....##......",
            "....##.......",
            "...##........",
            ".............");

    /** A flask: chemicals. */
    public static final Icon CHEMICAL = new Icon("a flask",
            "....#####....",
            ".....#.#.....",
            ".....#.#.....",
            ".....#.#.....",
            ".....#.#.....",
            "....#...#....",
            "...#.....#...",
            "...#+++++#...",
            "..#+++++++#..",
            ".#+++++++++#.",
            ".#+++++++++#.",
            ".###########.",
            ".............");

    /** A crown: the owner of a network. */
    public static final Icon CROWN = new Icon("a crown",
            ".............",
            ".............",
            "#.....#.....#",
            "##...###...##",
            "#.#.#...#.#.#",
            "#..#.....#..#",
            "#...........#",
            "#...........#",
            "#############",
            ".............",
            "+++++++++++++",
            ".............",
            ".............");

    /** A cross: take it away. */
    public static final Icon CROSS = new Icon("a cross",
            ".............",
            ".............",
            "..##.....##..",
            "..###...###..",
            "...###.###...",
            "....#####....",
            ".....###.....",
            "....#####....",
            "...###.###...",
            "..###...###..",
            "..##.....##..",
            ".............",
            ".............");

    /** A tick: picked. */
    public static final Icon CHECK = new Icon("a tick",
            ".............",
            ".............",
            "...........##",
            "..........##.",
            ".........##..",
            "........##...",
            "##.....##....",
            ".##...##.....",
            "..##.##......",
            "...###.......",
            "....#........",
            ".............",
            ".............");

    /** One way that forks in three: how a pad spreads. */
    public static final Icon SPREAD = new Icon("a line that forks into three",
            ".........###.",
            "........####.",
            ".....##..###.",
            "....#........",
            "...#.........",
            "###......###.",
            "########.####",
            "###......###.",
            "...#.........",
            "....#........",
            ".....##..###.",
            "........####.",
            ".........###.");

    private static final Icon SEED_OFF = new Icon("a cloud",
            ".............",
            ".............",
            "....####.....",
            "...#....##...",
            ".##.......##.",
            "#...........#",
            "#...........#",
            "#...........#",
            ".###########.",
            ".............",
            ".............",
            ".............",
            ".............");

    private static final Icon SEED_WHEN_READY = new Icon("a cloud with a bolt",
            "....####.....",
            "...#....##...",
            ".##.......##.",
            "#...........#",
            "#.....++....#",
            "#....++.....#",
            ".###++++.###.",
            "......++.....",
            ".....++......",
            "....++.......",
            "....+........",
            ".............",
            ".............");

    private static final Icon SEED_WITH_SIGNAL = new Icon("a cloud over a lever that is on",
            "....####.....",
            "...#....##...",
            ".##.......##.",
            "#...........#",
            ".###########.",
            ".............",
            "........rrr..",
            "........rrr..",
            ".......#rrr..",
            "......##.....",
            ".....##......",
            "..+++++++++..",
            "..+++++++++..");

    // The small marks: arrows of a stepper, a pencil, the way back.

    /** The fire of a furnace: drawn whole and unlit, and its lower part again in fire. */
    public static final Icon FLAME = new Icon("a flame",
            ".....#.....",
            ".....##....",
            "....###....",
            "....####...",
            "..#.####...",
            "..#######..",
            ".########.#",
            ".###+#####.",
            ".##++#####.",
            "##+++++###.",
            "##++++++##.",
            "##++++++##.",
            ".##++++##..",
            "..######...");
    public static final Icon UP = new Icon("an arrowhead up",
            "..#..",
            ".###.",
            "#####");

    public static final Icon DOWN = new Icon("an arrowhead down",
            "#####",
            ".###.",
            "..#..");

    /** The two for a way that is open to others and none the machine goes itself. */
    public static final Icon UP_OPEN = new Icon("an open arrowhead up",
            "..#..",
            ".#.#.",
            "#...#");

    public static final Icon DOWN_OPEN = new Icon("an open arrowhead down",
            "#...#",
            ".#.#.",
            "..#..");

    /**
     * The mark on a side of a machine for one of its two ways, in or out: an arrowhead for a way the machine goes itself once it is
     * told to, an open one for a way that is left to others, null for one that is shut.
     */
    public static @Nullable Icon way(IoMode mode, boolean out) {
        if (out ? !mode.canOutput() : !mode.canInput()) {
            return null;
        }
        return out ? mode.pushes() ? UP : UP_OPEN : mode.pulls() ? DOWN : DOWN_OPEN;
    }

    public static final Icon BEFORE = new Icon("an arrowhead to the left",
            "..#",
            ".##",
            "###",
            ".##",
            "..#");

    public static final Icon NEXT = new Icon("an arrowhead to the right",
            "#..",
            "##.",
            "###",
            "##.",
            "#..");

    public static final Icon MINUS = new Icon("a minus",
            "#####");

    public static final Icon PLUS = new Icon("a plus",
            "..#..",
            "..#..",
            "#####",
            "..#..",
            "..#..");

    /** A pencil: a name that can be typed. */
    public static final Icon PENCIL = new Icon("a pencil",
            ".....#.",
            "....#+#",
            "...#+#.",
            "..#+#..",
            ".#+#...",
            "###....",
            "##.....");

    /** A funnel: what a Filter lets through. */
    public static final Icon FILTER = new Icon("a funnel",
            "#############",
            "#...........#",
            ".#.........#.",
            "..#.......#..",
            "...#.....#...",
            "....#...#....",
            ".....#.#.....",
            ".....#.#.....",
            ".....#.#.....",
            ".....#.#.....",
            ".....#.#.....",
            ".....###.....",
            ".............");

    /** An arrow to the left: back to the window this one was opened from. */
    public static final Icon BACK = new Icon("an arrow to the left",
            "...#.....",
            "..##.....",
            ".########",
            "#########",
            ".########",
            "..##.....",
            "...#.....");

    /** {@link #SPREAD} small, before a word. */
    public static final Icon FORK = new Icon("a line that forks",
            "...#...",
            "...#...",
            "...#...",
            "..#.#..",
            ".#...#.",
            "#.....#");

    /** A lever before a word: the redstone mode a card of a pad listens to. The knob is red while that holds it. */
    public static final Icon LEVER = new Icon("a lever",
            "..###..",
            "..###..",
            "..###..",
            "...+...",
            "...+...",
            "...+...",
            "...+...");

    /** Beside {@link #UP} and {@link #DOWN}, before a word: passed on at once. */
    public static final Icon ONWARD = new Icon("two arrowheads to the right",
            "#.#..",
            ".#.#.",
            "..#.#",
            ".#.#.",
            "#.#..");

    // The kinds small, before their word on a tab.

    /** {@link #TARGET} small, in the corner of a slot: what a machine works on. */
    public static final Icon SMALL_TARGET = new Icon("a small target",
            "..###..",
            ".#...#.",
            "#..#..#",
            "#.###.#",
            "#..#..#",
            ".#...#.",
            "..###..");
    public static final Icon SMALL_ITEM = new Icon("a small chest",
            ".#####.",
            "#.....#",
            "#######",
            "#..#..#",
            "#.....#",
            "#.....#",
            ".#####.");
    private static final Icon SMALL_FLUID = new Icon("a small drop",
            "...#...",
            "..###..",
            ".#####.",
            "#######",
            "#######",
            ".#####.",
            "..###..");
    private static final Icon SMALL_CHEMICAL = new Icon("a small flask",
            ".#####.",
            "..#.#..",
            "..#.#..",
            ".#...#.",
            ".#####.",
            "#######",
            "#######");
    private static final Icon SMALL_ENERGY = new Icon("a small bolt",
            "....##.",
            "...##..",
            "..##...",
            ".#####.",
            "...##..",
            "..##...",
            ".##....");

    /** {@link #kind} small, before the kind's word. */
    public static Icon smallKind(TransferKind kind) {
        return switch (kind) {
            case ITEM -> SMALL_ITEM;
            case FLUID -> SMALL_FLUID;
            case CHEMICAL -> SMALL_CHEMICAL;
            case ENERGY -> SMALL_ENERGY;
            case REDSTONE -> LEVER;
        };
    }

    /** On something that is kept out. */
    public static final Icon BARRED = new Icon("a small cross",
            "#...#",
            ".#.#.",
            "..#..",
            ".#.#.",
            "#...#");
    // A Filter's entries: what one can stand for, and the arrow for what is pushed in.

    public static final Icon TAG = new Icon("a label on a string",
            ".......######",
            "......#+++++#",
            ".....#+++##+#",
            "....#++++##+#",
            "...#++++++++#",
            "..#+++++++++#",
            ".#+++++++++#.",
            "#+++++++++#..",
            "#++++++++#...",
            ".#++++++#....",
            "..#++++#.....",
            "...#++#......",
            "....##.......");

    public static final Icon MOD = new Icon("a piece of a jigsaw",
            "....###......",
            "...#+++#.....",
            "...#+++#.....",
            "####+++####..",
            "#+++++++++#..",
            "#+++++++++##.",
            "#+++++++++++#",
            "#+++++++++++#",
            "#+++++++++##.",
            "#+++++++++#..",
            "#+++++++++#..",
            "#+++++++++#..",
            "###########..");

    public static final Icon NAME = new Icon("two letters on a line",
            ".............",
            "...##........",
            "..#..#.......",
            "..#..#.......",
            ".#....#..##..",
            ".#....#....#.",
            ".######..###.",
            "#......##..#.",
            "#......##..#.",
            "#......#.###.",
            ".............",
            "+++++++++++++",
            ".............");

    /** An arrow through a wall, small: Push, on a row and before a word. */
    public static final Icon PUSHED = new Icon("a small arrow through a wall",
            "..+.#..",
            "..+.##.",
            "#######",
            "..+.##.",
            "..+.#..");

    /** The seed mode button's picture for a mode. */
    public static Icon seed(SeedMode mode) {
        return switch (mode) {
            case OFF -> SEED_OFF;
            case WHEN_READY -> SEED_WHEN_READY;
            case WITH_SIGNAL -> SEED_WITH_SIGNAL;
        };
    }
}
