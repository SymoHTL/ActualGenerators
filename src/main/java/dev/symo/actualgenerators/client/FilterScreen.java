package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.logistics.Chemicals;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.FilterThings;
import dev.symo.actualgenerators.logistics.NamePattern;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.menu.Accents;
import dev.symo.actualgenerators.menu.FilterMenu;
import dev.symo.actualgenerators.menu.FilterTermsLayout;
import dev.symo.actualgenerators.menu.FilterWindowText;
import dev.symo.actualgenerators.menu.Icons;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.SecondPress;
import dev.symo.actualgenerators.menu.WhatFits;
import dev.symo.actualgenerators.menu.WindowAnswer;
import dev.symo.actualgenerators.menu.WindowColours;
import dev.symo.actualgenerators.network.SetFilterPayload;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * A Filter item's window, in pages over one menu.
 *
 * <p>The <b>list</b> page: one Add button, then a row per entry (picture, name, its marks, a
 * remove button). Add asks item, tag, mod or name and opens that entry's page for a new entry; a
 * click on a row opens the page for that one. The <b>item</b> page: a slot to click the item into
 * (right for the fluid inside it), its data as text to edit with Apply under it and a Match/Ignore
 * switch, and IN, OUT and allow-or-block. The <b>tag</b>, <b>mod</b> and <b>name</b> pages: the same
 * slot and switches, a box to type into, and under it the tags or the mods to pick from, or what the
 * name fits. <b>More</b> is the entry's numbers and further conditions ({@link FilterTermsPage}). Back
 * or Escape goes one page up.
 *
 * <p>Every box drawn is one of the menu's, so the layout test sees them all. The text editors are
 * vanilla widgets over those boxes; while one has focus every key is its own, the inventory key
 * included. What stands in a box counts when the player leaves it, by Enter, Tab, a click elsewhere or
 * closing the window; Escape puts back what was. A box to search in (tags, mods) is the exception: only
 * Enter or a click on a row picks. Whatever is set is set on this side at once and sent, so the next click
 * works on what the player sees and not on what the server last said.
 */
public class FilterScreen extends AbstractContainerScreen<FilterMenu> {
    /** Which page is up. */
    public enum Page { LIST, ITEM, TAG, MOD, NAME, MORE }

    private static final int DATA_TEXT_LIMIT = 1 << 14;

    private Page page = Page.LIST;
    /** Whether Add has opened into its four choices. */
    private boolean adding;
    /** The entry a page edits; -1 for a new one nothing has been written into yet. */
    private int index = -1;
    /** The first entry shown on the list; the wheel moves it. */
    private int first;
    /** The first row shown under a page's box. */
    private int scroll;
    /** The item page's data as text; the box of the tag, the mod and the name page. Each lives while its page is up. */
    private @Nullable MultiLineEditBox dataEditor;
    private @Nullable EditBox lineEditor;
    private final FilterTermsPage terms = new FilterTermsPage();
    /** Every item, fluid and chemical there is, to show what an entry stands for. */
    private final FilterThings things = new FilterThings();
    /** What the data editor was last loaded with, so a change from the server shows and typing is not overwritten. */
    private String dataShown = "";
    /** What became of the last Apply. */
    private Component dataStatus = Component.empty();
    private boolean dataStatusBad;
    /** Reset, and taking an entry with something of its own off, ask before they do it. */
    private final SecondPress asked = new SecondPress();
    /** The list as it stood when something was asked last. */
    private FilterContents asking = FilterContents.EMPTY;
    /** The box whose text was refused, red until something else is typed. */
    private @Nullable EditBox refused;

    public FilterScreen(FilterMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = FilterMenu.WIDTH;
        this.imageHeight = FilterMenu.HEIGHT;
        this.inventoryLabelY = FilterMenu.HEIGHT - 94;
    }

    @Override
    protected void init() {
        super.init();
        asked.forget();
        refreshEditors();
    }

    @Override
    public void resize(Minecraft minecraft, int width, int height) {
        TypedText.keep(this, () -> super.resize(minecraft, width, height));
    }

    /** The editors belong to their pages: the item page's data box, the one line of the list pages, the boxes of More. */
    private void refreshEditors() {
        if (dataEditor != null) {
            removeWidget(dataEditor);
            dataEditor = null;
        }
        if (lineEditor != null) {
            removeWidget(lineEditor);
            lineEditor = null;
        }
        terms.boxes().forEach(this::removeWidget);
        refused = null;
        dataStatus = Component.empty();
        FilterContents.Entry entry = menu.entry(index);
        switch (page) {
            case ITEM -> {
                if (!entry.isChemical()) {
                    openDataEditor(entry);
                }
            }
            case TAG, MOD, NAME -> openLineEditor(entry);
            case MORE -> terms.open(font, leftPos, topPos, entry, () -> refused = null).forEach(this::addRenderableWidget);
            case LIST -> {
            }
        }
    }

    private void openDataEditor(FilterContents.Entry entry) {
        MachineLayout.Box box = FilterMenu.ENTRY_DATA;
        MultiLineEditBox editor = new MultiLineEditBox(font, leftPos + box.x(), topPos + box.y(), box.width(), box.height(),
                Component.translatable("gui.actualgenerators.filter.entry.data.placeholder"),
                Component.translatable("gui.actualgenerators.filter.entry.data"));
        editor.setCharacterLimit(DATA_TEXT_LIMIT);
        dataShown = dataText(entry);
        editor.setValue(dataShown);
        dataEditor = addRenderableWidget(editor);
    }

    private void openLineEditor(FilterContents.Entry entry) {
        MachineLayout.Box box = FilterMenu.ENTRY_TEXT_BOX;
        Component hint = Component.translatable(switch (page) {
            case MOD -> "gui.actualgenerators.filter.entry.mod.box";
            case NAME -> "gui.actualgenerators.filter.entry.name.box";
            default -> "gui.actualgenerators.filter.entry.tag.box";
        });
        EditBox editor = new EditBox(font, leftPos + box.x() + 3, topPos + box.y() + 2, box.width() - 6, 9, hint);
        Chrome.dressTextBox(editor, hint);
        editor.setMaxLength(page == Page.NAME ? NamePattern.LONGEST : 128);
        editor.setValue(lineText(entry));
        editor.setResponder(text -> {
            editor.setTextColor(Chrome.TYPED);
            refused = null;
            scroll = 0;
        });
        lineEditor = addRenderableWidget(editor);
    }

