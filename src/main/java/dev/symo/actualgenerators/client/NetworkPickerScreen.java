package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.Sharing;
import dev.symo.actualgenerators.menu.Icons;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.NetworkPickerMenu;
import dev.symo.actualgenerators.menu.PickerWindowText;
import dev.symo.actualgenerators.menu.SecondPress;
import dev.symo.actualgenerators.menu.WindowAnswer;
import dev.symo.actualgenerators.menu.WindowColours;
import dev.symo.actualgenerators.network.CreateNetworkPayload;
import dev.symo.actualgenerators.network.InviteMemberPayload;
import dev.symo.actualgenerators.network.RenameNetworkPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.DyeColor;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The linking tool's window: every network the player may use, a name box for a new one, and
 * for the network the block is on: sixteen colours, whose it is, who else may use it, who is
 * invited and a box to invite one more. And a way off.
 *
 * <p>A plain screen rather than a container screen: there are no slots, and the inventory key
 * must not close a window somebody is typing a name into.
 */
public class NetworkPickerScreen extends SlotlessScreen<NetworkPickerMenu> {
    /** The crown on an invited player's line: make them the owner. */
    private static final String[] CROWN = {
            "#.#.#",
            "##.##",
            "#####",
            "#####"};

    /** The eye at the end of a network's row: look, without joining. */
    private static final String[] EYE = {
            ".###.",
            "#.#.#",
            ".###."};

    /** The cross before it: forget the network, once it is empty and if it is yours. */
    private static final String[] CROSS = {
            "#...#",
            ".#.#.",
            "..#..",
            ".#.#.",
            "#...#"};

    private EditBox nameField;
    /** What the name box was given to start with. The suggestion moves on with the list while the window is open. */
    private String suggested = "";
    /** Only the owner gets one. */
    private @Nullable EditBox inviteField;
    /** Only while there are more networks than rows. */
    private @Nullable EditBox searchField;
    /** What is typed in it, kept when the window is made anew for another size. */
    private String searched = "";
    /** The networks the search leaves, as their places in the menu's list. */
    private List<Integer> shown = List.of();
    /** The box on the row of the network that is given a new name, while it is. */
    private @Nullable EditBox renameField;
    private @Nullable UUID renaming;
    private String renamedFrom = "";
    private int scroll;
    private int memberScroll;
    /** The colour last clicked, shown at once; the list itself is a snapshot from when the window opened. */
    private int pickedColour = -1;
    /** Leaving, a cross and a crown ask before they do it. */
    private final SecondPress asked = new SecondPress();
    /** The last snapshot the widgets were made for. */
    private int seenVersion;

