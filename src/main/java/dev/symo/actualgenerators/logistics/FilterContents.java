package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.network.FromClient;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.function.Predicate;

/**
 * What a Filter item holds: one list of entries, each saying what it stands for, which way it
 * counts, and whether it lets its match through or stops it.
 *
 * <p>An entry pictures an item, a fluid or a chemical ({@link Chemicals}), one of them; the click
 * that set it decided which, a left click the bucket, a right click the water. It stands for that thing exactly, or for
 * everything with one of its tags, from its mod or by a name ({@link Kind}), and it may ask for more
 * at once and say how much of its match stays ({@link FilterTerms}). What it counts for is its own three
 * switches, one for each {@link PadAction}: what the pad receives, what it sends, and what is pushed into it. A pad reads only the entries of the kind its
 * channel carries, so a bucket entry does nothing on a fluid channel and a water entry nothing on an item
 * channel; an entry that pictures nothing, a mod or a name, is about whatever the channel carries.
 *
 * <p>Whitelist or blacklist is the entry's own: a whitelist entry lets its match through, a
 * blacklist entry stops it, and a blacklist entry wins over a whitelist one that matches the same
 * thing. An action with no whitelist entry of a kind passes everything of that kind that no
 * blacklist entry stops, so a fresh filter is not a wall. What all of them together say about one thing is
 * a {@link FilterRule}, worked out once for a kind of thing and kept ({@link FilterLookup}).
 *
 * <p>An exact entry may insist on its data components (the thing that used to be NBT): then a
 * stack has to carry every component the entry was set with, and may carry more. Off by default,
 * since most of the time a diamond pickaxe is a diamond pickaxe whatever it is called.
 */
public final class FilterContents {
    /** Six lists of forty-five: a wall of drawers in one filter. */
    public static final int MAX_ENTRIES = 270;
    /**
     * The most a Filter may weigh, as {@link Tag#sizeInBytes} counts: everybody who sees the item is sent all of it, and a
     * chest of them is one message. Every entry there may be fits as long as it is an item as it was made.
     */
    public static final int MOST_BYTES = 1 << 19;
    /**
     * The shape written now. A saved filter without it is from the two-grid days and is read by
     * position; one at 2 had its whitelist-or-blacklist mode per direction rather than per entry.
     */
    private static final int VERSION = 3;
    /** The two-grid layout's receiving list ran this many slots before the sending list began. */
    private static final int LEGACY_LIST_SIZE = 16;

    public static final FilterContents EMPTY = new FilterContents(List.of());

    public static final Codec<FilterContents> CODEC = Codec.withAlternative(
            RecordCodecBuilder.create(instance -> instance.group(
                    Entry.CODEC.listOf().optionalFieldOf("entries", List.of()).forGetter(FilterContents::entries),
                    // The per-direction modes of version 2. Read, never written.
                    Codec.BOOL.optionalFieldOf("receive_blacklist", false).forGetter(contents -> false),
                    Codec.BOOL.optionalFieldOf("send_blacklist", false).forGetter(contents -> false),
                    Codec.INT.optionalFieldOf("version", 0).forGetter(contents -> VERSION)
            ).apply(instance, FilterContents::load)),
            // Older still: a bare list of entries, from before the lists had a direction. Vanilla
            // drops an item whose component will not parse, so those still have to read.
            Entry.CODEC.listOf().xmap(list -> load(list, false, false, 0), FilterContents::entries));

    public static final StreamCodec<RegistryFriendlyByteBuf, FilterContents> STREAM_CODEC =
            Entry.STREAM_CODEC.apply(ByteBufCodecs.list()).map(FilterContents::new, FilterContents::entries);

    private final List<Entry> entries;
    /** What the entries say, for each of the three things a pad does, kept for as long as the names and the tags stay the same. */
    private final AtomicReferenceArray<FilterLookup> lookups = new AtomicReferenceArray<>(PadAction.values().length);

    public FilterContents(List<Entry> entries) {
        this.entries = List.copyOf(entries);
    }

    public List<Entry> entries() {
        return entries;
    }

