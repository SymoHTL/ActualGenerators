package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.generator.TeslaArrayBlockEntity;
import dev.symo.actualgenerators.item.ConfigCardItem;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.CardLink;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkedSystems;
import dev.symo.actualgenerators.logistics.LinkedSystems.Reach;
import dev.symo.actualgenerators.logistics.MachineRun;
import dev.symo.actualgenerators.logistics.MachineSurvey;
import dev.symo.actualgenerators.logistics.PadRun;
import dev.symo.actualgenerators.logistics.PadSurvey;
import dev.symo.actualgenerators.machine.CardContents;
import dev.symo.actualgenerators.machine.CardPart;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineConfigSnapshot;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.menu.AreaMachineMenu;
import dev.symo.actualgenerators.menu.CostText;
import dev.symo.actualgenerators.menu.MachineCardMenu;
import dev.symo.actualgenerators.menu.MachineCardWindowText;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.menu.PadAreaMenu;
import dev.symo.actualgenerators.menu.PadAreaWindowText;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.menu.TextWidth;
import dev.symo.actualgenerators.menu.Turn;
import dev.symo.actualgenerators.menu.Turns;
import dev.symo.actualgenerators.network.FromClient;
import dev.symo.actualgenerators.processing.BlastFurnace;
import dev.symo.actualgenerators.processing.BlastMode;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.world.AreaMachineBlockEntity;
import dev.symo.actualgenerators.world.WorkArea;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;

import static dev.symo.actualgenerators.gametest.LogicPadTests.manager;
import static dev.symo.actualgenerators.gametest.LogicPadTests.rightClick;
import static dev.symo.actualgenerators.gametest.LogicPadTests.saidLast;
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;

