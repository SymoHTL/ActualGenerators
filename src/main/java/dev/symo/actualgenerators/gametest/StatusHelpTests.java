package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.menu.PumpMenu;
import dev.symo.actualgenerators.menu.TextWidth;
import dev.symo.actualgenerators.processing.BlastFurnace;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** What a machine that stands still tells its player to do, in every window and both languages. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public class StatusHelpTests {
    /** A tooltip line of ours goes on in the next after this many pixels; a remedy takes three at most. */
    static final int LONGEST = 3 * 200;
    private static final int LINES_WRITTEN = 40;

    /**
     * Every reason a machine can stand still for has a sentence that says what to do about it, in every machine's
     * window, at every setting of its redstone and its mode button, in both languages; and every sentence in the
     * language files is one some window says.
     */
    @GameTest(template = "platform", timeoutTicks = 100)
    public static void everyReasonSaysWhatToDo(GameTestHelper helper) {
        Map<String, Map<String, String>> languages = MachineWindowText.languages();
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        Map<String, Object[]> said = new TreeMap<>();
        List<String> windows = new ArrayList<>();
        MachineFrameworkTests.everyWindow(helper, player, windows, entity -> {
        }, (entity, name) -> {
            if (!(player.containerMenu instanceof MachineMenu<?> menu)) {
                return 0;
            }
            for (RedstoneMode redstone : RedstoneMode.values()) {
                menu.machine().setRedstoneMode(redstone);
                // The most modes a machine has is four: as many presses go once round.
                for (int press = 0; press < 4; press++) {
                    for (Halt why : Halt.values()) {
                        if (why != Halt.NONE) {
                            TranslatableContents words = (TranslatableContents) menu.haltHelp(why).getContents();
                            said.put(words.getKey(), words.getArgs());
                        }
                    }
                    if (menu.hasModeButton()) {
                        menu.clickMenuButton(player, menu.modePress(false));
                    } else if (menu.machine() instanceof BlastFurnace furnace) {
                        // Its button is there once it stands, which none does in this walk.
                        furnace.setMode(furnace.mode().other());
                    }
                }
            }
            return 1;
        });
        player.closeContainer();
        // Said over a pool it has looked at alone: PumpTests.aPoolThatShrankIsNotEndlessForEver has the window say it.
        TranslatableContents pool = (TranslatableContents) PumpMenu.poolHelp(10_000).getContents();
        said.put(pool.getKey(), pool.getArgs());
        List<String> wrong = new ArrayList<>();
        languages.forEach((language, lines) -> {
            said.forEach((key, numbers) -> {
                String line = lines.getOrDefault(key, "");
                for (Object ignored : numbers) {
                    line = line.replaceFirst("%s", "1,000,000");
                }
                if (line.isBlank()) {
                    wrong.add(language + " has no " + key);
                } else if (!line.endsWith(".") || line.contains("%") || TextWidth.width(line) > LONGEST) {
                    wrong.add(language + " " + key + " is no short sentence: " + line);
                }
            });
            lines.keySet().stream().filter(key -> key.startsWith("gui.actualgenerators.halt.") && key.contains(".help"))
                    .filter(key -> !said.containsKey(key)).forEach(key -> wrong.add(language + " " + key + " is said by no window"));
        });
        helper.assertTrue(languages.size() >= 2 && windows.size() >= 20 && said.size() >= LINES_WRITTEN,
                "the walk: " + languages.size() + " languages, " + windows.size() + " windows, " + said.size() + " sentences");
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " reasons do not say what to do: "
                + wrong.subList(0, Math.min(6, wrong.size())));
        helper.succeed();
    }
}
