package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.item.ConfigCardItem;
import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.item.PadArea;
import dev.symo.actualgenerators.item.UpgradeItem;
import dev.symo.actualgenerators.item.gear.Gear;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.item.gear.GearModuleItem;
import dev.symo.actualgenerators.item.gear.GearModules;
import dev.symo.actualgenerators.logistics.CardLink;
import dev.symo.actualgenerators.logistics.MachineRun;
import dev.symo.actualgenerators.logistics.PadRun;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockItem;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.menu.CostText;
import dev.symo.actualgenerators.menu.MachineCardWindowText;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.menu.PadAreaWindowText;
import dev.symo.actualgenerators.menu.TextWidth;
import dev.symo.actualgenerators.menu.WindowAnswer;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.StoreAddOn;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import dev.symo.actualgenerators.storage.CrateBlockEntity;
import dev.symo.actualgenerators.storage.ItemFamily;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** What is said over the hotbar is one line, which the game neither breaks nor shortens. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public class HotbarLineTests {
    private static final int SCREEN = MachineLayout.NARROWEST_SCREEN;
    /** The end of a key that is said of one thing. */
    private static final String ONE = ".one";
    /** Said there by an item in a hand, under the item's own name. */
    private static final Set<String> BY_ITEMS = Set.of("config_card.empty", "config_card.corner.too_big", "link_upgrade.on_pad", "link_upgrade.full",
            "unbound_link_card.taken", "tier_upgrade.lower", "tier_upgrade.refused", "tier_upgrade.installed", "tier_upgrade.installed.label",
            "upgrade.full", "upgrade.refused", "upgrade.installed", "filter.took", "filter.pad_has_none", "filter.took_nothing", "filter.full", "filter.has_all", "filter.too_heavy",
            "thermal_probe.none", "thermal_probe.pocket", "config_card.pad.copied", "config_card.pad.machine", "config_card.corner", "config_card.corners.cleared",
            "config_card.cleared", "config_card.unlinked");

    private static final Supplier<Stream<Component>> GEAR = items(Gear.class::isInstance);
    private static final Supplier<Stream<Component>> CRYSTAL = items(FluxCrystalItem.class::isInstance);
    private static final Supplier<Stream<Component>> MODULE = items(GearModuleItem.class::isInstance);
    private static final Supplier<Stream<Component>> UPGRADE = items(UpgradeItem.class::isInstance);
    private static final Supplier<Stream<Component>> HATCH = items(HatchBlockItem.class::isInstance);
    private static final Supplier<Stream<Component>> CONTROLLER = items(item -> item instanceof BlockItem block && block.getBlock() instanceof MultiblockControllerBlock);
    private static final Supplier<Stream<Component>> TIER = () -> Arrays.stream(MachineTier.values()).map(MachineTier::displayName);
    private static final Supplier<Stream<Component>> BLOCK = items(BlockItem.class::isInstance);
    private static final Supplier<Stream<Component>> PLACE = () -> Stream.of(Component.literal(Numbers.place(-88_888, -88, -88_888)));
    /** Where a line has a name in it and not a number, whose names those are, place by place: the longest of ours is measured. */
    private static final Map<String, List<Supplier<Stream<Component>>>> NAMES = Map.ofEntries(
            Map.entry("message.actualgenerators.black_hole.another", List.of(PLACE)),
            Map.entry("message.actualgenerators.black_hole.protected", List.of(PLACE)),
            Map.entry("message.actualgenerators.containment_cell.in_the_way", List.of(BLOCK, PLACE)),
            Map.entry("message.actualgenerators.containment_cell.protected", List.of(PLACE)),
            Map.entry("message.actualgenerators.containment_cell.outside", List.of(PLACE)),
            Map.entry("message.actualgenerators.gear.empty", List.of(GEAR)),
            Map.entry("message.actualgenerators.gear.low", List.of(GEAR)),
            Map.entry("message.actualgenerators.gear.no_crystal", List.of(GEAR)),
            Map.entry("message.actualgenerators.gear.too_little", List.of(GEAR)),
            Map.entry("message.actualgenerators.gear.module.full", List.of(GEAR)),
            Map.entry("message.actualgenerators.gear.module.next_slot", List.of(CRYSTAL)),
            Map.entry("message.actualgenerators.gear.module.other", List.of(MODULE)),
            Map.entry("message.actualgenerators.gear.module.twice", List.of(MODULE)),
            Map.entry("message.actualgenerators.hatch.not_here", List.of(CONTROLLER)),
            Map.entry("message.actualgenerators.hatch.not_this_kind", List.of(HATCH)),
            Map.entry("message.actualgenerators.crate.holds", List.of(items(item -> true))),
            Map.entry("message.actualgenerators.add_on.spare", List.of(() -> Arrays.stream(StoreAddOn.values()).map(StoreAddOn::title))),
            Map.entry("item.actualgenerators.tier_upgrade.lower", List.of(TIER)),
            Map.entry("item.actualgenerators.tier_upgrade.installed", List.of(TIER)),
            Map.entry("item.actualgenerators.tier_upgrade.installed.label", List.of(TIER)),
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
            lines.keySet().stream().filter(key -> key.startsWith("message." + ActualGenerators.MODID + ".")).forEach(said::add);
            BY_ITEMS.forEach(key -> said.add("item." + ActualGenerators.MODID + "." + key));
            Arrays.stream(WindowAnswer.values()).filter(answer -> answer != WindowAnswer.NONE)
                    .forEach(answer -> said.add(((TranslatableContents) answer.whole().getContents()).getKey()));
            // What is said of one thing alone, where that is another line.
            said.addAll(said.stream().map(key -> key + ONE).filter(lines::containsKey).toList());
            if (said.size() < 60) {
                wrong.add("only " + said.size() + " lines were looked at in " + language);
            }
            for (String key : said) {
                String line = filled(lines.getOrDefault(key, ""), NAMES.getOrDefault(key.endsWith(ONE) ? key.substring(0, key.length() - ONE.length()) : key, List.of()), lines);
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
            Arrays.stream(GearModule.values()).filter(other -> GearModules.areAgainst(module, other))
                    .forEach(other -> said.add(Component.translatable("message.actualgenerators.gear.module.against",
                            ModItems.gearModule(module).get().getDescription(), ModItems.gearModule(other).get().getDescription())));
        }
        // Everything of ours that comes in more than one form, as a Crate names it.
        List<ItemFamily> kinds = ModItems.ITEMS.getEntries().stream().map(item -> ItemFamily.of(helper.getLevel(), new ItemStack(item.get())))
                .filter(kind -> kind.forms().size() > 1 && kind.forms().stream().allMatch(HotbarLineTests::isOurs)).distinct().toList();
        helper.assertTrue(kinds.stream().anyMatch(kind -> kind.forms().size() == 3) && kinds.stream().anyMatch(kind -> kind.forms().size() == 2),
                "kinds of two and of three forms among " + kinds.size());
        for (ItemFamily kind : kinds) {
            said.add(CrateBlockEntity.takesOnly(kind));
            // As many small ones beside the large ones as a Crate can have that was counted in them: one less than make another.
            said.add(Component.translatable("message.actualgenerators.crate.holds_odd", kind.forms().get(kind.main()).getHoverName(),
                    Numbers.sent(65_536), Numbers.sent(8), kind.forms().getFirst().getHoverName()));
        }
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
        for (PadRun.End end : List.of(PadRun.End.DONE, PadRun.End.LEFT)) {
            // One press sets up 4,096 machines at the most.
            said.add(ConfigCardItem.overTheHotbar(MachineCardWindowText.told(new MachineRun.Tally(end, 4_096, 4_096, 4_096, 4_096, 4_096))));
            said.add(ConfigCardItem.overTheHotbar(MachineCardWindowText.told(new MachineRun.Tally(end, 0, 0, 4_096, 4_096, 4_096))));
            said.add(ConfigCardItem.overTheHotbar(MachineCardWindowText.told(new MachineRun.Tally(end, 4_096, 0, 0, 0, 4_096))));
        }
        said.add(MachineCardWindowText.notHere());
        said.addAll(MachineCardTests.copies());
        List.of("ae2", "refinedstorage").forEach(system -> said.add(CostText.linked(new CardLink(system, GlobalPos.of(Level.OVERWORLD, BlockPos.ZERO)))));
        // A line of blocks as long as one box may be, and the largest box, and one over that.
        for (BlockPos last : List.of(new BlockPos(0, 0, 0), new BlockPos(2_047, 15, 0), new BlockPos(31, 31, 31), new BlockPos(29_999, 383, 29_999))) {
            said.add(PadAreaWindowText.aimedAt(new PadArea(Level.OVERWORLD, BlockPos.ZERO, Optional.empty()), last));
        }
        List<String> wrong = new ArrayList<>();
        MachineWindowText.languages().forEach((language, lines) -> said.forEach(line -> {
            String written = TextWidth.asWritten(line, lines);
            if (TextWidth.width(written) > SCREEN) {
                wrong.add(language + ", " + TextWidth.width(written) + " wide: " + written);
            }
        }));
        helper.assertTrue(said.size() > 20, "only " + said.size() + " lines were put together");
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " lines over the hotbar leave the screen: " + wrong.subList(0, Math.min(6, wrong.size())));
        helper.succeed();
    }

    private static boolean isOurs(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(ActualGenerators.MODID);
    }

    private static Supplier<Stream<Component>> items(Predicate<Item> which) {
        return () -> ModItems.ITEMS.getEntries().stream().map(item -> (Item) item.get()).filter(which).map(Item::getDescription);
    }

    private static String filled(String line, List<Supplier<Stream<Component>>> names, Map<String, String> lines) {
        Matcher places = Pattern.compile("%(?:(\\d)\\$)?s").matcher(line);
        StringBuilder out = new StringBuilder();
        int next = 0;
        while (places.find()) {
            int place = places.group(1) == null ? next++ : Integer.parseInt(places.group(1)) - 1;
            String what = place >= names.size() ? TextWidth.WIDEST_PAIRED_NUMBER : names.get(place).get()
                    .map(name -> TextWidth.asWritten(name, lines)).max(Comparator.comparingInt(TextWidth::width)).orElseThrow();
            places.appendReplacement(out, Matcher.quoteReplacement(what));
        }
        return places.appendTail(out).toString();
    }
}
