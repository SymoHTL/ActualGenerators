package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.gear.DrillReach;
import dev.symo.actualgenerators.item.gear.FallingTrees;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.item.gear.GearModules;
import dev.symo.actualgenerators.item.gear.GearPower;
import dev.symo.actualgenerators.item.gear.GearStats;
import dev.symo.actualgenerators.item.gear.TuningDrillItem;
import dev.symo.actualgenerators.menu.GearMenu;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static dev.symo.actualgenerators.gametest.GearRigs.DARMSTADTIUM;
import static dev.symo.actualgenerators.gametest.GearRigs.LEAD;
import static dev.symo.actualgenerators.gametest.GearRigs.NICKEL;
import static dev.symo.actualgenerators.gametest.GearRigs.SILVER;
import static dev.symo.actualgenerators.gametest.GearRigs.breakBlock;
import static dev.symo.actualgenerators.gametest.GearRigs.crystal;
import static dev.symo.actualgenerators.gametest.GearRigs.enchantment;
import static dev.symo.actualgenerators.gametest.GearRigs.fitted;
import static dev.symo.actualgenerators.gametest.GearRigs.full;
import static dev.symo.actualgenerators.gametest.GearRigs.lying;
import static dev.symo.actualgenerators.gametest.GearRigs.module;
import static dev.symo.actualgenerators.gametest.GearRigs.stand;
import static dev.symo.actualgenerators.gametest.GearRigs.sweep;
import static dev.symo.actualgenerators.gametest.GearTests.aBlock;
import static dev.symo.actualgenerators.gametest.GearTests.atTheWall;
import static dev.symo.actualgenerators.gametest.GearTests.charge;
import static dev.symo.actualgenerators.gametest.GearTests.clear;
import static dev.symo.actualgenerators.gametest.GearTests.cut;
import static dev.symo.actualgenerators.gametest.GearTests.drill;
import static dev.symo.actualgenerators.gametest.GearTests.experience;
import static dev.symo.actualgenerators.gametest.GearTests.gone;
import static dev.symo.actualgenerators.gametest.GearTests.holding;
import static dev.symo.actualgenerators.gametest.GearTests.lieAt;
import static dev.symo.actualgenerators.gametest.GearTests.lost;
import static dev.symo.actualgenerators.gametest.GearTests.lowestLog;
import static dev.symo.actualgenerators.gametest.GearTests.shoot;
import static dev.symo.actualgenerators.gametest.GearTests.target;