    /** Whether a Filter with these entries is light enough to keep: every client near it is sent all of it. */
    public boolean fits(HolderLookup.Provider registries) {
        return CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), this).result()
                .filter(tag -> tag.sizeInBytes() <= MOST_BYTES).isPresent();
    }

    /**
     * The same list with nothing in it that goes deeper than a client may send ({@link FromClient#isShallow}): such a sample stands
     * there without its data. A Filter is a sample as well, with all it holds, and two of them taking each other in out of a chest went
     * five levels deeper each time. The game reads a save no deeper than 512, and what was past it took the chunk, the player or every
     * network of the server with it. Gate {@code FilterTests.aFilterTakesNoSampleTooDeepForASave}.
     */
    public FilterContents keptShallow(HolderLookup.Provider registries) {
        RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
        return new FilterContents(entries.stream().map(entry -> Entry.CODEC.encodeStart(ops, entry).result()
                .filter(tag -> !FromClient.isShallow(tag)).isPresent() ? entry.withoutData() : entry).toList());
    }

    /** A whole list a client sent: every entry through {@link Entry#asSentByAClient}, what comes to nothing left out. */
    public FilterContents asSentByAClient(HolderLookup.Provider registries) {
        FilterContents sound = new FilterContents(entries.stream().map(entry -> entry.asSentByAClient(registries))
                .filter(entry -> !entry.isEmpty()).toList());
        return sound.fits(registries) ? sound : new FilterContents(List.of());
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof FilterContents contents && entries.equals(contents.entries);
    }

    @Override
    public int hashCode() {
        return entries.hashCode();
    }

    private FilterLookup lookup(PadAction action) {
        FilterLookup lookup = lookups.get(action.ordinal());
        if (lookup == null || lookup.isStale()) {
            lookup = new FilterLookup(entries, action);
            lookups.set(action.ordinal(), lookup);
        }
        return lookup;
    }

    /**
     * What was saved, made current. The two-grid shape kept empty slots and told the lists apart by
     * position (the first sixteen received, the rest sent); the list shape keeps neither. Version 2
     * had one mode per direction: an entry on a blacklisted direction becomes a blacklist entry,
     * and one on both directions with the two modes disagreeing is split into two entries.
     */
    private static FilterContents load(List<Entry> list, boolean receiveBlacklist, boolean sendBlacklist, int version) {
        List<Entry> kept = new ArrayList<>();
        for (int slot = 0; slot < list.size() && kept.size() < MAX_ENTRIES; slot++) {
            Entry entry = list.get(slot);
            if (entry.isEmpty()) {
                continue;
            }
            if (version < 2) {
                entry = entry.withDirections(slot < LEGACY_LIST_SIZE, slot >= LEGACY_LIST_SIZE, slot >= LEGACY_LIST_SIZE);
            }
            if (version < VERSION) {
                if (entry.receive() && entry.send() && receiveBlacklist != sendBlacklist) {
                    kept.add(entry.withDirections(true, false, false).withBlacklist(receiveBlacklist));
                    if (kept.size() < MAX_ENTRIES) {
                        kept.add(entry.withDirections(false, true, true).withBlacklist(sendBlacklist));
                    }
                    continue;
                }
                entry = entry.withBlacklist(entry.receive() ? receiveBlacklist : entry.send() && sendBlacklist);
            }
            kept.add(entry);
        }
        return new FilterContents(kept);
    }

    /** What an entry stands for. Everything but {@link #EXACT} treats the item or fluid as a picture. */
    public enum Kind implements StringRepresentable {
        /** The pictured item or fluid, its data too when the entry insists. */
        EXACT("exact"),
        /** Everything with the tag in the entry's key. */
        TAG("tag"),
        /** Everything from the mod whose namespace is in the entry's key. */
        MOD("mod"),
        /** Any item with damage on it. Items only. Older saves. */
        DAMAGED("damaged"),
        /** Any enchanted item, books included. Items only. Older saves. */
        ENCHANTED("enchanted"),
        /** Everything whose name or id fits the entry's {@link FilterTerms#name}. */
        NAME("name");

        private static final Kind[] VALUES = values();
        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);
        public static final StreamCodec<ByteBuf, Kind> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(
                ordinal -> VALUES[Math.clamp(ordinal, 0, VALUES.length - 1)], Kind::ordinal);

        private final String name;

        Kind(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        /** Whether the entry stands for more than the thing pictured. */
        public boolean isGroup() {
            return this != EXACT;
        }
    }

    /**
     * One line of a filter: a picture (an item or a fluid), what it stands for, whether its
     * components count (exact entries only), which of a pad's three actions it counts for, whether it lets its match
     * through or stops it, and its further terms.
     *
     * <p>A thing the game does not know is kept as it was saved ({@link LostPicture}): the entry stays an entry about an item
     * or a fluid, and one for exactly that thing lets nothing through.
     *
     * <p>The key is the tag for a tag entry, and for a mod entry the namespace with an empty path;
     * one typed field for both, so a tag check is an interned {@link TagKey} lookup and no parse.
     */
    public record Entry(ItemStack item, FluidStack fluid, Optional<ResourceLocation> chemical, Optional<LostPicture> lost, Kind kind,
                        Optional<ResourceLocation> key,
                        boolean matchComponents, boolean receive, boolean send, boolean push, boolean blacklist, FilterTerms terms) {
        /** An item's or a fluid's entry: no chemical in it. */
        public Entry(ItemStack item, FluidStack fluid, Kind kind, Optional<ResourceLocation> key,
                     boolean matchComponents, boolean receive, boolean send, boolean push, boolean blacklist) {
            this(item, fluid, Optional.empty(), Optional.empty(), kind, key, matchComponents, receive, send, push, blacklist, FilterTerms.NONE);
        }

        public static final Entry EMPTY = new Entry(ItemStack.EMPTY, FluidStack.EMPTY, Kind.EXACT, Optional.empty(),
                false, true, true, true, false);

        private static final Either<ItemStack, CompoundTag> NO_ITEM = Either.left(ItemStack.EMPTY);
        private static final Either<FluidStack, CompoundTag> NO_FLUID = Either.left(FluidStack.EMPTY);

        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                // As it was saved where the game does not know it any more.
                Codec.either(ItemStack.OPTIONAL_CODEC, LostPicture.SAVED).optionalFieldOf("item", NO_ITEM).forGetter(Entry::savedItem),
                Codec.either(FluidStack.OPTIONAL_CODEC, LostPicture.SAVED).optionalFieldOf("fluid", NO_FLUID).forGetter(Entry::savedFluid),
                // By its id and never looked up: a filter keeps the entry in a game without the mod.
                ResourceLocation.CODEC.optionalFieldOf("chemical").forGetter(Entry::chemical),
                Kind.CODEC.optionalFieldOf("kind", Kind.EXACT).forGetter(Entry::kind),
                ResourceLocation.CODEC.optionalFieldOf("key").forGetter(Entry::key),
                Codec.BOOL.optionalFieldOf("match_components", false).forGetter(Entry::matchComponents),
                Codec.BOOL.optionalFieldOf("receive", true).forGetter(Entry::receive),
                Codec.BOOL.optionalFieldOf("send", true).forGetter(Entry::send),
                // Until 2026-12-25 a push asked the sending list: an entry saved before then goes on doing so.
                Codec.BOOL.optionalFieldOf("push").forGetter(entry -> Optional.of(entry.push())),
                Codec.BOOL.optionalFieldOf("blacklist", false).forGetter(Entry::blacklist),
                // The two-grid days wrote a tag or a mod as its own field. Read, never written.
                ResourceLocation.CODEC.optionalFieldOf("tag").forGetter(entry -> Optional.<ResourceLocation>empty()),
                Codec.STRING.optionalFieldOf("mod").forGetter(entry -> Optional.<String>empty()),
                FilterTerms.CODEC.optionalFieldOf("terms", FilterTerms.NONE).forGetter(Entry::terms)
        ).apply(instance, Entry::load));

        private static final StreamCodec<ByteBuf, Optional<ResourceLocation>> KEY_STREAM_CODEC =
                ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC);

        private static final StreamCodec<ByteBuf, Optional<LostPicture>> LOST_STREAM_CODEC =
                ByteBufCodecs.optional(LostPicture.STREAM_CODEC);

        // Twelve fields: more than vanilla's composite takes, so written out.
        public static final StreamCodec<RegistryFriendlyByteBuf, Entry> STREAM_CODEC = StreamCodec.of(
                (buffer, entry) -> {
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, entry.item);
                    FluidStack.OPTIONAL_STREAM_CODEC.encode(buffer, entry.fluid);
                    KEY_STREAM_CODEC.encode(buffer, entry.chemical);
                    LOST_STREAM_CODEC.encode(buffer, entry.lost);
                    Kind.STREAM_CODEC.encode(buffer, entry.kind);
                    KEY_STREAM_CODEC.encode(buffer, entry.key);
                    buffer.writeBoolean(entry.matchComponents);
                    buffer.writeBoolean(entry.receive);
                    buffer.writeBoolean(entry.send);
                    buffer.writeBoolean(entry.push);
                    buffer.writeBoolean(entry.blacklist);
                    FilterTerms.STREAM_CODEC.encode(buffer, entry.terms);
                },
                buffer -> new Entry(
                        ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer),
                        FluidStack.OPTIONAL_STREAM_CODEC.decode(buffer),
                        KEY_STREAM_CODEC.decode(buffer),
                        LOST_STREAM_CODEC.decode(buffer),
                        Kind.STREAM_CODEC.decode(buffer),
                        KEY_STREAM_CODEC.decode(buffer),
                        buffer.readBoolean(),
                        buffer.readBoolean(),
                        buffer.readBoolean(),
                        buffer.readBoolean(),
                        buffer.readBoolean(),
                        FilterTerms.STREAM_CODEC.decode(buffer)));

        private Either<ItemStack, CompoundTag> savedItem() {
            return lost.isPresent() && !lost.get().fluid() ? Either.right(lost.get().saved()) : item.isEmpty() ? NO_ITEM : Either.left(item);
        }

        private Either<FluidStack, CompoundTag> savedFluid() {
            return lost.isPresent() && lost.get().fluid() ? Either.right(lost.get().saved()) : fluid.isEmpty() ? NO_FLUID : Either.left(fluid);
        }

        private static Entry load(Either<ItemStack, CompoundTag> savedItem, Either<FluidStack, CompoundTag> savedFluid,
                                  Optional<ResourceLocation> chemical, Kind kind,
                                  Optional<ResourceLocation> key,
                                  boolean matchComponents, boolean receive, boolean send, Optional<Boolean> push, boolean blacklist,
                                  Optional<ResourceLocation> legacyTag, Optional<String> legacyMod, FilterTerms terms) {
            ItemStack item = savedItem.left().orElse(ItemStack.EMPTY);
            FluidStack fluid = savedFluid.left().orElse(FluidStack.EMPTY);
            Optional<LostPicture> lost = savedItem.right().map(saved -> new LostPicture(false, saved))
                    .or(() -> savedFluid.right().map(saved -> new LostPicture(true, saved)));
            if (lost.isPresent()) {
                // Where only the data is what nobody can read, and the entry never asked for it, the thing itself does.
                LostPicture picture = lost.get();
                boolean found = picture.isNothing() || picture.isKnown() && (!matchComponents || kind.isGroup());
                item = found ? picture.item() : ItemStack.EMPTY;
                fluid = found ? picture.liquid() : FluidStack.EMPTY;
                lost = found ? Optional.empty() : lost;
            }
            Entry entry = new Entry(item, fluid, chemical, lost, kind, key, matchComponents, receive, send, push.orElse(send), blacklist, terms);
            if (legacyTag.isPresent()) {
                return entry.withTag(legacyTag.get());
            }
            if (legacyMod.isPresent()) {
                return entry.withMod(legacyMod.get());
            }
            return entry;
        }

        /**
         * An entry as a client sent it, made into one the server keeps: one of the item, a
         * bucket of the fluid, and {@link #EMPTY} for anything the save could not write (a count
         * past 99, a component value its codec refuses). A thing the server does not keep whole ({@link
         * FromClient}) stands on the list without its data, and one the game does not know stands there by its id:
         * left out, it would open the Filter it was to close. An honest window sends {@link #ofItem}'s
         * one; a modified client sent 100, which went into a pad and threw every time its chunk was
         * sent to a player, and the server stopped. Every entry that comes over the wire passes
         * here before anything keeps it. Gate {@code FilterTests.anEntryAClientSendsIsOneTheSaveCanWrite}.
         */
        public Entry asSentByAClient(HolderLookup.Provider registries) {
            Entry entry = new Entry(item.isEmpty() ? ItemStack.EMPTY : item.copyWithCount(1),
                    fluid.isEmpty() ? FluidStack.EMPTY : fluid.copyWithAmount(1000),
                    chemical, lost.filter(picture -> picture.id() != null), kind, key, matchComponents, receive, send, push, blacklist, terms);
            RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
            Optional<Tag> saved = CODEC.encodeStart(ops, entry).result();
            if (saved.isEmpty()) {
                return EMPTY;
            }
            Entry sound = FromClient.isSound(saved.get()) ? entry : entry.withoutData();
            // What the sender's game does not know this one may: read as a save of it would be.
            return sound.lost.isEmpty() ? sound : CODEC.encodeStart(ops, sound).flatMap(tag -> CODEC.parse(ops, tag)).result().orElse(EMPTY);
        }

        /** The same entry for the plain thing, whatever was written on the one it was made from. */
        private Entry withoutData() {
            return new Entry(item.isEmpty() ? ItemStack.EMPTY : new ItemStack(item.getItem()),
                    fluid.isEmpty() ? FluidStack.EMPTY : new FluidStack(fluid.getFluid(), 1000), chemical,
                    lost.map(LostPicture::withoutData), kind, key, false,
                    receive, send, push, blacklist, terms);
        }

        /** An item entry, counting for everything, letting exactly the item through. */
        public static Entry ofItem(ItemStack stack) {
            return stack.isEmpty() ? EMPTY : new Entry(stack.copyWithCount(1), FluidStack.EMPTY, Kind.EXACT, Optional.empty(),
                    false, true, true, true, false);
        }

        public static Entry ofFluid(FluidStack fluid) {
            return fluid.isEmpty() ? EMPTY : new Entry(ItemStack.EMPTY, fluid.copyWithAmount(1000), Kind.EXACT, Optional.empty(),
                    false, true, true, true, false);
        }

        /** A chemical's entry, counting for everything, letting exactly it through; nothing for none. */
        public static Entry ofChemical(@Nullable ResourceLocation chemical) {
            return chemical == null ? EMPTY : new Entry(ItemStack.EMPTY, FluidStack.EMPTY, Optional.of(chemical), Optional.empty(),
                    Kind.EXACT, Optional.empty(), false, true, true, true, false, FilterTerms.NONE);
        }

        /**
         * A tag entry typed by name rather than picked off an item, counting for everything: pictured by the
         * first item under the tag, else the first fluid, else the first chemical, so its row shows
         * something, and by nothing when it has none of them. Either way it stands for the tag, never
         * for the picture; the picture says only which of the three it is about.
         */
        public static Entry ofTag(ResourceLocation tag) {
            Entry picture = BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, tag))
                    .flatMap(named -> named.stream().findFirst())
                    .map(holder -> ofItem(new ItemStack(holder.value())))
                    .or(() -> BuiltInRegistries.FLUID.getTag(TagKey.create(Registries.FLUID, tag))
                            .flatMap(named -> named.stream().findFirst())
                            .map(holder -> ofFluid(new FluidStack(holder.value(), 1000))))
                    .orElseGet(() -> Chemicals.members(tag).stream().findFirst().map(Entry::ofChemical).orElse(EMPTY));
            return new Entry(picture.item, picture.fluid, picture.chemical, Optional.empty(), Kind.TAG, Optional.of(tag), false, true, true, true, false,
                    FilterTerms.NONE);
        }

        /** Everything from a mod, items, fluids and chemicals alike: whatever the pad's channel carries. */
        public static Entry ofMod(String namespace) {
            return new Entry(ItemStack.EMPTY, FluidStack.EMPTY, Kind.MOD,
                    Optional.of(ResourceLocation.fromNamespaceAndPath(namespace, "")), false, true, true, true, false);
        }

        /** Everything a name fits, whatever the pad's channel carries; nothing for a blank one. */
        public static Entry ofName(NamePattern name) {
            return name.isBlank() ? EMPTY : new Entry(ItemStack.EMPTY, FluidStack.EMPTY, Optional.empty(), Optional.empty(), Kind.NAME, Optional.empty(),
                    false, true, true, true, false, FilterTerms.NONE.withName(name));
        }

        /** Only an exact entry reads its data; for the rest the picture is only a picture. */
        public Entry withMatchComponents(boolean match) {
            return isEmpty() || kind.isGroup() || isChemical() || isLost() ? this
                    : new Entry(item, fluid, chemical, lost, kind, key, match, receive, send, push, blacklist, terms);
        }

        /** The same picture and the same switches, standing for something else. */
        public Entry withKind(Kind kind, @Nullable ResourceLocation key) {
            return isEmpty() ? EMPTY : new Entry(item, fluid, chemical, lost, kind, Optional.ofNullable(key),
                    kind == Kind.EXACT && matchComponents, receive, send, push, blacklist,
                    kind == Kind.EXACT ? terms.ofOneThing() : terms);
        }

        /** Standing for everything with the tag. */
        public Entry withTag(ResourceLocation tag) {
            return withKind(Kind.TAG, tag);
        }

        /** Standing for everything from the mod (a registry namespace). */
        public Entry withMod(String namespace) {
            return withKind(Kind.MOD, ResourceLocation.fromNamespaceAndPath(namespace, ""));
        }

        /** Back to being exactly its item or fluid. */
        public Entry itself() {
            return withKind(Kind.EXACT, null);
        }

        /** The same entry counting for what is asked for. Off all three is allowed, and does nothing, like a switched-off pad. */
        public Entry withDirections(boolean receive, boolean send, boolean push) {
            return isEmpty() ? EMPTY : new Entry(item, fluid, chemical, lost, kind, key, matchComponents, receive, send, push, blacklist, terms);
        }

        /** The same entry stopping its match (a blacklist entry) or letting it through (a whitelist one). */
        public Entry withBlacklist(boolean blacklist) {
            return isEmpty() ? EMPTY : new Entry(item, fluid, chemical, lost, kind, key, matchComponents, receive, send, push, blacklist, terms);
        }

        /** The same entry asking for, and saying, something else. */
        public Entry withTerms(FilterTerms terms) {
            return isEmpty() ? EMPTY : new Entry(item, fluid, chemical, lost, kind, key, matchComponents, receive, send, push, blacklist, terms);
        }

        /**
         * Another tag, mod or name with this entry's switches, numbers and further conditions; just the group for an
         * entry nothing has been written into yet.
         */
        public Entry standingFor(Entry group) {
            if (isEmpty() || group.isEmpty()) {
                return group;
            }
            FilterTerms kept = switch (group.kind) {
                case NAME -> terms.withName(group.terms.name());
                case MOD -> terms.withMod("");
                default -> terms;
            };
            return new Entry(group.item, group.fluid, group.chemical, group.lost, group.kind, group.key, false, receive, send, push, blacklist,
                    group.isAbout(TransferKind.ITEM) ? kept : kept.ofNoItem());
        }

        /** Only what decides whether a thing matches: the same for two entries that differ in a switch or a number. */
        Entry asked() {
            return new Entry(item, fluid, chemical, lost, kind, key, matchComponents, true, true, true, false,
                    terms.withKeep(0).withAmount(0).withSlots(SlotList.ALL));
        }

        /** Whether some of a thing, pictured as it comes new, could match: by what it is and is called, not by what can be on it. */
        boolean couldMatch(Entry thing, ThingNames names) {
            if (thing.isItem()) {
                return mayMatch(thing.item, names) && isCalled(names)
                        && (kind != Kind.DAMAGED && !terms.asksForWear() || thing.item.isDamageableItem());
            }
            return (thing.isFluid() ? mayMatch(thing.fluid, names) : matchesChemical(names)) && terms.meets(names);
        }

        private boolean isCalled(ThingNames names) {
            return terms.name().isBlank() || terms.name().fits(names, false);
        }

        /** The id of the thing pictured, or null for an entry without a picture. */
        public @Nullable ResourceLocation pictureId() {
            return isLost() ? lost.get().id() : isItem() ? BuiltInRegistries.ITEM.getKey(item.getItem())
                    : isFluid() ? BuiltInRegistries.FLUID.getKey(fluid.getFluid()) : chemical.orElse(null);
        }

        /** A new picture with this entry's switches and numbers: what a drop onto an existing row keeps. */
        public Entry repictured(Entry picture) {
            return picture.isEmpty() ? EMPTY : new Entry(picture.item, picture.fluid, picture.chemical, picture.lost, picture.kind, picture.key,
                    picture.matchComponents, receive, send, push, blacklist,
                    picture.isItem() ? terms.ofOneThing() : terms.ofOneThing().ofNoItem());
        }

        /** The same entry with one of its three switches the other way. */
        public Entry switched(PadAction action) {
            return withDirections(receive ^ action == PadAction.IN, send ^ action == PadAction.OUT, push ^ action == PadAction.PUSH);
        }

        /** Whether the entry counts for this. */
        public boolean on(PadAction action) {
            return switch (action) {
                case IN -> receive;
                case OUT -> send;
                case PUSH -> push;
            };
        }

        /** Whether it counts for what goes into or out of the block: only there a Keep and slots say something, not for a push. */
        boolean isAboutTheBlock() {
            return receive || send;
        }

        /** Whether a Keep on it means something: a Block entry keeps no stock. */
        public boolean saysKeep() {
            return !blacklist && isAboutTheBlock();
        }

        /** Whether an Amount on it means something: it is what one send carries. */
        public boolean saysAmount() {
            return !blacklist && send;
        }

        /** Whether slots on it mean something: only a block with items has any. */
        public boolean saysSlots() {
            return isAbout(TransferKind.ITEM) && isAboutTheBlock();
        }

        /** Nothing in it. A tag, a mod or a name that was typed is an entry with no picture, not an empty one. */
        public boolean isEmpty() {
            return !hasPicture() && switch (kind) {
                case TAG, MOD -> key.isEmpty();
                case NAME -> terms.name().isBlank();
                case EXACT, DAMAGED, ENCHANTED -> true;
            };
        }

        /** Whether there is a thing to show for the entry; a mod, a name and a tag with nothing under it have none. */
        public boolean hasPicture() {
            return !item.isEmpty() || !fluid.isEmpty() || chemical.isPresent() || isLost();
        }

        public boolean isFluid() {
            return !fluid.isEmpty();
        }

        public boolean isChemical() {
            return chemical.isPresent();
        }

        public boolean isItem() {
            return !item.isEmpty();
        }

        /** Whether it pictures an item or a fluid the game does not know: it is about one, and there is none to show. */
        public boolean isLost() {
            return lost.isPresent();
        }

        /** Whether the entry says anything about a kind of cargo: what it pictures decides, and one without a picture is about them all. */
        public boolean isAbout(TransferKind cargo) {
            return !hasPicture() || switch (cargo) {
                case ITEM -> isItem() || isLost() && !lost.get().fluid();
                case FLUID -> isFluid() || isLost() && lost.get().fluid();
                case CHEMICAL -> isChemical();
                case ENERGY, REDSTONE -> false;
            };
        }

        /** What the entry's picture is called; its id for one the game does not know. */
        public Component pictureName() {
            return isLost() ? Component.literal(String.valueOf(lost.get().id())) : isChemical() ? Chemicals.name(chemical.get()) : isFluid() ? fluid.getHoverName() : item.getHoverName();
        }

        /** Whether the entry stands for a tag, a mod or a trait rather than for the thing pictured. */
        public boolean isGroup() {
            return kind.isGroup();
        }

        /** The tag a tag entry stands for, as written. */
        public Optional<ResourceLocation> tag() {
            return kind == Kind.TAG ? key : Optional.empty();
        }

        /** The mod a mod entry stands for, as a registry namespace. */
        public Optional<String> mod() {
            return kind == Kind.MOD ? key.map(ResourceLocation::getNamespace) : Optional.empty();
        }

        public boolean matches(ItemStack stack) {
            return matches(stack, ThingNames.of(stack));
        }

        public boolean matches(FluidStack other) {
            return matches(other, ThingNames.of(other));
        }

        public boolean matches(ResourceLocation other) {
            return matchesChemical(ThingNames.of(other));
        }

        boolean matches(ItemStack stack, ThingNames names) {
            return mayMatch(stack, names)
                    && (!matchComponents || carries(item.getComponentsPatch().entrySet(), stack::has, stack::get))
                    && (kind != Kind.DAMAGED || stack.isDamaged())
                    && (kind != Kind.ENCHANTED || FilterTerms.isEnchanted(stack))
                    && terms.meets(stack, names);
        }

        boolean matches(FluidStack other, ThingNames names) {
            return mayMatch(other, names)
                    && (!matchComponents || carries(fluid.getComponentsPatch().entrySet(), other::has, other::get))
                    && terms.meets(names);
        }

        boolean matchesChemical(ThingNames names) {
            return isAbout(TransferKind.CHEMICAL) && switch (kind) {
                case EXACT -> chemical.isPresent() && chemical.get().equals(names.id());
                case TAG -> key.isPresent() && Chemicals.isIn(names.id(), key.get());
                case MOD -> isOfMod(names);
                case NAME -> !terms.name().isBlank();
                case DAMAGED, ENCHANTED -> false;
            } && terms.meets(names);
        }

        private boolean isOfMod(ThingNames names) {
            return key.isPresent() && key.get().getNamespace().equals(names.id().getNamespace());
        }

        /** Whether some of what has this id could match and some not, by what is on it: its name, its wear, its data. */
        boolean readsData(ThingNames names) {
            return matchComponents || kind == Kind.DAMAGED || kind == Kind.ENCHANTED || terms.readsData(names);
        }

        /** Whether anything of this item could match, whatever is on it. */
        boolean mayMatch(ItemStack stack, ThingNames names) {
            return isAbout(TransferKind.ITEM) && terms.mayMeet(names) && switch (kind) {
                case EXACT -> ItemStack.isSameItem(item, stack);
                case TAG -> key.isPresent() && stack.is(TagKey.create(Registries.ITEM, key.get()));
                case MOD -> isOfMod(names);
                case NAME -> !terms.name().isBlank();
                case DAMAGED, ENCHANTED -> true;
            };
        }

        boolean mayMatch(FluidStack other, ThingNames names) {
            return isAbout(TransferKind.FLUID) && terms.mayMeet(names) && switch (kind) {
                case EXACT -> other.is(fluid.getFluid());
                case TAG -> key.isPresent() && other.is(TagKey.create(Registries.FLUID, key.get()));
                case MOD -> isOfMod(names);
                case NAME -> !terms.name().isBlank();
                case DAMAGED, ENCHANTED -> false;
            };
        }

        /**
         * Whether a thing carries every component this entry was set with, whatever else it has:
         * a component the entry sets must be equal, one the entry removed must be absent.
         */
        private static boolean carries(Iterable<Map.Entry<DataComponentType<?>, Optional<?>>> wanted,
                                       java.util.function.Predicate<DataComponentType<?>> has,
                                       java.util.function.Function<DataComponentType<?>, Object> get) {
            for (Map.Entry<DataComponentType<?>, Optional<?>> component : wanted) {
                Optional<?> value = component.getValue();
                if (value.isPresent()
                        ? !value.get().equals(get.apply(component.getKey()))
                        : has.test(component.getKey())) {
                    return false;
                }
            }
            return true;
        }

        // A record over stacks compares by identity unless told otherwise, and two filters written
        // the same way have to be the same filter, or they will never stack.
        @Override
        public boolean equals(Object other) {
            return other instanceof Entry entry
                    && kind == entry.kind
                    && key.equals(entry.key)
                    && matchComponents == entry.matchComponents
                    && receive == entry.receive
                    && send == entry.send
                    && push == entry.push
                    && blacklist == entry.blacklist
                    && chemical.equals(entry.chemical)
                    && lost.equals(entry.lost)
                    && terms.equals(entry.terms)
                    && ItemStack.isSameItemSameComponents(item, entry.item)
                    && FluidStack.isSameFluidSameComponents(fluid, entry.fluid);
        }

        @Override
        public int hashCode() {
            return Objects.hash(item.getItem(), fluid.getFluid(), chemical, lost, kind, key, matchComponents, receive, send, push, blacklist, terms);
        }
    }

    /** The fluid a container item is holding, or nothing for something that holds none. */
    public static FluidStack fluidIn(ItemStack stack) {
        return stack.isEmpty() ? FluidStack.EMPTY : FluidUtil.getFluidContained(stack).orElse(FluidStack.EMPTY);
    }

    public int size() {
        return entries.size();
    }

    public Entry entry(int index) {
        return index >= 0 && index < entries.size() ? entries.get(index) : Entry.EMPTY;
    }

    /** One more line at the end; a full list or an empty entry changes nothing. */
    public FilterContents add(Entry entry) {
        if (entry.isEmpty() || entries.size() >= MAX_ENTRIES) {
            return this;
        }
        List<Entry> copy = new ArrayList<>(entries);
        copy.add(entry);
        return new FilterContents(copy);
    }

    /**
     * Every item of {@code stacks} on the end of the list as an exact entry counting for everything, in
     * order: each once, none an exact item entry already lets through, until the list is full. What a
     * filter used on a chest by a sneaking player or a machine writes.
     */
    public FilterContents withItemsOf(Iterable<ItemStack> stacks) {
        List<Entry> copy = new ArrayList<>(entries);
        for (ItemStack stack : stacks) {
            if (copy.size() >= MAX_ENTRIES) {
                break;
            }
            if (!stack.isEmpty() && copy.stream().noneMatch(entry -> entry.kind() == Kind.EXACT && entry.isItem() && entry.matches(stack))) {
                copy.add(Entry.ofItem(stack));
            }
        }
        return copy.size() == entries.size() ? this : new FilterContents(copy);
    }

    /** {@link #withItemsOf} for the fluids in a block's tanks: each an exact fluid entry counting for everything. */
    public FilterContents withFluidsOf(Iterable<FluidStack> fluids) {
        List<Entry> copy = new ArrayList<>(entries);
        for (FluidStack fluid : fluids) {
            if (copy.size() >= MAX_ENTRIES) {
                break;
            }
            if (!fluid.isEmpty() && copy.stream().noneMatch(entry -> entry.kind() == Kind.EXACT && entry.isFluid() && entry.matches(fluid))) {
                copy.add(Entry.ofFluid(fluid));
            }
        }
        return copy.size() == entries.size() ? this : new FilterContents(copy);
    }

    /** {@link #withItemsOf} for the chemicals in a block's tanks: each an exact entry counting for everything. */
    public FilterContents withChemicalsOf(Iterable<ResourceLocation> chemicals) {
        List<Entry> copy = new ArrayList<>(entries);
        for (ResourceLocation chemical : chemicals) {
            if (copy.size() >= MAX_ENTRIES) {
                break;
            }
            if (copy.stream().noneMatch(entry -> entry.kind() == Kind.EXACT && entry.matches(chemical))) {
                copy.add(Entry.ofChemical(chemical));
            }
        }
        return copy.size() == entries.size() ? this : new FilterContents(copy);
    }

    /**
     * Another filter's entries on the end of this list, each as it is written there and none
     * this list already has, until the list is full: a filter used on a pad by a sneaking player,
     * which adds to what is set and never writes over it.
     */
    public FilterContents withEntriesOf(FilterContents other) {
        List<Entry> copy = new ArrayList<>(entries);
        for (Entry entry : other.entries) {
            if (copy.size() >= MAX_ENTRIES) {
                break;
            }
            if (!entry.isEmpty() && !copy.contains(entry)) {
                copy.add(entry);
            }
        }
        return copy.size() == entries.size() ? this : new FilterContents(copy);
    }

    /** One more entry, unless the list has it: one for an item as {@link #withItemsOf} adds it, any other as {@link #withEntriesOf} does. */
    public FilterContents withOne(Entry entry) {
        return entry.kind() == Kind.EXACT && entry.isItem() ? withItemsOf(List.of(entry.item())) : withEntriesOf(new FilterContents(List.of(entry)));
    }

    /** Replaces a line; an empty entry removes it, an index past the end adds it. */
    public FilterContents set(int index, Entry entry) {
        if (index < 0 || index >= entries.size()) {
            return add(entry);
        }
        if (entry.isEmpty()) {
            return remove(index);
        }
        List<Entry> copy = new ArrayList<>(entries);
        copy.set(index, entry);
        return new FilterContents(copy);
    }

    public FilterContents remove(int index) {
        if (index < 0 || index >= entries.size()) {
            return this;
        }
        List<Entry> copy = new ArrayList<>(entries);
        copy.remove(index);
        return new FilterContents(copy);
    }

    /** Nothing set at all. A blank filter carries no component, so blanks stack. */
    public boolean isBlank() {
        return entries.isEmpty();
    }

    /** How many entries count for one of a pad's actions. */
    public int count(PadAction action) {
        int found = 0;
        for (Entry entry : entries) {
            if (entry.on(action)) {
                found++;
            }
        }
        return found;
    }

    /** Whether an Allow entry for Out names items at all: only then is a stock reading about a whole system ({@link SystemStore}). */
    public boolean namesItemsForOut() {
        return lookup(PadAction.OUT).allowsSome(TransferKind.ITEM);
    }

    /** Whether an item may leave because an Allow entry for Out names it, and not for want of one. */
    public boolean namesForOut(ItemStack stack) {
        return namesItemsForOut() && allowsItem(stack, PadAction.OUT);
    }

    /** What all entries that count for this together say about an item. */
    public FilterRule itemRule(ItemStack stack, PadAction action) {
        return entries.isEmpty() ? FilterRule.PASS : lookup(action).of(stack);
    }

    public FilterRule fluidRule(FluidStack fluid, PadAction action) {
        return entries.isEmpty() ? FilterRule.PASS : lookup(action).of(fluid);
    }

    public FilterRule chemicalRule(ResourceLocation chemical, PadAction action) {
        return entries.isEmpty() ? FilterRule.PASS : lookup(action).of(chemical);
    }

    /** Whether the entries that count for this let an item through. */
    public boolean allowsItem(ItemStack stack, PadAction action) {
        return itemRule(stack, action).passes();
    }

    public boolean allowsFluid(FluidStack fluid, PadAction action) {
        return fluidRule(fluid, action).passes();
    }

    public boolean allowsChemical(ResourceLocation chemical, PadAction action) {
        return chemicalRule(chemical, action).passes();
    }

    /**
     * Whether a machine that works on the world may have this: with an Allow entry in it only what one of those fits, and never what
     * a Block entry does. Every entry that is on for the action counts, whatever it pictures: a bucket says the fluid, a seed its
     * plant. Keep, Amount and slots say nothing here. The whole list is walked; {@link WorldAnswers} keeps what came of it.
     */
    boolean allows(WorldThing thing, PadAction action) {
        return allows(thing, action, any -> true);
    }

    /** The same where an Allow entry that is not {@code about} things of this sort leaves none of them out. */
    boolean allows(WorldThing thing, PadAction action, Predicate<Entry> about) {
        boolean namesSome = false;
        boolean named = false;
        for (Entry entry : entries) {
            if (!entry.on(action)) {
                continue;
            }
            if (entry.blacklist()) {
                if (thing.fits(entry)) {
                    return false;
                }
            } else {
                named |= thing.fits(entry);
                namesSome |= named || about.test(entry);
            }
        }
        return named || !namesSome;
    }
}