    /** What the entry has to say in the one line of its page; a mod is searched for there, so its line starts empty. */
    private String lineText(FilterContents.Entry entry) {
        return page == Page.TAG ? entry.tag().map(tag -> "#" + tag).orElse("")
                : page == Page.NAME ? entry.terms().name().text() : "";
    }

    /** The server's word on the entry reaches the editors when nobody is typing in them. */
    @Override
    protected void containerTick() {
        super.containerTick();
        FilterContents contents = menu.contents();
        if (contents != asking && !contents.equals(asking)) {
            // The entry that was asked about may stand somewhere else now.
            asked.forget();
        }
        asking = contents;
        FilterContents.Entry entry = menu.entry(index);
        if (page == Page.MORE && entry.isEmpty()) {
            open(Page.LIST, -1);
            return;
        }
        if (page == Page.ITEM && (dataEditor == null) != entry.isChemical() || page == Page.MORE && terms.isOutdated(entry)) {
            // The picture became a chemical, which has no data to edit, or stopped being one; or a switch took a row away.
            refreshEditors();
        }
        if (dataEditor != null && !dataEditor.isFocused()) {
            String text = dataText(entry);
            if (!text.equals(dataShown)) {
                dataShown = text;
                dataEditor.setValue(text);
            }
        }
        if (lineEditor != null && page != Page.MOD && !lineEditor.isFocused()) {
            String text = lineText(entry);
            if (!text.equals(lineEditor.getValue())) {
                lineEditor.setValue(text);
            }
        }
        if (page == Page.MORE) {
            terms.show(entry);
        }
    }

    // ------------------------------------------------------------------ what is typed

    /** The one-line box the player is typing in. */
    private @Nullable EditBox typing() {
        return getFocused() instanceof EditBox box && box.isFocused() ? box : null;
    }

    /** What stands in the box the player is in becomes the entry's; false for a text that says nothing there, which turns red. */
    private boolean take(EditBox box) {
        FilterContents.Entry entry = menu.entry(index);
        FilterContents.Entry next;
        if (page == Page.MORE) {
            next = terms.typed(box, entry, things);
        } else if (page == Page.NAME) {
            FilterContents.Entry named = FilterContents.Entry.ofName(NamePattern.of(box.getValue()));
            next = named.isEmpty() ? null : entry.standingFor(named);
        } else {
            next = firstRow(entry);
        }
        if (next == null) {
            box.setTextColor(Chrome.TYPED_BAD);
            refused = box;
            return false;
        }
        if (!next.equals(entry)) {
            send(index, next);
        }
        return true;
    }

    /** Leaving a box by anything but Escape takes what stands in it, where it can be read; a box to search in only closes. */
    private void leave() {
        EditBox box = typing();
        if (box != null && (page == Page.NAME || page == Page.MORE)) {
            take(box);
            box.setTextColor(Chrome.TYPED);
            refused = null;
        }
        setFocused(null);
    }

    /** Enter on a page to pick from: the tag as it was typed, or the first mod under the box. */
    private @Nullable FilterContents.Entry firstRow(FilterContents.Entry entry) {
        if (lineEditor == null) {
            return null;
        }
        if (page == Page.MOD) {
            List<String> mods = things.mods(lineEditor.getValue());
            return mods.isEmpty() ? null : entry.standingFor(FilterContents.Entry.ofMod(mods.getFirst()));
        }
        ResourceLocation tag = things.tag(lineEditor.getValue());
        return tag == null ? null : withTag(entry, tag);
    }

    // ------------------------------------------------------------------ for whoever drops things in

    public Page page() {
        return page;
    }

    /** The index of the entry on the top row of the list. */
    public int firstRow() {
        return first;
    }

    /** The entry an open page edits, or -1 for a new one. */
    public int editingIndex() {
        return index;
    }

    /**
     * Writes a picture into the entry a page edits, or adds one for a new entry, keeping the
     * switches and the numbers the entry had. On the tag page a tag already chosen stays, the picture
     * being only a picture there, and a fresh entry takes the picture's first tag; on the mod page the
     * picture says which mod, on the name page which name. For a new entry, the page moves on to the
     * index the entry lands at, which is the end of the list.
     */
    public void acceptPicture(int at, FilterContents.Entry picture) {
        if (picture.isEmpty()) {
            return;
        }
        FilterContents.Entry existing = menu.entry(at);
        ResourceLocation id = picture.pictureId();
        send(at, switch (page == Page.MORE ? pageOf(existing) : page) {
            case TAG -> {
                FilterContents.Entry next = existing.tag().map(picture::withTag).orElseGet(() -> withFirstTag(picture));
                yield next.isGroup() ? existing.standingFor(next) : pictured(existing, next);
            }
            case MOD -> existing.standingFor(FilterContents.Entry.ofMod(id.getNamespace()));
            case NAME -> existing.standingFor(FilterContents.Entry.ofName(NamePattern.of(id.getPath())));
            case LIST, ITEM, MORE -> pictured(existing, picture);
        });
    }

    private static FilterContents.Entry pictured(FilterContents.Entry existing, FilterContents.Entry picture) {
        return existing.isEmpty() ? picture : existing.repictured(picture);
    }

