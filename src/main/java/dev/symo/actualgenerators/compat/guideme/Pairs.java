package dev.symo.actualgenerators.compat.guideme;

import guideme.document.LytRect;
import guideme.document.block.LytBlock;
import guideme.document.block.LytBox;
import guideme.document.block.LytParagraph;
import guideme.layout.LayoutContext;
import guideme.style.ResolvedTextStyle;

import java.util.ArrayList;
import java.util.List;

/**
 * Lines of a name and what belongs to it, each of the two in a column as wide as its widest text: GuideME's own tables give
 * every column the same width, which leaves a hole behind "Range".
 */
final class Pairs extends LytBox {
    private static final int BETWEEN = 10;
    private static final int LINE = 3;

    private final List<LytParagraph> names = new ArrayList<>();
    private final List<LytBlock> values = new ArrayList<>();
    private final boolean fitted;

    /** @param fitted only as wide as it has to be, with the values at the right; otherwise as wide as the page, with values that wrap */
    Pairs(boolean fitted) {
        this.fitted = fitted;
    }

    void add(LytParagraph name, LytBlock value) {
        names.add(name);
        values.add(value);
        append(name);
        append(value);
    }

    @Override
    protected LytRect computeBoxLayout(LayoutContext context, int x, int y, int width) {
        int nameWidth = 0;
        int valueWidth = 0;
        for (int line = 0; line < names.size(); line++) {
            nameWidth = Math.max(nameWidth, widthOf(context, names.get(line), width));
            valueWidth = Math.max(valueWidth, widthOf(context, values.get(line), width));
        }
        int valueX = x + nameWidth + BETWEEN;
        int room = Math.max(20, x + width - valueX);
        int right = valueX + Math.min(valueWidth, room);
        int nextY = y;
        for (int line = 0; line < names.size(); line++) {
            LytBlock value = values.get(line);
            int from = fitted ? Math.max(valueX, right - widthOf(context, value, width)) : valueX;
            LytRect left = names.get(line).layout(context, x, nextY, nameWidth + 1);
            LytRect beside = value.layout(context, from, nextY, x + width - from + 1);
            nextY = Math.max(left.bottom(), beside.bottom()) + LINE;
        }
        return new LytRect(x, y, (fitted ? right : x + width) - x, Math.max(0, nextY - LINE - y));
    }

    /** How wide it is on one line. */
    private static int widthOf(LayoutContext context, LytBlock block, int room) {
        if (!(block instanceof LytParagraph text)) {
            return block.layout(context, 0, 0, room).width();
        }
        ResolvedTextStyle style = text.resolveStyle();
        return (int) Math.ceil(text.getTextContent().codePoints().mapToDouble(letter -> context.getAdvance(letter, style)).sum());
    }
}
