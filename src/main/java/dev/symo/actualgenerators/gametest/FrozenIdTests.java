package dev.symo.actualgenerators.gametest;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ClientConfig;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.item.gear.Gear;
import dev.symo.actualgenerators.item.gear.GearModule;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * What a world keeps of the mod by name stays there: every id of ours in every registry (blocks,
 * items, fluids, block entities, menus, recipe types, data components, attachments, anything
 * registered under {@code actualgenerators}) and every value of every block state property of
 * ours. A saved chunk names its blocks and their states, a saved stack its item and its
 * components; an id that is gone takes what a player built or held with it, without a word.
 * And every key of our two config files with the type of its value: a file that exists is read
 * as it is, a key the code no longer has stays in it, and a key defined again under that name, or
 * with another type, reads the old value or loses it ({@code knowledge/stale-server-config.md}).
 * So a key no longer used stays defined, its comment saying it does nothing.
 * And the number of every value a world keeps by number ({@link #SAVED_BY_NUMBER}): one put before
 * another gives every pad, side and switch of a world the setting of its neighbor in the list, and
 * no key is gone.
 * Ids and save formats are frozen from the pack world's first day.
 * The list is {@code frozen-ids.txt} in the project; a line that is no longer registered is
 * red, and so is an id registered without a line, so a new id goes into the list in the same
 * commit and a removed one shows as a deleted line in its diff.
 * What went with a whole block before the first release stands in {@code frozen-retired.txt} and never comes back under its name.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class FrozenIdTests {
    private static final String EMPTY = "empty";
    private static final String LIST = "actualgenerators.frozenIds";
    private static final String WRITE = "actualgenerators.writeFrozenIds";
    private static final int SHOWN = 25;
    /** The enums a save or a config list holds by the place of the value, with what the list calls them. */
    private static final Map<String, String> SAVED_BY_NUMBER = Map.ofEntries(
            Map.entry("item.gear.SuitLook", "suit_look"),
            Map.entry("item.gear.TuningDrillItem$Mode", "drill_mode"),
            Map.entry("logistics.Distribution", "pad_spread"),
            Map.entry("logistics.SignalSource", "pad_signal_source"),
            Map.entry("machine.IoMode", "side_mode"),
            Map.entry("machine.MachineTier", "tier"),
            Map.entry("machine.RedstoneMode", "redstone_mode"),
            Map.entry("machine.RelativeSide", "side"),
            Map.entry("machine.TransferKind", "transfer_kind"),
            Map.entry("machine.UpgradeType", "upgrade_slot"),
            Map.entry("machine.multiblock.HatchSignal", "hatch_signal"),
            Map.entry("machine.multiblock.MultiblockControllerBlockEntity$Extent", "preview_size"));
    /** Every other enum of ours: in no save at all, or there by its name. What reads it by number is a button, a packet or a probe. */
    private static final Set<String> NOT_SAVED_BY_NUMBER = Set.of(
            "generator.TeslaArrayBlockEntity$SeedMode", "generator.TeslaShape$Part", "hole.Catching$Came", "hole.CellShape$Part",
            "hole.PebbleFlight$Goes", "network.HoleEventPayload$Kind", "item.gear.ArcCutterItem$Cut", "item.gear.Gait", "item.gear.GearCost",
            "item.gear.GearModule", "item.gear.GearModule$Host", "item.gear.Replanting$Tree", "item.gear.Uplink$State", "menu.GearMenu$Slider",
            "logistics.FilterContents$Kind", "logistics.FilterTerms$Enchanted", "logistics.LinkedSystems$Reach", "logistics.MachineRun$Went",
            "logistics.MachineSurvey$Whose", "logistics.PadAction", "machine.CardPart", "menu.MachineCardMenu$CardNetwork",
            "logistics.PadLook$Corners", "logistics.PadRun$End", "logistics.PadRun$Job", "logistics.PadRun$Went",
            "logistics.PadSites$Spot", "logistics.PatternPlan$Fit", "logistics.Sharing", "logistics.StandingPads$Why",
            "machine.AsPlayer$Break", "machine.Halt", "machine.MachineSummary$Bar", "machine.multiblock.CoilPiece",
            "machine.multiblock.HatchDirection", "machine.multiblock.HatchKind",
            "machine.multiblock.MultiblockControllerBlockEntity$Requirement",
            "machine.multiblock.MultiblockControllerBlockEntity$Walk", "menu.BoxLeft", "menu.DepotMenu$Refusal",
            "menu.DepotMenu$Take", "menu.FilterMenu$Way", "menu.FilterTermsLayout$Term", "menu.LogicPadMenu$Held", "menu.LogicPadMenu$Part",
            "menu.NetworkOverviewMenu$Tab", "menu.PadWindowText$Align", "menu.PadWindowText$Tone",
            "menu.StatisticsMenu$Page", "menu.WhatFits", "menu.WindowAnswer", "processing.BeamNews$What", "processing.BlastMode",
            "processing.ChemicalPlantBlockEntity$Note", "processing.DrillingRigBlockEntity$MapState",
            "processing.ParticleColliderBlockEntity$Foretold",
            "processing.PlantShape$Part", "recipe.Calculator$Act", "recipe.Calculator$Tab", "recipe.ChemicalRecipe$Kind",
            "recipe.ChemicalRecipe$Outcome",
            "registry.ModOres$Pick", "stats.Range", "storage.CraftingGrid$State", "storage.StorageRing", "storage.StoreAddOn", "world.FluidSource$Taken",
            "world.SearchingMachineBlockEntity$Outcome");
    private static final String HEADER = """
            # Every id of Actual Generators a world keeps by name: one line a registered id
            # ("<registry> <id>"), one a value of a block state property ("state <block> <property>=<value>")
            # one a config key with its type ("config <server|client> <path> <type>") and one a value that is saved
            # by its number ("number <what> <number> <value>"): a new value goes behind the last. "word <enum> <word>" is
            # a value that is saved by a word of its own.
            # Checked by gametest/FrozenIdTests on every gametest run; written by
            # ./gradlew runGameTestServer -Pwriteids (a run that writes fails, since it checked nothing).
            # From the day the pack world is made a line here is never deleted: the id stays registered.
            """;

    private FrozenIdTests() {
    }

    /**
     * A new enum says here whether a save has it by its number: unsaid, its places would be frozen by nobody. Asked of every enum
     * and not only of one with a method for it: a save reads {@code values()[number]} or an array the enum gives the places to as well.
     */
    @GameTest(template = EMPTY)
    public static void everyEnumSaysWhetherAWorldKeepsItsNumber(GameTestHelper helper) {
        Map<String, Class<?>> enums = WireFormTests.enums();
        List<String> unsaid = new ArrayList<>(enums.keySet());
        unsaid.removeAll(SAVED_BY_NUMBER.keySet());
        unsaid.removeAll(NOT_SAVED_BY_NUMBER);
        List<String> gone = new ArrayList<>(SAVED_BY_NUMBER.keySet());
        gone.addAll(NOT_SAVED_BY_NUMBER);
        gone.removeAll(enums.keySet());
        helper.assertTrue(unsaid.isEmpty() && gone.isEmpty(), "FrozenIdTests does not say whether a save has the number of: "
                + unsaid + "; said of an enum that is not there: " + gone);
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void everyIdAWorldKeepsIsInTheFrozenListAndStillRegistered(GameTestHelper helper) {
        String path = System.getProperty(LIST);
        if (path == null) {
            throw new GameTestAssertException("no -D" + LIST + ": the frozen list was not read, so nothing was checked");
        }
        Path file = Path.of(path);
        SortedSet<String> now = registered();
        if (Boolean.getBoolean(WRITE)) {
            try {
                Files.writeString(file, HEADER + String.join("\n", now) + "\n", StandardCharsets.UTF_8);
            } catch (IOException failed) {
                throw new GameTestAssertException("could not write " + file + ": " + failed);
            }
            throw new GameTestAssertException("wrote " + now.size() + " lines to " + file
                    + "; a run that writes the list checks nothing");
        }
        SortedSet<String> frozen = new TreeSet<>();
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                String trimmed = line.strip();
                if (!trimmed.isEmpty() && !trimmed.startsWith("#")) {
                    frozen.add(trimmed);
                }
            }
        } catch (IOException failed) {
            throw new GameTestAssertException("could not read " + file + ": " + failed);
        }
        if (frozen.isEmpty()) {
            throw new GameTestAssertException(file + " lists nothing, so nothing was checked");
        }
        List<String> gone = new ArrayList<>(frozen);
        gone.removeAll(now);
        List<String> unlisted = new ArrayList<>(now);
        unlisted.removeAll(frozen);
        List<String> wrong = new ArrayList<>();
        if (!gone.isEmpty()) {
            wrong.add(gone.size() + " lines of the frozen list are no longer registered or defined, and a world that"
                    + " has them loses them: " + shown(gone));
        }
        if (!unlisted.isEmpty()) {
            wrong.add(unlisted.size() + " lines are registered or defined but not in frozen-ids.txt; add them in the same commit: "
                    + shown(unlisted));
        }
        List<String> back = new ArrayList<>(retired());
        back.retainAll(now);
        if (!back.isEmpty()) {
            wrong.add(back.size() + " lines of frozen-retired.txt are registered or defined again, and an older world reads its old values for them: "
                    + shown(back));
        }
        if (!wrong.isEmpty()) {
            throw new GameTestAssertException(String.join(" | ", wrong));
        }
        helper.succeed();
    }

    /** The lines that left the frozen lists with a whole block. */
    static SortedSet<String> retired() {
        Path file = Path.of(System.getProperty(LIST)).resolveSibling("frozen-retired.txt");
        try {
            SortedSet<String> lines = new TreeSet<>();
            Files.readAllLines(file, StandardCharsets.UTF_8).stream().map(String::strip).filter(line -> !line.isEmpty() && !line.startsWith("#"))
                    .forEach(lines::add);
            return lines;
        } catch (IOException failed) {
            throw new GameTestAssertException("could not read " + file + ": " + failed);
        }
    }

    /** Every id of ours in every built-in registry, and every value of every state property of our blocks. */
    static SortedSet<String> registered() {
        SortedSet<String> lines = new TreeSet<>();
        for (Registry<?> registry : BuiltInRegistries.REGISTRY) {
            String kind = registry.key().location().toString();
            for (ResourceLocation id : registry.keySet()) {
                if (id.getNamespace().equals(ActualGenerators.MODID)) {
                    lines.add(kind + " " + id);
                }
            }
        }
        for (Block block : BuiltInRegistries.BLOCK) {
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
            if (!id.getNamespace().equals(ActualGenerators.MODID)) {
                continue;
            }
            for (Property<?> property : block.getStateDefinition().getProperties()) {
                values(lines, "state " + id + " ", property);
            }
        }
        configKeys(lines, "config server ", ServerConfig.SPEC.getSpec());
        configKeys(lines, "config client ", ClientConfig.SPEC.getSpec());
        numbers(lines);
        return lines;
    }

    /** Every value that is saved by its number or by a word of its own, and the slot and switch each module has in its tool or suit piece. */
    private static void numbers(SortedSet<String> lines) {
        Map<String, Class<?>> enums = WireFormTests.enums();
        SAVED_BY_NUMBER.forEach((type, what) -> {
            for (Object value : enums.get(type).getEnumConstants()) {
                lines.add("number " + what + " " + ((Enum<?>) value).ordinal() + " " + ((Enum<?>) value).name());
            }
        });
        enums.forEach((name, type) -> {
            for (Object value : type.getEnumConstants()) {
                if (value instanceof StringRepresentable word) {
                    lines.add("word " + name + " " + word.getSerializedName());
                }
            }
        });
        for (Item item : BuiltInRegistries.ITEM) {
            if (item instanceof Gear gear) {
                List<GearModule> switches = GearModule.switchesOf(gear.host());
                for (GearModule module : switches) {
                    lines.add("number modules/" + BuiltInRegistries.ITEM.getKey(item).getPath() + " " + switches.indexOf(module) + " " + module.name());
                }
            }
        }
    }

    /** Every key under {@code level}, by its dotted path, with the type of its default. */
    private static void configKeys(SortedSet<String> lines, String prefix, UnmodifiableConfig level) {
        for (Map.Entry<String, Object> entry : level.valueMap().entrySet()) {
            if (entry.getValue() instanceof ModConfigSpec.ValueSpec spec) {
                lines.add(prefix + entry.getKey() + " " + typeOf(spec.getDefault()));
            } else if (entry.getValue() instanceof UnmodifiableConfig section) {
                configKeys(lines, prefix + entry.getKey() + ".", section);
            }
        }
    }

    private static String typeOf(Object value) {
        return switch (value) {
            case Integer ignored -> "int";
            case Long ignored -> "long";
            case Double ignored -> "double";
            case Boolean ignored -> "boolean";
            case String ignored -> "string";
            case List<?> ignored -> "list";
            case Enum<?> constant -> "enum " + constant.getDeclaringClass().getSimpleName();
            default -> value.getClass().getSimpleName().toLowerCase(Locale.ROOT);
        };
    }

    private static <T extends Comparable<T>> void values(SortedSet<String> lines, String prefix, Property<T> property) {
        for (T value : property.getPossibleValues()) {
            lines.add(prefix + property.getName() + "=" + property.getName(value));
        }
    }

    private static String shown(List<String> lines) {
        List<String> head = lines.subList(0, Math.min(SHOWN, lines.size()));
        return String.join("; ", head) + (lines.size() > SHOWN ? "; and " + (lines.size() - SHOWN) + " more" : "");
    }
}
