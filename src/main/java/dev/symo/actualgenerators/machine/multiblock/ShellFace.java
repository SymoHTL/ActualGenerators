package dev.symo.actualgenerators.machine.multiblock;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * How one face of a connected block is cut into quads.
 *
 * <p>{@link #cells} is what the face looks like: nine parts, a rim two pixels wide along each edge,
 * four corners and the middle, each with its own tile. {@link #lay} is what is drawn: the fewest
 * quads that give the same picture, pixel for pixel. A casing in the middle of a wall is its panel
 * nine times over, and so one quad; a wall's edge is its rim and the rest. Until 2026-12-28 every
 * face was drawn as its nine parts.
 *
 * <p>A face is cut along whole lines only, from edge to edge of the block: a quad's corner in the
 * middle of its neighbour's edge can let a pixel of what lies behind through.
 *
 * <p>The client's {@code ConnectedCasingModel} asks this class once for each look a block can have; it
 * lives outside the client so the gametests can compare the two pictures.
 */
public final class ShellFace {
    /** Sixteenths of a block. */
    private static final int SIZE = 16;
    private static final int RIM = 2;
    private static final int[] BANDS = {0, RIM, SIZE - RIM, SIZE};
    /** The ways to leave out lines of a side's two: both, the second, the first, none. */
    private static final int[][] CUTS = {{0, 3}, {0, 1, 3}, {0, 2, 3}, {0, 1, 2, 3}};

    /**
     * A tile a face is drawn with.
     *
     * @param pixels its pixels, {@code size} in a row from the top left; null for one whose pixels are
     *               not to be compared, an animated one, which is then only ever equal to itself
     */
    public record Tile<T>(T sprite, int size, int @Nullable [] pixels) {
        private boolean comparable(Tile<T> other) {
            return pixels != null && other.pixels != null && size == other.size && size % SIZE == 0;
        }
    }

    /**
     * One quad of a face: where it lies in sixteenths from the top left of the face's texture, and
     * the part of its tile it is drawn with.
     */
    public record Piece<T>(int u0, int v0, int u1, int v1, Tile<T> tile, int fromU, int fromV, int toU, int toV) {
        private static <T> Piece<T> inPlace(int u0, int v0, int u1, int v1, Tile<T> tile) {
            return new Piece<>(u0, v0, u1, v1, tile, u0, v0, u1, v1);
        }

        private boolean isInPlace() {
            return fromU == u0 && fromV == v0 && toU == u1 && toV == v1;
        }
    }

    private ShellFace() {
    }

    /**
     * The nine parts of a face whose edges are as {@code combo} says (a bit each for u-min, u-max,
     * v-min and v-max): the {@code rim} along an edge with nothing formed past it, the wall's plate,
     * {@code panel}, along one it runs on over. A corner with the rim along one edge only is the piece
     * of that rim beside it once more, so the rim runs on into the next block's; the rim's own corner
     * is for where two edges end. Eight parts where {@code centre} is null: the middle is a rack's
     * cells, laid on their own.
     */
    public static <T> List<Piece<T>> cells(int combo, Tile<T> panel, Tile<T> rim, @Nullable Tile<T> centre) {
        List<Piece<T>> parts = new ArrayList<>(9);
        for (int u = 0; u < 3; u++) {
            for (int v = 0; v < 3; v++) {
                Piece<T> part = cell(combo, panel, rim, centre, u, v);
                if (part != null) {
                    parts.add(part);
                }
            }
        }
        return List.copyOf(parts);
    }

    private static <T> @Nullable Piece<T> cell(int combo, Tile<T> panel, Tile<T> rim, @Nullable Tile<T> centre, int u, int v) {
        // Whether the wall runs on past the edge this part lies along; -1 for a part that lies along none.
        int pastU = u == 0 ? combo & 1 : u == 2 ? combo >> 1 & 1 : -1;
        int pastV = v == 0 ? combo >> 2 & 1 : v == 2 ? combo >> 3 & 1 : -1;
        Tile<T> tile = pastU == 0 || pastV == 0 ? rim : pastU < 0 && pastV < 0 ? centre : panel;
        if (tile == null) {
            return null;
        }
        // The rim of the u edge runs on along v, that of the v edge along u.
        int alongU = pastV == 0 && pastU > 0 ? u == 0 ? RIM : -RIM : 0;
        int alongV = pastU == 0 && pastV > 0 ? v == 0 ? RIM : -RIM : 0;
        return new Piece<>(BANDS[u], BANDS[v], BANDS[u + 1], BANDS[v + 1], tile,
                BANDS[u] + alongU, BANDS[v] + alongV, BANDS[u + 1] + alongU, BANDS[v + 1] + alongV);
    }

    /**
     * The fewest quads that draw what {@link #cells} says.
     *
     * @param holes whether the block is drawn with its holes: a part with nothing in it is then left out
     */
    public static <T> List<Piece<T>> lay(int combo, Tile<T> panel, Tile<T> rim, @Nullable Tile<T> centre, boolean holes) {
        List<Tile<T>> tiles = centre == null ? List.of(panel, rim) : List.of(centre, panel, rim);
        Piece<T>[][] cells = grid();
        for (int u = 0; u < 3; u++) {
            for (int v = 0; v < 3; v++) {
                cells[u][v] = cell(combo, panel, rim, centre, u, v);
            }
        }
        if (centre == null) {
            return round(cells, tiles);
        }
        List<Piece<T>> best = null;
        for (int[] cutU : CUTS) {
            for (int[] cutV : CUTS) {
                if (best != null && !holes && best.size() <= (cutU.length - 1) * (cutV.length - 1)) {
                    continue;
                }
                List<Piece<T>> laid = cut(cells, tiles, cutU, cutV, holes);
                if (laid != null && (best == null || laid.size() < best.size())) {
                    best = laid;
                }
            }
        }
        return List.copyOf(best);
    }

    @SuppressWarnings("unchecked")
    private static <T> Piece<T>[][] grid() {
        return (Piece<T>[][]) new Piece<?>[3][3];
    }

    /** The face cut along these lines, or null where a part between them is not one quad's picture. */
    private static <T> @Nullable List<Piece<T>> cut(Piece<T>[][] cells, List<Tile<T>> tiles, int[] cutU, int[] cutV, boolean holes) {
        List<Piece<T>> laid = new ArrayList<>();
        for (int u = 0; u + 1 < cutU.length; u++) {
            for (int v = 0; v + 1 < cutV.length; v++) {
                if (holes && empty(cells, cutU[u], cutV[v], cutU[u + 1], cutV[v + 1])) {
                    continue;
                }
                Piece<T> piece = one(cells, tiles, cutU[u], cutV[v], cutU[u + 1], cutV[v + 1]);
                if (piece == null) {
                    return null;
                }
                laid.add(piece);
            }
        }
        return laid;
    }

    /** The rim round a middle that is laid on its own: a strip along the top and the bottom, and what is left of the sides. */
    private static <T> List<Piece<T>> round(Piece<T>[][] cells, List<Tile<T>> tiles) {
        List<Piece<T>> laid = new ArrayList<>();
        for (int v = 0; v < 3; v += 2) {
            Piece<T> strip = one(cells, tiles, 0, v, 3, v + 1);
            if (strip != null) {
                laid.add(strip);
            } else {
                laid.addAll(List.of(cells[0][v], cells[1][v], cells[2][v]));
            }
        }
        laid.add(cells[0][1]);
        laid.add(cells[2][1]);
        return List.copyOf(laid);
    }

    /** One quad that draws the parts from band ({@code u0}, {@code v0}) up to ({@code u1}, {@code v1}), or null. */
    private static <T> @Nullable Piece<T> one(Piece<T>[][] cells, List<Tile<T>> tiles, int u0, int v0, int u1, int v1) {
        if (u1 - u0 == 1 && v1 - v0 == 1) {
            return cells[u0][v0];
        }
        for (Tile<T> tile : tiles) {
            if (fits(cells, tile, u0, v0, u1, v1)) {
                return Piece.inPlace(BANDS[u0], BANDS[v0], BANDS[u1], BANDS[v1], tile);
            }
        }
        // A straight rim: every row of it is the same, so its middle is drawn longer.
        if (u1 - u0 == 1 && u0 != 1 && runs(cells, u0, v0, u1, v1, true)) {
            Piece<T> middle = cells[u0][1];
            return new Piece<>(BANDS[u0], BANDS[v0], BANDS[u1], BANDS[v1], middle.tile, middle.fromU, middle.fromV, middle.toU, middle.toV);
        }
        if (v1 - v0 == 1 && v0 != 1 && runs(cells, u0, v0, u1, v1, false)) {
            Piece<T> middle = cells[1][v0];
            return new Piece<>(BANDS[u0], BANDS[v0], BANDS[u1], BANDS[v1], middle.tile, middle.fromU, middle.fromV, middle.toU, middle.toV);
        }
        return null;
    }

    /** Whether a tile, drawn where it is, shows what every one of these parts does. */
    private static <T> boolean fits(Piece<T>[][] cells, Tile<T> tile, int u0, int v0, int u1, int v1) {
        for (int u = u0; u < u1; u++) {
            for (int v = v0; v < v1; v++) {
                Piece<T> cell = cells[u][v];
                if (!(cell.tile.sprite.equals(tile.sprite) && cell.isInPlace())
                        && !(cell.tile.comparable(tile) && same(cell, tile))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static <T> boolean same(Piece<T> cell, Tile<T> tile) {
        for (int v = 0; v < (cell.v1 - cell.v0) * tile.size / SIZE; v++) {
            for (int u = 0; u < (cell.u1 - cell.u0) * tile.size / SIZE; u++) {
                if (pixel(cell, u, v) != at(tile, cell.u0 * tile.size / SIZE + u, cell.v0 * tile.size / SIZE + v)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Whether these parts of a rim, down the face ({@code down}) or across it, are one line of pixels over and over: that of its middle part. */
    private static <T> boolean runs(Piece<T>[][] cells, int u0, int v0, int u1, int v1, boolean down) {
        Piece<T> middle = down ? cells[u0][1] : cells[1][v0];
        for (int u = u0; u < u1; u++) {
            for (int v = v0; v < v1; v++) {
                Piece<T> cell = cells[u][v];
                if (!cell.tile.comparable(middle.tile)) {
                    return false;
                }
                int scale = cell.tile.size / SIZE;
                for (int y = 0; y < (cell.v1 - cell.v0) * scale; y++) {
                    for (int x = 0; x < (cell.u1 - cell.u0) * scale; x++) {
                        if (pixel(cell, x, y) != (down ? pixel(middle, x, 0) : pixel(middle, 0, y))) {
                            return false;
                        }
                    }
                }
            }
        }
        return true;
    }

    private static <T> boolean empty(Piece<T>[][] cells, int u0, int v0, int u1, int v1) {
        for (int u = u0; u < u1; u++) {
            for (int v = v0; v < v1; v++) {
                Piece<T> cell = cells[u][v];
                if (cell.tile.pixels == null || cell.tile.size % SIZE != 0) {
                    return false;
                }
                int scale = cell.tile.size / SIZE;
                for (int y = 0; y < (cell.v1 - cell.v0) * scale; y++) {
                    for (int x = 0; x < (cell.u1 - cell.u0) * scale; x++) {
                        if (pixel(cell, x, y) >>> 24 != 0) {
                            return false;
                        }
                    }
                }
            }
        }
        return true;
    }

    /** A pixel of a part, counted from the part's own top left. */
    private static int pixel(Piece<?> cell, int u, int v) {
        return at(cell.tile, cell.fromU * cell.tile.size / SIZE + u, cell.fromV * cell.tile.size / SIZE + v);
    }

    private static int at(Tile<?> tile, int x, int y) {
        return tile.pixels[y * tile.size + x];
    }

    /** What pieces look like, {@code size} pixels in a row: what the gametests compare. A pixel nothing is drawn on is 0. */
    public static int[] picture(List<? extends Piece<?>> pieces, int size) {
        int[] picture = new int[size * size];
        Arrays.fill(picture, 0);
        for (Piece<?> piece : pieces) {
            int scale = size / SIZE;
            int wide = (piece.u1 - piece.u0) * scale;
            int high = (piece.v1 - piece.v0) * scale;
            for (int y = 0; y < high; y++) {
                for (int x = 0; x < wide; x++) {
                    // The middle of the pixel, as the graphics card samples it.
                    float u = (piece.fromU + (piece.toU - piece.fromU) * (x + 0.5F) / wide) * piece.tile.size / SIZE;
                    float v = (piece.fromV + (piece.toV - piece.fromV) * (y + 0.5F) / high) * piece.tile.size / SIZE;
                    picture[(piece.v0 * scale + y) * size + piece.u0 * scale + x] = at(piece.tile, (int) u, (int) v);
                }
            }
        }
        return picture;
    }
}
