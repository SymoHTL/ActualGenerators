package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.item.CarriedClock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Round;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.storage.StorageRing;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

/**
 * The window of a store: what lies in it, drawn as {@link #storeLines()} in {@link #storeChrome()}'s
 * boxes. It has none of a machine's bars and buttons, for a store does no work; before it stands
 * it has the preview row every controller has, and says what the size on the steppers would hold.
 *
 * <p>What it holds is a list, which no container data carries: a store that changed sends it to
 * whoever has the window open ({@link SentWhenChanged}).
 */
public abstract class StoreMenu<T extends StoreBlockEntity> extends MultiblockControllerMenu<T> implements AddOnTabs {
    /** Ticks a look at what goes round the walls of a picked size is good for. */
    private static final int ROUND_KEPT = 20;

    public static final int DATA_RING = MULTIBLOCK_DATA_SIZE;
    public static final int DATA_RINGS = MULTIBLOCK_DATA_SIZE + 1;
    public static final int DATA_WEAKEST = MULTIBLOCK_DATA_SIZE + 2;
    public static final int DATA_BAND = MULTIBLOCK_DATA_SIZE + 3;
    /** The kinds of add-ons it has, a bit each. */
    private static final int DATA_ADD_ONS = MULTIBLOCK_DATA_SIZE + 4;
    /** From here on are the values one store alone has. */
    public static final int STORE_DATA_SIZE = MULTIBLOCK_DATA_SIZE + 5;

    private final Player viewer;
    private final SentWhenChanged sent = new SentWhenChanged();
    private Round round = Round.NONE;
    private int roundFor;
    private long roundUntil;

    protected StoreMenu(MenuType<?> type, int containerId, Inventory playerInventory, T machine, ContainerData data) {
        super(type, containerId, playerInventory, machine, data);
        viewer = playerInventory.player;
    }

    // ------------------------------------------------------------------ what it does not have

    @Override
    public final boolean hasEnergyBar() {
        return false;
    }

    // ------------------------------------------------------------------ before it stands

    /** What a cube of this size would hold with that ring: the second of the three lines before anything stands. */
    protected abstract Component wouldHold(int size, @Nullable StorageRing ring);

    private Component wouldHold() {
        Block laid = round().block();
        return wouldHold(previewSize(Extent.WIDTH), laid == null ? null : StorageRing.of(laid.defaultBlockState()));
    }

    /** What Build would lay round the walls of the picked size, by a look no older than a second. */
    protected final Round round() {
        long now = viewer.level().getGameTime();
        int size = previewSize(Extent.WIDTH);
        if (size != roundFor || now >= roundUntil || now < roundUntil - ROUND_KEPT) {
            round = machine.round(viewer, size, size, size);
            roundFor = size;
            roundUntil = now + ROUND_KEPT;
        }
        return round;
    }

    /** What a store of the picked size would hold stands on the Rebuild button as well. */
    @Override
    public List<Component> rebuildHints() {
        List<Component> hints = new ArrayList<>(super.rebuildHints());
        if (rebuildWanted()) {
            hints.add(wouldHold());
        }
        return hints;
    }

    /** Blocks inside a cube this long. */
    protected static int inside(int size) {
        int inner = Math.max(0, size - 2);
        return inner * inner * inner;
    }

    @Override
    public final List<Component> unformedLines() {
        return List.of(super.unformedLines().getFirst(), wouldHold(),
                Component.translatable("gui.actualgenerators.store.hatches"));
    }

    @Override
    public final List<Component> readoutLines() {
        return formed() ? List.of() : unformedLines();
    }

    // ------------------------------------------------------------------ once it does

    /** How often more all of it holds because it stands together: whole up to a million, then with a letter. */
    protected static String factor(double together) {
        return together < 1_000_000 ? Numbers.multiplier(Math.round(together * 100) / 100.0) : Numbers.scaled(Math.round(together));
    }

    // ------------------------------------------------------------------ the ring

    /** The grade that counts, or null for a band with a gap or none. */
    public final @Nullable StorageRing ring() {
        return StorageRing.numbered(data.get(DATA_RING));
    }

    /** Whether any place of its band has a ring on it, closed or not. */
    protected final boolean hasRings() {
        return data.get(DATA_RINGS) > 0;
    }

    /** How often more it holds for its size alone. */
    protected abstract double sizeFactor();

    /** The same as a whole line, in every length there is of it; what it says where the size adds nothing comes here too. */
    protected abstract List<Component> sizeForms();

    /** What the size is counted in, for a line that has its factor and the ring after it. */
    protected abstract Component sizeWord();

    /** Where the line about size and ring stands. */
    public abstract MachineLayout.Box togetherBox();

    private boolean isMixed() {
        return ring() != null && data.get(DATA_WEAKEST) < data.get(DATA_RINGS);
    }