    public NetworkPickerScreen(NetworkPickerMenu menu, Inventory playerInventory, Component title) {
        super(menu, title, NetworkPickerMenu.WIDTH, NetworkPickerMenu.HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        nameField = field(NetworkPickerMenu.NAME_FIELD, LinkNetworkManager.MAX_NAME_LENGTH,
                Component.translatable("gui.actualgenerators.picker.name"));
        suggested = menu.suggestedName();
        nameField.setValue(suggested);
        addRenderableWidget(nameField);
        inviteField = null;
        searchField = null;
        renameField = null;
        renaming = null;
        asked.forget();
        seenVersion = menu.version();
        addInviteFieldIfOwner();
        matchSearchField();
        // With a list to search, that is what a player opens the window for more often than a new network.
        setInitialFocus(searchField == null ? nameField : searchField);
    }

    @Override
    public void resize(Minecraft minecraft, int width, int height) {
        TypedText.keep(this, () -> super.resize(minecraft, width, height));
    }

    /** The search box comes and goes with the need for it, and the list is what it leaves. */
    private void matchSearchField() {
        if (menu.searches() && searchField == null) {
            searchField = field(NetworkPickerMenu.SEARCH_FIELD, LinkNetworkManager.MAX_NAME_LENGTH,
                    Component.translatable("gui.actualgenerators.picker.search"));
            Chrome.dressTextBox(searchField, PickerWindowText.search().fit(font::width));
            searchField.setValue(searched);
            searchField.setResponder(this::search);
            addRenderableWidget(searchField);
        } else if (!menu.searches() && searchField != null) {
            removeWidget(searchField);
            searchField = null;
            searched = "";
        }
        search(searched);
    }

    private void search(String typed) {
        if (!typed.equals(searched)) {
            stopRenaming();
            scroll = 0;
        }
        searched = typed;
        shown = menu.found(typed);
        scroll = Mth.clamp(scroll, 0, Math.max(0, shown.size() - rows()));
    }

    /** The search box stands in the first row's place. */
    private int firstRow() {
        return searchField == null ? 0 : 1;
    }

    private int rows() {
        return NetworkPickerMenu.ROWS - firstRow();
    }

    /** The network a row shows, as its place in the menu's list; -1 for a row with none. */
    private int at(int row) {
        int index = scroll + row - firstRow();
        return row >= firstRow() && index < shown.size() ? shown.get(index) : -1;
    }

    private void startRenaming(int row, LinkNetworkManager.Summary summary) {
        stopRenaming();
        renaming = summary.id();
        renameField = field(NetworkPickerMenu.rowName(row, NetworkPickerMenu.canDelete(summary)), LinkNetworkManager.MAX_NAME_LENGTH,
                Component.translatable("gui.actualgenerators.picker.rename.name"));
        renameField.setValue(summary.name());
        renamedFrom = summary.name();
        addRenderableWidget(renameField);
        setFocused(renameField);
    }

    private void stopRenaming() {
        if (renameField != null) {
            if (getFocused() == renameField) {
                setFocused(null);
            }
            removeWidget(renameField);
        }
        renameField = null;
        renaming = null;
    }

    /** The name as it was, or none at all, asks for nothing. Whether another one was sent. */
    private boolean takeNewName() {
        boolean another = renameField != null && renaming != null && !renameField.getValue().isBlank()
                && !renameField.getValue().equals(renamedFrom);
        if (another) {
            PacketDistributor.sendToServer(new RenameNetworkPayload(menu.containerId, renaming, renameField.getValue()));
        }
        stopRenaming();
        return another;
    }

    private void addInviteFieldIfOwner() {
        if (inviteField == null && menu.current() != null && menu.owns()) {
            inviteField = field(NetworkPickerMenu.INVITE_FIELD, InviteMemberPayload.MAX_NAME_LENGTH,
                    Component.translatable("gui.actualgenerators.picker.invite.name"));
            // The box says what goes in it: the Invite button beside it is there once a name is.
            Chrome.dressTextBox(inviteField, PickerWindowText.inviteName().fit(font::width));
            addRenderableWidget(inviteField);
        }
    }

    private EditBox field(MachineLayout.Box box, int maxLength, Component label) {
        EditBox field = new EditBox(font, left + box.x() + 3, top + box.y() + 3, box.width() - 6, box.height() - 6, label);
        Chrome.dressTextBox(field);
        field.setMaxLength(maxLength);
        return field;
    }

    /** A fresh snapshot: the invite box empties, its list starts at the top, a new owner gets the box. */
    private void catchUp() {
        if (menu.version() != seenVersion) {
            seenVersion = menu.version();
            // The row that was asked about may be another one's now.
            asked.forget();
            memberScroll = 0;
            if (inviteField != null) {
                inviteField.setValue("");
            }
            addInviteFieldIfOwner();
            stopRenaming();
            matchSearchField();
        }
    }

    // ------------------------------------------------------------------ drawing

    /** The panel goes under the widgets, so it is part of the background. */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        catchUp();
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        Chrome.panel(graphics, left, top, NetworkPickerMenu.WIDTH, NetworkPickerMenu.HEIGHT);
        Chrome.drawLine(graphics, font, left, top, menu.answer() == WindowAnswer.NONE ? PickerWindowText.title(title)
                : menu.answer().line(NetworkPickerMenu.TITLE));
        Chrome.typingGround(graphics, left, top, NetworkPickerMenu.NAME_FIELD);
        labelled(graphics, NetworkPickerMenu.CREATE_BUTTON, Chrome.ON, "gui.actualgenerators.picker.create", mouseX, mouseY);
        drawNetworks(graphics, mouseX, mouseY);
        if (menu.current() != null) {
            drawCurrent(graphics, mouseX, mouseY);
        }
        if (menu.canLeave()) {
            Chrome.box(graphics, left, top, NetworkPickerMenu.LEAVE_BUTTON, look(NetworkPickerMenu.BUTTON_LEAVE, Chrome.WARN), mouseX, mouseY);
            Chrome.drawLine(graphics, font, left, top, PickerWindowText.button(NetworkPickerMenu.LEAVE_BUTTON, "gui.actualgenerators.picker.leave"));
        }
    }

