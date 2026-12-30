package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.item.TierUpgradeItem;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.network.ClientTag;
import dev.symo.actualgenerators.network.FromClient;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.IntUnaryOperator;

/**
 * Everything a pad is set to, as one piece of NBT: its label and network, what its channels carry,
 * every link's switches and numbers, the contents of every filter in its slots and the upgrades
 * in its three. What the config card carries and what Export puts on the clipboard are all this,
 * and what a label replicates is this without the upgrades ({@link #labelOf}, {@link
 * #applyAsLabel}), so the three can never disagree about what "the settings" are. The tier a label
 * stands for is kept beside its settings and moved by itself ({@link LinkNetworkManager#publishTier}).
 *
 * <p>Applying one writes the settings straight in and moves the items it needs, filters and
 * upgrades, out of the player's inventory: a filter slot that is empty gets a blank filter from the
 * player with the contents written onto it, an upgrade slot gets the upgrade. Items never come from
 * nowhere: with no player, or a player who has none, the slot stays as it is and is counted, and
 * the count is shown to whoever asked. Items a slot no longer needs go back to the player.
 *
 * <p>The text form is SNBT, not JSON: a JSON round trip turns byte arrays into lists and a UUID
 * into four numbers, and nothing would read back.
 */
public record PadSnapshot(CompoundTag tag) {
    public static final Codec<PadSnapshot> CODEC = CompoundTag.CODEC.xmap(PadSnapshot::new, PadSnapshot::tag);
    public static final StreamCodec<ByteBuf, PadSnapshot> STREAM_CODEC =
            ByteBufCodecs.COMPOUND_TAG.map(PadSnapshot::new, PadSnapshot::tag);

    /** What the action bar says when settings went on nowhere because they are not the player's ({@link Applied#locked}). */
    public static final String LOCKED_MESSAGE = "gui.actualgenerators.link.settings_locked";

    /** What it says when a pad's filters hold more than a Config Card or the clipboard can carry. */
    public static final String TOO_BIG_MESSAGE = "gui.actualgenerators.link.too_big";

    /** The longest text Export hands out and Import sends back, and the longest either end reads. */
    public static final int LONGEST_TEXT = 1 << 18;

    private static final String KEY_LABEL = "Label";
    private static final String KEY_NETWORK = "Network";
    private static final String KEY_KINDS = "KindMasks";
    private static final String KEY_LINKS = "Channels";
    private static final String KEY_FILTERS = "Filters";
    private static final String KEY_UPGRADES = "Upgrades";
    private static final String KEY_SLOT = "Slot";
    private static final String KEY_FILTER = "Filter";
    private static final String KEY_ITEM = "Item";

    /**
     * What applying one did: how many pads, and how many of them could not be given a filter or an
     * upgrade; {@code locked} when the settings came off a network the player may not use and went
     * on nowhere ({@link #mayBeUsedBy}).
     */
    public record Applied(int pads, int missingFilters, int missingUpgrades, boolean locked) {
        public static final Applied NONE = new Applied(0, 0, 0, false);
        public static final Applied LOCKED = new Applied(0, 0, 0, true);

        public Applied plus(Applied other) {
            return new Applied(pads + other.pads, missingFilters + other.missingFilters,
                    missingUpgrades + other.missingUpgrades, locked || other.locked);
        }

        public boolean lacksAnything() {
            return missingFilters > 0 || missingUpgrades > 0;
        }
    }

    /** The pad as it is now, upgrades included: what a config card and the clipboard carry. */
    public static PadSnapshot of(PadFace face) {
        return of(face, true, true);
    }

    /**
     * The pad's settings as a label keeps them: everything but the upgrades, so no change of a
     * setting ever moves one. The label's tier is moved by a hand on a tier alone ({@link
     * LinkNetworkManager#publishTier}).
     */
    public static PadSnapshot labelOf(PadFace face) {
        return of(face, true, false);
    }

