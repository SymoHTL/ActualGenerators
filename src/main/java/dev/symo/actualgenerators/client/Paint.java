package dev.symo.actualgenerators.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.symo.actualgenerators.menu.Icons;
import dev.symo.actualgenerators.menu.WindowColours;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * The pieces every window of ours is painted with: a steel frame, dark glass in it, thin light lines, and a glow on
 * what is on. Nothing here is a texture: every piece is plain quads of one render type, so a whole window's ground goes
 * to the graphics card in one draw when it is painted inside {@link #together}. The numbers are in
 * {@link WindowColours}; which piece stands where is a window's own matter ({@link Chrome}).
 *
 * <p>What moves (a bar's stripes, the shine on the energy) moves here only, by the clock of the client, and only while the
 * machine works: nothing is sent for it.
 */
final class Paint {
    private Paint() {
    }

    /**
     * Everything the drawing puts down goes out in one draw. Never inside another one: the inner would end the outer. Nor a texture
     * ({@code GuiGraphics.blit}) outside of a scissor: that is drawn at once, and the rest then lies over it.
     */
    static void together(GuiGraphics graphics, Runnable drawing) {
        graphics.drawManaged(drawing);
    }

    // ------------------------------------------------------------------ quads

    static void fill(GuiGraphics graphics, int x, int y, int width, int height, int colour) {
        if (width > 0 && height > 0) {
            graphics.fill(x, y, x + width, y + height, colour);
        }
    }

    /** From one colour at the top to another at the bottom. */
    static void down(GuiGraphics graphics, int x, int y, int width, int height, int top, int bottom) {
        if (width > 0 && height > 0) {
            graphics.fillGradient(x, y, x + width, y + height, top, bottom);
        }
    }

    /** From one colour at the left to another at the right. */
    static void across(GuiGraphics graphics, double x, double y, double width, double height, int left, int right) {
        quad(graphics, x, y, width, height, left, left, right, right);
    }

    /** Ends between two pixels of the window, for what moves: at a scale of 3 there are three of the screen's in one. */
    private static void fine(GuiGraphics graphics, double x, double y, double width, double height, int colour) {
        quad(graphics, x, y, width, height, colour, colour, colour, colour);
    }

    private static void quad(GuiGraphics graphics, double x, double y, double width, double height, int topLeft, int lowLeft, int lowRight, int topRight) {
        if (width <= 0 || height <= 0) {
            return;
        }
        Matrix4f pose = graphics.pose().last().pose();
        VertexConsumer quads = graphics.bufferSource().getBuffer(RenderType.gui());
        float left = (float) x;
        float top = (float) y;
        float right = (float) (x + width);
        float low = (float) (y + height);
        quads.addVertex(pose, left, top, 0).setColor(topLeft);
        quads.addVertex(pose, left, low, 0).setColor(lowLeft);
        quads.addVertex(pose, right, low, 0).setColor(lowRight);
        quads.addVertex(pose, right, top, 0).setColor(topRight);
    }

    /** A box whose four corner pixels are left out. */
    static void round(GuiGraphics graphics, int x, int y, int width, int height, int colour) {
        fill(graphics, x + 1, y, width - 2, height, colour);
        fill(graphics, x, y + 1, 1, height - 2, colour);
        fill(graphics, x + width - 1, y + 1, 1, height - 2, colour);
    }

    /** A line round a box, its four corner pixels left out. */
    static void ring(GuiGraphics graphics, int x, int y, int width, int height, int colour) {
        fill(graphics, x + 1, y, width - 2, 1, colour);
        fill(graphics, x + 1, y + height - 1, width - 2, 1, colour);
        fill(graphics, x, y + 1, 1, height - 2, colour);
        fill(graphics, x + width - 1, y + 1, 1, height - 2, colour);
    }

    /** Light that falls from a box onto what lies round it: three lines, each fainter than the one inside it. */
    static void glow(GuiGraphics graphics, int x, int y, int width, int height, int colour, int strength) {
        ring(graphics, x - 1, y - 1, width + 2, height + 2, WindowColours.at(colour, strength));
        ring(graphics, x - 2, y - 2, width + 4, height + 4, WindowColours.at(colour, strength * 45 / 100));
        ring(graphics, x - 3, y - 3, width + 6, height + 6, WindowColours.at(colour, strength * 18 / 100));
    }

    // ------------------------------------------------------------------ grounds

    /** The steel a window, a panel or an ear is made of. */
    static void hull(GuiGraphics graphics, int x, int y, int width, int height) {
        fill(graphics, x + 2, y, width - 4, height, WindowColours.OUTLINE);
        fill(graphics, x + 1, y + 1, width - 2, height - 2, WindowColours.OUTLINE);
        fill(graphics, x, y + 2, width, height - 4, WindowColours.OUTLINE);
        fill(graphics, x + 2, y + 1, width - 4, height - 2, WindowColours.HULL);
        fill(graphics, x + 1, y + 2, width - 2, height - 4, WindowColours.HULL);
        down(graphics, x + 1, y + 2, width - 2, height - 4, 0x00000000, 0x46000000);
        fill(graphics, x + 2, y + 1, width - 4, 1, WindowColours.HULL_LIGHT);
        fill(graphics, x + 1, y + 2, 1, height - 4, WindowColours.between(WindowColours.HULL, WindowColours.HULL_LIGHT));
        fill(graphics, x + 2, y + height - 2, width - 4, 1, WindowColours.HULL_DARK);
        fill(graphics, x + width - 2, y + 2, 1, height - 4, WindowColours.HULL_DARK);
    }

    /** The line of a window its name stands on, washed with the colour of the machine. */
    static void header(GuiGraphics graphics, int x, int y, int width, int height, int accent) {
        fill(graphics, x, y, width, height, WindowColours.HEADER);
        across(graphics, x, y, width, height, WindowColours.at(accent, 105), WindowColours.at(accent, 0));
        fill(graphics, x, y + height - 1, width, 1, WindowColours.OUTLINE);
        across(graphics, x, y + height - 1, width, 1, WindowColours.at(accent, 255), WindowColours.at(accent, 60));
        fill(graphics, x, y, 2, height - 1, accent);
    }

    /** Dark glass let into the steel, a light line in each corner: what belongs together stands on one. */
    static void glass(GuiGraphics graphics, int x, int y, int width, int height, int corners) {
        round(graphics, x, y, width, height, WindowColours.PANEL);
        down(graphics, x + 1, y + 1, width - 2, height - 2, 0x0CFFFFFF, 0x00FFFFFF);
        ring(graphics, x, y, width, height, WindowColours.PANEL_LINE);
        int right = x + width - 1;
        int bottom = y + height - 1;
        fill(graphics, x + 1, y, 5, 1, corners);
        fill(graphics, x, y + 1, 1, 5, corners);
        fill(graphics, right - 5, y, 5, 1, corners);
        fill(graphics, right, y + 1, 1, 5, corners);
        fill(graphics, x + 1, bottom, 5, 1, corners);
        fill(graphics, x, bottom - 5, 1, 5, corners);
        fill(graphics, right - 5, bottom, 5, 1, corners);
        fill(graphics, right, bottom - 5, 1, 5, corners);
    }

    /** A hole something lies in: a gauge, a number, a text being typed. */
    static void well(GuiGraphics graphics, int x, int y, int width, int height) {
        round(graphics, x, y, width, height, WindowColours.EDGE);
        fill(graphics, x + 1, y + 1, width - 2, height - 2, WindowColours.WELL);
    }

    /** The frame of a slot whose item stands at x, y. */
    static void slot(GuiGraphics graphics, int x, int y) {
        round(graphics, x - 1, y - 1, 18, 18, WindowColours.EDGE);
        fill(graphics, x, y, 16, 16, WindowColours.WELL);
        down(graphics, x, y, 16, 16, 0x00FFFFFF, 0x1AFFFFFF);
    }

    // ------------------------------------------------------------------ keys

    /**
     * A key: unlit in the steel's own grey, or lit in a colour with its light round it. {@code WindowColours.isPlain} says
     * which colours are no light.
     */
    static void key(GuiGraphics graphics, int x, int y, int width, int height, int colour, boolean hovered) {
        if (WindowColours.isPlain(colour)) {
            round(graphics, x, y, width, height, hovered ? WindowColours.EDGE_HOVERED : WindowColours.EDGE);
            fill(graphics, x + 1, y + 1, width - 2, height - 2, WindowColours.KEY);
            fill(graphics, x + 1, y + 1, width - 2, 1, WindowColours.KEY_LIGHT);
            fill(graphics, x + 1, y + height - 2, width - 2, 1, WindowColours.KEY_DARK);
        } else {
            glow(graphics, x, y, width, height, colour, 60);
            round(graphics, x, y, width, height, WindowColours.opaque(colour));
            fill(graphics, x + 1, y + 1, width - 2, height - 2, WindowColours.ground(colour));
            down(graphics, x + 1, y + 1, width - 2, height - 2, WindowColours.at(colour, 60), WindowColours.at(colour, 0));
        }
        if (hovered) {
            fill(graphics, x + 1, y + 1, width - 2, height - 2, WindowColours.HOVER);
        }
    }

    /** A picture in its two inks; what runs on in a row is one quad. */
    static void icon(GuiGraphics graphics, String[] rows, int x, int y, int ink, int second) {
        for (int row = 0; row < rows.length; row++) {
            String line = rows[row];
            int from = 0;
            while (from < line.length()) {
                char pixel = line.charAt(from);
                int to = from + 1;
                while (to < line.length() && line.charAt(to) == pixel) {
                    to++;
                }
                if (pixel != '.') {
                    int colour = switch (pixel) {
                        case '+' -> second;
                        case 'r' -> WindowColours.REDSTONE_RED;
                        default -> ink;
                    };
                    fill(graphics, x + from, y + row, to - from, 1, colour);
                }
                from = to;
            }
        }
    }

    /** A picture as it stands on a key of that colour. */
    static void icon(GuiGraphics graphics, Icons.Icon icon, int x, int y, int key) {
        icon(graphics, icon.rows(), x, y, WindowColours.pictureInk(key), WindowColours.pictureShade(key));
    }

    /** A lamp of four pixels, breathing while what it stands for goes on. */
    static void lamp(GuiGraphics graphics, int x, int y, int colour, boolean breathes) {
        double light = breathes ? 0.65 + 0.35 * Math.sin(seconds() * Math.TAU) : 0.6;
        fill(graphics, x, y, 4, 4, WindowColours.opaque(colour));
        glow(graphics, x, y, 4, 4, colour, (int) (150 * light));
    }

    // ------------------------------------------------------------------ bars

    /** Energy in its well, in steps of three pixels; a shine runs up it while energy comes or goes. */
    static void energy(GuiGraphics graphics, int x, int y, int width, int height, double share, boolean flows) {
        well(graphics, x - 1, y - 1, width + 2, height + 2);
        int filled = share <= 0 ? 0 : Math.max(1, (int) Math.round((height - 2) * Math.min(1, share)));
        int bottom = y + height - 1;
        double shine = flows ? seconds() * 26 % (height + 14) : -100;
        for (int step = 0; step * 4 < height - 2; step++) {
            int low = step * 4;
            int high = Math.min(low + 3, height - 2);
            int lit = Math.clamp(filled - low, 0, high - low);
            fill(graphics, x + 2, bottom - high, width - 4, high - low - lit, WindowColours.UNLIT);
            if (lit == 0) {
                continue;
            }
            int top = bottom - low - lit;
            int colour = WindowColours.towards(WindowColours.ENERGY_LOW, WindowColours.ENERGY_HIGH, low / (float) (height - 2));
            fill(graphics, x + 2, top, width - 4, lit, colour);
            fill(graphics, x + 2, top, 2, lit, 0x5AFFFFFF);
            double near = 1 - Math.abs(low + 1 - shine) / 7;
            if (near > 0) {
                fill(graphics, x + 2, top, width - 4, lit, WindowColours.at(WindowColours.INK_WHITE, (int) (120 * near)));
            }
        }
    }

    /** The same lying down, filled from the left. */
    static void energyAcross(GuiGraphics graphics, int x, int y, int width, int height, double share, boolean flows) {
        well(graphics, x - 1, y - 1, width + 2, height + 2);
        int filled = share <= 0 ? 0 : Math.max(1, (int) Math.round((width - 2) * Math.min(1, share)));
        double shine = flows ? seconds() * 40 % (width + 14) : -100;
        for (int low = 0; low < width - 2; low += 4) {
            int high = Math.min(low + 3, width - 2);
            int lit = Math.clamp(filled - low, 0, high - low);
            int from = x + 1 + low;
            fill(graphics, from + lit, y + 2, high - low - lit, height - 4, WindowColours.UNLIT);
            if (lit == 0) {
                continue;
            }
            fill(graphics, from, y + 2, lit, height - 4,
                    WindowColours.towards(WindowColours.ENERGY_LOW, WindowColours.ENERGY_HIGH, low / (float) (width - 2)));
            fill(graphics, from, y + 2, lit, 2, 0x5AFFFFFF);
            double near = 1 - Math.abs(low + 1 - shine) / 7;
            if (near > 0) {
                fill(graphics, from, y + 2, lit, height - 4, WindowColours.at(WindowColours.INK_WHITE, (int) (120 * near)));
            }
        }
    }

    /** The striped green bar ("B", 2026-12-26), its stripes running while the machine works. */
    static void progress(GuiGraphics graphics, int x, int y, int width, int height, double share, boolean runs) {
        well(graphics, x, y, width, height);
        int inner = width - 4;
        double filled = inner * Math.clamp(share, 0.0, 1.0);
        double shift = runs ? seconds() * 16 % 8 : 0;
        for (int row = 0; row < height - 4; row++) {
            double middle = (height - 5) / 2.0;
            int lean = (int) ((height - 4) / 2.0 - Math.abs(row - middle));
            stripes(graphics, x + 2, y + 2 + row, 0, filled, lean + shift, WindowColours.PROGRESS, WindowColours.PROGRESS_DARK);
            stripes(graphics, x + 2, y + 2 + row, filled, inner, lean + shift, WindowColours.UNLIT_STRIPE, WindowColours.UNLIT_GAP);
        }
        if (filled > 0) {
            fine(graphics, x + 2, y + 2, filled, 1, 0x78C6FFD0);
            double end = Math.min(1, filled);
            fine(graphics, x + 2 + filled - end, y + 2, end, height - 4, WindowColours.PROGRESS_LINE);
            across(graphics, x + 2 + filled, y + 2, Math.min(8, inner - filled), height - 4,
                    WindowColours.at(WindowColours.GOOD, 110), WindowColours.at(WindowColours.GOOD, 0));
        }
    }

    /** One row of stripes from {@code from} to {@code to}: five pixels of the one, three of the other. */
    private static void stripes(GuiGraphics graphics, int x, int y, double from, double to, double shift, int stripe, int gap) {
        double at = from;
        while (at < to) {
            double phase = Mth.positiveModulo(at - shift, 8.0);
            // At the seam of two stripes nothing of either may be left: it goes on all the same.
            double end = Math.min(to, at + Math.max(0.01, phase < 5 ? 5 - phase : 8 - phase));
            fine(graphics, x + at, y, end - at, 1, phase < 5 ? stripe : gap);
            at = end;
        }
    }

    /** A bar that fills to the right in one colour: warm-up, overclock, fuel. */
    static void bar(GuiGraphics graphics, int x, int y, int width, int height, double share, int colour) {
        well(graphics, x - 1, y - 1, width + 2, height + 2);
        double filled = width * Math.clamp(share, 0.0, 1.0);
        if (filled > 0) {
            across(graphics, x, y, filled, height, WindowColours.ground(colour), WindowColours.opaque(colour));
            fine(graphics, x, y, filled, 1, 0x50FFFFFF);
            double end = Math.min(1, filled);
            fine(graphics, x + filled - end, y, end, height, WindowColours.towards(colour, WindowColours.INK_WHITE, 0.6F));
        }
    }

    /** A column that fills to the top in one colour: heat, light, pressure. */
    static void column(GuiGraphics graphics, int x, int y, int width, int height, double share, int low, int high) {
        well(graphics, x - 1, y - 1, width + 2, height + 2);
        double filled = share <= 0 ? 0 : Math.max(1, height * Math.min(1, share));
        if (filled > 0) {
            int top = WindowColours.towards(low, high, (float) filled / height);
            int bottom = WindowColours.opaque(low);
            quad(graphics, x, y + height - filled, width, filled, top, bottom, bottom, top);
            fine(graphics, x, y + height - filled, width, 1, WindowColours.towards(top, WindowColours.INK_WHITE, 0.6F));
        }
        pane(graphics, x, y, width, height);
    }

    /** The light on the glass of a tank or a gauge, over what is in it. */
    static void pane(GuiGraphics graphics, int x, int y, int width, int height) {
        across(graphics, x + 1, y + 1, 4, height - 2, 0x3CFFFFFF, 0x00FFFFFF);
        for (int mark = 1; mark < 4; mark++) {
            fill(graphics, x + width - 4, y + height * mark / 4, 4, 1, 0x50FFFFFF);
        }
    }

    /** The client's clock in seconds, never large enough to lose its fractions. */
    static double seconds() {
        return Util.getMillis() % 3_600_000 / 1000.0;
    }
}
