package dev.symo.actualgenerators.machine.multiblock;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The fewest quads a face of a connected block is drawn with.
 *
 * <p>{@link ShellFace} says what the face looks like: nine parts, a rim two pixels wide along each edge,
 * four corners and the middle, each cut out of one of the block's tiles. {@link #lay} is what is drawn: the
 * fewest quads that give the same picture, pixel for pixel. A casing in the middle of a wall is its panel
 * nine times over, and so one quad; a wall's edge is its rim and the rest. Until 2026-12-28 every
 * face was drawn as its nine parts.
 *
 * <p>A face is cut along whole lines only, from edge to edge of the block: a quad's corner in the
 * middle of its neighbour's edge can let a pixel of what lies behind through. The one part that is
 * more than one quad is the corner two rims turn in, on a wall with its corners cut off.
 *
 * <p>The client's {@code ConnectedCasingModel} asks this class once for each look a block can have; it
 * lives outside the client so the gametests can compare the two pictures.
 */
public final class FaceQuads {
    /** Sixteenths of a block. */
    private static final int SIZE = ShellFace.SIZE;
    private static final int RIM = ShellFace.RIM;
    private static final int[] BANDS = {0, RIM, SIZE - RIM, SIZE};
    /** The ways to leave out lines of a side's two: both, the second, the first, none. */
    private static final int[][] CUTS = {{0, 3}, {0, 1, 3}, {0, 2, 3}, {0, 1, 2, 3}};

    /**
     * A tile a face is drawn with.
     *
     * @param pixels its pixels, {@code size} in a row from the top left, each with what shines there while the
     *               machine works in its upper half ({@link #pixel}): two parts are one picture only where both are;
     *               null for one whose pixels are not to be compared, an animated one, which is then only
     *               ever equal to itself
     */
    public record Tile<T>(T sprite, int size, long @Nullable [] pixels) {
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

    /** A ninth of a face: one piece, or the three of a corner two rims turn in, all of one tile. */
    private record Cell<T>(int u0, int v0, int u1, int v1, List<Piece<T>> pieces) {
        private Tile<T> tile() {
            return pieces.getFirst().tile;
        }

        private boolean isInPlace() {
            return pieces.stream().allMatch(Piece::isInPlace);
        }

        /** A pixel of it, counted from its own top left. */
        private long pixel(int u, int v) {
            int scale = tile().size / SIZE;
            for (Piece<T> piece : pieces) {
                int x = u - (piece.u0 - u0) * scale;
                int y = v - (piece.v0 - v0) * scale;
                if (x >= 0 && y >= 0 && x < (piece.u1 - piece.u0) * scale && y < (piece.v1 - piece.v0) * scale) {
                    return at(piece.tile, piece.fromU * scale + x, piece.fromV * scale + y);
                }
            }
            return 0;
        }
    }

    private FaceQuads() {
    }

    /** A pixel as it is drawn and what shines over it, 0 for nothing. */
    public static long pixel(int drawn, int shining) {
        return drawn & 0xFFFFFFFFL | (long) shining << Integer.SIZE;
    }

