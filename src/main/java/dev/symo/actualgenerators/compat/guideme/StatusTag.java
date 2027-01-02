package dev.symo.actualgenerators.compat.guideme;

import dev.symo.actualgenerators.guide.GuideStatus;
import guideme.color.SymbolicColor;
import guideme.compiler.IndexingContext;
import guideme.compiler.IndexingSink;
import guideme.compiler.PageCompiler;
import guideme.compiler.tags.BlockTagCompiler;
import guideme.document.block.LytBlockContainer;
import guideme.document.block.LytParagraph;
import guideme.libs.mdast.mdx.model.MdxJsxElementFields;

import java.util.Set;

/** {@code <Status ids="no_light, buffer_full" />}: what a machine says while it stands still, and what to do about it ({@link GuideStatus}). */
final class StatusTag extends BlockTagCompiler {
    @Override
    public Set<String> getTagNames() {
        return Set.of("Status");
    }

    @Override
    protected void compile(PageCompiler compiler, LytBlockContainer parent, MdxJsxElementFields tag) {
        try {
            Pairs lines = new Pairs(false);
            lines.setMarginBottom(GuideCompat.BELOW);
            for (GuideStatus status : GuideStatus.of(tag.getAttributeString("ids", ""))) {
                LytParagraph title = LytParagraph.of(status.title().getString());
                title.modifyStyle(style -> style.color(status.reason().isCalm() ? SymbolicColor.GOLD : SymbolicColor.RED));
                lines.add(title, LytParagraph.of(status.help().getString()));
            }
            parent.append(lines);
        } catch (IllegalArgumentException wrong) {
            parent.appendError(compiler, wrong.getMessage(), tag);
        }
    }

    /** So that whoever types what the window says finds the page that explains it. */
    @Override
    public void index(IndexingContext indexer, MdxJsxElementFields tag, IndexingSink sink) {
        try {
            for (GuideStatus status : GuideStatus.of(tag.getAttributeString("ids", ""))) {
                sink.appendText(tag, status.title().getString() + ": " + status.help().getString());
                sink.appendBreak();
            }
        } catch (IllegalArgumentException wrong) {
            // The page itself says what is wrong with it.
        }
    }
}
