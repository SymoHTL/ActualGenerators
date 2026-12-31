package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.Sharing;
import dev.symo.actualgenerators.menu.Accents;
import dev.symo.actualgenerators.menu.Icons;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.NetworkPickerMenu;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.PickerWindowText;
import dev.symo.actualgenerators.menu.SecondPress;
import dev.symo.actualgenerators.menu.Turn;
import dev.symo.actualgenerators.menu.WindowAnswer;
import dev.symo.actualgenerators.menu.WindowColours;
import dev.symo.actualgenerators.network.CreateNetworkPayload;
import dev.symo.actualgenerators.network.InviteMemberPayload;
import dev.symo.actualgenerators.network.RenameNetworkPayload;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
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
    private static final ItemStack PAD = new ItemStack(ModItems.LOGIC_PAD.get());
    private static final ItemStack INJECTOR = new ItemStack(ModItems.ENERGY_INJECTOR.get());

    private EditBox nameField;
    /** What the name box was given to start with. The suggestion moves on with the list while the window is open. */
    private String suggested = "";
    /** Only the owner gets one. */
    private @Nullable EditBox inviteField;
    /** The name last sent: its answer can take a while, and the next one is typed meanwhile. */
    private String invited = "";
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
    /** The colour last clicked, shown at once until the next snapshot. */
    private int pickedColour = -1;
    /** Leaving, a cross and a crown ask before they do it. */
    private static final int NONE = -1;
    private final SecondPress asked = new SecondPress();
    /** The last snapshot the widgets were made for. */
    private int seenVersion;
    /** What stands in the window besides the boxes to type in, written again only when it has changed. */
    private final List<PadWindowText.Line> words = new ArrayList<>();
    private boolean stale = true;
    private WindowAnswer wordedAnswer = WindowAnswer.NONE;
    private boolean wordedInviting;
    private boolean wordedLeaving;

    public NetworkPickerScreen(NetworkPickerMenu menu, Inventory playerInventory, Component title) {
        super(menu, title, NetworkPickerMenu.WIDTH, NetworkPickerMenu.HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        nameField = field(NetworkPickerMenu.NAME_FIELD, LinkNetworkManager.MAX_NAME_LENGTH,
                Component.translatable("gui.actualgenerators.picker.name"), null);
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
    protected void repositionElements() {
        TypedText.keep(this, super::repositionElements);
    }

    /** The search box comes and goes with the need for it, and the list is what it leaves. */
    private void matchSearchField() {
        if (menu.searches() && searchField == null) {
            searchField = field(NetworkPickerMenu.SEARCH_FIELD, LinkNetworkManager.MAX_NAME_LENGTH,
                    Component.translatable("gui.actualgenerators.picker.search"), PickerWindowText.search().fit(font::width));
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
        stale = true;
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
        renameField = field(NetworkPickerMenu.rowName(row, summary), LinkNetworkManager.MAX_NAME_LENGTH,
                Component.translatable("gui.actualgenerators.picker.rename.name"), null);
        renameField.setValue(summary.name());
        renamedFrom = summary.name();
        stale = true;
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
        stale = true;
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
            // The box says what goes in it: the Invite button beside it is there once a name is.
            inviteField = field(NetworkPickerMenu.INVITE_FIELD, InviteMemberPayload.MAX_NAME_LENGTH,
                    Component.translatable("gui.actualgenerators.picker.invite.name"), PickerWindowText.inviteName().fit(font::width));
            addRenderableWidget(inviteField);
        }
    }

    private EditBox field(MachineLayout.Box box, int maxLength, Component label, @Nullable Component hint) {
        EditBox field = new TextBox(font, left + box.x() + 3, top + box.y() + 3, box.width() - 6, box.height() - 6, label, hint);
        field.setMaxLength(maxLength);
        return field;
    }

    /** A fresh snapshot: the invite box empties of the name that was sent, its list starts at the top, a new owner gets the box. */
    private void catchUp() {
        if (menu.version() != seenVersion) {
            seenVersion = menu.version();
            stale = true;
            // The list knows the colour by now, and it may stand at another network.
            pickedColour = -1;
            // The row that was asked about may be another one's now.
            asked.forget();
            memberScroll = 0;
            if (inviteField != null && inviteField.getValue().strip().equals(invited)) {
                inviteField.setValue("");
            }
            addInviteFieldIfOwner();
            stopRenaming();
            matchSearchField();
        }
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected MachineLayout.Box firstPlace() {
        return MachineLayout.WIDE_HEADER_PICTURE;
    }

    /** The window goes under the widgets, so it is part of the background: the grounds in one draw, then the block's picture, then the words. */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        catchUp();
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        word();
        Paint.together(graphics, () -> {
            Chrome.window(graphics, left, top, NetworkPickerMenu.WIDTH, NetworkPickerMenu.HEIGHT, MachineLayout.WIDE_HEADER_HEIGHT, Accents.PADS);
            if (WayBack.leads(menu)) {
                WayBack.draw(graphics, left, top, firstPlace(), mouseX, mouseY);
            }
            groundNetworks(graphics, mouseX, mouseY);
            Chrome.glass(graphics, left, top, NetworkPickerMenu.CURRENT_GLASS, WindowColours.EDGE);
            if (menu.current() != null) {
                groundCurrent(graphics, mouseX, mouseY);
            }
        });
        if (!WayBack.leads(menu)) {
            graphics.renderItem(menu.isInjector() ? INJECTOR : PAD, left + firstPlace().x(), top + firstPlace().y());
        }
        Paint.together(graphics, () -> words.forEach(line -> Chrome.drawLine(graphics, font, left, top, line)));
    }

    /** A button in its colour, or red once it has asked. */
    private void asking(GuiGraphics graphics, MachineLayout.Box box, int button, Icons.Icon picture, int mouseX, int mouseY) {
        Chrome.iconButton(graphics, left, top, box, Chrome.isArmed(asked, button) ? WindowColours.ARMED : WindowColours.KEY, picture, mouseX, mouseY);
    }

    private void key(GuiGraphics graphics, MachineLayout.Box box, int fill, int mouseX, int mouseY) {
        Chrome.box(graphics, left, top, box, WindowColours.Look.plain(fill), mouseX, mouseY);
    }

    // ------------------------------------------------------------------ the words

    private void word() {
        if (!stale && wordedAnswer == menu.answer() && wordedInviting == canInvite() && wordedLeaving == menu.canLeave()) {
            return;
        }
        stale = false;
        wordedAnswer = menu.answer();
        wordedInviting = canInvite();
        wordedLeaving = menu.canLeave();
        words.clear();
        words.add(menu.answer() == WindowAnswer.NONE ? PickerWindowText.title(title) : menu.answer().line(NetworkPickerMenu.TITLE));
        words.add(PickerWindowText.button(NetworkPickerMenu.CREATE_BUTTON, "gui.actualgenerators.picker.create"));
        if (menu.choices().isEmpty()) {
            words.addAll(PickerWindowText.empty());
        } else if (searchField != null && shown.isEmpty()) {
            words.add(PickerWindowText.nothingFound());
        }
        for (int row = 0; row < NetworkPickerMenu.ROWS; row++) {
            if (at(row) < 0) {
                continue;
            }
            LinkNetworkManager.Summary summary = menu.choices().get(at(row));
            // The name's place is the box it is typed in, while it is.
            if (!summary.id().equals(renaming)) {
                words.addAll(PickerWindowText.row(row, summary, font::width).lines());
            }
        }
        LinkNetworkManager.Summary current = currentSummary();
        if (current == null) {
            words.addAll(PickerWindowText.unlinked(!menu.choices().isEmpty()));
        } else {
            wordCurrent(current);
        }
    }

    private void wordCurrent(LinkNetworkManager.Summary current) {
        boolean owns = menu.owns();
        LinkNetworkManager.Access access = current.access();
        words.add(PickerWindowText.current(current.name()));
        words.add(access.ownerName().isEmpty() ? PickerWindowText.button(NetworkPickerMenu.OWNER_LINE, "gui.actualgenerators.picker.claim")
                : PickerWindowText.owner(access.ownerName()));
        // Who else may use it is still a fact a guest reads: the word, and no button round it.
        words.add(owns ? PickerWindowText.button(NetworkPickerMenu.SHARED_BUTTON, access.sharing().key()) : PickerWindowText.shared(access.sharing()));
        words.add(canInvite() ? PickerWindowText.button(NetworkPickerMenu.INVITE_BUTTON, "gui.actualgenerators.picker.invite")
                : PickerWindowText.members(owns, !menu.members().isEmpty()));
        for (int index = 0; index < memberRows(); index++) {
            words.add(PickerWindowText.member(index, owns, menu.members().get(memberScroll + index).name()));
        }
        if (menu.canLeave()) {
            words.add(PickerWindowText.button(NetworkPickerMenu.LEAVE_BUTTON, "gui.actualgenerators.picker.leave"));
        }
    }

    // ------------------------------------------------------------------ the grounds

    private void groundNetworks(GuiGraphics graphics, int mouseX, int mouseY) {
        Chrome.glass(graphics, left, top, NetworkPickerMenu.LIST_GLASS, Accents.PADS);
        Chrome.glass(graphics, left, top, NetworkPickerMenu.NEW_GLASS, WindowColours.EDGE);
        Chrome.typingGround(graphics, left, top, NetworkPickerMenu.NAME_FIELD);
        key(graphics, NetworkPickerMenu.CREATE_BUTTON, WindowColours.KEY, mouseX, mouseY);
        if (searchField != null) {
            Chrome.typingGround(graphics, left, top, NetworkPickerMenu.SEARCH_FIELD);
        }
        for (int index = 0; index < NetworkPickerMenu.ROWS; index++) {
            if (at(index) >= 0) {
                groundNetwork(graphics, index, menu.choices().get(at(index)), mouseX, mouseY);
            }
        }
        mouse.scrollbar(graphics, left, top, NetworkPickerMenu.LIST_BAR, scroll, shown.size(), rows(), this::scrollTo);
    }

    /** The network the block is on is lit; the tool's last one is framed white, and is never that one. */
    private void groundNetwork(GuiGraphics graphics, int index, LinkNetworkManager.Summary summary, int mouseX, int mouseY) {
        boolean renamed = summary.id().equals(renaming);
        MachineLayout.Box row = NetworkPickerMenu.row(index);
        boolean elsewhere = renamed || overKey(index, summary, mouseX, mouseY);
        Chrome.box(graphics, left, top, row, WindowColours.Look.picked(summary.id().equals(menu.current())), elsewhere ? -1 : mouseX, elsewhere ? -1 : mouseY);
        if (summary.id().equals(menu.remembered())) {
            Paint.ring(graphics, left + row.x(), top + row.y(), row.width(), row.height(), WindowColours.PICKED_EDGE);
        }
        MachineLayout.Box colour = NetworkPickerMenu.rowColour(index);
        Paint.fill(graphics, left + colour.x(), top + colour.y(), colour.width(), colour.height(), Chrome.networkColour(colourOf(summary)));
        if (renamed) {
            Chrome.typingGround(graphics, left, top, NetworkPickerMenu.rowName(index, summary));
        }
        if (NetworkPickerMenu.canDelete(summary)) {
            Chrome.iconButton(graphics, left, top, NetworkPickerMenu.rowDelete(index), WindowColours.KEY, Icons.CROSS, mouseX, mouseY);
        }
        if (NetworkPickerMenu.canRename(summary)) {
            // A pencil, and a tick while the name is typed.
            Chrome.iconButton(graphics, left, top, NetworkPickerMenu.rowRename(index), renamed ? WindowColours.ON : WindowColours.KEY,
                    renamed ? Icons.CHECK : Icons.PENCIL, mouseX, mouseY);
        }
        Chrome.iconButton(graphics, left, top, NetworkPickerMenu.rowView(index), WindowColours.KEY, Icons.EYE, mouseX, mouseY);
    }

    private boolean overKey(int index, LinkNetworkManager.Summary summary, double mouseX, double mouseY) {
        return over(mouseX, mouseY, NetworkPickerMenu.rowView(index))
                || NetworkPickerMenu.canRename(summary) && over(mouseX, mouseY, NetworkPickerMenu.rowRename(index))
                || NetworkPickerMenu.canDelete(summary) && over(mouseX, mouseY, NetworkPickerMenu.rowDelete(index));
    }

    /**
     * The network the block is on. The palette, the switch and the invite box are the owner's: nobody else is shown
     * a control that a click does nothing on.
     */
    private void groundCurrent(GuiGraphics graphics, int mouseX, int mouseY) {
        boolean owns = menu.owns();
        LinkNetworkManager.Access access = currentAccess();
        int painted = currentColour();
        MachineLayout.Box name = NetworkPickerMenu.CURRENT;
        Chrome.swatch(graphics, left + name.x(), top + name.y(), 8, 8, Chrome.networkColour(painted));
        if (access.ownerName().isEmpty()) {
            key(graphics, NetworkPickerMenu.OWNER_LINE,
                    Chrome.isArmed(asked, NetworkPickerMenu.BUTTON_CLAIM) ? WindowColours.ARMED : WindowColours.ACCENT, mouseX, mouseY);
        }
        if (owns) {
            groundColours(graphics, painted, mouseX, mouseY);
            key(graphics, NetworkPickerMenu.SHARED_BUTTON, armedSharing() != NONE ? WindowColours.ARMED : switch (access.sharing()) {
                case PRIVATE -> WindowColours.OFF;
                case TEAM -> WindowColours.ACCENT;
                case PUBLIC -> WindowColours.ON;
            }, mouseX, mouseY);
            Chrome.typingGround(graphics, left, top, NetworkPickerMenu.INVITE_FIELD);
            if (canInvite()) {
                key(graphics, NetworkPickerMenu.INVITE_BUTTON, WindowColours.ACCENT, mouseX, mouseY);
            }
        }
        for (int index = 0; index < memberRows(); index++) {
            Chrome.box(graphics, left, top, NetworkPickerMenu.memberRow(index, owns), WindowColours.EDGE, WindowColours.ROW, -1, -1);
            if (owns) {
                asking(graphics, NetworkPickerMenu.memberTransfer(index), NetworkPickerMenu.BUTTON_TRANSFER_BASE + memberScroll + index, Icons.CROWN, mouseX, mouseY);
                asking(graphics, NetworkPickerMenu.memberRemove(index), NetworkPickerMenu.BUTTON_MEMBER_BASE + memberScroll + index, Icons.CROSS, mouseX, mouseY);
            }
        }
        mouse.scrollbar(graphics, left, top, NetworkPickerMenu.memberBar(owns), memberScroll, menu.members().size(), NetworkPickerMenu.memberRows(owns),
                to -> {
                    memberScroll = to;
                    stale = true;
                });
        if (menu.canLeave()) {
            key(graphics, NetworkPickerMenu.LEAVE_BUTTON, Chrome.isArmed(asked, NetworkPickerMenu.BUTTON_LEAVE) ? WindowColours.ARMED : WindowColours.KEY,
                    mouseX, mouseY);
        }
    }

    /** The sixteen dyes, the network's own framed. */
    private void groundColours(GuiGraphics graphics, int painted, int mouseX, int mouseY) {
        for (int dye = 0; dye < NetworkPickerMenu.COLOURS; dye++) {
            int rgb = NetworkPickerMenu.dyeColour(dye);
            MachineLayout.Box cell = NetworkPickerMenu.colourCell(dye);
            Paint.fill(graphics, left + cell.x() + 1, top + cell.y() + 1, cell.width() - 2, cell.height() - 2, Chrome.networkColour(rgb));
            if (rgb == painted || over(mouseX, mouseY, cell)) {
                Paint.ring(graphics, left + cell.x(), top + cell.y(), cell.width(), cell.height(), rgb == painted ? WindowColours.PICKED_EDGE : WindowColours.EDGE_HOVERED);
            }
        }
    }

    /** How many of the invited are in sight. */
    private int memberRows() {
        return Math.min(NetworkPickerMenu.memberRows(menu.owns()), menu.members().size() - memberScroll);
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
            if (NetworkPickerMenu.canDelete(summary) && over(mouseX, mouseY, NetworkPickerMenu.rowDelete(index))) {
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
            if (summary.id().equals(renaming) && over(mouseX, mouseY, NetworkPickerMenu.rowName(index, summary))) {
                return lines;
            }
            if (over(mouseX, mouseY, NetworkPickerMenu.row(index))) {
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
                Component whyNoBin = PickerWindowText.whyNoBin(summary);
                if (whyNoBin != null) {
                    lines.add(whyNoBin.copy().withStyle(ChatFormatting.GRAY));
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
            if (access.ownerName().isEmpty() && Chrome.isArmed(asked, NetworkPickerMenu.BUTTON_CLAIM)) {
                return Chrome.askedAgain(menu, NetworkPickerMenu.BUTTON_CLAIM);
            }
            lines.add(access.ownerName().isEmpty()
                    ? Component.translatable("gui.actualgenerators.picker.claim.tip")
                    : ownerLine(access));
            if (access.ownerName().isEmpty()) {
                lines.add(hint("gui.actualgenerators.picker.claim.hint"));
            }
            return lines;
        }
        if (!owns && over(mouseX, mouseY, NetworkPickerMenu.SHARED_LINE)) {
            lines.add(sharedLine(access));
            return lines;
        }
        if (owns && over(mouseX, mouseY, NetworkPickerMenu.SHARED_BUTTON)) {
            if (armedSharing() != NONE) {
                return Chrome.askedAgain(menu, armedSharing());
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
        for (int index = 0; index < memberRows(); index++) {
            String name = members.get(memberScroll + index).name();
            if (over(mouseX, mouseY, NetworkPickerMenu.memberRow(index, owns))) {
                // The row cuts a long name.
                lines.add(Component.literal(name));
                return lines;
            }
            if (!owns) {
                continue;
            }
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
                lines.add(hint(menu.removing("gui.actualgenerators.picker.member.remove.hint")));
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
                if (NetworkPickerMenu.canDelete(summary) && over(mouseX, mouseY, NetworkPickerMenu.rowDelete(index))) {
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
                if (!summary.id().equals(renaming) && over(mouseX, mouseY, NetworkPickerMenu.row(index))) {
                    press(NetworkPickerMenu.BUTTON_PICK_BASE + at(index));
                    return true;
                }
            }
            if (menu.current() != null) {
                if (currentAccess().ownerName().isEmpty() && over(mouseX, mouseY, NetworkPickerMenu.OWNER_LINE)) {
                    pressAsked(NetworkPickerMenu.BUTTON_CLAIM);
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
        if (canInvite() && over(mouseX, mouseY, NetworkPickerMenu.INVITE_BUTTON)) {
            invite();
            return true;
        }
        for (int index = 0; index < memberRows(); index++) {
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

    /** The wheel scrolls whichever list is under it: the invited over the network's own side, the networks elsewhere. */
    @Override
    protected boolean scrolled(double mouseX, double mouseY, double by) {
        int step = (int) Math.signum(by);
        stale = true;
        if (menu.current() != null && over(mouseX, mouseY, NetworkPickerMenu.CURRENT_GLASS)) {
            int most = Math.max(0, menu.members().size() - NetworkPickerMenu.memberRows(menu.owns()));
            memberScroll = Mth.clamp(memberScroll - step, 0, most);
        } else {
            scrollTo(Mth.clamp(scroll - step, 0, Math.max(0, shown.size() - rows())));
        }
        return true;
    }

    /** The row a name is being typed on stays where it is. */
    private void scrollTo(int first) {
        if (renaming == null) {
            scroll = first;
            stale = true;
        }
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
            invited = inviteField.getValue().strip();
            PacketDistributor.sendToServer(new InviteMemberPayload(menu.containerId, invited));
        }
    }

    /** A press the menu asks about first. */
    private void pressAsked(int button) {
        if (minecraft != null && !Chrome.onlyAsks(minecraft, asked, menu, button)) {
            press(button);
        }
    }

    /** As a click does, it takes a new name first, and that is all it does then. */
    @Override
    public void pressTurn(int id) {
        if (!takeNewName()) {
            pressAsked(id);
        }
    }

    /** Which click on the button beside the owner has asked, or {@link #NONE}. */
    private int armedSharing() {
        for (Turn turn : menu.turns()) {
            if (Chrome.isArmed(asked, turn.on())) {
                return turn.on();
            }
            if (Chrome.isArmed(asked, turn.back())) {
                return turn.back();
            }
        }
        return NONE;
    }

    private void press(int button) {
        asked.forget();
        if (minecraft != null) {
            Chrome.press(minecraft, menu.containerId, menu.pressOf(button));
        }
    }
}
