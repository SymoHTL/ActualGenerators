package dev.symo.actualgenerators.registry;

import dev.symo.actualgenerators.ActualGenerators;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.HashSet;
import java.util.Set;

/**
 * Every sound of the mod. The clips are written by {@code art/sounds/generate_sounds.py}, one file a
 * sound, named after it with a line for its dot.
 *
 * <p>Two kinds. A sound that goes ROUND is a machine at work: the server says it again every
 * {@link dev.symo.actualgenerators.machine.WorkSound#BEAT_TICKS} while the machine works, and the
 * client keeps one loop of it going ({@code client/MachineSounds}). A STRIKE is heard once.
 */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(Registries.SOUND_EVENT, ActualGenerators.MODID);

    private static final Set<ResourceLocation> ROUND = new HashSet<>();
    private static final Set<ResourceLocation> TOOL = new HashSet<>();
    /** In blocks, from the walls of a machine ({@code SoundPlace}). The game's own reach is sixteen. */
    private static final float FAR_REACH = 32.0F;
    /** What shakes the ground is heard before it is seen. */
    private static final float BOOM_REACH = 160.0F;

    public static final DeferredHolder<SoundEvent, SoundEvent> MACHINE_HUM = round("machine.hum");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRUSHER_WORK = round("crusher.work");
    public static final DeferredHolder<SoundEvent, SoundEvent> FURNACE_BREATH = round("furnace.breath");
    public static final DeferredHolder<SoundEvent, SoundEvent> TAP_STEAM = round("tap.steam");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRIC_FURNACE_WORK = round("electric_furnace.work");
    public static final DeferredHolder<SoundEvent, SoundEvent> PLANT_BUBBLE = round("plant.bubble");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHAMBER_WORK = round("chamber.work");
    public static final DeferredHolder<SoundEvent, SoundEvent> RIG_WORK = round("rig.work");
    public static final DeferredHolder<SoundEvent, SoundEvent> COLLIDER_BEAM = round("collider.beam");
    public static final DeferredHolder<SoundEvent, SoundEvent> TESLA_WORK = round("tesla.work");
    /** A black hole's, loose or in its cell: no machine but it is there all the time, as one that works is. */
    public static final DeferredHolder<SoundEvent, SoundEvent> HOLE_HUM = farRound("hole.hum");

    public static final DeferredHolder<SoundEvent, SoundEvent> MULTIBLOCK_FORMS = strike("multiblock.forms");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHAMBER_CRACK = strike("chamber.crack");
    public static final DeferredHolder<SoundEvent, SoundEvent> RIG_CLANK = strike("rig.clank");
    public static final DeferredHolder<SoundEvent, SoundEvent> COLLIDER_INSERT = farStrike("collider.insert");
    public static final DeferredHolder<SoundEvent, SoundEvent> COLLIDER_STRIKE = farStrike("collider.strike");
    public static final DeferredHolder<SoundEvent, SoundEvent> HOLE_BORN = heardOver("hole.born", BOOM_REACH);
    public static final DeferredHolder<SoundEvent, SoundEvent> HOLE_BREAKS_OUT = heardOver("hole.breaks_out", BOOM_REACH);
    public static final DeferredHolder<SoundEvent, SoundEvent> HOLE_ENDS = heardOver("hole.ends", BOOM_REACH);
    public static final DeferredHolder<SoundEvent, SoundEvent> HOLE_EATS = farStrike("hole.eats");
    public static final DeferredHolder<SoundEvent, SoundEvent> CELL_BUILDS = farStrike("cell.builds");
    public static final DeferredHolder<SoundEvent, SoundEvent> CELL_CRACKS = farStrike("cell.cracks");
    public static final DeferredHolder<SoundEvent, SoundEvent> CELL_PASSES = strike("cell.passes");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLINGSHOT_SHOT = strike("slingshot.shot");
    public static final DeferredHolder<SoundEvent, SoundEvent> PEBBLE_SPLITS = farStrike("pebble.splits");

    public static final DeferredHolder<SoundEvent, SoundEvent> TOOL_LINK = tool("tool.link");
    public static final DeferredHolder<SoundEvent, SoundEvent> TOOL_UNLINK = tool("tool.unlink");

    private ModSounds() {
    }

    public static void register(IEventBus modEventBus) {
        SOUND_EVENTS.register(modEventBus);
    }

    /** Whether a sound of ours is a machine at work, which goes round while it works. */
    public static boolean goesRound(ResourceLocation sound) {
        return ROUND.contains(sound);
    }

    /** Whether a sound of ours answers a player's press and is no machine's: the machine volume leaves it alone. */
    public static boolean answersAPress(ResourceLocation sound) {
        return TOOL.contains(sound);
    }

    /** The file of a sound, below {@code sounds/} and without its ending. */
    public static String file(ResourceLocation sound) {
        return sound.getPath().replace('.', '_');
    }

    /** The key of the line a player with subtitles on reads. */
    public static String subtitle(ResourceLocation sound) {
        return "subtitles." + sound.getNamespace() + "." + sound.getPath();
    }

    private static DeferredHolder<SoundEvent, SoundEvent> round(String name) {
        DeferredHolder<SoundEvent, SoundEvent> sound = strike(name);
        ROUND.add(sound.getId());
        return sound;
    }

    private static DeferredHolder<SoundEvent, SoundEvent> farRound(String name) {
        DeferredHolder<SoundEvent, SoundEvent> sound = farStrike(name);
        ROUND.add(sound.getId());
        return sound;
    }

    private static DeferredHolder<SoundEvent, SoundEvent> tool(String name) {
        DeferredHolder<SoundEvent, SoundEvent> sound = strike(name);
        TOOL.add(sound.getId());
        return sound;
    }

    /** How many blocks a sound is heard over, for its line in {@code sounds.json}: the client fades it out over as many as the server sends it. */
    public static int reach(SoundEvent sound) {
        return Math.round(sound.getRange(1.0F));
    }

    private static DeferredHolder<SoundEvent, SoundEvent> farStrike(String name) {
        return heardOver(name, FAR_REACH);
    }

    private static DeferredHolder<SoundEvent, SoundEvent> heardOver(String name, float blocks) {
        return SOUND_EVENTS.register(name, id -> SoundEvent.createFixedRangeEvent(id, blocks));
    }

    private static DeferredHolder<SoundEvent, SoundEvent> strike(String name) {
        return SOUND_EVENTS.register(name, SoundEvent::createVariableRangeEvent);
    }
}
