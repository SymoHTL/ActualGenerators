package dev.symo.actualgenerators.recipe;

import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan.Choice;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * One multiblock's page of the calculator as it is set right now: the plan, the tab, the recipe it
 * is reckoned with and the rate asked for. {@link CalculatorPage} lays it out, the recipe viewer
 * draws that and hands every press back to {@link #press}. It names no class of the viewer.
 *
 * <p>Kept until the recipes are loaded again and saved nowhere: a page opened again shows what was
 * set, and the size here is the size the strip of this controller's recipe pages steps through.
 */
public final class Calculator {
    public enum Tab {BLOCKS, OUTPUT}

    /** What a button of the page does. {@code index} says which extent or upgrade it is for. */
    public enum Act {TAB, SIZE, COIL, UPGRADE, CHOICE, RATE, RING}

    private final RecipeManager recipes;
    private final RawBill raw;
    private final List<Choice> choices;
    private MultiblockPlan plan;
    private Tab tab = Tab.BLOCKS;
    private int choice;
    /** The rate last asked for, while the box as it is set does not reach it; nought otherwise. */
    private double wanted;
    /** Counts the presses that changed something: what a picture or a page kept elsewhere is out of date by. */
    private int revision;
    private @Nullable CalculatorPage page;
    private @Nullable List<RawBill.Material> materials;

    public Calculator(MultiblockPlan plan, RecipeManager recipes, RawBill raw) {
        this.plan = plan;
        this.recipes = recipes;
        this.raw = raw;
        this.choices = plan.choices(recipes);
        makeRunnable();
    }

    /** One calculator a controller of the mod that a player can still make, for this world's recipes. */
    public static List<Calculator> all(RecipeManager recipes, HolderLookup.Provider registries) {
        RawBill raw = new RawBill(recipes, registries);
        return MultiblockPlan.all().stream().filter(plan -> raw.makes(plan.block().asItem()))
                .map(plan -> new Calculator(plan, recipes, raw)).toList();
    }

    public Block block() {
        return plan.block();
    }

    public MultiblockPlan plan() {
        return plan;
    }

    public Tab tab() {
        return tab;
    }

    public int revision() {
        return revision;
    }

    public List<Choice> choices() {
        return choices;
    }

    public int choiceIndex() {
        return choice;
    }

    public @Nullable Choice choice() {
        return choices.isEmpty() ? null : choices.get(choice);
    }

    /** What a goal is typed in and {@link #rate} counts: items or millibuckets a minute, or FE a tick. */
    public TransferKind rateKind() {
        Choice now = choice();
        return plan.generates() || now == null || now.face() == null ? TransferKind.ENERGY
                : now.face().fluid() ? TransferKind.FLUID : TransferKind.ITEM;
    }

    /** What the box as it is set reaches, in {@link #rateKind}. */
    public double rate() {
        return choice() == null ? 0 : plan.rate(choice());
    }

    /** How many boxes as large as there are it takes to reach the rate asked for; one when this one does. */
    public int boxesWanted() {
        Choice now = choice();
        if (now == null || wanted <= 0) {
            return 1;
        }
        double rate = plan.rate(now);
        return rate <= 0 ? 1 : (int) Math.min(9_999, Math.ceil(wanted / rate - 1.0E-9));
    }

    /** The walls, hatches and controller down to what they are crafted out of. */
    public List<RawBill.Material> materials() {
        if (materials == null) {
            materials = raw.of(plan.blocks());
        }
        return materials;
    }

    /** The page as it stands, worked out again only after a press. */
    public CalculatorPage page() {
        if (page == null) {
            page = CalculatorPage.of(this);
        }
        return page;
    }

    /** Whether a press of this would change anything: a button is only there while it does. */
    public boolean can(Act act, int index, int by) {
        return switch (act) {
            case TAB -> tab.ordinal() != index;
            case SIZE -> plan.canStep(plan.sliders()[index], by);
            case COIL -> plan.canChangeCoil(by);
            case RING -> plan.canChangeRing(by);
            case UPGRADE -> plan.canFit(UpgradeType.byOrdinal(index), by);
            case CHOICE -> choices.size() > 1;
            case RATE -> choice() != null;
        };
    }

    /** What a button does; {@code by} is one, or the bigger step, and stops at the last there is. */
    public void press(Act act, int index, int by) {
        switch (act) {
            case TAB -> tab = Tab.values()[index];
            case SIZE -> {
                Extent extent = plan.sliders()[index];
                for (int step = 0; step < Math.abs(by) && plan.canStep(extent, Integer.signum(by)); step++) {
                    plan.step(extent, Integer.signum(by));
                }
            }
            case COIL -> plan.changeCoil(by);
            case RING -> plan.changeRing(by);
            case UPGRADE -> {
                UpgradeType type = UpgradeType.byOrdinal(index);
                plan.fit(type, plan.upgrades(type) + by);
            }
            case CHOICE -> {
                choice = Math.floorMod(choice + Integer.signum(by), choices.size());
                makeRunnable();
            }
            case RATE -> {
            }
        }
        if (act != Act.TAB) {
            wanted = 0;
        }
        changed();
    }

    /** Sets the smallest box that reaches this rate, or the largest there is and how many of them it takes. */
    public void reach(double rate) {
        Choice now = choice();
        if (now == null || rate <= 0) {
            return;
        }
        MultiblockPlan found = plan.smallestFor(now, rate);
        plan = found != null ? found : plan.largest();
        wanted = found != null ? 0 : rate;
        changed();
    }

    /**
     * A step on the strip of a recipe's page. The page shows the smallest box from the one set
     * here up that can do the recipe, so that is where the step starts, and it ends no lower.
     */
    public void stepFor(Choice shown, int by) {
        plan.sizeFor(shown);
        press(Act.SIZE, 0, by);
        plan.sizeFor(shown);
        changed();
    }

    /** A recipe hotter than the coils set brings the coils it needs with it, and one that needs a faster beam the ring. */
    private void makeRunnable() {
        Choice now = choice();
        if (now != null && !plan.runs(now)) {
            plan.coilFor(now.heat());
            plan.sizeFor(now);
        }
    }

    private void changed() {
        page = null;
        materials = null;
        revision++;
    }
}
