package dev.symo.actualgenerators.gametest;

import com.mojang.authlib.GameProfile;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.item.gear.ArcCutterItem;
import dev.symo.actualgenerators.item.gear.FallingTrees;
import dev.symo.actualgenerators.item.gear.Gear;
import dev.symo.actualgenerators.item.gear.GearCost;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.item.gear.GearModuleItem;
import dev.symo.actualgenerators.item.gear.GearModules;
import dev.symo.actualgenerators.item.gear.GearPower;
import dev.symo.actualgenerators.item.gear.GearStats;
import dev.symo.actualgenerators.item.gear.GearWords;
import dev.symo.actualgenerators.item.gear.JoinedOutline;
import dev.symo.actualgenerators.item.gear.Tuning;
import dev.symo.actualgenerators.item.gear.TuningDrillItem;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.menu.GearMenu;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static dev.symo.actualgenerators.gametest.GearRigs.DARMSTADTIUM;
import static dev.symo.actualgenerators.gametest.GearRigs.LEAD;
import static dev.symo.actualgenerators.gametest.GearRigs.LITHIUM;
import static dev.symo.actualgenerators.gametest.GearRigs.NICKEL;
import static dev.symo.actualgenerators.gametest.GearRigs.breakBlock;
import static dev.symo.actualgenerators.gametest.GearRigs.crystal;
import static dev.symo.actualgenerators.gametest.GearRigs.enchantment;
import static dev.symo.actualgenerators.gametest.GearRigs.fitted;
import static dev.symo.actualgenerators.gametest.GearRigs.full;
import static dev.symo.actualgenerators.gametest.GearRigs.lying;
import static dev.symo.actualgenerators.gametest.GearRigs.module;
import static dev.symo.actualgenerators.gametest.GearRigs.stand;
import static dev.symo.actualgenerators.gametest.GearRigs.sweep;
import static dev.symo.actualgenerators.gametest.GearRigs.useInTheAir;

