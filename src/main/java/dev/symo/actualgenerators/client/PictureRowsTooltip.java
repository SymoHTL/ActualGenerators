package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.item.PictureRows;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import org.joml.Matrix4f;

/** Draws {@link PictureRows} in a tooltip: a picture a row, its name beside it and under that what it does. */
record PictureRowsTooltip(PictureRows rows) implements ClientTooltipComponent {
    /** What an item's tooltip puts every line of its own in. */
    private static final int WHITE = -1;

    private boolean isThere() {
        return !rows.rows().isEmpty() && (!rows.onShift() || Screen.hasShiftDown());
    }

    @Override
    public int getHeight() {
        return isThere() ? rows.height() : 0;
    }

    @Override
    public int getWidth(Font font) {
        return isThere() ? rows.width(font::width) : 0;
    }

    /** Where each row's top left corner is, as the text and the pictures both need it. */
    private void each(Font font, int x, int y, At at) {
        int top = y + (rows.title() == null ? 0 : PictureRows.TITLE);
        int left = x;
        for (int column = 0; column < rows.columns(); column++) {
            for (int row = 0; row < rows.perColumn() && column * rows.perColumn() + row < rows.rows().size(); row++) {
                at.row(rows.rows().get(column * rows.perColumn() + row), left, top + row * PictureRows.ROW);
            }
            left += rows.columnWidth(column, font::width) + PictureRows.BETWEEN_COLUMNS;
        }
    }

    private interface At {
        void row(PictureRows.Row row, int x, int y);
    }

    @Override
    public void renderText(Font font, int x, int y, Matrix4f matrix, MultiBufferSource.BufferSource buffers) {
        if (!isThere()) {
            return;
        }
        if (rows.title() != null) {
            write(font, rows.title().copy().withStyle(ChatFormatting.GRAY), x, y, matrix, buffers);
        }
        each(font, x, y, (row, left, top) -> {
            write(font, row.name(), left + PictureRows.WORDS, top + (row.says() == null ? 4 : 0), matrix, buffers);
            if (row.says() != null) {
                write(font, row.says().copy().withStyle(ChatFormatting.GRAY), left + PictureRows.WORDS, top + 9, matrix, buffers);
            }
        });
    }

    private static void write(Font font, Component text, int x, int y, Matrix4f matrix, MultiBufferSource buffers) {
        font.drawInBatch(text, x, y, WHITE, true, matrix, buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
    }

    @Override
    public void renderImage(Font font, int x, int y, GuiGraphics graphics) {
        if (isThere()) {
            each(font, x, y, (row, left, top) -> graphics.renderItem(row.picture(), left, top));
        }
    }
}
