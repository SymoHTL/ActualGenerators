package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.machine.BeamSpeed;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.processing.ChemicalPlantBlockEntity;
import dev.symo.actualgenerators.processing.ParticleColliderBlockEntity;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModMenus;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

/**
 * The Particle Collider's window: a plant's, with the particle's speed beside the gauge. The particle speeds up over the whole batch,
 * so the gauge is both: when it is full the particle has the speed it is asked for, the other one is let in and they collide. The third
 * line says that speed.
 *
 * <p>Under it, while the ring stands, is the slider the speed of the collisions is set with: how fast they collide there, the same in TeV, what the
 * ring draws, and a line for what comes of it at the far right. With a Collision Timer in the wall the slider has no knob to take
 * hold of and shows what the Timer has set.
 */
public class ParticleColliderMenu extends ChemicalPlantMenu {
    /** A step of the slider is this and the number of the step. */
    public static final int BUTTON_SPEED = SUBCLASS_BUTTON_START;
    /** As many ids as the slider may have steps. */
    private static final int MOST_STEPS = 400;
    private static final int DATA_SPEED = ChemicalPlantMenu.DATA_SIZE;
    private static final int DATA_INSERTION = DATA_SPEED + 1;
    private static final int DATA_STEP = DATA_SPEED + 2;
    private static final int DATA_STEPS = DATA_SPEED + 3;
    private static final int DATA_COLLIDES_AT = DATA_SPEED + 4;
    private static final int DATA_DRAWS = DATA_COLLIDES_AT + 4;
    private static final int DATA_DRAWS_EACH = DATA_DRAWS + 4;
    private static final int DATA_FORETOLD = DATA_DRAWS_EACH + 2;
    private static final int DATA_INTO = DATA_FORETOLD + 1;
    private static final int DATA_WAY = DATA_INTO + 2;
    private static final int COLLIDER_DATA_SIZE = DATA_WAY + 1;

    /** The window is this much taller than another plant's: the slider and its lines stand over the bottom row. */
    private static final int TALLER = 46;
    private static final int SPEED_Y = 76;
    private static final int SPEED_X = MachineLayout.TEXT_X;
    private static final int SPEED_WIDTH = 138;
    private static final int NAME_WIDTH = 76;
    public static final MachineLayout.Box SPEED_SLIDER = new MachineLayout.Box("speed slider", SPEED_X - 2, SPEED_Y + 22, SPEED_WIDTH + 2, 12);
    /** The slider with all that is written round it, for the tooltip they share. */
    public static final MachineLayout.Box SPEED_PLACE = new MachineLayout.Box("speed", SPEED_X - 2, SPEED_Y, SPEED_WIDTH + 2, 45);
    private static final MachineLayout.Box SPEED_NAME = new MachineLayout.Box("speed name", SPEED_X, SPEED_Y, NAME_WIDTH, MachineLayout.LINE_HEIGHT);
    private static final MachineLayout.Box SPEED_DRAWS = new MachineLayout.Box("what it draws there", SPEED_X + NAME_WIDTH + 3, SPEED_Y,
            SPEED_WIDTH - NAME_WIDTH - 3, MachineLayout.LINE_HEIGHT);
    private static final MachineLayout.Box SPEED_NUMBER = new MachineLayout.Box("speed number", SPEED_X, SPEED_Y + 11, NAME_WIDTH, MachineLayout.LINE_HEIGHT);
    public static final MachineLayout.Box SPEED_TEV = new MachineLayout.Box("the same in TeV", SPEED_X + NAME_WIDTH + 3, SPEED_Y + 11,
            SPEED_WIDTH - NAME_WIDTH - 3, MachineLayout.LINE_HEIGHT);
    private static final MachineLayout.Box SPEED_WARNING = new MachineLayout.Box("what comes of it", SPEED_X, SPEED_Y + 36, SPEED_WIDTH, MachineLayout.LINE_HEIGHT);

    /** The step the hand holds the knob at, or -1: the number goes with the knob and not with the server's answer. */
    private int held = -1;

    /** Server side: reads live values straight off the machine. */
    public ParticleColliderMenu(int containerId, Inventory playerInventory, ParticleColliderBlockEntity machine) {
        this(containerId, playerInventory, machine, new ColliderData(machine));
    }

