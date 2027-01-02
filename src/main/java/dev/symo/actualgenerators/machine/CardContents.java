package dev.symo.actualgenerators.machine;

import dev.symo.actualgenerators.item.FilterItem;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * What of one machine a Config Card carries, as the machine says it in {@link MachineBlockEntity#onCard}: the one place. A
 * setting, a slot and goods that stay behind are one line each there. Its sides, its redstone button and what it learned are
 * the chassis' own and need none.
 *
 * <p>A key is what two machines have in common: a card writes a setting into every machine that has one by the same key, and
 * fits every slot by the same key. It is saved on the card, so it is never another one later.
 */
public final class CardContents {
    /** @param read what it is set to now; null where there is nothing to carry */
    public record Setting(CardPart part, String key, Supplier<@Nullable String> read, BiConsumer<String, @Nullable Player> write) {
    }

    /**
     * A slot with an upgrade or a Filter in it, which is paid for.
     *
     * @param onePerNetwork of all the machines on a network one has it, and the others would do nothing with it
     */
    public record Slot(CardPart part, String key, ItemStackHandler handler, int slot, boolean onePerNetwork) {
    }

    /** Goods the card leaves where they are, which its window says. */
    public record Goods(String key, IItemHandler handler) {
        boolean any() {
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                if (!handler.getStackInSlot(slot).isEmpty()) {
                    return true;
                }
            }
            return false;
        }
    }

    private final List<Setting> settings = new ArrayList<>();
    private final List<Slot> slots = new ArrayList<>();
    private final List<Goods> staying = new ArrayList<>();

    private CardContents() {
    }

    public static CardContents of(MachineBlockEntity machine) {
        CardContents contents = new CardContents();
        machine.onCard(contents);
        return contents;
    }

    public void setting(CardPart part, String key, Supplier<@Nullable String> read, Consumer<String> write) {
        settingBy(part, key, read, (value, by) -> write.accept(value));
    }

    /** One that is a player's to make: whoever sets the machine up, or null for nobody. */
    public void settingBy(CardPart part, String key, Supplier<@Nullable String> read, BiConsumer<String, @Nullable Player> write) {
        settings.add(new Setting(part, key, read, write));
    }

    /** A slot of upgrades; as many of them come along as lie in it, and as the next machine takes. */
    public void upgrades(String key, ItemStackHandler handler, int slot) {
        slots.add(new Slot(CardPart.UPGRADES, key, handler, slot, false));
    }

    /** An upgrade that one machine of a network has for all of them. */
    public void onePerNetwork(String key, ItemStackHandler handler, int slot) {
        slots.add(new Slot(CardPart.UPGRADES, key, handler, slot, true));
    }

    /** The slot of a {@link FilterItem}: what is set on the Filter comes along, written onto the one there or onto a blank one that is paid. */
    public void filter(String key, ItemStackHandler handler, int slot) {
        slots.add(new Slot(CardPart.FILTER, key, handler, slot, false));
    }

    /** Slots whose goods the card does not carry: a book, a tool, blocks. {@code key} names them in the window ({@code gui.actualgenerators.machine_card.stays.*}). */
    public void stays(String key, IItemHandler goods) {
        staying.add(new Goods(key, goods));
    }

    public List<Setting> settings() {
        return settings;
    }

    public List<Slot> slots() {
        return slots;
    }

    public List<Goods> goods() {
        return staying;
    }

    /** The goods in it that a card leaves behind, by their keys. */
    List<String> leftBehind() {
        return staying.stream().filter(Goods::any).map(Goods::key).toList();
    }
}