/**
 * The modules of the Tuning Drill, the Arc Cutter and the Arc Caster, each tool with its own: what
 * each does and what it costs, that a slot opens with the crystal, and what a player is told where
 * one finds no place.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class GearModuleTests {
    private static final String ARENA = "arena";
    private static final String FIELD = "field";
    private static final String RING = "ring";

    private GearModuleTests() {
    }

    /** So many millionths of what the crystal holds. */
    private static long share(int grade, int millionths) {
        return ModItems.fluxCrystals().get(grade).get().capacity() / 1_000_000 * millionths;
    }

    private static ItemStack cutter(int grade, GearModule... modules) {
        return with(fitted(ModItems.ARC_CUTTER.toStack(), full(grade)), modules);
    }

    private static ItemStack caster(int grade, GearModule... modules) {
        return with(fitted(ModItems.ARC_CASTER.toStack(), full(grade)), modules);
    }

    private static ItemStack with(ItemStack tool, GearModule... modules) {
        return fitted(tool, Stream.of(modules).map(GearRigs::module).toArray(ItemStack[]::new));
    }

    // ---- what each does

    /** Half as fast again for half as much again, and a caster is ready after twelve ticks instead of twenty. */
    @GameTest(template = RING, timeoutTicks = 100)
    public static void theBoosterIsFasterAndCostsMore(GameTestHelper helper) {
        ItemStack plain = drill(TuningDrillItem.Mode.SINGLE, full(NICKEL));
        ItemStack boosted = with(drill(TuningDrillItem.Mode.SINGLE, full(NICKEL)), GearModule.BOOSTER);
        helper.assertValueEqual(boosted.getDestroySpeed(Blocks.STONE.defaultBlockState()) / plain.getDestroySpeed(Blocks.STONE.defaultBlockState()), 1.5F,
                "how much faster a drill with a Booster digs stone");
        helper.assertValueEqual(cutter(NICKEL, GearModule.BOOSTER).getDestroySpeed(Blocks.OAK_LOG.defaultBlockState())
                / cutter(NICKEL).getDestroySpeed(Blocks.OAK_LOG.defaultBlockState()), 1.5F, "how much faster a cutter with a Booster cuts a log");
        ServerPlayer player = atTheWall(helper, boosted);
        long before = charge(player);
        breakBlock(helper, player, GearTests.WALL);
        helper.assertValueEqual(before - charge(player), aBlock(NICKEL) * 3 / 2, "FE for a block with a Booster");
        sweep(helper);

        Mob mob = target(helper, EntityType.ZOMBIE, new BlockPos(12, 2, 10));
        for (boolean fast : new boolean[] {false, true}) {
            ItemStack caster = fast ? caster(NICKEL, GearModule.BOOSTER) : caster(NICKEL);
            ServerPlayer shooter = shoot(helper, caster, new Vec3(2.5, 2, 10.5), mob);
            helper.assertValueEqual(share(NICKEL, 1_000_000) - charge(shooter), share(NICKEL, fast ? 1_500 : 1_000), "FE for a shot, with a Booster " + fast);
            int ticks = 0;
            while (shooter.getCooldowns().isOnCooldown(ModItems.ARC_CASTER.get()) && ticks < 100) {
                shooter.getCooldowns().tick();
                ticks++;
            }
            helper.assertValueEqual(ticks, fast ? 12 : 20, "ticks from one shot to the next, with a Booster " + fast);
        }
        helper.succeed();
    }

    /** What a swing and a shot bring goes into the bag, for one price; what the bag has no room for lies at the block. */
    @GameTest(template = RING, timeoutTicks = 100)
    public static void theMagnetBringsWhatDropsToThePlayer(GameTestHelper helper) {
        BlockPos hit = new BlockPos(4, 3, 4);
        ItemStack drill = with(drill(TuningDrillItem.Mode.VEIN, full(NICKEL)), GearModule.MAGNET);
        for (boolean room : new boolean[] {true, false}) {
            for (int along = 0; along < 5; along++) {
                helper.setBlock(hit.east(along), Blocks.LAPIS_ORE);
            }
            ServerPlayer player = holding(helper, drill);
            if (!room) {
                for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
                    if (slot != player.getInventory().selected) {
                        player.getInventory().setItem(slot, new ItemStack(Items.STICK, 64));
                    }
                }
            }
            stand(helper, player, new Vec3(4.5, 2, 8.5), hit);
            long before = charge(player);
            breakBlock(helper, player, hit);
            int inTheBag = player.getInventory().countItem(Items.LAPIS_LAZULI);
            helper.assertTrue(room ? inTheBag >= 5 * 4 && lying(helper, null) == 0 : inTheBag == 0 && lying(helper, Items.LAPIS_LAZULI) >= 5 * 4,
                    "lapis of five ores with a Magnet and " + (room ? "an empty" : "a full") + " bag: " + inTheBag + " in it and " + lying(helper, null) + " on the ground");
            lieAt(helper, hit, "five ores a full bag has no room for");
            helper.assertTrue(!experience(helper).isEmpty() && experience(helper).stream().allMatch(orb -> orb.position().distanceTo(player.position()) < 1),
                    "the experience of five ores comes to the player: " + experience(helper).stream().map(orb -> helper.relativeVec(orb.position())).toList());
            helper.assertValueEqual(before - charge(player), 5 * aBlock(NICKEL) + share(NICKEL, 50), "FE for five blocks and one pull");
            experience(helper).forEach(orb -> orb.discard());
            sweep(helper);
        }

        // One block alone comes along too, and switched off it does not.
        for (boolean on : new boolean[] {true, false}) {
            helper.setBlock(hit, Blocks.STONE);
            ServerPlayer player = holding(helper, with(drill(TuningDrillItem.Mode.SINGLE, full(NICKEL)), GearModule.MAGNET));
            if (!on) {
                GearModules.flip(player.getMainHandItem(), GearModule.MAGNET);
            }
            stand(helper, player, new Vec3(4.5, 2, 8.5), hit);
            breakBlock(helper, player, hit);
            helper.assertValueEqual(player.getInventory().countItem(Items.COBBLESTONE), on ? 1 : 0, "cobblestone in the bag of one stone, the Magnet on " + on);
            sweep(helper);
        }

        Mob mob = target(helper, EntityType.ZOMBIE, new BlockPos(14, 2, 14));
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        mob.setDropChance(EquipmentSlot.MAINHAND, 2);
        mob.setHealth(1);
        ServerPlayer shooter = shoot(helper, caster(NICKEL, GearModule.MAGNET), new Vec3(6.5, 2, 14.5), mob);
        helper.assertValueEqual(shooter.getInventory().countItem(Items.IRON_SWORD), 1, "swords in the bag of whom shot the one who carried it");
        helper.assertValueEqual(share(NICKEL, 1_000_000) - charge(shooter), share(NICKEL, 1_000 + 50), "FE for a shot and one pull");
        experience(helper).forEach(orb -> orb.discard());
        sweep(helper);
        helper.succeed();
    }

    /** A pile larger than a stack comes a stack at a time: with room for one of them, the rest lies where the monster fell. */
    @GameTest(template = RING, timeoutTicks = 100, batch = "a_pile_for_a_magnet")
    public static void ofAPileTheMagnetLeavesWhatHasNoRoom(GameTestHelper helper) {
        // One that drops nothing of its own, which would lie in the free slot first.
        Mob mob = target(helper, EntityType.VEX, new BlockPos(14, 2, 14));
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.COBBLESTONE, 130));
        mob.setDropChance(EquipmentSlot.MAINHAND, 2);
        mob.setHealth(1);
        ServerPlayer shooter = holding(helper, caster(NICKEL, GearModule.MAGNET));
        for (int slot = 0; slot < shooter.getInventory().items.size() - 1; slot++) {
            if (slot != shooter.getInventory().selected) {
                shooter.getInventory().setItem(slot, new ItemStack(Items.STICK, 64));
            }
        }
        stand(helper, shooter, new Vec3(6.5, 2, 14.5), mob.blockPosition().subtract(helper.absolutePos(BlockPos.ZERO)));
        GearRigs.useInTheAir(helper, shooter, false);
        helper.assertTrue(!mob.isAlive(), "the rig: the shot kills");
        helper.assertValueEqual(shooter.getInventory().countItem(Items.COBBLESTONE), 64, "cobblestone in the one free slot of the bag");
        helper.assertValueEqual(lying(helper, Items.COBBLESTONE), 66, "cobblestone that lies there, of 130 the monster had");
        experience(helper).forEach(orb -> orb.discard());
        sweep(helper);
        helper.succeed();
    }

    /** A swing, a whole tree or a blow is one pull, however many pieces and ticks it comes in; one that brings nothing is none. */
    @GameTest(template = FIELD, timeoutTicks = 200, skyAccess = true, batch = "one_pull")
    public static void aPullIsPaidOnceAndOnlyForWhatComes(GameTestHelper helper) {
        BlockPos hit = new BlockPos(4, 3, 4);
        helper.setBlock(hit, Blocks.STONE);
        ServerPlayer laden = holding(helper, with(drill(TuningDrillItem.Mode.SINGLE, full(NICKEL)), GearModule.MAGNET));
        for (int slot = 0; slot < laden.getInventory().items.size(); slot++) {
            if (slot != laden.getInventory().selected) {
                laden.getInventory().setItem(slot, new ItemStack(Items.STICK, 64));
            }
        }
        stand(helper, laden, new Vec3(4.5, 2, 8.5), hit);
        breakBlock(helper, laden, hit);
        helper.assertValueEqual(lying(helper, Items.COBBLESTONE), 1, "the rig: cobblestone a full bag has no room for");
        helper.assertValueEqual(share(NICKEL, 1_000_000) - charge(laden), aBlock(NICKEL), "FE for a stone a full bag has no room for");
        sweep(helper);

        GearTests.grow(helper, GearTests.TREES.getLast(), 1);
        int logs = GearTests.standing(helper, true).size();
        helper.assertTrue(logs + GearTests.standing(helper, false).size() > 2 * GearStats.cutterBlocksPerTick(), "the rig: a tree of several ticks");
        ServerPlayer player = holding(helper, cutter(NICKEL, GearModule.MAGNET));
        cut(helper, player, lowestLog(helper));
        helper.assertValueEqual(player.getInventory().countItem(Items.JUNGLE_LOG), logs, "logs of the tree in the bag");
        helper.assertValueEqual(share(NICKEL, 1_000_000) - charge(player), logs * aBlock(NICKEL) + share(NICKEL, 50), "FE for " + logs + " logs and one pull");
        clear(helper);
        sweep(helper);

        List<Mob> row = new ArrayList<>();
        for (int place = 0; place < 3; place++) {
            Mob mob = target(helper, EntityType.ZOMBIE, new BlockPos(8 + 3 * place, 2, 10));
            mob.setHealth(1);
            row.add(mob);
        }
        ServerPlayer fighter = shoot(helper, caster(SILVER, GearModule.MAGNET), new Vec3(2.5, 2, 10.5), row.getFirst());
        helper.assertTrue(row.stream().noneMatch(Mob::isAlive), "the rig: a shot and its jumps kill three");
        helper.assertValueEqual(share(SILVER, 1_000_000) - charge(fighter), share(SILVER, 1_000) + share(SILVER, 50), "FE for a shot that killed three, and one pull");
        experience(helper).forEach(orb -> orb.discard());
        sweep(helper);
        helper.succeed();
    }

    /** All of the experience comes, more than one orb can hold too; and where the game gives none for a block, no tool does. */
    @GameTest(template = RING, timeoutTicks = 100, batch = "experience_of_a_swing")
    public static void theExperienceOfASwingIsWhatTheGameGives(GameTestHelper helper) {
        int much = 40_000;
        BlockPos hit = new BlockPos(4, 3, 4);
        ServerLevel level = helper.getLevel();
        Consumer<BlockDropsEvent> ore = event -> event.setDroppedExperience(event.getLevel() == level ? much : event.getDroppedExperience());
        Consumer<LivingExperienceDropEvent> monster = event -> event.setDroppedExperience(much);
        GameRules.BooleanValue drops = level.getGameRules().getRule(GameRules.RULE_DOBLOCKDROPS);
        boolean was = drops.get();
        for (boolean magnet : new boolean[] {false, true}) {
            ItemStack drill = drill(TuningDrillItem.Mode.VEIN, full(NICKEL));
            ServerPlayer player = holding(helper, magnet ? with(drill, GearModule.MAGNET) : drill);
            stand(helper, player, new Vec3(4.5, 2, 8.5), hit);
            List<Integer> got = new ArrayList<>();
            for (boolean given : new boolean[] {true, false}) {
                helper.setBlock(hit, Blocks.LAPIS_ORE);
                helper.setBlock(hit.east(), Blocks.LAPIS_ORE);
                NeoForge.EVENT_BUS.addListener(BlockDropsEvent.class, ore);
                try {
                    drops.set(given, level.getServer());
                    breakBlock(helper, player, hit);
                } finally {
                    drops.set(was, level.getServer());
                    NeoForge.EVENT_BUS.unregister(ore);
                }
                got.add(experience(helper).stream().mapToInt(ExperienceOrb::getValue).sum());
                experience(helper).forEach(ExperienceOrb::discard);
                sweep(helper);
            }
            helper.assertValueEqual(got, List.of(2 * much, 0), "experience of two ores, and of two where blocks drop nothing, with a Magnet " + magnet);
        }

        Mob mob = target(helper, EntityType.ZOMBIE, new BlockPos(14, 2, 14));
        mob.setHealth(1);
        NeoForge.EVENT_BUS.addListener(LivingExperienceDropEvent.class, monster);
        try {
            shoot(helper, caster(NICKEL, GearModule.MAGNET), new Vec3(6.5, 2, 14.5), mob);
        } finally {
            NeoForge.EVENT_BUS.unregister(monster);
        }
        helper.assertValueEqual(experience(helper).stream().mapToInt(ExperienceOrb::getValue).sum(), much, "experience a Magnet brings of a monster");
        experience(helper).forEach(ExperienceOrb::discard);
        sweep(helper);
        helper.succeed();
    }

    /** Neither the wall nor the vein goes on into a chunk that is gone: to look there would load it. */
    @GameTest(template = "platform", timeoutTicks = 400, batch = "drill_at_the_edge")
    public static void aDrillTakesNothingOutOfAChunkThatIsGone(GameTestHelper helper) {
        HeldChunks chunk = new HeldChunks(helper, -72_500, -71_200);
        chunk.hold(HeldChunks.TICKED);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && chunk.isNextThere(), "the rig: both chunks are there"))
                .thenExecute(() -> {
                    BlockPos.betweenClosed(chunk.of(13, 120, 6), chunk.of(18, 120, 10)).forEach(at -> helper.setBlock(at, Blocks.IRON_ORE));
                    chunk.hold(HeldChunks.ALONE);
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    boolean gone = chunk.isThere() && !chunk.isNextThere();
                    int edge = chunk.at(16, 0, 0).getX();
                    Map<TuningDrillItem.Mode, List<Integer>> beyond = new EnumMap<>(TuningDrillItem.Mode.class);
                    Map<TuningDrillItem.Mode, Integer> all = new EnumMap<>(TuningDrillItem.Mode.class);
                    for (TuningDrillItem.Mode mode : TuningDrillItem.Mode.values()) {
                        ServerPlayer player = holding(helper, drill(mode, full(NICKEL)));
                        List<BlockPos> taken = DrillReach.alongWith(helper.getLevel(), player, player.getMainHandItem(), chunk.at(15, 120, 8), Direction.UP);
                        beyond.put(mode, taken.stream().map(BlockPos::getX).filter(x -> x >= edge).toList());
                        all.put(mode, taken.size());
                    }
                    chunk.letGo();
                    helper.assertTrue(gone, "the rig: the chunk beside the ore is gone");
                    helper.assertValueEqual(beyond.values().stream().mapToInt(List::size).sum(), 0, "blocks taken out of the chunk that is gone, by mode " + beyond);
                    helper.assertValueEqual(all, Map.of(TuningDrillItem.Mode.SINGLE, 0, TuningDrillItem.Mode.FACE, 5, TuningDrillItem.Mode.VEIN, 14), "blocks taken with the one that was hit");
                })
                .thenSucceed();
    }

    /** Five by five and a vein of 128, every block of it asked for and paid for; three more jumps, twelve blocks far. */
    @GameTest(template = FIELD, timeoutTicks = 100, batch = "wide_field")
    public static void theWideFieldDigsFiveByFiveAndJumpsFarther(GameTestHelper helper) {
        BlockPos hit = new BlockPos(10, 5, 6);
        BlockPos kept = hit.offset(2, 2, 0);
        Consumer<BlockEvent.BreakEvent> claim = event -> {
            if (event.getLevel() == helper.getLevel() && event.getPos().equals(helper.absolutePos(kept))) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, claim);
        try {
            GearRigs.box(helper, hit.offset(-4, -3, -1), hit.offset(4, 3, 0), Blocks.STONE);
            ServerPlayer player = holding(helper, with(drill(TuningDrillItem.Mode.FACE, full(NICKEL)), GearModule.WIDE_FIELD));
            stand(helper, player, new Vec3(10.5, 4, 9.5), hit);
            long before = charge(player);
            breakBlock(helper, player, hit);
            helper.assertValueEqual(gone(helper, hit.offset(-4, -3, -1), hit.offset(4, 3, 0)), 24, "blocks gone of a wall with a Wide Field, one of the 25 a claim's");
            helper.assertBlockPresent(Blocks.STONE, kept);
            helper.assertValueEqual(before - charge(player), 24 * aBlock(NICKEL), "FE for the 24");
            lieAt(helper, hit, "a wall");
            sweep(helper);

            BlockPos ore = new BlockPos(10, 5, 10);
            GearRigs.box(helper, new BlockPos(8, 2, 5), new BlockPos(13, 6, 10), Blocks.COAL_ORE);
            TuningDrillItem.setMode(player.getMainHandItem(), TuningDrillItem.Mode.VEIN);
            stand(helper, player, new Vec3(10.5, 4, 13.5), ore);
            breakBlock(helper, player, ore);
            helper.assertValueEqual(gone(helper, new BlockPos(8, 2, 5), new BlockPos(13, 6, 10)), 128, "blocks gone of a vein of 180 with a Wide Field");
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
        clear(helper);
        sweep(helper);

        // Eight in a row, three blocks apart, and three that are ten apart.
        for (boolean wide : new boolean[] {false, true}) {
            ItemStack caster = wide ? caster(LEAD, GearModule.WIDE_FIELD) : caster(LEAD);
            helper.assertValueEqual(hitInARow(helper, caster, 8, 2), wide ? 7 : 4, "monsters of eight in a row an arc hits, with a Wide Field " + wide);
            helper.assertValueEqual(share(LEAD, 1_000_000) - GearPower.energy(caster), share(LEAD, wide ? 1_500 : 1_000), "FE for that shot");
            helper.assertValueEqual(hitInARow(helper, wide ? caster(LEAD, GearModule.WIDE_FIELD) : caster(LEAD), 2, 10), wide ? 2 : 1,
                    "monsters of two ten blocks apart an arc hits, with a Wide Field " + wide);
        }
        helper.succeed();
    }

    /**
     * The Arc Caster's upgrade for more targets and damage: three more monsters, each a quarter
     * harder, for half a shot more. With Area as well it is three and three, and one shot more.
     */
    @GameTest(template = RING, timeoutTicks = 100)
    public static void theLiveEdgeHitsMoreAndHarder(GameTestHelper helper) {
        for (boolean edge : new boolean[] {false, true}) {
            List<Mob> row = List.of(target(helper, EntityType.ZOMBIE, new BlockPos(8, 2, 10)), target(helper, EntityType.ZOMBIE, new BlockPos(11, 2, 10)));
            ServerPlayer player = shoot(helper, edge ? caster(LEAD, GearModule.LIVE_EDGE) : caster(LEAD), new Vec3(2.5, 2, 10.5), row.getFirst());
            helper.assertValueEqual(row.stream().map(GearTests::lost).toList(), edge ? List.of(10.0, 8.0) : List.of(8.0, 6.4),
                    "health a shot took of two monsters, with a Live Edge " + edge);
            helper.assertValueEqual(share(LEAD, 1_000_000) - charge(player), share(LEAD, edge ? 1_500 : 1_000), "FE for the shot, with a Live Edge " + edge);
            row.forEach(Mob::discard);
        }
        helper.assertValueEqual(hitInARow(helper, caster(LEAD), 12, 2), 4, "monsters of twelve in a row an arc hits");
        helper.assertValueEqual(hitInARow(helper, caster(LEAD, GearModule.LIVE_EDGE), 12, 2), 7, "monsters of twelve in a row an arc hits with a Live Edge");
        int plain = hitInARow(helper, caster(NICKEL), 12, 2);
        ItemStack both = caster(NICKEL, GearModule.LIVE_EDGE, GearModule.WIDE_FIELD);
        helper.assertValueEqual(hitInARow(helper, both, 12, 2), plain + 6, "monsters of twelve in a row an arc hits with a Live Edge and a Wide Field");
        helper.assertValueEqual(share(NICKEL, 1_000_000) - GearPower.energy(both), share(NICKEL, 2_000), "FE for a shot with both");
        helper.succeed();
    }

    /** How many of a row of monsters one shot at the first of them hurts. */
    private static int hitInARow(GameTestHelper helper, ItemStack caster, int many, int apart) {
        List<Mob> row = new ArrayList<>();
        for (int place = 0; place < many; place++) {
            row.add(target(helper, EntityType.ZOMBIE, new BlockPos(6 + apart * place, 2, 12)));
        }
        shoot(helper, caster, new Vec3(2.5, 2, 12.5), row.getFirst());
        int hurt = (int) row.stream().filter(mob -> lost(mob) > 0).count();
        row.forEach(Mob::discard);
        return hurt;
    }

    /** What drops comes out of it as it comes out of a furnace, an item at a time; not with Silk Touch, and no more than there is charge for. */
    @GameTest(template = ARENA)
    public static void theInductionSmeltsWhatDrops(GameTestHelper helper) {
        BlockPos hit = new BlockPos(4, 3, 4);
        for (boolean silk : new boolean[] {false, true}) {
            for (int along = 0; along < 4; along++) {
                helper.setBlock(hit.west(along), Blocks.IRON_ORE);
            }
            ItemStack drill = with(drill(TuningDrillItem.Mode.VEIN, full(NICKEL)), GearModule.INDUCTION);
            if (silk) {
                drill.enchant(enchantment(helper, Enchantments.SILK_TOUCH), 1);
            }
            ServerPlayer player = holding(helper, drill);
            stand(helper, player, new Vec3(4.5, 2, 7.5), hit);
            breakBlock(helper, player, hit);
            helper.assertValueEqual(List.of(lying(helper, Items.IRON_INGOT), lying(helper, Items.RAW_IRON), lying(helper, Items.IRON_ORE)),
                    silk ? List.of(0, 0, 4) : List.of(4, 0, 0), "ingots, raw iron and ore of four ores with an Induction module, Silk Touch " + silk);
            helper.assertValueEqual(share(NICKEL, 1_000_000) - charge(player), 4 * aBlock(NICKEL) + (silk ? 0 : 4 * share(NICKEL, 50)),
                    "FE for four blocks and what was smelted, Silk Touch " + silk);
            helper.assertValueEqual(said(drill, "gear.module.rests.now"), silk, "the window says that the module rests with Silk Touch, " + silk);
            sweep(helper);
        }

        helper.setBlock(hit, Blocks.COPPER_ORE);
        ServerPlayer player = holding(helper, with(drill(TuningDrillItem.Mode.SINGLE, crystal(NICKEL, aBlock(NICKEL) + share(NICKEL, 50) + 1)), GearModule.INDUCTION));
        stand(helper, player, new Vec3(4.5, 2, 7.5), hit);
        breakBlock(helper, player, hit);
        helper.assertTrue(lying(helper, Items.COPPER_INGOT) == 1 && lying(helper, Items.RAW_COPPER) >= 1, "with charge for one ingot, copper ore gives "
                + lying(helper, Items.COPPER_INGOT) + " and " + lying(helper, Items.RAW_COPPER) + " raw");
        helper.assertValueEqual(charge(player), 1L, "FE left");
        sweep(helper);
        helper.succeed();
    }

    /**
     * Every kind of tree stands again as saplings, one or four, where it stood, out of what fell off it; the rest of them drops.
     * A place that a claim keeps stays bare, and that sapling drops too.
     */
    @GameTest(template = FIELD, timeoutTicks = 200, skyAccess = true, batch = "seeder")
    public static void theSeederPlantsTheTreeAgain(GameTestHelper helper) {
        var sequence = helper.startSequence();
        List<GearTests.Grown> trees = new ArrayList<>(GearTests.TREES);
        trees.add(GearTests.TREES.getLast());
        for (int number = 0; number < trees.size(); number++) {
            GearTests.Grown tree = trees.get(number);
            boolean claimed = number == trees.size() - 1;
            sequence.thenExecuteAfter(1, () -> replants(helper, tree, claimed));
        }
        sequence.thenSucceed();
    }

    private static void replants(GameTestHelper helper, GearTests.Grown tree, boolean claimed) {
        String name = (tree.wide() ? "four " : "one ") + tree.sapling() + (claimed ? ", one place of a claim's" : "");
        Item sapling = tree.sapling().asItem();
        GearTests.grow(helper, tree, 1);
        int logs = GearTests.standing(helper, true).size() + GearTests.roots(helper);
        int[] dropped = new int[1];
        // Chance alone gives a small tree none: here every leaf has one.
        Consumer<BlockDropsEvent> leaves = event -> {
            if (event.getLevel() == helper.getLevel()) {
                if (event.getState().is(BlockTags.LEAVES)) {
                    event.getDrops().add(new ItemEntity(event.getLevel(), event.getPos().getX(), event.getPos().getY(), event.getPos().getZ(), new ItemStack(sapling)));
                }
                // A propagule that hung on a leaf that went drops as well.
                dropped[0] += event.getDrops().stream().filter(drop -> drop.getItem().is(sapling)).mapToInt(drop -> drop.getItem().getCount()).sum();
            }
        };
        Consumer<BlockEvent.EntityPlaceEvent> claim = event -> {
            if (claimed && event.getLevel() == helper.getLevel() && event.getPos().equals(helper.absolutePos(GearTests.FOOT.east()))) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(BlockDropsEvent.class, leaves);
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, claim);
        ServerPlayer player = holding(helper, cutter(NICKEL, GearModule.SEEDER));
        try {
            cut(helper, player, lowestLog(helper));
        } finally {
            NeoForge.EVENT_BUS.unregister(leaves);
            NeoForge.EVENT_BUS.unregister(claim);
        }
        List<BlockPos> feet = tree.wide() ? List.of(GearTests.FOOT, GearTests.FOOT.east(), GearTests.FOOT.south(), GearTests.FOOT.south().east()) : List.of(GearTests.FOOT);
        List<BlockPos> planted = BlockPos.betweenClosedStream(new BlockPos(0, 2, 0), new BlockPos(23, 20, 23))
                .filter(pos -> helper.getBlockState(pos).is(tree.sapling())).map(BlockPos::immutable).toList();
        int wanted = feet.size() - (claimed ? 1 : 0);
        helper.assertTrue(planted.size() == wanted && feet.containsAll(planted), name + ": saplings stand at " + planted + " and not where the tree stood, " + feet);
        helper.assertValueEqual(lying(helper, sapling), dropped[0] - wanted, name + ": saplings on the ground of " + dropped[0] + " that dropped");
        helper.assertValueEqual(share(NICKEL, 1_000_000) - charge(player), logs * aBlock(NICKEL) + wanted * share(NICKEL, 100), name + ": FE for the logs and the saplings");
        clear(helper);
        sweep(helper);
    }

    /** The Seeder switched off while its tree still falls plants nothing, and what it had kept for that lies with the rest. */
    @GameTest(template = FIELD, timeoutTicks = 200, skyAccess = true, batch = "seeder_off")
    public static void aSeederSwitchedOffHalfwayPlantsNothing(GameTestHelper helper) {
        GearTests.grow(helper, GearTests.TREES.getLast(), 1);
        int[] dropped = new int[1];
        Consumer<BlockDropsEvent> leaves = event -> {
            if (event.getLevel() == helper.getLevel()) {
                if (event.getState().is(BlockTags.LEAVES)) {
                    event.getDrops().add(new ItemEntity(event.getLevel(), event.getPos().getX(), event.getPos().getY(), event.getPos().getZ(), new ItemStack(Items.JUNGLE_SAPLING)));
                }
                dropped[0] += event.getDrops().stream().filter(drop -> drop.getItem().is(Items.JUNGLE_SAPLING)).mapToInt(drop -> drop.getItem().getCount()).sum();
            }
        };
        NeoForge.EVENT_BUS.addListener(BlockDropsEvent.class, leaves);
        ServerPlayer player = holding(helper, cutter(NICKEL, GearModule.SEEDER));
        try {
            breakBlock(helper, player, lowestLog(helper));
            helper.assertTrue(FallingTrees.isAnyFalling(), "the rig: the tree still falls after its first tick");
            GearModules.flip(player.getMainHandItem(), GearModule.SEEDER);
            GearTests.fall(helper);
        } finally {
            NeoForge.EVENT_BUS.unregister(leaves);
        }
        List<BlockPos> planted = BlockPos.betweenClosedStream(new BlockPos(0, 2, 0), new BlockPos(23, 20, 23))
                .filter(pos -> helper.getBlockState(pos).is(Blocks.JUNGLE_SAPLING)).map(BlockPos::immutable).toList();
        helper.assertValueEqual(planted, List.of(), "saplings a Seeder planted that was switched off by then");
        helper.assertTrue(dropped[0] >= 4, "the rig: saplings that dropped: " + dropped[0]);
        helper.assertValueEqual(lying(helper, Items.JUNGLE_SAPLING), dropped[0], "saplings on the ground");
        clear(helper);
        sweep(helper);
        helper.succeed();
    }

    /** The server stops while a tree still falls: what the Seeder had kept of it is planted or laid down and goes into the save, nothing is remembered. */
    @GameTest(template = FIELD, timeoutTicks = 200, skyAccess = true, batch = "server_stops")
    public static void whatASeederKeptIsThereAfterTheServerStops(GameTestHelper helper) {
        GearTests.grow(helper, GearTests.TREES.getLast(), 1);
        int[] dropped = new int[1];
        Consumer<BlockDropsEvent> logs = event -> {
            if (event.getLevel() != helper.getLevel()) {
                return;
            }
            if (event.getState().is(BlockTags.LOGS)) {
                event.getDrops().add(new ItemEntity(event.getLevel(), event.getPos().getX(), event.getPos().getY(), event.getPos().getZ(), new ItemStack(Items.JUNGLE_SAPLING)));
            }
            // A leaf that falls in the same tick drops one of its own now and then.
            dropped[0] += event.getDrops().stream().filter(drop -> drop.getItem().is(Items.JUNGLE_SAPLING)).mapToInt(drop -> drop.getItem().getCount()).sum();
        };
        NeoForge.EVENT_BUS.addListener(BlockDropsEvent.class, logs);
        ServerPlayer player = holding(helper, cutter(NICKEL, GearModule.SEEDER));
        try {
            breakBlock(helper, player, lowestLog(helper));
            helper.assertTrue(FallingTrees.isAnyFalling(), "the rig: the tree still falls after its first tick");
            helper.assertTrue(lying(helper, Items.JUNGLE_SAPLING) < dropped[0], "the rig: the Seeder kept some of " + dropped[0]);
            helper.assertValueEqual(BlockPos.betweenClosedStream(new BlockPos(0, 2, 0), new BlockPos(23, 20, 23))
                    .filter(pos -> helper.getBlockState(pos).is(Blocks.JUNGLE_SAPLING)).count(), 0L, "saplings planted while the tree still falls");
            FallingTrees.stop();
        } finally {
            NeoForge.EVENT_BUS.unregister(logs);
        }
        helper.assertTrue(!FallingTrees.isAnyFalling(), "nothing falls any more");
        int planted = (int) BlockPos.betweenClosedStream(new BlockPos(0, 2, 0), new BlockPos(23, 20, 23))
                .filter(pos -> helper.getBlockState(pos).is(Blocks.JUNGLE_SAPLING)).count();
        helper.assertValueEqual(lying(helper, Items.JUNGLE_SAPLING) + planted, dropped[0], "saplings on the ground and in it");
        clear(helper);
        sweep(helper);
        helper.succeed();
    }

    /** Live Edge does not fit the Arc Cutter: one from before is given back, and a blow with that cutter hits one. */
    @GameTest(template = RING, timeoutTicks = 100)
    public static void aCutterWithALiveEdgeFromBeforeHitsOne(GameTestHelper helper) {
        List<Mob> row = List.of(target(helper, EntityType.ZOMBIE, new BlockPos(8, 2, 10)), target(helper, EntityType.ZOMBIE, new BlockPos(11, 2, 10)));
        ItemStack cutter = cutter(NICKEL);
        GearPower.slots(cutter).setStackInSlot(1, module(GearModule.LIVE_EDGE));
        ServerPlayer player = holding(helper, cutter);
        stand(helper, player, new Vec3(6.5, 2, 10.5), new BlockPos(8, 2, 10));
        // Until its arm is ready for a full blow.
        for (int tick = 0; tick < 40; tick++) {
            player.doTick();
        }
        helper.assertValueEqual(player.getInventory().countItem(ModItems.gearModule(GearModule.LIVE_EDGE).get()), 1, "Live Edge Modules that came back");
        long before = charge(player);
        player.attack(row.getFirst());
        helper.assertTrue(lost(row.getFirst()) > 5, "the rig: a full blow took " + lost(row.getFirst()));
        helper.assertValueEqual(lost(row.getLast()), 0.0, "health of the monster beside the one that was hit");
        helper.assertValueEqual(before - charge(player), aBlock(NICKEL), "FE for the blow");
        helper.succeed();
    }

    /** Twice the damage to one, none to the next, for half as much again. */
    @GameTest(template = RING, timeoutTicks = 100)
    public static void theFocusHitsOneTwiceAsHard(GameTestHelper helper) {
        List<Mob> row = List.of(target(helper, EntityType.ZOMBIE, new BlockPos(8, 2, 10)), target(helper, EntityType.ZOMBIE, new BlockPos(11, 2, 10)));
        ServerPlayer player = shoot(helper, caster(LEAD, GearModule.FOCUS), new Vec3(2.5, 2, 10.5), row.getFirst());
        helper.assertValueEqual(row.stream().map(GearTests::lost).toList(), List.of(16.0, 0.0), "health a shot with a Focus took of two monsters");
        helper.assertValueEqual(share(LEAD, 1_000_000) - charge(player), share(LEAD, 1_500), "FE for the shot");
        helper.succeed();
    }

    /** Whatever the arc hits stands still for two seconds; a boss and a player are slowed, and a player only where the arc may hurt one. */
    @GameTest(template = RING, timeoutTicks = 100, batch = "stun")
    public static void theStunHoldsMonstersAndOnlySlowsPlayers(GameTestHelper helper) {
        Vec3 feet = new Vec3(2.5, 2, 10.5);
        List<Mob> row = List.of(target(helper, EntityType.ZOMBIE, new BlockPos(8, 2, 10)), target(helper, EntityType.ZOMBIE, new BlockPos(11, 2, 10)));
        ServerPlayer player = shoot(helper, caster(LEAD, GearModule.STUN), feet, row.getFirst());
        helper.assertValueEqual(row.stream().map(GearModuleTests::slowed).toList(), List.of("9 for 40", "9 for 40"), "Slowness of two monsters the arc hit");
        helper.assertValueEqual(share(LEAD, 1_000_000) - charge(player), share(LEAD, 1_000 + 2 * 200), "FE for the shot and two that are held");
        row.forEach(Mob::discard);

        Mob boss = target(helper, EntityType.WITHER, new BlockPos(10, 2, 10));
        ServerPlayer hunter = shoot(helper, caster(LEAD, GearModule.STUN), feet, boss);
        helper.assertTrue(lost(boss) > 0, "the rig: the arc hurts the Wither");
        helper.assertValueEqual(slowed(boss), "not", "Slowness of the Wither, which nothing slows");
        helper.assertValueEqual(share(LEAD, 1_000_000) - charge(hunter), share(LEAD, 1_000), "FE for the shot at the Wither, and nothing for holding it");
        boss.discard();

        MinecraftServer server = helper.getLevel().getServer();
        boolean pvp = server.isPvpAllowed();
        try {
            for (boolean allowed : new boolean[] {true, false}) {
                server.setPvpAllowed(allowed);
                Player other = ArcPylonTests.stands(helper, GameType.SURVIVAL, new BlockPos(8, 2, 10));
                helper.getLevel().addFreshEntity(other);
                shoot(helper, caster(LEAD, GearModule.STUN), feet, other);
                helper.assertValueEqual(slowed(other), allowed ? "1 for 40" : "not", "Slowness of a player the arc hit, PvP " + allowed);
                other.discard();
            }
        } finally {
            server.setPvpAllowed(pvp);
        }
        helper.succeed();
    }

    private static String slowed(LivingEntity one) {
        MobEffectInstance slow = one.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        return slow == null ? "not" : slow.getAmplifier() + " for " + slow.getDuration();
    }

    // ---- its slots

    /** With a smaller crystal the ones past its slots stay in and rest, the window and the tooltip say so, and a better one wakes them. */
    @GameTest(template = ARENA)
    public static void aModuleRestsUntilItsCrystalIsBack(GameTestHelper helper) {
        List.of(ModItems.TUNING_DRILL.get(), ModItems.ARC_CUTTER.get(), ModItems.ARC_CASTER.get()).forEach(tool ->
                helper.assertValueEqual(Stream.of(LEAD, NICKEL, SILVER, GearRigs.LITHIUM, DARMSTADTIUM).map(grade -> GearModules.openSlots(tool, grade)).toList(),
                        List.of(1, 2, 3, 4, tool == ModItems.ARC_CUTTER.get() ? 4 : 5), "slots of " + tool + " by crystal"));
        ItemStack drill = with(drill(TuningDrillItem.Mode.FACE, full(SILVER)), GearModule.MAGNET, GearModule.INDUCTION, GearModule.WIDE_FIELD);
        ServerPlayer player = holding(helper, drill);
        for (boolean open : new boolean[] {true, false, true}) {
            if (!open || GearPower.grade(drill) != SILVER) {
                click(player, full(open ? SILVER : NICKEL));
            }
            String with = open ? "Silver" : "Nickel";
            helper.assertValueEqual(GearModules.in(drill, 3), GearModule.WIDE_FIELD, "what is in the third slot with " + with);
            helper.assertValueEqual(GearModules.on(drill).contains(GearModule.WIDE_FIELD), open, "the module in the third slot works with " + with);
            helper.assertValueEqual(said(drill, "gear.module.rests.needs") && said(drill, "gear.crystal.silver"), !open, "the window says what it rests for, with " + with);
            helper.assertValueEqual(tooltip(helper, drill, "gear.module.rests"), !open, "the tooltip says that it rests, with " + with);
        }
        helper.succeed();
    }

    /**
     * There are only four slots: a module in the fifth slot of a cutter from before moves into a
     * free one, switched as it was, and comes back where none is free. With a small crystal too,
     * where the free one rests.
     */
    @GameTest(template = ARENA)
    public static void whatIsInAFifthSlotFromBeforeMovesUp(GameTestHelper helper) {
        for (int grade : List.of(LEAD, DARMSTADTIUM)) {
            ItemStack cutter = cutter(grade);
            GearPower.slots(cutter).setStackInSlot(1, module(GearModule.BOOSTER));
            GearPower.slots(cutter).setStackInSlot(2, module(GearModule.LIVE_EDGE));
            GearPower.slots(cutter).setStackInSlot(3, module(GearModule.SEEDER));
            GearPower.slots(cutter).setStackInSlot(4, module(GearModule.UPLINK));
            GearPower.slots(cutter).setStackInSlot(5, module(GearModule.MAGNET));
            GearModules.flip(cutter, GearModule.MAGNET);
            ServerPlayer player = holding(helper, cutter);
            player.doTick();
            helper.assertValueEqual(IntStream.rangeClosed(1, 5).mapToObj(slot -> String.valueOf(GearModules.in(cutter, slot))).toList(),
                    List.of("BOOSTER", "MAGNET", "SEEDER", "UPLINK", "null"), "what is in its slots by grade " + grade);
            helper.assertTrue(!GearModules.isSwitchedOn(cutter, GearModule.MAGNET), "the one that moved is still switched off");
            helper.assertValueEqual(player.getInventory().countItem(ModItems.gearModule(GearModule.MAGNET).get()), 0, "Magnet Modules that came back though a slot was free");
            helper.assertValueEqual(GearMenu.panel(ModItems.ARC_CUTTER.get()).height() < GearMenu.panel(ModItems.TUNING_DRILL.get()).height(), true, "the cutter's panel ends after four");

            // Two of one kind fill its four: there is no room for the fifth.
            GearPower.slots(cutter).setStackInSlot(5, module(GearModule.SEEDER));
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.doTick();
            player.setItemInHand(InteractionHand.MAIN_HAND, cutter);
            player.doTick();
            helper.assertTrue(GearPower.in(cutter, 5).isEmpty(), "the fifth slot is empty by grade " + grade);
            helper.assertValueEqual(player.getInventory().countItem(ModItems.gearModule(GearModule.SEEDER).get()), 1, "modules that came back with every slot taken");
        }
        helper.succeed();
    }

    /** A module of the tool's that finds no place stays on the cursor, the tool stays where it is, and the player is told why. */
    @GameTest(template = ARENA)
    public static void aModuleWithoutAPlaceSaysWhy(GameTestHelper helper) {
        record Case(ItemStack tool, GearModule module, String why) {
        }
        for (Case one : List.of(
                new Case(with(drill(TuningDrillItem.Mode.SINGLE, full(NICKEL)), GearModule.MAGNET, GearModule.INDUCTION), GearModule.BOOSTER, "next_slot"),
                new Case(with(drill(TuningDrillItem.Mode.SINGLE, full(NICKEL)), GearModule.MAGNET), GearModule.MAGNET, "twice"),
                new Case(caster(NICKEL, GearModule.WIDE_FIELD), GearModule.FOCUS, "against"),
                new Case(caster(NICKEL, GearModule.LIVE_EDGE), GearModule.FOCUS, "against"),
                new Case(caster(NICKEL, GearModule.FOCUS), GearModule.LIVE_EDGE, "against"),
                new Case(ModItems.ARC_CUTTER.toStack(), GearModule.SEEDER, "next_slot"))) {
            ServerPlayer player = holding(helper, one.tool());
            click(player, module(one.module()));
            helper.assertValueEqual(LogicPadTests.heard(player), List.of("message.actualgenerators.gear.module." + one.why()),
                    "what a click with " + one.module() + " on " + one.tool() + " tells");
            helper.assertTrue(player.inventoryMenu.getCarried().is(ModItems.gearModule(one.module()).get()) && player.getMainHandItem() == one.tool(),
                    one.module() + " stays on the cursor and " + one.tool() + " in its slot");
        }
        helper.succeed();
    }

    /** A right click with it on the tool in the hand, in the player's own inventory. */
    private static void click(ServerPlayer player, ItemStack carried) {
        AbstractContainerMenu bag = player.inventoryMenu;
        bag.setCarried(carried);
        bag.clicked(36 + player.getInventory().selected, 1, ClickType.PICKUP, player);
    }

    private static boolean said(ItemStack gear, String key) {
        return GearMenu.said(gear, -1, 0).stream().map(said -> said.line().forms().getFirst().apply(Component.empty())).anyMatch(line -> is(line, key));
    }

    private static boolean tooltip(GameTestHelper helper, ItemStack gear, String key) {
        List<Component> lines = new ArrayList<>();
        gear.getItem().appendHoverText(gear, Item.TooltipContext.of(helper.getLevel()), lines, TooltipFlag.NORMAL);
        return lines.stream().anyMatch(line -> is(line, key));
    }

    private static boolean is(Component line, String key) {
        return line.getContents() instanceof TranslatableContents says && says.getKey().equals("gui.actualgenerators." + key);
    }

    /**
     * A plant of two halves drops before the tool hears that it goes, and of a plant, a door and a bed only one half has the drop,
     * which falls when the other is hit: the Magnet of a drill and a cutter left them on the ground.
     */
    @GameTest(template = ARENA)
    public static void aFlowerOfTwoHalvesComesAlongToo(GameTestHelper helper) {
        BlockPos hit = new BlockPos(4, 3, 4);
        for (ItemStack tool : List.of(with(drill(TuningDrillItem.Mode.SINGLE, full(NICKEL)), GearModule.MAGNET),
                fitted(new ItemStack(ModItems.ARC_CUTTER.get()), full(NICKEL), module(GearModule.MAGNET)))) {
            helper.setBlock(hit.below(), Blocks.GRASS_BLOCK);
            ServerPlayer player = holding(helper, tool);
            stand(helper, player, new Vec3(4.5, 2, 6.5), hit);
            for (BlockPos half : List.of(hit, hit.above())) {
                DoublePlantBlock.placeAt(helper.getLevel(), Blocks.PEONY.defaultBlockState(), helper.absolutePos(hit), Block.UPDATE_ALL);
                helper.assertBlockPresent(Blocks.PEONY, hit.above());
                broughtAlong(helper, player, half, Items.PEONY, "the " + (half.equals(hit) ? "lower" : "upper") + " half of a peony");

                helper.setBlock(hit, Blocks.OAK_DOOR.defaultBlockState());
                helper.setBlock(hit.above(), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
                broughtAlong(helper, player, half, Items.OAK_DOOR, "the " + (half.equals(hit) ? "lower" : "upper") + " half of a door");
            }
            for (BlockPos half : List.of(hit, hit.north())) {
                helper.setBlock(hit.north().below(), Blocks.STONE);
                helper.setBlock(hit, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT));
                helper.setBlock(hit.north(), Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.HEAD));
                broughtAlong(helper, player, half, Items.RED_BED, "the " + (half.equals(hit) ? "foot" : "head") + " of a bed");
            }
        }
        helper.succeed();
    }

    /** Breaks a block with what is in the hand, and has one of an item in the bag for it and nothing on the ground. */
    private static void broughtAlong(GameTestHelper helper, ServerPlayer player, BlockPos hit, Item drop, String what) {
        helper.assertTrue(breakBlock(helper, player, hit), "the rig: " + what + " breaks");
        int brought = player.getInventory().countItem(drop);
        int left = lying(helper, null);
        sweep(helper);
        player.getInventory().clearOrCountMatchingItems(stack -> stack.is(drop), -1, player.inventoryMenu.getCraftSlots());
        helper.assertTrue(brought == 1 && left == 0, player.getMainHandItem().getHoverName().getString() + " with a Magnet on " + what + ": "
                + brought + " in the bag and " + left + " on the ground");
    }

    /** A backpack takes the items out of what is picked up and leaves the empty one to the game: what a swing brings past the first stack lay on the ground. */
    @GameTest(template = ARENA)
    public static void aBackpackThatTakesAStackTakesTheRestToo(GameTestHelper helper) {
        BlockPos hit = new BlockPos(3, 3, 4);
        BlockPos.betweenClosed(hit, hit.offset(4, 1, 1)).forEach(at -> helper.setBlock(at, Blocks.LAPIS_ORE));
        ServerPlayer player = holding(helper, with(drill(TuningDrillItem.Mode.VEIN, full(NICKEL)), GearModule.MAGNET));
        stand(helper, player, new Vec3(4.5, 2, 8.5), hit);
        int[] packed = new int[2];
        Consumer<ItemEntityPickupEvent.Pre> backpack = event -> {
            if (event.getPlayer() == player) {
                packed[0] += event.getItemEntity().getItem().getCount();
                packed[1]++;
                event.getItemEntity().getItem().setCount(0);
                event.setCanPickup(TriState.FALSE);
            }
        };
        NeoForge.EVENT_BUS.addListener(backpack);
        try {
            breakBlock(helper, player, hit);
        } finally {
            NeoForge.EVENT_BUS.unregister(backpack);
        }
        helper.assertValueEqual(lying(helper, null), 0, "lapis on the ground beside a backpack that took " + packed[0]);
        helper.assertTrue(packed[0] >= 20 * 4 && packed[1] >= 2, "the rig: more than one stack came, " + packed[0] + " in " + packed[1]);
        experience(helper).forEach(orb -> orb.discard());
        sweep(helper);
        helper.succeed();
    }

    /** Another mod throws as it is asked about the second stack: the first is in the bag by then, and was on the ground as well. */
    @GameTest(template = ARENA)
    public static void whatAMagnetBringsIsThereOnceWhenSomebodyThrowsBefore(GameTestHelper helper) {
        int[] asked = new int[1];
        broughtBesideOneThatThrows(helper, ItemEntityPickupEvent.Pre.class, () -> ++asked[0] == 2);
    }

    /** The same for one that throws as it is told what went into the bag. */
    @GameTest(template = ARENA)
    public static void whatAMagnetBringsIsThereOnceWhenSomebodyThrowsAfter(GameTestHelper helper) {
        broughtBesideOneThatThrows(helper, ItemEntityPickupEvent.Post.class, () -> true);
    }

    private static <T extends ItemEntityPickupEvent> void broughtBesideOneThatThrows(GameTestHelper helper, Class<T> when, BooleanSupplier now) {
        BlockPos hit = new BlockPos(3, 3, 4);
        BlockPos.betweenClosed(hit, hit.offset(4, 1, 1)).forEach(at -> helper.setBlock(at, Blocks.LAPIS_ORE));
        ServerPlayer player = holding(helper, with(drill(TuningDrillItem.Mode.VEIN, full(NICKEL)), GearModule.MAGNET));
        stand(helper, player, new Vec3(4.5, 2, 8.5), hit);
        int[] dropped = new int[1];
        Consumer<BlockDropsEvent> counts = event -> {
            if (event.getBreaker() == player) {
                dropped[0] += event.getDrops().stream().mapToInt(drop -> drop.getItem().getCount()).sum();
            }
        };
        Consumer<T> broken = event -> {
            if (event.getPlayer() == player && now.getAsBoolean()) {
                throw new GameTestAssertException("a mod that throws, as the test wants it");
            }
        };
        boolean threw = false;
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, BlockDropsEvent.class, counts);
        NeoForge.EVENT_BUS.addListener(when, broken);
        try {
            threw = Thrown.by(helper, () -> breakBlock(helper, player, hit));
        } finally {
            NeoForge.EVENT_BUS.unregister(counts);
            NeoForge.EVENT_BUS.unregister(broken);
        }
        int bag = player.getInventory().countItem(Items.LAPIS_LAZULI);
        helper.assertTrue(threw && bag > 0 && dropped[0] > 64, "the rig: somebody throws with " + bag + " of " + dropped[0] + " in the bag");
        helper.assertValueEqual(bag + lying(helper, Items.LAPIS_LAZULI), dropped[0], "lapis in the bag and on the ground, " + bag + " in the bag");
        experience(helper).forEach(orb -> orb.discard());
        sweep(helper);
        helper.succeed();
    }

    /** Another mod throws as the second stack of a monster's drops comes: what was not in the bag by then was nowhere, and nobody else got any. */
    @GameTest(template = FIELD, batch = "magnet_and_a_kill_that_throws")
    public static void whatAMonsterDroppedIsThereWhenAnotherModThrows(GameTestHelper helper) {
        Mob mob = target(helper, EntityType.VEX, new BlockPos(14, 2, 14));
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.COBBLESTONE, 130));
        mob.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.LAPIS_LAZULI, 20));
        mob.setDropChance(EquipmentSlot.MAINHAND, 2);
        mob.setDropChance(EquipmentSlot.OFFHAND, 2);
        mob.setHealth(1);
        ServerPlayer shooter = holding(helper, caster(NICKEL, GearModule.MAGNET));
        stand(helper, shooter, new Vec3(6.5, 2, 14.5), mob.blockPosition().subtract(helper.absolutePos(BlockPos.ZERO)));
        int[] threw = new int[1];
        Consumer<ItemEntityPickupEvent.Post> broken = event -> {
            if (event.getPlayer() == shooter) {
                threw[0]++;
                throw new GameTestAssertException("a mod that throws, as the test wants it");
            }
        };
        NeoForge.EVENT_BUS.addListener(broken);
        try {
            Thrown.by(helper, () -> GearRigs.useInTheAir(helper, shooter, false));
        } finally {
            NeoForge.EVENT_BUS.unregister(broken);
        }
        int bag = shooter.getInventory().countItem(Items.COBBLESTONE) + shooter.getInventory().countItem(Items.LAPIS_LAZULI);
        helper.assertTrue(!mob.isAlive() && threw[0] == 1 && bag > 0 && bag < 150, "the rig: the shot kills, somebody throws " + threw[0] + " times, " + bag + " in the bag");
        helper.assertValueEqual(bag + lying(helper, Items.COBBLESTONE) + lying(helper, Items.LAPIS_LAZULI), 150, "pieces in the bag and on the ground, of 150 the monster had");
        experience(helper).forEach(orb -> orb.discard());
        sweep(helper);
        helper.succeed();
    }

    /** Another mod throws at the last log of a tree but the one that was hit: that one still stands, and a hit on it takes the leaves along as it would have. */
    @GameTest(template = FIELD, timeoutTicks = 100, skyAccess = true, batch = "cutter_and_a_log_that_throws")
    public static void aTreeThatWasCutOffByAThrowIsRemembered(GameTestHelper helper) {
        GearTests.grow(helper, GearTests.TREES.getFirst(), 1);
        int logs = GearTests.standing(helper, true).size();
        BlockPos hit = lowestLog(helper);
        ServerPlayer player = holding(helper, cutter(NICKEL));
        int[] asked = new int[1];
        Consumer<BlockEvent.BreakEvent> broken = event -> {
            if (event.getPlayer() == player && event.getState().is(BlockTags.LOGS) && ++asked[0] == logs) {
                throw new GameTestAssertException("a mod that throws, as the test wants it");
            }
        };
        boolean threw = false;
        NeoForge.EVENT_BUS.addListener(broken);
        try {
            threw = Thrown.by(helper, () -> cut(helper, player, hit));
        } finally {
            NeoForge.EVENT_BUS.unregister(broken);
        }
        int left = GearTests.standing(helper, true).size();
        helper.assertTrue(threw && left == 2 && !GearTests.standing(helper, false).isEmpty(), "the rig: somebody throws with " + left + " logs left, and the leaves");
        // What a swing that was cut off had gathered is laid at the end of its tick, and so is what the second one gathers.
        helper.startSequence()
                .thenExecuteAfter(1, () -> {
                    helper.assertValueEqual(lying(helper, Items.OAK_LOG), logs - left, "logs on the ground once somebody threw");
                    cut(helper, player, hit);
                    helper.assertValueEqual(GearTests.standing(helper, true).size() + " logs and " + GearTests.standing(helper, false).size() + " leaves", "0 logs and 0 leaves",
                            "what stands once the log was hit again");
                })
                .thenExecuteAfter(1, () -> {
                    helper.assertValueEqual(lying(helper, Items.OAK_LOG), logs, "logs on the ground");
                    clear(helper);
                    sweep(helper);
                })
                .thenSucceed();
    }

    /** A claim throws as it is asked about the sapling: the tree is down by then, and its logs were nowhere. */
    @GameTest(template = FIELD, timeoutTicks = 100, skyAccess = true, batch = "seeder_and_a_claim_that_throws")
    public static void whatATreeGaveIsThereWhenAClaimThrows(GameTestHelper helper) {
        replantsBesideOneThatThrows(helper, BlockEvent.EntityPlaceEvent.class, 0);
    }

    /** A neighbour throws as it hears of the sapling, which stands by then and is not on the ground as well. */
    @GameTest(template = FIELD, timeoutTicks = 100, skyAccess = true, batch = "seeder_and_a_neighbour_that_throws")
    public static void whatATreeGaveIsThereWhenANeighbourThrows(GameTestHelper helper) {
        replantsBesideOneThatThrows(helper, BlockEvent.NeighborNotifyEvent.class, 1);
    }

    private static <T extends BlockEvent> void replantsBesideOneThatThrows(GameTestHelper helper, Class<T> when, int stands) {
        GearTests.grow(helper, GearTests.TREES.getFirst(), 1);
        int logs = GearTests.standing(helper, true).size();
        BlockPos foot = helper.absolutePos(GearTests.FOOT);
        int[] dropped = new int[1];
        Consumer<BlockDropsEvent> leaves = event -> {
            if (event.getLevel() == helper.getLevel()) {
                if (event.getState().is(BlockTags.LEAVES)) {
                    event.getDrops().add(new ItemEntity(event.getLevel(), event.getPos().getX(), event.getPos().getY(), event.getPos().getZ(), new ItemStack(Items.OAK_SAPLING)));
                }
                dropped[0] += event.getDrops().stream().filter(drop -> drop.getItem().is(Items.OAK_SAPLING)).mapToInt(drop -> drop.getItem().getCount()).sum();
            }
        };
        Consumer<T> broken = event -> {
            if (event.getLevel() == helper.getLevel() && event.getPos().equals(foot) && event.getState().is(Blocks.OAK_SAPLING)) {
                throw new GameTestAssertException("a mod that throws, as the test wants it");
            }
        };
        NeoForge.EVENT_BUS.addListener(BlockDropsEvent.class, leaves);
        NeoForge.EVENT_BUS.addListener(when, broken);
        ServerPlayer player = holding(helper, cutter(NICKEL, GearModule.SEEDER));
        boolean threw = false;
        try {
            threw = Thrown.by(helper, () -> cut(helper, player, lowestLog(helper)));
        } finally {
            NeoForge.EVENT_BUS.unregister(leaves);
            NeoForge.EVENT_BUS.unregister(broken);
        }
        helper.assertTrue(threw && GearTests.standing(helper, true).isEmpty() && dropped[0] > 1, "the rig: somebody throws once the tree is down, with "
                + dropped[0] + " saplings");
        helper.assertValueEqual(helper.getBlockState(GearTests.FOOT).is(Blocks.OAK_SAPLING) ? 1 : 0, stands, "saplings that stand");
        helper.assertValueEqual(lying(helper, Items.OAK_LOG), logs, "logs on the ground");
        helper.assertValueEqual(lying(helper, Items.OAK_SAPLING) + stands, dropped[0], "saplings on the ground and in it");
        clear(helper);
        sweep(helper);
        helper.succeed();
    }
}