    /**
     * Whether a pad has these settings, {@link #labelOf} it being the same. Its Filters are compared as they are and not written down
     * for it: that is the dear part, and a paste brings hundreds of pads to one label.
     *
     * @param read this snapshot's {@link #parts}, null for a pad in no world
     */
    boolean isOn(PadFace face, @Nullable Parts read) {
        if (read == null) {
            return tag.equals(labelOf(face).tag);
        }
        CompoundTag has = of(face, false, false).tag;
        if (!tag.getAllKeys().equals(has.getAllKeys())) {
            return false;
        }
        for (String key : has.getAllKeys()) {
            if (!key.equals(KEY_FILTERS) && !has.get(key).equals(tag.get(key))) {
                return false;
            }
        }
        Map<Integer, FilterContents> filters = new HashMap<>();
        for (int slot = 0; slot < face.filterHandler().getSlots(); slot++) {
            ItemStack stack = face.filterHandler().getStackInSlot(slot);
            if (stack.getItem() instanceof FilterItem && !FilterItem.contents(stack).isBlank()) {
                filters.put(slot, FilterItem.contents(stack));
            }
        }
        return filters.equals(read.filters());
    }

    /**
     * A label's settings as a pad publishes them that still LACKED some of the label's filters
     * when it was changed by hand ({@code lacked}, {@link #lackedBy} of the label as it
     * {@code stood}). Such a pad never takes a filter off the label: a slot it still holds no
     * Filter in keeps the label's, and a blank Filter put into one becomes the label's. A set
     * Filter put there is the player's choice and goes out like any other.
     */
    static PadSnapshot labelOf(PadFace face, PadSnapshot stood, long lacked) {
        Level level = face.level();
        if (level == null || lacked == 0) {
            return labelOf(face);
        }
        HolderLookup.Provider registries = level.registryAccess();
        ItemStackHandler filterSlots = face.filterHandler();
        List<CompoundTag> kept = new ArrayList<>();
        for (Tag entry : stood.tag.getList(KEY_FILTERS, Tag.TAG_COMPOUND)) {
            CompoundTag filterTag = (CompoundTag) entry;
            int slot = filterTag.getInt(KEY_SLOT);
            if (slot < 0 || slot >= filterSlots.getSlots() || slot >= Long.SIZE || (lacked & 1L << slot) == 0) {
                continue;
            }
            ItemStack have = filterSlots.getStackInSlot(slot);
            if (!(have.getItem() instanceof FilterItem)) {
                kept.add(filterTag.copy());
            } else if (!FilterItem.isConfigured(have)) {
                FilterContents.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), filterTag.get(KEY_FILTER))
                        .resultOrPartial()
                        .ifPresent(contents -> FilterItem.setContents(have, contents));
            }
        }
        PadSnapshot snapshot = labelOf(face);
        if (!kept.isEmpty()) {
            // In slot order, as a pad that has them all writes them: the label of a pad that
            // lacks nothing is then the same tag as the label, and is not written onto it again.
            for (Tag entry : snapshot.tag.getList(KEY_FILTERS, Tag.TAG_COMPOUND)) {
                kept.add((CompoundTag) entry);
            }
            kept.sort(Comparator.comparingInt(filterTag -> filterTag.getInt(KEY_SLOT)));
            ListTag filters = new ListTag();
            filters.addAll(kept);
            snapshot.tag.put(KEY_FILTERS, filters);
        }
        return snapshot;
    }

    /**
     * Which of these settings' filters a pad still lacks: a bit for every filter slot they have
     * a filter for and the pad holds no Filter in. Nought for a pad that has them all.
     */
    long lackedBy(PadFace face) {
        long lacked = 0;
        ItemStackHandler filterSlots = face.filterHandler();
        for (Tag entry : tag.getList(KEY_FILTERS, Tag.TAG_COMPOUND)) {
            int slot = ((CompoundTag) entry).getInt(KEY_SLOT);
            if (slot >= 0 && slot < filterSlots.getSlots() && slot < Long.SIZE
                    && !(filterSlots.getStackInSlot(slot).getItem() instanceof FilterItem)) {
                lacked |= 1L << slot;
            }
        }
        return lacked;
    }

    /**
     * A label's settings out of a save, as a pad wearing it writes them today: a number an older version did not have
     * at the value it stands for, no card that says nothing. Else no pad would ever be set as its label says, and each would
     * be set up anew whenever its chunk is loaded. Of a save with a switch for each kind, the cards that stood still are off.
     *
     * @param kinds what the network's channels carried in that save, a bit a kind
     */
    static CompoundTag labelRead(CompoundTag settings, IntUnaryOperator kinds) {
        boolean switched = ChannelSettings.switches(settings, KEY_KINDS) != null;
        ListTag links = new ListTag();
        for (Tag entry : settings.getList(KEY_LINKS, Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) entry;
            TransferKind kind = PadChannel.kindOf(saved);
            if (kind == null) {
                continue;
            }
            PadChannel link = new PadChannel(null, PadChannel.indexOf(saved), kind);
            link.load(saved);
            if (switched && (kinds.applyAsInt(PadChannel.indexOf(saved)) & ChannelSettings.bit(kind)) == 0) {
                link.switchOff();
            }
            if (!link.isBlank()) {
                links.add(link.save());
            }
        }
        CompoundTag read = settings.copy();
        // A label had its pads' upgrades once.
        read.remove(KEY_UPGRADES);
        read.put(KEY_LINKS, links);
        read.putByteArray(KEY_KINDS, ChannelSettings.noSwitches());
        return read;
    }

    private static PadSnapshot of(PadFace face, boolean withFilters, boolean withUpgrades) {
        CompoundTag tag = new CompoundTag();
        tag.putString(KEY_LABEL, face.label());
        if (face.networkId() != null) {
            tag.putString(KEY_NETWORK, face.networkId().toString());
        }
        tag.putByteArray(KEY_KINDS, ChannelSettings.noSwitches());
        ListTag links = new ListTag();
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            for (TransferKind kind : TransferKind.all()) {
                PadChannel link = face.link(channel, kind);
                if (!link.isBlank()) {
                    links.add(link.save());
                }
            }
        }
        tag.put(KEY_LINKS, links);

        Level level = face.level();
        HolderLookup.Provider registries = level == null ? null : level.registryAccess();
        ListTag filters = new ListTag();
        ItemStackHandler filterSlots = face.filterHandler();
        for (int slot = 0; slot < filterSlots.getSlots(); slot++) {
            ItemStack stack = filterSlots.getStackInSlot(slot);
            if (!withFilters || !(stack.getItem() instanceof FilterItem) || registries == null) {
                continue;
            }
            FilterContents contents = FilterItem.contents(stack);
            if (contents.isBlank()) {
                continue;
            }
            int at = slot;
            FilterContents.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), contents)
                    .result()
                    .ifPresent(encoded -> {
                        CompoundTag entry = new CompoundTag();
                        entry.putInt(KEY_SLOT, at);
                        entry.put(KEY_FILTER, encoded);
                        filters.add(entry);
                    });
        }
        tag.put(KEY_FILTERS, filters);
        if (!withUpgrades) {
            return new PadSnapshot(tag);
        }
        ListTag upgrades = new ListTag();
        ItemStackHandler upgradeSlots = face.upgradeHandler();
        for (int slot = 0; slot < upgradeSlots.getSlots(); slot++) {
            ItemStack stack = upgradeSlots.getStackInSlot(slot);
            // A retired slot's leftovers (range upgrades from before reach was the network's) are
            // not a setting: a pad set up from this one hands its own back and asks for none.
            if (stack.isEmpty() || registries == null || !upgradeSlots.isItemValid(slot, stack)) {
                continue;
            }
            CompoundTag entry = new CompoundTag();
            entry.putInt(KEY_SLOT, slot);
            entry.put(KEY_ITEM, OversizedStacks.write(stack, registries));
            upgrades.add(entry);
        }
        tag.put(KEY_UPGRADES, upgrades);
        return new PadSnapshot(tag);
    }

    /** A card goes to everybody who sees it, so it holds no more than a client can read. */
    public boolean fitsOnACard() {
        return ClientTag.fits(tag);
    }

    /** The clipboard form. */
    public String toText() {
        return tag.toString();
    }

    /** What the clipboard held, if it was one of these; nothing for anything else, quietly. */
    public static Optional<PadSnapshot> parse(@Nullable String text) {
        if (text == null || text.isBlank() || text.length() > LONGEST_TEXT) {
            return Optional.empty();
        }
        try {
            CompoundTag tag = FromClient.read(text.strip());
            return tag.contains(KEY_LINKS, Tag.TAG_LIST) && FromClient.isShallow(tag)
                    ? Optional.of(new PadSnapshot(tag)) : Optional.empty();
        } catch (CommandSyntaxException e) {
            return Optional.empty();
        }
    }

    /**
     * The same settings with only what a pad has, every filter entry through the gate an entry sent by itself goes
     * through ({@link FilterContents.Entry#asSentByAClient}): a pasted text is as much a client's as that.
     */
    public PadSnapshot asSentByAClient(HolderLookup.Provider registries) {
        CompoundTag kept = new CompoundTag();
        for (String key : List.of(KEY_LABEL, KEY_NETWORK, KEY_KINDS, KEY_LINKS, KEY_UPGRADES)) {
            Tag value = tag.get(key);
            if (value != null) {
                kept.put(key, value.copy());
            }
        }
        RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
        ListTag filters = new ListTag();
        ListTag sent = tag.getList(KEY_FILTERS, Tag.TAG_COMPOUND);
        // No pad has more Filters, and reading one is the dear part of a text.
        for (Tag entry : sent.subList(0, Math.min(sent.size(), PadFace.FILTER_SLOTS))) {
            CompoundTag filterTag = (CompoundTag) entry;
            FilterContents.CODEC.parse(ops, filterTag.get(KEY_FILTER)).resultOrPartial()
                    .map(contents -> contents.asSentByAClient(registries))
                    .flatMap(contents -> FilterContents.CODEC.encodeStart(ops, contents).result())
                    .ifPresent(contents -> {
                        CompoundTag written = new CompoundTag();
                        written.putInt(KEY_SLOT, filterTag.getInt(KEY_SLOT));
                        written.put(KEY_FILTER, contents);
                        filters.add(written);
                    });
        }
        kept.put(KEY_FILTERS, filters);
        return new PadSnapshot(kept);
    }

    public String label() {
        return tag.getString(KEY_LABEL);
    }

    /** The tier upgrade these settings name, or none. */
    public MachineTier tier(HolderLookup.Provider registries) {
        return TierUpgradeItem.tierOf(upgrades(registries).getOrDefault(PadFace.SLOT_TIER, ItemStack.EMPTY));
    }

    public Optional<UUID> network() {
        if (!tag.contains(KEY_NETWORK, Tag.TAG_STRING)) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(tag.getString(KEY_NETWORK)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /**
     * Whether these settings are the player's to put on a pad: they name no network, one that is
     * gone, or one the player may use. Settings off anyone else's network go on nowhere, network
     * or not, so nobody copies the settings of a network they have no access to;
     * {@link #applyTo} asks it of every player it applies for.
     */
    public boolean mayBeUsedBy(Player player, LinkNetworkManager manager) {
        return network().filter(id -> manager.exists(id) && !manager.canAccess(id, player)).isEmpty();
    }

    /** How many links are switched on or set to anything. */
    public int linkCount() {
        return tag.getList(KEY_LINKS, Tag.TAG_COMPOUND).size();
    }

    /**
     * Writes these settings onto a pad.
     *
     * @param source      whose inventory filters and upgrades come from and go back to, and who
     *                    must be allowed the settings ({@link #mayBeUsedBy}, else nothing changes
     *                    and {@link Applied#LOCKED} comes back); null for nobody, in which case
     *                    items stay where they are and are counted
     * @param withNetwork whether the pad also joins the network the settings came from, when the
     *                    source may use it
     */
    public Applied applyTo(PadFace face, @Nullable Player source, boolean withNetwork) {
        return applyTo(face, source, withNetwork, null);
    }

    /** @param read this snapshot's {@link #parts}, where it goes onto many pads: reading them is the dear part; null to read them here */
    public Applied applyTo(PadFace face, @Nullable Player source, boolean withNetwork, @Nullable Parts read) {
        return apply(face, source == null ? null : PadSupply.of(source), withNetwork, true, read);
    }

    /** The same, paid from more than what the player carries: a run over many machines ({@link PadRun}). */
    Applied applyTo(PadFace face, PadSupply supply, boolean withNetwork, Parts read) {
        return apply(face, supply, withNetwork, true, read);
    }

    /**
     * Writes a label's settings onto a pad wearing it: links and filters as {@link #applyTo} does,
     * and never an upgrade, whatever this snapshot says of them ({@link LinkNetworkManager#publishTier}
     * moves those); the pad stays on its network.
     */
    public Applied applyAsLabel(PadFace face, @Nullable Player source) {
        return applyAsLabel(face, source, null);
    }

    /** @param read this snapshot's {@link #parts}, where it goes onto many pads; null to read them here */
    Applied applyAsLabel(PadFace face, @Nullable Player source, @Nullable Parts read) {
        return apply(face, source == null ? null : PadSupply.of(source), false, false, read);
    }

    /**
     * @param pasted whether this is a paste (a Config Card, the clipboard) and not a label
     *               handing its settings to a pad wearing it: a paste carries the upgrades, and
     *               the label it brings is the network's news ({@link LinkNetworkManager#pasted})
     */
    private Applied apply(PadFace face, @Nullable PadSupply supply, boolean withNetwork, boolean pasted, @Nullable Parts read) {
        Level level = face.level();
        if (level == null) {
            return Applied.NONE;
        }
        Player source = supply == null ? null : supply.player();
        if (source != null && level instanceof ServerLevel serverLevel
                && !mayBeUsedBy(source, LinkNetworkManager.get(serverLevel.getServer()))) {
            return Applied.LOCKED;
        }
        HolderLookup.Provider registries = level.registryAccess();

        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            for (TransferKind kind : TransferKind.all()) {
                face.link(channel, kind).reset();
            }
        }
        for (Tag entry : tag.getList(KEY_LINKS, Tag.TAG_COMPOUND)) {
            CompoundTag linkTag = (CompoundTag) entry;
            TransferKind kind = PadChannel.kindOf(linkTag);
            if (kind != null) {
                face.link(PadChannel.indexOf(linkTag), kind).load(linkTag);
            }
        }
        byte[] switches = ChannelSettings.switches(tag, KEY_KINDS);
        if (switches != null) {
            // A Config Card or a text of before 2026-12-28: what stood still on its pad begins to move on none.
            face.switchOffBeyond(channel -> switches[channel]);
        }

        Parts parts = read == null ? parts(registries) : read;
        int missingFilters = applyFilters(face, supply, parts.filters());
        int missingUpgrades = pasted ? applyUpgrades(face, supply, parts.upgrades()) : 0;
        if (pasted && level instanceof ServerLevel serverLevel) {
            LinkNetworkManager manager = LinkNetworkManager.get(serverLevel.getServer());
            UUID wanted = withNetwork ? network().filter(manager::exists).orElse(null) : null;
            boolean joins = wanted != null && !wanted.equals(face.networkId());
            if (joins) {
                // It arrives bare and takes its label where it then stands, with what the paste
                // says of it. A source that may not use the network was turned away at the top.
                face.setLabel("");
                manager.join(face, wanted, source);
            }
            face.setLabel(label());
            manager.pasted(face, this, joins && wanted.equals(face.networkId()), source);
        } else {
            face.setLabel(label());
        }
        face.changed();
        return new Applied(1, missingFilters, missingUpgrades, false);
    }

    /** Every filter slot ends up holding what the snapshot says: written onto the filter there, or onto a blank one from the player. */
    private static int applyFilters(PadFace face, @Nullable PadSupply supply, Map<Integer, FilterContents> wanted) {
        ItemStackHandler filters = face.filterHandler();
        int missing = 0;
        for (int slot = 0; slot < filters.getSlots(); slot++) {
            ItemStack have = filters.getStackInSlot(slot);
            FilterContents want = wanted.getOrDefault(slot, FilterContents.EMPTY);
            if (have.getItem() instanceof FilterItem) {
                if (!FilterItem.contents(have).equals(want)) {
                    FilterItem.setContents(have, want);
                }
            } else if (!want.isBlank()) {
                ItemStack blank = supply == null ? ItemStack.EMPTY : supply.takeBlankFilter();
                if (blank.isEmpty()) {
                    missing++;
                } else {
                    FilterItem.setContents(blank, want);
                    filters.setStackInSlot(slot, blank);
                }
            }
        }
        return missing;
    }

    /**
     * Every upgrade slot ends up holding what the snapshot says, from and back to the player's inventory. One the player has
     * nothing for keeps what is in it and is counted, as a pad does whose label asks for a tier nobody has.
     */
    private static int applyUpgrades(PadFace face, @Nullable PadSupply supply, Map<Integer, ItemStack> wanted) {
        ItemStackHandler upgrades = face.upgradeHandler();
        int missing = 0;
        for (int slot = 0; slot < upgrades.getSlots(); slot++) {
            ItemStack have = upgrades.getStackInSlot(slot);
            ItemStack want = wanted.getOrDefault(slot, ItemStack.EMPTY);
            if (ItemStack.isSameItemSameComponents(have, want) && have.getCount() == want.getCount()) {
                continue;
            }
            if (supply == null) {
                if (!want.isEmpty()) {
                    missing++;
                }
                continue;
            }
            if (want.isEmpty()) {
                supply.giveBack(upgrades.extractItem(slot, have.getCount(), false));
                continue;
            }
            boolean another = !have.isEmpty() && !ItemStack.isSameItemSameComponents(have, want);
            int need = want.getCount() - (another ? 0 : have.getCount());
            if (need < 0) {
                supply.giveBack(upgrades.extractItem(slot, -need, false));
                continue;
            }
            ItemStack pulled = supply.take(want, need);
            if (pulled.getCount() < need) {
                missing++;
            }
            if (!pulled.isEmpty()) {
                ItemStack old = another ? upgrades.extractItem(slot, have.getCount(), false) : ItemStack.EMPTY;
                supply.giveBack(upgrades.insertItem(slot, pulled, false));
                supply.giveBack(old);
            }
        }
        return missing;
    }

    // ------------------------------------------------------------------ what it takes

    /** The filters and upgrades these settings name, by slot. */
    public record Parts(Map<Integer, FilterContents> filters, Map<Integer, ItemStack> upgrades) {
        /** What one new pad set up like this takes: the pad, a blank Filter for each set one, the upgrades; one entry a thing. */
        List<ItemStack> ofANewPad() {
            List<ItemStack> takes = new ArrayList<>();
            add(takes, new ItemStack(ModItems.LOGIC_PAD.get()), 1);
            add(takes, new ItemStack(ModItems.FILTER.get()), filters.size());
            upgrades.forEach((slot, stack) -> add(takes, stack, stack.getCount()));
            return takes;
        }

        /** What a pad that stands already would have to be given for them. */
        List<ItemStack> lackedBy(PadFace face) {
            List<ItemStack> takes = new ArrayList<>();
            int blank = 0;
            for (int slot : filters.keySet()) {
                if (slot >= 0 && slot < face.filterHandler().getSlots()
                        && !(face.filterHandler().getStackInSlot(slot).getItem() instanceof FilterItem)) {
                    blank++;
                }
            }
            add(takes, new ItemStack(ModItems.FILTER.get()), blank);
            upgrades.forEach((slot, want) -> {
                if (slot >= 0 && slot < face.upgradeHandler().getSlots()) {
                    ItemStack have = face.upgradeHandler().getStackInSlot(slot);
                    add(takes, want, want.getCount() - (ItemStack.isSameItemSameComponents(have, want) ? have.getCount() : 0));
                }
            });
            return takes;
        }

        /** What came out of a pad as it went in: a Filter set as these settings set it is a blank one again. */
        ItemStack asPaid(ItemStack stack) {
            if (stack.getItem() instanceof FilterItem && filters.containsValue(FilterItem.contents(stack))) {
                ItemStack blank = stack.copy();
                blank.remove(ModDataComponents.FILTER.get());
                return blank;
            }
            return stack;
        }

        static void add(List<ItemStack> takes, ItemStack sample, int count) {
            if (count <= 0) {
                return;
            }
            for (ItemStack each : takes) {
                if (ItemStack.isSameItemSameComponents(each, sample)) {
                    each.grow(count);
                    return;
                }
            }
            takes.add(sample.copyWithCount(count));
        }
    }

    public Parts parts(HolderLookup.Provider registries) {
        Map<Integer, FilterContents> filters = new HashMap<>();
        for (Tag entry : tag.getList(KEY_FILTERS, Tag.TAG_COMPOUND)) {
            CompoundTag filterTag = (CompoundTag) entry;
            FilterContents.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), filterTag.get(KEY_FILTER))
                    .resultOrPartial()
                    .filter(contents -> !contents.isBlank())
                    .ifPresent(contents -> filters.put(filterTag.getInt(KEY_SLOT), contents));
        }
        return new Parts(filters, upgrades(registries));
    }

    private Map<Integer, ItemStack> upgrades(HolderLookup.Provider registries) {
        Map<Integer, ItemStack> upgrades = new HashMap<>();
        for (Tag entry : tag.getList(KEY_UPGRADES, Tag.TAG_COMPOUND)) {
            CompoundTag upgradeTag = (CompoundTag) entry;
            ItemStack stack = OversizedStacks.read(upgradeTag.getCompound(KEY_ITEM), registries);
            if (!stack.isEmpty()) {
                upgrades.put(upgradeTag.getInt(KEY_SLOT), stack);
            }
        }
        return upgrades;
    }

    /**
     * Into the player's inventory, or at their feet when it is full. No slot packet of its own:
     * the player's open window sends what changed on its next broadcast, and a player with no
     * connection (a gametest's) would otherwise throw.
     */
    public static void giveBack(Player player, ItemStack stack) {
        // A stack at a time: what a pad was paid with is counted in one, and one over 99 on the floor is not saved.
        while (!stack.isEmpty()) {
            player.getInventory().placeItemBackInInventory(stack.split(stack.getMaxStackSize()), false);
        }
    }
}