    /** A button as it is, or red once it has asked. */
    private WindowColours.Look look(int button, int fill) {
        return Chrome.isArmed(asked, button) ? WindowColours.Look.ARMED : new WindowColours.Look(Chrome.BUTTON_EDGE, fill);
    }

    /** A button with its word on it, the word one of the menu's lines. */
    private void labelled(GuiGraphics graphics, MachineLayout.Box box, int fill, String key, int mouseX, int mouseY) {
        Chrome.box(graphics, left, top, box, Chrome.BUTTON_EDGE, fill, mouseX, mouseY);
        Chrome.drawLine(graphics, font, left, top, PickerWindowText.button(box, key));
    }

    private void drawNetworks(GuiGraphics graphics, int mouseX, int mouseY) {
        List<LinkNetworkManager.Summary> choices = menu.choices();
        if (choices.isEmpty()) {
            for (var line : PickerWindowText.empty()) {
                Chrome.drawLine(graphics, font, left, top, line);
            }
        }
        if (searchField != null) {
            Chrome.typingGround(graphics, left, top, NetworkPickerMenu.SEARCH_FIELD);
            if (shown.isEmpty()) {
                Chrome.drawLine(graphics, font, left, top, PickerWindowText.nothingFound());
            }
        }
        for (int index = 0; index < NetworkPickerMenu.ROWS; index++) {
            if (at(index) < 0) {
                continue;
            }
            LinkNetworkManager.Summary summary = choices.get(at(index));
            boolean crossed = NetworkPickerMenu.canDelete(summary);
            boolean renamed = summary.id().equals(renaming);
            MachineLayout.Box row = NetworkPickerMenu.row(index, crossed);
            boolean current = summary.id().equals(menu.current());
            // The tool's last network is framed white on the plain fill; it is never the current one.
            boolean remembered = summary.id().equals(menu.remembered());
            Chrome.box(graphics, left, top, row, current || remembered ? Chrome.SELECTED_EDGE : Chrome.BUTTON_EDGE,
                    current ? Chrome.ACCENT : Chrome.DARK, mouseX, mouseY);
            int x = left + row.x();
            int y = top + row.y();
            Chrome.swatch(graphics, x + 3, y + 3, 8, 8, Chrome.networkColour(colourOf(summary)));
            // The name and the counts are two of the menu's lines, in boxes that do not meet.
            if (renamed) {
                Chrome.box(graphics, left, top, NetworkPickerMenu.rowName(index, crossed), Chrome.SELECTED_EDGE, Chrome.WELL, -1, -1);
            } else {
                PickerWindowText.Row text = PickerWindowText.row(index, crossed, summary.name(), summary.pads(),
                        summary.injectors(), font::width);
                Chrome.drawLine(graphics, font, left, top, text.name());
                Chrome.drawLine(graphics, font, left, top, text.count());
            }
            if (crossed) {
                MachineLayout.Box bin = NetworkPickerMenu.rowDelete(index);
                Chrome.box(graphics, left, top, bin, Chrome.BUTTON_EDGE, Chrome.WARN, mouseX, mouseY);
                Chrome.glyph(graphics, CROSS, left + bin.x() + 4, top + bin.y() + 4, WindowColours.INK_WHITE);
            }
            if (NetworkPickerMenu.canRename(summary)) {
                // A pencil, and a tick while the name is typed.
                MachineLayout.Box pencil = NetworkPickerMenu.rowRename(index);
                Chrome.box(graphics, left, top, pencil, Chrome.BUTTON_EDGE, renamed ? Chrome.ON : Chrome.DARK, mouseX, mouseY);
                Chrome.glyph(graphics, renamed ? Icons.CHECK : Icons.PENCIL,
                        left + pencil.x() + 4, top + pencil.y() + 4, WindowColours.INK_WHITE);
            }
            MachineLayout.Box eye = NetworkPickerMenu.rowView(index);
            Chrome.box(graphics, left, top, eye, Chrome.BUTTON_EDGE, Chrome.DARK, mouseX, mouseY);
            Chrome.glyph(graphics, EYE, left + eye.x() + 4, top + eye.y() + 5, WindowColours.INK_WHITE);
        }
    }