    /** The page an entry is edited on. */
    private static Page pageOf(FilterContents.Entry entry) {
        return switch (entry.kind()) {
            case TAG -> Page.TAG;
            case MOD -> Page.MOD;
            case NAME -> Page.NAME;
            case EXACT, DAMAGED, ENCHANTED -> Page.ITEM;
        };
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        if (page == Page.ITEM && !dataStatus.getString().isEmpty() && over(mouseX, mouseY, FilterMenu.ENTRY_DATA_STATUS)) {
            graphics.renderTooltip(font, font.split(dataStatus, 220), mouseX, mouseY);
            return;
        }
        List<Component> lines = page == Page.LIST ? listTooltip(mouseX, mouseY) : pageTooltip(mouseX, mouseY);
        if (refused != null) {
            Chrome.sayWhatFits(graphics, font, refused, whatFits(refused));
        } else if (!lines.isEmpty()) {
            Chrome.tooltip(graphics, font, lines, mouseX, mouseY);
        } else {
            renderTooltip(graphics, mouseX, mouseY);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        // Labels are drawn from the window's own corner, so the lines' boxes are their places as they are.
        Chrome.drawLine(graphics, font, 0, 0, switch (page) {
            case LIST -> menu.answer() == WindowAnswer.NONE ? FilterWindowText.title(title.getString()) : menu.answer().line(FilterMenu.TITLE);
            case ITEM -> FilterWindowText.entryTitle(FilterContents.Kind.EXACT);
            case TAG -> FilterWindowText.entryTitle(FilterContents.Kind.TAG);
            case MOD -> FilterWindowText.entryTitle(FilterContents.Kind.MOD);
            case NAME -> FilterWindowText.entryTitle(FilterContents.Kind.NAME);
            case MORE -> FilterWindowText.moreTitle();
        });
        if (page == Page.LIST && !menu.isInAPad()) {
            Chrome.drawLine(graphics, font, 0, 0, FilterWindowText.inventory(playerInventoryTitle));
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        Chrome.panel(graphics, leftPos, topPos, imageWidth, imageHeight);
        for (Slot slot : menu.slots) {
            if (!slot.isActive()) {
                continue;
            }
            Chrome.slotFrame(graphics, leftPos + slot.x, topPos + slot.y);
        }
        switch (page) {
            case LIST -> drawList(graphics, mouseX, mouseY);
            case ITEM, TAG, MOD, NAME, MORE -> drawEntryPage(graphics, mouseX, mouseY);
        }
    }

    private void drawList(GuiGraphics graphics, int mouseX, int mouseY) {
        if (adding) {
            button(graphics, FilterMenu.ADD_ITEM_BUTTON, Chrome.ACCENT, FilterWindowText.addItem(), mouseX, mouseY);
            button(graphics, FilterMenu.ADD_TAG_BUTTON, Chrome.ACCENT, FilterWindowText.addTag(), mouseX, mouseY);
            button(graphics, FilterMenu.ADD_MOD_BUTTON, Chrome.ACCENT, FilterWindowText.addMod(), mouseX, mouseY);
            button(graphics, FilterMenu.ADD_NAME_BUTTON, Chrome.ACCENT, FilterWindowText.addName(), mouseX, mouseY);
        } else if (menu.isFull()) {
            Chrome.drawLine(graphics, font, leftPos, topPos, FilterWindowText.full());
        } else {
            button(graphics, FilterMenu.ADD_BUTTON, Chrome.DARK, FilterWindowText.add(), mouseX, mouseY);
        }

        FilterContents contents = menu.contents();
        first = Math.clamp(first, 0, Math.max(0, contents.size() - FilterMenu.ROWS));
        if (contents.size() == 0) {
            Chrome.drawLine(graphics, font, leftPos, topPos, FilterWindowText.empty());
        }
        for (int row = 0; row < FilterMenu.ROWS; row++) {
            FilterContents.Entry entry = contents.entry(first + row);
            if (entry.isEmpty()) {
                break;
            }
            MachineLayout.Box icon = FilterMenu.rowIcon(row);
            drawPicture(graphics, entry, icon);
            Chrome.drawLine(graphics, font, leftPos, topPos, FilterWindowText.rowLabel(row, Chrome.entryLabel(entry)));
            for (PadWindowText.Line mark : FilterWindowText.rowMarks(row, entry)) {
                Chrome.drawLine(graphics, font, leftPos, topPos, mark);
            }
            removeButton(graphics, FilterMenu.rowRemove(row), first + row, Chrome.DARK, FilterWindowText.rowRemove(row), mouseX, mouseY);
        }
        if (contents.size() > FilterMenu.ROWS) {
            Chrome.scrollbar(graphics, leftPos, topPos, FilterMenu.SCROLLBAR, first, contents.size(), FilterMenu.ROWS);
        }
        if (canReset()) {
            Chrome.bayTab(graphics, leftPos, topPos, FilterMenu.RESET_TAB, Icons.RESET,
                    Chrome.isArmed(asked, FilterMenu.BUTTON_RESET), Chrome.isArmed(asked, FilterMenu.BUTTON_RESET) ? WindowColours.ARMED : Accents.PADS, over(mouseX, mouseY, FilterMenu.RESET_TAB));
        }
        if (menu.isInAPad()) {
            button(graphics, FilterMenu.PAD_BUTTON, Chrome.DARK, FilterWindowText.toThePad(), mouseX, mouseY);
        }
    }

    /** What takes an entry off the list, red once it has asked. */
    private void removeButton(GuiGraphics graphics, MachineLayout.Box box, int at, int fill, PadWindowText.Line word, int mouseX, int mouseY) {
        boolean armed = Chrome.isArmed(asked, FilterMenu.entryButton(at, FilterMenu.ENTRY_REMOVE));
        Chrome.box(graphics, leftPos, topPos, box, armed ? WindowColours.Look.ARMED : new WindowColours.Look(Chrome.BUTTON_EDGE, fill), mouseX, mouseY);
        Chrome.drawLine(graphics, font, leftPos, topPos, word);
    }

    /** An entry in a slot's place: whatever it stands for right now, and its own stock in the corner. */
    private void drawPicture(GuiGraphics graphics, FilterContents.Entry entry, MachineLayout.Box slot) {
        int x = leftPos + slot.x() + 1;
        int y = topPos + slot.y() + 1;
        Chrome.drawEntry(graphics, Chrome.shownNow(entry, things.under(entry)), x, y);
        if (entry.terms().keep() > 0 && entry.saysKeep()) {
            Chrome.drawKeep(graphics, entry.terms().keep(), x, y);
        }
    }

    /**
     * Whether nothing in the game could match a tag, a mod or a name. Not said where this side cannot know: of
     * a name that is also looked for in what is written on an item, or that the server reads in another language.
     */
    private boolean matchesNothing(FilterContents.Entry entry) {
        return entry.isGroup() && things.under(entry).isEmpty()
                && (entry.terms().name().isBlank() || !entry.terms().written() && !serverReadsOtherNames());
    }

    /**
     * Whether the server may call things by other names than this screen: another machine's server reads the names in
     * the language it runs in, mostly English, and never in the player's.
     */
    private boolean serverReadsOtherNames() {
        return minecraft != null && !minecraft.hasSingleplayerServer() && !minecraft.getLanguageManager().getSelected().startsWith("en_");
    }

    /** A button: its box, and its word as the line the menu's side wrote for it. */
    private void button(GuiGraphics graphics, MachineLayout.Box box, int fill, PadWindowText.Line word, int mouseX, int mouseY) {
        Chrome.box(graphics, leftPos, topPos, box, Chrome.BUTTON_EDGE, fill, mouseX, mouseY);
        Chrome.drawLine(graphics, font, leftPos, topPos, word);
    }

    /** A button that is on or off, the same on every page. */
    private void switched(GuiGraphics graphics, MachineLayout.Box box, boolean on, PadWindowText.Line word, int mouseX, int mouseY) {
        Chrome.box(graphics, leftPos, topPos, box, WindowColours.Look.switched(on), mouseX, mouseY);
        Chrome.drawLine(graphics, font, leftPos, topPos, word);
    }

    /** Whether Reset has anything to clear: the tab is there only then. */
    private boolean canReset() {
        return menu.contents().size() > 0;
    }

    /** What a click with an item on the cursor writes; a chemical is named only where there are any. */
    private static final String ADD_HINT = Chemicals.present()
            ? "gui.actualgenerators.filter.add.hint.chemicals" : "gui.actualgenerators.filter.add.hint";

    /** Whether Match / Ignore switches anything: a single item's data, never a group's or nothing's. */
    private static boolean canMatch(FilterContents.Entry entry) {
        return takesData(entry) && !entry.isGroup();
    }

    /** Whether the entry's picture can carry data at all: an item's and a fluid's can, a chemical's cannot. */
    private static boolean takesData(FilterContents.Entry entry) {
        return !entry.isEmpty() && !entry.isChemical();
    }

    private void drawEntryPage(GuiGraphics graphics, int mouseX, int mouseY) {
        FilterContents.Entry entry = menu.entry(index);
        Chrome.slotFrame(graphics, leftPos + FilterMenu.ENTRY_SLOT.x() + 1, topPos + FilterMenu.ENTRY_SLOT.y() + 1);
        if (entry.isEmpty()) {
            Chrome.drawLine(graphics, font, leftPos, topPos, FilterWindowText.entrySlotEmpty());
        } else {
            drawPicture(graphics, entry, FilterMenu.ENTRY_SLOT);
            Chrome.drawLine(graphics, font, leftPos, topPos, matchesNothing(entry) ? FilterWindowText.entryNothing()
                    : FilterWindowText.entryName(Chrome.entryLabel(entry)));
        }

        boolean set = !entry.isEmpty();
        if (page == Page.ITEM && canMatch(entry)) {
            switched(graphics, FilterMenu.ENTRY_MATCH_BUTTON, entry.matchComponents(), FilterWindowText.match(), mouseX, mouseY);
        }
        if (canLookElsewhere(entry)) {
            switched(graphics, FilterMenu.ENTRY_WRITTEN_BUTTON, entry.terms().written(), FilterWindowText.written(), mouseX, mouseY);
        }
        if (set) {
            for (PadAction action : PadAction.values()) {
                switched(graphics, FilterWindowText.button(action), entry.on(action), FilterWindowText.counts(action), mouseX, mouseY);
            }
            button(graphics, FilterMenu.ENTRY_MODE_BUTTON, entry.blacklist() ? Chrome.WARN : Chrome.ON,
                    FilterWindowText.mode(entry.blacklist()), mouseX, mouseY);
        }

        if (page == Page.ITEM) {
            // The data box itself is the editor widget, drawn with the other widgets.
            if (takesData(entry)) {
                button(graphics, FilterMenu.ENTRY_APPLY_BUTTON, Chrome.ACCENT, FilterWindowText.apply(), mouseX, mouseY);
            }
            if (!dataStatus.getString().isEmpty()) {
                Chrome.drawLine(graphics, font, leftPos, topPos, FilterWindowText.dataStatus(dataStatus, dataStatusBad));
            }
        } else if (page == Page.MORE) {
            terms.draw(graphics, font, leftPos, topPos, entry, mouseX, mouseY);
        } else {
            Chrome.typingGround(graphics, leftPos, topPos, FilterMenu.ENTRY_TEXT_BOX);
            drawRows(graphics, entry, mouseX, mouseY);
        }

        if (set && page != Page.MORE) {
            button(graphics, FilterMenu.ENTRY_MORE_BUTTON, FilterMenu.hasConditions(entry) ? Chrome.ACCENT : Chrome.DARK,
                    FilterWindowText.more(), mouseX, mouseY);
        }
        button(graphics, FilterMenu.ENTRY_BACK_BUTTON, Chrome.DARK, FilterWindowText.back(), mouseX, mouseY);
        if (set) {
            removeButton(graphics, FilterMenu.ENTRY_REMOVE_BUTTON, index, Chrome.WARN, FilterWindowText.remove(), mouseX, mouseY);
        }
    }

    /** Whether the page has the switch for looking a name up in what is written on an item. */
    private boolean canLookElsewhere(FilterContents.Entry entry) {
        return (page == Page.NAME || page == Page.MORE) && FilterTermsLayout.asksWhereToLook(entry);
    }

    /** The list under the box: the tags or the mods to pick from, the entry's own framed, or what the name fits. */
    private void drawRows(GuiGraphics graphics, FilterContents.Entry entry, int mouseX, int mouseY) {
        int size = switch (page) {
            case TAG -> tagRows(entry).size();
            case MOD -> modRows().size();
            default -> nameRows(entry).size();
        };
        if (size == 0) {
            for (PadWindowText.Line line : emptyRows(entry)) {
                Chrome.drawLine(graphics, font, leftPos, topPos, line);
            }
            return;
        }
        scroll = Math.clamp(scroll, 0, Math.max(0, size - FilterMenu.ENTRY_ROWS));
        for (int row = 0; row < FilterMenu.ENTRY_ROWS && scroll + row < size; row++) {
            switch (page) {
                case TAG -> {
                    ResourceLocation tag = tagRows(entry).get(scroll + row);
                    drawChoice(graphics, row, entry.tag().filter(tag::equals).isPresent(),
                            FilterWindowText.tag(row, tag.toString()), mouseX, mouseY);
                }
                case MOD -> {
                    String mod = modRows().get(scroll + row);
                    drawChoice(graphics, row, entry.mod().filter(mod::equals).isPresent(),
                            FilterWindowText.mod(row, FilterThings.modName(mod)), mouseX, mouseY);
                }
                default -> Chrome.drawLine(graphics, font, leftPos, topPos,
                        FilterWindowText.found(row, nameRows(entry).get(scroll + row).pictureName().getString()));
            }
        }
    }

    private void drawChoice(GuiGraphics graphics, int row, boolean chosen, PadWindowText.Line word, int mouseX, int mouseY) {
        Chrome.box(graphics, leftPos, topPos, FilterMenu.entryRow(row), chosen ? Chrome.SELECTED_EDGE : Chrome.BUTTON_EDGE,
                chosen ? Chrome.ACCENT : Chrome.DARK, mouseX, mouseY);
        Chrome.drawLine(graphics, font, leftPos, topPos, word);
    }

    /** What stands under the box while there is nothing to list. */
    private List<PadWindowText.Line> emptyRows(FilterContents.Entry entry) {
        return switch (page) {
            case TAG -> isSearching(entry) ? FilterWindowText.nothingFound(false, false)
                    : FilterWindowText.noTags(!entry.hasPicture());
            case MOD -> List.of(FilterWindowText.noMods());
            default -> lineEditor == null || NamePattern.of(lineEditor.getValue()).isBlank() ? FilterWindowText.namesExplained()
                    : FilterWindowText.nothingFound(entry.terms().written(), serverReadsOtherNames());
        };
    }

    // ------------------------------------------------------------------ what a page lists

    /** Whether the tag box holds something else than the entry's own tag: then the rows are the tags with that in them. */
    private boolean isSearching(FilterContents.Entry entry) {
        return lineEditor != null && !lineEditor.getValue().isBlank() && !lineEditor.getValue().equals(lineText(entry));
    }

    /** The tags to pick from: all with the typed text in them, else those of the picture. */
    private List<ResourceLocation> tagRows(FilterContents.Entry entry) {
        return isSearching(entry) ? things.tags(lineEditor.getValue()) : tagsOf(entry);
    }

    private List<String> modRows() {
        return things.mods(lineEditor == null ? "" : lineEditor.getValue());
    }

    /** Everything the name in the box fits, with the entry's further conditions, while it is still being typed. */
    private List<FilterContents.Entry> nameRows(FilterContents.Entry entry) {
        return lineEditor == null ? List.of()
                : things.under(entry.standingFor(FilterContents.Entry.ofName(NamePattern.of(lineEditor.getValue()))));
    }

    // ------------------------------------------------------------------ the entry's data, as text

    /** The entry's components as text to edit: the patch as SNBT over lines; nothing when there is none. */
    private String dataText(FilterContents.Entry entry) {
        if (entry.isEmpty() || minecraft == null || minecraft.level == null) {
            return "";
        }
        DataComponentPatch patch = entry.isFluid() ? entry.fluid().getComponentsPatch() : entry.item().getComponentsPatch();
        if (patch.isEmpty()) {
            return "";
        }
        return DataComponentPatch.CODEC.encodeStart(ops(), patch).result().map(NbtUtils::prettyPrint).orElse("");
    }

    private RegistryOps<Tag> ops() {
        return minecraft.level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
    }

    /**
     * Apply: the text becomes the entry's data. The picture is rebuilt from a plain item or fluid
     * with the patch put on, so a line deleted from the text is a component gone; text that is not
     * a component patch is refused with the reason, and nothing changes. Data worth typing is data
     * worth matching, so a non-empty patch switches Match on.
     */
    private void applyData() {
        FilterContents.Entry entry = menu.entry(index);
        if (dataEditor == null || !takesData(entry) || minecraft == null || minecraft.level == null) {
            return;
        }
        String text = dataEditor.getValue().strip();
        DataComponentPatch patch;
        try {
            patch = text.isEmpty() ? DataComponentPatch.EMPTY : DataComponentPatch.CODEC.parse(ops(), TagParser.parseTag(text)).getOrThrow();
        } catch (CommandSyntaxException | IllegalStateException e) {
            status(Component.translatable("gui.actualgenerators.filter.entry.data.bad", e.getMessage() == null ? "?" : e.getMessage()), true);
            return;
        }
        FilterContents.Entry picture;
        if (entry.isFluid()) {
            picture = FilterContents.Entry.ofFluid(new FluidStack(entry.fluid().getFluidHolder(), entry.fluid().getAmount(), patch));
        } else {
            ItemStack fresh = new ItemStack(entry.item().getItemHolder(), 1);
            fresh.applyComponents(patch);
            String problem = ItemStack.validateComponents(fresh.getComponents()).error().map(error -> error.message()).orElse(null);
            if (problem != null) {
                status(Component.translatable("gui.actualgenerators.filter.entry.data.bad", problem), true);
                return;
            }
            picture = FilterContents.Entry.ofItem(fresh);
        }
        FilterContents.Entry next = entry.repictured(picture);
        if (!patch.isEmpty()) {
            next = next.withMatchComponents(true);
        }
        send(index, next);
        setFocused(null);
        status(Component.translatable("gui.actualgenerators.filter.entry.data.applied"), false);
    }

    private void status(Component text, boolean bad) {
        dataStatus = text;
        dataStatusBad = bad;
    }

    // ------------------------------------------------------------------ tags

    /**
     * An entry with another tag. The picture stays while it is one of the things under the tag; for any other the tag
     * brings its own, since the picture says whether the entry is about items, fluids or chemicals.
     */
    private static FilterContents.Entry withTag(FilterContents.Entry entry, ResourceLocation tag) {
        return tagsOf(entry).contains(tag) ? entry.withTag(tag) : entry.standingFor(FilterContents.Entry.ofTag(tag));
    }

    /** The pictured thing's tags, by name. */
    private static List<ResourceLocation> tagsOf(FilterContents.Entry entry) {
        if (!entry.hasPicture()) {
            return List.of();
        }
        if (entry.isChemical()) {
            return Chemicals.tags(entry.chemical().orElseThrow()).stream()
                    .sorted(Comparator.comparing(ResourceLocation::toString)).toList();
        }
        List<ResourceLocation> tags = new ArrayList<>();
        (entry.isFluid() ? entry.fluid().getFluidHolder().tags() : entry.item().getTags())
                .map(TagKey::location)
                .forEach(tags::add);
        tags.sort(Comparator.comparing(ResourceLocation::toString));
        return tags;
    }

    /** A tag entry from a fresh picture: its first tag, or the picture itself when it has none. */
    private static FilterContents.Entry withFirstTag(FilterContents.Entry entry) {
        List<ResourceLocation> tags = tagsOf(entry);
        return tags.isEmpty() ? entry.itself() : entry.withTag(tags.get(0));
    }

    // ------------------------------------------------------------------ tooltips

    private List<Component> listTooltip(int mouseX, int mouseY) {
        if (canReset() && over(mouseX, mouseY, FilterMenu.RESET_TAB)) {
            return Chrome.isArmed(asked, FilterMenu.BUTTON_RESET) ? Chrome.askedAgain(menu, FilterMenu.BUTTON_RESET)
                    : List.of(Component.translatable("gui.actualgenerators.filter.reset"),
                    Component.translatable("gui.actualgenerators.filter.reset.hint").withStyle(ChatFormatting.DARK_GRAY));
        }
        if (adding) {
            if (over(mouseX, mouseY, FilterMenu.ADD_ITEM_BUTTON)) {
                return List.of(Component.translatable("gui.actualgenerators.filter.add.item.tip"));
            }
            if (over(mouseX, mouseY, FilterMenu.ADD_TAG_BUTTON)) {
                return List.of(Component.translatable("gui.actualgenerators.filter.add.tag.tip"));
            }
            if (over(mouseX, mouseY, FilterMenu.ADD_MOD_BUTTON)) {
                return List.of(Component.translatable("gui.actualgenerators.filter.add.mod.tip"));
            }
            if (over(mouseX, mouseY, FilterMenu.ADD_NAME_BUTTON)) {
                return List.of(Component.translatable("gui.actualgenerators.filter.add.name.tip"));
            }
        } else if (!menu.isFull() && over(mouseX, mouseY, FilterMenu.ADD_BUTTON)) {
            return List.of(Component.translatable("gui.actualgenerators.filter.add.tip"),
                    Component.translatable(ADD_HINT).withStyle(ChatFormatting.DARK_GRAY));
        }
        for (int row = 0; row < FilterMenu.ROWS; row++) {
            FilterContents.Entry entry = menu.entry(first + row);
            if (entry.isEmpty()) {
                break;
            }
            if (over(mouseX, mouseY, FilterMenu.rowIcon(row)) || over(mouseX, mouseY, FilterMenu.rowLabel(row))) {
                List<Component> lines = new ArrayList<>(List.of(Chrome.entryLabel(entry)));
                FilterWindowText.termsOf(entry).forEach(line -> lines.add(line.copy().withStyle(ChatFormatting.GRAY)));
                if (matchesNothing(entry)) {
                    lines.add(Component.translatable("gui.actualgenerators.filter.entry.nothing").withStyle(ChatFormatting.RED));
                }
                lines.add(Component.translatable("gui.actualgenerators.filter.row.hint").withStyle(ChatFormatting.DARK_GRAY));
                return lines;
            }
            if (over(mouseX, mouseY, FilterMenu.rowMarks(row))) {
                return List.of(FilterWindowText.counts(entry),
                        Component.translatable("gui.actualgenerators.filter.row.hint").withStyle(ChatFormatting.DARK_GRAY));
            }
            if (over(mouseX, mouseY, FilterMenu.rowRemove(row))) {
                return removeTooltip(first + row);
            }
        }
        if (menu.isInAPad() && over(mouseX, mouseY, FilterMenu.PAD_BUTTON)) {
            return List.of(Component.translatable("gui.actualgenerators.filter.pad.tip"));
        }
        if (menu.answer() != WindowAnswer.NONE && over(mouseX, mouseY, FilterMenu.TITLE)) {
            return List.of(menu.answer().whole());
        }
        return List.of();
    }

    private List<Component> removeTooltip(int at) {
        int button = FilterMenu.entryButton(at, FilterMenu.ENTRY_REMOVE);
        return Chrome.isArmed(asked, button) ? Chrome.askedAgain(menu, button)
                : List.of(Component.translatable("gui.actualgenerators.filter.remove"));
    }

    private WhatFits whatFits(EditBox box) {
        return switch (page) {
            case NAME -> WhatFits.NAME;
            case MOD -> WhatFits.MOD;
            case MORE -> terms.whatFits(box);
            case LIST, ITEM, TAG -> WhatFits.TAG;
        };
    }

    private List<Component> lineTooltip() {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(switch (page) {
            case MOD -> "gui.actualgenerators.filter.entry.mod.box.tip";
            case NAME -> "gui.actualgenerators.filter.entry.name.box.tip";
            default -> "gui.actualgenerators.filter.entry.tag.box.tip";
        }));
        if (page == Page.NAME && serverReadsOtherNames()) {
            lines.add(Component.translatable("gui.actualgenerators.filter.entry.name.language").withStyle(ChatFormatting.DARK_GRAY));
        }
        return lines;
    }

    private List<Component> pageTooltip(int mouseX, int mouseY) {
        FilterContents.Entry entry = menu.entry(index);
        if (over(mouseX, mouseY, FilterMenu.ENTRY_SLOT)) {
            return List.of(Component.translatable("gui.actualgenerators.filter.entry.slot"),
                    Component.translatable(ADD_HINT).withStyle(ChatFormatting.DARK_GRAY));
        }
        if (page == Page.ITEM && canMatch(entry) && over(mouseX, mouseY, FilterMenu.ENTRY_MATCH_BUTTON)) {
            return List.of(Component.translatable(entry.matchComponents()
                            ? "gui.actualgenerators.filter.entry.match.on" : "gui.actualgenerators.filter.entry.match.off"),
                    Component.translatable("gui.actualgenerators.filter.switch.hint").withStyle(ChatFormatting.DARK_GRAY));
        }
        if (page == Page.ITEM && takesData(entry) && over(mouseX, mouseY, FilterMenu.ENTRY_APPLY_BUTTON)) {
            return List.of(Component.translatable("gui.actualgenerators.filter.entry.data.apply.tip"));
        }
        if (lineEditor != null && !lineEditor.isFocused() && over(mouseX, mouseY, FilterMenu.ENTRY_TEXT_BOX)) {
            return lineTooltip();
        }
        if (canLookElsewhere(entry) && over(mouseX, mouseY, FilterMenu.ENTRY_WRITTEN_BUTTON)) {
            return List.of(Component.translatable(entry.terms().written()
                            ? "gui.actualgenerators.filter.entry.written.on" : "gui.actualgenerators.filter.entry.written.off"),
                    Component.translatable("gui.actualgenerators.filter.switch.hint").withStyle(ChatFormatting.DARK_GRAY));
        }
        if (page == Page.MORE) {
            List<Component> term = terms.tooltip(mouseX, mouseY, leftPos, topPos);
            if (!term.isEmpty()) {
                return term;
            }
        } else if (!entry.isEmpty() && over(mouseX, mouseY, FilterMenu.ENTRY_MORE_BUTTON)) {
            return List.of(Component.translatable("gui.actualgenerators.filter.entry.more.tip"));
        }
        if (rowAt(entry, mouseX, mouseY) >= 0) {
            return List.of(Component.translatable(page == Page.TAG ? "gui.actualgenerators.filter.entry.row.hint"
                    : "gui.actualgenerators.filter.entry.mod.hint").withStyle(ChatFormatting.DARK_GRAY));
        }
        if (entry.isEmpty()) {
            return List.of();
        }
        for (PadAction action : PadAction.values()) {
            if (over(mouseX, mouseY, FilterWindowText.button(action))) {
                return List.of(FilterWindowText.explained(action, entry.on(action)),
                        Component.translatable("gui.actualgenerators.filter.switch.hint").withStyle(ChatFormatting.DARK_GRAY));
            }
        }
        if (over(mouseX, mouseY, FilterMenu.ENTRY_MODE_BUTTON)) {
            return List.of(Component.translatable(entry.blacklist()
                            ? "gui.actualgenerators.filter.mode.block.tip" : "gui.actualgenerators.filter.mode.allow.tip"),
                    Component.translatable("gui.actualgenerators.filter.switch.hint").withStyle(ChatFormatting.DARK_GRAY));
        }
        if (over(mouseX, mouseY, FilterMenu.ENTRY_REMOVE_BUTTON) && !entry.isEmpty()) {
            return removeTooltip(index);
        }
        return List.of();
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // A click away from a focused editor takes the keys back from it, and what stands in it.
        if (getFocused() instanceof AbstractWidget widget && !widget.isMouseOver(mouseX, mouseY)) {
            leave();
        }
        if (button != 0 && button != 1) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        boolean handled = page == Page.LIST ? clickList(mouseX, mouseY, button) : clickPage(mouseX, mouseY, button);
        EditBox before = typing();
        if (handled || !super.mouseClicked(mouseX, mouseY, button)) {
            return handled;
        }
        if (typing() != null && typing() != before) {
            terms.entered(typing(), menu.entry(index));
        }
        return true;
    }

    private boolean clickList(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return false;
        }
        if (canReset() && over(mouseX, mouseY, FilterMenu.RESET_TAB)) {
            if (pressAsked(FilterMenu.BUTTON_RESET)) {
                first = 0;
            }
            return true;
        }
        if (menu.isInAPad() && over(mouseX, mouseY, FilterMenu.PAD_BUTTON)) {
            press(FilterMenu.BUTTON_PAD);
            return true;
        }
        if (adding) {
            if (over(mouseX, mouseY, FilterMenu.ADD_ITEM_BUTTON)) {
                click();
                open(Page.ITEM, -1);
                return true;
            }
            if (over(mouseX, mouseY, FilterMenu.ADD_TAG_BUTTON)) {
                click();
                open(Page.TAG, -1);
                return true;
            }
            if (over(mouseX, mouseY, FilterMenu.ADD_MOD_BUTTON)) {
                click();
                open(Page.MOD, -1);
                return true;
            }
            if (over(mouseX, mouseY, FilterMenu.ADD_NAME_BUTTON)) {
                click();
                open(Page.NAME, -1);
                return true;
            }
            adding = false;
        } else if (!menu.isFull() && over(mouseX, mouseY, FilterMenu.ADD_BUTTON)) {
            click();
            adding = true;
            return true;
        }
        for (int row = 0; row < FilterMenu.ROWS; row++) {
            int at = first + row;
            FilterContents.Entry entry = menu.entry(at);
            if (entry.isEmpty()) {
                break;
            }
            if (over(mouseX, mouseY, FilterMenu.rowIcon(row)) || over(mouseX, mouseY, FilterMenu.rowLabel(row))
                    || over(mouseX, mouseY, FilterMenu.rowMarks(row))) {
                click();
                open(pageOf(entry), at);
                return true;
            }
            if (over(mouseX, mouseY, FilterMenu.rowRemove(row))) {
                pressAsked(FilterMenu.entryButton(at, FilterMenu.ENTRY_REMOVE));
                return true;
            }
        }
        return false;
    }

