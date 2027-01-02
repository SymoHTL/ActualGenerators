package dev.symo.actualgenerators.compat.guideme;

import dev.symo.actualgenerators.item.Fits;
import guideme.PageAnchor;
import guideme.color.SymbolicColor;
import guideme.compiler.IndexingContext;
import guideme.compiler.IndexingSink;
import guideme.compiler.PageCompiler;
import guideme.compiler.tags.BlockTagCompiler;
import guideme.compiler.tags.MdxAttrs;
import guideme.document.block.LytBlockContainer;
import guideme.document.block.LytHBox;
import guideme.document.block.LytParagraph;
import guideme.document.interaction.GuideTooltip;
import guideme.document.interaction.InteractiveElement;
import guideme.document.interaction.ItemTooltip;
import guideme.indices.ItemIndex;
import guideme.libs.mdast.mdx.model.MdxJsxElementFields;
import guideme.scene.LytItemImage;
import guideme.style.BorderStyle;
import guideme.ui.GuideUiHost;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * {@code <Facts id="photovore"> <Fact label="Range" of="photovore.radius" unit="blocks" /> </Facts>}: the numbers of a machine in
 * a box, and, for the block that {@code id} names, a picture of every upgrade it takes, each a link to its page.
 */
final class FactsTag extends BlockTagCompiler {
    private static final int PADDING = 5;

    @Override
    public Set<String> getTagNames() {
        return Set.of("Facts");
    }

    @Override
    protected void compile(PageCompiler compiler, LytBlockContainer parent, MdxJsxElementFields tag) {
        Pairs box = new Pairs(true);
        box.setPadding(PADDING);
        box.setBackgroundColor(SymbolicColor.BLOCKQUOTE_BACKGROUND);
        box.setBorder(new BorderStyle(SymbolicColor.TABLE_BORDER, 1));
        box.setMarginBottom(GuideCompat.BELOW);
        for (var child : tag.children()) {
            if (child instanceof MdxJsxElementFields fact && "Fact".equals(fact.name())) {
                LytParagraph value = new LytParagraph();
                try {
                    String text = fact.getAttributeString("text", "");
                    value.appendText(text.isEmpty() ? NumberTag.text(fact) : text);
                } catch (IllegalArgumentException wrong) {
                    value.appendError(compiler, wrong.getMessage(), fact);
                }
                box.add(name(fact.getAttributeString("label", "")), value);
            } else if (child instanceof MdxJsxElementFields) {
                parent.appendError(compiler, "Only <Fact> goes into <Facts>", child);
            }
        }
        if (tag.hasAttribute("id")) {
            Item machine = MdxAttrs.getRequiredItem(compiler, parent, tag, "id");
            List<Item> upgrades = machine == null ? List.of() : Fits.upgradesOf(machine);
            if (!upgrades.isEmpty()) {
                LytHBox icons = new LytHBox();
                icons.setGap(2);
                icons.setWrap(false);
                upgrades.forEach(upgrade -> icons.append(new Picture(upgrade, pageOf(compiler, upgrade))));
                box.add(name(I18n.get("guide.actualgenerators.upgrades")), icons);
            }
        }
        parent.append(box);
    }

    @Override
    public void index(IndexingContext indexer, MdxJsxElementFields tag, IndexingSink sink) {
        for (var child : tag.children()) {
            if (child instanceof MdxJsxElementFields fact) {
                sink.appendText(fact, fact.getAttributeString("label", "") + " " + fact.getAttributeString("text", ""));
                sink.appendBreak();
            }
        }
    }

    private static LytParagraph name(String label) {
        LytParagraph name = LytParagraph.of(label);
        name.modifyStyle(style -> style.color(SymbolicColor.GRAY));
        return name;
    }

    private static @Nullable PageAnchor pageOf(PageCompiler compiler, Item item) {
        return compiler.getIndex(ItemIndex.class).get(BuiltInRegistries.ITEM.getKey(item));
    }

    /** An item's picture that says what it is and leads to its page. */
    private static final class Picture extends LytItemImage implements InteractiveElement {
        private final @Nullable PageAnchor page;

        Picture(Item item, @Nullable PageAnchor page) {
            setItem(new ItemStack(item));
            this.page = page;
        }

        @Override
        public boolean mouseClicked(GuideUiHost screen, int x, int y, int button) {
            if (button != 0 || page == null) {
                return false;
            }
            screen.navigateTo(page);
            return true;
        }

        @Override
        public Optional<GuideTooltip> getTooltip(float x, float y) {
            return Optional.of(new ItemTooltip(getItem()));
        }
    }
}