    /** The network the block is on: its colours, whose it is, who else may use it, who is invited. */
    private void drawCurrent(GuiGraphics graphics, int mouseX, int mouseY) {
        boolean owns = menu.owns();
        LinkNetworkManager.Access access = currentAccess();
        String shared = access.sharing().key();
        if (owns) {
            // The palette, the switch and the invite box are the owner's: nobody else is shown
            // a control a click on does nothing with. The network's colour is on its row.
            int shown = currentColour();
            for (int dye = 0; dye < NetworkPickerMenu.COLOURS; dye++) {
                int rgb = NetworkPickerMenu.dyeColour(dye);
                Chrome.box(graphics, left, top, NetworkPickerMenu.colourCell(dye),
                        rgb == shown ? Chrome.SELECTED_EDGE : Chrome.BUTTON_EDGE, Chrome.networkColour(rgb), mouseX, mouseY);
            }
            labelled(graphics, NetworkPickerMenu.SHARED_BUTTON, switch (access.sharing()) {
                case PRIVATE -> Chrome.OFF;
                case TEAM -> Chrome.ACCENT;
                case PUBLIC -> Chrome.ON;
            }, shared, mouseX, mouseY);
            Chrome.typingGround(graphics, left, top, NetworkPickerMenu.INVITE_FIELD);
            if (canInvite()) {
                labelled(graphics, NetworkPickerMenu.INVITE_BUTTON, Chrome.ON, "gui.actualgenerators.picker.invite", mouseX, mouseY);
            }
        } else {
            // Who else may use it is still a fact a guest reads: the word, and no button round it.
            Chrome.drawLine(graphics, font, left, top, PickerWindowText.word(NetworkPickerMenu.SHARED_BUTTON, shared));
        }
        if (access.ownerName().isEmpty()) {
            labelled(graphics, NetworkPickerMenu.OWNER_LINE, Chrome.ACCENT, "gui.actualgenerators.picker.claim", mouseX, mouseY);
        } else {
            Chrome.drawLine(graphics, font, left, top, PickerWindowText.owner(access.ownerName()));
        }
        List<LinkNetworkManager.Member> members = menu.members();
        if (members.isEmpty()) {
            Chrome.drawLine(graphics, font, left, top, PickerWindowText.membersNone());
        }
        for (int index = 0; index < NetworkPickerMenu.MEMBER_ROWS && memberScroll + index < members.size(); index++) {
            MachineLayout.Box row = NetworkPickerMenu.memberRow(index);
            Chrome.box(graphics, left, top, row, Chrome.BUTTON_EDGE, Chrome.DARK, -1, -1);
            Chrome.drawLine(graphics, font, left, top, PickerWindowText.member(index, members.get(memberScroll + index).name()));
            if (owns) {
                MachineLayout.Box crown = NetworkPickerMenu.memberTransfer(index);
                WindowColours.Look handOver = look(NetworkPickerMenu.BUTTON_TRANSFER_BASE + memberScroll + index, Chrome.ACCENT);
                Chrome.box(graphics, left, top, crown, handOver, mouseX, mouseY);
                Chrome.glyph(graphics, CROWN, left + crown.x() + 4, top + crown.y() + 4, Chrome.inkFor(handOver.fill()));
                MachineLayout.Box remove = NetworkPickerMenu.memberRemove(index);
                Chrome.box(graphics, left, top, remove, look(NetworkPickerMenu.BUTTON_MEMBER_BASE + memberScroll + index, Chrome.WARN), mouseX, mouseY);
                Chrome.glyph(graphics, CROSS, left + remove.x() + 4, top + remove.y() + 3, WindowColours.INK_WHITE);
            }
        }
    }

