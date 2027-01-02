package dev.symo.actualgenerators.machine;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.network.ClientTag;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * A copy of a machine's configuration, as carried by a config card: everything it is set to and everything it is fitted with.
 *
 * <p>Side modes are stored relative to the machine's facing, so pasting onto a machine that
 * points elsewhere still means the same thing. {@link #NO_MODE} stands for a block without work, which has no redstone
 * button: nobody could see what the card brought there, or that it took something along. No side modes at all stand for a
 * controller, whose faces nobody can set either.
 *
 * <p>What only some machines have is under the keys {@link MachineBlockEntity#onCard} gives it, so on a machine of another
 * kind it sets what both have. A card from before those fields is one with none of them.
 *
 * @param learned  what it found out by itself; on a card from before {@code settings}, its area and its mode too
 * @param kind     the block it was copied from; none on a card from before this field
 * @param settings what it is set to beyond its sides and its redstone, by key
 * @param fitted   what is in its upgrade slots, by key, an empty one too; nothing at all where no slot had anything in it
 * @param filters  what its Filters are set to, by key
 * @param left     the goods in it that the card does not carry, by key
 * @param off      the parts that the card's window has put out: they stay on the card and go on no machine
 * @param payer    the network of a pad that stands on it, whose storage system pays too
 */
public record MachineConfigSnapshot(List<Integer> sideModes, int redstoneMode, List<String> learned, Optional<ResourceLocation> kind,
                                    Map<String, String> settings, Map<String, Fitted> fitted, Map<String, FilterContents> filters,
                                    List<String> left, Set<CardPart> off, Optional<UUID> payer) {
    private static final int NO_MODE = -1;
    /** The key of the network an Energy Injector is on. */
    public static final String NETWORK = "network";

    /** So many of an upgrade. By its name and not as an item: one that left the game would take the whole card with it. */
    public record Fitted(ResourceLocation item, int count) {
        static final Fitted NOTHING = new Fitted(ResourceLocation.withDefaultNamespace("air"), 0);

        static final Codec<Fitted> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ResourceLocation.CODEC.fieldOf("item").forGetter(Fitted::item),
                Codec.INT.fieldOf("count").forGetter(Fitted::count)
        ).apply(instance, Fitted::new));

        static final StreamCodec<ByteBuf, Fitted> STREAM_CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Fitted::item,
                ByteBufCodecs.VAR_INT, Fitted::count,
                Fitted::new);

        static Fitted of(ItemStack stack) {
            return stack.isEmpty() ? NOTHING : new Fitted(BuiltInRegistries.ITEM.getKey(stack.getItem()), stack.getCount());
        }

        /** So many of them as a stack; null for an item the game does not have any more. */
        public @Nullable ItemStack stack() {
            return count <= 0 ? ItemStack.EMPTY
                    : BuiltInRegistries.ITEM.getOptional(item).map(known -> new ItemStack(known, count)).orElse(null);
        }
    }

    public static final Codec<MachineConfigSnapshot> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.listOf().fieldOf("side_modes").forGetter(MachineConfigSnapshot::sideModes),
            Codec.INT.fieldOf("redstone_mode").forGetter(MachineConfigSnapshot::redstoneMode),
            ClientTag.LINE.listOf().optionalFieldOf("learned", List.of()).forGetter(MachineConfigSnapshot::learned),
            ResourceLocation.CODEC.optionalFieldOf("kind").forGetter(MachineConfigSnapshot::kind),
            Codec.unboundedMap(ClientTag.LINE, ClientTag.LINE).optionalFieldOf("settings", Map.of()).forGetter(MachineConfigSnapshot::settings),
            Codec.unboundedMap(ClientTag.LINE, Fitted.CODEC).optionalFieldOf("fitted", Map.of()).forGetter(MachineConfigSnapshot::fitted),
            Codec.unboundedMap(ClientTag.LINE, FilterContents.CODEC).optionalFieldOf("filters", Map.of()).forGetter(MachineConfigSnapshot::filters),
            ClientTag.LINE.listOf().optionalFieldOf("left", List.of()).forGetter(MachineConfigSnapshot::left),
            CardPart.CODEC.listOf().<Set<CardPart>>xmap(Set::copyOf, off -> List.copyOf(ordered(off)))
                    .optionalFieldOf("off", Set.of()).forGetter(MachineConfigSnapshot::off),
            UUIDUtil.CODEC.optionalFieldOf("payer").forGetter(MachineConfigSnapshot::payer)
    ).apply(instance, MachineConfigSnapshot::new));

    private static final StreamCodec<ByteBuf, List<String>> STRINGS = ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list());

    public static final StreamCodec<RegistryFriendlyByteBuf, MachineConfigSnapshot> STREAM_CODEC = StreamCodec.of((buffer, card) -> {
        ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()).encode(buffer, card.sideModes);
        buffer.writeVarInt(card.redstoneMode);
        STRINGS.encode(buffer, card.learned);
        ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC).encode(buffer, card.kind);
        buffer.writeMap(card.settings, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.STRING_UTF8);
        buffer.writeMap(card.fitted, ByteBufCodecs.STRING_UTF8, Fitted.STREAM_CODEC);
        buffer.writeVarInt(card.filters.size());
        card.filters.forEach((key, filter) -> {
            buffer.writeUtf(key);
            FilterContents.STREAM_CODEC.encode(buffer, filter);
        });
        STRINGS.encode(buffer, card.left);
        CardPart.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buffer, List.copyOf(ordered(card.off)));
        ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC).encode(buffer, card.payer);
    }, buffer -> new MachineConfigSnapshot(ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()).decode(buffer), buffer.readVarInt(),
            STRINGS.decode(buffer), ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC).decode(buffer),
            buffer.readMap(ByteBufCodecs.STRING_UTF8, ByteBufCodecs.STRING_UTF8), buffer.readMap(ByteBufCodecs.STRING_UTF8, Fitted.STREAM_CODEC),
            filters(buffer), STRINGS.decode(buffer),
            Set.copyOf(CardPart.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buffer)), ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC).decode(buffer)));

    private static Map<String, FilterContents> filters(RegistryFriendlyByteBuf buffer) {
        Map<String, FilterContents> filters = new LinkedHashMap<>();
        for (int left = buffer.readVarInt(); left > 0; left--) {
            filters.put(buffer.readUtf(), FilterContents.STREAM_CODEC.decode(buffer));
        }
        return filters;
    }

    /** What a card holds that has nothing but these, as every card did before the other fields. */
    public MachineConfigSnapshot(List<Integer> sideModes, int redstoneMode, List<String> learned) {
        this(sideModes, redstoneMode, learned, Optional.empty(), Map.of(), Map.of(), Map.of(), List.of(), Set.of(), Optional.empty());
    }

    private static Set<CardPart> ordered(Set<CardPart> parts) {
        Set<CardPart> ordered = EnumSet.noneOf(CardPart.class);
        ordered.addAll(parts);
        return ordered;
    }

    // ------------------------------------------------------------------ copying

    /** Reads the current configuration off a machine. */
    public static MachineConfigSnapshot copyOf(MachineBlockEntity machine) {
        CardContents contents = CardContents.of(machine);
        Map<String, String> settings = new LinkedHashMap<>();
        for (CardContents.Setting setting : contents.settings()) {
            String value = setting.read().get();
            if (value != null) {
                settings.put(setting.key(), value);
            }
        }
        Map<String, Fitted> fitted = new LinkedHashMap<>();
        Map<String, FilterContents> filters = new LinkedHashMap<>();
        for (CardContents.Slot slot : contents.slots()) {
            ItemStack there = slot.handler().getStackInSlot(slot.slot());
            if (slot.part() == CardPart.FILTER) {
                if (FilterItem.isConfigured(there)) {
                    filters.put(slot.key(), FilterItem.contents(there));
                }
            } else if (!there.isEmpty() || !slot.onePerNetwork()) {
                // Nobody means to take the one its network has off another injector by copying this one.
                fitted.put(slot.key(), Fitted.of(there));
            }
        }
        if (fitted.values().stream().allMatch(each -> each.count() == 0)) {
            // A machine nobody has fitted out says nothing of upgrades, and empties no other.
            fitted.clear();
        }
        return new MachineConfigSnapshot(
                machine.hasSides() ? machine.sideConfig().toOrdinals() : List.of(),
                machine.heedsRedstone() ? machine.redstoneMode().ordinal() : NO_MODE,
                machine.learned(), Optional.of(kindOf(machine)), settings, fitted, filters, contents.leftBehind(), Set.of(), Optional.empty());
    }

    private static ResourceLocation kindOf(MachineBlockEntity machine) {
        return BuiltInRegistries.BLOCK.getKey(machine.getBlockState().getBlock());
    }

    public MachineConfigSnapshot paidBy(@Nullable UUID network) {
        return new MachineConfigSnapshot(sideModes, redstoneMode, learned, kind, settings, fitted, filters, left, off, Optional.ofNullable(network));
    }

    /** The same card with a part put out or lit. */
    public MachineConfigSnapshot with(CardPart part, boolean on) {
        Set<CardPart> out = ordered(off);
        if (on) {
            out.remove(part);
        } else {
            out.add(part);
        }
        return new MachineConfigSnapshot(sideModes, redstoneMode, learned, kind, settings, fitted, filters, left, Set.copyOf(out), payer);
    }

    /** A card goes to everybody who sees it, so it holds no more than a client can read. */
    public boolean fitsOnACard(HolderLookup.Provider registries) {
        return CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), this).result()
                .filter(tag -> tag instanceof CompoundTag compound && ClientTag.fits(compound)).isPresent();
    }

    // ------------------------------------------------------------------ what is on it

    /** The block it was copied from; null on an older card, and for one the game does not have any more. */
    public @Nullable Block block() {
        return kind.flatMap(BuiltInRegistries.BLOCK::getOptional).orElse(null);
    }

    public boolean isOf(MachineBlockEntity machine) {
        return kind.filter(kindOf(machine)::equals).isPresent();
    }

    /** The network the next machine is put on, while that part is lit. */
    public Optional<UUID> network() {
        return carries(CardPart.NETWORK) ? Optional.ofNullable(settings.get(NETWORK)).flatMap(MachineConfigSnapshot::networkNamed) : Optional.empty();
    }

    public static Optional<UUID> networkNamed(String id) {
        try {
            return Optional.of(UUID.fromString(id));
        } catch (IllegalArgumentException notAnId) {
            return Optional.empty();
        }
    }

    /** How many upgrades are on it, the tier too. */
    public int upgrades() {
        return fitted.values().stream().mapToInt(Fitted::count).sum();
    }

    /** What it found out by itself, without the area and the mode an older card has among it. */
    public int findings() {
        return (int) learned.stream().filter(line -> partOf(line) == CardPart.LEARNED).count();
    }

    /** Whether what it found out is blocks, and not recipes. */
    public boolean knowsBlocks() {
        return learned.stream().anyMatch(line -> line.startsWith(MachineBlockEntity.CARD_KIND));
    }

    private static CardPart partOf(String learned) {
        return learned.startsWith(MachineBlockEntity.CARD_AREA) || learned.startsWith(MachineBlockEntity.CARD_MODE) ? CardPart.WORK : CardPart.LEARNED;
    }

    public boolean carries(CardPart part) {
        return !off.contains(part);
    }

    /** What a machine learned means something to its own kind alone, even where another knows the same words. */
    private List<String> learnedFor(MachineBlockEntity machine) {
        return kind.isEmpty() || isOf(machine) ? learned : List.of();
    }

    /** What both have, this card and a machine: the switches of the window. */
    public Set<CardPart> partsFor(MachineBlockEntity machine) {
        Set<CardPart> parts = EnumSet.noneOf(CardPart.class);
        if (machine.hasSides() && !sideModes.isEmpty()) {
            parts.add(CardPart.SIDES);
        }
        if (machine.heedsRedstone() && redstoneMode != NO_MODE) {
            parts.add(CardPart.REDSTONE);
        }
        learnedFor(machine).forEach(line -> parts.add(partOf(line)));
        CardContents contents = CardContents.of(machine);
        for (CardContents.Setting setting : contents.settings()) {
            if (settings.containsKey(setting.key())) {
                parts.add(setting.part());
            }
        }
        for (CardContents.Slot slot : contents.slots()) {
            if (slot.part() == CardPart.FILTER ? filters.containsKey(slot.key()) : fitted.containsKey(slot.key())) {
                parts.add(slot.part());
            }
        }
        return parts;
    }

    // ------------------------------------------------------------------ applying

    /** Everything that costs nothing, by nobody: an Energy Injector's network is a player's to choose. */
    public void applyTo(MachineBlockEntity machine) {
        applySettings(machine, null, true);
    }

    /**
     * Applies what costs nothing to a machine, which is asked first: {@link MachineBlockEntity#mayBeSetBy}. Its upgrades and its
     * Filters are paid for, in {@link dev.symo.actualgenerators.logistics.MachineFitting}, after this: an upgrade may be one a network has.
     *
     * @param works whether it is told where and at what to work too
     */
    public void applySettings(MachineBlockEntity machine, @Nullable Player by, boolean works) {
        if (machine.hasSides() && carries(CardPart.SIDES)) {
            machine.takeSides(sideModes);
        }
        if (machine.heedsRedstone() && redstoneMode != NO_MODE && carries(CardPart.REDSTONE)) {
            machine.setRedstoneMode(RedstoneMode.byOrdinal(redstoneMode));
        }
        for (CardContents.Setting setting : CardContents.of(machine).settings()) {
            String value = settings.get(setting.key());
            if (value != null && carries(setting.part()) && (works || setting.part() != CardPart.WORK)) {
                setting.write().accept(value, by);
            }
        }
        List<String> known = new ArrayList<>(learnedFor(machine));
        known.removeIf(line -> !carries(partOf(line)) || !works && partOf(line) == CardPart.WORK);
        machine.applyLearned(known);
        machine.invalidateCapabilitiesOnSideChange();
    }
}
