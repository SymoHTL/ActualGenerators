package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.menu.TextWidth;
import dev.symo.actualgenerators.menu.WindowAnswer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** What is said over the hotbar is one line, which the game neither breaks nor shortens. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public class HotbarLineTests {
    /** The narrowest screen the automatic GUI scale makes of a common one: 2560 x 1440 at 6. */
    private static final int SCREEN = 426;
    /** Said there by an item in a hand, under the item's own name. */
    private static final Set<String> BY_ITEMS = Set.of("config_card.empty", "config_card.corner.too_big", "link_upgrade.on_pad", "link_upgrade.full",
            "unbound_link_card.taken", "tier_upgrade.lower", "tier_upgrade.refused", "tier_upgrade.installed", "tier_upgrade.installed.label",
            "upgrade.full", "upgrade.refused", "upgrade.installed");

    /** Mutation: any of them a few words longer. HAZARD: a line under a key that is named neither here nor {@code message.} is not measured. */
    @GameTest(template = "empty")
    public static void everyLineOverTheHotbarFitsTheScreen(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        Map<String, Map<String, String>> languages = MachineWindowText.languages();
        languages.forEach((language, lines) -> {
            Set<String> said = new TreeSet<>(Set.of("gui." + ActualGenerators.MODID + ".link.no_access", PadSnapshot.LOCKED_MESSAGE, PadSnapshot.TOO_BIG_MESSAGE));
            lines.keySet().stream().filter(key -> key.startsWith("message." + ActualGenerators.MODID + ".")
                    || key.startsWith("block." + ActualGenerators.MODID + ".annihilation_furnace.floor_")).forEach(said::add);
            BY_ITEMS.forEach(key -> said.add("item." + ActualGenerators.MODID + "." + key));
            Arrays.stream(WindowAnswer.values()).filter(answer -> answer != WindowAnswer.NONE)
                    .forEach(answer -> said.add(((TranslatableContents) answer.whole().getContents()).getKey()));
            if (said.size() < 60) {
                wrong.add("only " + said.size() + " lines were looked at in " + language);
            }
            for (String key : said) {
                String line = lines.getOrDefault(key, "").replaceAll("%(\\d\\$)?s", TextWidth.WIDEST_PAIRED_NUMBER);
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
}