/**
 * A Config Card with a machine on it: what it carries, the window it opens on the next machine, what its run pays and gives
 * back, the machine placed with it in the off hand, and the storage system it is linked to.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class MachineCardTests {
    private static final String EMPTY = "empty";
    private static final String ARENA = "arena";
    private static final String FIELD = "field";
    private static final long SEED = 20_270_102L;
    private static final String SAYS = "gui.actualgenerators.machine_card.";

    /** The machine that is copied, which touches none of the wall. */
    private static final BlockPos MODEL = new BlockPos(1, 2, 8);
    /** Six machines, two high and three long. */
    private static final List<BlockPos> WALL = List.of(new BlockPos(3, 2, 4), new BlockPos(4, 2, 4), new BlockPos(5, 2, 4),
            new BlockPos(3, 3, 4), new BlockPos(4, 3, 4), new BlockPos(5, 3, 4));

    private MachineCardTests() {
    }

    // ------------------------------------------------------------------ the rig

    static MachineBlockEntity machine(GameTestHelper helper, BlockPos pos) {
        if (helper.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
            return machine;
        }
        throw new GameTestAssertException("the rig: no machine at " + pos.toShortString());
    }

    private static MachineBlockEntity placed(GameTestHelper helper, BlockPos pos, Block block) {
        helper.setBlock(pos, block);
        return machine(helper, pos);
    }

    /** The kind most of these copy: it has sides, a redstone button, an area, a tier, every upgrade, a Filter, and learns blocks. */
    private static Block shifter() {
        return ModBlocks.BLOCK_SHIFTER.get();
    }

    private static CardContents.Slot slot(MachineBlockEntity machine, String key) {
        return CardContents.of(machine).slots().stream().filter(slot -> slot.key().equals(key)).findFirst()
                .orElseThrow(() -> new GameTestAssertException("the rig: no slot " + key));
    }

    static ItemStack in(MachineBlockEntity machine, String key) {
        CardContents.Slot slot = slot(machine, key);
        return slot.handler().getStackInSlot(slot.slot());
    }

    static MachineBlockEntity fit(MachineBlockEntity machine, String key, Item item, int count) {
        CardContents.Slot slot = slot(machine, key);
        slot.handler().setStackInSlot(slot.slot(), new ItemStack(item, count));
        return machine;
    }

    /** What is in every slot the card knows, as one line. */
    private static String fitted(MachineBlockEntity machine) {
        Map<String, String> fitted = new TreeMap<>();
        for (CardContents.Slot slot : CardContents.of(machine).slots()) {
            ItemStack stack = slot.handler().getStackInSlot(slot.slot());
            if (!stack.isEmpty()) {
                fitted.put(slot.key(), stack.getCount() + " " + BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath()
                        + (FilterItem.isConfigured(stack) ? " set" : ""));
            }
        }
        return fitted.toString();
    }

    /** A player beside the wall, with a card in the hand that this machine was copied on. */
    private static ServerPlayer withACardOf(GameTestHelper helper, BlockPos model) {
        ServerPlayer player = testPlayer(helper, "ag-card");
        player.setPos(helper.absoluteVec(new Vec3(4.5, 2.0, 6.5)));
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.CONFIG_CARD.toStack());
        rightClick(helper, player, model, true);
        player.setShiftKeyDown(false);
        helper.assertTrue(onTheCard(player) != null, "the rig: the card holds the machine");
        return player;
    }

    private static MachineConfigSnapshot onTheCard(ServerPlayer player) {
        return player.getMainHandItem().get(ModDataComponents.MACHINE_CONFIG.get());
    }

    /** A Block Shifter with this in it, copied on the card of a player. */
    private static ServerPlayer withAShifter(GameTestHelper helper, Object... keyItemCount) {
        MachineBlockEntity model = placed(helper, MODEL, shifter());
        for (int index = 0; index < keyItemCount.length; index += 3) {
            fit(model, (String) keyItemCount[index], (Item) keyItemCount[index + 1], (Integer) keyItemCount[index + 2]);
        }
        return withACardOf(helper, MODEL);
    }

    private static void wall(GameTestHelper helper, Block block) {
        WALL.forEach(pos -> placed(helper, pos, block));
    }

    /** A player with the window of a card open on a wall of Block Shifters: many things come along, and there is a choice how many get them. */
    static ServerPlayer withACardOnAWall(GameTestHelper helper) {
        WALL.subList(3, 6).forEach(pos -> placed(helper, pos, shifter()));
        ServerPlayer player = withAShifter(helper, "speed", ModItems.SPEED_UPGRADE.get(), 1);
        open(helper, player, WALL.get(3));
        return player;
    }

    private static MachineCardMenu window(ServerPlayer player) {
        if (player.containerMenu instanceof MachineCardMenu window) {
            return window;
        }
        throw new GameTestAssertException("the card's window did not open, there is " + player.containerMenu.getClass().getSimpleName()
                + ", and the last word was " + saidLast(player));
    }

    private static MachineCardMenu open(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        player.closeContainer();
        rightClick(helper, player, pos, false);
        return window(player);
    }

    private static MachineCardMenu openOnAll(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        MachineCardMenu window = open(helper, player, pos);
        press(helper, player, MachineCardMenu.BUTTON_TOUCHING);
        return window;
    }

    private static void press(GameTestHelper helper, ServerPlayer player, int button) {
        MachineCardMenu window = window(player);
        helper.assertTrue(window.clickMenuButton(player, button), "the window takes button " + button + " in " + window.state());
    }

    /** The card was used on a machine: its window is open, and Set Up is pressed by a player beside it and carried out. */
    static void setUpThisOne(GameTestHelper helper, ServerPlayer player) {
        player.setPos(Vec3.atBottomCenterOf(window(player).head().machines().getFirst()).add(0, 0, 2));
        press(helper, player, MachineCardMenu.BUTTON_SET_UP);
        MachineRun.onServerTick(new ServerTickEvent.Post(() -> true, player.server));
        over(helper, player);
    }

    static void give(ServerPlayer player, Item item, int count) {
        PadAreaTests.give(player, item, count);
    }

    private static int carried(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
    }

    private static List<ItemEntity> onTheFloor(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds());
    }

    private static void over(GameTestHelper helper, ServerPlayer player) {
        helper.assertTrue(!MachineRun.isGoing(player), "the run is over");
    }

    private static CompoundTag saved(GameTestHelper helper, MachineBlockEntity machine) {
        return machine.saveWithoutMetadata(helper.getLevel().registryAccess());
    }

    /** As a card comes out of a save. */
    static MachineConfigSnapshot reread(GameTestHelper helper, MachineConfigSnapshot card) {
        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        return MachineConfigSnapshot.CODEC.encodeStart(ops, card).flatMap(tag -> MachineConfigSnapshot.CODEC.parse(ops, tag)).getOrThrow();
    }

    /** A right click on any of these is not the player's to make, as in somebody else's claim. */
    private static Consumer<PlayerInteractEvent.RightClickBlock> claimed(GameTestHelper helper, ServerPlayer player, List<BlockPos> spots) {
        List<BlockPos> there = spots.stream().map(helper::absolutePos).toList();
        return event -> {
            if (event.getEntity() == player && there.contains(event.getPos())) {
                event.setCanceled(true);
            }
        };
    }

    // ------------------------------------------------------------------ what it carries

    /** What a press or an item in a window changes that is no setting, by the key a save has it under. */
    private static final Map<String, String> NOT_A_SETTING = Map.of();

    /** Everything that goes into a slot of a window as a part of the machine, the best of it last. */
    private static List<ItemStack> parts() {
        List<ItemStack> parts = new ArrayList<>(List.of(ModItems.ENERGY_UPGRADE.toStack(), ModItems.SPEED_UPGRADE.toStack(), ModItems.OVERCLOCK_UPGRADE.toStack(),
                ModItems.STACK_UPGRADE.toStack(), ModItems.LINK_RANGE_UPGRADE.toStack(), ModItems.ULTIMATE_TIER_UPGRADE.toStack()));
        parts.add(aFilter(Items.GOLD_INGOT));
        return parts;
    }

    private static ItemStack aFilter(Item item) {
        ItemStack filter = ModItems.FILTER.toStack();
        FilterItem.setContents(filter, new FilterContents(List.of(FilterContents.Entry.ofItem(new ItemStack(item)))));
        return filter;
    }

    /** Presses what comes round in this window, each so often, and puts every upgrade and a Filter into the slots that are for nothing else. */
    private static void setUp(ServerPlayer player, RandomSource random, int most) {
        List<Turn> turns = new ArrayList<>(player.containerMenu instanceof Turns own ? own.turns() : List.of());
        if (player.containerMenu instanceof MachineMenu<?> machine && machine.hasSideConfig()) {
            machine.sideKinds().forEach(kind -> turns.addAll(machine.sideTurns(kind)));
        }
        if (player.containerMenu instanceof AreaMachineMenu<?> area) {
            turns.addAll(area.areaTurns());
        }
        for (Turn turn : turns) {
            for (int left = 1 + random.nextInt(most); left > 0; left--) {
                int button = turn.on() != Turn.NOTHING ? turn.on() : turn.back();
                if (button != Turn.NOTHING) {
                    player.containerMenu.clickMenuButton(player, button);
                }
            }
        }
        for (Slot slot : player.containerMenu.slots) {
            if (slot.container == player.getInventory() || slot.mayPlace(new ItemStack(Items.COBBLESTONE)) || slot.mayPlace(new ItemStack(Items.DIAMOND))) {
                continue;
            }
            for (ItemStack part : parts()) {
                if (slot.mayPlace(part)) {
                    slot.set(part.copyWithCount(Math.min(slot.getMaxStackSize(part), part.getMaxStackSize())));
                }
            }
        }
    }

    /**
     * Every machine and hatch of ours, every button of its window that comes round pressed and every slot for an upgrade or a
     * Filter full: the next one that is set up from its card says the same of itself in a save. A setting, a slot or a tab that a
     * machine gets and does not say in {@code onCard} is red here, by the name it is saved under.
     */
    @GameTest(template = EMPTY)
    public static void aCopyIsTheMachineItWasCopiedFrom(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper, "ag-card");
        player.setPos(Vec3.atCenterOf(helper.absolutePos(MachineFrameworkTests.WINDOW_SPOT.above(2))));
        RandomSource random = RandomSource.create(SEED);
        List<String> wrong = new ArrayList<>();
        List<String> windows = new ArrayList<>();
        Map<String, Integer> compared = new TreeMap<>();
        MachineFrameworkTests.everyWindow(helper, player, windows, entity -> {
        }, (entity, name) -> {
            if (!(entity instanceof MachineBlockEntity source)) {
                return 0;
            }
            BlockState state = entity.getBlockState();
            for (int round = 1; round <= 3; round++) {
                helper.setBlock(MachineFrameworkTests.WINDOW_SPOT, Blocks.AIR);
                helper.setBlock(MachineFrameworkTests.WINDOW_SPOT, state);
                MachineBlockEntity machine = machine(helper, MachineFrameworkTests.WINDOW_SPOT);
                CompoundTag fresh = saved(helper, machine);
                player.closeContainer();
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                rightClick(helper, player, MachineFrameworkTests.WINDOW_SPOT, false);
                if (machine instanceof TeslaArrayBlockEntity array) {
                    WheelTests.standing(array, array.getBlockPos());
                }
                setUp(player, random, round == 1 ? 1 : 4);
                if (machine instanceof TeslaArrayBlockEntity array) {
                    WheelTests.standing(array, null);
                }
                player.closeContainer();
                CompoundTag full = saved(helper, machine);
                MachineConfigSnapshot card = reread(helper, MachineConfigSnapshot.copyOf(machine));

                helper.setBlock(MachineFrameworkTests.WINDOW_SPOT, Blocks.AIR);
                helper.setBlock(MachineFrameworkTests.WINDOW_SPOT, state);
                MachineBlockEntity next = machine(helper, MachineFrameworkTests.WINDOW_SPOT);
                helper.assertTrue(next != machine, "the rig: the same " + name + " again");
                player.getInventory().clearContent();
                parts().forEach(part -> give(player, part.getItem(), 64));
                MachineRun.now(player, card, next);
                player.getInventory().clearContent();
                CompoundTag got = saved(helper, next);
                Set<String> keys = new TreeSet<>(full.getAllKeys());
                keys.addAll(fresh.getAllKeys());
                for (String key : keys) {
                    Tag set = full.get(key);
                    if (Objects.equals(set, fresh.get(key)) || NOT_A_SETTING.containsKey(key)) {
                        continue;
                    }
                    compared.merge(key, 1, Integer::sum);
                    if (!Objects.equals(set, got.get(key))) {
                        wrong.add(name + ", " + key + ": " + set + " is " + got.get(key) + " on the next");
                    }
                }
            }
            return 1;
        });
        // What the broken machines dropped: the test beside this one counts what lies in its own place.
        helper.setBlock(MachineFrameworkTests.WINDOW_SPOT, Blocks.AIR);
        helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(4)).forEach(ItemEntity::discard);
        ActualGenerators.LOGGER.info("[card] {} windows, compared {}", windows.size(), compared);
        wrong.forEach(what -> ActualGenerators.LOGGER.info("[card] {}", what));
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " things a card leaves out, every one in the log as [card]: "
                + String.join("; ", wrong.stream().map(line -> line.substring(0, Math.min(160, line.length()))).limit(5).toList()));
        helper.assertTrue(compared.size() >= 8, "the rig: what the walk changed on any machine, " + compared);
        helper.succeed();
    }

    /** What a card takes along is said over the hotbar by name, with how many recipes and upgrades; what the machine has none of is not. */
    @GameTest(template = ARENA)
    public static void aCopySaysWhatItTookAlong(GameTestHelper helper) {
        ServerPlayer player = withAShifter(helper, "speed", ModItems.SPEED_UPGRADE.get(), 3, "tier", ModItems.GOLD_TIER_UPGRADE.get(), 1);
        List<String> said = saidLast(player);
        helper.assertValueEqual(said.getFirst(), SAYS + "copied", "the line of a copy");
        Component line = MachineCardWindowText.copied(onTheCard(player), onTheCard(player).partsFor(machine(helper, MODEL)));
        String english = inEnglish(line);
        helper.assertValueEqual(english, "Copied: all settings, 4 upgrades", "what it says of a Block Shifter with four upgrades that learned nothing");

        // One with nothing to choose but its sides and its redstone has each by its name.
        MachineBlockEntity cell = placed(helper, WALL.getFirst(), ModBlocks.CORROSION_CELL.get());
        fit(cell, "energy", ModItems.ENERGY_UPGRADE.get(), 2);
        ServerPlayer other = withACardOf(helper, WALL.getFirst());
        helper.assertValueEqual(inEnglish(MachineCardWindowText.copied(onTheCard(other), onTheCard(other).partsFor(cell))), "Copied: sides, redstone, 2 upgrades",
                "what it says of a Corrosion Cell with two upgrades");
        helper.succeed();
    }

    static String inEnglish(Component line) {
        return TextWidth.asWritten(line, MachineWindowText.languages().get("en_us"));
    }

    private static boolean learns(MachineBlockEntity machine) {
        try {
            return machine.getClass().getMethod("learned").getDeclaringClass() != MachineBlockEntity.class;
        } catch (NoSuchMethodException gone) {
            throw new GameTestAssertException("the rig: " + gone);
        }
    }

    /** Every line a copy can say, the longest of them: everything that one machine has, and more of it than any machine holds. */
    static List<Component> copies() {
        List<Component> copies = new ArrayList<>();
        MachineConfigSnapshot.Fitted many = new MachineConfigSnapshot.Fitted(net.minecraft.resources.ResourceLocation.withDefaultNamespace("stone"), 64);
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            if (!(entry.get() instanceof EntityBlock holder) || !(holder.newBlockEntity(BlockPos.ZERO, entry.get().defaultBlockState()) instanceof MachineBlockEntity machine)) {
                continue;
            }
            MachineConfigSnapshot empty = MachineConfigSnapshot.copyOf(machine);
            for (String known : List.of("minecraft:stone", "kind=minecraft:stone")) {
                MachineConfigSnapshot full = new MachineConfigSnapshot(empty.sideModes(), empty.redstoneMode(), java.util.Collections.nCopies(256, known), empty.kind(),
                        empty.settings(), Map.of("speed", many), empty.filters(), List.of(), Set.of(), Optional.empty());
                Set<CardPart> parts = java.util.EnumSet.noneOf(CardPart.class);
                CardContents.of(machine).settings().forEach(setting -> parts.add(setting.part()));
                CardContents.of(machine).slots().forEach(slot -> parts.add(slot.part()));
                if (machine.hasSides()) {
                    parts.add(CardPart.SIDES);
                }
                if (machine.hasWork()) {
                    parts.add(CardPart.REDSTONE);
                }
                if (learns(machine)) {
                    parts.add(CardPart.LEARNED);
                }
                copies.add(MachineCardWindowText.copied(full, parts));
            }
        }
        return copies;
    }

    /** Goods stay where they are, and the window says which: those that are in the machine, and no others. */
    @GameTest(template = ARENA)
    public static void whatTheCardLeavesBehindIsSaid(GameTestHelper helper) {
        MachineBlockEntity shifter = placed(helper, MODEL, ModBlocks.BLOCK_SHIFTER.get());
        Map<String, String> said = new LinkedHashMap<>();
        for (var goods : goodsOf(shifter).entrySet()) {
            ItemStackHandler handler = goods.getValue();
            ItemStack thing = goods.getKey().equals("book") ? new ItemStack(Items.ENCHANTED_BOOK) : new ItemStack(Items.COBBLESTONE);
            handler.setStackInSlot(0, thing);
            ServerPlayer player = withACardOf(helper, MODEL);
            handler.setStackInSlot(0, ItemStack.EMPTY);
            placed(helper, WALL.getFirst(), ModBlocks.BLOCK_SHIFTER.get());
            MachineCardMenu window = open(helper, player, WALL.getFirst());
            helper.assertValueEqual(window.head().left(), List.of(goods.getKey()), "what a card of a machine with something in its " + goods.getKey() + " leaves behind");
            said.put(goods.getKey(), MachineCardWindowText.facts(window.head(), window.state()).stream().map(fact -> inEnglish(fact.text()))
                    .filter(line -> line.startsWith("Not on the card: ")).findFirst().orElse("nothing"));
            MachineRun.now(player, onTheCard(player), machine(helper, WALL.getFirst()));
            helper.assertTrue(goodsOf(machine(helper, WALL.getFirst())).get(goods.getKey()).getStackInSlot(0).isEmpty(), goods.getKey() + " came along");
        }
        helper.assertTrue(said.size() >= 2 && said.values().stream().noneMatch("nothing"::equals), "what the window says of goods in the machine: " + said);
        helper.succeed();
    }

    private static Map<String, ItemStackHandler> goodsOf(MachineBlockEntity machine) {
        Map<String, ItemStackHandler> goods = new LinkedHashMap<>();
        CardContents.of(machine).goods().forEach(each -> goods.put(each.key(), (ItemStackHandler) each.handler()));
        return goods;
    }

    /** A card from before has sides, a redstone mode and what was learned, its area and its mode among that: it still sets them, and no more. */
    @GameTest(template = ARENA)
    public static void aCardFromBeforeStillSetsWhatItHolds(GameTestHelper helper) throws Exception {
        MachineBlockEntity harvester = placed(helper, MODEL, ModBlocks.HARVESTER.get());
        MachineBlockEntity taught = placed(helper, WALL.getFirst(), ModBlocks.HARVESTER.get());
        List<Integer> sides = new ArrayList<>(taught.sideConfig().toOrdinals());
        sides.set(0, IoMode.DISABLED.ordinal());
        CompoundTag old = FromClient.read("{side_modes:[I;" + String.join(",", sides.stream().map(String::valueOf).toList()) + "],redstone_mode:"
                + RedstoneMode.WITH_SIGNAL.ordinal() + ",learned:[]}");
        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        MachineConfigSnapshot card = MachineConfigSnapshot.CODEC.parse(ops, old).getOrThrow();
        fit(taught, "speed", ModItems.SPEED_UPGRADE.get(), 2);
        String before = fitted(taught);

        ServerPlayer player = testPlayer(helper, "ag-card");
        player.setPos(helper.absoluteVec(new Vec3(4.5, 2.0, 6.5)));
        ItemStack stack = ModItems.CONFIG_CARD.toStack();
        stack.set(ModDataComponents.MACHINE_CONFIG.get(), card);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        MachineCardMenu window = open(helper, player, WALL.getFirst());
        helper.assertValueEqual(Set.copyOf(window.head().parts()), Set.of(CardPart.SIDES, CardPart.REDSTONE), "the switches of an old card");
        helper.assertTrue(window.head().from().isEmpty(), "an old card names no machine");
        press(helper, player, MachineCardMenu.BUTTON_SET_UP);
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    over(helper, player);
                    helper.assertValueEqual(taught.redstoneMode(), RedstoneMode.WITH_SIGNAL, "the redstone mode off an old card");
                    helper.assertValueEqual(taught.sideConfig().toOrdinals().getFirst(), IoMode.DISABLED.ordinal(), "the first side off an old card");
                    helper.assertValueEqual(fitted(taught), before, "the upgrades under an old card");
                    helper.assertValueEqual(harvester.redstoneMode(), machine(helper, MODEL).redstoneMode(), "a machine nobody clicked");
                })
                .thenSucceed();
    }

    /** On a machine of another kind it sets what both have, says what it was copied from, and has a switch for that and nothing else. */
    @GameTest(template = ARENA)
    public static void onAnotherKindItSetsWhatBothHave(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        MachineBlockEntity model = placed(helper, MODEL, shifter());
        model.setRedstoneMode(RedstoneMode.WITH_SIGNAL);
        fit(model, "speed", ModItems.SPEED_UPGRADE.get(), 2);
        fit(model, "stack", ModItems.STACK_UPGRADE.get(), 1);
        ServerPlayer first = withACardOf(helper, MODEL);
        int[] kinds = new int[1];
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            Block block = entry.get();
            if (block == shifter() || !(block instanceof EntityBlock) || block.defaultBlockState().hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF)) {
                continue;
            }
            helper.setBlock(WALL.getFirst(), block);
            if (!(helper.getBlockEntity(WALL.getFirst()) instanceof MachineBlockEntity other)) {
                continue;
            }
            kinds[0]++;
            String name = entry.getId().getPath();
            Set<String> keys = new TreeSet<>(CardContents.of(other).slots().stream().map(CardContents.Slot::key).toList());
            // A player of its own for each: one player opens so many windows in a tick and no more.
            ServerPlayer player = testPlayer(helper, "ag-card");
            player.setPos(first.position());
            player.setItemInHand(InteractionHand.MAIN_HAND, first.getMainHandItem().copy());
            MachineCardMenu window = open(helper, player, WALL.getFirst());
            if (window.head().from().orElse(null) != shifter()) {
                wrong.add(name + ": it does not say that the card is a Block Shifter's");
            }
            // An empty slot is as much on the card as a full one.
            boolean upgrades = keys.stream().anyMatch(onTheCard(player).fitted()::containsKey);
            if (window.head().parts().contains(CardPart.UPGRADES) != upgrades || window.head().parts().contains(CardPart.REDSTONE) != other.heedsRedstone()
                    || window.head().parts().contains(CardPart.SIDES) != other.hasSides()) {
                wrong.add(name + ": the switches are " + window.head().parts());
            }
            player.closeContainer();
            give(player, ModItems.SPEED_UPGRADE.get(), 2);
            give(player, ModItems.STACK_UPGRADE.get(), 1);
            MachineRun.now(player, onTheCard(player), other);
            if (other.heedsRedstone() && other.redstoneMode() != RedstoneMode.WITH_SIGNAL) {
                wrong.add(name + ": its redstone mode is " + other.redstoneMode());
            }
            int speed = keys.contains("speed") ? in(other, "speed").getCount() : 0;
            int stack = keys.contains("stack") ? in(other, "stack").getCount() : 0;
            if (speed + carried(player, ModItems.SPEED_UPGRADE.get()) != 2 || stack + carried(player, ModItems.STACK_UPGRADE.get()) != 1
                    || keys.contains("speed") && speed == 0 || keys.contains("stack") && stack == 0) {
                wrong.add(name + ": it has " + speed + " speed and " + stack + " stack upgrades, and the player " + carried(player, ModItems.SPEED_UPGRADE.get())
                        + " and " + carried(player, ModItems.STACK_UPGRADE.get()));
            }
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " of " + kinds[0] + " kinds go wrong: " + String.join("; ", wrong.stream().limit(6).toList()));
        helper.assertTrue(kinds[0] > 40, "the rig: kinds looked at, " + kinds[0]);
        helper.succeed();
    }

    /** A part that is put out stays as it is on the machine, and out on the card, for the next machine too; every part by itself. */
    @GameTest(template = ARENA)
    public static void aPartThatIsPutOutStaysAsItWas(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (CardPart out : List.of(CardPart.SIDES, CardPart.REDSTONE, CardPart.UPGRADES, CardPart.WORK, CardPart.LEARNED)) {
            Block block = out == CardPart.WORK ? ModBlocks.HARVESTER.get() : shifter();
            MachineBlockEntity model = placed(helper, MODEL, block);
            model.setRedstoneMode(RedstoneMode.WITH_SIGNAL);
            List<Integer> sides = new ArrayList<>(model.sideConfig().toOrdinals());
            sides.set(0, IoMode.DISABLED.ordinal());
            model.takeSides(sides);
            fit(model, "speed", ModItems.SPEED_UPGRADE.get(), 2);
            if (out == CardPart.WORK) {
                CardContents.of(model).settings().stream().filter(setting -> setting.key().equals("area")).findFirst().orElseThrow()
                        .write().accept("1,2,1,2,1,2", null);
            }
            if (out == CardPart.LEARNED) {
                model.applyLearned(List.of("kind=minecraft:stone"));
            }
            MachineBlockEntity next = placed(helper, WALL.getFirst(), block);
            MachineConfigSnapshot fresh = MachineConfigSnapshot.copyOf(next);
            MachineConfigSnapshot full = MachineConfigSnapshot.copyOf(model);
            ServerPlayer player = withACardOf(helper, MODEL);
            give(player, ModItems.SPEED_UPGRADE.get(), 2);
            MachineCardMenu window = open(helper, player, WALL.getFirst());
            if (!window.head().parts().contains(out)) {
                throw new GameTestAssertException("the rig: no switch for " + out + " in " + window.head().parts());
            }
            press(helper, player, MachineCardMenu.BUTTON_PART_BASE + out.ordinal());
            if (window.state().lit(out) || onTheCard(player).carries(out)) {
                wrong.add(out + " is lit after a press that put it out");
            }
            MachineConfigSnapshot card = reread(helper, onTheCard(player));
            player.closeContainer();
            MachineRun.now(player, card, next);
            MachineConfigSnapshot got = MachineConfigSnapshot.copyOf(next);
            for (CardPart part : window.head().parts()) {
                MachineConfigSnapshot should = part == out ? fresh : full;
                if (!of(got, part).equals(of(should, part))) {
                    wrong.add("with " + out + " out, " + part + " is " + of(got, part) + " and not " + of(should, part));
                }
            }
            if (open(helper, player, WALL.getFirst()).state().lit(out)) {
                wrong.add(out + " is lit again in the next window");
            }
            player.closeContainer();
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " parts do not stay out: " + String.join("; ", wrong.stream().limit(5).toList()));
        helper.succeed();
    }

    /** What a copy says of one part. */
    private static Object of(MachineConfigSnapshot card, CardPart part) {
        return switch (part) {
            case SIDES -> card.sideModes();
            case REDSTONE -> card.redstoneMode();
            case LEARNED -> card.learned();
            case UPGRADES -> card.fitted();
            case FILTER -> card.filters();
            case NETWORK -> card.network();
            case WORK -> card.settings();
        };
    }

    // ------------------------------------------------------------------ which machines

    /**
     * All that touch are those with a side on a side, from one to the next; one across a corner, one of another kind and one
     * further off are not, and a machine of two blocks counts once.
     */
    @GameTest(template = ARENA)
    public static void touchingIsSideToSide(GameTestHelper helper) {
        ServerPlayer player = withAShifter(helper, "speed", ModItems.SPEED_UPGRADE.get(), 1);
        wall(helper, shifter());
        BlockPos corner = WALL.getLast().offset(1, 1, 0);
        BlockPos apart = WALL.getFirst().west(2);
        placed(helper, corner, shifter());
        placed(helper, apart, shifter());
        placed(helper, WALL.getFirst().west(), ModBlocks.HARVESTER.get());
        MachineCardMenu window = open(helper, player, WALL.getFirst());
        helper.assertTrue(!window.state().all() && window.state().found().machines() == 1, "one machine is what it opens with: " + window.state());
        helper.assertValueEqual(new TreeSet<>(window.head().machines()), new TreeSet<>(WALL.stream().map(helper::absolutePos).toList()), "the machines that touch");
        helper.assertValueEqual(window.head().machines().getFirst(), helper.absolutePos(WALL.getFirst()), "the first of them");
        List<Integer> far = window.head().machines().stream().map(pos -> pos.distManhattan(helper.absolutePos(WALL.getFirst()))).toList();
        helper.assertValueEqual(far, far.stream().sorted().toList(), "how far the machines are in their order");
        press(helper, player, MachineCardMenu.BUTTON_TOUCHING);
        helper.assertTrue(window.state().all() && window.state().found().machines() == WALL.size(), "all that touch: " + window.state());

        helper.setBlock(MODEL, Blocks.AIR);
        for (int x = 3; x <= 5; x++) {
            BlockPos at = new BlockPos(x, 2, 8);
            BlockState lower = ModBlocks.ARC_PYLON.get().defaultBlockState();
            helper.setBlock(at, lower);
            helper.setBlock(at.above(), lower.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF,
                    net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
        }
        MachineCardMenu pylons = open(helper, player, new BlockPos(3, 3, 8));
        helper.assertValueEqual(pylons.head().machines().size(), 3, "machines of two blocks that touch");
        helper.succeed();
    }

    /** One press goes over so many and says that there are more; those of the walk that are somebody else's count into it. */
    @GameTest(template = ARENA, batch = "theCardsLimit")
    public static void onePressSetsUpSoManyAndSaysThereAreMore(GameTestHelper helper) {
        ServerPlayer player = withAShifter(helper, "speed", ModItems.SPEED_UPGRADE.get(), 1);
        wall(helper, shifter());
        int most = ServerConfig.CARD_MACHINES.get();
        try {
            for (int limit : new int[]{4, WALL.size()}) {
                ServerConfig.CARD_MACHINES.set(limit);
                MachineCardMenu window = openOnAll(helper, player, WALL.getFirst());
                helper.assertValueEqual(window.head().machines().size(), limit, "machines at a limit of " + limit);
                helper.assertValueEqual(window.head().more(), limit < WALL.size(), "whether it says there are more than " + limit);
                helper.assertValueEqual(MachineCardWindowText.facts(window.head(), window.state()).stream()
                        .anyMatch(fact -> key(fact.text()).equals("item.actualgenerators.config_card.pad.more")), limit < WALL.size(), "whether the window tells that");
            }
        } finally {
            ServerConfig.CARD_MACHINES.set(most);
        }
        helper.succeed();
    }

    private static String key(Component line) {
        return ((TranslatableContents) line.getContents()).getKey();
    }

    /**
     * Each machine is asked for: one in somebody else's claim is counted, left as it is and not paid for, also where the claim
     * came only after the window opened.
     */
    @GameTest(template = ARENA)
    public static void everyMachineIsAskedFor(GameTestHelper helper) {
        ServerPlayer player = withAShifter(helper, "speed", ModItems.SPEED_UPGRADE.get(), 2);
        wall(helper, shifter());
        machine(helper, MODEL).setRedstoneMode(RedstoneMode.WITH_SIGNAL);
        rightClick(helper, player, MODEL, true);
        player.setShiftKeyDown(false);
        give(player, ModItems.SPEED_UPGRADE.get(), 12);
        var before = claimed(helper, player, List.of(WALL.get(1), WALL.get(5)));
        var later = claimed(helper, player, List.of(WALL.get(4)));
        NeoForge.EVENT_BUS.addListener(before);
        MachineCardMenu window = openOnAll(helper, player, WALL.getFirst());
        helper.assertValueEqual(window.head().machines().size() + " and " + window.head().refused(), "4 and 2", "the player's machines and those in a claim");
        List<String> said = MachineCardWindowText.facts(window.head(), window.state()).stream().map(fact -> inEnglish(fact.text())).toList();
        helper.assertTrue(said.contains("You may not build at 2 of them"), "what the window says of them: " + said);
        helper.assertValueEqual(window.state().found().costs().getFirst().needed(), 8, "speed upgrades for the player's own four");
        press(helper, player, MachineCardMenu.BUTTON_SET_UP);
        NeoForge.EVENT_BUS.addListener(later);
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    NeoForge.EVENT_BUS.unregister(before);
                    NeoForge.EVENT_BUS.unregister(later);
                    over(helper, player);
                    for (int index = 0; index < WALL.size(); index++) {
                        boolean theirs = index == 1 || index == 4 || index == 5;
                        MachineBlockEntity machine = machine(helper, WALL.get(index));
                        helper.assertValueEqual(in(machine, "speed").getCount(), theirs ? 0 : 2, "upgrades in machine " + index);
                        helper.assertValueEqual(machine.redstoneMode() == RedstoneMode.WITH_SIGNAL, !theirs, "whether machine " + index + " was set");
                    }
                    helper.assertValueEqual(carried(player, ModItems.SPEED_UPGRADE.get()), 12 - 6, "speed upgrades left of twelve");
                    helper.assertTrue(saidLast(player).contains(PadAreaWindowText.REFUSED), "the last word names the one in the claim: " + saidLast(player));
                })
                .thenSucceed();
    }

    /**
     * An Energy Injector goes on the card's network only by a player who may use that network, and one on a network that is not
     * theirs is left alone and counted as such. Of the card a network has for all its injectors only the first takes one.
     */
    @GameTest(template = ARENA)
    public static void anInjectorJoinsTheNetworkOfWhoeverMayUseIt(GameTestHelper helper) {
        ServerPlayer owner = testPlayer(helper, "ag-owner");
        EnergyInjectorBlockEntity model = LogicPadTests.injectorAt(helper, MODEL);
        var network = manager(helper).create("Base", helper.getLevel().dimension(), owner);
        manager(helper).joinInjector(model, network, owner);
        ItemStack card = ModItems.CONFIG_CARD.toStack();
        card.set(ModDataComponents.MACHINE_CONFIG.get(), MachineConfigSnapshot.copyOf(model));

        ServerPlayer guest = testPlayer(helper, "ag-guest");
        for (ServerPlayer player : List.of(owner, guest)) {
            player.setPos(helper.absoluteVec(new Vec3(4.5, 2.0, 6.5)));
            player.setItemInHand(InteractionHand.MAIN_HAND, card.copy());
        }
        EnergyInjectorBlockEntity next = LogicPadTests.injectorAt(helper, WALL.getFirst());
        EnergyInjectorBlockEntity theirs = LogicPadTests.injectorAt(helper, WALL.get(1));
        ServerPlayer stranger = testPlayer(helper, "ag-stranger");
        var another = manager(helper).create("Theirs", helper.getLevel().dimension(), stranger);
        manager(helper).joinInjector(theirs, another, stranger);

        MachineCardMenu window = open(helper, guest, WALL.getFirst());
        helper.assertValueEqual(window.head().network(), MachineCardMenu.CardNetwork.NOT_YOURS, "what the window says of a network that is not the guest's");
        press(helper, guest, MachineCardMenu.BUTTON_SET_UP);
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    helper.assertTrue(next.networkId() == null, "a guest put an injector on a network they may not use");
                    MachineCardMenu own = open(helper, owner, WALL.getFirst());
                    helper.assertValueEqual(own.head().network() + ", " + own.head().foreign(), MachineCardMenu.CardNetwork.FINE + ", 1",
                            "the network for its owner, and the injectors on others' networks");
                    press(helper, owner, MachineCardMenu.BUTTON_SET_UP);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    helper.assertValueEqual(next.networkId(), network, "the network of the next injector");
                    helper.assertValueEqual(theirs.networkId(), another, "the network of a stranger's injector");
                    // Without the network a card still has sides to set, and those of a stranger's injector are the stranger's too.
                    open(helper, owner, WALL.getFirst());
                    press(helper, owner, MachineCardMenu.BUTTON_PART_BASE + CardPart.NETWORK.ordinal());
                    MachineCardMenu own = open(helper, owner, WALL.getFirst());
                    helper.assertValueEqual(own.head().machines().size() + " and " + own.head().foreign(), "1 and 1",
                            "the owner's injectors and the stranger's, for a card that leaves the network out");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ what it pays and gives back

    /** Settings go on all of them, and upgrades on the nearest first until they run out; one that gets none keeps what it had. */
    @GameTest(template = ARENA)
    public static void theNearestAreFittedFirstAndAllAreSet(GameTestHelper helper) {
        MachineBlockEntity model = placed(helper, MODEL, shifter());
        fit(model, "tier", ModItems.DIAMOND_TIER_UPGRADE.get(), 1);
        fit(model, "speed", ModItems.SPEED_UPGRADE.get(), 2);
        model.setRedstoneMode(RedstoneMode.WITH_SIGNAL);
        ServerPlayer player = withACardOf(helper, MODEL);
        wall(helper, shifter());
        WALL.forEach(pos -> fit(machine(helper, pos), "tier", ModItems.IRON_TIER_UPGRADE.get(), 1));
        give(player, ModItems.DIAMOND_TIER_UPGRADE.get(), 3);
        give(player, ModItems.SPEED_UPGRADE.get(), 5);
        MachineCardMenu window = openOnAll(helper, player, WALL.getFirst());
        MachineSurvey.Result found = window.state().found();
        helper.assertValueEqual(found.wanting(), 4, "machines the window says there is not enough for");
        helper.assertValueEqual(costs(found), "needs 12 speed_upgrade, 5 carried; needs 6 diamond_tier_upgrade, 3 carried", "what it needs");
        helper.assertValueEqual(found.back().stream().map(back -> back.count() + " " + id(back.item())).toList(), List.of("3 iron_tier_upgrade"), "what comes back");
        List<String> said = MachineCardWindowText.facts(window.head(), window.state()).stream().map(fact -> inEnglish(fact.text())).toList();
        helper.assertValueEqual(said, List.of("Not enough items for 4 machines", "10 upgrades missing"), "what the window says in red");
        press(helper, player, MachineCardMenu.BUTTON_SET_UP);
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "Set Up closes the window");
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    over(helper, player);
                    List<BlockPos> order = window.head().machines();
                    List<String> got = new ArrayList<>();
                    for (BlockPos at : order) {
                        MachineBlockEntity machine = (MachineBlockEntity) Objects.requireNonNull(helper.getLevel().getBlockEntity(at));
                        got.add(fitted(machine));
                        helper.assertValueEqual(machine.redstoneMode(), RedstoneMode.WITH_SIGNAL, "the redstone mode of a machine");
                    }
                    helper.assertValueEqual(got, List.of("{speed=2 speed_upgrade, tier=1 diamond_tier_upgrade}", "{speed=2 speed_upgrade, tier=1 diamond_tier_upgrade}",
                            "{speed=1 speed_upgrade, tier=1 diamond_tier_upgrade}", "{tier=1 iron_tier_upgrade}", "{tier=1 iron_tier_upgrade}", "{tier=1 iron_tier_upgrade}"),
                            "what is in them, the nearest first");
                    helper.assertValueEqual(carried(player, ModItems.IRON_TIER_UPGRADE.get()), 3, "old tiers back with the player");
                    helper.assertTrue(saidLast(player).contains(SAYS + "wanting"), "the last word says that some lack something: " + saidLast(player));
                })
                .thenSucceed();
    }

    /**
     * A machine that works in the world takes everything there is without its Filter: one that is to have one nobody can pay for is not told
     * where and at what to work, and everything else goes on it. With the Filter paid it gets it all.
     */
    @GameTest(template = ARENA)
    public static void aMachineWhoseFilterIsMissingIsNotSetToWork(GameTestHelper helper) {
        int kinds = 0;
        for (Block block : List.of(shifter(), ModBlocks.HARVESTER.get(), ModBlocks.PUMP.get(), ModBlocks.ARC_PYLON.get())) {
            AreaMachineBlockEntity model = (AreaMachineBlockEntity) placed(helper, MODEL, block);
            CardContents.of(model).settings().stream().filter(setting -> setting.key().equals("area")).findFirst().orElseThrow()
                    .write().accept("1,2,1,2,1,2", null);
            model.setMode(model.modes().size() - 1);
            model.setRedstoneMode(RedstoneMode.WITH_SIGNAL);
            CardContents.Slot filter = slot(model, "filter");
            filter.handler().setStackInSlot(filter.slot(), aFilter(Items.GOLD_INGOT));
            MachineConfigSnapshot card = MachineConfigSnapshot.copyOf(model);
            for (boolean paid : new boolean[]{false, true}) {
                String what = block.getName().getString() + (paid ? " with" : " without") + " its Filter paid: ";
                helper.setBlock(WALL.getFirst(), Blocks.AIR);
                AreaMachineBlockEntity next = (AreaMachineBlockEntity) placed(helper, WALL.getFirst(), block);
                WorkArea area = next.area();
                int mode = next.mode();
                ServerPlayer player = testPlayer(helper, "ag-card");
                player.getInventory().clearContent();
                if (paid) {
                    give(player, ModItems.FILTER.get(), 1);
                }
                MachineRun.now(player, card, next);
                helper.assertValueEqual(next.redstoneMode(), RedstoneMode.WITH_SIGNAL, what + "its redstone mode");
                helper.assertValueEqual(next.area(), paid ? model.area() : area, what + "its area");
                helper.assertValueEqual(next.mode(), paid ? model.mode() : mode, what + "its mode");
                helper.assertValueEqual(FilterItem.isConfigured(in(next, "filter")), paid, what + "a Filter in its slot");
            }
            kinds++;
        }
        helper.assertValueEqual(kinds, 4, "the rig: machines looked at");
        helper.succeed();
    }

    /** What one blast furnace was set to means nothing to the other kind: the window has no switch for it, so it stays as it is. */
    @GameTest(template = ARENA)
    public static void whatAMachineLearnedIsForItsOwnKind(GameTestHelper helper) {
        MachineBlockEntity electric = placed(helper, MODEL, ModBlocks.ELECTRIC_BLAST_FURNACE.get());
        MachineBlockEntity crude = placed(helper, WALL.getFirst(), ModBlocks.CRUDE_BLAST_FURNACE.get());
        ((BlastFurnace) electric).setMode(BlastMode.SMELTING);
        MachineConfigSnapshot card = MachineConfigSnapshot.copyOf(electric);
        helper.assertFalse(card.partsFor(crude).contains(CardPart.WORK), "the window has a switch for the mode of another kind");
        MachineRun.now(testPlayer(helper, "ag-card"), card, crude);
        helper.assertValueEqual(((BlastFurnace) crude).mode(), BlastMode.ALLOYS, "the mode of a furnace of the other kind");
        MachineBlockEntity next = placed(helper, WALL.getLast(), ModBlocks.ELECTRIC_BLAST_FURNACE.get());
        MachineRun.now(testPlayer(helper, "ag-card"), card, next);
        helper.assertValueEqual(((BlastFurnace) next).mode(), BlastMode.SMELTING, "the mode of a furnace of its own kind");
        helper.succeed();
    }

    /** Upgrades somebody gave a name are others to a bag: a machine keeps the ones it has where fewer plain ones came. */
    @GameTest(template = ARENA)
    public static void noMachineEndsWithFewerUpgradesThanItHad(GameTestHelper helper) {
        ServerPlayer player = withAShifter(helper, "speed", ModItems.SPEED_UPGRADE.get(), 4);
        MachineBlockEntity next = placed(helper, WALL.getFirst(), shifter());
        for (int carried : new int[]{1, 3}) {
            CardContents.Slot slot = slot(next, "speed");
            ItemStack named = new ItemStack(ModItems.SPEED_UPGRADE.get(), 2);
            named.set(DataComponents.CUSTOM_NAME, Component.literal("Zoom"));
            slot.handler().setStackInSlot(slot.slot(), named);
            player.getInventory().items.forEach(stack -> {
                if (!stack.is(ModItems.CONFIG_CARD.get())) {
                    stack.setCount(0);
                }
            });
            give(player, ModItems.SPEED_UPGRADE.get(), carried);
            MachineSurvey.Result found = open(helper, player, WALL.getFirst()).state().found();
            player.closeContainer();
            helper.assertValueEqual(found.back().stream().mapToInt(MachineSurvey.Back::count).sum(), carried < 2 ? 0 : 2,
                    "upgrades the window says come back, with " + carried + " to pay with");
            MachineRun.now(player, onTheCard(player), next);
            helper.assertValueEqual(in(next, "speed").getCount(), Math.max(2, carried), "upgrades in a machine that had 2, with " + carried + " to pay with");
            helper.assertValueEqual(in(next, "speed").has(DataComponents.CUSTOM_NAME), carried < 2, "whether they are the old ones, with " + carried + " to pay with");
            helper.assertValueEqual(carried(player, ModItems.SPEED_UPGRADE.get()), carried < 2 ? carried : 2, "upgrades the player has afterwards");
        }
        helper.succeed();
    }

    private static String id(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
    }

    private static String costs(MachineSurvey.Result found) {
        return String.join("; ", found.costs().stream().map(cost -> "needs " + cost.needed() + " " + id(cost.item()) + ", " + cost.carried() + " carried"
                + (cost.stored() > 0 ? ", " + cost.stored() + " stored" : "")).toList());
    }

    /** Everything a slot of a machine may have on a card, and where it may be. */
    private static final class Books {
        private final Map<Item, Long> counted = new LinkedHashMap<>();

        void add(ItemStack stack) {
            if (!stack.isEmpty()) {
                counted.merge(stack.getItem(), (long) stack.getCount(), Long::sum);
            }
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Books books && books.counted.equals(counted);
        }

        @Override
        public int hashCode() {
            return counted.hashCode();
        }

        @Override
        public String toString() {
            Map<String, Long> sorted = new TreeMap<>();
            counted.forEach((item, count) -> sorted.put(BuiltInRegistries.ITEM.getKey(item).getPath(), count));
            return sorted.toString();
        }
    }

    private static Books everything(GameTestHelper helper, ServerPlayer player, List<BlockPos> machines, StandInSystem system) {
        Books books = new Books();
        for (BlockPos pos : machines) {
            CardContents.of(machine(helper, pos)).slots().forEach(slot -> books.add(slot.handler().getStackInSlot(slot.slot())));
        }
        player.getInventory().items.forEach(books::add);
        books.add(player.getOffhandItem());
        onTheFloor(helper).forEach(entity -> books.add(entity.getItem()));
        List<Item> kinds = new ArrayList<>(TIERS);
        parts().stream().map(ItemStack::getItem).filter(item -> !kinds.contains(item)).forEach(kinds::add);
        for (Item kind : kinds) {
            ItemStack plain = new ItemStack(kind);
            long held = system.holds(plain);
            if (held > 0) {
                books.counted.merge(plain.getItem(), held, Long::sum);
            }
        }
        return books;
    }

    private static final List<Item> TIERS = List.of(ModItems.IRON_TIER_UPGRADE.get(), ModItems.GOLD_TIER_UPGRADE.get(), ModItems.DIAMOND_TIER_UPGRADE.get(),
            ModItems.NETHERITE_TIER_UPGRADE.get(), ModItems.ULTIMATE_TIER_UPGRADE.get());

    private static void fillAtRandom(MachineBlockEntity machine, RandomSource random) {
        for (CardContents.Slot slot : CardContents.of(machine).slots()) {
            ItemStack what = ItemStack.EMPTY;
            if (random.nextInt(3) > 0) {
                what = switch (slot.key()) {
                    case "tier" -> new ItemStack(TIERS.get(random.nextInt(TIERS.size())));
                    case "filter" -> random.nextBoolean() ? aFilter(random.nextBoolean() ? Items.GOLD_INGOT : Items.COAL) : ModItems.FILTER.toStack();
                    default -> parts().stream().filter(part -> slot.handler().isItemValid(slot.slot(), part)).findFirst()
                            .map(part -> part.copyWithCount(1 + random.nextInt(slot.handler().getSlotLimit(slot.slot())))).orElse(ItemStack.EMPTY);
                };
            }
            slot.handler().setStackInSlot(slot.slot(), what);
        }
    }

    /**
     * Walls of random machines with random things in them, a player and a storage system with random upgrades, and a full
     * inventory now and then: whatever a run does, every upgrade and every Filter is there once. The window says before how many
     * will go without, and with exactly what it says is missing none does.
     */
    @GameTest(template = ARENA, timeoutTicks = 1200)
    public static void nothingARunTouchesIsLostOrMade(GameTestHelper helper) {
        RandomSource random = RandomSource.create(SEED);
        List<Block> kinds = List.of(shifter(), ModBlocks.HARVESTER.get(), ModBlocks.CRYSTAL_CHARGER.get(), ModBlocks.ENERGY_INJECTOR.get(),
                ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, dev.symo.actualgenerators.machine.MachineTier.DIAMOND).get());
        BlockPos post = new BlockPos(8, 1, 1);
        List<String> wrong = new ArrayList<>();
        int[] paid = new int[2];
        List<BlockPos> all = new ArrayList<>(WALL);
        all.add(MODEL);
        var sequence = helper.startSequence();
        for (int round = 0; round < 60; round++) {
            int number = round;
            Runnable[] check = new Runnable[1];
            sequence.thenExecute(() -> {
                Block kind = kinds.get(random.nextInt(kinds.size()));
                all.forEach(pos -> {
                    helper.setBlock(pos, Blocks.AIR);
                    fillAtRandom(placed(helper, pos, kind), random);
                });
                onTheFloor(helper).forEach(ItemEntity::discard);
                ServerPlayer player = withACardOf(helper, MODEL);
                StandInSystem system = new StandInSystem(random.nextBoolean() ? 10_000 : 0);
                boolean linked = random.nextBoolean();
                for (ItemStack part : parts()) {
                    ItemStack plain = new ItemStack(part.getItem());
                    if (random.nextBoolean()) {
                        give(player, part.getItem(), random.nextInt(14));
                    }
                    if (linked && random.nextBoolean()) {
                        system.with(plain, random.nextInt(14));
                    }
                }
                // A full one: what comes out falls to the feet or not, slot by slot, and the window counts in whole kinds.
                boolean stuffed = random.nextInt(4) == 0;
                if (stuffed) {
                    while (player.getInventory().getFreeSlot() >= 0) {
                        player.getInventory().setItem(player.getInventory().getFreeSlot(), new ItemStack(Items.DIRT, 64));
                    }
                }
                if (linked) {
                    player.getMainHandItem().set(ModDataComponents.CARD_LINK.get(), new StandInLink(helper, post, system).link());
                }
                BlockPos first = WALL.get(random.nextInt(WALL.size()));
                MachineCardMenu window = openOnAll(helper, player, first);
                MachineSurvey.Result found = window.state().found();
                if (random.nextBoolean() && found.wanting() > 0 && !stuffed) {
                    // Exactly what is missing, and then nobody goes without.
                    found.costs().forEach(cost -> {
                        int lacks = (int) Math.max(0, cost.needed() - cost.carried() - cost.stored());
                        give(player, cost.item().getItem(), lacks);
                    });
                    window = openOnAll(helper, player, first);
                    found = window.state().found();
                    if (found.wanting() > 0) {
                        wrong.add(number + ": with all that was missing there are still " + found.wanting() + " without, " + costs(found));
                    }
                }
                MachineSurvey.Result said = found;
                Books before = everything(helper, player, all, system);
                String card = fitted(machine(helper, MODEL));
                MachineConfigSnapshot held = onTheCard(player);
                press(helper, player, MachineCardMenu.BUTTON_SET_UP);
                check[0] = () -> {
                    over(helper, player);
                    Books after = everything(helper, player, all, system);
                    String what = number + ", " + BuiltInRegistries.BLOCK.getKey(kind).getPath() + (linked ? " with a system" : "") + ", " + card;
                    if (!after.equals(before)) {
                        wrong.add(what + ": there were " + before + " and there are " + after);
                    }
                    long without = WALL.stream().filter(pos -> lacks(helper, held, machine(helper, pos))).count();
                    if (without != said.wanting() && !stuffed) {
                        wrong.add(what + ": " + without + " lack something, and the window said " + said.wanting() + " would");
                    }
                    paid[said.wanting() > 0 ? 1 : 0]++;
                };
            }).thenIdle(2).thenExecute(() -> check[0].run());
        }
        sequence.thenExecute(() -> {
            wrong.forEach(what -> ActualGenerators.LOGGER.info("[card] {}", what));
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " runs went wrong, every one in the log as [card]: " + String.join("; ", wrong.stream().limit(3).toList()));
            helper.assertTrue(paid[0] > 10 && paid[1] > 10, "the rig: runs with enough and without, " + Arrays.toString(paid));
        }).thenSucceed();
    }

    /** Whether a slot of this machine has less than the card gives it. */
    private static boolean lacks(GameTestHelper helper, MachineConfigSnapshot card, MachineBlockEntity machine) {
        for (CardContents.Slot slot : CardContents.of(machine).slots()) {
            ItemStack there = slot.handler().getStackInSlot(slot.slot());
            MachineConfigSnapshot.Fitted fitted = card.fitted().get(slot.key());
            FilterContents filter = card.filters().get(slot.key());
            if (filter != null && !FilterItem.contents(there).equals(filter)
                    || fitted != null && fitted.count() > 0 && (there.getCount() < fitted.count() || !id(there).equals(fitted.item().getPath()))) {
                return true;
            }
        }
        return false;
    }

    /** What comes out of one machine is for the next ones, and the window counts it in; with a full inventory it lies at the feet, and it does not. */
    @GameTest(template = ARENA)
    public static void whatFallsToTheFeetPaysForNothing(GameTestHelper helper) {
        List<BlockPos> three = WALL.subList(0, 3);
        for (boolean full : new boolean[]{false, true}) {
            three.forEach(pos -> {
                helper.setBlock(pos, Blocks.AIR);
                placed(helper, pos, shifter());
            });
            fit(machine(helper, three.getFirst()), "speed", ModItems.SPEED_UPGRADE.get(), 3);
            ServerPlayer player = withAShifter(helper, "speed", ModItems.SPEED_UPGRADE.get(), 1);
            while (full && player.getInventory().getFreeSlot() >= 0) {
                player.getInventory().setItem(player.getInventory().getFreeSlot(), new ItemStack(Items.DIRT, 64));
            }
            MachineSurvey.Result found = openOnAll(helper, player, three.getFirst()).state().found();
            helper.assertValueEqual(found.wanting() + " without, " + costs(found), full ? "2 without, needs 2 speed_upgrade, 0 carried" : "0 without, ",
                    "the window of a player with " + (full ? "a full" : "an empty") + " inventory");
            for (BlockPos pos : three) {
                MachineRun.now(player, onTheCard(player), machine(helper, pos));
            }
            helper.assertValueEqual(three.stream().map(pos -> in(machine(helper, pos), "speed").getCount()).toList(), full ? List.of(1, 0, 0) : List.of(1, 1, 1),
                    "what is in them then");
        }
        helper.succeed();
    }

    /** What the inventory has no room for goes into the system, and what neither takes lies at the player's feet. */
    @GameTest(template = ARENA)
    public static void whatComesOutGoesToTheInventoryTheSystemAndTheFeet(GameTestHelper helper) {
        ServerPlayer player = withAShifter(helper, "tier", ModItems.DIAMOND_TIER_UPGRADE.get(), 1);
        List<BlockPos> three = WALL.subList(0, 3);
        three.forEach(pos -> placed(helper, pos, shifter()));
        fit(machine(helper, three.get(0)), "tier", ModItems.IRON_TIER_UPGRADE.get(), 1);
        fit(machine(helper, three.get(1)), "tier", ModItems.GOLD_TIER_UPGRADE.get(), 1);
        fit(machine(helper, three.get(2)), "tier", ModItems.NETHERITE_TIER_UPGRADE.get(), 1);
        StandInSystem system = new StandInSystem(4).with(ModItems.DIAMOND_TIER_UPGRADE.toStack(), 3);
        player.getMainHandItem().set(ModDataComponents.CARD_LINK.get(), new StandInLink(helper, new BlockPos(8, 1, 1), system).link());
        while (player.getInventory().getFreeSlot() >= 0) {
            player.getInventory().setItem(player.getInventory().getFreeSlot(), new ItemStack(Items.DIRT, 64));
        }
        player.getInventory().setItem(20, ItemStack.EMPTY);
        system.with(new ItemStack(Items.STONE), 1);
        openOnAll(helper, player, three.getFirst());
        press(helper, player, MachineCardMenu.BUTTON_SET_UP);
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    over(helper, player);
                    helper.assertValueEqual(carried(player, ModItems.IRON_TIER_UPGRADE.get()), 1, "the first old one in the last free slot");
                    helper.assertValueEqual(system.holds(ModItems.GOLD_TIER_UPGRADE.toStack()), 1L, "the second in the system");
                    helper.assertValueEqual(system.holds(ModItems.NETHERITE_TIER_UPGRADE.toStack()), 1L, "the third in the system, where a place came free");
                    helper.assertValueEqual(onTheFloor(helper).size(), 0, "things at the feet");
                })
                .thenSucceed();
    }

    /** Whoever builds in creative is asked for nothing, and a press on "All" says so. */
    @GameTest(template = ARENA)
    public static void inCreativeNothingIsPaid(GameTestHelper helper) {
        ServerPlayer player = withAShifter(helper, "speed", ModItems.SPEED_UPGRADE.get(), 4);
        player.getAbilities().instabuild = true;
        wall(helper, shifter());
        MachineCardMenu window = openOnAll(helper, player, WALL.getFirst());
        helper.assertTrue(window.state().found().endless() && window.state().found().wanting() == 0, "nobody goes without: " + window.state().found());
        press(helper, player, MachineCardMenu.BUTTON_SET_UP);
        helper.startSequence().thenIdle(2)
                .thenExecute(() -> WALL.forEach(pos -> helper.assertValueEqual(in(machine(helper, pos), "speed").getCount(), 4, "speed upgrades in creative")))
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the off hand

    private static void place(GameTestHelper helper, ServerPlayer player, Block block, BlockPos pos) {
        helper.setBlock(pos.below(), Blocks.STONE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(block, 4));
        BlockPos floor = helper.absolutePos(pos.below());
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(floor.getCenter().relative(Direction.UP, 0.5), Direction.UP, floor, false));
    }

    /**
     * A machine placed with its card in the off hand stands there set up, out of the inventory. One of another kind, one in the
     * main hand of a player whose card is of another, and one a claim takes back again cost nothing, and are as they always were.
     */
    @GameTest(template = ARENA)
    public static void aMachinePlacedWithItsCardInTheOffHandIsSetUp(GameTestHelper helper) {
        MachineBlockEntity model = placed(helper, MODEL, shifter());
        model.setRedstoneMode(RedstoneMode.WITH_SIGNAL);
        fit(model, "speed", ModItems.SPEED_UPGRADE.get(), 2);
        ServerPlayer player = withACardOf(helper, MODEL);
        player.setItemInHand(InteractionHand.OFF_HAND, player.getMainHandItem().copy());
        give(player, ModItems.SPEED_UPGRADE.get(), 9);
        BlockPos claimed = new BlockPos(7, 2, 4);
        BlockPos other = new BlockPos(1, 2, 4);
        Consumer<BlockEvent.EntityPlaceEvent> claim = event -> {
            if (event.getPos().equals(helper.absolutePos(claimed))) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, claim);
        try {
            place(helper, player, shifter(), WALL.getFirst());
            place(helper, player, shifter(), claimed);
            place(helper, player, ModBlocks.HARVESTER.get(), other);
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    helper.assertValueEqual(machine(helper, WALL.getFirst()).redstoneMode() + ", " + fitted(machine(helper, WALL.getFirst())),
                            RedstoneMode.WITH_SIGNAL + ", {speed=2 speed_upgrade}", "the machine that was placed with its card in the off hand");
                    helper.assertBlockPresent(Blocks.AIR, claimed);
                    helper.assertValueEqual(fitted(machine(helper, other)), "{}", "a machine of another kind");
                    helper.assertValueEqual(carried(player, ModItems.SPEED_UPGRADE.get()), 7, "speed upgrades left of nine");
                    helper.assertValueEqual(onTheFloor(helper).size(), 0, "things on the floor");
                    helper.assertTrue(saidLast(player).contains(SAYS + "done.one"), "the last word: " + saidLast(player));
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the window

    /** It is open while the card with this machine on it is in the hand, the machine stands and the player is by it. */
    @GameTest(template = ARENA)
    public static void theWindowShutsWithoutItsCardOrItsMachine(GameTestHelper helper) {
        ServerPlayer player = withAShifter(helper, "speed", ModItems.SPEED_UPGRADE.get(), 1);
        placed(helper, WALL.getFirst(), shifter());
        MachineCardMenu window = open(helper, player, WALL.getFirst());
        ItemStack card = player.getMainHandItem();
        helper.assertTrue(window.stillValid(player), "with the card in the hand it is open");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        helper.assertTrue(!window.stillValid(player) && !window.clickMenuButton(player, MachineCardMenu.BUTTON_SET_UP), "with a stick it shuts and sets nothing up");
        player.setItemInHand(InteractionHand.MAIN_HAND, card);
        helper.assertTrue(window.stillValid(player), "the rig: with the card again it is open");
        Vec3 there = player.position();
        player.setPos(there.add(40, 0, 0));
        helper.assertTrue(!window.stillValid(player), "forty blocks away it shuts");
        player.setPos(there);
        helper.setBlock(WALL.getFirst(), Blocks.AIR);
        helper.assertTrue(!window.stillValid(player), "without the machine it shuts");
        helper.succeed();
    }

    /** Every system a card is linked to, and every reason it pays nothing. */
    static List<LinkedSystems.Trouble> troubles() {
        List<LinkedSystems.Trouble> troubles = new ArrayList<>();
        for (String system : List.of("ae2", "refinedstorage")) {
            for (Reach why : Reach.values()) {
                if (why != Reach.FINE) {
                    troubles.add(new LinkedSystems.Trouble(system, why));
                }
            }
        }
        return troubles;
    }

    /** What a press may lack of so many pads or machines, in every mixture. */
    static List<List<PadSurvey.Cost>> shortages(int count) {
        PadSurvey.Cost pads = new PadSurvey.Cost(ModItems.LOGIC_PAD.toStack(), count, 0, 0);
        PadSurvey.Cost filters = new PadSurvey.Cost(ModItems.FILTER.toStack(), count * 6, 0, 0);
        PadSurvey.Cost upgrades = new PadSurvey.Cost(ModItems.SPEED_UPGRADE.toStack(), count * 8, 0, 0);
        return List.of(List.of(pads), List.of(filters), List.of(upgrades), List.of(pads, filters), List.of(pads, upgrades), List.of(filters, upgrades),
                List.of(pads, filters, upgrades));
    }

    /** Every line of the window fits its place in both languages, whatever it says, and so does what the card says over the hotbar. */
    @GameTest(template = EMPTY)
    public static void everyLineOfTheWindowFitsItsPlace(GameTestHelper helper) {
        Map<String, String> failures = new LinkedHashMap<>();
        int[] measured = {0};
        int[] counts = {1, 2, 256, 4_096};
        List<Block> kinds = ModBlocks.BLOCKS.getEntries().stream().map(entry -> (Block) entry.get())
                .filter(block -> block instanceof EntityBlock holder && holder.newBlockEntity(BlockPos.ZERO, block.defaultBlockState()) instanceof MachineBlockEntity).toList();
        Set<String> goods = new TreeSet<>();
        kinds.forEach(block -> goods.addAll(goodsOf((MachineBlockEntity) ((EntityBlock) block).newBlockEntity(BlockPos.ZERO, block.defaultBlockState())).keySet()));
        goods.add("tool");
        // One line stands where the costs do, in a window that has none.
        List<dev.symo.actualgenerators.menu.MachineLayout.Box> places = new ArrayList<>(MachineCardMenu.chrome());
        places.add(MachineCardMenu.NO_COSTS);
        for (Map.Entry<String, Map<String, String>> language : MachineWindowText.languages().entrySet()) {
            PadWindowTests.LineCheck line = new PadWindowTests.LineCheck(language.getKey(), language.getValue(), places, failures, measured);
            for (Block kind : kinds) {
                line.fitsSqueezed("the title", MachineCardWindowText.title(kind));
                line.placed("what it was copied from", MachineCardWindowText.from(kind));
            }
            line.fits(MachineCardWindowText.takes());
            line.fits(MachineCardWindowText.thisOne());
            line.fits(MachineCardWindowText.cancel());
            line.fits(MachineCardWindowText.noCosts());
            line.fits(MachineCardWindowText.comesBack());
            for (int count : counts) {
                line.fitsAsWritten("All connected", MachineCardWindowText.touching(count));
                line.fitsAsWritten("Set Up", MachineCardWindowText.setUp(count));
                for (int index = 0; index < MachineCardMenu.BACKS; index++) {
                    line.fitsAsWritten("how many come back", MachineCardWindowText.back(index, new MachineSurvey.Back(ModItems.SPEED_UPGRADE.toStack(), count * 8)));
                }
                for (int index = 0; index < MachineCardMenu.COSTS; index++) {
                    for (long stored : new long[]{0, count * 8L, Long.MAX_VALUE >> 1}) {
                        for (boolean endless : new boolean[]{false, true}) {
                            CostText.of(MachineCardMenu.cost(index), new PadSurvey.Cost(ModItems.SPEED_UPGRADE.toStack(), count * 8, count * 8L, stored), endless)
                                    .forEach(each -> line.fitsAsWritten("what it takes", each));
                        }
                    }
                }
            }
            List<PadAreaWindowText.Fact> facts = new ArrayList<>();
            int everyPart = (1 << CardPart.values().length) - 1;
            for (int count : counts) {
                for (List<PadSurvey.Cost> costs : shortages(count)) {
                    for (MachineCardMenu.CardNetwork network : MachineCardMenu.CardNetwork.values()) {
                        MachineSurvey.Result found = new MachineSurvey.Result(count, count, false, costs, List.of());
                        List<BlockPos> spots = java.util.Collections.nCopies(count, BlockPos.ZERO);
                        // One thing at a time: the window shows the first five, and each of them has to fit.
                        facts.addAll(facts(head(List.of(CardPart.values()), network, Optional.empty(), List.of(), List.of(), 0, false), new MachineCardMenu.State(everyPart, true, found)));
                        facts.addAll(facts(head(List.of(CardPart.SIDES), MachineCardMenu.CardNetwork.FINE, Optional.empty(), List.of(), spots, 0, true),
                                new MachineCardMenu.State(1, true, MachineSurvey.Result.NOTHING)));
                        facts.addAll(facts(head(List.of(CardPart.SIDES), MachineCardMenu.CardNetwork.FINE, Optional.empty(), List.of(), spots, count, true),
                                new MachineCardMenu.State(1, true, MachineSurvey.Result.NOTHING)));
                    }
                }
            }
            for (LinkedSystems.Trouble trouble : troubles()) {
                facts.addAll(facts(head(List.of(CardPart.SIDES), MachineCardMenu.CardNetwork.FINE, Optional.of(trouble), List.of(), List.of(), 0, false),
                        new MachineCardMenu.State(1, false, MachineSurvey.Result.NOTHING)));
            }
            for (String one : goods) {
                for (String other : goods) {
                    facts.addAll(facts(head(List.of(CardPart.SIDES), MachineCardMenu.CardNetwork.FINE, Optional.empty(), one.equals(other) ? List.of(one) : List.of(one, other),
                            List.of(), 0, false), new MachineCardMenu.State(1, false, MachineSurvey.Result.NOTHING)));
                }
            }
            facts.addAll(facts(head(List.of(), MachineCardMenu.CardNetwork.FINE, Optional.empty(), List.of(), List.of(), 0, false),
                    new MachineCardMenu.State(0, false, MachineSurvey.Result.NOTHING)));
            facts.addAll(facts(head(List.of(CardPart.SIDES), MachineCardMenu.CardNetwork.FINE, Optional.empty(), List.of(), List.of(), 0, false),
                    new MachineCardMenu.State(0, false, MachineSurvey.Result.NOTHING)));
            Set<String> said = new TreeSet<>();
            facts.forEach(fact -> {
                said.add(key(fact.text()));
                line.fitsAsWritten(key(fact.text()), MachineCardWindowText.fact(0, fact));
            });
            helper.assertTrue(said.size() >= 15, "the sweep saw " + said.size() + " kinds of line, too few to mean anything: " + said);
        }
        helper.assertTrue(failures.isEmpty(), failures.size() + " lines do not fit: " + String.join("; ", failures.values()));
        helper.assertTrue(measured[0] > 1_000, "the rig: lines measured, " + measured[0]);
        helper.succeed();
    }

    private static MachineCardMenu.Head head(List<CardPart> parts, MachineCardMenu.CardNetwork network, Optional<LinkedSystems.Trouble> trouble, List<String> left,
                                             List<BlockPos> others, int foreign, boolean more) {
        return new MachineCardMenu.Head(shifter(), Optional.empty(), parts, network, trouble, left, List.of(BlockPos.ZERO), others, foreign, more);
    }

    private static List<PadAreaWindowText.Fact> facts(MachineCardMenu.Head head, MachineCardMenu.State state) {
        return MachineCardWindowText.facts(head, state);
    }

    // ------------------------------------------------------------------ the storage system a card is linked to

    /** A way into a system that a card is linked at, without a mod for it: a block in this test's own place. */
    static final class StandInLink implements LinkedSystems.Kind {
        private static int made;

        private final String id = "stand_in_" + made++;
        private final BlockPos at;
        private final ServerLevel level;
        final StandInSystem system;
        Reach reach = Reach.FINE;
        int asked;

        StandInLink(GameTestHelper helper, BlockPos post, StandInSystem system) {
            this.system = system;
            this.level = helper.getLevel();
            this.at = helper.absolutePos(post);
            helper.setBlock(post, Blocks.LODESTONE);
            LinkedSystems.ask(this);
        }

        CardLink link() {
            return new CardLink(id, net.minecraft.core.GlobalPos.of(level.dimension(), at));
        }

        @Override
        public String id() {
            return id;
        }

        @Override
        public boolean linksAt(Level level, BlockPos pos) {
            return level == this.level && pos.equals(at) && level.getBlockState(pos).is(Blocks.LODESTONE);
        }

        @Override
        public LinkedSystems.Answer reach(ServerPlayer player, ServerLevel level, BlockPos pos) {
            asked++;
            return reach == Reach.FINE ? new LinkedSystems.Answer(Reach.FINE, new StandInSystem.WayIn(system)) : LinkedSystems.Answer.no(reach);
        }
    }

    /**
     * Sneak and use on a block of a system links the card, whatever is on it; a use in the air clears the card and keeps the
     * link, and one while sneaking takes the link away and nothing else. The tooltip names the system and the way to undo it.
     */
    @GameTest(template = ARENA)
    public static void aCardIsLinkedAndTheLinkIsItsOwn(GameTestHelper helper) {
        ServerPlayer player = withAShifter(helper, "speed", ModItems.SPEED_UPGRADE.get(), 1);
        BlockPos post = new BlockPos(6, 2, 8);
        StandInLink system = new StandInLink(helper, post, new StandInSystem(100));
        MachineConfigSnapshot before = onTheCard(player);
        rightClick(helper, player, post, true);
        helper.assertValueEqual(LinkedSystems.linkOf(player.getMainHandItem()), system.link(), "the link of a card that was used on the system while sneaking");
        helper.assertValueEqual(onTheCard(player), before, "the machine on it");
        helper.assertTrue(saidLast(player).contains("item.actualgenerators.config_card.linked"), "what it says: " + saidLast(player));
        List<String> tooltip = tooltip(helper, player.getMainHandItem());
        helper.assertTrue(tooltip.contains("item.actualgenerators.config_card.tooltip.linked") && tooltip.contains("item.actualgenerators.config_card.tooltip.unlink"),
                "the tooltip of a linked card: " + tooltip);

        inTheAir(helper, player, false);
        helper.assertTrue(onTheCard(player) == null && system.link().equals(LinkedSystems.linkOf(player.getMainHandItem())),
                "a use in the air clears the card and leaves the link: " + player.getMainHandItem().getComponentsPatch());
        rightClick(helper, player, MODEL, true);
        helper.assertTrue(onTheCard(player) != null && system.link().equals(LinkedSystems.linkOf(player.getMainHandItem())), "another copy leaves the link");
        inTheAir(helper, player, true);
        helper.assertTrue(onTheCard(player) != null && LinkedSystems.linkOf(player.getMainHandItem()) == null,
                "a use in the air while sneaking takes the link and leaves the machine: " + player.getMainHandItem().getComponentsPatch());
        helper.assertTrue(!tooltip(helper, player.getMainHandItem()).contains("item.actualgenerators.config_card.tooltip.linked"), "the tooltip names no link any more");
        helper.succeed();
    }

    private static void inTheAir(GameTestHelper helper, ServerPlayer player, boolean sneaking) {
        player.setShiftKeyDown(sneaking);
        player.setXRot(-90.0F);
        player.getCooldowns().removeCooldown(ModItems.CONFIG_CARD.get());
        ModItems.CONFIG_CARD.get().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        player.setShiftKeyDown(false);
    }

    private static List<String> tooltip(GameTestHelper helper, ItemStack card) {
        List<Component> lines = new ArrayList<>();
        card.getItem().appendHoverText(card, Item.TooltipContext.of(helper.getLevel()), lines, TooltipFlag.NORMAL);
        return lines.stream().map(MachineCardTests::key).toList();
    }

    /**
     * The inventory pays first, then the system on the card; while that does not answer, for whatever reason, its window says
     * why and the system of the pad on the copied machine pays as it did without a link.
     */
    @GameTest(template = ARENA)
    public static void theSystemOnTheCardPaysBeforeThatOfThePadsNetwork(GameTestHelper helper) {
        MachineBlockEntity model = placed(helper, MODEL, shifter());
        fit(model, "speed", ModItems.SPEED_UPGRADE.get(), 2);
        ServerPlayer owner = testPlayer(helper, "ag-card");
        // A pad on the copied machine, on a network whose other pad stands on a system.
        StandInSystem ofThePads = new StandInSystem(1_000).with(ModItems.SPEED_UPGRADE.toStack(), 30);
        BlockPos store = new BlockPos(8, 2, 1);
        ForeignInventoryTests.behindAPad(helper, store, new StandInSystem.WayIn(ofThePads));
        LogicPadTests.pad(helper, MODEL.north(), Direction.SOUTH);
        var network = manager(helper).create("Base", helper.getLevel().dimension(), owner);
        manager(helper).join(LogicPadTests.face(helper, MODEL.north(), Direction.SOUTH), network, owner);
        manager(helper).join(LogicPadTests.face(helper, store.south(), Direction.NORTH), network, owner);
        wall(helper, shifter());
        owner.setPos(helper.absoluteVec(new Vec3(4.5, 2.0, 6.5)));
        owner.setItemInHand(InteractionHand.MAIN_HAND, ModItems.CONFIG_CARD.toStack());
        StandInLink link = new StandInLink(helper, new BlockPos(8, 2, 8), new StandInSystem(1_000).with(ModItems.SPEED_UPGRADE.toStack(), 40));
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    rightClick(helper, owner, MODEL, true);
                    owner.setShiftKeyDown(false);
                    give(owner, ModItems.SPEED_UPGRADE.get(), 1);
                    helper.assertValueEqual(costs(openOnAll(helper, owner, WALL.getFirst()).state().found()), "needs 12 speed_upgrade, 1 carried, 30 stored",
                            "without a link the network's system pays");
                    owner.getMainHandItem().set(ModDataComponents.CARD_LINK.get(), link.link());
                    for (Reach reach : Reach.values()) {
                        link.reach = reach;
                        // For the one it was used on: a player opens so many windows in a tick, and each choice counts as one.
                        MachineCardMenu window = open(helper, owner, WALL.getFirst());
                        helper.assertValueEqual(costs(window.state().found()), "needs 2 speed_upgrade, 1 carried, " + (reach == Reach.FINE ? 40 : 30) + " stored",
                                "what there is with a linked system that is " + reach);
                        helper.assertValueEqual(window.head().trouble().map(LinkedSystems.Trouble::why).orElse(Reach.FINE), reach, "what the window says of the link");
                    }
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    link.reach = Reach.FINE;
                    openOnAll(helper, owner, WALL.getFirst());
                    press(helper, owner, MachineCardMenu.BUTTON_SET_UP);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    over(helper, owner);
                    helper.assertValueEqual(carried(owner, ModItems.SPEED_UPGRADE.get()) + ", " + link.system.holds(ModItems.SPEED_UPGRADE.toStack()) + ", "
                            + ofThePads.holds(ModItems.SPEED_UPGRADE.toStack()), "0, 29, 30", "left with the player, in the card's system and in the network's");
                })
                .thenSucceed();
    }

    /** A linked system is asked again in every tick of a run: whoever walks out of its range is not paid for any more. */
    @GameTest(template = ARENA)
    public static void aSystemOutOfReachPaysNoMoreInTheMiddleOfARun(GameTestHelper helper) {
        ServerPlayer player = withAShifter(helper, "speed", ModItems.SPEED_UPGRADE.get(), 1);
        List<BlockPos> many = new ArrayList<>();
        for (int x = 2; x <= 7; x++) {
            for (int y = 2; y <= 7; y++) {
                many.add(new BlockPos(x, y, 4));
                placed(helper, many.getLast(), shifter());
            }
        }
        StandInLink link = new StandInLink(helper, new BlockPos(8, 2, 8), new StandInSystem(1_000).with(ModItems.SPEED_UPGRADE.toStack(), 100));
        player.getMainHandItem().set(ModDataComponents.CARD_LINK.get(), link.link());
        MachineCardMenu window = openOnAll(helper, player, many.getFirst());
        helper.assertValueEqual(window.state().found().machines() + " machines, " + window.state().found().wanting() + " without", many.size() + " machines, 0 without", "the rig");
        press(helper, player, MachineCardMenu.BUTTON_SET_UP);
        helper.startSequence()
                .thenExecuteAfter(1, () -> {
                    long done = many.stream().filter(pos -> !in(machine(helper, pos), "speed").isEmpty()).count();
                    helper.assertTrue(MachineRun.isGoing(player) && done == MachineRun.MACHINES_A_TICK, "after a tick " + done + " machines are fitted");
                    link.reach = Reach.TOO_FAR;
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    over(helper, player);
                    long done = many.stream().filter(pos -> !in(machine(helper, pos), "speed").isEmpty()).count();
                    helper.assertValueEqual(done + " fitted, " + link.system.holds(ModItems.SPEED_UPGRADE.toStack()) + " left", "16 fitted, 84 left", "after the player walked off");
                })
                .thenSucceed();
    }

    /** What is linked to a card pays for pads as well: for a box of them, for one that a card is used on, and for one placed with it in the off hand. */
    @GameTest(template = ARENA)
    public static void theSystemOnTheCardPaysForPadsToo(GameTestHelper helper) {
        PadAreaTests.row(helper);
        ServerPlayer player = PadAreaTests.withACard(helper);
        StandInSystem system = new StandInSystem(1_000).with(ModItems.LOGIC_PAD.toStack(), 20).with(ModItems.FILTER.toStack(), 20);
        StandInLink link = new StandInLink(helper, new BlockPos(8, 1, 8), system);
        player.getMainHandItem().set(ModDataComponents.CARD_LINK.get(), link.link());
        BlockPos bare = new BlockPos(1, 2, 7);
        LogicPadTests.pad(helper, bare.north(), Direction.SOUTH);
        helper.setBlock(bare, Blocks.BARREL);
        ConfigCardItem.applyPad(player, helper.absolutePos(bare.north()), Direction.SOUTH, false);
        helper.assertValueEqual(system.holds(ModItems.FILTER.toStack()), 19L, "Filters in the system after a card was used on one pad");
        player.setItemInHand(InteractionHand.OFF_HAND, player.getMainHandItem().copy());
        ItemStack card = player.getMainHandItem();
        BlockPos second = new BlockPos(1, 2, 4);
        helper.setBlock(second, Blocks.BARREL);
        LogicPadTests.placePad(helper, player, second, Direction.NORTH, ModItems.LOGIC_PAD.toStack(1));
        player.setShiftKeyDown(false);
        helper.assertValueEqual(system.holds(ModItems.FILTER.toStack()), 18L, "Filters in the system after a pad was placed with the card in the off hand");
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.MAIN_HAND, card);
        PadAreaMenu window = PadAreaTests.overTheRow(helper, player);
        helper.assertValueEqual(window.state().found().payable(), 5, "pads the card's system pays for");
        PadAreaTests.press(helper, player, PadAreaMenu.BUTTON_PLACE);
        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(PadRun.of(player) == null, "the run is over");
                    helper.assertValueEqual(system.holds(ModItems.LOGIC_PAD.toStack()) + " pads, " + system.holds(ModItems.FILTER.toStack()) + " Filters",
                            "15 pads, 13 Filters", "left in the system after five pads");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ what a card takes, in both of its windows

    /** How many are needed, how many there are and where, red where that is not enough, and below it by name what is missing. */
    @GameTest(template = ARENA)
    public static void whatIsMissingIsSaidInNumbers(GameTestHelper helper) {
        PadSurvey.Cost pads = new PadSurvey.Cost(ModItems.LOGIC_PAD.toStack(), 32, 12, 0);
        PadSurvey.Cost filters = new PadSurvey.Cost(ModItems.FILTER.toStack(), 32, 20, 8);
        PadSurvey.Cost upgrades = new PadSurvey.Cost(ModItems.SPEED_UPGRADE.toStack(), 9, 1, 0);
        PadSurvey.Cost enough = new PadSurvey.Cost(ModItems.LOGIC_PAD.toStack(), 32, 12, 64);
        Map<String, String> said = new LinkedHashMap<>();
        for (Map.Entry<String, List<PadSurvey.Cost>> each : Map.of("pads", List.of(pads), "filters", List.of(filters), "upgrades", List.of(upgrades),
                "pads and filters", List.of(pads, filters), "all", List.of(pads, filters, upgrades), "filters and upgrades", List.of(filters, upgrades),
                "nothing", List.of(enough)).entrySet()) {
            List<PadAreaWindowText.Fact> facts = CostText.missing(each.getValue(), false);
            helper.assertTrue(facts.stream().allMatch(fact -> fact.tone() == PadWindowText.Tone.BAD), each.getKey() + ": not red");
            helper.assertTrue(CostText.missing(each.getValue(), true).isEmpty(), each.getKey() + ": nothing is missing in creative");
            said.put(each.getKey(), String.join(" / ", facts.stream().map(fact -> inEnglish(fact.text())).toList()));
        }
        Map<String, String> wanted = Map.of("pads", "20 Logic Pads missing", "filters", "4 Filters missing", "upgrades", "8 upgrades missing",
                "pads and filters", "20 Logic Pads and 4 Filters missing", "all", "20 Logic Pads and 4 Filters missing / 8 upgrades missing",
                "filters and upgrades", "4 Filters and 8 upgrades missing", "nothing", "");
        helper.assertValueEqual(said, wanted, "what the windows say is missing");

        Map<PadSurvey.Cost, String> tiles = Map.of(pads, "BAD Needs 32, BAD You have 12", filters, "BAD Needs 32, BAD 20 + 8 stored",
                enough, "GOOD Needs 32, GOOD 12 + 64 stored");
        tiles.forEach((cost, text) -> {
            for (dev.symo.actualgenerators.menu.MachineLayout.Box tile : List.of(MachineCardMenu.cost(0), PadAreaMenu.cost(0))) {
                helper.assertValueEqual(String.join(", ", CostText.of(tile, cost, false).stream()
                        .map(line -> line.tone() + " " + inEnglish(line.fit(any -> 0))).toList()), text, "a tile");
            }
        });
        helper.succeed();
    }

    // ------------------------------------------------------------------ what it costs the server

    /** [perf] A wall of 256, which is as many as one press takes: opened, chosen and set up, sixteen a tick. */
    @GameTest(template = FIELD, timeoutTicks = 400, batch = "aWallOf256")
    public static void aWallOf256IsOpenedAndSetUpCheaply(GameTestHelper helper) {
        BlockPos model = new BlockPos(1, 2, 20);
        MachineBlockEntity source = placed(helper, model, shifter());
        fit(source, "speed", ModItems.SPEED_UPGRADE.get(), 4);
        fit(source, "energy", ModItems.ENERGY_UPGRADE.get(), 4);
        fit(source, "tier", ModItems.ULTIMATE_TIER_UPGRADE.get(), 1);
        for (int x = 2; x < 18; x++) {
            for (int y = 2; y < 18; y++) {
                helper.setBlock(new BlockPos(x, y, 10), shifter());
            }
        }
        ServerPlayer player = testPlayer(helper, "ag-card");
        player.setPos(helper.absoluteVec(new Vec3(4.5, 2.0, 12.5)));
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.CONFIG_CARD.toStack());
        rightClick(helper, player, model, true);
        player.setShiftKeyDown(false);
        player.getAbilities().instabuild = true;
        long open = Long.MAX_VALUE;
        for (int time = 0; time < 5; time++) {
            long start = System.nanoTime();
            open(helper, player, new BlockPos(4, 3, 10));
            open = Math.min(open, System.nanoTime() - start);
        }
        long start = System.nanoTime();
        press(helper, player, MachineCardMenu.BUTTON_TOUCHING);
        long choose = System.nanoTime() - start;
        helper.assertValueEqual(window(player).state().found().machines(), 256, "the rig: machines in the wall");
        press(helper, player, MachineCardMenu.BUTTON_SET_UP);
        long opening = open;
        int[] ticks = new int[1];
        helper.onEachTick(() -> ticks[0] += MachineRun.isGoing(player) ? 1 : 0);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(!MachineRun.isGoing(player), "it is set up"))
                .thenExecute(() -> {
                    ActualGenerators.LOGGER.info("[perf] a card on 256 machines: open {} us, all {} us, set up in {} ticks", opening / 1_000, choose / 1_000, ticks[0]);
                    helper.assertTrue(ticks[0] >= 14 && ticks[0] <= 18, "256 machines at sixteen a tick took " + ticks[0] + " ticks");
                    helper.assertTrue(opening < 15_000_000L, "the walk over 256 machines took " + opening / 1_000 + " us");
                })
                .thenSucceed();
    }
}