    private boolean clickPage(double mouseX, double mouseY, int button) {
        FilterContents.Entry entry = menu.entry(index);
        if (over(mouseX, mouseY, FilterMenu.ENTRY_SLOT)) {
            ItemStack carried = menu.getCarried();
            if (!carried.isEmpty()) {
                acceptPicture(index, FilterMenu.entryFor(carried, button == 1));
            }
            return true;
        }
        if (page == Page.MORE && button <= 1 && terms.buttonAt(mouseX, mouseY, leftPos, topPos) == FilterTermsLayout.Term.ENCHANTED) {
            send(index, FilterTermsLayout.turned(entry, button == 1));
            return true;
        }
        if (button != 0) {
            return false;
        }
        if (over(mouseX, mouseY, FilterMenu.ENTRY_BACK_BUTTON)) {
            click();
            back();
            return true;
        }
        if (!entry.isEmpty() && over(mouseX, mouseY, FilterMenu.ENTRY_REMOVE_BUTTON)) {
            if (pressAsked(FilterMenu.entryButton(index, FilterMenu.ENTRY_REMOVE))) {
                open(Page.LIST, -1);
            }
            return true;
        }
        int picked = rowAt(entry, mouseX, mouseY);
        if (picked >= 0) {
            send(index, page == Page.TAG ? withTag(entry, tagRows(entry).get(picked))
                    : entry.standingFor(FilterContents.Entry.ofMod(modRows().get(picked))));
            return true;
        }
        if (entry.isEmpty()) {
            return false;
        }
        if (page != Page.MORE && over(mouseX, mouseY, FilterMenu.ENTRY_MORE_BUTTON)) {
            click();
            open(Page.MORE, index);
            return true;
        }
        if (canLookElsewhere(entry) && over(mouseX, mouseY, FilterMenu.ENTRY_WRITTEN_BUTTON)) {
            send(index, entry.withTerms(entry.terms().withWritten(!entry.terms().written())));
            return true;
        }
        if (page == Page.ITEM && takesData(entry) && over(mouseX, mouseY, FilterMenu.ENTRY_MATCH_BUTTON)) {
            if (canMatch(entry)) {
                press(FilterMenu.entryButton(index, FilterMenu.ENTRY_MATCH));
            }
            return true;
        }
        if (page == Page.ITEM && takesData(entry) && over(mouseX, mouseY, FilterMenu.ENTRY_APPLY_BUTTON)) {
            applyData();
            return true;
        }
        if (over(mouseX, mouseY, FilterMenu.ENTRY_RECEIVE_BUTTON)) {
            press(FilterMenu.entryButton(index, FilterMenu.ENTRY_RECEIVE));
            return true;
        }
        if (over(mouseX, mouseY, FilterMenu.ENTRY_SEND_BUTTON)) {
            press(FilterMenu.entryButton(index, FilterMenu.ENTRY_SEND));
            return true;
        }
        if (over(mouseX, mouseY, FilterMenu.ENTRY_PUSH_BUTTON)) {
            press(FilterMenu.entryButton(index, FilterMenu.ENTRY_PUSH));
            return true;
        }
        if (over(mouseX, mouseY, FilterMenu.ENTRY_MODE_BUTTON)) {
            press(FilterMenu.entryButton(index, FilterMenu.ENTRY_MODE));
            return true;
        }
        return false;
    }

