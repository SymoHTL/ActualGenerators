package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.HoleRigs.Place;
import dev.symo.actualgenerators.hole.BlackHoleEntity;
import dev.symo.actualgenerators.hole.Hole;
import dev.symo.actualgenerators.hole.HoleMass;
import dev.symo.actualgenerators.hole.PebbleFlight;
import dev.symo.actualgenerators.hole.PebbleFlight.Goes;
import dev.symo.actualgenerators.hole.ShotPebble;
import dev.symo.actualgenerators.registry.ModEntities;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static dev.symo.actualgenerators.datagen.ModGameTestStructureProvider.EMPTY;
import static dev.symo.actualgenerators.datagen.ModGameTestStructureProvider.PLATFORM;

/** The Slingshot: how what it shoots flies past a black hole, and what becomes of it. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class SlingshotTests {
    private static final Direction FRONT = Direction.NORTH;
    /** Where the tests have a pebble split, in times the radius of the ball. */
    private static final double SPLITS = 4.2;
    private static final double FROM = 6;

    private SlingshotTests() {
    }

    // ------------------------------------------------------------------ the flight alone

    /** One that starts there with that speed, turned that far away from the middle: how near it came, and what became of it. */
    private record Flown(double nearest, Goes goes) {
        static Flown of(double from, double speed, double turned, double radius) {
            PebbleFlight flight = new PebbleFlight();
            Vec3 at = new Vec3(-from, 0, 0);
            Vec3 way = way(speed, turned);
            for (int tick = 0; tick < 400; tick++) {
                int parts = PebbleFlight.parts(at.length());
                for (int part = 0; part < parts; part++) {
                    PebbleFlight.Step step = flight.step(at, way, radius, 1.0 / parts);
                    at = step.at();
                    way = step.way();
                    if (step.goes() != Goes.ON) {
                        return new Flown(flight.nearest(), step.goes());
                    }
                }
            }
            return new Flown(flight.nearest(), Goes.ON);
        }
    }

    private static Vec3 way(double speed, double turned) {
        return new Vec3(speed * Math.cos(turned), 0, speed * Math.sin(turned));
    }

    /** How far to turn away from the middle to pass it as near as that; nearer than where it is eaten nothing passes, and it is turned less than for that. */
    private static double turned(double speed, double radius, double passes) {
        if (passes < 1.9 * radius) {
            return turned(speed, radius, 1.92 * radius) * passes / (1.92 * radius);
        }
        double near = 0;
        double far = 1.2;
        for (int half = 0; half < 50; half++) {
            double middle = (near + far) / 2;
            Flown flown = Flown.of(FROM, speed, middle, radius);
            if (flown.goes() == Goes.IN || flown.nearest() < passes) {
                near = middle;
            } else {
                far = middle;
            }
        }
        return far;
    }

    /** What is known of anything that falls past something heavy, worked out with one line, and flown in parts of a tick: the same. */
    @GameTest(template = EMPTY)
    public static void aPebbleFliesPastAHoleAsThingsFall(GameTestHelper helper) {
        for (double radius : new double[] {0.13, 0.19, 0.35, 0.57}) {
            for (double speed : new double[] {0.6, 1.0, 1.6}) {
                for (double turned : new double[] {0.15, 0.3, 0.5}) {
                    double pull = 2 * radius;
                    double energy = speed * speed / 2 - pull / 10;
                    double swing = speed * Math.sin(turned) * 10;
                    double meant = (-pull + Math.sqrt(pull * pull + 2 * energy * swing * swing)) / (2 * energy);
                    Flown flown = Flown.of(10, speed, turned, radius);
                    String which = "a ball of " + radius + ", " + speed + " blocks a tick, turned by " + turned;
                    if (meant < 1.9 * radius * 0.97) {
                        helper.assertTrue(flown.goes() == Goes.IN, which + ": it has to fall in, and is " + flown);
                    } else if (meant > 1.9 * radius * 1.03) {
                        helper.assertTrue(flown.goes() == Goes.PAST, which + ": it has to fly past, and is " + flown);
                        helper.assertTrue(Math.abs(flown.nearest() - meant) < 0.03 * meant, which + ": it came as near as " + flown.nearest() + " and not " + meant);
                    }
                }
            }
        }
        helper.assertValueEqual(Flown.of(3, 0.5, 1.4, 0.5).goes(), Goes.CAUGHT, "one that is too slow to get away again");
        helper.assertValueEqual(Flown.of(3, 1.6, Math.PI, 0.3).goes(), Goes.ON, "one that was shot away from it");
        helper.assertTrue(PebbleFlight.drawn(0) == 0 && PebbleFlight.drawn(20) == 1 && PebbleFlight.drawn(500) == 1 && Math.abs(PebbleFlight.drawn(5) - 0.25) < 1.0e-6, "how far it is drawn");
        helper.assertTrue(PebbleFlight.speed(0) == 0.5 && Math.abs(PebbleFlight.speed(1) - 1.6) < 1.0e-9, "how fast it shoots");
        helper.succeed();
    }

    // ------------------------------------------------------------------ the three things that become of it

    /**
     * Shots that pass at a distance worked out beforehand, at a small and a large hole, half drawn and fully: too near is eaten, at the
     * splitting place and up to its edges it splits, and between the two and beyond it flies on. Nothing but a hit moves the place.
     */
    private static void shootAt(GameTestHelper helper, Hole hole, ServerPlayer shooter, String what) {
        ServerLevel level = helper.getLevel();
        RandomSource random = RandomSource.create(7);
        for (double size : new double[] {30, 78}) {
            for (float drawn : new float[] {0.35F, 1}) {
                double within = 0.55 + 0.006 * size;
                shot(helper, level, hole, shooter, size, drawn, 1.5, +2, what, random);
                shot(helper, level, hole, shooter, size, drawn, 1.86, +2, what, random);
                shot(helper, level, hole, shooter, size, drawn, 1.94, 0, what, random);
                shot(helper, level, hole, shooter, size, drawn, SPLITS - within - 0.04, 0, what, random);
                shot(helper, level, hole, shooter, size, drawn, SPLITS - within + 0.04, -1, what, random);
                shot(helper, level, hole, shooter, size, drawn, SPLITS, -1, what, random);
                shot(helper, level, hole, shooter, size, drawn, SPLITS + within - 0.04, -1, what, random);
                shot(helper, level, hole, shooter, size, drawn, SPLITS + within + 0.04, 0, what, random);
            }
        }
    }

    /** @param meant what it does to the size: 2 more, nothing, or less for a hit */
    private static void shot(GameTestHelper helper, ServerLevel level, Hole hole, ServerPlayer shooter, double size, float drawn, double passes, int meant, String what,
            RandomSource random) {
        HoleMass mass = hole.mass();
        mass.resize(size);
        mass.splitAt(SPLITS);
        double speed = PebbleFlight.speed(drawn);
        double turned = turned(speed, mass.radius(hole.isLoose()), passes * mass.radius(hole.isLoose()));
        ShotPebble pebble = new ShotPebble(level, shooter, new ItemStack(ModItems.COMPOUND_PEBBLE.get()), speed, false);
        pebble.shootFrom(hole.middle().add(-FROM, 0, 0), way(speed, turned));
        int before = exotic(level, hole);
        level.addFreshEntity(pebble);
        for (int tick = 0; tick < 60 && !pebble.isRemoved(); tick++) {
            pebble.tick();
        }
        double grew = mass.size() - size;
        String which = what + " of " + size + " %, drawn to " + drawn + ", passed at " + passes + " radii: ";
        int got = exotic(level, hole) - before;
        if (meant < 0) {
            helper.assertTrue(grew <= -3 && grew >= -6, which + "it has to split and take 3 to 6 % with it, and the size changed by " + grew);
            helper.assertValueEqual(got, 1, which + "Exotic Matter that got away");
            helper.assertTrue(pebble.isRemoved(), which + "its other half is still there");
            helper.assertTrue(Math.abs(mass.splitsAt(random) - SPLITS) >= 0.8 - 1.0e-9, which + "the next one splits at " + mass.splitsAt(random) + ", which is where this one did");
        } else {
            helper.assertTrue(Math.abs(grew - meant) < 1.0e-6, which + "the size changed by " + grew + " and not by " + meant);
            helper.assertValueEqual(got, 0, which + "Exotic Matter that got away");
            helper.assertValueEqual(mass.splitsAt(random), SPLITS, which + "where the next one splits");
            helper.assertValueEqual(pebble.isRemoved(), meant > 0, which + "the pebble is gone");
        }
        List<SynchedEntityData.DataValue<?>> told = pebble.getEntityData().getNonDefaultValues();
        helper.assertTrue(told.stream().allMatch(value -> value.value() instanceof ItemStack || value.value() instanceof Boolean), which + "a client is told " + told);
        pebble.discard();
    }

    private static int exotic(ServerLevel level, Hole hole) {
        return level.getEntitiesOfClass(ItemEntity.class, AABB.ofSize(hole.middle(), 12, 12, 12), there -> there.getItem().is(ModItems.EXOTIC_MATTER.get())).size();
    }

    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "pebbles_loose")
    public static void aPebbleIsEatenSplitsOrFliesOnPastALooseHole(GameTestHelper helper) {
        Place place = Place.at(helper, -82_000, -80_000);
        BlackHoleEntity hole = HoleRigs.born(helper, place, null);
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    shootAt(helper, hole, LogicPadTests.testPlayer(helper, "ag-shoots-loose"), "a loose hole");
                    place.clear(helper.getLevel());
                })
                .thenSucceed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "pebbles_caged")
    public static void aPebbleIsEatenSplitsOrFliesOnPastAHoleInACell(GameTestHelper helper) {
        Place place = Place.at(helper, -82_000, -80_100);
        HoleRigs.close(helper, place, 30, FRONT);
        helper.startSequence()
                .thenExecuteAfter(HoleRigs.CLOSED, () -> {
                    shootAt(helper, HoleRigs.cell(helper.getLevel(), place, FRONT), LogicPadTests.testPlayer(helper, "ag-shoots-caged"), "a hole in a cell");
                    place.clear(helper.getLevel());
                })
                .thenSucceed();
    }

    /** From wherever it was shot, steeply down and steeply up as well: the half that gets away lies outside of the cell, where somebody gets at it. */
    @GameTest(template = EMPTY, timeoutTicks = 300, batch = "pebbles_from_above")
    public static void whatSplitsOffLeavesTheCell(GameTestHelper helper) {
        Place place = Place.at(helper, -82_000, -80_200);
        ServerLevel level = helper.getLevel();
        BlockPos.betweenClosed(place.middle().offset(-15, -3, -15), place.middle().offset(15, -3, 15)).forEach(pos -> level.setBlock(pos, Blocks.STONE.defaultBlockState(), HoleRigs.QUIETLY));
        ServerPlayer shooter = LogicPadTests.testPlayer(helper, "ag-shoots-steeply");
        HoleRigs.close(helper, place, 60, FRONT);
        AABB box = new AABB(place.middle()).inflate(2);
        int[] shots = new int[1];
        helper.startSequence()
                .thenExecuteAfter(HoleRigs.CLOSED, () -> {
                    Hole hole = HoleRigs.cell(level, place, FRONT);
                    for (Vec3 from : new Vec3[] {new Vec3(0, 6, 0), new Vec3(0.6, 5, 0), new Vec3(-3, 4, 1), new Vec3(-5, 0, 0), new Vec3(-4, -1.2, 0), new Vec3(2.4, -1.4, 2.4)}) {
                        hole.mass().resize(60);
                        // Wide enough that whatever passes near splits, so the one thing that counts is where it was going.
                        hole.mass().splitAt(2.9);
                        double speed = PebbleFlight.speed(1);
                        Vec3 to = from.scale(-1);
                        Vec3 beside = to.cross(Math.abs(to.y) > Math.abs(to.x) ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
                        for (double off = 0.3; off < 1; off += 0.02) {
                            double before = hole.mass().size();
                            ShotPebble pebble = new ShotPebble(level, shooter, new ItemStack(ModItems.COMPOUND_PEBBLE.get()), speed, true);
                            pebble.shootFrom(hole.middle().add(from), to.add(beside.scale(off)).normalize().scale(speed));
                            for (int tick = 0; tick < 12 && !pebble.isRemoved(); tick++) {
                                pebble.tick();
                            }
                            pebble.discard();
                            if (hole.mass().size() < before) {
                                shots[0]++;
                                break;
                            }
                        }
                    }
                    helper.assertValueEqual(shots[0], 6, "the rig: shots that split");
                })
                .thenExecuteAfter(60, () -> {
                    List<ItemEntity> lying = level.getEntitiesOfClass(ItemEntity.class, place.around(16), there -> there.getItem().is(ModItems.EXOTIC_MATTER.get()));
                    helper.assertValueEqual(HoleRigs.count(lying), 6, "Exotic Matter that lies there");
                    lying.forEach(item -> helper.assertFalse(box.inflate(0.1).intersects(item.getBoundingBox()),
                            "Exotic Matter lies in the cell, at " + item.position().subtract(place.middle().getCenter())));
                    place.clear(level);
                })
                .thenSucceed();
    }

    /** The next place is never one that the same shot hits for sure, always one that there is, and is kept by a save and by everything but a hit. */
    @GameTest(template = EMPTY)
    public static void theSplittingPlaceMovesAfterEveryHit(GameTestHelper helper) {
        RandomSource random = RandomSource.create(3);
        HoleMass mass = new HoleMass(50);
        double least = 9;
        double most = 0;
        for (int hit = 0; hit < 2000; hit++) {
            double was = mass.splitsAt(random);
            mass.feed(1);
            mass.fade(5);
            mass.swallow();
            helper.assertValueEqual(mass.splitsAt(random), was, "where it splits after it was fed");
            mass = HoleMass.load(mass.save(random));
            helper.assertValueEqual(mass.splitsAt(random), was, "where it splits after a save");
            mass.moveSplit(random);
            double is = mass.splitsAt(random);
            helper.assertTrue(Math.abs(is - was) >= 0.8 - 1.0e-9, "after a hit at " + was + " the next place is " + is);
            helper.assertTrue(is >= 2.8 && is <= 6, "a place outside of where they are: " + is);
            least = Math.min(least, is);
            most = Math.max(most, is);
        }
        helper.assertTrue(least < 2.85 && most > 5.95, "it only ever splits between " + least + " and " + most);
        helper.succeed();
    }

    /** Flint is there to practice: it bends and falls in like a pebble, counts as one thing, and never splits. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "flint_past_a_hole")
    public static void flintNeverSplits(GameTestHelper helper) {
        Place place = Place.at(helper, -82_000, -80_300);
        ServerLevel level = helper.getLevel();
        HoleRigs.close(helper, place, 30, FRONT);
        helper.startSequence()
                .thenExecuteAfter(HoleRigs.CLOSED, () -> {
                    Hole hole = HoleRigs.cell(level, place, FRONT);
                    double radius = hole.mass().radius(false);
                    for (double passes : new double[] {SPLITS, 1.5}) {
                        hole.mass().resize(30);
                        hole.mass().splitAt(SPLITS);
                        ShotPebble flint = new ShotPebble(level, LogicPadTests.testPlayer(helper, "ag-shoots-flint"), new ItemStack(Items.FLINT), 1.6, false);
                        flint.shootFrom(hole.middle().add(-FROM, 0, 0), way(1.6, turned(1.6, radius, passes * radius)));
                        for (int tick = 0; tick < 60 && !flint.isRemoved(); tick++) {
                            flint.tick();
                        }
                        helper.assertTrue(Math.abs(hole.mass().size() - (passes == SPLITS ? 30 : 30.02)) < 1.0e-9, "a Flint that passed at " + passes + " radii made the hole " + hole.mass().size());
                        helper.assertValueEqual(flint.isRemoved(), passes != SPLITS, "a Flint that passed at " + passes + " radii is gone");
                        helper.assertValueEqual(exotic(level, hole), 0, "Exotic Matter out of a Flint");
                        flint.discard();
                    }
                    place.clear(level);
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the slingshot in the hand

    private static ShotPebble draw(GameTestHelper helper, ServerPlayer player, int ticks) {
        ServerLevel level = helper.getLevel();
        ItemStack slingshot = player.getMainHandItem();
        AABB near = player.getBoundingBox().inflate(4);
        helper.assertValueEqual(slingshot.use(level, player, InteractionHand.MAIN_HAND).getResult(), InteractionResult.CONSUME, "drawing it");
        slingshot.releaseUsing(level, player, slingshot.getUseDuration(player) - ticks);
        player.stopUsingItem();
        List<ShotPebble> flying = level.getEntitiesOfClass(ShotPebble.class, near);
        helper.assertTrue(flying.size() <= 1, "shot at once: " + flying.size());
        return flying.isEmpty() ? null : flying.getFirst();
    }

    private static int lying(GameTestHelper helper, Item item) {
        return helper.getEntities(EntityType.ITEM).stream().filter(there -> there.getItem().is(item)).mapToInt(there -> there.getItem().getCount()).sum();
    }

    /** One shot is one pebble out of the hand or the bag, and one that hits nothing of a hole lies where it came down: none is lost, none is made. */
    @GameTest(template = PLATFORM, timeoutTicks = 300, batch = "slingshot")
    public static void everyPebbleShotLiesSomewhere(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper, "ag-slingshot");
        player.setGameMode(GameType.SURVIVAL);
        Vec3 stands = helper.absoluteVec(new Vec3(2, 2, 2.5));
        Vec3 to = helper.absoluteVec(new Vec3(5.5, 2, 2.5)).subtract(stands);
        player.moveTo(stands.x, stands.y, stands.z, (float) Math.toDegrees(Math.atan2(-to.x, to.z)), 50);
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.SLINGSHOT.toStack());
        helper.assertValueEqual(player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND).getResult(), InteractionResult.FAIL, "drawing it with nothing to shoot");
        ItemStack named = new ItemStack(ModItems.COMPOUND_PEBBLE.get(), 3);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Lucky"));
        player.getInventory().setItem(20, named);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.FLINT, 1));
        helper.assertTrue(draw(helper, player, 1) == null, "let go at once it shoots");
        helper.assertValueEqual(player.getOffhandItem().getCount(), 1, "Flint after it was let go at once");
        ShotPebble flint = draw(helper, player, 20);
        helper.assertTrue(flint != null && flint.getItem().is(Items.FLINT) && player.getOffhandItem().isEmpty(), "what is in the other hand is not shot first");
        helper.assertTrue(Math.abs(flint.getDeltaMovement().length() - 1.6) < 1.0e-4 && flint.getDeltaMovement().normalize().dot(player.getLookAngle()) > 0.9999,
                "a full draw shoots with " + flint.getDeltaMovement().length() + " where " + player.getLookAngle() + " is looked at");
        flint.tick();
        helper.startSequence()
                .thenExecuteAfter(4, () -> {
                    ShotPebble pebble = draw(helper, player, 10);
                    helper.assertTrue(pebble != null && Component.literal("Lucky").equals(pebble.getItem().get(DataComponents.CUSTOM_NAME)), "the pebble lost its name");
                    helper.assertTrue(Math.abs(pebble.getDeltaMovement().length() - 1.05) < 1.0e-4, "half a draw shoots with " + pebble.getDeltaMovement().length());
                    helper.assertValueEqual(player.getInventory().getItem(20).getCount(), 2, "pebbles left in the bag");
                    CompoundTag tag = new CompoundTag();
                    helper.assertTrue(pebble.save(tag), "it is not saved");
                    pebble.discard();
                    helper.getLevel().addFreshEntity(EntityType.loadEntityRecursive(tag, helper.getLevel(), loaded -> loaded));
                })
                .thenWaitUntil(() -> {
                    helper.assertValueEqual(lying(helper, Items.FLINT), 1, "Flint that lies there");
                    helper.assertValueEqual(lying(helper, ModItems.COMPOUND_PEBBLE.get()), 1, "pebbles that lie there");
                    helper.assertTrue(helper.getEntities(ModEntities.SHOT_PEBBLE.get()).isEmpty(), "one is still in the air");
                })
                .thenExecute(() -> {
                    helper.getEntities(EntityType.ITEM).forEach(there -> helper.assertTrue(there.getItem().is(Items.FLINT) || there.getItem().has(DataComponents.CUSTOM_NAME), "the pebble that lies there lost its name"));
                    // Somebody who uses nothing up leaves nothing behind either, with a pebble in the bag and with none.
                    player.setGameMode(GameType.CREATIVE);
                    helper.assertTrue(draw(helper, player, 20) != null, "in creative it does not shoot");
                    helper.assertValueEqual(player.getInventory().getItem(20).getCount(), 2, "pebbles left in the bag in creative");
                })
                .thenExecuteAfter(6, () -> {
                    player.getInventory().setItem(20, ItemStack.EMPTY);
                    helper.assertTrue(draw(helper, player, 20) != null, "in creative without a pebble it does not shoot");
                })
                .thenExecuteAfter(20, () -> {
                    helper.assertTrue(helper.getEntities(ModEntities.SHOT_PEBBLE.get()).isEmpty(), "one shot in creative is still in the air");
                    helper.assertValueEqual(lying(helper, ModItems.COMPOUND_PEBBLE.get()), 1, "pebbles that lie there after two shots in creative");
                })
                .thenSucceed();
    }

    /** It hurts nobody: a pebble that hits a pig falls down in front of it. */
    @GameTest(template = PLATFORM, timeoutTicks = 100)
    public static void aPebbleHurtsNobody(GameTestHelper helper) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(3, 2, 2));
        float health = pig.getHealth();
        ShotPebble pebble = new ShotPebble(helper.getLevel(), LogicPadTests.testPlayer(helper, "ag-shoots-a-pig"), new ItemStack(ModItems.COMPOUND_PEBBLE.get()), 1, false);
        Vec3 from = helper.absoluteVec(new Vec3(1, 2.5, 2.5));
        pebble.shootFrom(from, pig.getBoundingBox().getCenter().subtract(from).normalize().scale(1.6));
        helper.getLevel().addFreshEntity(pebble);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(pebble.isRemoved(), "it is still flying"))
                .thenExecuteAfter(1, () -> {
                    helper.assertValueEqual(lying(helper, ModItems.COMPOUND_PEBBLE.get()), 1, "pebbles that lie there");
                    helper.assertValueEqual(pig.getHealth(), health, "the health of the pig");
                })
                .thenSucceed();
    }

    /** Every shot is one somebody took: a dispenser throws the pebble out like any other item. */
    @GameTest(template = PLATFORM, timeoutTicks = 100)
    public static void noDispenserShootsAPebble(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 2, 2);
        for (Item item : List.of(ModItems.COMPOUND_PEBBLE.get(), ModItems.SLINGSHOT.get())) {
            helper.setBlock(at, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.EAST));
            DispenserBlockEntity dispenser = helper.getBlockEntity(at);
            dispenser.setItem(0, new ItemStack(item));
            helper.getBlockState(at).tick(helper.getLevel(), helper.absolutePos(at), helper.getLevel().random);
            helper.assertTrue(dispenser.getItem(0).isEmpty(), "it kept the " + item);
            helper.assertValueEqual(lying(helper, item), 1, item + " thrown out");
            helper.assertTrue(helper.getEntities(ModEntities.SHOT_PEBBLE.get()).isEmpty(), "it shoots the " + item);
        }
        helper.succeed();
    }

    /** One that is under way when the world is saved goes on as it was, and what it had decided stays decided. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "pebble_saved")
    public static void aPebbleOutOfASaveFliesOn(GameTestHelper helper) {
        Place place = Place.at(helper, -82_000, -80_400);
        ServerLevel level = helper.getLevel();
        HoleRigs.close(helper, place, 30, FRONT);
        helper.startSequence()
                .thenExecuteAfter(HoleRigs.CLOSED, () -> {
                    Hole hole = HoleRigs.cell(level, place, FRONT);
                    double radius = hole.mass().radius(false);
                    Vec3 way = way(1, turned(1, radius, SPLITS * radius));
                    for (int saved = 1; saved < 16; saved++) {
                        hole.mass().resize(30);
                        hole.mass().splitAt(SPLITS);
                        ShotPebble pebble = new ShotPebble(level, LogicPadTests.testPlayer(helper, "ag-shoots-saved"), new ItemStack(ModItems.COMPOUND_PEBBLE.get()), 1, false);
                        pebble.shootFrom(hole.middle().add(-FROM, 0, 0), way);
                        for (int tick = 0; tick < 60 && !pebble.isRemoved(); tick++) {
                            if (tick == saved) {
                                CompoundTag tag = new CompoundTag();
                                helper.assertTrue(pebble.save(tag), "it is not saved");
                                pebble.discard();
                                pebble = (ShotPebble) EntityType.loadEntityRecursive(tag, level, loaded -> loaded);
                            }
                            pebble.tick();
                        }
                        helper.assertTrue(pebble.isRemoved(), "saved after " + saved + " ticks it is still there");
                        helper.assertTrue(hole.mass().size() <= 27 && hole.mass().size() >= 24, "saved after " + saved + " ticks it made the hole " + hole.mass().size());
                    }
                    place.clear(level);
                })
                .thenSucceed();
    }

    /** What the disk may say of one is anything: it loads, flies, and comes down. */
    @GameTest(template = EMPTY)
    public static void aDamagedPebbleStillFlies(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ShotPebble whole = new ShotPebble(level, LogicPadTests.testPlayer(helper, "ag-shoots-damaged"), new ItemStack(ModItems.COMPOUND_PEBBLE.get()), 1, false);
        for (double nearest : new double[] {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, -7, 1.0e300}) {
            CompoundTag tag = new CompoundTag();
            whole.save(tag);
            tag.putDouble("Nearest", nearest);
            tag.remove("Shot");
            ShotPebble loaded = (ShotPebble) EntityType.loadEntityRecursive(tag, level, there -> there);
            helper.assertTrue(loaded != null && loaded.getItem().is(ModItems.COMPOUND_PEBBLE.get()) && loaded.getItem().getCount() == 1, "it came back as " + loaded);
            loaded.tick();
            helper.assertTrue(Double.isFinite(loaded.position().length()), "it is at " + loaded.position());
        }
        helper.succeed();
    }
}
