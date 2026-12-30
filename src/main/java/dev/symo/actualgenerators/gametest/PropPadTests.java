package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.ConfigCardItem;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.item.TierUpgradeItem;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.logistics.SignalSource;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.LogicPadMenu;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.barrel;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.linkAll;
import static dev.symo.actualgenerators.gametest.LogicPadTests.manager;
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;

/**
 * Labels, Filters, Config Cards and the clipboard at random: a label is one setting on every pad that wears it, a set Filter
 * somebody carries is theirs, and a pad's settings come back out of a card and out of a text as they went in. The seed is fixed.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PropPadTests {
    private static final String PLATFORM = "platform";
    private static final long SEED = 20261230L;
    private static final int OUTSIDE = -999;
    private static final List<BlockPos> PADS = List.of(SOURCE_PAD, NEAR_PAD, new BlockPos(3, 1, 2), new BlockPos(4, 1, 2));
    private static final List<String> LABELS = List.of("", "feed", "feed", "feed", "spare");
    private static final List<TransferKind> TABS = List.of(TransferKind.ITEM, TransferKind.ITEM, TransferKind.ITEM, TransferKind.FLUID);

    private PropPadTests() {
    }

    // ------------------------------------------------------------------ one label, many pads

    /** Two players at four pads, two networks and two labels. */
    private static final class Play {
        final GameTestHelper helper;
        final RandomSource random;
        final List<ServerPlayer> players;
        final List<UUID> networks = new ArrayList<>();
        /** Pads a card was used on: they keep what was pasted until the label is next handed out. */
        final Set<BlockPos> ownWay = new HashSet<>();
        final List<ItemStack> swept = new ArrayList<>();
        final Map<String, Integer> did = new TreeMap<>();

        Play(GameTestHelper helper, RandomSource random) {
            this.helper = helper;
            this.random = random;
            for (BlockPos pad : PADS) {
                barrel(helper, pad.north());
            }
            linkAll(helper, PADS.toArray(BlockPos[]::new));
            networks.add(face(helper, SOURCE_PAD).networkId());
            networks.add(manager(helper).create("Prop two", helper.getLevel().dimension()));
            players = List.of(testPlayer(helper, "ag-prop-one"), testPlayer(helper, "ag-prop-two"));
            for (ServerPlayer player : players) {
                player.setPos(helper.absoluteVec(new Vec3(2.5, 2.0, 3.5)));
                Inventory bag = player.getInventory();
                for (int slot = 0; slot < bag.items.size(); slot++) {
                    bag.setItem(slot, slot % 4 == 3 ? ItemStack.EMPTY : new ItemStack(Items.DIRT, 64));
                }
                bag.setItem(0, ModItems.FILTER.toStack());
                bag.setItem(1, set(1, 1));
                bag.setItem(2, set(2, 1));
                bag.setItem(4, ModItems.GOLD_TIER_UPGRADE.toStack(3));
                bag.setItem(5, ModItems.DIAMOND_TIER_UPGRADE.toStack(2));
                bag.setItem(9, set(3, 2));
                open(player, PADS.get(random.nextInt(4)));
            }
        }

        static ItemStack set(int which, int count) {
            ItemStack filter = ModItems.FILTER.toStack(count);
            FilterItem.setContents(filter, contents(which));
            return filter;
        }

        static FilterContents contents(int which) {
            FilterContents.Entry stone = FilterContents.Entry.ofItem(new ItemStack(Items.STONE));
            FilterContents.Entry iron = FilterContents.Entry.ofItem(new ItemStack(Items.IRON_INGOT));
            return switch (which) {
                case 1 -> FilterContents.EMPTY.add(stone);
                case 2 -> FilterContents.EMPTY.add(iron.withBlacklist(true));
                default -> FilterContents.EMPTY.add(stone).add(iron);
            };
        }

        void open(ServerPlayer player, BlockPos pad) {
            if (player.containerMenu != player.inventoryMenu) {
                player.closeContainer();
            }
            player.containerMenu = new LogicPadMenu(1, player.getInventory(), (LogicPadBlockEntity) helper.getBlockEntity(pad), Direction.NORTH);
        }

        List<ItemStack> carried() {
            List<ItemStack> stacks = new ArrayList<>();
            for (ServerPlayer player : players) {
                for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                    stacks.add(player.getInventory().getItem(slot));
                }
                stacks.add(player.containerMenu.getCarried());
            }
            return stacks;
        }

        List<ItemEntity> onTheGround() {
            return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(3.0));
        }

        /** How many Filters and how many of each tier there are, wherever. */
        Map<String, Integer> everywhere() {
            List<ItemStack> stacks = new ArrayList<>(carried());
            onTheGround().forEach(lies -> stacks.add(lies.getItem()));
            stacks.addAll(swept);
            for (BlockPos pad : PADS) {
                PadFace face = face(helper, pad);
                for (int slot = 0; slot < face.filterHandler().getSlots(); slot++) {
                    stacks.add(face.filterHandler().getStackInSlot(slot));
                }
                stacks.add(face.upgradeHandler().getStackInSlot(PadFace.SLOT_TIER));
            }
            Map<String, Integer> count = new TreeMap<>();
            for (ItemStack stack : stacks) {
                if (stack.getItem() instanceof FilterItem) {
                    count.merge("filters", stack.getCount(), Integer::sum);
                } else if (TierUpgradeItem.tierOf(stack) != MachineTier.NONE) {
                    count.merge(TierUpgradeItem.tierOf(stack).name(), stack.getCount(), Integer::sum);
                }
            }
            return count;
        }

        /** The set Filters the players carry: what each says, and how many say it. */
        Map<FilterContents, Integer> setOnes() {
            Map<FilterContents, Integer> count = new HashMap<>();
            for (ItemStack stack : carried()) {
                if (stack.getItem() instanceof FilterItem && FilterItem.isConfigured(stack)) {
                    count.merge(FilterItem.contents(stack), stack.getCount(), Integer::sum);
                }
            }
            return count;
        }

        /** One thing one of them does. What it was, a click beginning with "clicks". */
        String anything() {
            int who = random.nextInt(2);
            ServerPlayer player = players.get(who);
            if (!(player.containerMenu instanceof LogicPadMenu pad) || !pad.stillValid(player) || random.nextInt(15) == 0) {
                open(player, PADS.get(random.nextInt(4)));
            }
            LogicPadMenu menu = (LogicPadMenu) player.containerMenu;
            BlockPos at = PADS.get(random.nextInt(4));
            BlockPos here = PADS.stream().filter(pad -> face(helper, pad) == menu.face()).findFirst().orElse(null);
            int chance = random.nextInt(100);
            String name = who + " at " + (here == null ? "?" : here.getX()) + ": ";
            if (chance < 38) {
                return name + (random.nextInt(4) == 0 ? putIn(player, menu) : click(player, menu));
            }
            if (chance < 46) {
                TransferKind tab = TABS.get(random.nextInt(TABS.size()));
                menu.clickMenuButton(player, LogicPadMenu.BUTTON_CHANNEL_BASE + random.nextInt(2));
                menu.clickMenuButton(player, LogicPadMenu.BUTTON_TAB_BASE + tab.ordinal());
                menu.broadcastChanges();
                return name + "opens " + tab + " on " + menu.activeChannel();
            }
            if (chance < 56) {
                int button = List.of(LogicPadMenu.BUTTON_INSERT, LogicPadMenu.BUTTON_EXTRACT, LogicPadMenu.BUTTON_PUSH, LogicPadMenu.BUTTON_PAUSE,
                        LogicPadMenu.BUTTON_REDSTONE_BASE + random.nextInt(4), LogicPadMenu.BUTTON_SPREAD_BASE + random.nextInt(4),
                        LogicPadMenu.BUTTON_NUDGE_BASE + random.nextInt(40)).get(random.nextInt(7));
                menu.clickMenuButton(player, button);
                return name + "presses " + button;
            }
            if (chance < 61) {
                int field = random.nextInt(LogicPadMenu.FIELD_COUNT);
                int value = random.nextInt(2_000);
                menu.setNumber(field, value);
                return name + "types " + value + " into " + field;
            }
            String label = LABELS.get(random.nextInt(5));
            boolean push = random.nextBoolean();
            if (chance < 74) {
                menu.setLabel(label, push);
                return name + (push ? "pushes onto '" : "takes '") + label + "'";
            }
            if (chance < 76) {
                menu.deleteLabel(label);
                return name + "deletes '" + label + "'";
            }
            if (chance < 81) {
                menu.importText(PadSnapshot.of(face(helper, at)).toText());
                return name + "imports the pad at " + at.getX();
            }
            if (chance < 88) {
                return who + card(player, at, PADS.get(random.nextInt(4)), push);
            }
            if (chance < 90) {
                menu.clickMenuButton(player, LogicPadMenu.BUTTON_RESET);
                return name + "clicks reset";
            }
            if (chance < 93) {
                UUID network = networks.get(random.nextInt(4) / 3);
                manager(helper).join(face(helper, at), network, player);
                return who + " brings the pad at " + at.getX() + " onto network " + networks.indexOf(network);
            }
            if (chance < 96) {
                Saves.reload(helper, at);
                return "the pad at " + at.getX() + " is read again";
            }
            menu.addToOpenFilter(FilterContents.Entry.ofItem(new ItemStack(List.of(Items.STONE, Items.GOLD_INGOT, Items.EMERALD).get(random.nextInt(3)))));
            return name + "drops one more onto the open Filter";
        }

        /** A Filter out of the inventory, set to something first, clicked into the open slot, and what is left over put back. */
        private String putIn(ServerPlayer player, LogicPadMenu menu) {
            Slot open = menu.openFilterSlot();
            Slot from = menu.slots.stream().filter(slot -> slot.container == player.getInventory() && slot.getItem().getItem() instanceof FilterItem).findFirst().orElse(null);
            if (open == null || from == null || !menu.getCarried().isEmpty()) {
                return click(player, menu);
            }
            int which = random.nextInt(4);
            FilterItem.setContents(from.getItem(), which == 0 ? FilterContents.EMPTY : contents(which));
            menu.clicked(from.index, 0, ClickType.PICKUP, player);
            menu.clicked(open.index, random.nextInt(2), ClickType.PICKUP, player);
            menu.clicked(from.index, 0, ClickType.PICKUP, player);
            menu.broadcastChanges();
            return "clicks a Filter saying " + which + " into slot " + open.index;
        }

        private String click(ServerPlayer player, LogicPadMenu menu) {
            Slot open = menu.openFilterSlot();
            int slot = open != null && random.nextInt(5) < 3 ? open.index : random.nextInt(8) == 0 ? OUTSIDE : random.nextInt(menu.slots.size());
            ClickType type = List.of(ClickType.PICKUP, ClickType.PICKUP, ClickType.PICKUP, ClickType.QUICK_MOVE, ClickType.QUICK_MOVE, ClickType.SWAP, ClickType.THROW,
                    ClickType.PICKUP_ALL, ClickType.QUICK_CRAFT).get(random.nextInt(9));
            if (slot == OUTSIDE && type != ClickType.QUICK_CRAFT) {
                type = ClickType.PICKUP;
            }
            int button = type == ClickType.SWAP ? random.nextInt(5) == 0 ? Inventory.SLOT_OFFHAND : random.nextInt(9) : random.nextInt(2);
            if (type == ClickType.QUICK_CRAFT) {
                menu.clicked(OUTSIDE, AbstractContainerMenu.getQuickcraftMask(0, button), type, player);
                for (int over : new int[]{open == null ? 40 : open.index, random.nextInt(menu.slots.size()), random.nextInt(menu.slots.size())}) {
                    menu.clicked(over, AbstractContainerMenu.getQuickcraftMask(1, button), type, player);
                }
                menu.clicked(OUTSIDE, AbstractContainerMenu.getQuickcraftMask(2, button), type, player);
            } else {
                menu.clicked(slot, button, type, player);
            }
            menu.broadcastChanges();
            return "clicks " + type + " " + button + " on " + slot;
        }

        /** The settings of one pad on a card, and the card used on another, or on that and all beside it. */
        private String card(ServerPlayer player, BlockPos from, BlockPos onto, boolean flood) {
            player.closeContainer();
            ItemStack held = player.getMainHandItem();
            ItemStack card = ModItems.CONFIG_CARD.toStack();
            card.set(ModDataComponents.PAD_CONFIG.get(), PadSnapshot.of(face(helper, from)));
            player.getInventory().setItem(player.getInventory().selected, card);
            // What was in the hand is put away for as long, and is still counted.
            swept.add(held);
            ConfigCardItem.applyPad(player, helper.absolutePos(onto), Direction.NORTH, flood);
            swept.removeLast();
            player.getInventory().setItem(player.getInventory().selected, held);
            ownWay.addAll(flood ? PADS : List.of(onto));
            return " uses a card of " + from.getX() + " on " + onto.getX() + (flood ? " and all beside it" : "");
        }

        /** What this network's labels are set to, as it is saved. */
        Map<String, CompoundTag> labels(CompoundTag saved, UUID network) {
            for (Tag each : saved.getList("Networks", Tag.TAG_COMPOUND)) {
                CompoundTag tag = (CompoundTag) each;
                if (tag.getUUID("Id").equals(network)) {
                    Map<String, CompoundTag> labels = new TreeMap<>();
                    CompoundTag written = tag.getCompound("Labels");
                    written.getAllKeys().forEach(label -> labels.put(label, written.getCompound(label)));
                    return labels;
                }
            }
            throw new GameTestAssertException("the rig: the network is not saved");
        }

        /** Every pad has what its label says, or is one somebody used a card on; and every pad that lacks a Filter is counted. */
        String inStep() {
            LinkNetworkManager manager = manager(helper);
            CompoundTag saved = manager.save(new CompoundTag(), helper.getLevel().registryAccess());
            for (UUID network : networks) {
                Map<String, CompoundTag> labels = labels(saved, network);
                for (String label : labels.keySet()) {
                    CompoundTag says = labels.get(label);
                    int lacking = 0;
                    PadFace any = null;
                    for (BlockPos at : PADS) {
                        PadFace pad = face(helper, at);
                        if (!network.equals(pad.networkId()) || !label.equals(pad.label())) {
                            continue;
                        }
                        any = pad;
                        lacking += lacks(pad, says) ? 1 : 0;
                        String wrong = another(pad, says);
                        if (wrong == null) {
                            ownWay.remove(at);
                        } else if (!ownWay.contains(at)) {
                            return "the pad at " + at.getX() + " wears '" + label + "' and " + wrong;
                        }
                    }
                    if (any != null && manager.padsLackingAFilter(any) != lacking) {
                        return "'" + label + "' counts " + manager.padsLackingAFilter(any) + " pads without a Filter and there are " + lacking;
                    }
                }
                for (BlockPos at : PADS) {
                    PadFace pad = face(helper, at);
                    if (network.equals(pad.networkId()) && !pad.label().isEmpty() && !labels.containsKey(pad.label())) {
                        return "the pad at " + at.getX() + " wears '" + pad.label() + "', which its network does not know";
                    }
                }
            }
            return null;
        }

        private static Map<Integer, FilterContents> filters(CompoundTag says, HolderLookup.Provider registries) {
            Map<Integer, FilterContents> filters = new TreeMap<>();
            for (Tag each : says.getList("Filters", Tag.TAG_COMPOUND)) {
                CompoundTag entry = (CompoundTag) each;
                filters.put(entry.getInt("Slot"), FilterContents.CODEC.parse(registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE),
                        entry.get("Filter")).getOrThrow());
            }
            return filters;
        }

        private boolean lacks(PadFace pad, CompoundTag says) {
            return filters(says, helper.getLevel().registryAccess()).keySet().stream()
                    .anyMatch(slot -> !(pad.filterHandler().getStackInSlot(slot).getItem() instanceof FilterItem));
        }

        private String another(PadFace pad, CompoundTag says) {
            CompoundTag is = PadSnapshot.labelOf(pad).tag();
            ListTag links = says.getList("Channels", Tag.TAG_COMPOUND);
            if (!links.equals(is.getList("Channels", Tag.TAG_COMPOUND))) {
                return "is set to " + is.getList("Channels", Tag.TAG_COMPOUND) + " and not to " + links;
            }
            Map<Integer, FilterContents> filters = filters(says, helper.getLevel().registryAccess());
            for (int slot = 0; slot < pad.filterHandler().getSlots(); slot++) {
                ItemStack filter = pad.filterHandler().getStackInSlot(slot);
                FilterContents wanted = filters.getOrDefault(slot, FilterContents.EMPTY);
                if (filter.getItem() instanceof FilterItem && !FilterItem.contents(filter).equals(wanted)) {
                    return "has " + FilterItem.contents(filter).entries().size() + " entries in slot " + slot + " and not the label's " + wanted.entries().size();
                }
            }
            return null;
        }

        void sweep() {
            for (ItemEntity lies : onTheGround()) {
                if (lies.getItem().getItem() instanceof FilterItem || TierUpgradeItem.tierOf(lies.getItem()) != MachineTier.NONE) {
                    swept.add(lies.getItem().copy());
                }
                lies.discard();
            }
            Inventory bag = players.get(random.nextInt(2)).getInventory();
            swept.forEach(bag::add);
            swept.removeIf(ItemStack::isEmpty);
        }
    }

    /**
     * Whatever two players do to four pads on two networks: no Filter and no tier is made or lost, no set Filter somebody carries is
     * written over, every pad that wears a label is set as the label says, and the window counts the pads that lack a Filter of it.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 100_000_000)
    public static void aLabelIsOneSettingOnEveryPadThatWearsIt(GameTestHelper helper) {
        Play play = new Play(helper, RandomSource.create(SEED));
        Map<String, Integer> before = play.everywhere();
        Deque<String> last = new ArrayDeque<>();
        int[] lacked = {0};
        helper.startSequence()
                .thenExecuteFor(400 * RandomClickTests.ROUNDS, () -> {
                    // What was too much for one tick goes out in the next, as the game tells every open window what is new.
                    play.players.forEach(player -> player.containerMenu.broadcastChanges());
                    String wrong = play.inStep();
                    if (wrong != null) {
                        throw new GameTestAssertException(wrong + ", after: " + String.join(" | ", last));
                    }
                    lacked[0] += PADS.stream().anyMatch(pad -> manager(helper).padsLackingAFilter(face(helper, pad)) > 0) ? 1 : 0;
                    for (int step = 0; step < 5; step++) {
                        Map<FilterContents, Integer> set = play.setOnes();
                        String what = play.anything();
                        play.did.merge(what.replaceAll("^\\d at .: |^\\d |[^a-zA-Z ]", "").split(" ")[0], 1, Integer::sum);
                        last.addLast(what);
                        if (last.size() > 14) {
                            last.removeFirst();
                        }
                        Map<String, Integer> now = play.everywhere();
                        if (!now.equals(before)) {
                            throw new GameTestAssertException("there were " + before + " and are " + now + " after: " + String.join(" | ", last));
                        }
                        if (!what.contains("click") && !play.setOnes().equals(set)) {
                            throw new GameTestAssertException("a set Filter somebody carries was used up or written over by: " + what);
                        }
                    }
                    play.sweep();
                })
                .thenExecute(() -> {
                    ActualGenerators.LOGGER.info("[prop] labels: {} and a pad lacked a Filter in {} ticks", play.did, lacked[0]);
                    helper.assertTrue(lacked[0] > 20 && play.did.size() > 6, "the rig: pads that lack a Filter in " + lacked[0] + " ticks, " + play.did);
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ a card and a text

    /** An entry of anything, with data and with every switch and term in some position. */
    static FilterContents.Entry entry(RandomSource random, HolderLookup.Provider registries) {
        ItemStack stack = new ItemStack(List.of(Items.STONE, Items.DIAMOND_PICKAXE, Items.WATER_BUCKET, Items.OAK_LOG, Items.ENCHANTED_BOOK, Items.SHULKER_BOX).get(random.nextInt(6)));
        if (random.nextBoolean()) {
            stack.set(DataComponents.CUSTOM_NAME, Component.literal("Eigenes \"Ding\", {1}: ä§§€ " + random.nextInt(9)));
        }
        if (random.nextInt(3) == 0) {
            stack.enchant(registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.UNBREAKING), 1 + random.nextInt(3));
        }
        if (stack.isDamageableItem()) {
            stack.setDamageValue(random.nextInt(stack.getMaxDamage()));
        }
        return PropFilterTests.switched(random, switch (random.nextInt(6)) {
            case 0 -> FilterContents.Entry.ofFluid(new net.neoforged.neoforge.fluids.FluidStack(PropHandlersTests.fluids().get(random.nextInt(PropHandlersTests.fluids().size())), 1000));
            case 1 -> FilterContents.Entry.ofTag(net.minecraft.resources.ResourceLocation.parse("minecraft:logs"));
            case 2 -> FilterContents.Entry.ofMod("minecraft");
            case 3 -> FilterContents.Entry.ofName(dev.symo.actualgenerators.logistics.NamePattern.of("*_ore | eisen \"x\" "));
            default -> FilterContents.Entry.ofItem(stack).withMatchComponents(random.nextBoolean());
        });
    }

    private static void setAnyhow(PadFace pad, RandomSource random, HolderLookup.Provider registries) {
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            for (TransferKind kind : TransferKind.all()) {
                if (random.nextInt(3) > 0) {
                    continue;
                }
                PadChannel link = pad.link(channel, kind);
                link.setRole(random.nextBoolean(), random.nextBoolean());
                if (PadAction.PUSH.worksWith(kind)) {
                    link.setPush(random.nextBoolean());
                }
                link.setPriority(random.nextInt());
                link.setKeep(PadAction.IN, random.nextLong() >> random.nextInt(64));
                link.setKeep(PadAction.OUT, random.nextLong() >> random.nextInt(64));
                link.setDelay(random.nextLong() >> random.nextInt(64));
                link.setAmount(random.nextLong() >> random.nextInt(64));
                for (PadAction action : PadAction.values()) {
                    link.setRedstoneMode(action, RedstoneMode.values()[random.nextInt(RedstoneMode.values().length)]);
                }
                link.setDistribution(PadAction.OUT, Distribution.values()[random.nextInt(Distribution.values().length)]);
                link.setDistribution(PadAction.PUSH, Distribution.values()[random.nextInt(Distribution.values().length)]);
                link.setSignalSource(SignalSource.values()[random.nextInt(SignalSource.values().length)]);
            }
        }
        for (int slot = 0; slot < pad.filterHandler().getSlots(); slot++) {
            ItemStack filter = random.nextInt(3) > 0 ? ItemStack.EMPTY : ModItems.FILTER.toStack();
            for (int entries = filter.isEmpty() ? 0 : random.nextInt(4); entries > 0; entries--) {
                FilterItem.setContents(filter, FilterItem.contents(filter).add(entry(random, registries)));
            }
            pad.filterHandler().setStackInSlot(slot, filter);
        }
    }

    /** Pads set at random, each copied onto the next by a card and by a text: the copy says what the pad says, and costs a blank Filter a set one and nothing else. */
    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aPadComesBackOutOfACardAndOutOfATextAsItWas(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HolderLookup.Provider registries = level.registryAccess();
        RandomSource random = RandomSource.create(SEED);
        ServerPlayer player = testPlayer(helper, "ag-prop-copy");
        List<String> wrong = new ArrayList<>();
        int filters = 0;
        for (int round = 0; round < 60; round++) {
            for (BlockPos at : PADS.subList(0, 2)) {
                helper.setBlock(at, Blocks.AIR);
                barrel(helper, at.north());
            }
            PadFace from = face(helper, PADS.get(0));
            PadFace onto = face(helper, PADS.get(1));
            from.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER, PadLabelTierTests.stack(MachineTier.values()[random.nextInt(5)], 1));
            setAnyhow(from, random, registries);
            from.setLabel(random.nextBoolean() ? "" : "Lager \"9\" ä");
            PadSnapshot copy = PadSnapshot.of(from);
            int set = 0;
            for (int slot = 0; slot < from.filterHandler().getSlots(); slot++) {
                set += FilterItem.isConfigured(from.filterHandler().getStackInSlot(slot)) ? 1 : 0;
            }
            filters += set;
            player.getInventory().clearContent();
            player.getInventory().add(ModItems.FILTER.toStack(16));
            player.getInventory().add(ModItems.FILTER.toStack(16));
            player.getInventory().add(ModItems.FILTER.toStack(16));
            player.getInventory().add(ModItems.FILTER.toStack(16));
            for (int tier = 1; tier < 5; tier++) {
                player.getInventory().add(PadLabelTierTests.stack(MachineTier.values()[tier], 1));
            }
            PadSnapshot used = copy;
            if (round % 2 == 0) {
                PadSnapshot read = PadSnapshot.parse(copy.toText()).orElseThrow(() -> new GameTestAssertException("a pad's own text is refused"));
                if (!read.equals(copy)) {
                    wrong.add("the text says " + read.tag() + " and the pad " + copy.tag());
                }
                used = read.asSentByAClient(registries);
                if (!used.equals(copy) || !used.asSentByAClient(registries).equals(used)) {
                    wrong.add("an honest text comes to " + used.tag() + " and the pad to " + copy.tag());
                }
            }
            for (int times = 1; times <= 2; times++) {
                used.applyTo(onto, player, true);
                if (!PadSnapshot.of(onto).equals(copy)) {
                    wrong.add("set " + times + " times: " + PadSnapshot.of(onto).tag() + " and not " + copy.tag());
                }
                int left = player.getInventory().countItem(ModItems.FILTER.get());
                if (left != 64 - set) {
                    wrong.add("the copy of " + set + " set Filters left " + left + " of 64");
                }
            }
            BlockEntity again = BlockEntity.loadStatic(helper.absolutePos(PADS.get(1)), helper.getBlockState(PADS.get(1)),
                    helper.getBlockEntity(PADS.get(1)).saveWithFullMetadata(registries), registries);
            if (!(again instanceof LogicPadBlockEntity read) || !read.saveWithFullMetadata(registries).equals(helper.getBlockEntity(PADS.get(1)).saveWithFullMetadata(registries))) {
                wrong.add("the pad is another once it was saved and read");
            }
        }
        ActualGenerators.LOGGER.info("[prop] pad copies: {} set Filters, {} wrong", filters, wrong.size());
        wrong.stream().limit(10).forEach(what -> ActualGenerators.LOGGER.info("[prop] {}", what));
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " copies of a pad are not that pad: " + wrong.stream().limit(2).toList());
        helper.assertTrue(filters > 300, "the rig: set Filters copied, " + filters);
        player.getInventory().clearContent();
        helper.succeed();
    }
}
