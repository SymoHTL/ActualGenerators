package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.HoleRigs.Place;
import dev.symo.actualgenerators.hole.BlackHoleEntity;
import dev.symo.actualgenerators.hole.BlackHoles;
import dev.symo.actualgenerators.hole.CellShape;
import dev.symo.actualgenerators.hole.Hole;
import dev.symo.actualgenerators.hole.HoleMass;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import static dev.symo.actualgenerators.datagen.ModGameTestStructureProvider.EMPTY;

/** What a black hole gets to eat, and what comes of it: for itself, for whoever died in it, and for a cell that stands in its way. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class HoleMealTests {
    private static final Direction FRONT = Direction.NORTH;

    private HoleMealTests() {
    }

    /**
     * The largest there is swallows 25 things a tick, more than anybody throws: it is gone after 256 things all the same, thrown to it or laid
     * into its reach, and not after fewer.
     */
    @GameTest(template = EMPTY, timeoutTicks = 1000, batch = "hole_overfed")
    public static void theLargestHoleIsGoneOnceItIsFedOn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GameTestSequence sequence = helper.startSequence();
        for (boolean laid : new boolean[]{false, true}) {
            String how = laid ? "blocks laid beside it: " : "stacks thrown to it: ";
            Place place = Place.at(helper, -83_000, laid ? -80_100 : -80_000);
            BlackHoleEntity hole = HoleRigs.born(helper, place, null);
            hole.mass().resize(HoleMass.LARGEST);
            // So old that no shell is left for it to eat, or what is laid there would be its own find.
            sequence.thenWaitUntil(() -> helper.assertValueEqual(hole.reach(), HoleRigs.REACH, "blocks it eats from its middle"));
            for (int stack = 0; stack < 4; stack++) {
                sequence.thenExecute(() -> feed(level, hole, laid, 62))
                        .thenExecuteAfter(4, () -> helper.assertFalse(hole.isRemoved(), how + "gone before it had 256"));
            }
            sequence.thenExecute(() -> feed(level, hole, laid, 64))
                    .thenExecuteAfter(4, () -> {
                        helper.assertTrue(hole.isRemoved(), how + "still there after 312");
                        place.clear(level);
                    });
        }
        sequence.thenSucceed();
    }

    /** Sand that comes down once the hole has eaten what held it is nobody feeding it: a hole in a desert does not end by itself. */
    @GameTest(template = EMPTY, timeoutTicks = 1000, batch = "hole_sand")
    public static void sandThatFallsInDoesNotEndALargestHole(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Place place = Place.at(helper, -83_000, -80_300);
        BlackHoleEntity hole = HoleRigs.born(helper, place, null);
        hole.mass().resize(HoleMass.LARGEST);
        GameTestSequence sequence = helper.startSequence();
        int[] grains = {0};
        for (int round = 0; round < 10; round++) {
            sequence.thenExecuteAfter(4, () -> {
                for (int grain = 0; grain < 40; grain++) {
                    FallingBlockEntity sand = FallingBlockEntity.fall(level, BlockPos.containing(hole.middle()), Blocks.SAND.defaultBlockState());
                    grains[0] += sand.isAddedToLevel() ? 1 : 0;
                }
            });
        }
        sequence.thenExecuteAfter(4, () -> {
            helper.assertValueEqual(grains[0], 400, "the rig: grains that fell");
            helper.assertFalse(hole.isRemoved(), "400 grains of sand that fell in ended it");
            helper.assertValueEqual(level.getEntitiesOfClass(FallingBlockEntity.class, place.around(3)).size(), 0, "grains it has not eaten");
            hole.discard();
            place.clear(level);
        }).thenSucceed();
    }

    private static void feed(ServerLevel level, BlackHoleEntity hole, boolean laid, int things) {
        if (!laid) {
            Vec3 at = hole.middle();
            level.addFreshEntity(new ItemEntity(level, at.x, at.y, at.z, new ItemStack(Items.DIRT, things), 0, 0, 0));
            return;
        }
        BlockPos corner = BlockPos.containing(hole.middle()).offset(4, -2, -4);
        for (int at = 0; at < things; at++) {
            level.setBlockAndUpdate(corner.offset(at / 64, at / 8 % 8, at % 8), Blocks.DIRT.defaultBlockState());
        }
    }

    /** What it had no room for stays with it over a save, and is forgotten once a pebble made it smaller: then there is room again. */
    @GameTest(template = EMPTY)
    public static void whatALargestHoleHasNoRoomForStaysWithIt(GameTestHelper helper) {
        RandomSource random = helper.getLevel().random;
        HoleMass mass = new HoleMass(99);
        mass.throwIn(50);
        mass.throwIn(250);
        helper.assertTrue(mass.size() == HoleMass.LARGEST && !mass.ateTooFast(), "it had room for 50 and then took 250");
        HoleMass read = HoleMass.load(mass.save(random));
        read.throwIn(10);
        helper.assertTrue(read.ateTooFast(), "over a save it forgot what it had no room for");
        mass.resize(95);
        mass.resize(HoleMass.LARGEST);
        mass.throwIn(250);
        helper.assertFalse(mass.ateTooFast(), "it was smaller in between and still has on it what it had no room for");
        helper.succeed();
    }

    /** What dies in a hole was killed by the hole: nobody gets the kill who hit it a moment before. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "hole_kills")
    public static void aKillOfAHoleIsNobodys(GameTestHelper helper) {
        Place place = Place.at(helper, -83_000, -80_200);
        ServerLevel level = helper.getLevel();
        BlackHoleEntity hole = HoleRigs.born(helper, place, UUID.randomUUID());
        ServerPlayer hunter = LogicPadTests.testPlayer(helper, "ag-hole-hunter");
        Zombie zombie = EntityType.ZOMBIE.create(level);
        zombie.moveTo(hole.middle().x - 1, hole.middle().y - 1, hole.middle().z, 0, 0);
        zombie.setPersistenceRequired();
        level.addFreshEntity(zombie);
        zombie.hurt(level.damageSources().playerAttack(hunter), 1);
        helper.assertTrue(zombie.getKillCredit() == hunter, "the rig: whoever hit it has the kill if it dies now");
        List<String> credited = new ArrayList<>();
        Consumer<LivingDeathEvent> listener = event -> {
            if (event.getEntity() == zombie) {
                credited.add(zombie.getKillCredit() == null ? "nobody" : zombie.getKillCredit().getScoreboardName());
            }
        };
        NeoForge.EVENT_BUS.addListener(LivingDeathEvent.class, listener);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(zombie.isDeadOrDying(), "the zombie is alive"))
                .thenExecute(() -> {
                    NeoForge.EVENT_BUS.unregister(listener);
                    helper.assertValueEqual(credited, List.of("nobody"), "who has the kill as it dies");
                    hole.discard();
                    zombie.discard();
                    place.chunk().letGo();
                })
                .thenSucceed();
    }

    /**
     * Another hole that gets to the controller of a cell before any other block of it: the hole in that cell is loose, as large as it was, and
     * a cell without one lies there as the item it is.
     */
    @GameTest(template = EMPTY, timeoutTicks = 600, batch = "hole_beside_a_cell")
    public static void aHoleThatEatsACellsControllerLetsOutWhatIsInIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GameTestSequence sequence = helper.startSequence();
        for (boolean empty : new boolean[]{false, true}) {
            Place place = Place.at(helper, -83_000, empty ? -80_400 : -80_300);
            BlockPos middle = place.middle();
            BlockPos controller = CellShape.controller(middle, FRONT);
            BlackHoleEntity[] other = new BlackHoleEntity[1];
            sequence.thenExecute(() -> HoleRigs.close(helper, place, 40, FRONT, HoleRigs.named()))
                    .thenExecuteAfter(HoleRigs.CLOSED, () -> {
                        if (empty) {
                            HoleRigs.cell(level, place, FRONT).mass().resize(1);
                        }
                    })
                    .thenExecuteAfter(4, () -> {
                        helper.assertTrue(HoleRigs.cell(level, place, FRONT).holdsOne() != empty, "the rig: a cell " + (empty ? "without" : "with") + " a hole");
                        // Six blocks straight in front of it: nothing else of the cell is as near.
                        other[0] = BlackHoles.born(level, controller.relative(FRONT, 6).getCenter(), new BoundingBox(controller), null);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(level.getBlockState(controller).isAir(), "the controller still stands"))
                    .thenExecuteAfter(4, () -> {
                        if (empty) {
                            List<ItemEntity> lying = HoleRigs.lying(level, place, ModItems.CONTAINMENT_CELL.get());
                            helper.assertValueEqual(HoleRigs.count(lying), 1, "cells that lie there");
                            helper.assertTrue(ItemStack.matches(lying.getFirst().getItem(), HoleRigs.named()), "the cell that lies there has lost its name");
                        } else {
                            Hole loose = BlackHoles.nearest(level, middle.getCenter(), 1);
                            helper.assertTrue(loose instanceof BlackHoleEntity, "where the cell was there is " + loose);
                            helper.assertTrue(loose.mass().size() > 39.9, "what got out is " + loose.mass().size() + " large");
                        }
                        level.getEntitiesOfClass(Entity.class, place.around(HoleRigs.REACH + 12), there -> there instanceof BlackHoleEntity).forEach(Entity::discard);
                        place.clear(level);
                    });
        }
        sequence.thenSucceed();
    }

    /** A cell that did not close is its user's again, but one who is dead by now carries nothing: it lies there. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "cell_of_the_dead")
    public static void aCellIsNotGivenToTheDead(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GameTestSequence sequence = helper.startSequence();
        for (boolean dead : new boolean[]{false, true}) {
            Place place = Place.at(helper, -83_000, dead ? -80_600 : -80_500);
            ServerPlayer user = LogicPadTests.testPlayer(helper, dead ? "ag-cell-dead" : "ag-cell-alive");
            user.setGameMode(GameType.SURVIVAL);
            user.getInventory().clearContent();
            BuildersToolTests.knownToTheServer(helper, user);
            BlackHoleEntity hole = HoleRigs.born(helper, place, UUID.randomUUID());
            hole.mass().resize(30);
            sequence.thenExecute(() -> {
                        hole.caughtBy(user.getUUID(), FRONT, HoleRigs.named());
                        level.setBlock(place.middle().offset(2, 2, 2), Blocks.BEDROCK.defaultBlockState(), HoleRigs.QUIETLY);
                        user.setHealth(dead ? 0 : 20);
                    })
                    .thenExecuteAfter(HoleRigs.CLOSED, () -> {
                        helper.assertTrue(!hole.isRemoved() && !hole.isBeingCaught(), "the rig: the cell closed");
                        int lying = HoleRigs.count(HoleRigs.lying(level, place, ModItems.CONTAINMENT_CELL.get()));
                        int carried = user.getInventory().countItem(ModItems.CONTAINMENT_CELL.get());
                        helper.assertTrue(lying == (dead ? 1 : 0) && carried == (dead ? 0 : 1),
                                (dead ? "a dead" : "a living") + " player's cell: " + lying + " lie there and " + carried + " are carried");
                        user.getInventory().clearContent();
                        hole.discard();
                        place.clear(level);
                    });
        }
        sequence.thenSucceed();
    }

    /** A force field sounds like one, whatever is done to it, and never like a stone. */
    @GameTest(template = EMPTY)
    public static void aForceFieldSoundsLikeOne(GameTestHelper helper) {
        SoundType sound = ModBlocks.CONTAINMENT_FIELD.get().defaultBlockState().getSoundType();
        for (SoundEvent event : List.of(sound.getStepSound(), sound.getHitSound(), sound.getFallSound(), sound.getPlaceSound(), sound.getBreakSound())) {
            helper.assertValueEqual(event.getLocation(), ModSounds.CELL_PASSES.getId(), "what a force field sounds like");
        }
        helper.succeed();
    }
}