    /** Whether a tile has nothing in it, nor anything that shines, on this part of a face. */
    public static boolean isEmpty(Tile<?> tile, int u0, int v0, int u1, int v1) {
        if (tile.pixels == null || tile.size % SIZE != 0) {
            return false;
        }
        int scale = tile.size / SIZE;
        for (int y = v0 * scale; y < v1 * scale; y++) {
            for (int x = u0 * scale; x < u1 * scale; x++) {
                if (isSeen(at(tile, x, y))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean isSeen(long pixel) {
        return (int) pixel >>> 24 != 0 || pixel >>> 56 != 0;
    }

    /**
     * The parts of a face that lies in its wall as {@code way} says ({@link ShellFace#pieces}): the {@code rim}
     * where the wall ends, its plate, {@code panel}, where it goes on, the {@code centre} between. No middle
     * where {@code centre} is null: that is a rack's cells, laid on their own.
     */
    public static <T> List<Piece<T>> parts(int way, Tile<T> panel, Tile<T> rim, @Nullable Tile<T> centre) {
        List<Piece<T>> parts = new ArrayList<>();
        for (ShellFace.Piece piece : ShellFace.pieces(way)) {
            Tile<T> tile = piece.rim() ? rim : piece.middle() ? centre : panel;
            if (tile != null) {
                parts.add(new Piece<>(piece.u0(), piece.v0(), piece.u1(), piece.v1(), tile, piece.u0() + piece.alongU(), piece.v0() + piece.alongV(),
                        piece.u1() + piece.alongU(), piece.v1() + piece.alongV()));
            }
        }
        return List.copyOf(parts);
    }

    private static int band(int at) {
        return at < RIM ? 0 : at < SIZE - RIM ? 1 : 2;
    }

    @SuppressWarnings("unchecked")
    private static <T> Cell<T>[][] grid(List<Piece<T>> parts) {
        Cell<T>[][] cells = (Cell<T>[][]) new Cell<?>[3][3];
        for (Piece<T> part : parts) {
            int u = band(part.u0);
            int v = band(part.v0);
            if (cells[u][v] == null) {
                cells[u][v] = new Cell<>(BANDS[u], BANDS[v], BANDS[u + 1], BANDS[v + 1], new ArrayList<>());
            }
            cells[u][v].pieces.add(part);
        }
        return cells;
    }

    /**
     * The fewest quads that draw what {@link #parts} says.
     *
     * @param holes whether the block is drawn with its holes: a part with nothing in it is then left out
     */
    public static <T> List<Piece<T>> lay(int way, Tile<T> panel, Tile<T> rim, @Nullable Tile<T> centre, boolean holes) {
        List<Tile<T>> tiles = centre == null ? List.of(panel, rim) : List.of(centre, panel, rim);
        Cell<T>[][] cells = grid(parts(way, panel, rim, centre));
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

    /** The face cut along these lines, or null where a part between them is not one quad's picture. */
    private static <T> @Nullable List<Piece<T>> cut(Cell<T>[][] cells, List<Tile<T>> tiles, int[] cutU, int[] cutV, boolean holes) {
        List<Piece<T>> laid = new ArrayList<>();
        for (int u = 0; u + 1 < cutU.length; u++) {
            for (int v = 0; v + 1 < cutV.length; v++) {
                if (holes && empty(cells, cutU[u], cutV[v], cutU[u + 1], cutV[v + 1])) {
                    continue;
                }
                List<Piece<T>> pieces = one(cells, tiles, cutU[u], cutV[v], cutU[u + 1], cutV[v + 1]);
                if (pieces == null) {
                    return null;
                }
                laid.addAll(pieces);
            }
        }
        return laid;
    }

    /** The rim round a middle that is laid on its own: a strip along the top and the bottom, and what is left of the sides. */
    private static <T> List<Piece<T>> round(Cell<T>[][] cells, List<Tile<T>> tiles) {
        List<Piece<T>> laid = new ArrayList<>();
        for (int v = 0; v < 3; v += 2) {
            List<Piece<T>> strip = one(cells, tiles, 0, v, 3, v + 1);
            if (strip != null) {
                laid.addAll(strip);
            } else {
                for (int u = 0; u < 3; u++) {
                    laid.addAll(cells[u][v].pieces);
                }
            }
        }
        laid.addAll(cells[0][1].pieces);
        laid.addAll(cells[2][1].pieces);
        return List.copyOf(laid);
    }

    /** One quad that draws the parts from band ({@code u0}, {@code v0}) up to ({@code u1}, {@code v1}), a single part as it is, or null. */
    private static <T> @Nullable List<Piece<T>> one(Cell<T>[][] cells, List<Tile<T>> tiles, int u0, int v0, int u1, int v1) {
        if (u1 - u0 == 1 && v1 - v0 == 1) {
            return cells[u0][v0].pieces;
        }
        for (Tile<T> tile : tiles) {
            if (fits(cells, tile, u0, v0, u1, v1)) {
                return List.of(Piece.inPlace(BANDS[u0], BANDS[v0], BANDS[u1], BANDS[v1], tile));
            }
        }
        // A straight rim: every row of it is the same, so its middle is drawn longer.
        if (u1 - u0 == 1 && u0 != 1 && runs(cells, u0, v0, u1, v1, true)) {
            return List.of(longer(cells[u0][1], u0, v0, u1, v1));
        }
        if (v1 - v0 == 1 && v0 != 1 && runs(cells, u0, v0, u1, v1, false)) {
            return List.of(longer(cells[1][v0], u0, v0, u1, v1));
        }
        return null;
    }

    /** The middle of a rim, which is one piece, drawn over the whole of these bands. */
    private static <T> Piece<T> longer(Cell<T> cell, int u0, int v0, int u1, int v1) {
        Piece<T> middle = cell.pieces.getFirst();
        return new Piece<>(BANDS[u0], BANDS[v0], BANDS[u1], BANDS[v1], middle.tile, middle.fromU, middle.fromV, middle.toU, middle.toV);
    }

    /** Whether a tile, drawn where it is, shows what every one of these parts does. */
    private static <T> boolean fits(Cell<T>[][] cells, Tile<T> tile, int u0, int v0, int u1, int v1) {
        for (int u = u0; u < u1; u++) {
            for (int v = v0; v < v1; v++) {
                Cell<T> cell = cells[u][v];
                if (!(cell.tile().sprite.equals(tile.sprite) && cell.isInPlace())
                        && !(cell.tile().comparable(tile) && same(cell, tile))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static <T> boolean same(Cell<T> cell, Tile<T> tile) {
        for (int v = 0; v < (cell.v1 - cell.v0) * tile.size / SIZE; v++) {
            for (int u = 0; u < (cell.u1 - cell.u0) * tile.size / SIZE; u++) {
                if (cell.pixel(u, v) != at(tile, cell.u0 * tile.size / SIZE + u, cell.v0 * tile.size / SIZE + v)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Whether these parts of a rim, down the face ({@code down}) or across it, are one line of pixels over and over: that of its middle part. */
    private static <T> boolean runs(Cell<T>[][] cells, int u0, int v0, int u1, int v1, boolean down) {
        Cell<T> middle = down ? cells[u0][1] : cells[1][v0];
        for (int u = u0; u < u1; u++) {
            for (int v = v0; v < v1; v++) {
                Cell<T> cell = cells[u][v];
                if (!cell.tile().comparable(middle.tile())) {
                    return false;
                }
                int scale = cell.tile().size / SIZE;
                for (int y = 0; y < (cell.v1 - cell.v0) * scale; y++) {
                    for (int x = 0; x < (cell.u1 - cell.u0) * scale; x++) {
                        if (cell.pixel(x, y) != (down ? middle.pixel(x, 0) : middle.pixel(0, y))) {
                            return false;
                        }
                    }
                }
            }
        }
        return true;
    }

    private static <T> boolean empty(Cell<T>[][] cells, int u0, int v0, int u1, int v1) {
        for (int u = u0; u < u1; u++) {
            for (int v = v0; v < v1; v++) {
                Cell<T> cell = cells[u][v];
                if (cell.tile().pixels == null || cell.tile().size % SIZE != 0) {
                    return false;
                }
                int scale = cell.tile().size / SIZE;
                for (int y = 0; y < (cell.v1 - cell.v0) * scale; y++) {
                    for (int x = 0; x < (cell.u1 - cell.u0) * scale; x++) {
                        if (isSeen(cell.pixel(x, y))) {
                            return false;
                        }
                    }
                }
            }
        }
        return true;
    }

    private static long at(Tile<?> tile, int x, int y) {
        return tile.pixels[y * tile.size + x];
    }

    /** What pieces look like, {@code size} pixels in a row: what the gametests compare. A pixel nothing is drawn on is 0. */
    public static long[] picture(List<? extends Piece<?>> pieces, int size) {
        long[] picture = new long[size * size];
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
