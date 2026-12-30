package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.Fits;
import dev.symo.actualgenerators.item.FluxCouplerItem;
import dev.symo.actualgenerators.item.PictureRows;
import dev.symo.actualgenerators.item.TierUpgradeItem;
import dev.symo.actualgenerators.item.gear.Gear;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.item.gear.GearModules;
import dev.symo.actualgenerators.item.gear.GearPower;
import dev.symo.actualgenerators.item.gear.TuningDrillItem;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.menu.FluxCouplerMenu;
import dev.symo.actualgenerators.menu.GearMenu;
import dev.symo.actualgenerators.menu.InventoryNews;
import dev.symo.actualgenerators.menu.TextWidth;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import java.util.stream.Stream;

import static dev.symo.actualgenerators.gametest.GearRigs.DARMSTADTIUM;
import static dev.symo.actualgenerators.gametest.GearRigs.SILVER;
import static dev.symo.actualgenerators.gametest.GearRigs.fitted;
import static dev.symo.actualgenerators.gametest.GearRigs.full;
import static dev.symo.actualgenerators.gametest.GearRigs.module;
import static dev.symo.actualgenerators.gametest.GearTests.holding;

/**
 * What goes into what, so that a player can tell which upgrade fits which item: every module and
 * every upgrade names what takes it, every tool shows what it takes, and the slots are asked
 * whether that is true.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class GearFitsTests {
    /** The smallest screen the game lets a window have, less what a tooltip keeps free round itself. */
    private static final int WIDEST = 320 - 24;
    private static final int HIGHEST = 240 - 16;
    /** How a tooltip is asked for while Shift is held. */
    private static final TooltipFlag SHIFT = new TooltipFlag() {
        @Override
        public boolean isAdvanced() {
            return false;
        }

        @Override
        public boolean isCreative() {
            return false;
        }

        @Override
        public boolean hasShiftDown() {
            return true;
        }
    };

    private GearFitsTests() {
    }

    private static List<Component> tooltip(GameTestHelper helper, ItemStack stack, TooltipFlag flag) {
        List<Component> lines = new ArrayList<>();
        stack.getItem().appendHoverText(stack, Item.TooltipContext.of(helper.getLevel()), lines, flag);
        return lines;
    }

    private static @Nullable PictureRows pictures(ItemStack stack) {
        return stack.getTooltipImage().orElse(null) instanceof PictureRows rows ? rows : null;
    }

    private static List<Item> shown(@Nullable PictureRows rows) {
        return rows == null ? List.of() : rows.rows().stream().map(row -> row.picture().getItem()).toList();
    }

    // ---- what is said is what the slots take

    /** Every module by hand into every slot of every tool and piece: what takes it is named on it, and shows it by its picture. */
    @GameTest(template = "empty")
    public static void everyModuleNamesWhatTakesIt(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (GearModule module : GearModule.values()) {
            ItemStack held = module(module);
            List<Item> take = new ArrayList<>();
            for (var gear : ModItems.gear()) {
                ItemStack tool = gear.toStack();
                if (((Gear) tool.getItem()).takesCrystal()) {
                    fitted(tool, full(DARMSTADTIUM));
                }
                ServerPlayer player = holding(helper, tool);
                GearMenu menu = new GearMenu(1, player.getInventory(), player.getInventory().selected);
                boolean goesIn = menu.slots.subList(0, menu.ownSlots()).stream().anyMatch(slot -> slot.mayPlace(held));
                if (goesIn) {
                    take.add(tool.getItem());
                }
                PictureRows takes = pictures(tool);
                if (shown(takes).contains(held.getItem()) != goesIn) {
                    wrong.add(gear.getId().getPath() + (goesIn ? " takes " : " does not take ") + module + " and shows " + shown(takes));
                }
                if (goesIn && !module.says().toString().contains(module.tells(((Gear) tool.getItem()).host()).toString())) {
                    wrong.add(module + " does not say what it does in " + gear.getId().getPath());
                }
            }
            // The Flux Coupler has a slot for one too, and is no tool.
            ItemStack coupler = ModItems.FLUX_COUPLER.toStack();
            ServerPlayer carries = holding(helper, coupler);
            FluxCouplerMenu window = new FluxCouplerMenu(1, carries.getInventory(), carries.getInventory().selected);
            if (window.slots.subList(0, FluxCouplerItem.SLOT_COUNT).stream().anyMatch(slot -> slot.mayPlace(held))) {
                take.add(coupler.getItem());
                if (!module.says().toString().contains(module.tellsOfTheCoupler().toString())) {
                    wrong.add(module + " does not say what it does in the Flux Coupler");
                }
            }
            if (take.isEmpty()) {
                wrong.add(module + " goes into nothing");
            }
            Component first = tooltip(helper, held, TooltipFlag.NORMAL).getFirst();
            if (!first.equals(plain(first, Fits.line(take)))) {
                wrong.add(module + " goes into " + take + " and says \"" + first.getString() + "\"");
            }
        }
        for (var gear : ModItems.gear()) {
            PictureRows takes = pictures(gear.toStack());
            if (takes == null || !takes.onShift() || takes.rows().stream().anyMatch(row -> row.says() == null || row.says().getString().isBlank())) {
                wrong.add(gear.getId().getPath() + " does not say what each of its modules does: " + takes);
            } else if (tooltip(helper, gear.toStack(), TooltipFlag.NORMAL).stream().noneMatch(line -> has(line, "item.actualgenerators.shift_for"))) {
                wrong.add(gear.getId().getPath() + " has pictures under Shift and does not say so");
            }
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + String.join("; ", wrong));
        helper.succeed();
    }

    /** Every upgrade by hand into everything of ours that has a slot for upgrades, standing in the world. */
    @GameTest(template = "arena")
    public static void everyUpgradeNamesWhatTakesIt(GameTestHelper helper) {
        Map<Item, Predicate<ItemStack>> takers = new LinkedHashMap<>();
        BlockPos at = new BlockPos(3, 2, 3);
        for (var block : ModBlocks.BLOCKS.getEntries()) {
            if (!(block.get() instanceof EntityBlock) || block.get().asItem() == Items.AIR) {
                continue;
            }
            helper.setBlock(at, block.get());
            BlockEntity there = helper.getLevel().getBlockEntity(helper.absolutePos(at));
            if (there instanceof MachineBlockEntity machine) {
                takers.put(block.get().asItem(), stack -> goesIn(machine.upgradeInventory(), stack) || goesIn(machine.tierSlot(), stack)
                        || machine instanceof EnergyInjectorBlockEntity injector && goesIn(injector.linkUpgrades(), stack));
            }
            helper.setBlock(at, Blocks.AIR);
        }
        PadFace pad = LogicPadTests.detachedPad();
        takers.put(ModItems.LOGIC_PAD.get(), stack -> goesIn(pad.upgradeHandler(), stack));
        ServerPlayer player = holding(helper, ModItems.FLUX_COUPLER.toStack());
        FluxCouplerMenu coupler = new FluxCouplerMenu(1, player.getInventory(), player.getInventory().selected);
        takers.put(ModItems.FLUX_COUPLER.get(), stack -> coupler.slots.subList(0, coupler.ownSlots()).stream().anyMatch(slot -> slot.mayPlace(stack)));

        List<String> wrong = new ArrayList<>();
        List<Item> upgrades = new ArrayList<>(Stream.of(UpgradeType.values()).<Item>map(type -> ModItems.upgradeItem(type).get()).toList());
        ModItems.ITEMS.getEntries().stream().map(entry -> (Item) entry.get()).filter(TierUpgradeItem.class::isInstance).forEach(upgrades::add);
        upgrades.addAll(List.of(ModItems.LINK_RANGE_UPGRADE.get(), ModItems.UNBOUND_LINK_CARD.get()));
        for (Item upgrade : upgrades) {
            ItemStack stack = new ItemStack(upgrade);
            List<Item> take = takers.entrySet().stream().filter(taker -> taker.getValue().test(stack)).map(Map.Entry::getKey).toList();
            List<Component> tooltip = tooltip(helper, stack, TooltipFlag.NORMAL);
            Component line = tooltip.stream().filter(one -> has(one, "item.actualgenerators.fits")).findFirst().orElse(Component.empty());
            PictureRows pictures = pictures(stack);
            ActualGenerators.LOGGER.info("[fits] {} goes into {}: {}", upgrade, take.size(), line.getString());
            if (take.isEmpty()) {
                wrong.add(upgrade + " goes into nothing");
            } else if (take.size() == 1) {
                if (!line.equals(plain(line, Fits.line(take)))) {
                    wrong.add(upgrade + " goes into " + take + " and says \"" + line.getString() + "\"");
                }
            } else if (!Set.copyOf(shown(pictures)).equals(Set.copyOf(take))) {
                List<Item> not = new ArrayList<>(take);
                not.removeAll(shown(pictures));
                List<Item> more = new ArrayList<>(shown(pictures));
                more.removeAll(take);
                wrong.add(upgrade + " does not show " + not + ", which take it, and shows " + more + ", which do not");
            } else if (!line.equals(plain(line, Fits.line(shown(pictures)))) || tooltip.stream().noneMatch(one -> has(one, "item.actualgenerators.shift_for"))) {
                wrong.add(upgrade + " shows " + take.size() + " and says \"" + line.getString() + "\"");
            }
        }
        helper.assertTrue(takers.size() > 20, "the rig: only " + takers.keySet() + " asked");
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + String.join("; ", wrong));
        helper.succeed();
    }

    private static boolean goesIn(IItemHandler slots, ItemStack stack) {
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            if (slots.insertItem(slot, stack.copy(), true).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** The second in the style of the first. */
    private static Component plain(Component like, Component line) {
        return line.copy().withStyle(like.getStyle());
    }

    private static boolean has(Component line, String key) {
        return line.getContents() instanceof TranslatableContents says && says.getKey().equals(key);
    }

    /** The room of a line about a tool in its window. */
    private static final int GEAR_LINE = 138;

    /**
     * The mining level is stated by that name in the window, on the tool and on the crystal that
     * makes it, and the drill mines what the game's pickaxe of that material does.
     */
    @GameTest(template = "empty")
    public static void theMiningLevelIsNamedWhereAPlayerLooks(GameTestHelper helper) {
        Map<String, String> called = Map.of("en_us", "Mining Level", "de_de", "Abbaustufe");
        Map<String, List<String>> levels = Map.of("en_us", List.of("Iron", "Diamond", "Diamond", "Netherite", "Netherite"),
                "de_de", List.of("Eisen", "Diamant", "Diamant", "Netherit", "Netherit"));
        List<Item> pickaxes = List.of(Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE, Items.DIAMOND_PICKAXE, Items.NETHERITE_PICKAXE, Items.NETHERITE_PICKAXE);
        helper.assertValueEqual(MachineWindowText.languages().keySet(), called.keySet(), "the languages there are");
        for (int grade = 0; grade < pickaxes.size(); grade++) {
            for (var tool : List.of(ModItems.TUNING_DRILL, ModItems.ARC_CUTTER)) {
                ItemStack stack = fitted(new ItemStack(tool.get()), full(grade));
                for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
                    Map<String, String> lang = language.getValue();
                    String level = levels.get(language.getKey()).get(grade);
                    String says = called.get(language.getKey()) + ": " + level;
                    String where = tool.getId().getPath() + " with crystal " + grade + " in " + language.getKey();
                    List<String> window = GearMenu.said(stack, -1, 0).stream()
                            .map(said -> TextWidth.asWritten(said.line().fit(text -> TextWidth.width(TextWidth.asWritten(text, lang))), lang)).toList();
                    helper.assertTrue(window.stream().anyMatch(line -> TextWidth.width(line) <= GEAR_LINE && (line.equals(says) || line.startsWith(says + " → "))),
                            "the window of the " + where + " says " + says + " on a line it has room for, but " + window);
                    List<String> tooltip = tooltip(helper, stack, TooltipFlag.NORMAL).stream().map(line -> TextWidth.asWritten(line, lang)).toList();
                    helper.assertTrue(tooltip.stream().anyMatch(line -> line.contains(says)), "the tooltip of the " + where + " says " + says + ", but " + tooltip);
                    List<String> crystal = tooltip(helper, full(grade), TooltipFlag.NORMAL).stream().map(line -> TextWidth.asWritten(line, lang)).toList();
                    helper.assertTrue(crystal.stream().anyMatch(line -> line.startsWith(called.get(language.getKey())) && line.endsWith(": " + level)),
                            "crystal " + grade + " says which mining level it gives in " + language.getKey() + ", but " + crystal);
                }
            }
            ItemStack drill = fitted(new ItemStack(ModItems.TUNING_DRILL.get()), full(grade));
            ItemStack pickaxe = new ItemStack(pickaxes.get(grade));
            List<Block> other = BuiltInRegistries.BLOCK.stream().filter(block -> block.defaultBlockState().is(BlockTags.MINEABLE_WITH_PICKAXE))
                    .filter(block -> drill.isCorrectToolForDrops(block.defaultBlockState()) != pickaxe.isCorrectToolForDrops(block.defaultBlockState())).toList();
            helper.assertTrue(other.isEmpty(), "a drill with crystal " + grade + " mines what " + pickaxe + " does, all but " + other);
        }
        helper.succeed();
    }

    /** With Shift held or not, every tooltip that says what fits is on the smallest screen whole, in every language. */
    @GameTest(template = "empty")
    public static void everyTooltipThatSaysWhatFitsStaysOnASmallScreen(GameTestHelper helper) {
        Map<String, String> wrong = new TreeMap<>();
        int[] seen = {0};
        MachineWindowText.languages().forEach((language, lang) -> {
            ToIntFunction<Component> width = text -> TextWidth.width(TextWidth.asWritten(text, lang));
            for (var entry : ModItems.ITEMS.getEntries()) {
                ItemStack stack = new ItemStack(entry.get());
                if (stack.getItem() instanceof Gear gear) {
                    if (gear.takesCrystal()) {
                        fitted(stack, full(DARMSTADTIUM));
                    }
                    gear.modules().stream().filter(module -> gear.slotFor(stack, module(module)) > 0).forEach(module -> fitted(stack, module(module)));
                }
                PictureRows rows = pictures(stack);
                if (rows == null) {
                    continue;
                }
                seen[0]++;
                for (boolean shift : new boolean[] {false, true}) {
                    int high = 12 + tooltip(helper, stack, shift ? SHIFT : TooltipFlag.NORMAL).stream()
                            .mapToInt(line -> 10 * Math.max(1, (width.applyAsInt(line) + WIDEST - 1) / WIDEST)).sum() + (shift ? rows.height() : 0);
                    if (high > HIGHEST || shift && rows.width(width) > WIDEST) {
                        wrong.put(entry.getId().getPath() + ", " + language + ", Shift " + shift, high + " high of " + HIGHEST + ", its pictures "
                                + rows.width(width) + " wide of " + WIDEST);
                    }
                }
            }
        });
        helper.assertTrue(seen[0] >= 2 * (7 + 4 + 5), "the rig: only " + seen[0] + " tooltips with pictures");
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " tooltips run off the smallest screen: " + wrong);
        helper.succeed();
    }

    // ---- in the window

    /** A free slot shows what goes in as the tool is now, a closed one nothing, and what finds a place is marked in the bag. */
    @GameTest(template = "empty")
    public static void aFreeSlotShowsWhatGoesInAndTheBagIsMarked(GameTestHelper helper) {
        record Case(ItemStack tool, int slot, List<GearModule> goIn) {
        }
        GearModule[] others = ModItems.TUNING_DRILL.get().modules().stream().filter(module -> module != GearModule.UPLINK).toArray(GearModule[]::new);
        for (Case one : List.of(
                new Case(drill(SILVER, GearModule.MAGNET), 2, List.of(GearModule.BOOSTER, GearModule.WIDE_FIELD, GearModule.INDUCTION, GearModule.UPLINK)),
                new Case(drill(SILVER, GearModule.MAGNET), 4, List.of()),
                new Case(drill(DARMSTADTIUM, others), 5, List.of(GearModule.UPLINK)),
                new Case(fitted(ModItems.ARC_CASTER.toStack(), full(SILVER), module(GearModule.FOCUS)), 2,
                        List.of(GearModule.BOOSTER, GearModule.MAGNET, GearModule.STUN, GearModule.UPLINK)),
                new Case(fitted(ModItems.ARC_CASTER.toStack(), full(SILVER), module(GearModule.WIDE_FIELD)), 2,
                        List.of(GearModule.BOOSTER, GearModule.MAGNET, GearModule.LIVE_EDGE, GearModule.STUN, GearModule.UPLINK)),
                new Case(fitted(ModItems.ARC_CUTTER.toStack(), full(SILVER)), 1,
                        List.of(GearModule.BOOSTER, GearModule.MAGNET, GearModule.SEEDER, GearModule.UPLINK)),
                new Case(ModItems.ARC_HELMET.toStack(), 1, List.of(GearModule.SIGHT, GearModule.BREATHER, GearModule.FEEDER, GearModule.PURIFIER)),
                new Case(fitted(ModItems.ARC_HELMET.toStack(), module(GearModule.SIGHT), module(GearModule.PURIFIER)), 2,
                        List.of(GearModule.BREATHER, GearModule.FEEDER)))) {
            ServerPlayer player = holding(helper, one.tool());
            Inventory bag = player.getInventory();
            for (GearModule module : GearModule.values()) {
                bag.setItem(9 + module.ordinal(), module(module));
            }
            GearMenu menu = new GearMenu(1, bag, bag.selected);
            boolean tool = ((Gear) one.tool().getItem()).host().isTool();
            List<Item> goIn = one.goIn().stream().<Item>map(module -> ModItems.gearModule(module).get()).toList();
            if (tool) {
                helper.assertValueEqual(shown(GearMenu.slotPictures(one.tool(), one.slot())), goIn, "what slot " + one.slot() + " of " + one.tool() + " shows");
                String says = GearModules.isOpen(one.tool(), one.slot()) ? "any" : "opens_with.tip";
                helper.assertTrue(has(GearMenu.slotTip(one.tool(), one.slot()).getFirst(), "gui.actualgenerators.gear.module." + says),
                        "slot " + one.slot() + " of " + one.tool() + " tells " + GearMenu.slotTip(one.tool(), one.slot()) + ", expected " + says);
            }
            // The slot that is asked about may be closed while another is open: the bag is marked for that one.
            List<Item> marked = menu.slots.stream().skip(menu.ownSlots()).map(Slot::getItem).filter(menu::goesInNow).map(ItemStack::getItem).toList();
            List<Item> find = !tool || GearModules.isOpen(one.tool(), one.slot()) ? goIn
                    : Stream.of(GearModule.BOOSTER, GearModule.WIDE_FIELD, GearModule.INDUCTION, GearModule.UPLINK).<Item>map(module -> ModItems.gearModule(module).get()).toList();
            helper.assertValueEqual(marked, find, "what is marked in the bag while " + one.tool() + " with " + one.slot() + " asked is open");
        }
        helper.succeed();
    }

    private static ItemStack drill(int grade, GearModule... modules) {
        ItemStack drill = GearTests.drill(TuningDrillItem.Mode.SINGLE, full(grade));
        return fitted(drill, Stream.of(modules).map(GearRigs::module).toArray(ItemStack[]::new));
    }

    // ---- no auto-smelting of trees

    /** A cutter from before with the two modules that went out of it: each comes back once, told of, and the other switches are where they were. */
    @GameTest(template = "arena")
    public static void aCutterFromBeforeGivesBackWhatWentOutOfIt(GameTestHelper helper) {
        List<GearModule> out = List.of(GearModule.INDUCTION, GearModule.LIVE_EDGE);
        for (String how : List.of("held", "opened", "held, with a full inventory")) {
            GearRigs.sweep(helper);
            ItemStack cutter = fitted(ModItems.ARC_CUTTER.toStack(), full(DARMSTADTIUM), module(GearModule.MAGNET), module(GearModule.SEEDER), module(GearModule.UPLINK));
            GearPower.slots(cutter).setStackInSlot(4, module(GearModule.INDUCTION));
            GearPower.slots(cutter).setStackInSlot(5, module(GearModule.LIVE_EDGE));
            // As those versions wrote it: of the cutter's six Booster 0, Magnet 1, Induction 2, Seeder 3, Live Edge 4, Uplink 5.
            cutter.set(ModDataComponents.GEAR_SETTING.get(), 1 << 8 + 2 | 1 << 8 + 3 | 1 << 8 + 4 | 1 << 8 + 5);
            helper.assertValueEqual(GearModules.on(cutter), Set.of(GearModule.MAGNET), "what works in it before it is held");
            ServerPlayer player = holding(helper, new ItemStack(Items.STICK));
            GearRigs.stand(helper, player, new Vec3(3.5, 2, 3.5), new BlockPos(3, 20, 3));
            player.doTick();
            boolean full = how.endsWith("full inventory");
            if (full) {
                for (int slot = 0; slot < 36; slot++) {
                    player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
                }
            }
            LogicPadTests.forgetNews(player);
            player.setItemInHand(InteractionHand.MAIN_HAND, cutter);
            if (how.equals("opened")) {
                GearMenu.open(player, player.getInventory().selected);
            } else {
                player.doTick();
            }
            InventoryNews.ofThePress(player).tell();
            player.closeContainer();
            player.doTick();
            for (int place = 0; place < out.size(); place++) {
                Item item = ModItems.gearModule(out.get(place)).get();
                helper.assertTrue(GearPower.in(cutter, 4 + place).isEmpty(), how + ": the slot " + item + " was in is empty");
                helper.assertValueEqual(player.getInventory().countItem(item), full ? 0 : 1, how + ": " + item + " in the inventory");
                helper.assertValueEqual(GearRigs.lying(helper, item), full ? 1 : 0, how + ": " + item + " at the player's feet");
                helper.assertValueEqual(LogicPadTests.newsOf(player, item), full ? 0 : 1, how + ": " + item + " the player is told came back");
            }
            helper.assertValueEqual(LogicPadTests.inventoryNews(player).size(), 1, how + ": times the player is told");
            helper.assertValueEqual(cutter.get(ModDataComponents.GEAR_SETTING.get()), 1 << 8 + 3 | 1 << 8 + 5, how + ": the switches that are left");
            helper.assertValueEqual(GearModules.on(cutter), Set.of(GearModule.MAGNET), how + ": what works in it after");
        }
        GearRigs.sweep(helper);
        helper.succeed();
    }
}
