package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.HoleRigs.Place;
import dev.symo.actualgenerators.hole.BlackHoleEntity;
import dev.symo.actualgenerators.hole.BlackHoles;
import dev.symo.actualgenerators.hole.CellShape;
import dev.symo.actualgenerators.hole.HoleFare;
import dev.symo.actualgenerators.hole.HoleLook;
import dev.symo.actualgenerators.hole.HoleMass;
import dev.symo.actualgenerators.hole.Shell;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModEntities;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static dev.symo.actualgenerators.datagen.ModGameTestStructureProvider.EMPTY;

/** What a black hole that nothing holds does. Each in a chunk of its own, far from every other test: it would eat them. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class BlackHoleTests {
    private BlackHoleTests() {
    }

    /**
     * With rock all round, more comes every tick than it can swallow: it is gone before it ate all it can reach. Worked out beforehand with
     * the numbers alone: 345 ticks, in its eleventh block, after 4,922 blocks and the 125 it began with.
     */
    @GameTest(template = EMPTY, timeoutTicks = 800, batch = "hole_in_rock")
    public static void aHoleInRockAllRoundEatsTooFastAndIsGone(GameTestHelper helper) {
        Place place = Place.at(helper, -80_000, -80_000);
        ServerLevel level = helper.getLevel();
        place.fill(level, pos -> true);
        int before = place.left(level);
        BlackHoleEntity hole = HoleRigs.born(helper, place, null);
        int box = before - place.left(level);
        long since = level.getGameTime();
        int[] reached = new int[1];
        helper.assertValueEqual(box, 125, "blocks gone at once where it begins");
        helper.startSequence()
                .thenWaitUntil(() -> {
                    reached[0] = Math.max(reached[0], hole.reach());
                    helper.assertTrue(hole.isRemoved(), "it is still there");
                })
                .thenExecute(() -> {
                    long ticks = level.getGameTime() - since;
                    int eaten = before - box - place.left(level);
                    helper.assertTrue(Math.abs(ticks - 345) <= 3, "ticks until it was gone: " + ticks);
                    helper.assertValueEqual(reached[0], HoleRigs.REACH - 1, "shells it had eaten all of");
                    helper.assertTrue(Math.abs(eaten - 4922) <= 100, "blocks it ate: " + eaten);
                    helper.assertTrue(BlackHoles.in(level).stream().noneMatch(other -> other == hole), "it is still on the list of those that are there");
                    place.chunk().letGo();
                })
                .thenSucceed();
    }

    /** With rock below and air above it has time: it eats all it can reach, stays, and eats what gets there afterwards. */
    @GameTest(template = EMPTY, timeoutTicks = 1200, batch = "hole_on_ground")
    public static void aHoleOnTheGroundStaysAndEatsWhatGetsThere(GameTestHelper helper) {
        Place place = Place.at(helper, -80_000, -80_100);
        ServerLevel level = helper.getLevel();
        place.fill(level, pos -> pos.getY() < place.middle().getY());
        BlackHoleEntity hole = HoleRigs.born(helper, place, null);
        BlockPos later = place.middle().offset(4, -6, 3);
        BlockPos outside = place.middle().offset(HoleRigs.REACH + 1, 0, 0);
        double[] size = new double[1];
        helper.startSequence()
                .thenIdle(365)
                .thenExecute(() -> {
                    helper.assertFalse(hole.isRemoved(), "it ate no faster than it can swallow and is gone all the same");
                    helper.assertValueEqual(hole.reach(), HoleRigs.REACH, "blocks it eats from its middle");
                    helper.assertTrue(Math.abs(hole.mass().size() - 82) < 2, "its size: " + hole.mass().size());
                    for (BlockPos pos : BlockPos.betweenClosed(place.middle().offset(-HoleRigs.REACH - 2, -HoleRigs.REACH - 2, -HoleRigs.REACH - 2), place.middle().offset(HoleRigs.REACH + 2, 0, HoleRigs.REACH + 2))) {
                        boolean there = !level.getBlockState(pos).isAir();
                        boolean far = Shell.of(place.middle(), pos) > HoleRigs.REACH;
                        boolean corner = Math.max(Math.max(Math.abs(pos.getX() - place.middle().getX()), Math.abs(pos.getY() - place.middle().getY())),
                                Math.abs(pos.getZ() - place.middle().getZ())) <= 2;
                        helper.assertTrue(there == (far && pos.getY() < place.middle().getY() && !corner), (there ? "still stands: " : "gone: ") + pos.subtract(place.middle()));
                    }
                    size[0] = hole.mass().size();
                    level.setBlockAndUpdate(later, Blocks.OAK_LOG.defaultBlockState());
                    level.setBlockAndUpdate(outside, Blocks.OAK_LOG.defaultBlockState());
                })
                .thenExecuteAfter(3, () -> {
                    helper.assertTrue(level.getBlockState(later).isAir(), "a block put into its reach stands there three ticks later");
                    helper.assertTrue(level.getBlockState(outside).is(Blocks.OAK_LOG), "a block beyond its reach is gone");
                    helper.assertTrue(hole.mass().size() > size[0] + 0.01, "what it ate later made it no larger");
                    for (int stack = 0; stack < 14; stack++) {
                        level.addFreshEntity(new ItemEntity(level, hole.middle().x, hole.middle().y, hole.middle().z, new ItemStack(Items.COBBLESTONE, 64), 0, 0, 0));
                    }
                })
                .thenExecuteAfter(3, () -> {
                    helper.assertTrue(hole.isRemoved(), "fourteen stacks at once were not too much");
                    place.chunk().letGo();
                })
                .thenSucceed();
    }

    /**
     * It eats in the name of whoever made it: what that one may not break stays, and so does what nobody can. What it does eat is gone with
     * all that was in it.
     */
    @GameTest(template = EMPTY, timeoutTicks = 800, batch = "hole_by_a_claim")
    public static void aHoleLeavesWhatItsOwnerMayNotBreak(GameTestHelper helper) {
        Place place = Place.at(helper, -80_000, -80_200);
        ServerLevel level = helper.getLevel();
        BlockPos middle = place.middle();
        UUID owner = UUID.randomUUID();
        HoleRigs.Claim claim = new HoleRigs.Claim(pos -> pos.getX() >= middle.getX() + 6 && Math.abs(pos.getX() - middle.getX()) < 40 && Math.abs(pos.getZ() - middle.getZ()) < 40);
        place.fill(level, pos -> pos.getY() < middle.getY());
        BlockPos bedrock = middle.offset(-4, -3, 0);
        BlockPos chest = middle.offset(-5, 0, 0);
        level.setBlock(bedrock, Blocks.BEDROCK.defaultBlockState(), HoleRigs.QUIETLY);
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        ((ChestBlockEntity) level.getBlockEntity(chest)).setItem(3, new ItemStack(Items.DIAMOND, 40));
        BlackHoleEntity hole = HoleRigs.born(helper, place, owner);
        // A block in the claim that is another one each tick, as a machine's or a crop's is.
        BlockPos changes = middle.offset(8, -1, 0);
        int[] most = new int[2];
        helper.startSequence()
                .thenExecuteFor(365, () -> {
                    most[0] = Math.max(most[0], level.getEntitiesOfClass(ItemEntity.class, place.around(HoleRigs.REACH + 1), item -> item.getItem().is(Items.DIAMOND)).size());
                    level.setBlockAndUpdate(changes, (++most[1] & 1) == 0 ? Blocks.STONE.defaultBlockState() : Blocks.DIRT.defaultBlockState());
                })
                .thenExecute(() -> {
                    level.setBlockAndUpdate(changes, Blocks.STONE.defaultBlockState());
                    try {
                        helper.assertFalse(hole.isRemoved(), "the rig: it is still there");
                        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(6, -HoleRigs.REACH, -HoleRigs.REACH), middle.offset(HoleRigs.REACH, -1, HoleRigs.REACH))) {
                            helper.assertTrue(level.getBlockState(pos).is(Blocks.STONE), "ate what its owner may not break: " + pos.subtract(middle));
                        }
                        helper.assertTrue(level.getBlockState(middle.offset(5, -2, 0)).isAir(), "the rig: it eats up to the claim");
                        helper.assertTrue(level.getBlockState(bedrock).is(Blocks.BEDROCK), "ate what cannot be broken");
                        helper.assertTrue(level.getBlockState(chest).isAir(), "the chest still stands");
                        helper.assertValueEqual(most[0], 0, "what was in a chest it ate fell out of it");
                        helper.assertTrue(owner.equals(claim.who), "it asks as somebody else");
                        helper.assertValueEqual(claim.name, "[Black Hole]", "under this name");
                        helper.assertTrue(claim.questions <= claim.asked.size(), "asked " + claim.questions + " times about " + claim.asked.size() + " places");
                    } finally {
                        claim.close();
                    }
                    place.chunk().letGo();
                })
                .thenSucceed();
    }

    /** None may begin where its ball reaches a place its owner may not take blocks from, however small the corner, nor beside another one. */
    @GameTest(template = EMPTY, timeoutTicks = 100, batch = "hole_may_open")
    public static void noHoleOpensBesideAClaimOrBesideAnother(GameTestHelper helper) {
        Place place = Place.at(helper, -80_000, -80_300);
        ServerLevel level = helper.getLevel();
        Vec3 middle = place.middle().getCenter();
        UUID owner = UUID.randomUUID();
        helper.assertValueEqual(HoleRigs.key(BlackHoles.mayOpen(level, middle, owner)), "nothing", "said where nothing is in the way");
        // A claim of whole chunks that only the last two blocks of the ball reach into.
        try (HoleRigs.Claim claim = new HoleRigs.Claim(pos -> pos.getX() >> 4 == (place.middle().getX() >> 4) + 1 && pos.getZ() >> 4 == place.middle().getZ() >> 4)) {
            helper.assertValueEqual(HoleRigs.key(BlackHoles.mayOpen(level, middle, owner)), "message.actualgenerators.black_hole.protected", "said beside a claimed chunk");
            helper.assertValueEqual(claim.questions, 1, "questions after the first no");
            helper.assertTrue(owner.equals(claim.who), "it asks as somebody else");
        }
        try (HoleRigs.Claim nobody = new HoleRigs.Claim(pos -> Shell.of(place.middle(), pos) > HoleRigs.REACH)) {
            helper.assertValueEqual(HoleRigs.key(BlackHoles.mayOpen(level, middle, owner)), "nothing", "said of a claim it does not reach");
            helper.assertValueEqual(nobody.questions, 0, "questions about places it does not reach");
        }
        int[] questions = new int[1];
        Consumer<BlockEvent.BreakEvent> counter = event -> questions[0]++;
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, counter);
        try {
            BlackHoles.mayOpen(level, middle, owner);
        } finally {
            NeoForge.EVENT_BUS.unregister(counter);
        }
        helper.assertTrue(questions[0] >= 30 && questions[0] <= 80, "questions for a whole ball: " + questions[0]);
        BlackHoleEntity other = HoleRigs.born(helper, place, owner);
        helper.assertValueEqual(HoleRigs.key(BlackHoles.mayOpen(level, middle.add(30, 0, 0), owner)), "message.actualgenerators.black_hole.another", "said 30 blocks from another one");
        helper.assertValueEqual(HoleRigs.key(BlackHoles.mayOpen(level, middle.add(0, 34, 0), owner)), "nothing", "said 34 blocks from another one");
        other.discard();
        helper.assertValueEqual(HoleRigs.key(BlackHoles.mayOpen(level, middle.add(30, 0, 0), owner)), "nothing", "said where another one was");
        place.chunk().letGo();
        helper.succeed();
    }

    /** One out of a save goes on where it was, and comes to the same as one that was never away. */
    @GameTest(template = EMPTY, timeoutTicks = 1200, batch = "hole_saved")
    public static void aHoleOutOfASaveGoesOnWhereItWas(GameTestHelper helper) {
        Place place = Place.at(helper, -80_000, -80_400);
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        place.fill(level, pos -> pos.getY() < place.middle().getY());
        int before = place.left(level);
        BlackHoleEntity[] hole = {HoleRigs.born(helper, place, owner)};
        int box = before - place.left(level);
        helper.startSequence()
                .thenExecuteAfter(133, () -> {
                    CompoundTag saved = new CompoundTag();
                    helper.assertTrue(hole[0].save(saved), "the rig: it is saved");
                    double size = hole[0].mass().size();
                    int reach = hole[0].reach();
                    hole[0].discard();
                    hole[0] = (BlackHoleEntity) EntityType.loadEntityRecursive(saved, level, entity -> entity);
                    helper.assertTrue(Math.abs(hole[0].mass().size() - size) < 1.0e-6, "its size out of the save: " + hole[0].mass().size() + " and not " + size);
                    helper.assertValueEqual(hole[0].reach(), reach, "its reach out of the save");
                    helper.assertValueEqual(hole[0].owner(), owner, "whose it is, out of the save");
                    level.addFreshEntity(hole[0]);
                })
                .thenIdle(240)
                .thenExecute(() -> {
                    int eaten = before - box - place.left(level);
                    helper.assertValueEqual(hole[0].reach(), HoleRigs.REACH, "its reach in the end");
                    double size = HoleMass.born().size() + eaten * 0.02;
                    helper.assertTrue(Math.abs(hole[0].mass().size() - size) < 0.05,
                            "it ate " + eaten + " blocks and is " + hole[0].mass().size() + " large and not " + size);
                    // Something got there while nobody was told: it looks at every shell once more after a load.
                    level.setBlock(place.middle().offset(3, 2, 2), Blocks.STONE.defaultBlockState(), HoleRigs.QUIETLY);
                })
                .thenWaitUntil(() -> helper.assertTrue(level.getBlockState(place.middle().offset(3, 2, 2)).isAir(),
                        "what got there without a word while it was away still stands"))
                .thenExecute(() -> {
                    hole[0].discard();
                    place.chunk().letGo();
                })
                .thenSucceed();
    }

    /** It pulls at what is near it and eats it; Exotic Matter it leaves alone, and nobody who plays in creative is hurt. */
    @GameTest(template = EMPTY, timeoutTicks = 400, batch = "hole_pulls")
    public static void aHoleEatsWhatFallsInAndSparesItsOwnMatter(GameTestHelper helper) {
        Place place = Place.at(helper, -80_000, -80_500);
        ServerLevel level = helper.getLevel();
        BlackHoleEntity hole = HoleRigs.born(helper, place, null);
        Vec3 middle = hole.middle();
        ItemEntity near = HoleRigs.floating(level, middle.add(5, 0, 2), new ItemStack(Items.DIAMOND, 7));
        ItemEntity far = HoleRigs.floating(level, middle.add(0, 0, 7), new ItemStack(Items.DIAMOND));
        ItemEntity matter = HoleRigs.floating(level, middle.add(1, 0, 0), new ItemStack(ModItems.EXOTIC_MATTER.get()));
        Zombie zombie = EntityType.ZOMBIE.create(level);
        // What it drops would be eaten too, as one or two things more.
        CompoundTag bare = new CompoundTag();
        bare.putString("DeathLootTable", BuiltInLootTables.EMPTY.location().toString());
        zombie.readAdditionalSaveData(bare);
        zombie.moveTo(middle.x - 4, middle.y, middle.z, 0, 0);
        zombie.setPersistenceRequired();
        level.addFreshEntity(zombie);
        ServerPlayer survivor = HoleRigs.player(helper, "ag-hole-survival", GameType.SURVIVAL, middle);
        ServerPlayer creator = HoleRigs.player(helper, "ag-hole-creative", GameType.CREATIVE, middle);
        ServerPlayer watcher = HoleRigs.player(helper, "ag-hole-spectator", GameType.SPECTATOR, middle);
        double size = hole.mass().size();
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(near.getDeltaMovement().length() > far.getDeltaMovement().length() && far.getDeltaMovement().length() > 0,
                            "it pulls harder the nearer it is: " + near.getDeltaMovement().length() + " and " + far.getDeltaMovement().length());
                    helper.assertTrue(matter.getDeltaMovement().horizontalDistance() == 0, "it pulls at its own matter");
                })
                .thenWaitUntil(() -> helper.assertTrue(survivor.getLastDamageSource() != null, "whoever stands in it is not hurt"))
                .thenExecute(() -> helper.assertValueEqual(survivor.getLastDamageSource().getMsgId(), "actualgenerators.black_hole", "what hurts them"))
                .thenWaitUntil(() -> {
                    helper.assertTrue(near.isRemoved() && far.isRemoved(), "the things it pulls at are not in it yet");
                    helper.assertTrue(zombie.isDeadOrDying(), "the zombie is alive");
                })
                .thenExecute(() -> {
                    helper.assertTrue(Math.abs(hole.mass().size() - size - 8 * 0.02) < 0.01, "eight things made it larger by " + (hole.mass().size() - size));
                    helper.assertTrue(survivor.isDeadOrDying(), "whoever stands in it lives");
                    helper.assertFalse(creator.isDeadOrDying() || watcher.isDeadOrDying(), "it killed who plays in creative, or looks on");
                    helper.assertFalse(matter.isRemoved(), "it ate its own matter");
                    List.of(survivor, creator, watcher).forEach(player -> level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED));
                    hole.discard();
                    place.chunk().letGo();
                })
                .thenSucceed();
    }

    /** Nothing carries it off or puts an end to it but an operator's command, and it stays in the middle of its block. */
    @GameTest(template = EMPTY, timeoutTicks = 100, batch = "hole_stays")
    public static void nothingMovesAHoleAndNothingHurtsIt(GameTestHelper helper) {
        Place place = Place.at(helper, -80_000, -80_600);
        ServerLevel level = helper.getLevel();
        BlackHoleEntity hole = HoleRigs.born(helper, place, null);
        Vec3 at = hole.position();
        helper.assertFalse(hole.hurt(level.damageSources().genericKill(), 1000), "it can be hurt");
        hole.push(3, 3, 3);
        hole.teleportTo(at.x + 5, at.y, at.z);
        helper.assertFalse(hole.teleportTo(level, at.x + 5, at.y, at.z, Set.of(), 0, 0), "it can be teleported");
        Entity boat = EntityType.BOAT.create(level);
        boat.moveTo(at.x + 9, at.y, at.z);
        level.addFreshEntity(boat);
        helper.assertFalse(hole.startRiding(boat), "it can be taken along");
        boat.discard();
        helper.assertTrue(hole.position().equals(at), "it is not where it was: " + hole.position().subtract(at));
        level.explode(null, at.x, at.y, at.z, 6, net.minecraft.world.level.Level.ExplosionInteraction.NONE);
        // A mod that carries things about sets its place without asking.
        hole.setPos(at.x + 2, at.y, at.z);
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    helper.assertFalse(hole.isRemoved(), "it is gone");
                    helper.assertTrue(hole.position().equals(at), "it stays where it was put: " + hole.position().subtract(at));
                    hole.kill();
                    helper.assertTrue(hole.isRemoved(), "an operator cannot take it away");
                    place.chunk().letGo();
                })
                .thenSucceed();
    }

    /**
     * Every block there is that nobody can break, that the game or a pack lists as not to be blown up, or that no blast gets through: each stands
     * in the reach of a hole, and each stands there afterwards. It is not even asked about, and counts as nothing eaten. Obsidian is eaten.
     * One of another mod that works by itself is only asked about: it may take away what stands beside it, as Oritech's own black hole does.
     */
    @GameTest(template = EMPTY, timeoutTicks = 500, batch = "hole_spares")
    public static void nothingThatIsMeantToStandIsEaten(GameTestHelper helper) {
        Place place = Place.at(helper, -80_000, -80_700);
        ServerLevel level = helper.getLevel();
        List<Block> all = BuiltInRegistries.BLOCK.stream().filter(block -> block.defaultBlockState().getDestroySpeed(level, place.middle()) < 0
                || block.defaultBlockState().is(BlockTags.WITHER_IMMUNE) || block.getExplosionResistance() >= Blocks.BEDROCK.getExplosionResistance()).toList();
        List<Block> meant = all.stream().filter(block -> !(block instanceof EntityBlock)
                || BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE)).toList();
        helper.assertTrue(meant.size() >= 15 && meant.contains(Blocks.REINFORCED_DEEPSLATE) && meant.contains(Blocks.BEDROCK), "the rig: blocks that are meant to stand, " + meant);
        helper.assertValueEqual(all.stream().filter(block -> !HoleFare.isSpared(level, place.middle(), block.defaultBlockState())).toList(), List.of(), "what a hole would eat");
        // Two blocks apart, so that none of them is told of another one that goes.
        List<BlockPos> places = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(place.middle().offset(-8, -8, -8), place.middle().offset(8, 8, 8))) {
            BlockPos from = pos.subtract(place.middle());
            if ((from.getX() & 1) == 0 && (from.getY() & 1) == 0 && (from.getZ() & 1) == 0 && Shell.of(place.middle(), pos) <= 8
                    && Math.max(Math.max(Math.abs(from.getX()), Math.abs(from.getY())), Math.abs(from.getZ())) > 2) {
                places.add(pos.immutable());
            }
        }
        Collections.shuffle(places, new Random(7));
        int obsidian = 20;
        helper.assertTrue(places.size() > meant.size() + obsidian, "the rig: room for " + meant.size() + " blocks, and there is for " + places.size());
        for (int at = 0; at < meant.size(); at++) {
            level.setBlock(places.get(at), meant.get(at).defaultBlockState(), HoleRigs.QUIETLY);
        }
        for (int at = 0; at < obsidian; at++) {
            level.setBlock(places.get(meant.size() + at), Blocks.OBSIDIAN.defaultBlockState(), HoleRigs.QUIETLY);
        }
        // None of the game's is only hard to blow up and nothing else, so one is made so.
        float glued = Blocks.SLIME_BLOCK.getExplosionResistance();
        ObfuscationReflectionHelper.setPrivateValue(BlockBehaviour.class, Blocks.SLIME_BLOCK, Blocks.BEDROCK.getExplosionResistance(), "explosionResistance");
        BlockPos blastProof = places.get(meant.size() + obsidian);
        level.setBlock(blastProof, Blocks.SLIME_BLOCK.defaultBlockState(), HoleRigs.QUIETLY);
        Set<BlockPos> spared = new HashSet<>(places.subList(0, meant.size()));
        spared.add(blastProof);
        int[] asked = new int[1];
        Consumer<BlockEvent.BreakEvent> counter = event -> asked[0] += spared.contains(event.getPos()) ? 1 : 0;
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, counter);
        BlackHoleEntity hole = HoleRigs.born(helper, place, UUID.randomUUID());
        double size = hole.mass().size();
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(hole.reach() >= 9, "it reaches " + hole.reach() + " blocks"))
                .thenExecute(() -> {
                    NeoForge.EVENT_BUS.unregister(counter);
                    ObfuscationReflectionHelper.setPrivateValue(BlockBehaviour.class, Blocks.SLIME_BLOCK, glued, "explosionResistance");
                    helper.assertTrue(level.getBlockState(blastProof).is(Blocks.SLIME_BLOCK), "a hole ate a block as hard to blow up as bedrock");
                    List<String> gone = new ArrayList<>();
                    for (int at = 0; at < meant.size(); at++) {
                        if (!level.getBlockState(places.get(at)).is(meant.get(at))) {
                            gone.add(BuiltInRegistries.BLOCK.getKey(meant.get(at)) + ", and there is " + level.getBlockState(places.get(at)));
                        }
                    }
                    helper.assertTrue(gone.isEmpty(), "a hole ate " + gone);
                    for (int at = 0; at < obsidian; at++) {
                        helper.assertTrue(level.getBlockState(places.get(meant.size() + at)).isAir(), "obsidian is no harder to eat than stone, and it stands");
                    }
                    helper.assertValueEqual(asked[0], 0, "questions to others about blocks it leaves alone anyway");
                    double grew = hole.mass().size() - size;
                    helper.assertTrue(Math.abs(grew - obsidian * 0.02) < 0.01, "it ate " + obsidian + " blocks and grew by " + grew);
                    helper.assertTrue(hole.mass().piled() == 0, "what it left alone is piled up: " + hole.mass().piled());
                    places.forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), HoleRigs.QUIETLY));
                    hole.discard();
                    place.chunk().letGo();
                })
                .thenSucceed();
    }

    /** What a pack or another mod lists among the entities a hole leaves alone: the chest in a minecart, a body that holds its owner's things. */
    @GameTest(template = EMPTY, timeoutTicks = 100, batch = "hole_spares_entities")
    public static void anEntityOfTheTagIsNeitherPulledNorEaten(GameTestHelper helper) {
        Place place = Place.at(helper, -80_000, -80_800);
        ServerLevel level = helper.getLevel();
        BlackHoleEntity hole = HoleRigs.born(helper, place, null);
        Vec3 middle = hole.middle();
        Entity near = EntityType.CHEST_MINECART.create(level);
        Entity far = EntityType.CHEST_MINECART.create(level);
        near.moveTo(middle.x + 0.5, middle.y, middle.z);
        far.moveTo(middle.x + 6, middle.y, middle.z);
        List.of(near, far).forEach(cart -> {
            cart.setNoGravity(true);
            level.addFreshEntity(cart);
        });
        Runnable back = BoxHardeningTests.withTag(BuiltInRegistries.ENTITY_TYPE, ModTags.Entities.BLACK_HOLE_IMMUNE, true, EntityType.CHEST_MINECART.builtInRegistryHolder());
        // A chunk that was only now held shows nobody what is in it for some ticks.
        helper.startSequence()
                .thenIdle(20)
                .thenExecute(() -> {
                    back.run();
                    helper.assertFalse(near.isRemoved(), "it ate an entity that is listed as one to leave alone");
                    helper.assertTrue(near.getDeltaMovement().length() == 0 && far.getDeltaMovement().length() == 0, "it pulls at an entity that is listed as one to leave alone");
                    hole.tick();
                    helper.assertTrue(near.isRemoved() && far.getDeltaMovement().length() > 0, "the rig: off the list it is eaten and pulled at");
                    place.clear(level);
                })
                .thenSucceed();
    }

    /** At the edge of what is loaded it waits with the shell that goes over it, loads nothing, and goes on when the rest is there. */
    @GameTest(template = EMPTY, timeoutTicks = 800, batch = "hole_at_the_edge")
    public static void aHoleAtTheEdgeOfWhatIsLoadedWaits(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HeldChunks chunk = new HeldChunks(helper, -80_000, -80_900);
        chunk.hold(HeldChunks.ALONE);
        BlockPos middle = chunk.at(8, 120, 8);
        BlackHoleEntity hole = BlackHoles.born(level, middle.getCenter(), new BoundingBox(middle), null);
        BlockPos beyond = chunk.at(17, 120, 8);
        // Nothing ticks in a chunk that stands alone, so the test does.
        for (int tick = 0; tick < 400; tick++) {
            hole.tick();
        }
        helper.assertFalse(chunk.isNextThere(), "it loaded the chunk beside it");
        helper.assertValueEqual(hole.reach(), 6, "shells it ate without the chunk beside it");
        chunk.hold(HeldChunks.TICKED);
        level.setBlock(beyond, Blocks.STONE.defaultBlockState(), HoleRigs.QUIETLY);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertValueEqual(hole.reach(), HoleRigs.REACH, "its reach once the rest is there"))
                .thenExecute(() -> {
                    helper.assertTrue(level.getBlockState(beyond).isAir(), "what stood in the chunk beside it still stands");
                    hole.discard();
                    chunk.letGo();
                })
                .thenSucceed();
    }

    /** A machine of many blocks that loses one to a hole is no machine any more, as if somebody had broken it, and nothing of it falls down. */
    @GameTest(template = EMPTY, timeoutTicks = 600, batch = "hole_and_a_furnace")
    public static void aMachineThatLosesAWallToAHoleStandsNoMore(GameTestHelper helper) {
        Place place = Place.at(helper, -80_000, -81_000);
        ServerLevel level = helper.getLevel();
        BlockPos corner = place.chunk().of(13, 119, 7);
        MultiblockRigs.buildBox(helper, corner, ModBlocks.CRUDE_BLAST_FURNACE.get(), 3, 3, 3, pos -> true);
        BlockPos controller = helper.absolutePos(MultiblockRigs.controllerPos(corner, 3));
        List<BlockPos> walls = new ArrayList<>();
        BlockPos.betweenClosed(helper.absolutePos(corner), helper.absolutePos(corner.offset(2, 2, 2))).forEach(pos -> {
            if (!level.getBlockState(pos).isAir()) {
                walls.add(pos.immutable());
            }
        });
        int[] broken = new int[1];
        int[] things = new int[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(level.getBlockEntity(controller) instanceof MultiblockControllerBlockEntity furnace && furnace.isFormed(), "the rig: the furnace stands"))
                .thenExecute(() -> HoleRigs.born(helper, place, null))
                .thenExecuteFor(300, () -> {
                    boolean whole = walls.stream().noneMatch(pos -> level.getBlockState(pos).isAir());
                    broken[0] = whole ? 0 : broken[0] + 1;
                    things[0] = Math.max(things[0], level.getEntitiesOfClass(ItemEntity.class, place.around(24), item -> true).size());
                    if (broken[0] > 2 && level.getBlockEntity(controller) instanceof MultiblockControllerBlockEntity furnace) {
                        helper.assertFalse(furnace.isFormed(), "a wall of it is gone and it stands");
                    }
                })
                .thenExecute(() -> {
                    helper.assertTrue(walls.stream().allMatch(pos -> level.getBlockState(pos).isAir()), "some of it is left");
                    helper.assertValueEqual(things[0], 0, "things that fell out of what it ate");
                    BlackHoles.in(level).stream().filter(hole -> hole instanceof BlackHoleEntity entity && entity.blockPosition().equals(place.middle()))
                            .toList().forEach(hole -> ((BlackHoleEntity) hole).discard());
                    place.chunk().letGo();
                })
                .thenSucceed();
    }

    /** By itself it gets a little smaller, and under a twentieth it is gone. */
    @GameTest(template = EMPTY, timeoutTicks = 100, batch = "hole_fades")
    public static void aHoleThatBecameTooSmallIsGone(GameTestHelper helper) {
        Place place = Place.at(helper, -80_000, -81_100);
        ServerLevel level = helper.getLevel();
        BlackHoleEntity hole = HoleRigs.born(helper, place, null);
        // One in 72,000 ticks: seven of them are less than a hundredth of a hundredth.
        hole.mass().resize(5.0001);
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> helper.assertFalse(hole.isRemoved(), "it is gone while it is still large enough"))
                .thenWaitUntil(() -> helper.assertTrue(hole.isRemoved(), "it is smaller than it can be: " + hole.mass().size()))
                .thenExecute(() -> {
                    helper.assertTrue(BlackHoles.nearest(level, place.middle().getCenter(), 8) == null, "it is still on the list of those that are there");
                    place.chunk().letGo();
                })
                .thenSucceed();
    }

    /** What is drawn of one, in numbers: the disc of one in a cell stays inside, what it eats gets to it, and the shader has the numbers of the plain form. */
    @GameTest(template = EMPTY)
    public static void whatIsDrawnOfAHoleFitsWhereItIs(GameTestHelper helper) {
        HoleMass mass = HoleMass.born();
        for (int size = 5; size <= 100; size += 5) {
            mass.resize(size);
            float radius = (float) mass.radius();
            double[] widest = new double[2];
            HoleLook.flatDisc((x, y, z, red, green, blue, alpha) -> widest[0] = Math.max(widest[0], Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z)))),
                    radius, HoleLook.disc(radius, false), 0);
            helper.assertTrue(widest[0] > 1.5 && widest[0] < 2.5, "the disc of a hole of " + size + " % goes " + widest[0] + " blocks out, and the force field is at 2.5");
            HoleLook.ball((x, y, z, red, green, blue, alpha) -> widest[1] = Math.max(widest[1], Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z)))), radius);
            helper.assertTrue(widest[1] < 1.5, "the ball of a hole of " + size + " % goes " + widest[1] + " blocks out, and the base is at 1.5");
            helper.assertTrue(HoleLook.bends(radius, HoleLook.disc(radius, false)) > widest[0], "the picture of a hole of " + size + " % ends before its disc does");
        }
        double ball = mass.radius();
        for (Vector3f from : List.of(new Vector3f(11, 0, 0), new Vector3f(0, 11, 0), new Vector3f(0, -11, 0), new Vector3f(3, 1, -2), new Vector3f(0, 0, 0), new Vector3f(-6, -6, 6))) {
            HoleLook.Falling way = new HoleLook.Falling(from);
            int ticks = 0;
            while (way.tick(ball)) {
                helper.assertTrue(++ticks < 200, "what it ate at " + from + " is still on its way after 200 ticks, at " + way.at(1));
                helper.assertTrue(way.at(1).length() <= from.length() + 0.1F, "what it ate at " + from + " flies away from it");
            }
        }
        Matrix4f toScreen = new Matrix4f().perspective((float) Math.toRadians(70), 16 / 9.0F, 0.05F, 500);
        float[] area = HoleLook.onScreen(toScreen, new Vector3f(1, 1, -12), 3);
        for (Vector3f side : List.of(new Vector3f(3, 0, 0), new Vector3f(-3, 0, 0), new Vector3f(0, 3, 0), new Vector3f(0, -3, 0), new Vector3f(0, 0, 3))) {
            Vector4f at = toScreen.transform(new Vector4f(new Vector3f(1, 1, -12).add(side), 1));
            helper.assertTrue(at.x / at.w >= area[0] && at.x / at.w <= area[2] && at.y / at.w >= area[1] && at.y / at.w <= area[3], "a side of it is drawn over by nothing: " + side);
        }
        helper.assertTrue(HoleLook.onScreen(toScreen, new Vector3f(0, 0, 12), 3) == null, "one behind the camera is drawn");
        helper.assertTrue(HoleLook.onScreen(toScreen, new Vector3f(40, 0, -12), 3) == null, "one beside the screen is drawn");
        helper.assertTrue(HoleLook.onScreen(toScreen, new Vector3f(0, 0, -1), 3)[2] == 1, "one the camera is in covers the whole screen");

        String shader = partOfTheShader("fsh");
        Matcher axis = Pattern.compile("AXIS = normalize\\(vec3\\(([-0-9.]+), ([-0-9.]+), ([-0-9.]+)\\)\\)").matcher(shader);
        Matcher begins = Pattern.compile("DISC_BEGINS = ([0-9.]+);").matcher(shader);
        helper.assertTrue(axis.find() && begins.find(), "the shader no longer says how its disc lies and where it begins");
        Vector3f lies = new Vector3f(Float.parseFloat(axis.group(1)), Float.parseFloat(axis.group(2)), Float.parseFloat(axis.group(3))).normalize();
        helper.assertTrue(lies.distance(HoleLook.AXIS) < 1.0e-4F && Float.parseFloat(begins.group(1)) == HoleLook.DISC_BEGINS, "the disc of the shader does not lie as the plain one does");
        helper.succeed();
    }

    private static String partOfTheShader(String ending) {
        try (InputStream in = BlackHoleTests.class.getResourceAsStream("/assets/actualgenerators/shaders/core/black_hole." + ending)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException | NullPointerException e) {
            throw new GameTestAssertException("no shader of a black hole: " + e);
        }
    }

    /** A number that the shader asks for and its list does not name is 0 in it, and nobody says so: with 0 for the plane all water before a hole would be gone. */
    @GameTest(template = EMPTY)
    public static void theShaderOfAHoleIsToldAllItAsksFor(GameTestHelper helper) {
        Set<String> asked = new HashSet<>();
        for (String part : List.of("fsh", "vsh")) {
            Matcher uniform = Pattern.compile("(?m)^uniform \\w+ (\\w+);").matcher(partOfTheShader(part));
            while (uniform.find()) {
                asked.add(uniform.group(1));
            }
        }
        Set<String> named = new HashSet<>();
        Matcher name = Pattern.compile("\"name\": \"(\\w+)\"").matcher(partOfTheShader("json"));
        while (name.find()) {
            named.add(name.group(1));
        }
        helper.assertTrue(asked.contains("Plane") && asked.contains("FrameDepth"), "the shader no longer asks for the plane and the depth of the frame: " + asked);
        helper.assertValueEqual(named, asked, "what the list of the shader names, and what the shader asks for");
        helper.succeed();
    }

    /**
     * Water and glass behind a hole are drawn a second time, cut off at the plane through its middle: what lies behind it has the depth it always has, to the last few
     * steps the card can tell apart, and what lies before it is thrown away. In a cell all of the cell lies before the second plane, and hardly more than that.
     */
    @GameTest(template = EMPTY)
    public static void whatLiesBehindAHoleIsCutOffAtItsPlane(GameTestHelper helper) {
        Random random = new Random(7);
        int behind = 0;
        int before = 0;
        for (int round = 0; round < 400; round++) {
            // A view between the narrowest and the widest, from 2 to 32 chunks, with the sway of somebody who walks.
            Matrix4f projection = new Matrix4f().perspective((float) Math.toRadians(30 + random.nextInt(80)), 16 / 9.0F, 0.05F, 128 << random.nextInt(5))
                    .translate(random.nextFloat() * 0.1F - 0.05F, random.nextFloat() * 0.1F - 0.05F, 0).rotateZ(random.nextFloat() * 0.05F);
            Matrix4f view = new Matrix4f().rotateX(random.nextFloat() * 3 - 1.5F).rotateY(random.nextFloat() * 7);
            Matrix4f toScreen = new Matrix4f(projection).mul(view);
            float far = 0.5F + random.nextFloat() * 47;
            Vector3f middle = new Matrix4f(view).invert().transformPosition(new Vector3f(far * (random.nextFloat() - 0.5F), far * (random.nextFloat() - 0.5F), -far));
            float plane = HoleLook.plane(toScreen, middle);
            float back = HoleLook.planeBehindTheCell(toScreen, middle);
            helper.assertTrue(plane > 0 && plane < back && back < 1, "a hole " + far + " blocks away lies at " + plane + ", and its cell ends at " + back);
            for (float[] slice : new float[][]{{plane, 1}, {back, 1}, {plane, back}}) {
                Matrix4f cut = HoleLook.between(projection, slice[0], slice[1]).mul(view);
                for (int i = 0; i < 40; i++) {
                    float deep = far * (float) Math.pow(4, random.nextDouble() * 2 - 1);
                    Vector3f place = new Matrix4f(view).invert().transformPosition(new Vector3f(deep * (random.nextFloat() - 0.5F), deep * (random.nextFloat() - 0.5F), -deep));
                    Vector4f at = toScreen.transform(new Vector4f(place, 1));
                    Vector4f now = cut.transform(new Vector4f(place, 1));
                    double depth = at.z / (double) at.w * 0.5 + 0.5;
                    double drawn = now.z / (double) now.w;
                    if (Math.abs(depth - slice[0]) < 2.0e-6 || Math.abs(depth - slice[1]) < 2.0e-6) {
                        continue;
                    }
                    boolean inside = depth > slice[0] && depth < slice[1];
                    helper.assertTrue(inside == (drawn >= -1 && drawn <= 1), "what lies " + deep + " blocks away is " + (inside ? "cut off" : "drawn")
                            + " between the depths " + slice[0] + " and " + slice[1]);
                    if (inside) {
                        behind++;
                        double gets = slice[0] + (slice[1] - slice[0]) * (drawn * 0.5 + 0.5);
                        helper.assertTrue(Math.abs(gets - depth) < 1.0e-6, "what lies " + deep + " blocks away is drawn at the depth " + gets + " behind a hole, and at " + depth + " else");
                    } else {
                        before++;
                    }
                }
            }
            double deepest = 0;
            for (int corner = 0; corner < 8; corner++) {
                Vector4f at = toScreen.transform(new Vector4f(middle.x + ((corner & 1) == 0 ? -2.5F : 2.5F), middle.y + ((corner & 2) == 0 ? -2.5F : 2.5F),
                        middle.z + ((corner & 4) == 0 ? -2.5F : 2.5F), 1));
                deepest = Math.max(deepest, at.w);
            }
            // The depth of the plane as blocks from the eye.
            Vector4f ends = new Matrix4f(projection).invert().transform(new Vector4f(0, 0, back * 2 - 1, 1));
            double reaches = -ends.z / ends.w;
            helper.assertTrue(Math.abs(reaches - deepest) < 0.02 * deepest, "the cell ends " + deepest + " blocks away, and its second plane is " + reaches + " away");
        }
        helper.assertTrue(behind > 5000 && before > 5000, "too few places tried: " + behind + " behind and " + before + " before");
        helper.assertTrue(HoleLook.plane(new Matrix4f().perspective(1, 1, 0.05F, 500), new Vector3f(0, 0, 1)) == 0, "where the hole is behind the camera not all that is seen lies behind it");
        helper.succeed();
    }

    /** Where something got through the force field, as the ring is drawn and the sound is heard: once in, twice straight through, never in the base. */
    @GameTest(template = EMPTY)
    public static void aRingIsWhereSomethingGotThroughTheField(GameTestHelper helper) {
        helper.assertValueEqual(CellShape.passed(new Vector3f(0, 0, 4), new Vector3f(0.5F, 0, 1)), List.of(new Vector3f(0.25F, 0, 2.5F)), "a thing that flies in");
        helper.assertValueEqual(CellShape.passed(new Vector3f(0, 1, 1), new Vector3f(0, 4, 1)), List.of(new Vector3f(0, 2.5F, 1)), "a thing that flies out at the top");
        helper.assertValueEqual(CellShape.passed(new Vector3f(-4, 0, 1), new Vector3f(4, 0, 1)), List.of(new Vector3f(-2.5F, 0, 1), new Vector3f(2.5F, 0, 1)), "a thing that flies through");
        helper.assertValueEqual(CellShape.passed(new Vector3f(0, 0, 1), new Vector3f(1, 1, 0)), List.of(), "a thing that stays inside");
        helper.assertValueEqual(CellShape.passed(new Vector3f(0, 3, 4), new Vector3f(0, 3, -4)), List.of(), "a thing that flies over it");
        helper.assertValueEqual(CellShape.passed(new Vector3f(0, -2, 4), new Vector3f(0, -2, 1)), List.of(), "a thing that hits the base");
        helper.succeed();
    }

    /** What may be wrong in a save: no number of it stops the server or makes a hole that no one can have. */
    @GameTest(template = EMPTY, timeoutTicks = 100, batch = "hole_damaged_save")
    public static void aDamagedSaveMakesAnHonestHole(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (double odd : new double[]{Double.NaN, Double.POSITIVE_INFINITY, -1.0e300, 1.0e300, 0}) {
            CompoundTag mass = new CompoundTag();
            mass.putDouble("Size", odd);
            mass.putDouble("PiledUp", odd);
            mass.putDouble("Overfed", odd);
            HoleMass read = HoleMass.load(mass);
            helper.assertTrue(read.size() > 0 && read.size() <= 100, "a size of " + odd + " is read as " + read.size());
            helper.assertTrue(read.piled() >= 0 && !read.ateTooFast(), "a pile of " + odd + " is read as " + read.piled());
        }
        for (int odd : new int[]{Integer.MIN_VALUE, -1, 0, 1_000_000, Integer.MAX_VALUE}) {
            BlackHoleEntity hole = ModEntities.BLACK_HOLE.get().create(level);
            CompoundTag tag = new CompoundTag();
            tag.putInt("Reach", odd);
            tag.putInt("Ticks", odd);
            hole.load(tag);
            helper.assertTrue(hole.reach() >= 2 && hole.reach() <= HoleRigs.REACH, "a reach of " + odd + " is read as " + hole.reach());
        }
        helper.succeed();
    }
}
