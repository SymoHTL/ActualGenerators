package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.NotSaved;
import dev.symo.actualgenerators.recipe.MultiblockRecipeInput;
import dev.symo.actualgenerators.recipe.SmeltingIndex;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Predicate;

/**
 * The second thing a blast furnace does: every recipe of a plain furnace, a lot at a time. Both furnaces keep one of these for the
 * mode they are set to and for whose turn it is; the lot, its fire and its price are the furnace's own.
 *
 * <p><b>A switch and not both at once</b>: iron dust alone is smelted to iron, with calcite blend it becomes steel. A furnace that
 * did both would melt the dust meant for steel whenever the blend ran out.
 *
 * <p>No experience: nobody takes the products out of a furnace's slot by hand, they come out of a hatch.
 *
 * <p>Cost: a look at the slots of its input hatches when a lot starts, each item asked once in a table ({@link SmeltingIndex}).
 */
final class PlainSmelting {
    private static final String KEY_MODE = "BlastMode";
    private static final String CARD_MODE = "mode=";

    private final Runnable turned;
    private BlastMode mode = BlastMode.ALLOYS;
    /** The slot the next lot is looked for in first. */
    @NotSaved("after a load the slots are gone through from the first again")
    private int next;

    /** @param turned what the furnace does when it was set to something else */
    PlainSmelting(Runnable turned) {
        this.turned = turned;
    }

    BlastMode mode() {
        return mode;
    }

    boolean isOn() {
        return mode == BlastMode.SMELTING;
    }

    void setMode(BlastMode mode) {
        if (this.mode != mode) {
            this.mode = mode;
            turned.run();
        }
    }

    /** What its hatches pull in this mode: whatever a furnace smelts. */
    static Predicate<ItemStack> intake(ServerLevel level) {
        SmeltingIndex index = SmeltingIndex.of(level.getRecipeManager());
        return stack -> index.find(stack, level) != null;
    }

    /**
     * Starts a lot of one kind of item. It is looked for slot by slot, from behind the slot the last lot was found in, so that
     * every slot gets its turn and a hatch that is filled up with one kind keeps none of the others waiting.
     *
     * @param start starts a lot of what it is given to take and to make; {@link Halt#NONE} once it runs, else what is in the way
     * @return {@link Halt#NONE} once a lot runs, {@link Halt#NO_RECIPE} where nothing in the hatches can be smelted, else what is
     *         in the way of the first that can
     */
    Halt begin(ServerLevel level, MultiblockRecipeInput input, BiFunction<List<SizedIngredient>, List<ItemStack>, Halt> start) {
        SmeltingIndex index = SmeltingIndex.of(level.getRecipeManager());
        Set<Item> asked = new ReferenceOpenHashSet<>();
        Halt why = Halt.NO_RECIPE;
        int slots = input.size();
        for (int at = 0; at < slots; at++) {
            int slot = (next + at) % slots;
            ItemStack stack = input.getItem(slot);
            if (stack.isEmpty() || asked.contains(stack.getItem())) {
                continue;
            }
            SmeltingIndex.Smelt smelt = index.find(stack, level);
            if (smelt == null) {
                continue;
            }
            if (smelt.byItem()) {
                asked.add(stack.getItem());
            }
            Halt inTheWay = start.apply(List.of(smelt.takes()), List.of(smelt.makes()));
            if (inTheWay == Halt.NONE) {
                next = slot + 1;
                return Halt.NONE;
            }
            if (why == Halt.NO_RECIPE) {
                why = inTheWay;
            }
        }
        return why;
    }

    void save(CompoundTag tag) {
        tag.putString(KEY_MODE, mode.getSerializedName());
    }

    void load(CompoundTag tag) {
        mode = BlastMode.of(tag.getString(KEY_MODE));
    }

    /** The line a Config Card keeps of it. */
    List<String> learned() {
        return List.of(CARD_MODE + mode.getSerializedName());
    }

    void applyLearned(List<String> lines) {
        for (String line : lines) {
            for (BlastMode each : BlastMode.values()) {
                if (line.equals(CARD_MODE + each.getSerializedName())) {
                    setMode(each);
                }
            }
        }
    }
}