    /** Client side: values arrive through the container data sync. */
    public ParticleColliderMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, WindowBlock.read(playerInventory, extraData, ParticleColliderBlockEntity.class),
                new SimpleContainerData(COLLIDER_DATA_SIZE));
    }

    private ParticleColliderMenu(int containerId, Inventory playerInventory, ParticleColliderBlockEntity machine, ContainerData data) {
        super(ModMenus.PARTICLE_COLLIDER.get(), containerId, playerInventory, machine, data);
    }

    /** What the gauge shows. */
    public BeamSpeed particle() {
        return new BeamSpeed(data.get(DATA_SPEED), data.get(DATA_INSERTION), data.get(DATA_WAY));
    }

    private ParticleColliderBlockEntity ring() {
        return (ParticleColliderBlockEntity) machine;
    }

    @Override
    protected Component besideTheBar() {
        return BeamSpeed.text(particle().now());
    }

    /** What the gauge says when it is pointed at. */
    public List<Component> gaugeLines() {
        List<Component> lines = new ArrayList<>(particle().explained(ParticleColliderBlockEntity.sliderTop(ring().stop())));
        lines.add(Component.translatable("gui.actualgenerators.collider.unit").withStyle(ChatFormatting.GRAY));
        return lines;
    }

    // ------------------------------------------------------------------ how tall it is

    @Override
    public int windowHeight() {
        return MachineLayout.HEIGHT + TALLER;
    }

    @Override
    public MachineLayout.Box redstoneButton() {
        return super.redstoneButton().down(TALLER);
    }

    @Override
    public MachineLayout.Box energyFill() {
        return super.energyFill().taller(TALLER);
    }

    @Override
    public MachineLayout.Box rampFill() {
        return super.rampFill().down(TALLER);
    }

    // ------------------------------------------------------------------ the slider

    /** Where the slider stands, counted from nought. */
    public int step() {
        return data.get(DATA_STEP);
    }

    /** The step at the far right of it. */
    public int lastStep() {
        return Math.max(1, data.get(DATA_STEPS) - 1);
    }

    /** How fast the next lot collides, in TeV. */
    public long collidesAt() {
        if (held >= 0 && held != step()) {
            long[] stops = ring().stops();
            if (held < stops.length) {
                return stops[held];
            }
        }
        return huge(DATA_COLLIDES_AT);
    }

    /** Says where the knob is drawn: where the hand holds it, before the server has answered. */
    public void holds(int step) {
        held = step;
    }

    /** Whether a Collision Timer sets the speed: then no hand does. */
    public boolean isTimed() {
        return ring().timers() > 0;
    }

    public boolean canSet() {
        return formed() && !isTimed();
    }

    public static int speedButton(int step) {
        return BUTTON_SPEED + step;
    }

    public ParticleColliderBlockEntity.Foretold foretold() {
        ParticleColliderBlockEntity.Foretold[] all = ParticleColliderBlockEntity.Foretold.values();
        return all[Math.floorMod(data.get(DATA_FORETOLD), all.length)];
    }

    /** What everything that breaks up at this speed comes to; air for nothing. */
    private Item into() {
        return BuiltInRegistries.ITEM.byId(wide(DATA_INTO));
    }

    @Override
    public List<MachineLayout.Box> extraChrome() {
        if (!formed()) {
            return super.extraChrome();
        }
        List<MachineLayout.Box> boxes = new ArrayList<>(super.extraChrome());
        boxes.add(SPEED_SLIDER);
        return boxes;
    }

    /** With what comes out at a speed at which everything breaks up, as long as the ring does not say what it makes now. */
    @Override
    public List<Component> readoutLines() {
        List<Component> lines = super.readoutLines();
        if (formed() && foretold() == ParticleColliderBlockEntity.Foretold.BREAKS_UP && making() == null
                && note() == ChemicalPlantBlockEntity.Note.NONE) {
            lines.add(makes());
        }
        return lines;
    }

    private Component makes() {
        return Component.translatable("gui.actualgenerators.collider.makes", into().getDescription());
    }

    @Override
    public List<TextLine> textLines() {
        List<TextLine> lines = super.textLines();
        if (formed()) {
            lines.add(new TextLine(SPEED_NAME, muted(Component.translatable("gui.actualgenerators.collider.slider"))));
            lines.add(new TextLine(SPEED_DRAWS, muted(Component.translatable("gui.actualgenerators.collider.draws", new Numbers.Brief(huge(DATA_DRAWS)))), true));
            lines.add(new TextLine(SPEED_NUMBER, BeamSpeed.textAt(collidesAt())));
            lines.add(new TextLine(SPEED_TEV, muted(BeamSpeed.tev(collidesAt())), true));
            Component warning = warning();
            if (warning != null) {
                lines.add(new TextLine(SPEED_WARNING, warning));
            }
        }
        return lines;
    }

    /** The line under the slider: what nobody should find out by pressing on, else who sets the speed. */
    private @Nullable Component warning() {
        return switch (foretold()) {
            case BLACK_HOLE -> Component.translatable("gui.actualgenerators.collider.black_hole").withStyle(style -> style.withColor(HALT_COLOUR));
            case BREAKS_UP -> Component.translatable("gui.actualgenerators.collider.breaks_up").withStyle(style -> style.withColor(WAITS_COLOUR));
            case NONE -> isTimed() ? muted(Component.translatable("gui.actualgenerators.collider." + (ring().timers() > 1 ? "one_timer" : "timed"))) : null;
        };
    }

    private static Component muted(MutableComponent words) {
        return words.withStyle(style -> style.withColor(MUTED_COLOUR));
    }

    /** What the slider says when it is pointed at. */
    public List<Component> sliderLines() {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.actualgenerators.collider.at", BeamSpeed.collisionInFull(collidesAt())));
        switch (foretold()) {
            case BLACK_HOLE -> lines.add(ChemicalRecipe.blackHoleHint().withStyle(ChatFormatting.RED));
            case BREAKS_UP -> {
                lines.add(Component.translatable("gui.actualgenerators.collider.breaks_up.hint").withStyle(ChatFormatting.GOLD));
                lines.add(makes().copy().withStyle(ChatFormatting.GOLD));
            }
            case NONE -> {
            }
        }
        lines.add(Component.translatable("gui.actualgenerators.collider.draws.each", Numbers.grouped(wide(DATA_DRAWS_EACH)),
                Numbers.grouped(huge(DATA_DRAWS))).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("gui.actualgenerators.collider." + (isTimed() ? "timed.hint" : "slider.hint")).withStyle(ChatFormatting.GRAY));
        if (ring().timers() > 1) {
            lines.add(Component.translatable("gui.actualgenerators.collider.one_timer.hint").withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    /** With the speed what is there collides at, and why no black hole may open here. */
    @Override
    public MutableComponent haltHelp(Halt why) {
        return switch (why) {
            case TOO_SLOW, TOO_FAST, RING_TOO_SMALL -> Component.translatable(why.helpKey(), BeamSpeed.collision(haltNumber()));
            case NO_BLACK_HOLE -> ring().refused() == null ? super.haltHelp(why) : ring().refused().copy();
            default -> super.haltHelp(why);
        };
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        int step = id - BUTTON_SPEED;
        if (step >= 0 && step < MOST_STEPS) {
            if (!canSet() || step >= ring().stops().length) {
                return false;
            }
            ring().handledBy(player);
            ring().setStep(step);
            ring().turnedByHand();
            return true;
        }
        return super.clickMenuButton(player, id);
    }

    private static final class ColliderData extends PlantData<ParticleColliderBlockEntity> {
        private ColliderData(ParticleColliderBlockEntity machine) {
            super(machine, COLLIDER_DATA_SIZE);
        }

        @Override
        protected int own(int index) {
            return switch (index) {
                case DATA_SPEED -> machine.particle().now();
                case DATA_INSERTION -> machine.particle().insertion();
                case DATA_STEP -> machine.step();
                case DATA_STEPS -> machine.stops().length;
                case DATA_COLLIDES_AT, DATA_COLLIDES_AT + 1, DATA_COLLIDES_AT + 2, DATA_COLLIDES_AT + 3 ->
                        pieceOf(machine.collidesAt(), DATA_COLLIDES_AT, index);
                case DATA_DRAWS, DATA_DRAWS + 1, DATA_DRAWS + 2, DATA_DRAWS + 3 -> pieceOf(machine.energyAtTheSlider(), DATA_DRAWS, index);
                case DATA_DRAWS_EACH -> low(machine.energyFor(machine.collidesAt()));
                case DATA_DRAWS_EACH + 1 -> high(machine.energyFor(machine.collidesAt()));
                case DATA_FORETOLD -> machine.foretold().ordinal();
                case DATA_INTO -> low(BuiltInRegistries.ITEM.getId(machine.brokenUpInto().getItem()));
                case DATA_WAY -> machine.particle().way();
                case DATA_INTO + 1 -> high(BuiltInRegistries.ITEM.getId(machine.brokenUpInto().getItem()));
                default -> super.own(index);
            };
        }
    }
}