    /** Which tag or mod is under the mouse, or -1; what a name fits is only shown. */
    private int rowAt(FilterContents.Entry entry, double mouseX, double mouseY) {
        int size = page == Page.TAG ? tagRows(entry).size() : page == Page.MOD ? modRows().size() : 0;
        for (int row = 0; row < FilterMenu.ENTRY_ROWS && scroll + row < size; row++) {
            if (over(mouseX, mouseY, FilterMenu.entryRow(row))) {
                return scroll + row;
            }
        }
        return -1;
    }

    /** One page up: from More to the entry's own page, from there to the list. */
    private void back() {
        if (page == Page.MORE) {
            open(pageOf(menu.entry(index)), index);
        } else {
            open(Page.LIST, -1);
        }
    }

    private void open(Page next, int at) {
        page = next;
        index = at;
        adding = false;
        scroll = 0;
        setFocused(null);
        refreshEditors();
    }

    @Override
    public void onClose() {
        leave();
        super.onClose();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int step = (int) Math.signum(scrollY);
        switch (page) {
            case LIST -> first = Math.clamp(first - step, 0, Math.max(0, menu.contents().size() - FilterMenu.ROWS));
            case ITEM -> {
                return dataEditor != null && dataEditor.isMouseOver(mouseX, mouseY)
                        && dataEditor.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
            }
            case TAG, MOD, NAME -> scroll = Math.max(0, scroll - step);
            case MORE -> {
                return false;
            }
        }
        return true;
    }