    /** Whether Invite does anything: a name is in the box. */
    private boolean canInvite() {
        return inviteField != null && !inviteField.getValue().isBlank();
    }

    private static Component ownerLine(LinkNetworkManager.Access access) {
        return access.ownerName().isEmpty()
                ? Component.translatable("gui.actualgenerators.picker.owner.none")
                : Component.translatable("gui.actualgenerators.picker.owner", access.ownerName());
    }

    private static Component sharedLine(LinkNetworkManager.Access access) {
        return Component.translatable(access.sharing().key() + ".tip");
    }

    private static Component hint(String key) {
        return Component.translatable(key).withStyle(ChatFormatting.GRAY);
    }

    @Override
    protected List<Component> tooltip(int mouseX, int mouseY) {
        List<Component> lines = new ArrayList<>();
        if (menu.answer() != WindowAnswer.NONE && over(mouseX, mouseY, NetworkPickerMenu.TITLE)) {
            lines.add(menu.answer().whole());
            return lines;
        }
        if (menu.canLeave() && over(mouseX, mouseY, NetworkPickerMenu.LEAVE_BUTTON)) {
            return Chrome.isArmed(asked, NetworkPickerMenu.BUTTON_LEAVE) ? Chrome.askedAgain(menu, NetworkPickerMenu.BUTTON_LEAVE)
                    : List.of(Component.translatable("gui.actualgenerators.picker.leave.tip"));
        }
        List<LinkNetworkManager.Summary> choices = menu.choices();
        for (int index = 0; index < NetworkPickerMenu.ROWS; index++) {
            if (at(index) < 0) {
                continue;
            }
            LinkNetworkManager.Summary summary = choices.get(at(index));
            boolean crossed = NetworkPickerMenu.canDelete(summary);
            if (crossed && over(mouseX, mouseY, NetworkPickerMenu.rowDelete(index))) {
                lines.add(Component.translatable("gui.actualgenerators.picker.delete"));
                lines.add(hint("gui.actualgenerators.picker.delete.hint"));
                return lines;
            }
            if (NetworkPickerMenu.canRename(summary) && over(mouseX, mouseY, NetworkPickerMenu.rowRename(index))) {
                String rename = summary.id().equals(renaming)
                        ? "gui.actualgenerators.picker.rename.save" : "gui.actualgenerators.picker.rename";
                lines.add(Component.translatable(rename));
                lines.add(hint(rename + ".hint"));
                return lines;
            }
            if (over(mouseX, mouseY, NetworkPickerMenu.rowView(index))) {
                lines.add(Component.translatable("gui.actualgenerators.picker.view"));
                lines.add(hint("gui.actualgenerators.picker.view.hint"));
                return lines;
            }
            if (summary.id().equals(renaming) && over(mouseX, mouseY, NetworkPickerMenu.rowName(index, crossed))) {
                return lines;
            }
            if (over(mouseX, mouseY, NetworkPickerMenu.row(index, crossed))) {
                LinkNetworkManager.Access access = summary.access();
                // The row cuts a long name and shortens the counts; here both are whole.
                lines.add(Component.literal(summary.name()));
                lines.add(PickerWindowText.counts(summary.pads(), summary.injectors()).copy().withStyle(ChatFormatting.GRAY));
                lines.add(ownerLine(access));
                lines.add(sharedLine(access));
                if (summary.id().equals(menu.remembered())) {
                    lines.add(Component.translatable("gui.actualgenerators.picker.remembered"));
                    lines.add(hint("gui.actualgenerators.picker.remembered.hint"));
                } else {
                    lines.add(hint("gui.actualgenerators.picker.row.hint"));
                }
                return lines;
            }
        }
        if (menu.current() == null) {
            return lines;
        }
        boolean owns = menu.owns();
        LinkNetworkManager.Access access = currentAccess();
        for (int dye = 0; owns && dye < NetworkPickerMenu.COLOURS; dye++) {
            if (over(mouseX, mouseY, NetworkPickerMenu.colourCell(dye))) {
                lines.add(Component.translatable("gui.actualgenerators.picker.colour",
                        Component.translatable("color.minecraft." + DyeColor.byId(dye).getName())));
                lines.add(hint("gui.actualgenerators.picker.colour.hint"));
                return lines;
            }
        }
        if (over(mouseX, mouseY, NetworkPickerMenu.OWNER_LINE)) {
            lines.add(access.ownerName().isEmpty()
                    ? Component.translatable("gui.actualgenerators.picker.claim.tip")
                    : ownerLine(access));
            if (access.ownerName().isEmpty()) {
                lines.add(hint("gui.actualgenerators.picker.claim.hint"));
            }
            return lines;
        }
        if (over(mouseX, mouseY, NetworkPickerMenu.SHARED_BUTTON)) {
            if (!owns) {
                lines.add(sharedLine(access));
                return lines;
            }
            // Three choices say themselves how the button turns; with two a click is all there is.
            lines.addAll(Chrome.cycleTooltip(sharedLine(access), menu.sharings(), access.sharing(),
                    sharing -> Component.translatable(sharing.key())));
            if (menu.sharings().size() == 2) {
                lines.add(hint("gui.actualgenerators.picker.shared.hint"));
            }
            return lines;
        }
        if (owns && canInvite() && over(mouseX, mouseY, NetworkPickerMenu.INVITE_BUTTON)) {
            lines.add(Component.translatable("gui.actualgenerators.picker.invite.tip"));
            lines.add(hint("gui.actualgenerators.picker.invite.hint"));
            return lines;
        }
        List<LinkNetworkManager.Member> members = menu.members();
        for (int index = 0; owns && index < NetworkPickerMenu.MEMBER_ROWS && memberScroll + index < members.size(); index++) {
            String name = members.get(memberScroll + index).name();
            int remove = NetworkPickerMenu.BUTTON_MEMBER_BASE + memberScroll + index;
            int transfer = NetworkPickerMenu.BUTTON_TRANSFER_BASE + memberScroll + index;
            if (Chrome.isArmed(asked, remove) && over(mouseX, mouseY, NetworkPickerMenu.memberRemove(index))) {
                return Chrome.askedAgain(menu, remove);
            }
            if (Chrome.isArmed(asked, transfer) && over(mouseX, mouseY, NetworkPickerMenu.memberTransfer(index))) {
                return Chrome.askedAgain(menu, transfer);
            }
            if (over(mouseX, mouseY, NetworkPickerMenu.memberRemove(index))) {
                lines.add(Component.translatable("gui.actualgenerators.picker.member.remove", name));
                lines.add(hint("gui.actualgenerators.picker.member.remove.hint"));
                return lines;
            }
            if (over(mouseX, mouseY, NetworkPickerMenu.memberTransfer(index))) {
                lines.add(Component.translatable("gui.actualgenerators.picker.member.transfer", name));
                lines.add(hint("gui.actualgenerators.picker.member.transfer.hint"));
                return lines;
            }
        }
        return lines;
    }

