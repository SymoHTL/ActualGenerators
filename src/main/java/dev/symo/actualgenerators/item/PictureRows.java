package dev.symo.actualgenerators.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.ToIntFunction;
import java.util.stream.IntStream;

/**
 * A part of a tooltip that shows things by their pictures: what goes into a tool, or every machine an upgrade fits. Under an item
 * it is there while Shift is held, and a line of the tooltip says so ({@link #hint}); in a window it is always there.
 * {@code client/PictureRowsTooltip} draws it, by the sizes that stand here.
 *
 * @param title   above the rows, or null where the tooltip has a line of its own for that
 * @param onShift whether it waits for Shift
 */
public record PictureRows(@Nullable Component title, List<Row> rows, boolean onShift) implements TooltipComponent {
    public static final int ROW = 18;
    public static final int TITLE = 11;
    /** Where a row's words begin, beside the picture. */
    public static final int WORDS = 18;
    public static final int BETWEEN_COLUMNS = 6;
    /** A longer list of names alone goes on in the next column, so it stays on the smallest screen. */
    private static final int MOST_IN_A_COLUMN = 11;

    /** A picture, what it is called, and what it does there where there is something to say. */
    public record Row(ItemStack picture, Component name, @Nullable Component says) {
    }

    /** Every machine that takes something, by picture and name. */
    public static PictureRows machines(List<? extends Item> into) {
        return new PictureRows(null, into.stream().map(item -> new Row(new ItemStack(item), item.getDescription(), null)).toList(), true);
    }

    public int columns() {
        return Math.max(1, (rows.size() + MOST_IN_A_COLUMN - 1) / MOST_IN_A_COLUMN);
    }

    public int perColumn() {
        return (rows.size() + columns() - 1) / columns();
    }

    /** Its height while it is there. */
    public int height() {
        return (title == null ? 0 : TITLE) + perColumn() * ROW;
    }

    /** How wide a column is, by whoever measures a text: the game's letters on a client, their table in a test. */
    public int columnWidth(int column, ToIntFunction<Component> measured) {
        return rows.stream().skip((long) column * perColumn()).limit(perColumn()).mapToInt(row -> WORDS + Math.max(measured.applyAsInt(row.name()),
                row.says() == null ? 0 : measured.applyAsInt(row.says()))).max().orElse(0);
    }

    /** Its width while it is there. */
    public int width(ToIntFunction<Component> measured) {
        int all = IntStream.range(0, columns()).map(column -> columnWidth(column, measured)).sum() + (columns() - 1) * BETWEEN_COLUMNS;
        return title == null ? all : Math.max(all, measured.applyAsInt(title));
    }

    /** The last line of a tooltip that has more to show: with Shift held the pictures stand in the place of its other lines. */
    public static Component hint(Component what) {
        return Component.translatable("item.actualgenerators.shift_for", what);
    }
}
