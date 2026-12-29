package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.world.LightQuads;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * One box of blocks that stands before a light which is drawn nearer to the eye than it is, where the blocks round it would hide it. The depths of the screen know the light
 * only where it is drawn, so what this box hides is left out of it here: a quad the box hides in part is cut along the box's outline, which is a clean edge from everywhere.
 * Where another block stands before the box, the light is seen before that block as it is beside the box, up to the edge at which the box comes into sight.
 *
 * <p>Without a class of the client in it. A quad beside the box costs a few products and is written as it came.
 */
final class BehindBox {
    /** Where the numbers of a corner are: its place, its colour and strength, and which share of the way to the eye it is drawn nearer. */
    private static final int ALPHA = 6;
    private static final int BY = 7;
    private static final int NUMBERS = 8;
    /** Under half a step of a colour on the screen. */
    private static final float DARK = 0.002F;

    /** Blocks that fill a space without a hole, from one corner of it to the other. */
    record Blocks(Vector3f min, Vector3f max) {
        /** Which end looks to the eye on an axis: -1, 1, or 0 where the eye is between the two. */
        private int seen(int axis, Vector3f eye) {
            return eye.get(axis) < min.get(axis) ? -1 : eye.get(axis) > max.get(axis) ? 1 : 0;
        }

        private float end(int axis, int way) {
            return (way < 0 ? min : max).get(axis);
        }

        /** One cut through the eye and each edge of the outline: above 0 is outside of it, on that side. */
        private List<Cut> outline(Vector3f eye) {
            List<Cut> outline = new ArrayList<>();
            Vector3f middle = new Vector3f(min).add(max).mul(0.5F).sub(eye);
            for (int axis = 0; axis < 3; axis++) {
                int one = (axis + 1) % 3;
                int other = (axis + 2) % 3;
                for (int edge = 0; edge < 4; edge++) {
                    int oneEnd = edge % 2 == 0 ? -1 : 1;
                    int otherEnd = edge < 2 ? -1 : 1;
                    boolean oneSeen = seen(one, eye) == oneEnd;
                    boolean otherSeen = seen(other, eye) == otherEnd;
                    // It runs between a face that is seen and one that is not.
                    if (oneSeen != otherSeen) {
                        Vector3f on = new Vector3f().setComponent(one, end(one, oneEnd)).setComponent(other, end(other, otherEnd)).setComponent(axis, min.get(axis)).sub(eye);
                        Vector3f out = new Vector3f().setComponent(axis, 1).cross(on).normalize();
                        out.mul(-Math.signum(out.dot(middle)));
                        outline.add(new Cut(out.x, out.y, out.z, 0, -out.dot(eye)));
                    }
                }
            }
            return outline;
        }
    }

    /** Something that changes evenly from corner to corner of a quad, and above 0 is on one side of a cut through it. */
    private record Cut(float x, float y, float z, float by, float more) {
        /**
         * Above 0 where a light, at its own place, is before a face. One that is drawn {@code by} of the way nearer to the eye has {@code 1 - by} of the way left: how many
         * blocks it is before the face, times that, is what changes evenly.
         */
        private static Cut before(int axis, int way, float face, float eye) {
            return new Cut(axis == 0 ? way : 0, axis == 1 ? way : 0, axis == 2 ? way : 0, way * (face - eye), -way * face);
        }

        /** Above 0 only where it is so many blocks before the face. */
        private Cut further(float blocks) {
            return new Cut(x, y, z, by + blocks, more - blocks);
        }

        private float at(float[] corner) {
            return x * corner[0] + y * corner[1] + z * corner[2] + by * corner[BY] + more;
        }
    }

    private final LightQuads to;
    /** The outline of the box, the faces of it that the eye sees, and the outline of each of the blocks that stand before it. */
    private final List<Cut> outline;
    private final List<Cut> faces = new ArrayList<>();
    private final List<List<Cut>> nearer = new ArrayList<>();
    private final float[][] quad = new float[4][NUMBERS];
    private final List<float[]> whole = List.of(quad);
    private final List<List<float[]>> seen = new ArrayList<>();
    private int corners;

