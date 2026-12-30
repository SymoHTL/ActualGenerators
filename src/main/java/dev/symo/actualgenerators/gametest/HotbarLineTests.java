package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.ConfigCardItem;
import dev.symo.actualgenerators.item.Fits;
import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.item.UpgradeItem;
import dev.symo.actualgenerators.item.gear.Gear;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.item.gear.GearModuleItem;
import dev.symo.actualgenerators.logistics.PadRun;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockItem;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.menu.TextWidth;
import dev.symo.actualgenerators.menu.WindowAnswer;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What is said over the hotbar is one line, which the game neither breaks nor shortens. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public class HotbarLineTests {
    /** The narrowest screen the automatic GUI scale makes of a common one: 2560 x 1440 at 6. */
    private static final int SCREEN = 426;
    /** Said there by an item in a hand, under the item's own name. */
    private static final Set<String> BY_ITEMS = Set.of("config_card.empty", "config_card.corner.too_big", "link_upgrade.on_pad", "link_upgrade.full",
            "unbound_link_card.taken", "tier_upgrade.lower", "tier_upgrade.refused", "tier_upgrade.installed", "tier_upgrade.installed.label",
            "upgrade.full", "upgrade.refused", "upgrade.installed", "filter.took", "filter.pad_has_none", "filter.took_nothing", "filter.full", "filter.has_all", "filter.too_heavy",
            "thermal_probe.none", "thermal_probe.pocket", "config_card.pad.copied", "config_card.pad.machine");

    private static final Predicate<Item> GEAR = Gear.class::isInstance;
    private static final Predicate<Item> CRYSTAL = FluxCrystalItem.class::isInstance;
    private static final Predicate<Item> MODULE = GearModuleItem.class::isInstance;
    private static final Predicate<Item> UPGRADE = UpgradeItem.class::isInstance;
    private static final Predicate<Item> HATCH = HatchBlockItem.class::isInstance;
    private static final Predicate<Item> CONTROLLER = item -> item instanceof BlockItem block && block.getBlock() instanceof MultiblockControllerBlock;
    /** Where a line has a name in it and not a number, whose names those are, place by place: the longest of ours is measured. */
    private static final Map<String, List<Predicate<Item>>> NAMES = Map.ofEntries(
            Map.entry("message.actualgenerators.gear.empty", List.of(GEAR)),
            Map.entry("message.actualgenerators.gear.low", List.of(GEAR)),
            Map.entry("message.actualgenerators.gear.no_crystal", List.of(GEAR)),
            Map.entry("message.actualgenerators.gear.too_little", List.of(GEAR)),
            Map.entry("message.actualgenerators.gear.module.against", List.of(MODULE, MODULE)),
            Map.entry("message.actualgenerators.gear.module.full", List.of(GEAR)),
            Map.entry("message.actualgenerators.gear.module.next_slot", List.of(GEAR, CRYSTAL)),
            Map.entry("message.actualgenerators.gear.module.other", List.of(GEAR)),
            Map.entry("message.actualgenerators.gear.module.twice", List.of(MODULE)),
            Map.entry("message.actualgenerators.hatch.not_here", List.of(CONTROLLER)),
            Map.entry("message.actualgenerators.hatch.not_this_kind", List.of(CONTROLLER, HATCH)),
            Map.entry("message.actualgenerators.crate.holds", List.of(item -> true)),
            Map.entry("item.actualgenerators.upgrade.installed", List.of(UPGRADE)));

    /**
     * Every line of ours, with the longest number or the longest name of ours in each place. Mutation: any of them a few words
     * longer. HAZARD: a line under a key that is named neither here nor {@code message.} is not measured, and another mod's
     * name, or one out of an anvil, may be as long as it likes.
     */
    @GameTest(template = "empty")
    public static void everyLineOverTheHotbarFitsTheScreen(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        Map<String, Map<String, String>> languages = MachineWindowText.languages();
        languages.forEach((language, lines) -> {
            Set<String> said = new TreeSet<>(Set.of("gui." + ActualGenerators.MODID + ".link.no_access",
                    "gui." + ActualGenerators.MODID + ".gear.module.slot", PadSnapshot.LOCKED_MESSAGE, PadSnapshot.TOO_BIG_MESSAGE));
            lines.keySet().stream().filter(key -> key.startsWith("message." + ActualGenerators.MODID + ".")
                    || key.startsWith("block." + ActualGenerators.MODID + ".annihilation_furnace.floor_")).forEach(said::add);
            BY_ITEMS.forEach(key -> said.add("item." + ActualGenerators.MODID + "." + key));
            Arrays.stream(WindowAnswer.values()).filter(answer -> answer != WindowAnswer.NONE)
                    .forEach(answer -> said.add(((TranslatableContents) answer.whole().getContents()).getKey()));
            if (said.size() < 60) {
                wrong.add("only " + said.size() + " lines were looked at in " + language);
            }
            for (String key : said) {
                String line = filled(lines.getOrDefault(key, ""), NAMES.getOrDefault(key, List.of()), lines);
                int width = TextWidth.width(line);
                if (line.isBlank() || width > SCREEN) {
                    wrong.add(language + " " + key + " is " + width + " wide: " + line);
                }
            }
        });
        helper.assertTrue(languages.size() >= 2, "only " + languages.size() + " languages");
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " lines over the hotbar leave the screen: " + wrong.subList(0, Math.min(6, wrong.size())));
        helper.succeed();
    }

    /** What is put together out of names or facts is measured whole. */
    @GameTest(template = "empty")
    public static void whatIsJoinedOverTheHotbarFitsToo(GameTestHelper helper) {
        List<Component> said = new ArrayList<>();
        for (GearModule module : GearModule.values()) {
            said.add(Component.translatable("message.actualgenerators.gear.module.other", Fits.names(module.into())));
        }
        // Every ore of ours in its three forms, as a Crate names them.
        ModItems.ITEMS.getEntries().stream().filter(item -> item.getId().getPath().endsWith("_ingot")).forEach(ingot -> {
            String metal = ingot.getId().getPath().replace("_ingot", "");
            List<Component> forms = new ArrayList<>();
            for (String form : List.of(metal + "_ingot", metal + "_block", metal + "_nugget")) {
                ModItems.ITEMS.getEntries().stream().filter(item -> item.getId().getPath().equals(form)).forEach(item -> forms.add(item.get().getDescription()));
            }
            said.add(Component.translatable("message.actualgenerators.crate.another_kind", ComponentUtils.formatList(forms, form -> form)));
        });
        int many = 88_888;
        said.add(ConfigCardItem.overTheHotbar(ConfigCardItem.pasted(new PadSnapshot.Applied(many, many, many, false), many, many)));
        // One paste goes over 256 pads and says so where there are more.
        said.add(ConfigCardItem.overTheHotbar(ConfigCardItem.pasted(new PadSnapshot.Applied(256, 256, 256, false), 256, 256, true)));
        for (PadRun.Job job : PadRun.Job.values()) {
            for (PadRun.End end : PadRun.End.values()) {
                said.add(ConfigCardItem.overTheHotbar(ConfigCardItem.told(new PadRun.Tally(job, end, many, many, many, many, many, many,
                        new ItemStack(ModItems.LOGIC_PAD.get())))));
            }
        }
        List<String> wrong = new ArrayList<>();
        MachineWindowText.languages().forEach((language, lines) -> said.forEach(line -> {
            String written = TextWidth.asWritten(line, lines);
            if (TextWidth.width(written) > SCREEN) {
                wrong.add(language + ", " + TextWidth.width(written) + " wide: " + written);
            }
        }));
        helper.assertTrue(said.size() > 25, "only " + said.size() + " lines were put together");
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " lines over the hotbar leave the screen: " + wrong.subList(0, Math.min(6, wrong.size())));
        helper.succeed();
    }

    private static String filled(String line, List<Predicate<Item>> names, Map<String, String> lines) {
        Matcher places = Pattern.compile("%(?:(\\d)\\$)?s").matcher(line);
        StringBuilder out = new StringBuilder();
        int next = 0;
        while (places.find()) {
            int place = places.group(1) == null ? next++ : Integer.parseInt(places.group(1)) - 1;
            String what = place >= names.size() ? TextWidth.WIDEST_PAIRED_NUMBER : ModItems.ITEMS.getEntries().stream().map(item -> (Item) item.get())
                    .filter(names.get(place)).map(item -> lines.getOrDefault(item.getDescriptionId(), "")).max(Comparator.comparingInt(TextWidth::width)).orElseThrow();
            places.appendReplacement(out, Matcher.quoteReplacement(what));
        }
        return places.appendTail(out).toString();
    }
}
