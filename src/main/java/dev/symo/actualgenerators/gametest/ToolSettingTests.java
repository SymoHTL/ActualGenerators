package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.gear.ArcCutterItem;
import dev.symo.actualgenerators.item.gear.TuningDrillItem;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.menu.GearMenu;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static dev.symo.actualgenerators.gametest.GearRigs.LEAD;
import static dev.symo.actualgenerators.gametest.GearRigs.LITHIUM;
import static dev.symo.actualgenerators.gametest.GearRigs.breakBlock;
import static dev.symo.actualgenerators.gametest.GearRigs.enchantment;
import static dev.symo.actualgenerators.gametest.GearRigs.fitted;
import static dev.symo.actualgenerators.gametest.GearRigs.full;
import static dev.symo.actualgenerators.gametest.GearRigs.stand;
import static dev.symo.actualgenerators.gametest.GearRigs.sweep;
import static dev.symo.actualgenerators.gametest.GearTests.aBlock;
import static dev.symo.actualgenerators.gametest.GearTests.charge;
import static dev.symo.actualgenerators.gametest.GearTests.drill;
import static dev.symo.actualgenerators.gametest.GearTests.fall;
import static dev.symo.actualgenerators.gametest.GearTests.gone;
import static dev.symo.actualgenerators.gametest.GearTests.holding;
import static dev.symo.actualgenerators.gametest.GearTests.tree;

