package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.machine.TransferKind;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * What a filter entry asks for beside the thing, the tag or the mod it stands for, and what it says about
 * the numbers: every condition written here has to be met at once, so an entry for the tag {@code c:ingots}
 * with the mod {@code mekanism} is Mekanism's ingots and no others.
 *
 * @param mod      a registry namespace the thing has to be from; empty for any
 * @param name     what its name or its id has to fit ({@link NamePattern}); blank for any
 * @param written  whether the name may also be found in what is written on the thing: its enchantments, its
 *                 potion's effects, its lore
 * @param enchanted whether it has to be enchanted, or must not be
 * @param from     the least durability it may have left, in per cent
 * @param to       the most; 0 to 100 asks for none, and anything narrower only fits things that wear out
 * @param keep     what the pad's block keeps of each thing the entry matches; nought leaves it to the pad's Keep
 * @param amount   the most of each a send carries, out of the block; nought leaves it to the pad's Amount
 * @param slots    the slots of the block it is about
 */
public record FilterTerms(String mod, NamePattern name, boolean written, Enchanted enchanted, int from, int to,
                          int keep, int amount, SlotList slots) {
    /** The highest Amount an entry takes: a pad's own for a fluid, the highest of all kinds. */
    public static final int HIGHEST_AMOUNT = PadChannel.ceilingFor(TransferKind.FLUID);
    private static final int LONGEST_MOD = 64;

    /** Nothing asked for, nothing said. */
    public static final FilterTerms NONE =
            new FilterTerms("", NamePattern.NONE, false, Enchanted.ANY, 0, 100, 0, 0, SlotList.ALL);

    public static final Codec<FilterTerms> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.optionalFieldOf("mod", "").forGetter(FilterTerms::mod),
            Codec.STRING.xmap(NamePattern::of, NamePattern::text).optionalFieldOf("name", NamePattern.NONE).forGetter(FilterTerms::name),
            Codec.BOOL.optionalFieldOf("written", false).forGetter(FilterTerms::written),
            Enchanted.CODEC.optionalFieldOf("enchanted", Enchanted.ANY).forGetter(FilterTerms::enchanted),
            Codec.INT.optionalFieldOf("durability_from", 0).forGetter(FilterTerms::from),
            Codec.INT.optionalFieldOf("durability_to", 100).forGetter(FilterTerms::to),
            Codec.INT.optionalFieldOf("keep", 0).forGetter(FilterTerms::keep),
            Codec.INT.optionalFieldOf("amount", 0).forGetter(FilterTerms::amount),
            Codec.STRING.xmap(SlotList::read, SlotList::text).optionalFieldOf("slots", SlotList.ALL).forGetter(FilterTerms::slots)
    ).apply(instance, FilterTerms::new));

    public static final StreamCodec<ByteBuf, FilterTerms> STREAM_CODEC = StreamCodec.of(
            (buffer, terms) -> {
                buffer.writeBoolean(!terms.equals(NONE));
                if (!terms.equals(NONE)) {
                    ByteBufCodecs.STRING_UTF8.encode(buffer, terms.mod);
                    ByteBufCodecs.STRING_UTF8.encode(buffer, terms.name.text());
                    buffer.writeBoolean(terms.written);
                    buffer.writeByte(terms.enchanted.ordinal());
                    buffer.writeByte(terms.from);
                    buffer.writeByte(terms.to);
                    ByteBufCodecs.VAR_INT.encode(buffer, terms.keep);
                    ByteBufCodecs.VAR_INT.encode(buffer, terms.amount);
                    ByteBufCodecs.STRING_UTF8.encode(buffer, terms.slots.text());
                }
            },
            buffer -> !buffer.readBoolean() ? NONE : new FilterTerms(
                    ByteBufCodecs.STRING_UTF8.decode(buffer),
                    NamePattern.of(ByteBufCodecs.STRING_UTF8.decode(buffer)),
                    buffer.readBoolean(),
                    Enchanted.VALUES[Math.clamp(buffer.readByte(), 0, Enchanted.VALUES.length - 1)],
                    buffer.readByte(),
                    buffer.readByte(),
                    ByteBufCodecs.VAR_INT.decode(buffer),
                    ByteBufCodecs.VAR_INT.decode(buffer),
                    SlotList.read(ByteBufCodecs.STRING_UTF8.decode(buffer))));

    /** Every way in ends here, a save's and a modified client's too: no number and no text a player could not have set. */
    public FilterTerms {
        mod = ResourceLocation.isValidNamespace(mod) && mod.length() <= LONGEST_MOD ? mod : "";
        from = Math.clamp(from, 0, 100);
        to = Math.clamp(to, from, 100);
        keep = Math.clamp(keep, 0, PadChannel.MAX_KEEP);
        amount = Math.clamp(amount, 0, HIGHEST_AMOUNT);
    }

    /** Whether a thing has to be enchanted. */
    public enum Enchanted implements StringRepresentable {
        ANY("any"), YES("yes"), NO("no");

        private static final Enchanted[] VALUES = values();
        public static final Codec<Enchanted> CODEC = StringRepresentable.fromEnum(Enchanted::values);

        private final String name;

        Enchanted(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        public Enchanted next() {
            return VALUES[(ordinal() + 1) % VALUES.length];
        }

        public Enchanted previous() {
            return VALUES[(ordinal() + VALUES.length - 1) % VALUES.length];
        }
    }

    // ------------------------------------------------------------------ what it asks for

    /** Whether it asks for a durability at all. */
    public boolean asksForWear() {
        return from > 0 || to < 100;
    }

    /** Whether something of this id could meet it, whatever its data says. */
    boolean mayMeet(ThingNames thing) {
        return mod.isEmpty() || mod.equals(thing.id().getNamespace());
    }

    /** Whether what is ON such a thing decides, and not only which thing it is. */
    boolean readsData(ThingNames thing) {
        return enchanted != Enchanted.ANY || asksForWear() || !name.isBlank() && !name.fitsId(thing);
    }

    boolean meets(ItemStack stack, ThingNames thing) {
        return meetsByName(thing)
                && (enchanted == Enchanted.ANY || (enchanted == Enchanted.YES) == isEnchanted(stack))
                && (!asksForWear() || isWorn(stack));
    }

    /** What is no item is never enchanted and wears nothing out. */
    boolean meets(ThingNames thing) {
        return meetsByName(thing) && enchanted != Enchanted.YES && !asksForWear();
    }

    private boolean meetsByName(ThingNames thing) {
        return mayMeet(thing) && (name.isBlank() || name.fits(thing, written));
    }

    static boolean isEnchanted(ItemStack stack) {
        return stack.isEnchanted()
                || !stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY).isEmpty();
    }

    /** Whether it wears out and has this much of its durability left. */
    private boolean isWorn(ItemStack stack) {
        if (!stack.isDamageableItem()) {
            return false;
        }
        int left = (int) ((long) (stack.getMaxDamage() - stack.getDamageValue()) * 100 / stack.getMaxDamage());
        return left >= from && left <= to;
    }

    // ------------------------------------------------------------------ changing one thing

    public FilterTerms withMod(String mod) {
        return new FilterTerms(mod, name, written, enchanted, from, to, keep, amount, slots);
    }

    public FilterTerms withName(NamePattern name) {
        return new FilterTerms(mod, name, written, enchanted, from, to, keep, amount, slots);
    }

    public FilterTerms withWritten(boolean written) {
        return new FilterTerms(mod, name, written, enchanted, from, to, keep, amount, slots);
    }

    public FilterTerms withEnchanted(Enchanted enchanted) {
        return new FilterTerms(mod, name, written, enchanted, from, to, keep, amount, slots);
    }

    public FilterTerms withDurability(int from, int to) {
        return new FilterTerms(mod, name, written, enchanted, from, to, keep, amount, slots);
    }

    public FilterTerms withKeep(int keep) {
        return new FilterTerms(mod, name, written, enchanted, from, to, keep, amount, slots);
    }

    public FilterTerms withAmount(int amount) {
        return new FilterTerms(mod, name, written, enchanted, from, to, keep, amount, slots);
    }

    public FilterTerms withSlots(SlotList slots) {
        return new FilterTerms(mod, name, written, enchanted, from, to, keep, amount, slots);
    }

    /** What of it still says something once the entry stands for that one thing alone. */
    FilterTerms ofOneThing() {
        return new FilterTerms("", NamePattern.NONE, false, enchanted, from, to, keep, amount, slots);
    }

    /** What of it still says something about a fluid or a chemical: neither has an enchantment, wear or a slot. */
    FilterTerms ofNoItem() {
        return new FilterTerms(mod, name, false, Enchanted.ANY, 0, 100, keep, amount, SlotList.ALL);
    }
}
