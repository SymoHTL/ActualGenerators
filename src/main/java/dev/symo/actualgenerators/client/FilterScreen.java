package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.compat.RecipeViewer;
import dev.symo.actualgenerators.logistics.Chemicals;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.FilterThings;
import dev.symo.actualgenerators.logistics.NamePattern;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.menu.Accents;
import dev.symo.actualgenerators.menu.FilterMenu;
import dev.symo.actualgenerators.menu.FilterWindowText;
import dev.symo.actualgenerators.menu.Icons;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.SecondPress;
import dev.symo.actualgenerators.menu.Turn;
import dev.symo.actualgenerators.menu.WhatFits;
import dev.symo.actualgenerators.menu.WindowAnswer;
import dev.symo.actualgenerators.menu.WindowColours;
import dev.symo.actualgenerators.network.FromClient;
import dev.symo.actualgenerators.network.SetFilterPayload;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * A Filter item's window: the list, and beside it the entry that is open.
 *
 * <p>With no entry open the five ways to add one stand beside the list. A click on a row opens its entry there: a slot
 * to click the item into (right for the fluid inside it), what it stands for, In, Out and Push, Allow or Block, and its
 * own numbers. Three of its keys open a {@link Drawer} in the list's place: the tags, the mods, the names or the mobs to
 * <b>pick</b> from, its <b>data</b> as text to edit, and its further conditions, <b>More</b>.
 *
 * <p>Escape and the key in the header's first place close the innermost of it: the drawer, then the entry, then the
 * window. Every box drawn is one of the menu's, so the layout test sees them all. The text editors are vanilla widgets
 * over those boxes; while one has focus every key is its own, the inventory key included. What stands in a box counts
 * when the player leaves it, by Enter, Tab, a click elsewhere or closing the window; Escape puts back what was. A box to
 * search in (tags, mods, mobs) is the exception: only Enter or a click on a row picks. Whatever is set is set on this side at
 * once and sent, so the next click works on what the player sees and not on what the server last said.
 */
public class FilterScreen extends WindowScreen<FilterMenu> {
    /** What is open beside the list: nothing, or an entry of that kind. A mob is open only until one is picked: its entry is one for an item or a name. */
    public enum Page { LIST, ITEM, TAG, MOD, NAME, MOB }

    /** What the open entry has open in the list's place. */
    public enum Drawer { NONE, PICK, DATA, MORE }

    /** A longer text is cut by the box, and what was cut would be gone from the entry: at this length Apply refuses it. */
    private static final int DATA_TEXT_LIMIT = 1 << 16;
    /** How long an open entry may be missing from the list before it is closed: the server's older word may come between. */
    private static final int GONE_TICKS = 20;

    private Page page = Page.LIST;
    private Drawer drawer = Drawer.NONE;
    /** The open entry; -1 for a new one nothing has been written into yet, as it always is with the mobs. */
    private int index = -1;
    private int gone;
    /** The first entry shown on the list; the wheel moves it. */
    private int first;
    /** The first row shown under the box to pick with. */
    private int scroll;
    /** The data as text; the box a tag, a mod or a name is typed into. Each lives while its drawer is open. */
    private @Nullable TextPage dataEditor;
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

    // The words of the list and of the open entry, worked out when one of them changes.
    private @Nullable FilterContents worded;
    private int wordedFirst;
    private int wordedIndex;
    private final List<PadWindowText.Line> rowWords = new ArrayList<>();
    private List<PadWindowText.Line> saidWords = List.of();

    public FilterScreen(FilterMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = FilterMenu.WIDTH;
        this.imageHeight = FilterMenu.HEIGHT;
    }

    @Override
    protected void init() {
        super.init();
        asked.forget();
        refreshEditors();
    }

    @Override
    protected void repositionElements() {
        TypedText.keep(this, super::repositionElements);
    }