    /** @param round what may stand before the box, all of it on one side of one of its faces */
    BehindBox(LightQuads to, Vector3f eye, Blocks box, List<Blocks> round) {
        this.to = to;
        outline = box.outline(eye);
        for (int axis = 0; axis < 3; axis++) {
            int way = box.seen(axis, eye);
            if (way == 0) {
                continue;
            }
            faces.add(Cut.before(axis, way, box.end(axis, way), eye.get(axis)));
            for (Blocks blocks : round) {
                if (way * (blocks.end(axis, -way) - box.end(axis, way)) >= 0) {
                    nearer.add(blocks.outline(eye));
                }
            }
        }
    }

    /** What writes a light all of which is drawn nearer by one share, whole quads at a time. */
    LightQuads nearer(float by, float soft) {
        return (x, y, z, red, green, blue, alpha) -> corner(by, soft, x, y, z, red, green, blue, alpha);
    }

    /**
     * One corner of four, where it is drawn.
     *
     * @param by   which share of the way to the eye it is nearer than its place
     * @param soft blocks before a face of the box in which the light goes out, so that it does not end in a line on it; 0 for one that goes into the box
     */
    void corner(float by, float soft, float x, float y, float z, float red, float green, float blue, float alpha) {
        float[] corner = quad[corners++];
        corner[0] = x;
        corner[1] = y;
        corner[2] = z;
        corner[3] = red;
        corner[4] = green;
        corner[5] = blue;
        corner[ALPHA] = alpha;
        corner[BY] = by;
        if (corners == quad.length) {
            corners = 0;
            write(soft);
        }
    }

    private void write(float soft) {
        // The eye in the box sees all of it.
        if (outline.isEmpty() || outsideOf(whole, outline)) {
            draw(whole);
            return;
        }
        if (hidden(whole)) {
            return;
        }
        seen.clear();
        // In the two halves it is drawn in.
        boolean less = hide(List.of(quad[0], quad[1], quad[2]), soft);
        less |= hide(List.of(quad[2], quad[3], quad[0]), soft);
        if (less) {
            seen.forEach(this::draw);
        } else {
            draw(whole);
        }
    }

    /** All of a piece is on one side of an outline. */
    private static boolean outsideOf(List<float[]> piece, List<Cut> outline) {
        for (Cut cut : outline) {
            if (side(piece, cut) > 0) {
                return true;
            }
        }
        return false;
    }

    /** All of a piece is behind the box and beside what stands before it: most of what the box hides, and found out without a cut. */
    private boolean hidden(List<float[]> piece) {
        boolean hidden = true;
        for (Cut cut : outline) {
            hidden &= side(piece, cut) < 0;
        }
        for (Cut face : faces) {
            hidden &= side(piece, face) < 0;
        }
        for (List<Cut> blocks : nearer) {
            hidden &= outsideOf(piece, blocks);
        }
        return hidden;
    }

    /** Keeps what is seen of a piece, beside the box or before it, and says whether that is less than all of it. */
    private boolean hide(List<float[]> piece, float soft) {
        int first = seen.size();
        List<float[]> left = inside(piece, outline, seen);
        for (Cut face : faces) {
            left = cut(left, face.further(soft), seen);
        }
        // What is left is on a look at the box, unless something stands before it.
        List<List<float[]>> behind = left.isEmpty() ? List.of() : List.of(left);
        for (List<Cut> blocks : nearer) {
            List<List<float[]>> beside = new ArrayList<>();
            for (List<float[]> each : behind) {
                List<float[]> before = inside(each, blocks, beside);
                if (!before.isEmpty()) {
                    seen.add(before);
                }
            }
            behind = beside;
        }
        if (behind.isEmpty()) {
            whole(piece, first, seen);
            return false;
        }
        if (soft > 0) {
            List<List<float[]>> faded = new ArrayList<>();
            for (List<float[]> each : behind) {
                for (Cut face : faces) {
                    each = cut(each, face, faded);
                }
            }
            for (List<float[]> each : faded) {
                seen.add(each.stream().map(corner -> faded(corner, soft)).toList());
            }
        }
        return true;
    }