    /** The colour a row shows: the one just picked for the current network, else the snapshot's. */
    private int colourOf(LinkNetworkManager.Summary summary) {
        return summary.id().equals(menu.current()) ? currentColour() : summary.colour();
    }

    private int currentColour() {
        if (pickedColour >= 0) {
            return pickedColour;
        }
        LinkNetworkManager.Summary current = currentSummary();
        return current == null ? 0 : current.colour();
    }

    private LinkNetworkManager.Access currentAccess() {
        LinkNetworkManager.Summary current = currentSummary();
        return current == null ? new LinkNetworkManager.Access("", Sharing.PRIVATE, false) : current.access();
    }

    private @Nullable LinkNetworkManager.Summary currentSummary() {
        for (LinkNetworkManager.Summary summary : menu.choices()) {
            if (summary.id().equals(menu.current())) {
                return summary;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 1 && menu.current() != null && menu.owns() && over(mouseX, mouseY, NetworkPickerMenu.SHARED_BUTTON)) {
            press(NetworkPickerMenu.BUTTON_SHARED_BACK);
            return true;
        }
        if (renameField != null && !renameField.isMouseOver(mouseX, mouseY) && !clickedTheTick(mouseX, mouseY) && takeNewName()) {
            // A click anywhere else takes the new name. That is all it does: the list is on its way again, and a
            // press of a row of the old one would be turned down.
            return true;
        }
        if (button == 0) {
            if (over(mouseX, mouseY, NetworkPickerMenu.CREATE_BUTTON)) {
                create();
                return true;
            }
            if (menu.canLeave() && over(mouseX, mouseY, NetworkPickerMenu.LEAVE_BUTTON)) {
                pressAsked(NetworkPickerMenu.BUTTON_LEAVE);
                return true;
            }
            for (int index = 0; index < NetworkPickerMenu.ROWS; index++) {
                if (at(index) < 0) {
                    continue;
                }
                LinkNetworkManager.Summary summary = menu.choices().get(at(index));
                boolean crossed = NetworkPickerMenu.canDelete(summary);
                if (crossed && over(mouseX, mouseY, NetworkPickerMenu.rowDelete(index))) {
                    press(NetworkPickerMenu.BUTTON_DELETE_BASE + at(index));
                    return true;
                }
                if (NetworkPickerMenu.canRename(summary) && over(mouseX, mouseY, NetworkPickerMenu.rowRename(index))) {
                    if (summary.id().equals(renaming)) {
                        takeNewName();
                    } else {
                        startRenaming(index, summary);
                    }
                    return true;
                }
                if (over(mouseX, mouseY, NetworkPickerMenu.rowView(index))) {
                    press(NetworkPickerMenu.BUTTON_VIEW_BASE + at(index));
                    return true;
                }
                if (!summary.id().equals(renaming) && over(mouseX, mouseY, NetworkPickerMenu.row(index, crossed))) {
                    press(NetworkPickerMenu.BUTTON_PICK_BASE + at(index));
                    return true;
                }
            }
            if (menu.current() != null) {
                if (currentAccess().ownerName().isEmpty() && over(mouseX, mouseY, NetworkPickerMenu.OWNER_LINE)) {
                    press(NetworkPickerMenu.BUTTON_CLAIM);
                    return true;
                }
                if (menu.owns() && clickedOwnerControl(mouseX, mouseY)) {
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** Whether a click is on the tick of the row that is being renamed. */
    private boolean clickedTheTick(double mouseX, double mouseY) {
        for (int index = 0; index < NetworkPickerMenu.ROWS; index++) {
            if (at(index) >= 0 && menu.choices().get(at(index)).id().equals(renaming)) {
                return over(mouseX, mouseY, NetworkPickerMenu.rowRename(index));
            }
        }
        return false;
    }

    private boolean clickedOwnerControl(double mouseX, double mouseY) {
        for (int dye = 0; dye < NetworkPickerMenu.COLOURS; dye++) {
            if (over(mouseX, mouseY, NetworkPickerMenu.colourCell(dye))) {
                pickedColour = NetworkPickerMenu.dyeColour(dye);
                press(NetworkPickerMenu.BUTTON_COLOUR_BASE + dye);
                return true;
            }
        }
        if (over(mouseX, mouseY, NetworkPickerMenu.SHARED_BUTTON)) {
            press(NetworkPickerMenu.BUTTON_SHARED);
            return true;
        }
        if (canInvite() && over(mouseX, mouseY, NetworkPickerMenu.INVITE_BUTTON)) {
            invite();
            return true;
        }
        List<LinkNetworkManager.Member> members = menu.members();
        for (int index = 0; index < NetworkPickerMenu.MEMBER_ROWS && memberScroll + index < members.size(); index++) {
            if (over(mouseX, mouseY, NetworkPickerMenu.memberRemove(index))) {
                pressAsked(NetworkPickerMenu.BUTTON_MEMBER_BASE + memberScroll + index);
                return true;
            }
            if (over(mouseX, mouseY, NetworkPickerMenu.memberTransfer(index))) {
                pressAsked(NetworkPickerMenu.BUTTON_TRANSFER_BASE + memberScroll + index);
                return true;
            }
        }
        return false;
    }

    /** The wheel scrolls whichever list is under it: the invited over their rows, the networks elsewhere. */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        MachineLayout.Box first = NetworkPickerMenu.memberRow(0);
        MachineLayout.Box last = NetworkPickerMenu.memberRow(NetworkPickerMenu.MEMBER_ROWS - 1);
        int step = (int) Math.signum(scrollY);
        if (menu.current() != null && mouseY >= top + first.y() && mouseY < top + last.y() + last.height()) {
            int most = Math.max(0, menu.members().size() - NetworkPickerMenu.MEMBER_ROWS);
            memberScroll = Mth.clamp(memberScroll - step, 0, most);
        } else if (renaming == null) {
            // The row a name is being typed on stays where it is.
            int most = Math.max(0, shown.size() - rows());
            scroll = Mth.clamp(scroll - step, 0, most);
        }
        return true;
    }

    @Override
    protected boolean closeInner() {
        if (renaming == null) {
            return false;
        }
        stopRenaming();
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            int remembered = menu.rememberedRow();
            if (renaming != null) {
                takeNewName();
            } else if (searchField != null && searchField.isFocused()) {
                int found = menu.enterJoins(searched);
                if (found >= 0) {
                    press(NetworkPickerMenu.BUTTON_PICK_BASE + found);
                }
            } else if (inviteField != null && inviteField.isFocused()) {
                invite();
            } else if (remembered >= 0 && nameField.getValue().equals(suggested)) {
                // The tool's last network, while the name box still holds what it was given: once a
                // name is typed, Enter makes that network, as it always did.
                press(NetworkPickerMenu.BUTTON_PICK_BASE + remembered);
            } else {
                create();
            }
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    private void create() {
        PacketDistributor.sendToServer(new CreateNetworkPayload(menu.containerId, nameField.getValue()));
    }

    private void invite() {
        if (inviteField != null && !inviteField.getValue().isBlank()) {
            PacketDistributor.sendToServer(new InviteMemberPayload(menu.containerId, inviteField.getValue().strip()));
        }
    }

    /** A press the menu asks about first. */
    private void pressAsked(int button) {
        if (minecraft != null && !Chrome.onlyAsks(minecraft, asked, menu, button)) {
            press(button);
        }
    }

    private void press(int button) {
        asked.forget();
        if (minecraft != null) {
            Chrome.press(minecraft, menu.containerId, menu.pressOf(button));
        }
    }
}