    /** One line about what makes the store hold more than its parts: the longest of its forms that fits. */
    protected final PadWindowText.Line togetherLine(PadWindowText.Tone tone) {
        Component ring = StorageRing.inWords(ring(), data.get(DATA_RINGS), data.get(DATA_WEAKEST), data.get(DATA_BAND));
        if (ring == null) {
            return PadWindowText.line(togetherBox(), tone, sizeForms().toArray(Component[]::new));
        }
        String size = factor(sizeFactor());
        List<Component> forms = new ArrayList<>();
        forms.add(both(sizeFactor() > 1 ? Component.translatable("gui.actualgenerators.store.ring", sizeWord(), size) : sizeWord(), ring));
        if (sizeFactor() > 1) {
            forms.add(both(Component.translatable("gui.actualgenerators.store.size", size), ring));
            forms.add(both(Component.literal("\u00d7" + size), ring));
        }
        forms.add(ring);
        return PadWindowText.line(togetherBox(), ring() == null || isMixed() ? PadWindowText.Tone.WARN : PadWindowText.Tone.TEXT,
                forms.toArray(Component[]::new));
    }

    private static Component both(Component one, Component other) {
        return Component.translatable("gui.actualgenerators.store.both", one, other);
    }

    /** All of it, for whoever points at the line. */
    public List<Component> togetherTooltip() {
        List<Component> lines = new ArrayList<>();
        lines.add(sizeForms().getFirst());
        StorageRing ring = ring();
        String rings = Numbers.grouped(data.get(DATA_RINGS));
        if (ring != null) {
            lines.add(ring.withFactor(ModBlocks.STORAGE_RINGS.get(ring).get().getName()));
            if (isMixed()) {
                lines.add(Component.translatable("gui.actualgenerators.store.band.mixed", Numbers.grouped(data.get(DATA_WEAKEST)), rings, ring.metal())
                        .withStyle(ChatFormatting.GOLD));
            }
        } else if (data.get(DATA_RINGS) > 0) {
            lines.add(Component.translatable("gui.actualgenerators.store.band.gap.why", rings, Numbers.grouped(data.get(DATA_BAND)))
                    .withStyle(ChatFormatting.GOLD));
        } else {
            lines.add(Component.translatable("gui.actualgenerators.store.band.none").withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    /** "So much of so much", and in place of a number nobody can count to what it is. */
    protected static Component outOf(String key, String held, String capacity, boolean beyondCounting) {
        return beyondCounting ? Component.translatable(key + ".too_much", held, StorageRing.tooMuch()) : Component.translatable(key, held, capacity);
    }

    /** What every store tells its window, and after it what one alone does. */
    protected abstract static class StoreData<S extends StoreBlockEntity> extends MultiblockData<S> {
        protected StoreData(S machine, int size) {
            super(machine, size);
        }

        @Override
        protected final int own(int index) {
            return switch (index) {
                case DATA_RING -> machine.isFormed() ? StorageRing.numberOf(machine.ring()) : 0;
                case DATA_RINGS -> machine.rings();
                case DATA_WEAKEST -> machine.weakestRings();
                case DATA_BAND -> StoreBlockEntity.bandLength(machine.standingSize(Extent.WIDTH));
                case DATA_ADD_ONS -> machine.isFormed() ? AddOnTabs.bitsOf(machine) : 0;
                default -> store(index);
            };
        }

        /** Values of this store alone, at indices from {@code STORE_DATA_SIZE} up. */
        protected abstract int store(int index);
    }

    /** Every line of a standing store's window. */
    public abstract List<PadWindowText.Line> storeLines();

    /** Every box of a standing store's window that is not one of its lines. */
    public abstract List<MachineLayout.Box> storeChrome();

    @Override
    public final List<MachineLayout.Box> extraChrome() {
        if (!formed()) {
            return super.extraChrome();
        }
        List<MachineLayout.Box> chrome = new ArrayList<>(super.extraChrome());
        chrome.addAll(storeChrome());
        chrome.add(statisticsTab());
        addOns().forEach(kind -> chrome.add(addOnTab(kind)));
        for (PadWindowText.Line line : storeLines()) {
            chrome.add(line.box());
        }
        return chrome;
    }

    /** A store that does not stand has no doors: nothing goes through it. */
    @Override
    public final boolean hasStatistics() {
        return formed();
    }

    /** Under the Build tab. */
    @Override
    public final MachineLayout.Box statisticsTab() {
        return MachineLayout.STATISTICS_TAB_UNDER_TWO;
    }

    // ------------------------------------------------------------------ its add-ons

    @Override
    public final int addOnBits() {
        return data.get(DATA_ADD_ONS);
    }

    /** Under the statistics. */
    @Override
    public final MachineLayout.Box firstAddOnTab() {
        return statisticsTab().down(TAB_PITCH);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        return AddOnTabs.press(player, machine, id, (server, opens) -> Windows.openFrom(server, Windows.of(machine), opens))
                || super.clickMenuButton(player, id);
    }

    // ------------------------------------------------------------------ the list

    /** A number that is another one after every change of the list. */
    protected int changes() {
        return 0;
    }

    /** Sends the list, or what changed in it, to the one who has the window open. */
    protected void send(ServerPlayer player) {
    }

    /** The list goes with the next look, or with the next tick's where one went in this: a click shows what it did. */
    protected final void sendSoon() {
        sent.soon();
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (viewer instanceof ServerPlayer player && formed() && sent.isDue(CarriedClock.now(player), changes())) {
            send(player);
        }
    }
}
