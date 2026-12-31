package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.LogicPadBlock;
import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Set;
import java.util.TreeSet;

/** What the game takes a block for beside its looks: glass is glass to redstone and to mobs too, and a post is walked round. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public class WhatABlockLetsThroughTests {
    private static final BlockPos SPOT = new BlockPos(1, 2, 1);

    /** A whole block that light goes through: no redstone, no mob on it, nobody chokes in it, and a chest under it opens. */
    @GameTest(template = "empty")
    public static void whatIsSeenThroughIsGlassToTheGame(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(SPOT);
        Set<String> wrong = new TreeSet<>();
        Set<String> seen = new TreeSet<>();
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            String name = entry.getId().getPath();
            for (BlockState state : entry.get().getStateDefinition().getPossibleStates()) {
                if (state.canOcclude() || !Block.isShapeFullBlock(state.getShape(level, at)) || state.getBlock() instanceof LiquidBlock) {
                    continue;
                }
                seen.add(name);
                if (state.isRedstoneConductor(level, at)) {
                    wrong.add(name + " carries redstone");
                }
                if (state.isValidSpawn(level, at, EntityType.ZOMBIE)) {
                    wrong.add("zombies spawn on " + name);
                }
                if (state.isSuffocating(level, at) || state.isViewBlocking(level, at)) {
                    wrong.add(name + " chokes whoever is in it");
                }
            }
        }
        helper.assertTrue(seen.containsAll(Set.of("reactor_glass", "flux_glass", "derrick_frame")), "the rig: only " + seen + " are seen through");
        helper.assertTrue(wrong.isEmpty(), "blocks that are seen through: " + wrong);
        helper.succeed();
    }

    /** A mob plans its way through every block that is no whole one unless the block says otherwise, and walked against these for good. */
    @GameTest(template = "empty")
    public static void aMobGoesRoundWhatItCannotWalkThrough(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(SPOT);
        Set<String> wrong = new TreeSet<>();
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            // A pad on the floor is a plate that is stepped on.
            if (entry.get() instanceof LogicPadBlock) {
                continue;
            }
            for (BlockState state : entry.get().getStateDefinition().getPossibleStates()) {
                if (!state.getCollisionShape(level, at).isEmpty() && state.isPathfindable(PathComputationType.LAND)) {
                    wrong.add(entry.getId().getPath());
                }
            }
        }
        helper.assertTrue(wrong.isEmpty(), "a mob takes these for a way through: " + wrong);
        helper.succeed();
    }
}