/** The Tuning Drill, the Arc Cutter, the Arc Caster and the window every piece of gear has. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class GearTests {
    private static final String EMPTY = "empty";
    private static final String ARENA = "arena";
    private static final String FIELD = "field";
    private static final String RING = "ring";
    /** FE a block, a hit and a click cost with a Lead crystal, by the default config; {@link #aBlock} for the others. */
    private static final int A_BLOCK = 200;
    private static final int A_SHOT = 2_000;

    private GearTests() {
    }

    static ServerPlayer holding(GameTestHelper helper, ItemStack tool) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        return player;
    }

    /** A ten-thousandth of what the crystal holds. */
    static long aBlock(int grade) {
        return ModItems.fluxCrystals().get(grade).get().capacity() / 10_000;
    }

    static long charge(ServerPlayer player) {
        return GearPower.energy(player.getMainHandItem());
    }

    static ItemStack drill(TuningDrillItem.Mode mode, ItemStack crystal) {
        ItemStack drill = fitted(ModItems.TUNING_DRILL.toStack(), crystal);
        TuningDrillItem.setMode(drill, mode);
        return drill;
    }

    /** What it costs is told before it is paid: the share of any crystal, and the FE that makes of the one in it. */
    @GameTest(template = EMPTY)
    public static void everyPieceOfGearSaysWhatItCosts(GameTestHelper helper) {
        Map<Item, GearCost> prices = Map.of(ModItems.TUNING_DRILL.get(), GearCost.BLOCK, ModItems.ARC_CUTTER.get(), GearCost.BLOCK,
                ModItems.ARC_CASTER.get(), GearCost.SHOT, ModItems.ARC_CHESTPLATE.get(), GearCost.DAMAGE);
        helper.assertValueEqual(prices.size(), (int) ModItems.gear().stream().filter(gear -> ((Gear) gear.get()).takesCrystal()).count(),
                "the rig: everything that takes FE is listed");
        prices.forEach((item, cost) -> {
            helper.assertTrue(cost.share() > 0, "the rig: " + item + " costs something");
            String percent = Numbers.trimmed(cost.share() / 10_000.0, 4);
            for (int grade = -1; grade < ModItems.fluxCrystals().size(); grade++) {
                ItemStack stack = grade < 0 ? new ItemStack(item) : fitted(new ItemStack(item), full(grade));
                List<Object> told = tooltip(helper, stack).filter(line -> line.getKey().startsWith("gui.actualgenerators.gear.costs."))
                        .map(line -> line.getArgs()[0]).toList();
                List<Object> price = grade < 0 ? List.of(Component.translatable("gui.actualgenerators.gear.price.share", percent))
                        : List.of(Component.translatable("gui.actualgenerators.gear.price",
                                Numbers.grouped(ModItems.fluxCrystals().get(grade).get().capacity() / 1_000_000 * cost.share()), percent));
                helper.assertValueEqual(told, price, item + " at grade " + grade + ": the price its tooltip names");
            }
        });
        helper.succeed();
    }

    private static Stream<TranslatableContents> tooltip(GameTestHelper helper, ItemStack stack) {
        List<Component> tooltip = new ArrayList<>();
        stack.getItem().appendHoverText(stack, Item.TooltipContext.of(helper.getLevel()), tooltip, TooltipFlag.NORMAL);
        return tooltip.stream().map(Component::getContents).filter(TranslatableContents.class::isInstance).map(TranslatableContents.class::cast);
    }

    /**
     * A use costs a share of the crystal's maximum charge, so the costs scale with it: a full charge
     * digs as many blocks and fires as many shots with every crystal. The table is in the log.
     */
    @GameTest(template = ARENA)
    public static void aFullChargeDoesAsMuchWithEveryCrystal(GameTestHelper helper) {
        for (int grade = 0; grade < ModItems.fluxCrystals().size(); grade++) {
            long capacity = ModItems.fluxCrystals().get(grade).get().capacity();
            BlockPos at = new BlockPos(4, 2, 4);
            helper.setBlock(at, Blocks.STONE);
            ServerPlayer player = holding(helper, drill(TuningDrillItem.Mode.SINGLE, full(grade)));
            breakBlock(helper, player, at);
            helper.assertValueEqual(capacity / (capacity - charge(player)), 10_000L, "blocks a full charge digs at grade " + grade);
            helper.setBlock(at, Blocks.OAK_PLANKS);
            player = holding(helper, fitted(ModItems.ARC_CUTTER.toStack(), full(grade)));
            breakBlock(helper, player, at);
            helper.assertValueEqual(capacity / (capacity - charge(player)), 10_000L, "blocks a full charge cuts at grade " + grade);
            player = holding(helper, fitted(ModItems.ARC_CASTER.toStack(), full(grade)));
            stand(helper, player, new Vec3(2.5, 2, 2.5), at.above(4));
            useInTheAir(helper, player, false);
            helper.assertValueEqual(capacity / (capacity - charge(player)), 1_000L, "shots a full charge fires at grade " + grade);
            StringBuilder row = new StringBuilder();
            for (GearCost cost : GearCost.values()) {
                row.append(' ').append(cost).append(' ').append(cost.fe(capacity)).append(" FE, ").append(capacity / cost.fe(capacity)).append(" a charge;");
            }
            ActualGenerators.LOGGER.info("[gear] {} holds {} FE:{}", ModItems.fluxCrystals().get(grade).getId().getPath(), capacity, row);
        }
        sweep(helper);
        helper.succeed();
    }

    /** The crystal is the upgrade: no number of a tool or of the suit goes down with a better one, most go up, and tooltip and window say so. */
    @GameTest(template = EMPTY)
    public static void aBetterCrystalMakesEveryNumberBetterAndTheTooltipShowsIt(GameTestHelper helper) {
        for (var gear : ModItems.gear()) {
            Gear kind = (Gear) gear.get();
            if (!kind.takesCrystal()) {
                continue;
            }
            int last = ModItems.fluxCrystals().size() - 1;
            List<GearWords.Stat> worst = GearWords.of(fitted(gear.toStack(), full(0)));
            List<GearWords.Stat> best = GearWords.of(fitted(gear.toStack(), full(last)));
            for (int number = 0; number < worst.size(); number++) {
                String name = gear.getId().getPath() + ", " + worst.get(number).id();
                helper.assertTrue(!worst.get(number).now().equals(best.get(number).now()), name + " is the same with the best crystal as with the worst");
                helper.assertTrue(best.get(number).better() == null, name + ": something better than the best crystal is promised");
            }
            for (int grade = 0; grade <= last; grade++) {
                String name = gear.getId().getPath() + " at grade " + grade;
                List<GearWords.Stat> stats = GearWords.of(fitted(gear.toStack(), full(grade)));
                helper.assertTrue(grade == last || stats.stream().anyMatch(stat -> stat.better() != null), name + ": the next crystal changes nothing");
                ItemStack stack = fitted(new ItemStack(gear.get()), full(grade));
                // The first line names every number there is, the second only what the next crystal changes.
                List<String> lines = new ArrayList<>();
                gear.get().appendHoverText(stack, Item.TooltipContext.of(helper.getLevel()), new ArrayList<>() {
                    @Override
                    public boolean add(Component line) {
                        return lines.add(line.toString());
                    }
                }, TooltipFlag.NORMAL);
                String all = String.join("\n", lines);
                for (GearWords.Stat stat : stats) {
                    helper.assertTrue(all.contains(stat.name(stat.now()).toString()), name + ": its tooltip leaves out " + stat.id());
                    helper.assertTrue(stat.better() == null || all.contains(stat.name(stat.better()).toString()),
                            name + ": its tooltip does not say what the next crystal makes of " + stat.id());
                }
                List<Component> written = GearMenu.said(stack, -1, 0).stream().map(said -> said.line().forms().getFirst().apply(Component.empty())).toList();
                for (GearWords.Stat stat : stats) {
                    helper.assertTrue(written.contains(stat.line()), name + ": its window leaves out " + stat.id() + ", it says " + written);
                }
            }
        }
        helper.succeed();
    }

    /**
     * Vein mode drops its items in one place, as Ultimine does: what one swing or one cut brings
     * lies at the block that was hit, each kind in as few stacks as it fits into, and so does its
     * experience.
     */
    @GameTest(template = FIELD, timeoutTicks = 200, skyAccess = true, batch = "one_place")
    public static void whatOneSwingBringsLiesAtTheBlockThatWasHit(GameTestHelper helper) {
        // A vein that leads away from the player, lapis for its experience.
        BlockPos hit = new BlockPos(4, 3, 4);
        GearRigs.box(helper, new BlockPos(2, 2, 2), new BlockPos(20, 5, 6), Blocks.STONE);
        for (int along = 0; along < 15; along++) {
            helper.setBlock(hit.east(along), Blocks.LAPIS_ORE);
        }
        ServerPlayer player = holding(helper, drill(TuningDrillItem.Mode.VEIN, full(NICKEL)));
        stand(helper, player, new Vec3(4.5, 2, 8.5), hit);
        breakBlock(helper, player, hit);
        lieAt(helper, hit, "a vein of fifteen");
        helper.assertTrue(lying(helper, Items.LAPIS_LAZULI) >= 15 * 4, "the rig: lapis of fifteen ores: " + lying(helper, Items.LAPIS_LAZULI));
        helper.assertTrue(experience(helper).stream().mapToInt(ExperienceOrb::getValue).sum() >= 15 * 2, "the rig: experience of fifteen ores");
        experience(helper).forEach(orb -> helper.assertTrue(new AABB(helper.absolutePos(hit)).inflate(0.6).contains(orb.position()),
                "experience of a vein lies at " + helper.relativeVec(orb.position()) + ", not at the block that was hit, " + hit));
        experience(helper).forEach(ExperienceOrb::discard);
        sweep(helper);

        // The nine of a wall.
        player.setItemInHand(InteractionHand.MAIN_HAND, drill(TuningDrillItem.Mode.FACE, full(NICKEL)));
        BlockPos wall = new BlockPos(10, 3, 6);
        stand(helper, player, new Vec3(10.5, 2, 9.5), wall);
        breakBlock(helper, player, wall);
        helper.assertValueEqual(lying(helper, Items.COBBLESTONE), 9, "the rig: cobblestone of nine blocks");
        lieAt(helper, wall, "nine blocks of a wall");
        sweep(helper);

        // And a tree, whose leaves are ticks later than its logs.
        clear(helper);
        grow(helper, TREES.stream().filter(tree -> tree.sapling() == Blocks.JUNGLE_SAPLING && tree.wide()).findFirst().orElseThrow(), 1);
        BlockPos foot = lowestLog(helper);
        cut(helper, holding(helper, fitted(ModItems.ARC_CUTTER.toStack(), full(NICKEL))), foot);
        helper.assertTrue(lying(helper, Items.JUNGLE_LOG) > 30, "the rig: logs of a large tree: " + lying(helper, Items.JUNGLE_LOG));
        lieAt(helper, foot, "a tree");
        clear(helper);
        sweep(helper);
        helper.succeed();
    }

    /** Checked before anything has moved: a drop is thrown a little once it lies. */
    static void lieAt(GameTestHelper helper, BlockPos hit, String of) {
        List<ItemEntity> drops = GearRigs.drops(helper);
        List<String> elsewhere = drops.stream().filter(drop -> !drop.blockPosition().equals(helper.absolutePos(hit)))
                .map(drop -> drop.getItem() + " at " + helper.relativePos(drop.blockPosition())).toList();
        helper.assertTrue(elsewhere.isEmpty(), "drops of " + of + " that do not lie at the block that was hit, " + hit.toShortString() + ": "
                + elsewhere.size() + " of " + drops.size() + ", " + elsewhere.stream().limit(3).toList());
    }

    static List<ExperienceOrb> experience(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, AABB.encapsulatingFullBlocks(helper.absolutePos(new BlockPos(-6, -1, -6)),
                helper.absolutePos(new BlockPos(30, 60, 30))));
    }

    /** Full hits a second: the drill's a pickaxe's, the cutter's an axe's. */
    @GameTest(template = EMPTY)
    public static void theToolsHitAsOftenAsTheGamesOwn(GameTestHelper helper) {
        Map.of(ModItems.TUNING_DRILL.get(), Items.IRON_PICKAXE, ModItems.ARC_CUTTER.get(), Items.DIAMOND_AXE).forEach((ours, theirs) ->
                helper.assertValueEqual(slower(fitted(new ItemStack(ours), full(LEAD))), slower(new ItemStack(theirs)),
                        ours + " and " + theirs + ": hits a second less than the bare hand's four, in hundredths"));
        helper.succeed();
    }

    private static long slower(ItemStack tool) {
        return tool.getAttributeModifiers().modifiers().stream().filter(entry -> entry.attribute().is(Attributes.ATTACK_SPEED))
                .mapToLong(entry -> Math.round(entry.modifier().amount() * -100)).sum();
    }

    // ---- the crystal in it

    /** With a right click of the crystal on the cursor, and what was in it comes back with its charge. */
    @GameTest(template = EMPTY)
    public static void aCrystalClickedOntoAToolGoesInAndTheOldOneComesBack(GameTestHelper helper) {
        for (var tool : ModItems.gear()) {
            ServerPlayer player = holding(helper, tool.toStack());
            boolean takes = !tool.get().equals(ModItems.ARC_HELMET.get()) && !tool.get().equals(ModItems.ARC_LEGGINGS.get())
                    && !tool.get().equals(ModItems.ARC_BOOTS.get());
            AbstractContainerMenu bag = player.inventoryMenu;
            int slot = 36 + player.getInventory().selected;
            String name = tool.getId().getPath();
            bag.setCarried(full(LEAD));
            bag.clicked(slot, 1, ClickType.PICKUP, player);
            if (!takes) {
                helper.assertValueEqual(GearPower.grade(bag.slots.get(slot).getItem()), -1, name + " takes no crystal, so its grade");
                helper.assertTrue(bag.getCarried().is(ModItems.LEAD_FLUX_CRYSTAL.get())
                        || bag.slots.get(slot).getItem().is(ModItems.LEAD_FLUX_CRYSTAL.get()), "the crystal " + name + " did not take is still there");
                continue;
            }
            helper.assertTrue(bag.getCarried().isEmpty(), name + ": the crystal left the cursor, which holds " + bag.getCarried());
            helper.assertValueEqual(GearPower.grade(player.getMainHandItem()), LEAD, name + "'s grade");
            helper.assertValueEqual(charge(player), full(LEAD).getItem() instanceof FluxCrystalItem lead ? lead.capacity() : -1L, name + "'s charge");

            // A better one off a pile of three: one goes in, and the old one goes into the bag.
            bag.setCarried(FluxCrystalItem.withEnergy(ModItems.NICKEL_FLUX_CRYSTAL.toStack(), 3, 5_000));
            bag.clicked(slot, 1, ClickType.PICKUP, player);
            helper.assertValueEqual(GearPower.grade(player.getMainHandItem()), NICKEL, name + "'s grade after the swap");
            helper.assertValueEqual(charge(player), 5_000L, name + "'s charge after the swap");
            helper.assertValueEqual(bag.getCarried().getCount(), 2, name + ": crystals left on the cursor");
            long back = player.getInventory().items.stream().filter(stack -> stack.is(ModItems.LEAD_FLUX_CRYSTAL.get()))
                    .mapToLong(FluxCrystalItem::energyOf).sum();
            helper.assertValueEqual(back, ModItems.LEAD_FLUX_CRYSTAL.get().capacity(), name + ": FE of the crystal that came back");
        }
        helper.succeed();
    }

    /** A charger and the Flux Coupler find the standard door; nothing gets out of it again. */
    @GameTest(template = EMPTY)
    public static void aToolIsChargedInTheBagAndGivesNothingAway(GameTestHelper helper) {
        for (var tool : List.of(ModItems.TUNING_DRILL, ModItems.ARC_CUTTER, ModItems.ARC_CASTER, ModItems.ARC_CHESTPLATE)) {
            String name = tool.getId().getPath();
            ItemStack bare = new ItemStack(tool.get());
            helper.assertTrue(bare.getCapability(Capabilities.EnergyStorage.ITEM) == null, name + " without a crystal has nothing to charge");
            ItemStack stack = fitted(new ItemStack(tool.get()), crystal(LEAD, 0));
            IEnergyStorage door = stack.getCapability(Capabilities.EnergyStorage.ITEM);
            helper.assertTrue(door != null, name + " with a crystal can be charged");
            int rate = ModItems.LEAD_FLUX_CRYSTAL.get().transferRate();
            helper.assertValueEqual(door.receiveEnergy(Integer.MAX_VALUE, true), rate, name + ": what one push would bring");
            helper.assertValueEqual(GearPower.energy(stack), 0L, name + ": charge after a push that was only asked about");
            helper.assertValueEqual(door.receiveEnergy(Integer.MAX_VALUE, false), rate, name + ": what one push brings");
            helper.assertValueEqual(GearPower.energy(stack), (long) rate, name + ": its charge after one push");
            helper.assertValueEqual(door.extractEnergy(Integer.MAX_VALUE, false), 0, name + ": what can be drawn out of it");
        }
        helper.succeed();
    }

    /** Nothing in it, or nothing left: no faster than a hand, nothing drops, and it says why. */
    @GameTest(template = ARENA)
    public static void aToolWithoutChargeIsNoToolAndSaysSo(GameTestHelper helper) {
        BlockPos at = new BlockPos(4, 3, 4);
        Map<Item, Block> work = Map.of(ModItems.TUNING_DRILL.get(), Blocks.IRON_ORE, ModItems.ARC_CUTTER.get(), Blocks.OAK_PLANKS);
        work.forEach((tool, block) -> {
            for (String why : List.of("no_crystal", "empty", "too_little")) {
                ItemStack stack = new ItemStack(tool);
                if (!why.equals("no_crystal")) {
                    fitted(stack, crystal(DARMSTADTIUM, why.equals("empty") ? 0 : aBlock(DARMSTADTIUM) - 1));
                }
                BlockState state = block.defaultBlockState();
                helper.assertValueEqual(stack.getDestroySpeed(state), 1.0F, tool + ": its speed on " + block);
                helper.assertTrue(!stack.isCorrectToolForDrops(state), tool + " gets nothing out of " + block);
                helper.assertValueEqual(stack.getAttributeModifiers().modifiers().size(), 0, tool + ": what it adds to a hit");
                helper.setBlock(at, block);
                ServerPlayer player = holding(helper, stack);
                stand(helper, player, new Vec3(4.5, 2, 6.5), at);
                player.gameMode.handleBlockBreakAction(helper.absolutePos(at), ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,
                        Direction.SOUTH, 320, 0);
                String said = "message.actualgenerators.gear." + why;
                helper.assertValueEqual(LogicPadTests.heard(player), List.of(said), tool + ": what the player is told");

                // A blow with it is a blow with the hand, free, and says so as well.
                long before = charge(player);
                Mob mob = target(helper, EntityType.HUSK, new BlockPos(6, 2, 6));
                player.attack(mob);
                helper.assertTrue(lost(mob) <= 1.0, tool + ", " + why + ": a blow took " + lost(mob));
                helper.assertValueEqual(LogicPadTests.heard(player), List.of(said, said), tool + ": what the player is told of a blow");
                breakBlock(helper, player, at);
                helper.assertValueEqual(charge(player), before, tool + ", " + why + ": its charge after a blow and a block");
                mob.discard();
                sweep(helper);
            }
        });
        helper.succeed();
    }

    /** Once when a tenth is left and once when nothing is, not at every block between. */
    @GameTest(template = ARENA)
    public static void aToolSaysWhenItRunsLowAndWhenItIsEmpty(GameTestHelper helper) {
        BlockPos at = new BlockPos(4, 3, 4);
        long tenth = ModItems.LEAD_FLUX_CRYSTAL.get().capacity() / 10;
        ServerPlayer player = holding(helper, drill(TuningDrillItem.Mode.SINGLE, crystal(LEAD, tenth + 2 * A_BLOCK)));
        List<String> said = new ArrayList<>();
        for (int block = 0; block < 4; block++) {
            helper.setBlock(at, Blocks.STONE);
            breakBlock(helper, player, at);
            said.add(LogicPadTests.heard(player).size() + "");
        }
        helper.assertValueEqual(said, List.of("0", "1", "1", "1"), "messages heard after each of four blocks");
        helper.assertValueEqual(LogicPadTests.heard(player).getLast(), "message.actualgenerators.gear.low", "the message at a tenth");
        player.setItemInHand(InteractionHand.MAIN_HAND, drill(TuningDrillItem.Mode.SINGLE, crystal(LEAD, A_BLOCK)));
        helper.setBlock(at, Blocks.STONE);
        breakBlock(helper, player, at);
        helper.assertValueEqual(LogicPadTests.heard(player).getLast(), "message.actualgenerators.gear.empty", "the message at nothing");
        helper.assertValueEqual(lying(helper, Items.COBBLESTONE), 5, "cobblestone of five stones, the last with the last of the charge");

        // A rest that pays for no whole block digs none: it is not taken for less than a block costs.
        player.setItemInHand(InteractionHand.MAIN_HAND, drill(TuningDrillItem.Mode.SINGLE, crystal(LEAD, A_BLOCK + A_BLOCK / 2)));
        helper.setBlock(at, Blocks.STONE);
        breakBlock(helper, player, at);
        helper.assertValueEqual(LogicPadTests.heard(player).getLast(), "message.actualgenerators.gear.too_little", "the message at half a block's FE");
        helper.setBlock(at, Blocks.STONE);
        breakBlock(helper, player, at);
        helper.assertValueEqual(charge(player), (long) A_BLOCK / 2, "FE left after a second block it cannot pay for");
        helper.assertValueEqual(lying(helper, Items.COBBLESTONE), 6, "cobblestone, and none of the block it could not pay for");
        sweep(helper);
        helper.succeed();
    }

    /** Efficiency and Fortune and the rest of what the game's own tools take, but nothing for what wears out. */
    @GameTest(template = EMPTY)
    public static void gearTakesTheEnchantmentsOfItsKindAndNoneForWear(GameTestHelper helper) {
        Map<Item, List<ResourceKey<Enchantment>>> takes = Map.of(
                ModItems.TUNING_DRILL.get(), List.of(Enchantments.EFFICIENCY, Enchantments.FORTUNE, Enchantments.SILK_TOUCH),
                ModItems.ARC_CUTTER.get(), List.of(Enchantments.EFFICIENCY, Enchantments.FORTUNE, Enchantments.SILK_TOUCH, Enchantments.SHARPNESS),
                ModItems.ARC_CASTER.get(), List.of(),
                ModItems.ARC_HELMET.get(), List.of(Enchantments.PROTECTION, Enchantments.RESPIRATION, Enchantments.AQUA_AFFINITY),
                ModItems.ARC_CHESTPLATE.get(), List.of(Enchantments.PROTECTION, Enchantments.THORNS),
                ModItems.ARC_LEGGINGS.get(), List.of(Enchantments.PROTECTION, Enchantments.SWIFT_SNEAK),
                ModItems.ARC_BOOTS.get(), List.of(Enchantments.PROTECTION, Enchantments.FEATHER_FALLING, Enchantments.DEPTH_STRIDER));
        helper.assertValueEqual(takes.size(), ModItems.gear().size(), "the rig: every piece of gear is listed");
        takes.forEach((item, enchantments) -> {
            ItemStack stack = new ItemStack(item);
            helper.assertValueEqual(stack.isEnchantable(), !enchantments.isEmpty(), item + " can be enchanted");
            for (ResourceKey<Enchantment> key : enchantments) {
                helper.assertTrue(stack.supportsEnchantment(enchantment(helper, key)), item + " takes " + key.location());
            }
            for (ResourceKey<Enchantment> key : List.of(Enchantments.UNBREAKING, Enchantments.MENDING)) {
                helper.assertTrue(!stack.supportsEnchantment(enchantment(helper, key)), item + " never wears out and takes no " + key.location());
            }
            helper.assertTrue(!stack.isDamageableItem(), item + " does not wear out");
        });
        for (var gear : ModItems.gear()) {
            helper.assertValueEqual(gear.toStack().getEnchantmentValue(), 14, gear.getId() + ": how well it takes to a table");
        }
        ItemStack caster = ModItems.ARC_CASTER.toStack();
        List<ResourceLocation> onCaster = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements()
                .filter(caster::supportsEnchantment).map(one -> one.key().location()).toList();
        helper.assertValueEqual(onCaster, List.of(), "enchantments the Arc Caster takes");
        helper.succeed();
    }

    // ---- the Tuning Drill

    /** What each crystal digs and how fast. */
    @GameTest(template = EMPTY)
    public static void aDrillDigsWhatItsCrystalIsGoodFor(GameTestHelper helper) {
        List<Block> harder = List.of(Blocks.IRON_ORE, Blocks.DIAMOND_ORE, Blocks.OBSIDIAN);
        int[] digs = {2, 3, 3, 3, 3};
        double[] speed = {10, 18, 26, 36, 50};
        double[] hit = {3, 4, 4, 5, 5};
        for (int grade = 0; grade < digs.length; grade++) {
            ItemStack drill = drill(TuningDrillItem.Mode.SINGLE, full(grade));
            for (int block = 0; block < harder.size(); block++) {
                helper.assertValueEqual(drill.isCorrectToolForDrops(harder.get(block).defaultBlockState()), block < digs[grade],
                        "grade " + grade + " gets something out of " + harder.get(block));
            }
            helper.assertValueEqual(drill.isCorrectToolForDrops(Blocks.CLAY.defaultBlockState()), true, "it is a shovel at grade " + grade);
            helper.assertValueEqual(drill.isCorrectToolForDrops(Blocks.OAK_LOG.defaultBlockState()), false, "and no axe at grade " + grade);
            helper.assertValueEqual(drill.getDestroySpeed(Blocks.STONE.defaultBlockState()), (float) speed[grade], "the speed at grade " + grade);
            helper.assertValueEqual(drill.getAttributeModifiers().compute(1, EquipmentSlot.MAINHAND), 1 + hit[grade] - 2.8,
                    "damage and hit speed added up at grade " + grade);
        }
        helper.succeed();
    }

    static final BlockPos WALL = new BlockPos(4, 3, 3);

    /** A wall of stone, five by three and two deep, and a player who looks at its middle from the south. */
    static ServerPlayer atTheWall(GameTestHelper helper, ItemStack drill) {
        GearRigs.box(helper, WALL.offset(-2, -1, -1), WALL.offset(2, 1, 0), Blocks.STONE);
        ServerPlayer player = holding(helper, drill);
        stand(helper, player, new Vec3(4.5, 2, 6.5), WALL);
        return player;
    }

    static int gone(GameTestHelper helper, BlockPos from, BlockPos to) {
        return (int) BlockPos.betweenClosedStream(from, to).filter(pos -> helper.getBlockState(pos).isAir()).count();
    }

    /** The nine blocks of the side looked at, each paid for and each counted, and nothing behind them. */
    @GameTest(template = ARENA)
    public static void aDrillSetToThreeByThreeTakesTheSideItLooksAt(GameTestHelper helper) {
        ServerPlayer player = atTheWall(helper, drill(TuningDrillItem.Mode.FACE, full(NICKEL)));
        long before = charge(player);
        breakBlock(helper, player, WALL);
        helper.assertValueEqual(gone(helper, WALL.offset(-1, -1, 0), WALL.offset(1, 1, 0)), 9, "blocks gone of the nine");
        helper.assertValueEqual(gone(helper, WALL.offset(-2, -1, -1), WALL.offset(2, 1, 0)), 9, "blocks gone of the whole wall");
        helper.assertValueEqual(before - charge(player), 9 * aBlock(NICKEL), "FE for nine blocks");
        helper.assertValueEqual(lying(helper, Items.COBBLESTONE), 9, "cobblestone of nine stones");
        helper.assertValueEqual(TuningDrillItem.tuning(player.getMainHandItem()).cut(Blocks.STONE.defaultBlockState()), 9, "stones it is tuned by");
        sweep(helper);

        // Crouched it is one block, whatever it is set to.
        player = atTheWall(helper, player.getMainHandItem());
        player.setShiftKeyDown(true);
        breakBlock(helper, player, WALL);
        helper.assertValueEqual(gone(helper, WALL.offset(-2, -1, -1), WALL.offset(2, 1, 0)), 1, "blocks gone, crouched");
        sweep(helper);

        // From above it is the floor's nine.
        player = holding(helper, player.getMainHandItem());
        GearRigs.box(helper, new BlockPos(2, 2, 2), new BlockPos(6, 3, 6), Blocks.STONE);
        stand(helper, player, new Vec3(4.5, 4, 4.5), new BlockPos(4, 3, 4));
        breakBlock(helper, player, new BlockPos(4, 3, 4));
        helper.assertValueEqual(gone(helper, new BlockPos(3, 3, 3), new BlockPos(5, 3, 5)), 9, "blocks gone of the floor's nine");
        helper.assertValueEqual(gone(helper, new BlockPos(2, 2, 2), new BlockPos(6, 3, 6)), 9, "blocks gone of the whole floor");
        sweep(helper);
        helper.succeed();
    }

    /** Beside the block that is hit stay: what is much harder, what keeps something, what the drill cannot dig. */
    @GameTest(template = ARENA)
    public static void aDrillSetToThreeByThreeLeavesWhatDoesNotBelong(GameTestHelper helper) {
        ServerPlayer player = atTheWall(helper, drill(TuningDrillItem.Mode.FACE, full(LITHIUM)));
        Map<BlockPos, Block> stay = Map.of(WALL.above(), Blocks.OBSIDIAN, WALL.below(), Blocks.FURNACE, WALL.west(), Blocks.OAK_PLANKS,
                WALL.east(), Blocks.BEDROCK);
        stay.forEach(helper::setBlock);
        breakBlock(helper, player, WALL);
        stay.forEach((pos, block) -> helper.assertBlockPresent(block, pos));
        helper.assertValueEqual(gone(helper, WALL.offset(-1, -1, 0), WALL.offset(1, 1, 0)), 5, "blocks gone of the nine");
        sweep(helper);
        helper.succeed();
    }

    /** As many as the charge is good for, and a drill that is empty after the first takes no second. */
    @GameTest(template = ARENA)
    public static void aDrillTakesNoMoreThanItCanPayFor(GameTestHelper helper) {
        ServerPlayer player = atTheWall(helper, drill(TuningDrillItem.Mode.FACE, crystal(NICKEL, 4 * aBlock(NICKEL) + aBlock(NICKEL) / 2)));
        breakBlock(helper, player, WALL);
        helper.assertValueEqual(gone(helper, WALL.offset(-1, -1, 0), WALL.offset(1, 1, 0)), 4, "blocks four and a half blocks' FE pay for");
        helper.assertValueEqual(charge(player), aBlock(NICKEL) / 2, "FE left");
        helper.assertValueEqual(lying(helper, Items.COBBLESTONE), 4, "and every one of them dropped");
        sweep(helper);
        helper.succeed();
    }

    /** Something that hears of the second block takes the drill out of the hand: it digs no further. */
    @GameTest(template = ARENA)
    public static void aDrillThatIsTakenWhileItDigsDigsNoFurther(GameTestHelper helper) {
        ServerPlayer player = atTheWall(helper, drill(TuningDrillItem.Mode.FACE, full(NICKEL)));
        int[] heard = {0};
        Consumer<BlockEvent.BreakEvent> thief = broken -> {
            if (broken.getPlayer() == player && ++heard[0] == 2) {
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            }
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, thief);
        try {
            breakBlock(helper, player, WALL);
        } finally {
            NeoForge.EVENT_BUS.unregister(thief);
        }
        int gone = gone(helper, WALL.offset(-1, -1, 0), WALL.offset(1, 1, 0));
        helper.assertTrue(gone >= 1 && gone <= 2, "blocks gone of the nine with the drill taken at the second: " + gone);
        sweep(helper);
        helper.succeed();
    }

    /** One metal's ore is one vein, corners and deepslate included, and other ores and the stone stay. */
    @GameTest(template = ARENA)
    public static void aDrillSetToVeinTakesTheWholeOre(GameTestHelper helper) {
        GearRigs.box(helper, new BlockPos(1, 2, 1), new BlockPos(7, 6, 5), Blocks.STONE);
        List<BlockPos> iron = List.of(new BlockPos(4, 3, 5), new BlockPos(4, 3, 4), new BlockPos(5, 4, 3), new BlockPos(6, 5, 2));
        List<BlockPos> deep = List.of(new BlockPos(3, 3, 3), new BlockPos(2, 3, 2));
        iron.forEach(pos -> helper.setBlock(pos, Blocks.IRON_ORE));
        deep.forEach(pos -> helper.setBlock(pos, Blocks.DEEPSLATE_IRON_ORE));
        BlockPos copper = new BlockPos(5, 3, 4);
        helper.setBlock(copper, Blocks.COPPER_ORE);
        ServerPlayer player = holding(helper, drill(TuningDrillItem.Mode.VEIN, full(NICKEL)));
        stand(helper, player, new Vec3(4.5, 2, 7.5), iron.getFirst());
        long before = charge(player);
        breakBlock(helper, player, iron.getFirst());
        helper.assertValueEqual(gone(helper, new BlockPos(1, 2, 1), new BlockPos(7, 6, 5)), 6, "blocks gone, and the vein has six");
        helper.assertBlockPresent(Blocks.COPPER_ORE, copper);
        helper.assertValueEqual(before - charge(player), 6 * aBlock(NICKEL), "FE for the vein");
        helper.assertValueEqual(lying(helper, Items.RAW_IRON), 6, "raw iron of six ores");
        sweep(helper);

        // Stone is no vein.
        breakBlock(helper, player, new BlockPos(1, 2, 5));
        helper.assertValueEqual(gone(helper, new BlockPos(1, 2, 1), new BlockPos(7, 6, 5)), 7, "blocks gone after a stone");
        sweep(helper);

        // And no vein is longer than the config says.
        GearRigs.box(helper, new BlockPos(1, 2, 1), new BlockPos(5, 6, 5), Blocks.COAL_ORE);
        breakBlock(helper, player, new BlockPos(3, 6, 3));
        helper.assertValueEqual(gone(helper, new BlockPos(1, 2, 1), new BlockPos(5, 6, 5)), 64, "blocks gone of a vein of 125");
        sweep(helper);
        helper.succeed();
    }

    /** One outline round all of it: no line inside a flat side, and one where two blocks touch at an edge alone. */
    @GameTest(template = EMPTY)
    public static void whatADrillTakesHasOneOutline(GameTestHelper helper) {
        BlockPos at = new BlockPos(100, -30, 7);
        Map<String, List<BlockPos>> bodies = new LinkedHashMap<>();
        bodies.put("one block: 12", List.of(at));
        bodies.put("two beside each other: 16", List.of(at, at.east()));
        bodies.put("two that touch at an edge: 23", List.of(at, at.offset(1, 1, 0)));
        bodies.put("an L of three: 22", List.of(at, at.east(), at.above()));
        bodies.put("nine of a wall: 28", BlockPos.betweenClosedStream(at.offset(-1, -1, 0), at.offset(1, 1, 0)).map(BlockPos::immutable).toList());
        bodies.put("twenty-five of a floor: 44", BlockPos.betweenClosedStream(at.offset(-2, 0, -2), at.offset(2, 0, 2)).map(BlockPos::immutable).toList());
        bodies.put("a cube of twenty-seven: 36", BlockPos.betweenClosedStream(at.offset(-1, -1, -1), at.offset(1, 1, 1)).map(BlockPos::immutable).toList());
        bodies.forEach((name, blocks) -> {
            var lines = JoinedOutline.of(blocks, at);
            helper.assertValueEqual(name.substring(0, name.indexOf(':')) + ": " + lines.size() / JoinedOutline.NUMBERS, name, "lines a block long round");
            for (int line = 0; line < lines.size(); line += JoinedOutline.NUMBERS) {
                float length = Math.abs(lines.getFloat(line) - lines.getFloat(line + 3)) + Math.abs(lines.getFloat(line + 1) - lines.getFloat(line + 4))
                        + Math.abs(lines.getFloat(line + 2) - lines.getFloat(line + 5));
                helper.assertTrue(length == 1 && Math.abs(lines.getFloat(line)) <= 3, name + ": a line that is no edge of a block near where it is seen from");
            }
        });
        helper.succeed();
    }

    /** Every block it takes is asked for: what a claim keeps stands, costs nothing and drops nothing. */
    @GameTest(template = ARENA)
    public static void aClaimIsAskedForEveryBlockOfADrillAndEveryLogOfACutter(GameTestHelper helper) {
        ServerPlayer player = atTheWall(helper, drill(TuningDrillItem.Mode.FACE, full(NICKEL)));
        BlockPos kept = helper.absolutePos(WALL.above());
        BlockPos trunk = new BlockPos(7, 2, 7);
        BlockPos keptLog = helper.absolutePos(trunk.above(2));
        Consumer<BlockEvent.BreakEvent> claim = event -> {
            if (event.getLevel() == helper.getLevel() && (event.getPos().equals(kept) || event.getPos().equals(keptLog))) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, claim);
        try {
            long before = charge(player);
            breakBlock(helper, player, WALL);
            helper.assertBlockPresent(Blocks.STONE, WALL.above());
            helper.assertValueEqual(gone(helper, WALL.offset(-1, -1, 0), WALL.offset(1, 1, 0)), 8, "blocks gone of the nine");
            helper.assertValueEqual(before - charge(player), 8 * aBlock(NICKEL), "FE for the eight");
            helper.assertValueEqual(lying(helper, Items.COBBLESTONE), 8, "cobblestone of the eight");
            sweep(helper);

            tree(helper, trunk);
            player.setItemInHand(InteractionHand.MAIN_HAND, fitted(ModItems.ARC_CUTTER.toStack(), full(NICKEL)));
            cut(helper, player, trunk);
            helper.assertBlockPresent(Blocks.OAK_LOG, trunk.above(2));
            helper.assertValueEqual(lying(helper, Items.OAK_LOG), 3, "logs of the four that are not the claim's");
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
        sweep(helper);
        helper.succeed();
    }

    /** A tree of four logs with a crown of nine leaves over its top two. */
    static void tree(GameTestHelper helper, BlockPos foot) {
        helper.setBlock(foot.below(), Blocks.DIRT);
        for (int up = 0; up < 4; up++) {
            helper.setBlock(foot.above(up), Blocks.OAK_LOG);
        }
        BlockState leaf = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            helper.setBlock(foot.above(2).relative(side), leaf);
            helper.setBlock(foot.above(3).relative(side), leaf);
        }
        helper.setBlock(foot.above(4), leaf);
    }

    /** In creative the game breaks at once and asks no tool: the others go all the same, free and without drops. */
    @GameTest(template = ARENA)
    public static void aDrillTakesTheSameBlocksInCreative(GameTestHelper helper) {
        ServerPlayer player = atTheWall(helper, drill(TuningDrillItem.Mode.FACE, crystal(LEAD, 0)));
        player.setGameMode(GameType.CREATIVE);
        player.gameMode.handleBlockBreakAction(helper.absolutePos(WALL), ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,
                Direction.SOUTH, 320, 0);
        helper.assertValueEqual(gone(helper, WALL.offset(-1, -1, 0), WALL.offset(1, 1, 0)), 9, "blocks gone of the nine");
        helper.assertValueEqual(gone(helper, WALL.offset(-2, -1, -1), WALL.offset(2, 1, 0)), 9, "blocks gone of the whole wall");
        helper.assertValueEqual(lying(helper, null), 0, "items lying about");
        helper.assertValueEqual(charge(player), 0L, "its charge");
        helper.succeed();
    }

    /** A client may say it hit any block of the world: one that is out of reach keeps its neighbours. */
    @GameTest(template = ARENA)
    public static void aHitFromFarAwayTakesNoNeighbours(GameTestHelper helper) {
        ServerPlayer player = atTheWall(helper, drill(TuningDrillItem.Mode.FACE, crystal(LEAD, 0)));
        player.setGameMode(GameType.CREATIVE);
        stand(helper, player, new Vec3(4.5, 42, 6.5), WALL);
        player.gameMode.handleBlockBreakAction(helper.absolutePos(WALL), ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,
                Direction.SOUTH, 320, 0);
        helper.assertValueEqual(gone(helper, WALL.offset(-2, -1, -1), WALL.offset(2, 1, 0)), 0, "blocks gone of a wall forty blocks away");
        helper.succeed();
    }

    /** A drill out of a command that knows more kinds than a client can be sent: it is cut, and nobody is thrown out. */
    @GameTest(template = ARENA)
    public static void aDrillThatKnowsTooManyKindsCanBeSent(GameTestHelper helper) {
        List<Tuning.Kind> kinds = new ArrayList<>();
        for (int count = 0; count < 100; count++) {
            kinds.add(new Tuning.Kind(net.minecraft.resources.ResourceLocation.withDefaultNamespace("kind_" + count), 100 - count));
        }
        Tuning tuning = new Tuning(kinds);
        helper.assertValueEqual(tuning.kinds().size(), 64, "kinds it knows of a hundred");
        Tuning.STREAM_CODEC.encode(new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),
                helper.getLevel().registryAccess()), tuning);
        helper.succeed();
    }

    /** The cutter as well: the whole tree, nothing on the ground, and crouched the one log. */
    @GameTest(template = ARENA)
    public static void aCutterFellsATreeInCreative(GameTestHelper helper) {
        BlockPos foot = new BlockPos(4, 2, 4);
        ServerPlayer player = holding(helper, fitted(ModItems.ARC_CUTTER.toStack(), crystal(LEAD, 0)));
        player.setGameMode(GameType.CREATIVE);
        stand(helper, player, new Vec3(4.5, 2, 6.5), foot);
        for (boolean crouched : new boolean[]{true, false}) {
            tree(helper, foot);
            player.setShiftKeyDown(crouched);
            player.gameMode.handleBlockBreakAction(helper.absolutePos(foot), ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,
                    Direction.SOUTH, 320, 0);
            fall(helper);
            int left = gone(helper, foot.offset(-1, 0, -1), foot.offset(1, 4, 1));
            helper.assertValueEqual(45 - left, crouched ? 12 : 0, "logs and leaves left of thirteen, " + (crouched ? "crouched" : "standing"));
        }
        helper.assertValueEqual(lying(helper, null), 0, "items lying about");
        helper.succeed();
    }

    /** What the drill does to one block its enchantments do to all of them. */
    @GameTest(template = ARENA)
    public static void silkTouchOnADrillCountsForEveryBlock(GameTestHelper helper) {
        ItemStack drill = drill(TuningDrillItem.Mode.FACE, full(NICKEL));
        drill.enchant(enchantment(helper, Enchantments.SILK_TOUCH), 1);
        breakBlock(helper, atTheWall(helper, drill), WALL);
        helper.assertValueEqual(lying(helper, Items.STONE), 9, "stones it got whole");
        sweep(helper);
        helper.succeed();
    }

    /** The more of a block it has cut the faster it cuts it, up to twice as fast at a thousand. */
    @GameTest(template = EMPTY)
    public static void aDrillGetsFasterAtWhatItDigs(GameTestHelper helper) {
        ItemStack drill = drill(TuningDrillItem.Mode.SINGLE, full(LEAD));
        BlockState stone = Blocks.STONE.defaultBlockState();
        ResourceLocation id = ResourceLocation.withDefaultNamespace("stone");
        int[] cut = {0, 1, 500, 999, 1_000};
        float[] speed = {10, 10.01F, 15, 19.99F, 20};
        for (int at = 0; at < cut.length; at++) {
            drill.set(ModDataComponents.TUNING.get(), cut[at] == 0 ? Tuning.NONE : new Tuning(List.of(new Tuning.Kind(id, cut[at]))));
            helper.assertTrue(Math.abs(drill.getDestroySpeed(stone) - speed[at]) < 0.0005F,
                    "after " + cut[at] + " stones it digs at " + drill.getDestroySpeed(stone) + ", expected " + speed[at]);
        }
        helper.assertValueEqual(drill.getDestroySpeed(Blocks.ANDESITE.defaultBlockState()), 10.0F, "its speed on what it never cut");

        // Fully tuned nothing on it changes any more, so nothing is sent for every block either.
        Tuning whole = TuningDrillItem.tuning(drill);
        helper.assertTrue(whole.withOneMore(stone, GearStats.tuningBlocks()) == whole, "a tuned drill keeps the same component");

        // The most first, and a seventeenth kind takes the place of the one cut least.
        Tuning tuning = Tuning.NONE;
        int most = GearStats.tuningKinds();
        helper.assertValueEqual(most, 16, "kinds a drill remembers, by the config's own default");
        List<Block> kinds = BuiltInRegistries.BLOCK.stream().skip(1).limit(most + 1).toList();
        for (int place = 0; place < most; place++) {
            for (int times = 0; times < most + 1 - place; times++) {
                tuning = tuning.withOneMore(kinds.get(place).defaultBlockState(), 1_000);
            }
        }
        List<Integer> counts = tuning.kinds().stream().map(Tuning.Kind::cut).toList();
        helper.assertValueEqual(counts, IntStream.iterate(17, cutNow -> cutNow - 1).limit(16).boxed().toList(), "blocks cut, the most first");
        tuning = tuning.withOneMore(kinds.get(most).defaultBlockState(), 1_000);
        helper.assertValueEqual(tuning.kinds().size(), most, "kinds it remembers");
        helper.assertValueEqual(tuning.cut(kinds.get(most - 1).defaultBlockState()), 0, "the one cut least, forgotten");
        helper.assertValueEqual(tuning.cut(kinds.getFirst().defaultBlockState()), 17, "the one cut most");
        helper.assertValueEqual(tuning.cut(kinds.get(most).defaultBlockState()), 1, "the new one");

        // And all of it survives a save.
        ItemStack kept = drill(TuningDrillItem.Mode.VEIN, crystal(NICKEL, 1_234));
        kept.set(ModDataComponents.TUNING.get(), tuning);
        ItemStack back = OversizedStacks.read(OversizedStacks.write(kept, helper.getLevel().registryAccess()), helper.getLevel().registryAccess());
        helper.assertTrue(ItemStack.matches(kept, back), "a drill saved and loaded is the same drill: " + back);
        helper.succeed();
    }

    // ---- the Arc Cutter

    record Grown(TreeGrower grower, Block sapling, boolean wide) {
    }

    static final List<Grown> TREES = List.of(new Grown(TreeGrower.OAK, Blocks.OAK_SAPLING, false),
            new Grown(TreeGrower.BIRCH, Blocks.BIRCH_SAPLING, false), new Grown(TreeGrower.SPRUCE, Blocks.SPRUCE_SAPLING, false),
            new Grown(TreeGrower.JUNGLE, Blocks.JUNGLE_SAPLING, false), new Grown(TreeGrower.ACACIA, Blocks.ACACIA_SAPLING, false),
            new Grown(TreeGrower.CHERRY, Blocks.CHERRY_SAPLING, false), new Grown(TreeGrower.AZALEA, Blocks.AZALEA, false),
            new Grown(TreeGrower.MANGROVE, Blocks.MANGROVE_PROPAGULE, false),
            new Grown(TreeGrower.DARK_OAK, Blocks.DARK_OAK_SAPLING, true), new Grown(TreeGrower.SPRUCE, Blocks.SPRUCE_SAPLING, true),
            new Grown(TreeGrower.JUNGLE, Blocks.JUNGLE_SAPLING, true));
    static final BlockPos FOOT = new BlockPos(11, 2, 11);
    /** Trees of each kind: they branch and lean by chance, and each seed is another tree. */
    private static final int SEEDS = 6;

    /** Grows one in the middle of the field; the test's own trees are the same at every run. */
    static void grow(GameTestHelper helper, Grown tree, int seed) {
        List<BlockPos> feet = tree.wide() ? List.of(FOOT, FOOT.east(), FOOT.south(), FOOT.south().east()) : List.of(FOOT);
        for (BlockPos foot : feet) {
            helper.setBlock(foot.below(), Blocks.DIRT);
            helper.setBlock(foot, tree.sapling());
        }
        ServerLevel level = helper.getLevel();
        // A mangrove finds no place for its roots now and then.
        helper.assertTrue(IntStream.range(0, 10).anyMatch(again -> tree.grower().growTree(level, level.getChunkSource().getGenerator(),
                helper.absolutePos(FOOT), tree.sapling().defaultBlockState(), RandomSource.create(seed + 100L * again))),
                "the rig: a tree of " + tree.sapling() + " grows from seed " + seed);
    }

    /** Logs, or leaves, that stand in the field and over it: a jungle tree is higher than its walls. */
    static List<BlockPos> standing(GameTestHelper helper, boolean logs) {
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(-2, 2, -2), new BlockPos(25, 48, 25))) {
            if (helper.getBlockState(pos).is(logs ? BlockTags.LOGS : BlockTags.LEAVES)) {
                found.add(pos.immutable());
            }
        }
        return found;
    }

    /** Cuts, and lets all of it fall at once: most tests ask what goes and not when. */
    static void cut(GameTestHelper helper, ServerPlayer player, BlockPos at) {
        breakBlock(helper, player, at);
        fall(helper);
    }

    /** What the ticks after a cut do, one after the other in this one; how long each took, in ms. */
    static List<Double> fall(GameTestHelper helper) {
        List<Double> took = new ArrayList<>();
        while (FallingTrees.isAnyFalling() && took.size() < 1_000) {
            long start = System.nanoTime();
            FallingTrees.onServerTick(new ServerTickEvent.Post(() -> true, helper.getLevel().getServer()));
            took.add((System.nanoTime() - start) / 1.0E6);
        }
        return took;
    }

    /** Leaves that hang on something, as the game counts it: a tree may have some of its own that fall by themselves. */
    private static int hanging(GameTestHelper helper) {
        return (int) standing(helper, false).stream().filter(pos -> helper.getBlockState(pos).getOptionalValue(LeavesBlock.DISTANCE)
                .orElse(1) < LeavesBlock.DECAY_DISTANCE).count();
    }

    /** Every kind of tree the game grows from a sapling, whole, at one cut, and paid for by the log. */
    @GameTest(template = FIELD, timeoutTicks = 400, skyAccess = true)
    public static void aCutterBringsDownEveryKindOfTreeWhole(GameTestHelper helper) {
        var sequence = helper.startSequence();
        for (Grown tree : TREES) {
            for (int number = 1; number <= SEEDS; number++) {
                int seed = number;
                sequence.thenExecuteAfter(1, () -> {
                    String name = (tree.wide() ? "four " : "one ") + tree.sapling() + ", seed " + seed;
                    grow(helper, tree, seed);
                    int logs = standing(helper, true).size();
                    int roots = roots(helper);
                    helper.assertTrue(logs >= 4 && standing(helper, false).size() >= 10, "the rig: " + name + " is a tree of " + logs + " logs");
                    helper.assertValueEqual(roots > 0, tree.sapling() == Blocks.MANGROVE_PROPAGULE, "the rig: " + name + " stands on roots");
                    ServerPlayer player = holding(helper, fitted(ModItems.ARC_CUTTER.toStack(), full(NICKEL)));
                    long before = charge(player);
                    cut(helper, player, lowestLog(helper));
                    helper.assertValueEqual(standing(helper, true).size(), 0, name + ": logs of " + logs + " that still stand");
                    helper.assertValueEqual(hanging(helper), 0, name + ": leaves that still hang");
                    standing(helper, false).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                    helper.assertValueEqual(roots(helper), 0, name + ": roots of " + roots + " that still stand");
                    helper.assertValueEqual(before - charge(player), (logs + roots) * aBlock(NICKEL), name + ": FE for " + logs + " logs and " + roots + " roots");
                    int got = GearRigs.drops(helper).stream().filter(drop -> drop.getItem().is(ItemTags.LOGS))
                            .mapToInt(drop -> drop.getItem().getCount()).sum();
                    helper.assertValueEqual(got, logs, name + ": logs it dropped");
                    clear(helper);
                    sweep(helper);
                });
            }
        }
        sequence.thenSucceed();
    }

    static int roots(GameTestHelper helper) {
        return (int) BlockPos.betweenClosedStream(new BlockPos(0, 2, 0), new BlockPos(23, 20, 23))
                .filter(pos -> helper.getBlockState(pos).is(Blocks.MANGROVE_ROOTS)).count();
    }

    /** Takes away what a tree leaves: what hung on it. */
    static void clear(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(0, 2, 0), new BlockPos(23, 20, 23))) {
            BlockState state = helper.getBlockState(pos);
            if (!state.isAir()) {
                helper.setBlock(pos, Blocks.AIR);
            }
        }
    }

    /** The foot of the trunk: a mangrove's stands on its roots, above the place it was planted in. */
    static BlockPos lowestLog(GameTestHelper helper) {
        return standing(helper, true).stream().min(Comparator.comparingInt(BlockPos::getY)).orElseThrow();
    }

    /**
     * Trees as other mods grow them (2026-12-26): bark all round and branches in the trunk, a foot that
     * spreads, a trunk that bends under its crown. All of them stood for ever, or left wood in the air.
     */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void aCutterBringsDownTreesOfOtherShapes(GameTestHelper helper) {
        BlockPos top = FOOT.above(6);
        List<BlockPos> straight = IntStream.rangeClosed(0, 6).mapToObj(FOOT::above).toList();
        Map<String, List<BlockPos>> shapes = new LinkedHashMap<>();
        shapes.put("bark all round in the trunk", straight);
        shapes.put("a foot that spreads", and(straight, FOOT.north(), FOOT.south(), FOOT.east(), FOOT.west(), FOOT.north().above(), FOOT.east(2)));
        // Under the crown it goes over three to the side, along the ground, and stands there.
        shapes.put("a trunk that bends", List.of(top, top.below(), top.below(2), top.below(2).east(), top.below(2).east(2),
                top.below(3).east(3), top.below(4).east(3), top.below(5).east(3), FOOT.east(3)));
        var sequence = helper.startSequence();
        shapes.forEach((name, logs) -> sequence.thenExecuteAfter(1, () -> {
            for (BlockPos log : logs) {
                helper.setBlock(log.below(), log.getY() == FOOT.getY() ? Blocks.DIRT : helper.getBlockState(log.below()).getBlock());
                helper.setBlock(log, log.getY() % 3 == 0 ? Blocks.OAK_WOOD : Blocks.OAK_LOG);
            }
            leavesOn(helper, top);
            ServerPlayer player = holding(helper, fitted(ModItems.ARC_CUTTER.toStack(), full(NICKEL)));
            cut(helper, player, top);
            helper.assertValueEqual(standing(helper, true).size(), 0, name + ": logs of " + logs.size() + " that still stand");
            helper.assertValueEqual(hanging(helper), 0, name + ": leaves that still hang");
            sweep(helper);
        }));
        sequence.thenSucceed();
    }

    private static List<BlockPos> and(List<BlockPos> some, BlockPos... more) {
        List<BlockPos> all = new ArrayList<>(some);
        all.addAll(List.of(more));
        return all;
    }

    private static void leavesOn(GameTestHelper helper, BlockPos top) {
        for (Direction side : Direction.values()) {
            if (side != Direction.DOWN) {
                helper.setBlock(top.relative(side), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1));
            }
        }
    }

    /** One log against a trunk goes with the tree, and stays when it holds something up; stripped wood never grew. */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void aLogThatSomethingBuiltTouchesStaysWhenItsTreeGoes(GameTestHelper helper) {
        BlockPos post = FOOT.east();
        List<Runnable> builds = List.of(() -> helper.setBlock(post.above(), Blocks.OAK_PLANKS), () -> helper.setBlock(post.above(), Blocks.COBBLESTONE),
                () -> helper.setBlock(post, Blocks.STRIPPED_OAK_LOG), () -> helper.setBlock(post.south(), Blocks.BIRCH_LOG));
        var sequence = helper.startSequence();
        for (int number = 0; number <= builds.size(); number++) {
            int build = number;
            sequence.thenExecuteAfter(1, () -> {
                for (int up = 0; up < 5; up++) {
                    helper.setBlock(FOOT.above(up), Blocks.OAK_LOG);
                }
                helper.setBlock(FOOT.below(), Blocks.DIRT);
                helper.setBlock(post, Blocks.OAK_LOG);
                leavesOn(helper, FOOT.above(4));
                if (build < builds.size()) {
                    builds.get(build).run();
                }
                int others = standing(helper, true).size() - 5;
                cut(helper, holding(helper, fitted(ModItems.ARC_CUTTER.toStack(), full(NICKEL))), FOOT);
                helper.assertValueEqual(standing(helper, true).size(), build < builds.size() ? others : 0,
                        "logs that stand with " + (build < builds.size() ? "build " + build : "nothing built") + " at the log beside the trunk");
                for (BlockPos pos : BlockPos.betweenClosed(FOOT.offset(-1, 0, -1), FOOT.offset(2, 5, 2))) {
                    helper.setBlock(pos, Blocks.AIR);
                }
                sweep(helper);
            });
        }
        sequence.thenSucceed();
    }

    private static boolean isInLeaves(GameTestHelper helper, BlockPos pos) {
        return Arrays.stream(Direction.values()).anyMatch(side -> helper.getBlockState(pos.relative(side)).is(BlockTags.LEAVES));
    }

    /** What touches the bare trunk from the side is a house, though its wood is the same. */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void aHouseAgainstATreeStaysWhenTheTreeGoes(GameTestHelper helper) {
        // A beam from the trunk along the ground to a post of three; a second post right against the trunk.
        List<BlockPos> house = new ArrayList<>(List.of(FOOT.north(), FOOT.east(6).above(), FOOT.east(6).above(2)));
        for (int along = 1; along <= 6; along++) {
            house.add(FOOT.east(along));
        }
        int[] trees = new int[1];
        var sequence = helper.startSequence();
        for (int number = 1; number <= 2 * SEEDS; number++) {
            int seed = number;
            sequence.thenExecuteAfter(1, () -> {
                grow(helper, TREES.getFirst(), seed);
                helper.setBlock(FOOT.north().below(), Blocks.DIRT);
                house.forEach(pos -> helper.setBlock(pos, Blocks.OAK_LOG));
            }).thenExecuteAfter(3, () -> {
                if (house.stream().noneMatch(pos -> isInLeaves(helper, pos))) {
                    trees[0]++;
                    ServerPlayer player = holding(helper, fitted(ModItems.ARC_CUTTER.toStack(), full(NICKEL)));
                    cut(helper, player, FOOT);
                    List<BlockPos> left = standing(helper, true);
                    helper.assertTrue(left.containsAll(house) && left.size() == house.size(),
                            "seed " + seed + ": of a house of " + house.size() + " logs and a tree stand " + left);
                    helper.assertValueEqual(hanging(helper), 0, "seed " + seed + ": leaves that still hang");

                    // And a log of the house by itself is one log.
                    cut(helper, player, FOOT.east(3));
                    helper.assertValueEqual(standing(helper, true).size(), house.size() - 1, "seed " + seed + ": logs of the house after one cut");
                }
                standing(helper, true).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                standing(helper, false).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                sweep(helper);
            });
        }
        sequence.thenExecute(() -> helper.assertTrue(trees[0] >= 3, "the rig: only " + trees[0] + " trees keep their leaves off the house"))
                .thenSucceed();
    }

    /**
     * A post under a log in the leaves looks like the trunk under the crown, so it goes with the tree
     * down to the ground; one under a log past the fourth stands with it. The guide says so.
     */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void aPostUnderABranchGoesWithTheTree(GameTestHelper helper) {
        List<BlockPos> beam = new ArrayList<>();
        List<BlockPos> stays = new ArrayList<>();
        int[] height = new int[1];
        helper.startSequence().thenExecuteAfter(1, () -> {
            grow(helper, TREES.getFirst(), 1);
            height[0] = standing(helper, false).stream().mapToInt(BlockPos::getY).min().orElseThrow();
            for (int along = 1; along <= 12; along++) {
                beam.add(new BlockPos(FOOT.getX() + along, height[0], FOOT.getZ()));
            }
            beam.forEach(pos -> helper.setBlock(pos, Blocks.OAK_LOG));
        }).thenExecuteAfter(3, () -> {
            int last = beam.stream().filter(pos -> isInLeaves(helper, pos)).mapToInt(BlockPos::getX).max().orElseThrow();
            for (int up = 2; up < height[0]; up++) {
                helper.setBlock(new BlockPos(last + 3, up, FOOT.getZ()), Blocks.OAK_LOG);
                BlockPos beyond = new BlockPos(last + 6, up, FOOT.getZ());
                helper.setBlock(beyond, Blocks.OAK_LOG);
                stays.add(beyond);
            }
            beam.stream().filter(pos -> pos.getX() > last + 4).forEach(stays::add);
            helper.assertTrue(height[0] >= 4 && stays.size() >= 5, "the rig: a beam at " + height[0] + " with " + stays.size() + " logs in the open");
        }).thenExecuteAfter(3, () -> {
            cut(helper, holding(helper, fitted(ModItems.ARC_CUTTER.toStack(), full(NICKEL))), FOOT);
            List<BlockPos> left = standing(helper, true);
            helper.assertTrue(left.containsAll(stays) && left.size() == stays.size(), "of a beam on two posts stand " + left + " and not " + stays);
            sweep(helper);
        }).thenSucceed();
    }

    /** Wood laid into the leaves looks like a branch, so some of it goes with the tree, but never the house behind it. */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void aBeamThroughTheLeavesGoesAShortWayWithTheTree(GameTestHelper helper) {
        int aside = 4;
        var sequence = helper.startSequence();
        for (int number = 1; number <= SEEDS; number++) {
            int seed = number;
            List<BlockPos> beam = new ArrayList<>();
            sequence.thenExecuteAfter(1, () -> {
                grow(helper, TREES.getFirst(), seed);
                int lowest = standing(helper, false).stream().mapToInt(BlockPos::getY).min().orElseThrow();
                for (int along = 1; along <= 12; along++) {
                    beam.add(new BlockPos(FOOT.getX() + along, lowest, FOOT.getZ()));
                }
                beam.forEach(pos -> helper.setBlock(pos, Blocks.OAK_LOG));
            }).thenExecuteAfter(3, () -> {
                int last = beam.stream().filter(pos -> isInLeaves(helper, pos)).mapToInt(BlockPos::getX).max().orElseThrow();
                List<BlockPos> behind = beam.stream().filter(pos -> pos.getX() > last + aside).toList();
                helper.assertTrue(behind.size() >= 3, "the rig: seed " + seed + " leaves " + behind.size() + " logs of the beam in the open");
                cut(helper, holding(helper, fitted(ModItems.ARC_CUTTER.toStack(), full(NICKEL))), FOOT);
                List<BlockPos> left = standing(helper, true);
                helper.assertTrue(left.containsAll(behind) && left.size() == behind.size(), "seed " + seed + ": of a beam with leaves on it up to "
                        + last + " stand " + left + " and not " + behind);
                left.forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                standing(helper, false).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                sweep(helper);
            });
        }
        sequence.thenSucceed();
    }

    /** A roof that slopes away from the leaves, or a wall two logs thick, goes four logs far and no farther, as a beam does. */
    @GameTest(template = FIELD, timeoutTicks = 200, skyAccess = true)
    public static void aRoofAndAThickWallGoNoFartherThanABranch(GameTestHelper helper) {
        int aside = 4;
        int far = 7;
        Map<String, List<BlockPos>> houses = new LinkedHashMap<>();
        List<BlockPos> roof = new ArrayList<>();
        List<BlockPos> thick = new ArrayList<>();
        List<BlockPos> wall = new ArrayList<>();
        for (int along = 0; along < far; along++) {
            for (int wide = 0; wide < 2; wide++) {
                roof.add(new BlockPos(along, -along, wide));
                thick.add(new BlockPos(along, -along, wide));
                if (along + 1 < far) {
                    thick.add(new BlockPos(along + 1, -along, wide));
                }
                wall.add(new BlockPos(along, 0, wide));
                wall.add(new BlockPos(along, -1, wide));
            }
        }
        houses.put("a sloping roof", roof);
        houses.put("a sloping roof two logs thick", thick);
        houses.put("a wall two logs thick", wall);
        List<String> wrong = new ArrayList<>();
        var sequence = helper.startSequence();
        houses.forEach((name, shape) -> {
            for (int number = 1; number <= 3; number++) {
                int seed = number;
                List<BlockPos> house = new ArrayList<>();
                sequence.thenExecuteAfter(1, () -> {
                    grow(helper, TREES.getLast(), seed);
                    // Its first log lies at the edge of the leaves, and a beam ties it to the trunk through them.
                    BlockPos edge = standing(helper, false).stream().filter(leaf -> leaf.getY() >= far + 2 && leaf.getZ() == FOOT.getZ())
                            .max(Comparator.comparingInt(BlockPos::getX)).orElseThrow();
                    for (int x = FOOT.getX() + 2; x <= edge.getX(); x++) {
                        house.add(new BlockPos(x, edge.getY(), edge.getZ()));
                    }
                    shape.forEach(at -> house.add(edge.east().offset(at)));
                    house.forEach(pos -> helper.setBlock(pos, Blocks.JUNGLE_LOG));
                }).thenExecuteAfter(3, () -> {
                    int last = house.stream().filter(pos -> isInLeaves(helper, pos)).mapToInt(BlockPos::getX).max().orElseThrow();
                    List<BlockPos> behind = house.stream().filter(pos -> pos.getX() > last + aside).toList();
                    helper.assertTrue(behind.size() >= 2, "the rig: seed " + seed + " leaves " + behind.size() + " logs of " + name + " in the open");
                    cut(helper, holding(helper, fitted(ModItems.ARC_CUTTER.toStack(), full(DARMSTADTIUM))), FOOT);
                    List<BlockPos> left = standing(helper, true);
                    long gone = behind.stream().filter(pos -> !helper.getBlockState(pos).is(Blocks.JUNGLE_LOG)).count();
                    if (gone > 0) {
                        wrong.add(name + ", seed " + seed + ": " + gone + " of the " + behind.size() + " logs past the fourth went with the tree");
                    }
                    helper.assertTrue(house.containsAll(left), "seed " + seed + ": of the tree itself stand " + left);
                    house.forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                    standing(helper, false).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                    sweep(helper);
                });
            }
        });
        sequence.thenExecute(() -> helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong))).thenSucceed();
    }

    /** What touches the bare trunk is no part of the tree: a wall against a trunk of four, a floor of logs around the foot. */
    @GameTest(template = FIELD, timeoutTicks = 200, skyAccess = true)
    public static void aWallAtATrunkOfFourAndAFloorAroundAFootStay(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        List<BlockPos> house = new ArrayList<>();
        var sequence = helper.startSequence();
        for (Grown tree : List.of(TREES.getLast(), TREES.getFirst())) {
            Block wood = tree.wide() ? Blocks.JUNGLE_LOG : Blocks.OAK_LOG;
            sequence.thenExecuteAfter(1, () -> {
                house.clear();
                grow(helper, tree, 1);
                for (int along = 0; along < 4; along++) {
                    if (tree.wide()) {
                        for (int up = 0; up < 4; up++) {
                            house.add(FOOT.offset(2 + along, up, 0));
                            house.add(FOOT.offset(2 + along, up, 1));
                        }
                    } else {
                        house.add(FOOT.offset(1 + along, -1, 0));
                        house.add(FOOT.offset(1 + along, -1, 1));
                    }
                }
                house.forEach(pos -> helper.setBlock(pos, wood));
            }).thenExecuteAfter(3, () -> {
                helper.assertTrue(house.stream().noneMatch(pos -> isInLeaves(helper, pos)), "the rig: the house keeps clear of the leaves");
                cut(helper, holding(helper, fitted(ModItems.ARC_CUTTER.toStack(), full(DARMSTADTIUM))), FOOT);
                long gone = house.stream().filter(pos -> !helper.getBlockState(pos).is(wood)).count();
                if (gone > 0) {
                    wrong.add((tree.wide() ? "a wall at a trunk of four" : "a floor around the foot") + ": " + gone + " of " + house.size() + " logs went with the tree");
                }
                List<BlockPos> left = standing(helper, true);
                helper.assertTrue(house.containsAll(left), "of the tree itself stand " + left);
                house.forEach(pos -> helper.setBlock(pos, pos.getY() < FOOT.getY() ? Blocks.STONE : Blocks.AIR));
                standing(helper, false).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                sweep(helper);
            });
        }
        sequence.thenExecute(() -> helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong))).thenSucceed();
    }

    /** From the top down, so what a crystal that runs dry leaves is a trunk on its foot and not wood in the air. */
    @GameTest(template = ARENA)
    public static void aCutterThatRunsDryLeavesTheTrunkStanding(GameTestHelper helper) {
        BlockPos foot = new BlockPos(4, 2, 4);
        tree(helper, foot);
        // Cut in the middle: that log, and then two from the top.
        ServerPlayer player = holding(helper, fitted(ModItems.ARC_CUTTER.toStack(), crystal(LEAD, 3 * A_BLOCK)));
        cut(helper, player, foot.above(1));
        helper.assertValueEqual(lying(helper, Items.OAK_LOG), 3, "logs three logs' FE pay for");
        helper.assertBlockPresent(Blocks.OAK_LOG, foot);
        helper.assertValueEqual(charge(player), 0L, "FE left");
        sweep(helper);

        // And crouched, one log is one log.
        tree(helper, foot);
        player.setItemInHand(InteractionHand.MAIN_HAND, fitted(ModItems.ARC_CUTTER.toStack(), full(LEAD)));
        player.setShiftKeyDown(true);
        breakBlock(helper, player, foot);
        helper.assertValueEqual(lying(helper, Items.OAK_LOG), 1, "logs of a cut made crouched");
        sweep(helper);
        helper.succeed();
    }

    /** It strips a log as an axe does and shears a sheep as shears do, and each click is paid for once. */
    @GameTest(template = ARENA)
    public static void aCutterStripsAndShears(GameTestHelper helper) {
        BlockPos at = new BlockPos(4, 2, 4);
        ServerPlayer player = holding(helper, fitted(ModItems.ARC_CUTTER.toStack(), full(LEAD)));
        long before = charge(player);
        helper.setBlock(at, Blocks.OAK_LOG);
        LogicPadTests.rightClick(helper, player, at, false);
        helper.assertBlockPresent(Blocks.STRIPPED_OAK_LOG, at);
        helper.assertValueEqual(before - charge(player), (long) A_BLOCK, "FE for a log stripped");
        LogicPadTests.rightClick(helper, player, at, false);
        helper.assertValueEqual(before - charge(player), (long) A_BLOCK, "FE after a click that did nothing");

        Sheep sheep = helper.spawnWithNoFreeWill(EntityType.SHEEP, new BlockPos(6, 2, 6));
        player.setPos(sheep.position().add(1, 0, 0));
        player.interactOn(sheep, InteractionHand.MAIN_HAND);
        helper.assertTrue(sheep.isSheared(), "the sheep is shorn");
        helper.assertValueEqual(before - charge(player), 2L * A_BLOCK, "FE for the log and the sheep");
        helper.assertTrue(!player.getMainHandItem().isEmpty(), "and the cutter is still there");

        Sheep other = helper.spawnWithNoFreeWill(EntityType.SHEEP, new BlockPos(2, 2, 6));
        player.setItemInHand(InteractionHand.MAIN_HAND, fitted(ModItems.ARC_CUTTER.toStack(), crystal(LEAD, 0)));
        int heard = LogicPadTests.heard(player).size();
        player.interactOn(other, InteractionHand.MAIN_HAND);
        helper.assertTrue(!other.isSheared(), "an empty cutter shears nothing");
        helper.setBlock(at, Blocks.OAK_LOG);
        LogicPadTests.rightClick(helper, player, at, false);
        helper.assertBlockPresent(Blocks.OAK_LOG, at);
        List<String> said = LogicPadTests.heard(player);
        helper.assertValueEqual(said.subList(heard, said.size()), List.of("message.actualgenerators.gear.empty", "message.actualgenerators.gear.empty"),
                "what the player is told of a sheep and of a log");

        // Where a charged one would do nothing either, it is silent.
        player.interactOn(sheep, InteractionHand.MAIN_HAND);
        helper.setBlock(at, Blocks.STONE);
        LogicPadTests.rightClick(helper, player, at, false);
        helper.assertValueEqual(LogicPadTests.heard(player).size(), said.size(), "messages after a click on a shorn sheep and one on stone");

        // In creative nothing is paid, so an empty crystal will do.
        player.setGameMode(GameType.CREATIVE);
        helper.setBlock(at, Blocks.OAK_LOG);
        LogicPadTests.rightClick(helper, player, at, false);
        helper.assertBlockPresent(Blocks.STRIPPED_OAK_LOG, at);
        helper.succeed();
    }

    /** A pumpkin, a full hive and a wolf in armour ask the tool in the hand themselves: that click is paid for and told of too. */
    @GameTest(template = ARENA)
    public static void aCutterPaysForAPumpkinAHiveAndAWolfsArmour(GameTestHelper helper) {
        BlockPos pumpkin = new BlockPos(4, 2, 4);
        BlockPos hive = new BlockPos(6, 2, 4);
        BlockState full = Blocks.BEEHIVE.defaultBlockState().setValue(BeehiveBlock.HONEY_LEVEL, 5);
        ServerPlayer player = holding(helper, fitted(ModItems.ARC_CUTTER.toStack(), crystal(LEAD, 0)));
        Wolf wolf = wolfInArmour(helper, player);
        Runnable clicks = () -> {
            helper.setBlock(pumpkin, Blocks.PUMPKIN);
            helper.setBlock(hive, full);
            LogicPadTests.rightClick(helper, player, pumpkin, false);
            LogicPadTests.rightClick(helper, player, hive, false);
            player.interactOn(wolf, InteractionHand.MAIN_HAND);
        };
        clicks.run();
        helper.assertBlockPresent(Blocks.PUMPKIN, pumpkin);
        helper.assertValueEqual(helper.getBlockState(hive), full, "the hive after a click with an empty cutter");
        helper.assertTrue(wolf.hasArmor(), "an empty cutter leaves the wolf its armour");
        helper.assertValueEqual(LogicPadTests.heard(player), Collections.nCopies(3, "message.actualgenerators.gear.empty"),
                "what the player is told of a pumpkin, a hive and a wolf");

        player.setItemInHand(InteractionHand.MAIN_HAND, fitted(ModItems.ARC_CUTTER.toStack(), crystal(LEAD, 3 * A_BLOCK)));
        clicks.run();
        helper.assertBlockPresent(Blocks.CARVED_PUMPKIN, pumpkin);
        helper.assertValueEqual(helper.getBlockState(hive).getValue(BeehiveBlock.HONEY_LEVEL), 0, "honey left in the hive");
        helper.assertTrue(!wolf.hasArmor(), "the wolf's armour is off");
        helper.assertValueEqual(charge(player), 0L, "FE left of what a pumpkin, a hive and a wolf cost");

        // Clicks that shear nothing are free: a hive without honey, a carved pumpkin.
        player.setItemInHand(InteractionHand.MAIN_HAND, fitted(ModItems.ARC_CUTTER.toStack(), crystal(LEAD, 3 * A_BLOCK)));
        LogicPadTests.rightClick(helper, player, pumpkin, false);
        LogicPadTests.rightClick(helper, player, hive, false);
        helper.assertValueEqual(charge(player), 3L * A_BLOCK, "FE left after two clicks that did nothing");

        // In creative nothing is paid, so a crystal with nothing in it will do for all three.
        int told = LogicPadTests.heard(player).size();
        player.setGameMode(GameType.CREATIVE);
        player.setItemInHand(InteractionHand.MAIN_HAND, fitted(ModItems.ARC_CUTTER.toStack(), crystal(LEAD, 0)));
        wolf.setBodyArmorItem(new ItemStack(Items.WOLF_ARMOR));
        clicks.run();
        helper.assertBlockPresent(Blocks.CARVED_PUMPKIN, pumpkin);
        helper.assertValueEqual(helper.getBlockState(hive).getValue(BeehiveBlock.HONEY_LEVEL), 0, "honey left in the hive in creative");
        helper.assertTrue(!wolf.hasArmor(), "the wolf's armour is off in creative");
        helper.assertTrue(player.getMainHandItem().is(ModItems.ARC_CUTTER.get()), "the cutter is back in the hand after the wolf");
        helper.assertValueEqual(LogicPadTests.heard(player).size(), told, "messages after the clicks in creative");
        wolf.discard();
        sweep(helper);
        helper.succeed();
    }

    /** A wolf of the player's own. It looks its owner up among the players of the level, and a test's player never joined. */
    private static Wolf wolfInArmour(GameTestHelper helper, ServerPlayer owner) {
        Wolf wolf = new Wolf(EntityType.WOLF, helper.getLevel()) {
            @Override
            public LivingEntity getOwner() {
                return owner;
            }
        };
        wolf.tame(owner);
        wolf.setNoAi(true);
        wolf.setPos(helper.absoluteVec(new Vec3(6.5, 2, 6.5)));
        helper.getLevel().addFreshEntity(wolf);
        wolf.setBodyArmorItem(new ItemStack(Items.WOLF_ARMOR));
        owner.setPos(wolf.position().add(1, 0, 0));
        return wolf;
    }

    /** A claim that refuses the click on a block or on a mob is heard before the cutter does anything. */
    @GameTest(template = ARENA)
    public static void aClaimKeepsAPumpkinAHiveAndAWolfsArmour(GameTestHelper helper) {
        BlockPos pumpkin = new BlockPos(4, 2, 4);
        BlockPos hive = new BlockPos(6, 2, 4);
        ServerPlayer player = holding(helper, fitted(ModItems.ARC_CUTTER.toStack(), crystal(LEAD, 3 * A_BLOCK)));
        Wolf wolf = wolfInArmour(helper, player);
        helper.setBlock(pumpkin, Blocks.PUMPKIN);
        helper.setBlock(hive, Blocks.BEEHIVE.defaultBlockState().setValue(BeehiveBlock.HONEY_LEVEL, 5));
        Consumer<PlayerInteractEvent.RightClickBlock> blocks = event -> event.setCanceled(event.isCanceled() || event.getEntity() == player);
        Consumer<PlayerInteractEvent.EntityInteract> mobs = event -> event.setCanceled(event.isCanceled() || event.getEntity() == player);
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickBlock.class, blocks);
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.EntityInteract.class, mobs);
        try {
            LogicPadTests.rightClick(helper, player, pumpkin, false);
            LogicPadTests.rightClick(helper, player, hive, false);
            player.interactOn(wolf, InteractionHand.MAIN_HAND);
        } finally {
            NeoForge.EVENT_BUS.unregister(blocks);
            NeoForge.EVENT_BUS.unregister(mobs);
        }
        List<String> taken = new ArrayList<>();
        if (!helper.getBlockState(pumpkin).is(Blocks.PUMPKIN)) {
            taken.add("pumpkin");
        }
        if (helper.getBlockState(hive).getValue(BeehiveBlock.HONEY_LEVEL) != 5) {
            taken.add("hive");
        }
        if (!wolf.hasArmor()) {
            taken.add("wolf");
        }
        helper.assertValueEqual(taken, List.of(), "what the cutter took in a claim");
        helper.assertValueEqual(charge(player), 3L * A_BLOCK, "FE left after three clicks a claim refused");
        wolf.discard();
        sweep(helper);
        helper.succeed();
    }

    private static List<String> inMs(List<Double> took) {
        return took.stream().map(ms -> String.format(Locale.ROOT, "%.1f", ms)).toList();
    }

    /** What the largest tree the game grows costs in the slowest of the ticks it falls in. */
    @GameTest(template = FIELD, timeoutTicks = 200, skyAccess = true)
    public static void whatTheLargestTreeCostsATick(GameTestHelper helper) {
        List<Double> took = new ArrayList<>();
        int[] most = new int[2];
        var sequence = helper.startSequence();
        for (int number = 1; number <= 2 * SEEDS; number++) {
            int seed = number;
            sequence.thenExecuteAfter(2, () -> {
                grow(helper, TREES.getLast(), seed);
                int logs = standing(helper, true).size();
                int leaves = standing(helper, false).size();
                ServerPlayer player = holding(helper, fitted(ModItems.ARC_CUTTER.toStack(), full(NICKEL)));
                long start = System.nanoTime();
                breakBlock(helper, player, FOOT);
                double ms = (System.nanoTime() - start) / 1.0E6;
                double after = fall(helper).stream().mapToDouble(Double::doubleValue).max().orElse(0);
                helper.assertValueEqual(standing(helper, true).size(), 0, "logs that still stand");
                if (seed > SEEDS) {
                    took.add(Math.max(ms, after));
                    most[0] = Math.max(most[0], logs);
                    most[1] = Math.max(most[1], leaves);
                }
                sweep(helper);
            });
        }
        sequence.thenExecute(() -> {
            ActualGenerators.LOGGER.info("[perf] an Arc Cutter through a jungle tree four trunks wide, up to {} logs and {} leaves: {} ms in the slowest tick",
                    most[0], most[1], inMs(took));
        }).thenSucceed();
    }

    // ---- the Arc Caster

    static Mob target(GameTestHelper helper, EntityType<? extends Mob> type, BlockPos at) {
        Mob mob = helper.spawnWithNoFreeWill(type, at);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1_000);
        if (mob.getAttribute(Attributes.ARMOR) != null) {
            mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
        }
        mob.setHealth(1_000);
        return mob;
    }

    static double lost(Entity entity) {
        return entity instanceof Mob mob ? Math.round((1_000 - mob.getHealth()) * 100) / 100.0 : -1;
    }

    static ServerPlayer shoot(GameTestHelper helper, ItemStack caster, Vec3 feet, Entity at) {
        ServerPlayer player = holding(helper, caster);
        stand(helper, player, feet, at.blockPosition().subtract(helper.absolutePos(BlockPos.ZERO)));
        useInTheAir(helper, player, false);
        return player;
    }

    /** The arc goes on to the nearest monster each time, a fifth weaker, and to nothing else. */
    @GameTest(template = RING, timeoutTicks = 100)
    public static void anArcJumpsFromMonsterToMonster(GameTestHelper helper) {
        List<Mob> chain = new ArrayList<>();
        for (int place = 0; place < 5; place++) {
            chain.add(target(helper, EntityType.ZOMBIE, new BlockPos(8 + 4 * place, 2, 10)));
        }
        Mob named = target(helper, EntityType.ZOMBIE, new BlockPos(9, 2, 12));
        named.setCustomName(Component.literal("Bob"));
        Mob cow = target(helper, EntityType.COW, new BlockPos(9, 2, 8));
        Mob villager = target(helper, EntityType.VILLAGER, new BlockPos(10, 2, 8));
        ServerPlayer player = shoot(helper, fitted(ModItems.ARC_CASTER.toStack(), full(LEAD)), new Vec3(2.5, 2, 10.5), chain.getFirst());
        helper.assertValueEqual(chain.stream().map(GearTests::lost).toList(), List.of(8.0, 6.4, 5.12, 4.1, 0.0),
                "health lost by five monsters in a row, with a crystal good for three jumps");
        helper.assertValueEqual(List.of(lost(named), lost(cow), lost(villager)), List.of(0.0, 0.0, 0.0), "health lost by the one with a name, the cow and the villager");
        helper.assertValueEqual(ModItems.LEAD_FLUX_CRYSTAL.get().capacity() - charge(player), (long) A_SHOT, "FE for the shot");
        helper.assertTrue(player.getCooldowns().isOnCooldown(ModItems.ARC_CASTER.get()), "and it needs a moment before the next");
        useInTheAir(helper, player, false);
        helper.assertValueEqual(ModItems.LEAD_FLUX_CRYSTAL.get().capacity() - charge(player), (long) A_SHOT, "FE after a click in that moment");
        helper.succeed();
    }

    /** As far as its crystal reaches and no farther, and not through a wall. */
    @GameTest(template = RING, timeoutTicks = 100)
    public static void aShotReachesAsFarAsItsCrystalSays(GameTestHelper helper) {
        Mob far = target(helper, EntityType.ZOMBIE, new BlockPos(29, 2, 10));
        Vec3 feet = new Vec3(2.5, 2, 10.5);
        shoot(helper, fitted(ModItems.ARC_CASTER.toStack(), full(LEAD)), feet, far);
        helper.assertValueEqual(lost(far), 0.0, "health lost 27 blocks away, with a crystal that reaches 24");
        shoot(helper, fitted(ModItems.ARC_CASTER.toStack(), full(NICKEL)), feet, far);
        helper.assertValueEqual(lost(far), 12.0, "health lost 27 blocks away, with a crystal that reaches 32");
        far.setHealth(1_000);
        far.invulnerableTime = 0;
        GearRigs.box(helper, new BlockPos(15, 2, 8), new BlockPos(15, 5, 12), Blocks.STONE);
        shoot(helper, fitted(ModItems.ARC_CASTER.toStack(), full(NICKEL)), feet, far);
        helper.assertValueEqual(lost(far), 0.0, "health lost behind a wall");
        helper.succeed();
    }

    /** A claim that lets nobody hit something lets no arc hit it, by aim or by a jump. */
    @GameTest(template = RING, timeoutTicks = 100)
    public static void aClaimIsAskedForEveryoneAnArcHits(GameTestHelper helper) {
        Mob first = target(helper, EntityType.ZOMBIE, new BlockPos(8, 2, 10));
        Mob kept = target(helper, EntityType.ZOMBIE, new BlockPos(11, 2, 10));
        Mob last = target(helper, EntityType.ZOMBIE, new BlockPos(14, 2, 10));
        Consumer<AttackEntityEvent> claim = event -> {
            if (event.getTarget() == kept) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(AttackEntityEvent.class, claim);
        try {
            shoot(helper, fitted(ModItems.ARC_CASTER.toStack(), full(LEAD)), new Vec3(2.5, 2, 10.5), first);
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
        helper.assertValueEqual(lost(first), 8.0, "health lost by the one aimed at");
        helper.assertValueEqual(lost(kept), 0.0, "health lost by the one the claim keeps");
        helper.assertTrue(lost(last) > 0, "and the arc went on behind it");
        helper.succeed();
    }

    /** With less than a shot in it nothing leaves it, and the player is told which it is. */
    @GameTest(template = RING)
    public static void aCasterWithoutAShotInItSaysSo(GameTestHelper helper) {
        Mob mob = target(helper, EntityType.ZOMBIE, new BlockPos(8, 2, 10));
        Vec3 feet = new Vec3(2.5, 2, 10.5);
        ServerPlayer player = shoot(helper, ModItems.ARC_CASTER.toStack(), feet, mob);
        helper.assertValueEqual(LogicPadTests.heard(player), List.of("message.actualgenerators.gear.no_crystal"), "told without a crystal");
        player = shoot(helper, fitted(ModItems.ARC_CASTER.toStack(), crystal(LEAD, A_SHOT - 1)), feet, mob);
        helper.assertValueEqual(LogicPadTests.heard(player), List.of("message.actualgenerators.gear.too_little"), "told with a crystal too low for a shot");
        helper.assertValueEqual(charge(player), (long) A_SHOT - 1, "its charge");
        player = shoot(helper, fitted(ModItems.ARC_CASTER.toStack(), crystal(LEAD, 0)), feet, mob);
        helper.assertValueEqual(LogicPadTests.heard(player), List.of("message.actualgenerators.gear.empty"), "told with an empty crystal");
        helper.assertValueEqual(lost(mob), 0.0, "health lost");
        player = shoot(helper, fitted(ModItems.ARC_CASTER.toStack(), crystal(LEAD, A_SHOT + 1)), feet, mob);
        helper.assertValueEqual(LogicPadTests.heard(player), List.of("message.actualgenerators.gear.too_little"), "told with the last shot");
        helper.assertTrue(lost(mob) > 0, "the last shot hits");
        helper.succeed();
    }

    // ---- the window

    /**
     * The window is the tool's the server opened it on: a player who has swapped the slot by the time
     * the packet is there had a window with fewer slots than the server's, and was thrown out of the
     * world by the first item it named past the last one.
     */
    @GameTest(template = EMPTY)
    public static void theWindowIsTheToolsWhateverIsInThatSlotByThen(GameTestHelper helper) {
        for (var tool : ModItems.gear()) {
            ServerPlayer player = holding(helper, tool.toStack());
            GearMenu.open(player, player.getInventory().selected);
            var opened = player.containerMenu;
            helper.assertTrue(opened instanceof GearMenu, "the rig: a window for " + tool.getId());
            var packet = new net.minecraft.network.RegistryFriendlyByteBuf(LogicPadTests.openedWith(player).copy(),
                    helper.getLevel().registryAccess(), net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
            player.getInventory().setItem(player.getInventory().selected, new ItemStack(Items.STICK));
            helper.assertValueEqual(opened.getType().create(opened.containerId, player.getInventory(), packet).slots.size(),
                    opened.slots.size(), "slots of the window of " + tool.getId().getPath() + " at a client that holds a stick by then");
        }
        helper.succeed();
    }

    /** Crouched and at nothing; a crystal and the modules go in by hand and with a shift-click, and come out again. */
    @GameTest(template = EMPTY)
    public static void theWindowOpensCrouchedAndFitsWhatBelongs(GameTestHelper helper) {
        for (var tool : ModItems.gear()) {
            String name = tool.getId().getPath();
            ServerPlayer player = holding(helper, tool.toStack());
            stand(helper, player, new Vec3(1.5, 30, 1.5), new BlockPos(1, 60, 1));
            useInTheAir(helper, player, true);
            helper.assertTrue(player.containerMenu instanceof GearMenu, name + " used crouched opens its window, not " + player.containerMenu);
            GearMenu menu = (GearMenu) player.containerMenu;
            Inventory bag = player.getInventory();
            List<ItemStack> parts = new ArrayList<>();
            // The best crystal, so every slot of a tool is open once it is in.
            Item best = ModItems.fluxCrystals().getLast().get();
            parts.add(FluxCrystalItem.withEnergy(new ItemStack(best), 2, 7_000));
            for (GearModule module : GearModule.values()) {
                parts.add(module(module));
            }
            for (int place = 0; place < parts.size(); place++) {
                bag.setItem(9 + place, parts.get(place));
            }
            int fits = 0;
            for (int place = 0; place < parts.size(); place++) {
                // The arc of one caster is made to jump or to hit one, whichever comes first.
                boolean belongs = parts.get(place).is(best) ? ((Gear) tool.get()).takesCrystal()
                        : parts.get(place).getItem() instanceof GearModuleItem item && ((Gear) tool.get()).modules().contains(item.module())
                        && !(tool.get() == ModItems.ARC_CASTER.get() && item.module() == GearModule.FOCUS);
                int had = parts.get(place).getCount();
                menu.clicked(menu.ownSlots() + place, 0, ClickType.QUICK_MOVE, player);
                int in = (int) menu.slots.subList(0, menu.ownSlots()).stream().filter(slot -> slot.hasItem()).count();
                // More modules go into a caster than it has slots for.
                fits += belongs && fits < menu.ownSlots() ? 1 : 0;
                helper.assertValueEqual(in, fits, name + ": slots filled after a shift-click on " + parts.get(place));
                int left = IntStream.range(0, 36).mapToObj(bag::getItem).filter(stack -> !stack.isEmpty() && !stack.is(tool.get())
                        && !in(menu, stack)).mapToInt(ItemStack::getCount).sum();
                helper.assertTrue(left > 0 || place == parts.size() - 1, name + ": the rest is in the bag");
                helper.assertTrue(had > 0, "the rig");
            }
            helper.assertValueEqual(fits, menu.ownSlots(), name + ": parts that belong in it, and its slots");
            ItemStack held = player.getMainHandItem();
            if (((Gear) tool.get()).takesCrystal()) {
                helper.assertValueEqual(GearPower.energy(held), 7_000L, name + ": the charge of the crystal that went in");
                helper.assertValueEqual(count(bag, best), 1, name + ": crystals left in the bag");
            }
            // All of it comes out again.
            for (int slot = 0; slot < menu.ownSlots(); slot++) {
                menu.clicked(slot, 0, ClickType.QUICK_MOVE, player);
            }
            for (int slot = 0; slot < GearPower.SLOT_COUNT; slot++) {
                helper.assertTrue(GearPower.in(held, slot).isEmpty(), name + ": slot " + slot + " is empty again");
            }
            helper.assertValueEqual(IntStream.range(9, 36).map(slot -> bag.getItem(slot).getCount()).sum()
                    + IntStream.range(1, 9).map(slot -> bag.getItem(slot).getCount()).sum(), 2 + GearModule.values().length,
                    name + ": parts in the bag at the end, as many as at the start");
            player.closeContainer();
        }
        helper.succeed();
    }

    /** Every item of ours with a window of its own stays where it is while that is open: no click, no number key, no throw. */
    @GameTest(template = EMPTY)
    public static void noItemIsTakenFromUnderItsOwnWindow(GameTestHelper helper) {
        List<String> opened = new ArrayList<>();
        for (var entry : ModItems.ITEMS.getEntries()) {
            for (boolean crouching : new boolean[] {false, true}) {
                ItemStack host = new ItemStack(entry.get());
                ServerPlayer player = holding(helper, host);
                stand(helper, player, new Vec3(1.5, 30, 1.5), new BlockPos(1, 60, 1));
                useInTheAir(helper, player, crouching);
                if (player.containerMenu == player.inventoryMenu) {
                    continue;
                }
                String name = entry.getId().getPath();
                opened.add(name);
                for (int slot = 0; slot < player.containerMenu.slots.size(); slot++) {
                    for (ClickType click : List.of(ClickType.PICKUP, ClickType.QUICK_MOVE, ClickType.SWAP, ClickType.THROW)) {
                        player.containerMenu.clicked(slot, click == ClickType.SWAP ? player.getInventory().selected : 0, click, player);
                        helper.assertTrue(player.getMainHandItem() == host && host.getCount() == 1,
                                name + " is still in the hand after " + click + " on slot " + slot + " of its window");
                    }
                }
                player.closeContainer();
            }
        }
        helper.assertTrue(opened.size() >= 9, "the Filter, the Flux Coupler and the seven tools and pieces have windows: " + opened);
        helper.succeed();
    }

    private static boolean in(GearMenu menu, ItemStack stack) {
        return menu.slots.subList(0, menu.ownSlots()).stream().anyMatch(slot -> slot.getItem() == stack);
    }

    private static int count(Inventory bag, Item item) {
        return bag.items.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    /** The three buttons of the drill set how it digs, and a module's switch turns that module off and on. */
    @GameTest(template = EMPTY)
    public static void theButtonsInTheWindowDoWhatTheySay(GameTestHelper helper) {
        ServerPlayer player = holding(helper, drill(TuningDrillItem.Mode.SINGLE, full(LEAD)));
        GearMenu.open(player, player.getInventory().selected);
        for (TuningDrillItem.Mode mode : List.of(TuningDrillItem.Mode.VEIN, TuningDrillItem.Mode.FACE, TuningDrillItem.Mode.SINGLE)) {
            helper.assertTrue(player.containerMenu.clickMenuButton(player, GearMenu.BUTTON_MODE + mode.ordinal()), "the button for " + mode);
            helper.assertValueEqual(TuningDrillItem.mode(player.getMainHandItem()), mode, "what the drill is set to");
        }
        helper.assertTrue(!player.containerMenu.clickMenuButton(player, GearMenu.BUTTON_MODULE), "no switch in a drill without a module");
        helper.assertTrue(!player.containerMenu.clickMenuButton(player, GearMenu.BUTTON_CUT), "no button of a cutter's in a drill");
        ItemStack drill = fitted(player.getMainHandItem(), module(GearModule.MAGNET));
        for (boolean on : new boolean[] {false, true}) {
            helper.assertTrue(player.containerMenu.clickMenuButton(player, GearMenu.BUTTON_MODULE), "the switch of the drill's module");
            helper.assertValueEqual(GearModules.isOn(drill, GearModule.MAGNET), on, "the drill's Magnet is on");
            helper.assertValueEqual(TuningDrillItem.mode(drill), TuningDrillItem.Mode.SINGLE, "how the drill digs after a press on its module's switch");
            for (TuningDrillItem.Mode mode : List.of(TuningDrillItem.Mode.VEIN, TuningDrillItem.Mode.SINGLE)) {
                player.containerMenu.clickMenuButton(player, GearMenu.BUTTON_MODE + mode.ordinal());
                helper.assertValueEqual(GearModules.isOn(drill, GearModule.MAGNET), on, "the drill's Magnet is on after a press on " + mode);
            }
        }
        player.closeContainer();

        ItemStack helmet = fitted(ModItems.ARC_HELMET.toStack(), module(GearModule.BREATHER));
        player.setItemInHand(InteractionHand.MAIN_HAND, helmet);
        GearMenu.open(player, player.getInventory().selected);
        int breather = ModItems.ARC_HELMET.get().modules().indexOf(GearModule.BREATHER);
        int sight = ModItems.ARC_HELMET.get().modules().indexOf(GearModule.SIGHT);
        for (boolean on : new boolean[] {false, true}) {
            helper.assertTrue(player.containerMenu.clickMenuButton(player, GearMenu.BUTTON_MODULE + breather), "the breather's switch");
            helper.assertValueEqual(GearModules.isOn(helmet, GearModule.BREATHER), on, "the breather is on");
        }
        helper.assertTrue(!player.containerMenu.clickMenuButton(player, GearMenu.BUTTON_MODULE + sight), "no switch where no module is");
        helper.succeed();
    }

    /** An open window looks at the tool and never writes it back by itself: what the tool paid meanwhile stays paid. */
    @GameTest(template = EMPTY)
    public static void anOpenWindowLeavesTheToolAlone(GameTestHelper helper) {
        ServerPlayer player = holding(helper, fitted(ModItems.TUNING_DRILL.toStack(), full(LEAD)));
        GearMenu.open(player, player.getInventory().selected);
        ItemStack drill = player.getMainHandItem();
        ItemContainerContents there = drill.get(ModDataComponents.SLOTS.get());
        for (int tick = 0; tick < 3; tick++) {
            player.containerMenu.broadcastChanges();
        }
        helper.assertTrue(drill.get(ModDataComponents.SLOTS.get()) == there, "three ticks of an open window change nothing on the tool");
        long before = GearPower.energy(drill);
        GearPower.pay(player, drill, 5_000);
        ItemContainerContents paid = drill.get(ModDataComponents.SLOTS.get());
        player.containerMenu.broadcastChanges();
        helper.assertTrue(drill.get(ModDataComponents.SLOTS.get()) == paid, "nor does the tick after the tool paid for something");
        helper.assertValueEqual(FluxCrystalItem.energyOf(player.containerMenu.slots.getFirst().getItem()), before - 5_000, "the charge the window shows");
        GearPower.pay(player, drill, 5_000);
        player.containerMenu.clicked(0, 0, ClickType.PICKUP, player);
        helper.assertValueEqual(FluxCrystalItem.energyOf(player.containerMenu.getCarried()), before - 10_000,
                "the charge of a crystal taken out in the tick the tool paid in");
        player.containerMenu.clicked(0, 0, ClickType.PICKUP, player);
        GearPower.pay(player, drill, 5_000);
        player.closeContainer();
        helper.assertValueEqual(GearPower.energy(drill), before - 15_000, "the charge after the window closed");
        helper.succeed();
    }

    /** Two mangroves on one thicket: each falls with the roots that are nearer to it, and none are left after the second. */
    @GameTest(template = FIELD, timeoutTicks = 100)
    public static void twoTreesOnOneThicketTakeTheRootsNearerToThem(GameTestHelper helper) {
        BlockPos west = new BlockPos(8, 4, 8);
        BlockPos east = west.east(5);
        for (BlockPos foot : List.of(west, east)) {
            HarvesterTests.smallTree(helper, foot, Blocks.MANGROVE_LOG, Blocks.MANGROVE_LEAVES);
        }
        BlockPos.betweenClosed(west.below(), east.below()).forEach(pos -> helper.setBlock(pos, Blocks.MANGROVE_ROOTS));
        ServerPlayer player = holding(helper, fitted(ModItems.ARC_CUTTER.toStack(), full(NICKEL)));
        long before = charge(player);
        cut(helper, player, west);
        helper.assertValueEqual(IntStream.rangeClosed(8, 13).filter(x -> helper.getBlockState(new BlockPos(x, 3, 8)).is(Blocks.MANGROVE_ROOTS)).boxed().toList(),
                List.of(11, 12, 13), "where the roots of the other tree stand once the first is felled");
        helper.assertBlockPresent(Blocks.MANGROVE_LOG, east);
        helper.assertValueEqual(before - charge(player), 6 * aBlock(NICKEL), "FE for three logs and three roots");
        cut(helper, player, east);
        helper.assertValueEqual(roots(helper), 0, "roots that stand after both");
        helper.succeed();
    }

    /** Roots in the ground stay, or the ground would have holes: the game counts muddy ones as earth, and others have earth around them. Water a root stood in stays too. */
    @GameTest(template = FIELD, timeoutTicks = 100)
    public static void rootsInTheGroundStay(GameTestHelper helper) {
        BlockPos foot = new BlockPos(8, 5, 8);
        HarvesterTests.smallTree(helper, foot, Blocks.MANGROVE_LOG, Blocks.MANGROVE_LEAVES);
        BlockPos open = foot.below();
        BlockPos muddy = open.east();
        BlockPos buried = open.below();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            helper.setBlock(buried.relative(side), Blocks.DIRT);
        }
        helper.setBlock(buried, Blocks.MANGROVE_ROOTS);
        helper.setBlock(muddy, Blocks.MUDDY_MANGROVE_ROOTS);
        helper.setBlock(open, Blocks.MANGROVE_ROOTS.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true));
        cut(helper, holding(helper, fitted(ModItems.ARC_CUTTER.toStack(), full(NICKEL))), foot);
        helper.assertValueEqual(standing(helper, true).size(), 0, "logs that still stand");
        helper.assertBlockPresent(Blocks.WATER, open);
        helper.assertBlockPresent(Blocks.MUDDY_MANGROVE_ROOTS, muddy);
        helper.assertBlockPresent(Blocks.MANGROVE_ROOTS, buried);
        helper.succeed();
    }

    private static final BlockPos CORNER = new BlockPos(3, 2, 3);

    /** A trunk eight logs wide on a floor of roots, with leaves over its last eight courses. The foot of it. */
    private static BlockPos wideTree(GameTestHelper helper, int logs) {
        int rooted = logs / 256;
        int high = logs / 64;
        BlockPos foot = new BlockPos(7, 2 + rooted, 7);
        BlockState leaf = Blocks.MANGROVE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, false);
        BlockPos.betweenClosed(CORNER, CORNER.offset(15, rooted - 1, 15)).forEach(pos -> helper.setBlock(pos, Blocks.MANGROVE_ROOTS));
        BlockPos.betweenClosed(foot, foot.offset(7, high - 1, 7)).forEach(pos -> helper.setBlock(pos, Blocks.MANGROVE_LOG));
        for (BlockPos pos : BlockPos.betweenClosed(foot.offset(-2, high - 8, -2), foot.offset(9, high, 9))) {
            if (helper.getBlockState(pos).isAir()) {
                helper.setBlock(pos, leaf.setValue(LeavesBlock.DISTANCE, 1));
            }
        }
        return foot;
    }

    /**
     * A tree at the limit of the config, on as many roots: no tick takes more of it than the config says, and what falls lies
     * there in whole stacks. The figures are the slowest tick from the cut to a second after the last leaf, with all of it on the ground.
     */
    @GameTest(template = FIELD, timeoutTicks = 800, skyAccess = true, batch = "largest_tree")
    public static void aTreeAtTheLimitFallsOverManyTicks(GameTestHelper helper) {
        int most = ServerConfig.valueOr(ServerConfig.GEAR_CUTTER_MOST_LOGS, 1024);
        int each = GearStats.cutterBlocksPerTick();
        helper.assertTrue(most % 256 == 0 && most > 2 * each, "the rig: " + most + " logs are whole layers and many ticks of " + each);
        List<Double> slowest = new ArrayList<>();
        List<Double> ticks = new ArrayList<>();
        List<Integer> broken = new ArrayList<>();
        ServerPlayer[] player = new ServerPlayer[1];
        long[] began = new long[1];
        int[] now = new int[1];
        int[] leaves = new int[1];
        long[] before = new long[1];
        Consumer<BlockEvent.BreakEvent> breaks = event -> now[0] += event.getPlayer() == player[0] ? 1 : 0;
        Consumer<ServerTickEvent.Pre> starts = tick -> began[0] = System.nanoTime();
        Consumer<ServerTickEvent.Post> ends = tick -> {
            broken.add(now[0]);
            now[0] = 0;
            if (began[0] != 0) {
                ticks.add((System.nanoTime() - began[0]) / 1.0E6);
            }
        };
        int wait = Math.ceilDiv(4 * most, each) + 20;
        var sequence = helper.startSequence();
        for (int round = 0; round < 4; round++) {
            BlockPos[] foot = new BlockPos[1];
            sequence.thenExecute(() -> foot[0] = wideTree(helper, most))
                    .thenIdle(10)
                    .thenExecute(() -> {
                        helper.assertValueEqual(standing(helper, true).size(), most, "the rig: logs that stand");
                        helper.assertValueEqual(roots(helper), most, "the rig: roots that stand");
                        leaves[0] = standing(helper, false).size();
                        player[0] = holding(helper, fitted(ModItems.ARC_CUTTER.toStack(), full(LITHIUM)));
                        before[0] = charge(player[0]);
                        broken.clear();
                        ticks.clear();
                        began[0] = 0;
                        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, breaks);
                        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Pre.class, starts);
                        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, ServerTickEvent.Post.class, ends);
                        long start = System.nanoTime();
                        breakBlock(helper, player[0], foot[0]);
                        ticks.add((System.nanoTime() - start) / 1.0E6);
                    })
                    .thenIdle(wait)
                    .thenExecute(() -> {
                        NeoForge.EVENT_BUS.unregister(breaks);
                        NeoForge.EVENT_BUS.unregister(starts);
                        NeoForge.EVENT_BUS.unregister(ends);
                        // The log that was hit is the game's own.
                        helper.assertTrue(Collections.max(broken) <= each + 1, "blocks of the tree gone in each tick: " + broken);
                        int took = broken.size() - broken.reversed().stream().takeWhile(none -> none == 0).toList().size();
                        helper.assertTrue(took <= Math.ceilDiv(2 * most + leaves[0], each) + 1, "ticks it took to fall: " + took);
                        helper.assertValueEqual(standing(helper, true).size(), 0, "logs left standing");
                        helper.assertValueEqual(roots(helper), 0, "roots left standing");
                        helper.assertValueEqual(standing(helper, false).size(), 0, "leaves left hanging");
                        helper.assertValueEqual(before[0] - charge(player[0]), 2 * most * aBlock(LITHIUM), "FE for the tree");
                        helper.assertValueEqual(lying(helper, Items.MANGROVE_LOG), most, "logs on the ground");
                        helper.assertValueEqual(lying(helper, Items.MANGROVE_ROOTS), most, "roots on the ground");
                        int stacks = GearRigs.drops(helper).size();
                        helper.assertTrue(stacks <= 2 * most / 64 + 4 * took, "stacks on the ground: " + stacks);
                        slowest.add(Collections.max(ticks));
                        sweep(helper);
                    })
                    .thenIdle(2);
        }
        sequence.thenExecute(() -> ActualGenerators.LOGGER.info(
                "[perf] an Arc Cutter through a tree of {} logs on {} roots with {} leaves, {} blocks a tick: {} ms in the slowest tick",
                most, most, leaves[0], each, inMs(slowest))).thenSucceed();
    }

    /** What goes over several ticks can be stopped: another tool in the hand and the rest stands, on its foot, and the next cut takes it. */
    @GameTest(template = FIELD, timeoutTicks = 200, skyAccess = true, batch = "cutter_put_away")
    public static void aCutterPutAwayLeavesTheRestOfTheTree(GameTestHelper helper) {
        putAway(helper, 3);
    }

    /** The same once every log that had a leaf is gone: a bare trunk is no tree to look at, and the next cut still takes all of it. */
    @GameTest(template = FIELD, timeoutTicks = 200, skyAccess = true, batch = "cutter_put_away_late")
    public static void aBareTrunkIsFelledOnWith(GameTestHelper helper) {
        putAway(helper, 5);
    }

    /** Another mod's machine holds the cutter for one call only: all of the tree falls in it, and lies there when the call is over. */
    @GameTest(template = FIELD, timeoutTicks = 100, skyAccess = true, batch = "cutter_of_a_machine")
    public static void aMachineWithACutterTakesTheTreeInOneGo(GameTestHelper helper) {
        int logs = 2 * GearStats.cutterBlocksPerTick() / 64 * 64;
        BlockPos[] foot = new BlockPos[1];
        helper.startSequence()
                .thenExecute(() -> foot[0] = wideTree(helper, Math.max(logs, 256)))
                .thenIdle(5)
                .thenExecute(() -> {
                    int stood = standing(helper, true).size();
                    helper.assertTrue(stood > GearStats.cutterBlocksPerTick(), "the rig: more than one tick of a player's, " + stood);
                    FakePlayer machine = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "[breaker]"));
                    machine.setPos(helper.absolutePos(foot[0].north(3)).getCenter());
                    machine.setItemInHand(InteractionHand.MAIN_HAND, fitted(ModItems.ARC_CUTTER.toStack(), full(LITHIUM)));
                    breakBlock(helper, machine, foot[0]);
                    machine.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    helper.assertValueEqual(standing(helper, true).size(), 0, "logs that stand when the machine is done");
                    helper.assertValueEqual(lying(helper, Items.MANGROVE_LOG), stood, "logs on the ground when the machine is done");
                    helper.assertTrue(!FallingTrees.isAnyFalling(), "nothing falls after it");
                    sweep(helper);
                })
                .thenSucceed();
    }

    /** Whoever cut it dies, leaves the game or goes to another dimension: the rest stands, and somebody else's cut takes it. */
    @GameTest(template = FIELD, timeoutTicks = 400, skyAccess = true, batch = "cutter_gone")
    public static void aTreeWhoseCutterIsGoneStands(GameTestHelper helper) {
        int logs = 512;
        Map<String, Consumer<ServerPlayer>> ways = new LinkedHashMap<>();
        ways.put("dead", player -> player.setHealth(0));
        ways.put("logged out", player -> player.setRemoved(Entity.RemovalReason.UNLOADED_WITH_PLAYER));
        ways.put("in the Nether", player -> player.setServerLevel(helper.getLevel().getServer().getLevel(Level.NETHER)));
        var sequence = helper.startSequence();
        ways.forEach((how, goes) -> {
            BlockPos[] foot = new BlockPos[1];
            List<BlockPos> rest = new ArrayList<>();
            sequence.thenExecute(() -> foot[0] = wideTree(helper, logs))
                    .thenIdle(5)
                    .thenExecute(() -> {
                        ServerPlayer player = holding(helper, fitted(ModItems.ARC_CUTTER.toStack(), full(LITHIUM)));
                        breakBlock(helper, player, foot[0]);
                        goes.accept(player);
                        rest.addAll(standing(helper, true));
                        helper.assertTrue(!rest.isEmpty() && rest.size() < logs, "the rig: it is half down, " + rest.size() + " logs stand");
                    })
                    .thenIdle(10)
                    .thenExecute(() -> {
                        helper.assertValueEqual(standing(helper, true).size(), rest.size(), "logs that stand with the player " + how);
                        helper.assertTrue(!FallingTrees.isAnyFalling(), "nothing falls with the player " + how);
                        breakBlock(helper, holding(helper, fitted(ModItems.ARC_CUTTER.toStack(), full(LITHIUM))), rest.getFirst());
                    })
                    .thenIdle(20)
                    .thenExecute(() -> {
                        helper.assertValueEqual(standing(helper, true).size() + roots(helper) + standing(helper, false).size(), 0,
                                "logs, roots and leaves after another player's cut, the first one " + how);
                        helper.assertValueEqual(lying(helper, Items.MANGROVE_LOG), logs, "logs on the ground, the first player " + how);
                        sweep(helper);
                    });
        });
        sequence.thenSucceed();
    }

    /**
     * The chunk beside the trunk goes while the tree falls, as one does behind a player who walks away: the branch in it stands, the
     * rest falls, and once the chunk is back a cut at one log of the branch takes all of it.
     */
    @GameTest(template = "platform", timeoutTicks = 400, batch = "cutter_at_the_edge")
    public static void aBranchWhoseChunkWentFallsWithTheNextCut(GameTestHelper helper) {
        HeldChunks chunk = new HeldChunks(helper, -72_000, -71_200);
        BlockPos foot = chunk.of(4, 120, 4);
        BlockPos branch = chunk.of(12, 120, 8);
        IntSupplier trunk = () -> (int) BlockPos.betweenClosedStream(foot, foot.offset(7, 3, 7)).filter(at -> helper.getBlockState(at).is(Blocks.OAK_LOG)).count();
        Supplier<List<Integer>> stand = () -> IntStream.range(0, 9).filter(east -> helper.getBlockState(branch.east(east)).is(Blocks.OAK_LOG)).mapToObj(east -> 12 + east).toList();
        chunk.hold(HeldChunks.TICKED);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && chunk.isNextThere(), "the rig: both chunks are there"))
                .thenExecute(() -> {
                    BlockPos.betweenClosed(foot.below(), foot.offset(7, -1, 7)).forEach(at -> helper.setBlock(at, Blocks.DIRT));
                    BlockPos.betweenClosed(foot, foot.offset(7, 3, 7)).forEach(at -> helper.setBlock(at, Blocks.OAK_LOG));
                    BlockPos.betweenClosed(branch, branch.east(8)).forEach(at -> helper.setBlock(at, Blocks.OAK_LOG));
                    BlockState leaf = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
                    BlockPos.betweenClosed(foot.above(4), foot.offset(7, 4, 7)).forEach(at -> helper.setBlock(at, leaf));
                    BlockPos.betweenClosed(branch.above(), branch.offset(8, 1, 0)).forEach(at -> helper.setBlock(at, leaf));
                    breakBlock(helper, holding(helper, fitted(ModItems.ARC_CUTTER.toStack(), full(LITHIUM))), foot);
                    helper.assertTrue(trunk.getAsInt() < 192 && stand.get().size() == 9, "the rig: the trunk falls and the branch stands after the first tick, "
                            + trunk.getAsInt() + " and " + stand.get().size() + " logs");
                    chunk.hold(HeldChunks.ALONE);
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertTrue(chunk.isThere() && !chunk.isNextThere(), "the rig: the chunk beside the trunk is gone");
                    helper.assertTrue(!FallingTrees.isAnyFalling(), "nothing falls any more");
                    chunk.hold(HeldChunks.TICKED);
                })
                .thenWaitUntil(() -> helper.assertTrue(chunk.isNextThere(), "the rig: it is back"))
                .thenExecute(() -> {
                    helper.assertValueEqual(trunk.getAsInt(), 0, "logs of the trunk that stand");
                    // The last column of the chunk that stayed has nothing beside it either.
                    helper.assertValueEqual(stand.get(), List.of(15, 16, 17, 18, 19, 20), "the columns the branch stands in");
                    breakBlock(helper, holding(helper, fitted(ModItems.ARC_CUTTER.toStack(), full(LITHIUM))), branch.east(6));
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    List<Integer> left = stand.get();
                    long leaves = BlockPos.betweenClosedStream(branch.above(), branch.offset(8, 1, 0)).filter(at -> !helper.getBlockState(at).isAir()).count();
                    chunk.letGo();
                    helper.assertValueEqual(left, List.of(), "the columns it stands in after another cut");
                    helper.assertValueEqual(leaves, 0L, "leaves that hang over it after another cut");
                })
                .thenSucceed();
    }

    /** The chunk of the block that was hit goes while the tree falls: what falls from then on lies at the feet of whoever cuts it, and is not gone with that chunk. */
    @GameTest(template = "platform", timeoutTicks = 400, batch = "cutter_over_the_edge")
    public static void whatFallsOnceTheHitIsGoneLiesAtThePlayersFeet(GameTestHelper helper) {
        HeldChunks chunk = new HeldChunks(helper, -72_000, -71_400);
        BlockPos foot = chunk.of(4, 120, 4);
        BlockPos branch = chunk.of(12, 120, 8);
        IntSupplier logs = () -> (int) BlockPos.betweenClosedStream(foot, foot.offset(7, 13, 7)).filter(at -> helper.getBlockState(at).is(Blocks.OAK_LOG)).count();
        ServerPlayer player = holding(helper, fitted(ModItems.ARC_CUTTER.toStack(), full(LITHIUM)));
        player.setPos(helper.absoluteVec(new Vec3(2.5, 1, 2.5)));
        int[] still = new int[1];
        chunk.hold(HeldChunks.TICKED);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && chunk.isNextThere(), "the rig: both chunks are there"))
                .thenExecute(() -> {
                    BlockPos.betweenClosed(foot.below(), foot.offset(7, -1, 7)).forEach(at -> helper.setBlock(at, Blocks.DIRT));
                    BlockPos.betweenClosed(foot, foot.offset(7, 13, 7)).forEach(at -> helper.setBlock(at, Blocks.OAK_LOG));
                    BlockPos.betweenClosed(branch, branch.east(8)).forEach(at -> helper.setBlock(at, Blocks.OAK_LOG));
                    BlockState leaf = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
                    BlockPos.betweenClosed(foot.above(14), foot.offset(7, 14, 7)).forEach(at -> helper.setBlock(at, leaf));
                    BlockPos.betweenClosed(branch.above(), branch.offset(8, 1, 0)).forEach(at -> helper.setBlock(at, leaf));
                    breakBlock(helper, player, branch.east(6));
                    chunk.hold(HeldChunks.ALONE);
                })
                // Somebody asked for that chunk a moment ago: it stays for a tick or two more.
                .thenWaitUntil(() -> helper.assertTrue(!chunk.isNextThere(), "the rig: the chunk of the hit goes"))
                .thenExecute(() -> {
                    still[0] = logs.getAsInt();
                    helper.assertTrue(still[0] > 0 && FallingTrees.isAnyFalling(), "the rig: the tree still falls once that chunk is gone, and " + still[0] + " logs stand");
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    boolean gone = chunk.isThere() && !chunk.isNextThere();
                    int left = logs.getAsInt();
                    chunk.letGo();
                    helper.assertTrue(gone && !FallingTrees.isAnyFalling(), "the rig: the chunk of the hit is gone and nothing falls any more");
                    helper.assertValueEqual(left, 0, "logs of the trunk that stand");
                    int lying = helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(4), lies -> lies.getItem().is(Items.OAK_LOG))
                            .stream().mapToInt(lies -> lies.getItem().getCount()).sum();
                    helper.assertTrue(lying >= still[0], "of " + still[0] + " logs that fell after the chunk of the hit went, " + lying + " lie at the player's feet");
                })
                .thenSucceed();
    }

    private static void putAway(GameTestHelper helper, int ticks) {
        int logs = 1024;
        BlockPos[] foot = new BlockPos[1];
        ServerPlayer[] player = new ServerPlayer[1];
        ItemStack cutter = fitted(ModItems.ARC_CUTTER.toStack(), full(LITHIUM));
        List<BlockPos> rest = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> foot[0] = wideTree(helper, logs))
                .thenIdle(5)
                .thenExecute(() -> {
                    player[0] = holding(helper, cutter);
                    breakBlock(helper, player[0], foot[0]);
                })
                .thenIdle(ticks)
                .thenExecute(() -> {
                    player[0].setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
                    rest.addAll(standing(helper, true));
                    helper.assertTrue(rest.size() > logs / 4 && rest.size() < logs, "the rig: it is half down, " + rest.size() + " logs stand");
                    int top = rest.stream().mapToInt(BlockPos::getY).max().orElseThrow();
                    helper.assertTrue(top < foot[0].getY() + logs / 64 - 1, "it goes from the top down, but there are logs at " + top);
                    // The leaves hang round the upper eight courses.
                    helper.assertValueEqual(top < foot[0].getY() + logs / 64 - 8, ticks > 4, "the rig: the trunk is bare, its top at " + top);
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertValueEqual(standing(helper, true), rest, "logs that stand a second after the cutter was put away");
                    helper.assertTrue(!FallingTrees.isAnyFalling(), "nothing falls any more");
                    helper.assertValueEqual(lying(helper, Items.MANGROVE_LOG), logs - rest.size(), "logs on the ground");
                    // Set to one log it takes one of these as well, and the rest is still a half felled tree afterwards.
                    player[0].setItemInHand(InteractionHand.MAIN_HAND, cutter);
                    ArcCutterItem.setCut(cutter, ArcCutterItem.Cut.ONE_LOG);
                    breakBlock(helper, player[0], rest.removeLast());
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertValueEqual(standing(helper, true).size(), rest.size(), "logs of a half felled tree that stand after a cut set to one log");
                    ArcCutterItem.setCut(cutter, ArcCutterItem.Cut.WHOLE_TREE);
                    breakBlock(helper, player[0], rest.getFirst());
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    helper.assertValueEqual(standing(helper, true).size(), 0, "logs that stand after another cut");
                    helper.assertValueEqual(roots(helper) + standing(helper, false).size(), 0, "roots and leaves that stand after it");
                    helper.assertValueEqual(lying(helper, Items.MANGROVE_LOG), logs, "logs on the ground after it");
                    sweep(helper);
                })
                .thenSucceed();
    }

    /** One small tree is gone in the tick it is cut in, and two in one tick share what one tick may take. */
    @GameTest(template = FIELD, timeoutTicks = 100, skyAccess = true, batch = "two_trees")
    public static void treesCutInOneTickShareIt(GameTestHelper helper) {
        int each = GearStats.cutterBlocksPerTick();
        int high = 6;
        List<BlockPos> feet = List.of(new BlockPos(3, 2, 3), new BlockPos(13, 2, 13));
        int[] left = new int[1];
        helper.startSequence()
                .thenExecute(() -> {
                    for (BlockPos foot : feet) {
                        BlockPos.betweenClosed(foot.below(), foot.offset(3, -1, 3)).forEach(pos -> helper.setBlock(pos, Blocks.DIRT));
                        BlockPos.betweenClosed(foot, foot.offset(3, high - 1, 3)).forEach(pos -> helper.setBlock(pos, Blocks.OAK_LOG));
                        BlockPos.betweenClosed(foot.above(high), foot.offset(3, high, 3)).forEach(pos ->
                                helper.setBlock(pos, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1)));
                    }
                    left[0] = standing(helper, true).size() + standing(helper, false).size();
                    helper.assertTrue(left[0] / 2 <= each && left[0] > each + 2, "the rig: one of the trees fits into a tick and both do not, " + left[0]);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    ServerPlayer player = holding(helper, fitted(ModItems.ARC_CUTTER.toStack(), full(LITHIUM)));
                    breakBlock(helper, player, feet.getFirst());
                    helper.assertValueEqual(standing(helper, true).stream().filter(pos -> pos.getX() < 10).toList(), List.of(), "logs of the first tree, right away");
                    breakBlock(helper, player, feet.getLast());
                    int stand = standing(helper, true).size() + standing(helper, false).size();
                    helper.assertTrue(left[0] - stand <= each + 2, "blocks gone in one tick: " + (left[0] - stand));
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertValueEqual(standing(helper, true).size() + standing(helper, false).size(), 0, "blocks of both trees two ticks later");
                    helper.assertValueEqual(lying(helper, Items.OAK_LOG), 2 * 16 * high, "logs on the ground");
                    sweep(helper);
                })
                .thenSucceed();
    }

    /**
     * A window is closed with another of its kind on the cursor, which goes where the first one lay before it was moved to the
     * other hand. What the window held was written onto that one too, and all that lay in it was there twice.
     */
    @GameTest(template = ARENA)
    public static void aWindowThatClosesWritesOnNoOtherItem(GameTestHelper helper) {
        Set<String> filled = new HashSet<>();
        for (var entry : ModItems.ITEMS.getEntries()) {
            String name = entry.getId().getPath();
            for (boolean crouching : new boolean[] {false, true}) {
                ItemStack host = new ItemStack(entry.get());
                ServerPlayer player = holding(helper, host);
                stand(helper, player, new Vec3(1.5, 30, 1.5), new BlockPos(1, 60, 1));
                useInTheAir(helper, player, crouching);
                if (player.containerMenu == player.inventoryMenu) {
                    continue;
                }
                for (Slot slot : List.copyOf(player.containerMenu.slots)) {
                    if (slot.container instanceof Inventory) {
                        continue;
                    }
                    ModItems.ITEMS.getEntries().stream().map(part -> new ItemStack(part.get())).filter(slot::mayPlace).findFirst().ifPresent(part -> {
                        player.containerMenu.setCarried(part);
                        player.containerMenu.clicked(slot.index, 0, ClickType.PICKUP, player);
                        player.containerMenu.setCarried(ItemStack.EMPTY);
                    });
                }
                ItemStack before = host.copy();
                if (!ItemStack.isSameItemSameComponents(host, new ItemStack(entry.get()))) {
                    filled.add(name);
                    player.setItemInHand(InteractionHand.OFF_HAND, host);
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    player.containerMenu.setCarried(new ItemStack(entry.get()));
                    player.closeContainer();
                    ItemStack given = player.getMainHandItem();
                    helper.assertTrue(given.is(entry.get()), "the rig: the " + name + " off the cursor goes into the empty hand, there is " + given);
                    helper.assertTrue(ItemStack.isSameItemSameComponents(given, new ItemStack(entry.get())),
                            "a new " + name + " off the cursor has what lies in the other one: " + given.getComponentsPatch());
                    helper.assertTrue(ItemStack.isSameItemSameComponents(host, before), "the " + name + " whose window closed is another: " + host.getComponentsPatch());
                }
                player.closeContainer();
            }
        }
        helper.assertTrue(filled.size() >= 8, "the rig: something lies in only " + filled);
        helper.succeed();
    }
}