    /** The editors belong to what is open: an entry's two numbers, and what its drawer has. */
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
        terms.open(font, leftPos, topPos, entry, drawer == Drawer.MORE, () -> refused = null).forEach(this::addRenderableWidget);
        switch (drawer) {
            case PICK -> openLineEditor(entry);
            case DATA -> openDataEditor(entry);
            case NONE, MORE -> {
            }
        }
    }

    private void openDataEditor(FilterContents.Entry entry) {
        MachineLayout.Box box = FilterMenu.DATA_BOX;
        TextPage editor = new TextPage(font, leftPos + box.x(), topPos + box.y(), box.width(), box.height(),
                Component.translatable("gui.actualgenerators.filter.entry.data.placeholder"), Component.translatable("gui.actualgenerators.filter.entry.data"));
        editor.setCharacterLimit(DATA_TEXT_LIMIT);
        dataShown = dataText(entry);
        editor.setValue(dataShown);
        dataEditor = addRenderableWidget(editor);
    }

    private void openLineEditor(FilterContents.Entry entry) {
        MachineLayout.Box box = FilterMenu.PICK_BOX;
        Component hint = Component.translatable(switch (page) {
            case MOD -> "gui.actualgenerators.filter.entry.mod.box";
            case MOB -> "gui.actualgenerators.filter.entry.mob.box";
            case NAME -> "gui.actualgenerators.filter.entry.name.box";
            case LIST, ITEM, TAG -> "gui.actualgenerators.filter.entry.tag.box";
        });
        EditBox editor = new TextBox(font, leftPos + box.x() + 4, topPos + box.y() + 3, box.width() - 8, 9, hint, hint);
        editor.setMaxLength(page == Page.NAME ? NamePattern.LONGEST : 128);
        editor.setValue(lineText(entry));
        editor.setResponder(text -> {
            editor.setTextColor(Chrome.TYPED);
            refused = null;
            scroll = 0;
        });
        lineEditor = addRenderableWidget(editor);
    }

    /** What the entry has to say in the one line; a mod or a mob is searched for there, so its line starts empty. */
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
        gone = index >= 0 && entry.isEmpty() ? gone + 1 : 0;
        if (gone > GONE_TICKS) {
            open(Page.LIST, -1);
            return;
        }
        if (gone > 0) {
            return;
        }
        if (drawer == Drawer.DATA && !FilterMenu.canMatch(entry) || drawer == Drawer.MORE && !FilterMenu.hasMore(entry)) {
            // The picture became a chemical, which has no data to edit.
            toggle(drawer);
            return;
        }
        if (terms.isOutdated(entry, drawer == Drawer.MORE)) {
            // A switch took a row away, or brought one.
            refreshEditors();
        }
        if (dataEditor != null && !dataEditor.isFocused()) {
            String text = dataText(entry);
            if (!text.equals(dataShown)) {
                dataShown = text;
                dataEditor.setValue(text);
            }
        }
        if (lineEditor != null && page != Page.MOD && page != Page.MOB && !lineEditor.isFocused()) {
            String text = lineText(entry);
            if (!text.equals(lineEditor.getValue())) {
                lineEditor.setValue(text);
            }
        }
        terms.show(entry);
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
        if (terms.has(box)) {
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
        if (box != null && (terms.has(box) || page == Page.NAME)) {
            take(box);
            box.setTextColor(Chrome.TYPED);
            refused = null;
        }
        setFocused(null);
    }

    /** Enter on a page to pick from: the tag as it was typed, or the first mod or mob under the box. */
    private @Nullable FilterContents.Entry firstRow(FilterContents.Entry entry) {
        if (lineEditor == null) {
            return null;
        }
        if (page == Page.MOD) {
            List<String> mods = things.mods(lineEditor.getValue());
            return mods.isEmpty() ? null : entry.standingFor(FilterContents.Entry.ofMod(mods.getFirst()));
        }
        if (page == Page.MOB) {
            return mobRows().isEmpty() ? null : mobRows().getFirst().entry();
        }
        ResourceLocation tag = things.tag(lineEditor.getValue());
        return tag == null ? null : withTag(entry, tag);
    }

    // ------------------------------------------------------------------ for whoever drops things in

    /** What is open beside the list. */
    public Page page() {
        return page;
    }

    /** Whether the list is to be seen, and nothing in its place. */
    public boolean showsList() {
        return drawer == Drawer.NONE;
    }

    /** The index of the entry on the top row of the list. */
    public int firstRow() {
        return first;
    }

    /** The open entry, or -1 for a new one. */
    public int editingIndex() {
        return index;
    }

    /**
     * Writes a picture into an entry, or adds one for a new entry, keeping the switches and the numbers the entry had.
     * For a tag a tag already chosen stays, the picture being only a picture there, and a fresh entry takes the picture's
     * first tag; for a mod the picture says which mod, for a name which name. A new entry is the open one from then on.
     */
    public void acceptPicture(int row, FilterContents.Entry picture) {
        if (picture.isEmpty()) {
            return;
        }
        // What was being typed counts, and can make a new entry the open one.
        boolean open = row == index;
        leave();
        int at = open ? index : row;
        FilterContents.Entry existing = menu.entry(at);
        ResourceLocation id = picture.pictureId();
        send(at, switch (open ? page : pageOf(existing)) {
            case TAG -> {
                FilterContents.Entry next = existing.tag().map(picture::withTag).orElseGet(() -> withFirstTag(picture));
                yield next.isGroup() ? existing.standingFor(next) : pictured(existing, next);
            }
            case MOD -> existing.standingFor(FilterContents.Entry.ofMod(id.getNamespace()));
            case NAME -> existing.standingFor(FilterContents.Entry.ofName(NamePattern.of(id.getPath())));
            case LIST, ITEM, MOB -> pictured(existing, picture);
        });
        if (page == Page.MOB && !menu.entry(index).isEmpty()) {
            // An egg dropped into the slot is the mob, and an item's entry from then on.
            toggle(Drawer.PICK);
        }
    }

    /** Adds one for a picture, whatever is open: the list is there with it. */
    public void addPicture(FilterContents.Entry picture) {
        leave();
        open(Page.LIST, -1);
        acceptPicture(-1, picture);
    }

    private static FilterContents.Entry pictured(FilterContents.Entry existing, FilterContents.Entry picture) {
        return existing.isEmpty() ? picture : existing.repictured(picture);
    }

    /** What is open beside the list while an entry is. */
    private static Page pageOf(FilterContents.Entry entry) {
        return pageOf(entry.kind());
    }

    private static Page pageOf(FilterContents.Kind kind) {
        return switch (kind) {
            case TAG -> Page.TAG;
            case MOD -> Page.MOD;
            case NAME -> Page.NAME;
            case EXACT, DAMAGED, ENCHANTED -> Page.ITEM;
        };
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected MachineLayout.Box firstPlace() {
        return MachineLayout.WIDE_HEADER_PICTURE;
    }

    @Override
    protected void renderWindow(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderWindow(graphics, mouseX, mouseY, partialTick);
        if (drawer == Drawer.DATA && !dataStatus.getString().isEmpty() && over(mouseX, mouseY, FilterMenu.DATA_STATUS)) {
            graphics.renderTooltip(font, font.split(dataStatus, 220), mouseX, mouseY);
            return;
        }
        List<Component> lines = tooltip(mouseX, mouseY);
        if (refused != null) {
            Chrome.sayWhatFits(graphics, font, refused, terms.has(refused) ? terms.whatFits(refused) : switch (page) {
                case NAME -> WhatFits.NAME;
                case MOD -> WhatFits.MOD;
                case MOB -> WhatFits.MOB;
                case LIST, ITEM, TAG -> WhatFits.TAG;
            });
        } else if (!lines.isEmpty()) {
            Chrome.tooltip(graphics, font, lines, mouseX, mouseY);
        } else {
            renderTooltip(graphics, mouseX, mouseY);
        }
    }

    /** The window's words stand on its own ground, so they are drawn with it. */
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
    }

    /** All that is under the pictures in one draw, then those, then the words. */
    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        FilterContents contents = menu.contents();
        FilterContents.Entry entry = menu.entry(index);
        first = Math.clamp(first, 0, Math.max(0, contents.size() - FilterMenu.ROWS));
        word(contents, entry);
        Paint.together(graphics, () -> {
            Chrome.window(graphics, leftPos, topPos, imageWidth, imageHeight, MachineLayout.WIDE_HEADER_HEIGHT, Accents.PADS);
            Chrome.glass(graphics, leftPos, topPos, FilterMenu.LIST_GLASS, Accents.PADS);
            Chrome.glass(graphics, leftPos, topPos, FilterMenu.ENTRY_GLASS, Accents.PADS);
            Chrome.glass(graphics, leftPos, topPos, FilterMenu.PLAYER_GLASS, WindowColours.EDGE);
            Chrome.playerSlots(graphics, leftPos, topPos, menu.slots);
            groundHead(graphics, mouseX, mouseY);
            switch (drawer) {
                case NONE -> groundList(graphics, contents, mouseX, mouseY);
                case PICK -> groundPicks(graphics, entry, mouseX, mouseY);
                case DATA -> {
                    Chrome.typingGround(graphics, leftPos, topPos, FilterMenu.DATA_BOX);
                    if (dataEditor != null) {
                        mouse.scrollbar(graphics, leftPos, topPos, FilterMenu.DATA_BAR, dataEditor.scrolled(),
                                dataEditor.getHeight() + dataEditor.last(), dataEditor.getHeight(), dataEditor::scrollTo);
                    }
                    key(graphics, FilterMenu.DATA_APPLY_BUTTON, WindowColours.ACCENT, mouseX, mouseY);
                }
                case MORE -> {
                }
            }
            if (page == Page.LIST) {
                groundAdd(graphics, mouseX, mouseY);
            } else {
                groundEntry(graphics, entry, mouseX, mouseY);
            }
        });
        if (page == Page.LIST) {
            renderFirstPlace(graphics, menu.filter(), mouseX, mouseY);
        } else {
            drawPicture(graphics, entry, FilterMenu.ENTRY_SLOT, 1);
        }
        for (int row = 0; drawer == Drawer.NONE && row < FilterMenu.ROWS; row++) {
            drawPicture(graphics, contents.entry(first + row), FilterMenu.rowIcon(row), 0);
        }
        for (int row = 0; drawer == Drawer.PICK && page == Page.MOB && row < FilterMenu.MOB_ROWS && scroll + row < mobRows().size(); row++) {
            MachineLayout.Box egg = FilterWindowText.mobPicture(row);
            graphics.renderItem(mobRows().get(scroll + row).egg(), leftPos + egg.x(), topPos + egg.y());
        }
        Paint.together(graphics, () -> {
            draw(graphics, menu.answer() == WindowAnswer.NONE ? FilterWindowText.title(title.getString()) : menu.answer().line(FilterMenu.TITLE));
            switch (drawer) {
                case NONE -> rowWords.forEach(line -> draw(graphics, line));
                case PICK -> wordPicks(graphics, entry);
                case DATA -> {
                    draw(graphics, FilterWindowText.apply());
                    if (!dataStatus.getString().isEmpty()) {
                        draw(graphics, FilterWindowText.dataStatus(dataStatus, dataStatusBad));
                    }
                }
                case MORE -> draw(graphics, FilterWindowText.moreTitle());
            }
            if (page == Page.LIST) {
                wordAdd(graphics, contents);
            } else {
                wordEntry(graphics, entry);
            }
        });
    }

    /** The words that only change when the filter does, or what is open of it. */
    private void word(FilterContents contents, FilterContents.Entry entry) {
        if (contents == worded && first == wordedFirst && index == wordedIndex) {
            return;
        }
        worded = contents;
        wordedFirst = first;
        wordedIndex = index;
        rowWords.clear();
        for (int row = 0; row < FilterMenu.ROWS && !contents.entry(first + row).isEmpty(); row++) {
            FilterContents.Entry each = contents.entry(first + row);
            rowWords.add(FilterWindowText.rowLabel(row, label(each)));
            rowWords.add(FilterWindowText.rowMode(row, each));
            rowWords.add(FilterWindowText.rowTerms(row, each));
        }
        if (rowWords.isEmpty()) {
            rowWords.add(FilterWindowText.empty());
        }
        saidWords = entry.isEmpty() ? List.of() : FilterWindowText.said(entry);
    }

    private void draw(GuiGraphics graphics, PadWindowText.Line line) {
        Chrome.drawLine(graphics, font, leftPos, topPos, line);
    }

    private void key(GuiGraphics graphics, MachineLayout.Box box, int fill, int mouseX, int mouseY) {
        Chrome.box(graphics, leftPos, topPos, box, WindowColours.Look.plain(fill), mouseX, mouseY);
    }

    private void groundHead(GuiGraphics graphics, int mouseX, int mouseY) {
        if (page != Page.LIST) {
            WayBack.draw(graphics, leftPos, topPos, firstPlace(), mouseX, mouseY);
            if (!menu.isFull()) {
                key(graphics, FilterMenu.ADD_BUTTON, WindowColours.KEY, mouseX, mouseY);
            }
        }
        if (menu.canReset()) {
            boolean armed = Chrome.isArmed(asked, FilterMenu.BUTTON_RESET);
            Chrome.bayTab(graphics, leftPos, topPos, FilterMenu.RESET_TAB, Icons.RESET, armed, armed ? WindowColours.ARMED : Accents.PADS,
                    over(mouseX, mouseY, FilterMenu.RESET_TAB));
        }
    }

    // ------------------------------------------------------------------ drawing: the list

    private void groundList(GuiGraphics graphics, FilterContents contents, int mouseX, int mouseY) {
        for (int row = 0; row < FilterMenu.ROWS; row++) {
            FilterContents.Entry entry = contents.entry(first + row);
            if (entry.isEmpty()) {
                break;
            }
            boolean open = first + row == index;
            MachineLayout.Box remove = FilterMenu.rowRemove(row);
            boolean elsewhere = open || over(mouseX, mouseY, remove);
            Chrome.box(graphics, leftPos, topPos, FilterMenu.row(row), WindowColours.Look.picked(open), elsewhere ? -1 : mouseX, elsewhere ? -1 : mouseY);
            MachineLayout.Box bar = FilterMenu.rowBar(row);
            Paint.fill(graphics, leftPos + bar.x(), topPos + bar.y(), bar.width(), bar.height(), entry.blacklist() ? WindowColours.WARN : WindowColours.ON);
            for (PadAction action : PadAction.values()) {
                MachineLayout.Box at = FilterWindowText.rowArrow(row, entry, action);
                if (at != null) {
                    Chrome.glyph(graphics, FilterMenu.icon(action), leftPos + at.x(), topPos + at.y(), FilterMenu.colour(action));
                }
            }
            boolean armed = Chrome.isArmed(asked, FilterMenu.entryButton(first + row, FilterMenu.ENTRY_REMOVE));
            Chrome.iconButton(graphics, leftPos, topPos, remove, armed ? WindowColours.ARMED : WindowColours.KEY, Icons.CROSS, mouseX, mouseY);
        }
        mouse.scrollbar(graphics, leftPos, topPos, FilterMenu.SCROLLBAR, first, contents.size(), FilterMenu.ROWS, to -> first = to);
    }

    /** An entry in a slot's place, a pixel in from a frame: whatever it stands for right now, and its own stock in the corner. */
    private void drawPicture(GuiGraphics graphics, FilterContents.Entry entry, MachineLayout.Box slot, int inset) {
        if (entry.isEmpty()) {
            return;
        }
        int x = leftPos + slot.x() + inset;
        int y = topPos + slot.y() + inset;
        if (things.mobOf(entry) != null) {
            Chrome.icon(graphics, leftPos, topPos, slot, FilterMenu.picture(FilterMenu.Way.MOB), WindowColours.KEY);
            return;
        }
        Chrome.drawEntry(graphics, Chrome.shownNow(entry, things.under(entry)), x, y);
        if (entry.terms().keep() > 0 && entry.saysKeep()) {
            Chrome.drawKeep(graphics, entry.terms().keep(), x, y);
        }
    }

    /** What an entry is called here: a mob without an egg by its own name, and not by the id its entry asks for. */
    private Component label(FilterContents.Entry entry) {
        FilterThings.Mob mob = things.mobOf(entry);
        return mob == null ? Chrome.entryLabel(entry) : Component.literal(mob.name());
    }

    // ------------------------------------------------------------------ drawing: with no entry open

    private void groundAdd(GuiGraphics graphics, int mouseX, int mouseY) {
        if (menu.isFull()) {
            return;
        }
        for (FilterMenu.Way way : FilterMenu.Way.values()) {
            key(graphics, FilterWindowText.addButton(way), WindowColours.KEY, mouseX, mouseY);
            Chrome.icon(graphics, leftPos, topPos, FilterWindowText.addPicture(way), FilterMenu.picture(way), WindowColours.KEY);
        }
    }

    private void wordAdd(GuiGraphics graphics, FilterContents contents) {
        if (menu.isFull()) {
            draw(graphics, FilterWindowText.full());
        } else {
            draw(graphics, FilterWindowText.addTitle());
            for (FilterMenu.Way way : FilterMenu.Way.values()) {
                draw(graphics, FilterWindowText.addWord(way));
            }
        }
        if (contents.size() > 0) {
            FilterWindowText.editHint().forEach(line -> draw(graphics, line));
        }
    }

    // ------------------------------------------------------------------ drawing: the open entry

    /**
     * An entry with nothing in it yet has nothing to switch: its buttons come with what it stands for,
     * since a button is shown only when it can be pressed.
     */
    private void groundEntry(GuiGraphics graphics, FilterContents.Entry entry, int mouseX, int mouseY) {
        Chrome.slotFrame(graphics, leftPos + FilterMenu.ENTRY_SLOT.x() + 1, topPos + FilterMenu.ENTRY_SLOT.y() + 1);
        if (entry.isEmpty()) {
            return;
        }
        for (PadAction action : PadAction.values()) {
            Chrome.box(graphics, leftPos, topPos, FilterWindowText.button(action), FilterMenu.look(action, entry.on(action)), mouseX, mouseY);
        }
        key(graphics, FilterMenu.ENTRY_MODE_BUTTON, entry.blacklist() ? WindowColours.WARN : WindowColours.ON, mouseX, mouseY);
        if (FilterMenu.canMatch(entry)) {
            Chrome.box(graphics, leftPos, topPos, FilterMenu.ENTRY_MATCH_BUTTON, WindowColours.Look.switched(entry.matchComponents()), mouseX, mouseY);
            opener(graphics, FilterMenu.ENTRY_DATA_BUTTON, drawer == Drawer.DATA, mouseX, mouseY);
        }
        if (FilterMenu.canLookElsewhere(entry)) {
            Chrome.box(graphics, leftPos, topPos, FilterMenu.ENTRY_WRITTEN_BUTTON, WindowColours.Look.switched(entry.terms().written()), mouseX, mouseY);
        }
        if (FilterMenu.hasKey(entry)) {
            opener(graphics, FilterMenu.ENTRY_KEY_BUTTON, drawer == Drawer.PICK, mouseX, mouseY);
        }
        if (FilterMenu.hasMore(entry)) {
            Chrome.box(graphics, leftPos, topPos, FilterMenu.ENTRY_MORE_BUTTON, WindowColours.Look.picked(drawer == Drawer.MORE), mouseX, mouseY);
        }
        terms.drawGrounds(graphics, leftPos, topPos, mouseX, mouseY);
        key(graphics, FilterMenu.ENTRY_REMOVE_BUTTON, Chrome.isArmed(asked, FilterMenu.entryButton(index, FilterMenu.ENTRY_REMOVE))
                ? WindowColours.ARMED : WindowColours.KEY, mouseX, mouseY);
    }

    /** What an entry stands for, in the hollow a value stands in, with a pencil: a click opens where it is changed. */
    private void opener(GuiGraphics graphics, MachineLayout.Box box, boolean open, int mouseX, int mouseY) {
        Chrome.box(graphics, leftPos, topPos, box, WindowColours.EDGE, WindowColours.WELL, mouseX, mouseY);
        if (open) {
            Paint.ring(graphics, leftPos + box.x(), topPos + box.y(), box.width(), box.height(), WindowColours.ACCENT);
        }
        MachineLayout.Box pencil = FilterWindowText.pencil(box);
        Chrome.glyph(graphics, Icons.PENCIL, leftPos + pencil.x(), topPos + pencil.y(), WindowColours.INK_ASIDE);
    }

    private void wordEntry(GuiGraphics graphics, FilterContents.Entry entry) {
        if (!menu.isFull()) {
            draw(graphics, FilterWindowText.add());
        }
        FilterMenu.Way way = wayOf(page);
        draw(graphics, FilterWindowText.entryTitle(way));
        if (entry.isEmpty()) {
            FilterWindowText.newEntry(way, RecipeViewer.isThere()).forEach(line -> draw(graphics, line));
            return;
        }
        draw(graphics, matchesNothing(entry) ? FilterWindowText.entryNothing() : FilterWindowText.entryName(label(entry)));
        for (PadAction action : PadAction.values()) {
            PadWindowText.Line word = FilterWindowText.counts(action);
            int at = Chrome.drawLine(graphics, font, leftPos, topPos, word);
            Icons.Icon arrow = FilterMenu.icon(action);
            Chrome.glyph(graphics, arrow, at, topPos + word.box().y() + (7 - arrow.height()) / 2,
                    WindowColours.pictureInk(entry.on(action) ? FilterMenu.colour(action) : WindowColours.OFF));
        }
        draw(graphics, FilterWindowText.mode(entry.blacklist()));
        if (FilterMenu.canMatch(entry)) {
            draw(graphics, FilterWindowText.match());
            draw(graphics, FilterWindowText.data(hasData(entry)));
        }
        if (FilterMenu.canLookElsewhere(entry)) {
            draw(graphics, FilterWindowText.written());
        }
        if (FilterMenu.hasKey(entry)) {
            draw(graphics, FilterWindowText.key(entry));
        }
        if (FilterMenu.hasMore(entry)) {
            draw(graphics, FilterWindowText.more());
            saidWords.forEach(line -> draw(graphics, line));
        }
        terms.drawWords(graphics, font, leftPos, topPos, entry);
        draw(graphics, FilterWindowText.remove());
    }

    private static boolean hasData(FilterContents.Entry entry) {
        return !(entry.isFluid() ? entry.fluid().getComponentsPatch() : entry.item().getComponentsPatch()).isEmpty();
    }

    private static FilterMenu.Way wayOf(Page page) {
        return switch (page) {
            case LIST, ITEM -> FilterMenu.Way.ITEM;
            case TAG -> FilterMenu.Way.TAG;
            case MOD -> FilterMenu.Way.MOD;
            case NAME -> FilterMenu.Way.NAME;
            case MOB -> FilterMenu.Way.MOB;
        };
    }

    private static Page pageFor(FilterMenu.Way way) {
        return switch (way) {
            case ITEM -> Page.ITEM;
            case TAG -> Page.TAG;
            case MOD -> Page.MOD;
            case NAME -> Page.NAME;
            case MOB -> Page.MOB;
        };
    }

    /**
     * Whether nothing in the game could match a tag, a mod or a name, no block and no mob either: a machine may hold this Filter. Not said where
     * this side cannot know: of a name that is also looked for in what is written on an item, or that the server reads in another language.
     */
    private boolean matchesNothing(FilterContents.Entry entry) {
        return things.nothingFits(entry) && (entry.terms().name().isBlank() || !entry.terms().written() && !serverReadsOtherNames());
    }

    /**
     * Whether the server may call things by other names than this screen: another machine's server reads the names in
     * the language it runs in, mostly English, and never in the player's.
     */
    private boolean serverReadsOtherNames() {
        return minecraft != null && !minecraft.hasSingleplayerServer() && !minecraft.getLanguageManager().getSelected().startsWith("en_");
    }

    /** What a click with an item on the cursor writes; a chemical is named only where there are any. */
    private static final String ADD_HINT = Chemicals.present()
            ? "gui.actualgenerators.filter.add.hint.chemicals" : "gui.actualgenerators.filter.add.hint";

    // ------------------------------------------------------------------ drawing: what there is to pick from

    /** Under the box the tags, the mods or the mobs to pick from, the entry's own lit, or what the name fits. */
    private void groundPicks(GuiGraphics graphics, FilterContents.Entry entry, int mouseX, int mouseY) {
        Chrome.typingGround(graphics, leftPos, topPos, FilterMenu.PICK_BOX);
        int size = picks(entry);
        scroll = Math.clamp(scroll, 0, Math.max(0, size - pickRows()));
        for (int row = 0; page != Page.NAME && row < pickRows() && scroll + row < size; row++) {
            boolean own = page == Page.MOD ? entry.mod().filter(modRows().get(scroll + row)::equals).isPresent()
                    : page == Page.TAG && entry.tag().filter(tagRows(entry).get(scroll + row)::equals).isPresent();
            Chrome.box(graphics, leftPos, topPos, pickRow(row), WindowColours.Look.picked(own), mouseX, mouseY);
            if (page == Page.MOB && mobRows().get(scroll + row).egg().isEmpty()) {
                Chrome.icon(graphics, leftPos, topPos, FilterWindowText.mobPicture(row), FilterMenu.picture(FilterMenu.Way.MOB), WindowColours.KEY);
            }
        }
        mouse.scrollbar(graphics, leftPos, topPos, FilterMenu.PICK_BAR, scroll, size, pickRows(), to -> scroll = to);
    }

    /** How many rows are shown under the box at once. */
    private int pickRows() {
        return page == Page.MOB ? FilterMenu.MOB_ROWS : FilterMenu.PICK_ROWS;
    }

    private MachineLayout.Box pickRow(int row) {
        return page == Page.MOB ? FilterMenu.mobRow(row) : FilterMenu.pickRow(row);
    }

    private void wordPicks(GuiGraphics graphics, FilterContents.Entry entry) {
        int size = picks(entry);
        if (size == 0) {
            emptyRows(entry).forEach(line -> draw(graphics, line));
        }
        for (int row = 0; row < pickRows() && scroll + row < size; row++) {
            int at = scroll + row;
            draw(graphics, switch (page) {
                case MOD -> FilterWindowText.mod(row, FilterThings.modName(modRows().get(at)));
                case MOB -> FilterWindowText.mob(row, mobRows().get(at).name());
                case NAME -> FilterWindowText.found(row, nameRows(entry).isEmpty() ? things.mobsUnder(named(entry)).get(at).name()
                        : nameRows(entry).get(at).pictureName().getString());
                case LIST, ITEM, TAG -> FilterWindowText.tag(row, tagRows(entry).get(at).toString());
            });
        }
    }

    /** How many rows there are under the box. */
    private int picks(FilterContents.Entry entry) {
        return switch (page) {
            case MOD -> modRows().size();
            case MOB -> mobRows().size();
            case NAME -> nameRows(entry).isEmpty() ? things.mobsUnder(named(entry)).size() : nameRows(entry).size();
            case LIST, ITEM, TAG -> tagRows(entry).size();
        };
    }

    /** What stands under the box while there is nothing to list. */
    private List<PadWindowText.Line> emptyRows(FilterContents.Entry entry) {
        return switch (page) {
            case LIST, ITEM, TAG -> isSearching(entry) ? FilterWindowText.nothingFound(false, false)
                    : FilterWindowText.noTags(!entry.hasPicture());
            case MOD -> List.of(FilterWindowText.noMods());
            case MOB -> List.of(FilterWindowText.noMobs());
            case NAME -> lineEditor == null || NamePattern.of(lineEditor.getValue()).isBlank() ? FilterWindowText.namesExplained()
                    : FilterWindowText.nothingFound(entry.terms().written(), serverReadsOtherNames());
        };
    }

    // ------------------------------------------------------------------ what there is to pick from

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

    private List<FilterThings.Mob> mobRows() {
        return things.mobs(lineEditor == null ? "" : lineEditor.getValue());
    }

    /** Everything the name in the box fits, with the entry's further conditions, while it is still being typed; where no item or fluid does, the mobs. */
    private List<FilterContents.Entry> nameRows(FilterContents.Entry entry) {
        return things.under(named(entry));
    }

    /** The entry with the name in the box. */
    private FilterContents.Entry named(FilterContents.Entry entry) {
        return lineEditor == null ? FilterContents.Entry.EMPTY : entry.standingFor(FilterContents.Entry.ofName(NamePattern.of(lineEditor.getValue())));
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
        return DataComponentPatch.CODEC.encodeStart(ops(), patch).result().map(FromClient::write).orElse("");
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
        if (dataEditor == null || !FilterMenu.canMatch(entry) || minecraft == null || minecraft.level == null) {
            return;
        }
        if (dataEditor.getValue().length() >= DATA_TEXT_LIMIT) {
            tooMuchData();
            return;
        }
        String text = dataEditor.getValue().strip();
        DataComponentPatch patch;
        try {
            patch = text.isEmpty() ? DataComponentPatch.EMPTY : DataComponentPatch.CODEC.parse(ops(), FromClient.read(text)).getOrThrow();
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
            // The server takes the data off an entry with more than it keeps: said here, where the text still stands.
            if (!next.asSentByAClient(minecraft.level.registryAccess()).matchComponents()) {
                tooMuchData();
                return;
            }
        }
        send(index, next);
        setFocused(null);
        status(Component.translatable("gui.actualgenerators.filter.entry.data.applied"), false);
    }

    private void tooMuchData() {
        status(Component.translatable("gui.actualgenerators.filter.entry.data.bad",
                Component.translatable("gui.actualgenerators.filter.entry.data.too_much")), true);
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

    private static Component tr(String key) {
        return Component.translatable("gui.actualgenerators.filter." + key);
    }

    /** A fact, and in grey what a click does. */
    private static List<Component> tip(Component fact, String hint) {
        return List.of(fact, tr(hint).copy().withStyle(ChatFormatting.GRAY));
    }

    private List<Component> tooltip(int mouseX, int mouseY) {
        FilterContents.Entry entry = menu.entry(index);
        if (menu.canReset() && over(mouseX, mouseY, FilterMenu.RESET_TAB)) {
            return Chrome.isArmed(asked, FilterMenu.BUTTON_RESET) ? Chrome.askedAgain(menu, FilterMenu.BUTTON_RESET) : tip(tr("reset"), "reset.hint");
        }
        if (menu.answer() != WindowAnswer.NONE && over(mouseX, mouseY, FilterMenu.TITLE)) {
            return List.of(menu.answer().whole());
        }
        if (page != Page.LIST && over(mouseX, mouseY, firstPlace())) {
            return tip(tr("entry.back"), "entry.back.hint");
        }
        List<Component> lines = switch (drawer) {
            case NONE -> listTooltip(mouseX, mouseY);
            case PICK -> pickTooltip(entry, mouseX, mouseY);
            case DATA -> over(mouseX, mouseY, FilterMenu.DATA_APPLY_BUTTON) ? List.of(tr("entry.data.apply.tip")) : List.of();
            case MORE -> List.of();
        };
        return !lines.isEmpty() ? lines : page == Page.LIST ? addTooltip(mouseX, mouseY) : entryTooltip(entry, mouseX, mouseY);
    }

    private List<Component> addTooltip(int mouseX, int mouseY) {
        for (FilterMenu.Way way : FilterMenu.Way.values()) {
            if (!menu.isFull() && over(mouseX, mouseY, FilterWindowText.addButton(way))) {
                return List.of(FilterWindowText.addTip(way));
            }
        }
        return List.of();
    }

    private List<Component> listTooltip(int mouseX, int mouseY) {
        for (int row = 0; row < FilterMenu.ROWS; row++) {
            FilterContents.Entry entry = menu.entry(first + row);
            if (entry.isEmpty()) {
                break;
            }
            if (over(mouseX, mouseY, FilterMenu.rowRemove(row))) {
                return removeTooltip(first + row);
            }
            if (over(mouseX, mouseY, FilterMenu.row(row))) {
                List<Component> lines = new ArrayList<>(List.of(label(entry)));
                lines.add(FilterWindowText.counts(entry).copy().withStyle(ChatFormatting.GRAY));
                FilterWindowText.termsOf(entry).forEach(line -> lines.add(line.copy().withStyle(ChatFormatting.GRAY)));
                if (matchesNothing(entry)) {
                    lines.add(tr("entry.nothing").copy().withStyle(ChatFormatting.RED));
                }
                if (first + row != index) {
                    lines.add(tr("row.hint").copy().withStyle(ChatFormatting.GRAY));
                }
                return lines;
            }
        }
        return List.of();
    }

    private List<Component> removeTooltip(int at) {
        int button = FilterMenu.entryButton(at, FilterMenu.ENTRY_REMOVE);
        return Chrome.isArmed(asked, button) ? Chrome.askedAgain(menu, button) : List.of(tr("remove"));
    }

    private List<Component> pickTooltip(FilterContents.Entry entry, int mouseX, int mouseY) {
        if (lineEditor != null && !lineEditor.isFocused() && over(mouseX, mouseY, FilterMenu.PICK_BOX)) {
            List<Component> lines = new ArrayList<>();
            lines.add(tr(switch (page) {
                case MOD, MOB -> "entry.mod.box.tip";
                case NAME -> "entry.name.box.tip";
                case LIST, ITEM, TAG -> "entry.tag.box.tip";
            }));
            if (page == Page.NAME && serverReadsOtherNames()) {
                lines.add(tr("entry.name.language").copy().withStyle(ChatFormatting.GRAY));
            }
            return lines;
        }
        int at = rowAt(entry, mouseX, mouseY);
        if (at >= 0 && page == Page.MOB) {
            FilterThings.Mob mob = mobRows().get(at);
            return List.of(Component.literal(mob.name()), Component.literal(mob.id().toString()).withStyle(ChatFormatting.GRAY),
                    tr("entry.mob.hint").copy().withStyle(ChatFormatting.GRAY));
        }
        return at < 0 ? List.of() : page == Page.MOD ? tip(Component.literal(FilterThings.modName(modRows().get(at))), "entry.mod.hint")
                : tip(Component.literal("#" + tagRows(entry).get(at)), "entry.row.hint");
    }

    private static List<Component> howToAdd(Component what) {
        List<Component> lines = new ArrayList<>(List.of(what, Component.translatable(ADD_HINT).withStyle(ChatFormatting.GRAY)));
        if (RecipeViewer.isThere()) {
            lines.add(Component.translatable("gui.actualgenerators.filter.add.hint.jei").withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    private List<Component> entryTooltip(FilterContents.Entry entry, int mouseX, int mouseY) {
        if (!menu.isFull() && over(mouseX, mouseY, FilterMenu.ADD_BUTTON)) {
            return howToAdd(tr("add.tip"));
        }
        if (over(mouseX, mouseY, FilterMenu.ENTRY_SLOT)) {
            return howToAdd(tr("entry.slot"));
        }
        if (entry.isEmpty()) {
            return List.of();
        }
        if (over(mouseX, mouseY, FilterMenu.ENTRY_NAME)) {
            return List.of(label(entry));
        }
        for (PadAction action : PadAction.values()) {
            if (over(mouseX, mouseY, FilterWindowText.button(action))) {
                return tip(FilterWindowText.explained(action, entry.on(action)), "switch.hint");
            }
        }
        if (over(mouseX, mouseY, FilterMenu.ENTRY_MODE_BUTTON)) {
            return tip(tr(entry.blacklist() ? "mode.block.tip" : "mode.allow.tip"), "switch.hint");
        }
        if (FilterMenu.canMatch(entry) && over(mouseX, mouseY, FilterMenu.ENTRY_MATCH_BUTTON)) {
            return tip(tr(entry.matchComponents() ? "entry.match.on" : "entry.match.off"), "switch.hint");
        }
        if (FilterMenu.canMatch(entry) && over(mouseX, mouseY, FilterMenu.ENTRY_DATA_BUTTON)) {
            return tip(tr("entry.data.tip"), "entry.data.hint");
        }
        if (FilterMenu.canLookElsewhere(entry) && over(mouseX, mouseY, FilterMenu.ENTRY_WRITTEN_BUTTON)) {
            return tip(tr(entry.terms().written() ? "entry.written.on" : "entry.written.off"), "switch.hint");
        }
        if (FilterMenu.hasKey(entry) && over(mouseX, mouseY, FilterMenu.ENTRY_KEY_BUTTON)) {
            return tip(FilterWindowText.keyWhole(entry), switch (entry.kind()) {
                case MOD -> "entry.key.mod";
                case NAME -> "entry.key.name";
                case TAG, EXACT, DAMAGED, ENCHANTED -> "entry.key.tag";
            });
        }
        if (FilterMenu.hasMore(entry) && over(mouseX, mouseY, FilterMenu.ENTRY_MORE_BUTTON)) {
            return drawer == Drawer.MORE ? tip(tr("entry.more.tip"), "entry.close") : List.of(tr("entry.more.tip"));
        }
        if (over(mouseX, mouseY, FilterMenu.ENTRY_REMOVE_BUTTON)) {
            return removeTooltip(index);
        }
        return terms.tooltip(mouseX, mouseY, leftPos, topPos);
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (mouse.isOnBar(mouseX, mouseY) && mouse.press(mouseX, mouseY, button)) {
            // Whoever scrolls while typing goes on typing.
            return true;
        }
        // A click away from a focused editor takes the keys back from it, and what stands in it.
        if (getFocused() instanceof AbstractWidget widget && !widget.isMouseOver(mouseX, mouseY)) {
            leave();
        }
        if (button != 0 && button != 1) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        boolean handled = clicked(mouseX, mouseY, button);
        EditBox before = typing();
        if (handled || !super.mouseClicked(mouseX, mouseY, button)) {
            return handled;
        }
        if (typing() != null && typing() != before) {
            terms.entered(typing(), menu.entry(index));
        }
        return true;
    }

    private boolean clicked(double mouseX, double mouseY, int button) {
        FilterContents.Entry entry = menu.entry(index);
        if (page != Page.LIST && over(mouseX, mouseY, FilterMenu.ENTRY_SLOT)) {
            ItemStack carried = menu.getCarried();
            if (!carried.isEmpty()) {
                acceptPicture(index, FilterMenu.entryFor(carried, button == 1));
            }
            return true;
        }
        if (button != 0) {
            return false;
        }
        if (menu.canReset() && over(mouseX, mouseY, FilterMenu.RESET_TAB)) {
            if (pressAsked(FilterMenu.BUTTON_RESET)) {
                first = 0;
                open(Page.LIST, -1);
            }
            return true;
        }
        if (page != Page.LIST && over(mouseX, mouseY, firstPlace())) {
            click();
            closeInner();
            return true;
        }
        return switch (drawer) {
            case NONE -> clickList(mouseX, mouseY);
            case PICK -> clickPick(entry, mouseX, mouseY);
            case DATA -> clickData(mouseX, mouseY);
            case MORE -> false;
        } || (page == Page.LIST ? clickAdd(mouseX, mouseY) : clickEntry(entry, mouseX, mouseY));
    }

    private boolean clickAdd(double mouseX, double mouseY) {
        for (FilterMenu.Way way : FilterMenu.Way.values()) {
            if (!menu.isFull() && over(mouseX, mouseY, FilterWindowText.addButton(way))) {
                click();
                open(pageFor(way), -1);
                return true;
            }
        }
        return false;
    }

    private boolean clickList(double mouseX, double mouseY) {
        for (int row = 0; row < FilterMenu.ROWS; row++) {
            int at = first + row;
            FilterContents.Entry entry = menu.entry(at);
            if (entry.isEmpty()) {
                break;
            }
            if (over(mouseX, mouseY, FilterMenu.rowRemove(row))) {
                removed(at);
                return true;
            }
            if (over(mouseX, mouseY, FilterMenu.row(row))) {
                if (at != index) {
                    click();
                    open(pageOf(entry), at);
                }
                return true;
            }
        }
        return false;
    }

    private boolean clickPick(FilterContents.Entry entry, double mouseX, double mouseY) {
        int picked = rowAt(entry, mouseX, mouseY);
        if (picked < 0) {
            return false;
        }
        click();
        send(index, page == Page.MOB ? mobRows().get(picked).entry()
                : page == Page.MOD ? entry.standingFor(FilterContents.Entry.ofMod(modRows().get(picked))) : withTag(entry, tagRows(entry).get(picked)));
        toggle(Drawer.PICK);
        return true;
    }

    private boolean clickData(double mouseX, double mouseY) {
        if (!over(mouseX, mouseY, FilterMenu.DATA_APPLY_BUTTON)) {
            return false;
        }
        click();
        applyData();
        return true;
    }

    private boolean clickEntry(FilterContents.Entry entry, double mouseX, double mouseY) {
        if (!menu.isFull() && over(mouseX, mouseY, FilterMenu.ADD_BUTTON)) {
            click();
            open(Page.LIST, -1);
            return true;
        }
        if (entry.isEmpty()) {
            return false;
        }
        if (over(mouseX, mouseY, FilterMenu.ENTRY_REMOVE_BUTTON)) {
            removed(index);
            return true;
        }
        if (FilterMenu.hasMore(entry) && over(mouseX, mouseY, FilterMenu.ENTRY_MORE_BUTTON)) {
            click();
            toggle(Drawer.MORE);
            return true;
        }
        if (FilterMenu.hasKey(entry) && over(mouseX, mouseY, FilterMenu.ENTRY_KEY_BUTTON)) {
            click();
            edit(Drawer.PICK);
            return true;
        }
        if (FilterMenu.canMatch(entry) && over(mouseX, mouseY, FilterMenu.ENTRY_DATA_BUTTON)) {
            click();
            edit(Drawer.DATA);
            return true;
        }
        return false;
    }

    /** What is turned on the open entry's page; the list has nothing of the kind. */
    @Override
    protected List<Turn> turns() {
        return page == Page.LIST ? List.of() : menu.turns(index, drawer == Drawer.MORE);
    }

    /** By a click or by the wheel, it takes what stands in a box first, which is part of the entry it changes. */
    @Override
    public void pressTurn(int id) {
        leave();
        FilterContents.Entry next = FilterMenu.turned(menu.entry(index), id);
        if (next == null) {
            press(id);
        } else {
            click();
            send(index, next);
        }
    }

    /** Which tag, mod or mob is under the mouse, or -1; what a name fits is only shown. */
    private int rowAt(FilterContents.Entry entry, double mouseX, double mouseY) {
        int size = page == Page.NAME ? 0 : picks(entry);
        for (int row = 0; row < pickRows() && scroll + row < size; row++) {
            if (over(mouseX, mouseY, pickRow(row))) {
                return scroll + row;
            }
        }
        return -1;
    }

    /** An entry comes off the list, by its row's cross or by its own Remove, once it has been asked for where it asks. */
    private void removed(int at) {
        if (!pressAsked(FilterMenu.entryButton(at, FilterMenu.ENTRY_REMOVE))) {
            return;
        }
        if (at == index) {
            open(Page.LIST, -1);
        } else if (at < index) {
            index--;
        }
    }

    // ------------------------------------------------------------------ what is open

    private void open(Page next, int at) {
        page = next;
        index = at;
        gone = 0;
        first = at < 0 ? first : Math.clamp(first, Math.max(0, at - FilterMenu.ROWS + 1), at);
        setFocused(null);
        // What a new entry for a tag, a mod, a name or a mob needs first is which one.
        show(at < 0 && next != Page.LIST && next != Page.ITEM ? Drawer.PICK : Drawer.NONE);
    }

    /** Opens it in the list's place, or closes it for the list; an entry that has come to nothing closes with it. */
    private void toggle(Drawer which) {
        leave();
        if (drawer != which) {
            show(which);
            return;
        }
        FilterContents.Entry entry = menu.entry(index);
        if (entry.isEmpty()) {
            open(Page.LIST, -1);
            return;
        }
        // A picture without a tag made a tag entry that item's own.
        page = pageOf(entry);
        show(Drawer.NONE);
    }

    /** A pencil: opens the box to type in, and pressed again goes on typing there. The way back is the tab, Escape or Enter. */
    private void edit(Drawer which) {
        if (drawer != which) {
            toggle(which);
        } else if (which == Drawer.DATA) {
            setFocused(dataEditor);
        } else {
            typeInLine();
        }
    }

    private void show(Drawer which) {
        drawer = which;
        scroll = 0;
        refreshEditors();
        typeInLine();
    }

    /** The cursor into the one line, with all of it marked. */
    private void typeInLine() {
        if (lineEditor != null) {
            setFocused(lineEditor);
            lineEditor.moveCursorToEnd(false);
            lineEditor.setHighlightPos(0);
        }
    }

    @Override
    protected boolean closeInner() {
        if (page == Page.LIST) {
            return false;
        }
        if (drawer == Drawer.NONE) {
            leave();
            open(Page.LIST, -1);
        } else {
            toggle(drawer);
        }
        return true;
    }

    @Override
    public void onClose() {
        leave();
        super.onClose();
    }

    @Override
    protected boolean scrolled(double mouseX, double mouseY, double by) {
        int step = (int) Math.signum(by);
        switch (drawer) {
            case NONE -> first = Math.clamp(first - step, 0, Math.max(0, menu.contents().size() - FilterMenu.ROWS));
            case PICK -> scroll = Math.max(0, scroll - step);
            case DATA -> {
                return dataEditor != null && (dataEditor.isMouseOver(mouseX, mouseY) || over(mouseX, mouseY, FilterMenu.DATA_BAR))
                        && dataEditor.mouseScrolled(mouseX, mouseY, 0, by);
            }
            case MORE -> {
                return false;
            }
        }
        return true;
    }

    /** While an editor has focus every key is its own, the inventory key included. */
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
                        if (box == lineEditor) {
                            toggle(Drawer.PICK);
                        }
                    }
                }
                case GLFW.GLFW_KEY_ESCAPE -> {
                    setFocused(null);
                    if (box == lineEditor) {
                        toggle(Drawer.PICK);
                    }
                }
                case GLFW.GLFW_KEY_TAB -> {
                    EditBox next = terms.after(box, hasShiftDown());
                    if (next != null && take(box)) {
                        setFocused(next);
                        terms.entered(next, menu.entry(index));
                    }
                }
                default -> box.keyPressed(key, scanCode, modifiers);
            }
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
        if (menu.contents().size() > size) {
            index = page == Page.LIST ? -1 : size;
            first = Math.max(first, size + 1 - FilterMenu.ROWS);
        }
    }

    /** The click a button makes, for one that is no button of the menu's. */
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

    @Override
    protected boolean isOverOwn(double mouseX, double mouseY) {
        return menu.canReset() && over(mouseX, mouseY, FilterMenu.RESET_TAB);
    }

    private boolean over(double mouseX, double mouseY, MachineLayout.Box box) {
        return Chrome.isOver(mouseX, mouseY, leftPos, topPos, box);
    }
}