    /** What of a piece is inside of an outline; the rest of it goes to {@code outside}, in one piece where that is all of it. */
    private static List<float[]> inside(List<float[]> piece, List<Cut> outline, List<List<float[]>> outside) {
        int before = outside.size();
        List<float[]> inside = outsideOf(piece, outline) ? List.of() : piece;
        // First at the edge it goes furthest beyond: that leaves the fewest pieces.
        for (int i = 0; i < outline.size(); i++) {
            Cut cut = furthest(inside, outline);
            inside = cut == null ? inside : cut(inside, cut, outside);
        }
        if (inside.isEmpty()) {
            whole(piece, before, outside);
        }
        return inside;
    }

    /** The cut that a piece goes furthest above, null where it is above none by more than a hair. */
    private static @Nullable Cut furthest(List<float[]> piece, List<Cut> outline) {
        Cut furthest = null;
        float most = 1.0E-4F;
        for (Cut cut : outline) {
            for (float[] corner : piece) {
                float at = cut.at(corner);
                if (at > most) {
                    most = at;
                    furthest = cut;
                }
            }
        }
        return furthest;
    }

    /** One piece again of what was cut for nothing. */
    private static void whole(List<float[]> piece, int before, List<List<float[]>> pieces) {
        pieces.subList(before, pieces.size()).clear();
        pieces.add(piece);
    }

    private float[] faded(float[] corner, float soft) {
        float most = 0;
        for (Cut face : faces) {
            most = Math.max(most, face.at(corner) / (1 - corner[BY]));
        }
        float[] faded = corner.clone();
        faded[ALPHA] *= Math.min(1, most / soft);
        return faded;
    }

    /** 1 where all of a piece is on the side of a cut that is above 0, -1 where all of it is on the other, 0 where it is on both. */
    private static int side(List<float[]> piece, Cut cut) {
        boolean above = false;
        boolean below = false;
        for (int i = 0; i < piece.size(); i++) {
            float at = cut.at(piece.get(i));
            above |= at > 0;
            below |= at < 0;
        }
        return above && below ? 0 : above ? 1 : -1;
    }

    /** What of a piece is below a cut, nothing for none of it; what is above goes to {@code above}. */
    private static List<float[]> cut(List<float[]> piece, Cut cut, List<List<float[]>> above) {
        int side = piece.isEmpty() ? -1 : side(piece, cut);
        if (side < 0) {
            return piece;
        }
        if (side > 0) {
            above.add(piece);
            return List.of();
        }
        List<float[]> over = new ArrayList<>();
        List<float[]> under = new ArrayList<>();
        for (int i = 0; i < piece.size(); i++) {
            float[] here = piece.get(i);
            float[] next = piece.get((i + 1) % piece.size());
            float from = cut.at(here);
            float to = cut.at(next);
            if (from >= 0) {
                over.add(here);
            }
            if (from <= 0) {
                under.add(here);
            }
            if (from * to < 0) {
                float share = from / (from - to);
                float[] between = new float[NUMBERS];
                for (int number = 0; number < NUMBERS; number++) {
                    between[number] = here[number] + share * (next[number] - here[number]);
                }
                over.add(between);
                under.add(between);
            }
        }
        above.add(over);
        return under;
    }

    /** Writes a piece without a dent in quads, two corners more with each, unless there is nothing to see of it. */
    private void draw(List<float[]> piece) {
        boolean dark = piece != whole;
        for (int i = 0; dark && i < piece.size(); i++) {
            dark = piece.get(i)[ALPHA] < DARK;
        }
        for (int i = 1; !dark && i + 1 < piece.size(); i += 2) {
            draw(piece.get(0));
            draw(piece.get(i));
            draw(piece.get(i + 1));
            draw(piece.get(Math.min(i + 2, piece.size() - 1)));
        }
    }

    private void draw(float[] corner) {
        to.corner(corner[0], corner[1], corner[2], corner[3], corner[4], corner[5], corner[ALPHA]);
    }
}
