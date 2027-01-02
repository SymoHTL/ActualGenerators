package dev.symo.actualgenerators.machine;

import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.WorldAnswers;
import dev.symo.actualgenerators.logistics.WorldThing;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

/**
 * The slot of a machine that works on the world for one Filter, and what that says about what it may have. What it turns down is no
 * target: nothing is paid for it and no claim is asked. An empty slot and a blank Filter turn nothing down.
 *
 * <p>Entries for In count where the machine takes from the world, those for Out where it puts into it. Asked in two steps, so that
 * what stands for a kind is worked out once: {@link #about}, and where that says nothing yet {@link #ask}.
 */
public final class WorldFilter extends OneFilter {
    private final MachineBlockEntity machine;
    /** Made again at the first question after the Filter, the tags or the language changed. */
    @NotSaved("what the Filter in its slot says, asked again")
    private @Nullable WorldAnswers answers;

    /** @param machine told when another Filter lies in the slot, or the one in it says something else */
    WorldFilter(MachineBlockEntity machine) {
        this.machine = machine;
    }

    @Override
    protected void onContentsChanged(int slot) {
        answers = null;
        machine.filterChanged();
    }

    @Override
    protected void onLoad() {
        super.onLoad();
        answers = null;
    }

    /** The Filter was taken out past the slot. */
    void forget() {
        answers = null;
    }

    private WorldAnswers answers() {
        WorldAnswers now = answers;
        if (now == null || now.isStale()) {
            FilterContents said = FilterItem.contents(getStackInSlot(0));
            now = said.isBlank() ? WorldAnswers.TO_ALL : new WorldAnswers(said);
            answers = now;
        }
        return now;
    }

    /** Whether it turns nothing down, whatever is asked about. */
    public boolean isBlank() {
        return answers().isBlank();
    }

    /** What it says about a kind of thing; null where nobody has asked about that one yet. */
    public @Nullable Boolean about(Object kind, PadAction action) {
        WorldAnswers now = answers();
        return now.isBlank() ? Boolean.TRUE : now.about(kind, action);
    }

    /** What it says about a kind it has not been asked about, which is kept. */
    public boolean ask(Object kind, PadAction action, WorldThing thing) {
        return answers().ask(kind, action, thing);
    }

    /** The same about a fluid, where the machine works on blocks too ({@link WorldAnswers#askBesideBlocks}). */
    public boolean askBesideBlocks(Fluid fluid, PadAction action) {
        return answers().askBesideBlocks(fluid, action);
    }

    /** How many kinds it has an answer for. */
    public int kindsAsked() {
        return answers().size();
    }
}
