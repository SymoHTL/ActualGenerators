package dev.symo.actualgenerators.compat.guideme;

import guideme.GuidePageChange;
import guideme.PageAnchor;
import guideme.compiler.IdUtils;
import guideme.compiler.ParsedGuidePage;
import guideme.indices.ItemIndex;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Where the guide opens for an item: at the part of its page that is about it. GuideME knows only the page, so a page about
 * twenty materials opened at its top for each of them, and what was asked for stood three screens further down.
 *
 * <p>A page names its parts in its front matter, {@code item_sections}: the name of an {@code <a name="..." />} in one of its
 * headings, and the items that part is about. An item in none of them opens the page at its top. Links between pages
 * ({@code <ItemLink>}) ask the same index, so they lead to the same place.
 */
public final class ItemSections extends ItemIndex {
    private static final String FIELD = "item_sections";

    private final Map<ResourceLocation, String> sections = new HashMap<>();

    @Override
    public PageAnchor get(ResourceLocation item) {
        PageAnchor page = super.get(item);
        String section = sections.get(item);
        return page == null || section == null ? page : new PageAnchor(page.pageId(), section);
    }

    @Override
    public void rebuild(List<ParsedGuidePage> pages) {
        super.rebuild(pages);
        read(pages);
    }

    @Override
    public void update(List<ParsedGuidePage> pages, List<GuidePageChange> changes) {
        super.update(pages, changes);
        read(pages);
    }

    private void read(List<ParsedGuidePage> pages) {
        sections.clear();
        for (ParsedGuidePage page : pages) {
            if (page.getFrontmatter().additionalProperties().get(FIELD) instanceof Map<?, ?> named) {
                named.forEach((section, items) -> {
                    if (items instanceof List<?> ids) {
                        ids.forEach(id -> sections.put(IdUtils.resolveId(String.valueOf(id), page.getId().getNamespace()), String.valueOf(section)));
                    }
                });
            }
        }
    }
}