/**
 * The settings of the tools and how they dig: whether the Arc Cutter fells a whole tree or cuts one log, and the
 * speed and mining level of the tools beside a Netherite pickaxe and axe with Efficiency V.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class ToolSettingTests {
    private static final String EMPTY = "empty";
    private static final String ARENA = "arena";
    private static final BlockPos FOOT = new BlockPos(4, 2, 4);

    private ToolSettingTests() {
    }

    private static ItemStack cutter(ArcCutterItem.Cut cut) {
        ItemStack cutter = fitted(ModItems.ARC_CUTTER.toStack(), full(LEAD));
        ArcCutterItem.setCut(cutter, cut);
        return cutter;
    }

    /** Set to one log it takes one, and pays for one, in survival and in creative; set to the whole tree a sneaking player still takes one. */
    @GameTest(template = ARENA)
    public static void aCutterSetToOneLogTakesOneLog(GameTestHelper helper) {
        for (ArcCutterItem.Cut cut : ArcCutterItem.Cut.values()) {
            for (GameType game : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
                for (boolean sneaks : new boolean[] {false, true}) {
                    String how = "set to " + cut + ", in " + game + (sneaks ? ", sneaking" : "");
                    tree(helper, FOOT);
                    ServerPlayer player = holding(helper, cutter(cut));
                    player.setGameMode(game);
                    stand(helper, player, new Vec3(4.5, 2, 6.5), FOOT);
                    player.setShiftKeyDown(sneaks);
                    long before = charge(player);
                    if (game == GameType.CREATIVE) {
                        player.gameMode.handleBlockBreakAction(helper.absolutePos(FOOT), ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,
                                Direction.SOUTH, 320, 0);
                    } else {
                        breakBlock(helper, player, FOOT);
                    }
                    fall(helper);
                    boolean whole = cut == ArcCutterItem.Cut.WHOLE_TREE && !sneaks;
                    int left = 45 - gone(helper, FOOT.offset(-1, 0, -1), FOOT.offset(1, 4, 1));
                    helper.assertValueEqual(left, whole ? 0 : 12, "logs and leaves left of thirteen, " + how);
                    helper.assertValueEqual(before - charge(player), game == GameType.CREATIVE ? 0L : (whole ? 4 : 1) * aBlock(LEAD), "FE for it, " + how);
                    sweep(helper);
                }
            }
        }
        helper.succeed();
    }

    /** Its window has a key for each, lights the one it is set to and names it beside the crystal; the tooltip says it too, and a save keeps it. */
    @GameTest(template = EMPTY)
    public static void theCuttersKeysSetWhatItFells(GameTestHelper helper) {
        ItemStack made = ModItems.ARC_CUTTER.toStack();
        helper.assertValueEqual(ArcCutterItem.cut(made), ArcCutterItem.Cut.WHOLE_TREE, "what a new cutter fells");
        ServerPlayer player = holding(helper, made.copy());
        GearMenu.open(player, player.getInventory().selected);
        for (ArcCutterItem.Cut cut : List.of(ArcCutterItem.Cut.ONE_LOG, ArcCutterItem.Cut.WHOLE_TREE)) {
            helper.assertTrue(player.containerMenu.clickMenuButton(player, GearMenu.BUTTON_CUT + cut.ordinal()), "the window takes the key for " + cut);
            ItemStack cutter = player.getMainHandItem();
            helper.assertValueEqual(ArcCutterItem.cut(cutter), cut, "what the cutter fells after a press");
            List<Component> window = ((GearMenu) player.containerMenu).lines().stream().map(line -> line.forms().getFirst().apply(Component.empty())).toList();
            helper.assertTrue(window.contains(cut.label()), "set to " + cut + " its window says " + window);
            List<Component> tooltip = new ArrayList<>();
            cutter.getItem().appendHoverText(cutter, Item.TooltipContext.of(helper.getLevel()), tooltip, TooltipFlag.NORMAL);
            helper.assertTrue(tooltip.toString().contains(cut.label().toString()), "set to " + cut + " its tooltip says " + tooltip);
            ItemStack back = OversizedStacks.read(OversizedStacks.write(cutter, helper.getLevel().registryAccess()), helper.getLevel().registryAccess());
            helper.assertValueEqual(ArcCutterItem.cut(back), cut, "what it fells after a save");
        }
        helper.assertTrue(!player.getMainHandItem().has(ModDataComponents.FELLS_TREES.get()) && ItemStack.isSameItemSameComponents(player.getMainHandItem(), made),
                "a cutter that is set back is as it was made: " + player.getMainHandItem().getComponentsPatch());
        helper.assertTrue(!player.containerMenu.clickMenuButton(player, GearMenu.BUTTON_CUT + ArcCutterItem.Cut.values().length), "there is no third key");
        helper.assertTrue(!player.containerMenu.clickMenuButton(player, GearMenu.BUTTON_MODE), "nor one of the drill's");
        helper.succeed();
    }

    /**
     * From the Lithium crystal on they beat Netherite with Efficiency V, dug with as a player digs, ours without an
     * enchantment.
     */
    @GameTest(template = EMPTY)
    public static void fromLithiumOnTheToolsBeatEfficiencyFive(GameTestHelper helper) {
        for (boolean wood : new boolean[] {false, true}) {
            BlockState block = (wood ? Blocks.OAK_LOG : Blocks.STONE).defaultBlockState();
            ItemStack netherite = new ItemStack(wood ? Items.NETHERITE_AXE : Items.NETHERITE_PICKAXE);
            netherite.enchant(enchantment(helper, Enchantments.EFFICIENCY), 5);
            float best = digs(helper, netherite, block);
            helper.assertValueEqual(best, 35.0F, "how fast " + netherite + " with Efficiency V digs");
            List<Float> ours = IntStream.range(0, ModItems.fluxCrystals().size()).mapToObj(grade -> digs(helper,
                    wood ? fitted(ModItems.ARC_CUTTER.toStack(), full(grade)) : drill(TuningDrillItem.Mode.SINGLE, full(grade)), block)).toList();
            helper.assertValueEqual(ours, List.of(10.0F, 18.0F, 26.0F, 36.0F, 50.0F), "how fast ours digs " + block.getBlock() + " by its crystal");
            for (int grade = 0; grade < ours.size(); grade++) {
                helper.assertValueEqual(ours.get(grade) > best, grade >= LITHIUM, "whether the crystal of grade " + grade + " beats it on " + block.getBlock());
            }
        }
        helper.succeed();
    }

    private static float digs(GameTestHelper helper, ItemStack tool, BlockState block) {
        ServerPlayer player = holding(helper, tool);
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        player.setOnGround(true);
        player.doTick();
        player.setOnGround(true);
        return player.getDigSpeed(block, null);
    }
}