    /** While an editor has focus every key is its own, the inventory key included; Escape on a page is the list again. */
    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (dataEditor != null && dataEditor.isFocused()) {
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                setFocused(null);
                return true;
            }
            dataEditor.keyPressed(key, scanCode, modifiers);
            return true;
        }
        EditBox box = typing();
        if (box != null) {
            switch (key) {
                case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                    if (take(box)) {
                        setFocused(null);
                    }
                }
                case GLFW.GLFW_KEY_ESCAPE -> setFocused(null);
                case GLFW.GLFW_KEY_TAB -> {
                    EditBox next = terms.after(box, hasShiftDown());
                    if (page == Page.MORE && next != null && take(box)) {
                        setFocused(next);
                        terms.entered(next, menu.entry(index));
                    }
                }
                default -> box.keyPressed(key, scanCode, modifiers);
            }
            return true;
        }
        if (page != Page.LIST && key == GLFW.GLFW_KEY_ESCAPE) {
            back();
            return true;
        }
        if (menu.isInAPad() && key == GLFW.GLFW_KEY_ESCAPE) {
            press(FilterMenu.BUTTON_PAD);
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char character, int modifiers) {
        if (dataEditor != null && dataEditor.isFocused()) {
            return dataEditor.charTyped(character, modifiers);
        }
        EditBox box = typing();
        if (box != null) {
            return box.charTyped(character, modifiers);
        }
        return super.charTyped(character, modifiers);
    }

    /** Writes an entry, here and on the server. A page that was opened for a new entry is that entry's from then on. */
    private void send(int at, FilterContents.Entry entry) {
        int size = menu.contents().size();
        if (entry.isEmpty() || (at < 0 || at >= size) && menu.isFull()) {
            return;
        }
        menu.setEntry(at, entry);
        PacketDistributor.sendToServer(new SetFilterPayload(menu.containerId, at, entry));
        if (page != Page.LIST && menu.contents().size() > size) {
            index = size;
        }
    }

    /** The click a button makes, for one that only turns to another page. */
    private void click() {
        if (minecraft != null) {
            Chrome.click(minecraft);
        }
    }

    /** A press the menu may ask about first; whether it went through. */
    private boolean pressAsked(int button) {
        if (minecraft == null || Chrome.onlyAsks(minecraft, asked, menu, button)) {
            return false;
        }
        press(button);
        return true;
    }

    private void press(int button) {
        if (minecraft != null && minecraft.player != null) {
            menu.clickMenuButton(minecraft.player, button);
            Chrome.press(minecraft, menu.containerId, button);
        }
    }

    private boolean over(double mouseX, double mouseY, MachineLayout.Box box) {
        return Chrome.isOver(mouseX, mouseY, leftPos, topPos, box);
    }
}
