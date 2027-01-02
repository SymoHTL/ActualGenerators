package dev.symo.actualgenerators.compat.guideme;

import dev.symo.actualgenerators.guide.ConfigSum;
import guideme.compiler.IndexingContext;
import guideme.compiler.IndexingSink;
import guideme.compiler.PageCompiler;
import guideme.compiler.tags.FlowTagCompiler;
import guideme.document.flow.LytFlowParent;
import guideme.libs.mdast.mdx.model.MdxJsxElementFields;
import net.minecraft.client.resources.language.I18n;

import java.util.Set;

/** {@code <Number of="photovore.energyPerLightLevel * 14" unit="FE" />}: a number of the server's config inside a text ({@link ConfigSum}). */
final class NumberTag extends FlowTagCompiler {
    @Override
    public Set<String> getTagNames() {
        return Set.of("Number");
    }

    @Override
    protected void compile(PageCompiler compiler, LytFlowParent parent, MdxJsxElementFields tag) {
        try {
            parent.appendText(text(tag));
        } catch (IllegalArgumentException wrong) {
            parent.appendError(compiler, wrong.getMessage(), tag);
        }
    }

    /** The search looks for words; a number that a server may have changed is none of them. */
    @Override
    public void index(IndexingContext indexer, MdxJsxElementFields tag, IndexingSink sink) {
    }

    /** What {@code of} comes to, or {@code of} to {@code to}, with the unit behind it. */
    static String text(MdxJsxElementFields tag) {
        String unit = tag.getAttributeString("unit", "");
        double from = ConfigSum.of(tag.getAttributeString("of", ""));
        String last = tag.getAttributeString("to", "");
        if (last.isEmpty()) {
            return ConfigSum.written(from, unit);
        }
        double to = ConfigSum.of(last);
        return from == to ? ConfigSum.written(to, unit)
                : I18n.get("guide.actualgenerators.range", ConfigSum.written(from, ""), ConfigSum.written(to, unit));
    }
}
