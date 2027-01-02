package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.ClientBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * What a client draws and hears of our blocks it asks a {@link ClientBlocks}. A client that is told of a smaller view distance drops
 * chunks without a word to what stands in them: before 2027-01-01 a Stratum Tank's old fluid was drawn over its new one
 * from then on, and the storm of an array that was gone went on.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class ClientBlocksTests {
    private static final BlockPos PLACE = new BlockPos(2, 2, 2);
    private static final BlockPos OTHER = new BlockPos(3, 2, 2);

    private ClientBlocksTests() {
    }

    /** The test server has no client: its own level stands in for one, and a block entity that nobody took back for the one left behind. */
    @GameTest(template = "platform")
    public static void aBlockLeftBehindWithItsChunkIsNeitherDrawnNorHeard(GameTestHelper helper) {
        ClientBlocks<BlockEntity> blocks = new ClientBlocks<>();
        helper.setBlock(PLACE, Blocks.BARREL);
        helper.setBlock(OTHER, Blocks.BARREL);
        BlockEntity there = helper.getBlockEntity(PLACE);
        BlockEntity beside = helper.getBlockEntity(OTHER);
        BlockEntity leftBehind = new BarrelBlockEntity(helper.absolutePos(PLACE), Blocks.BARREL.defaultBlockState());
        leftBehind.setLevel(helper.getLevel());
        blocks.add(leftBehind);
        blocks.add(there);
        helper.assertTrue(blocks.in(helper.getLevel()).equals(List.of(there)), "of two block entities at one place the one left behind is given out too");
        blocks.add(beside);
        helper.assertTrue(blocks.in(helper.getLevel(), helper.absolutePos(OTHER)::equals).equals(List.of(beside)), "asked for one place, another is given out");
        helper.assertTrue(blocks.in(helper.getLevel(), BarrelBlockEntity.class).size() == 2 && !blocks.in(helper.getLevel(), BarrelBlockEntity.class).contains(leftBehind),
                "asked for barrels, it gives out others than the two that stand");
        helper.assertTrue(blocks.in(helper.getLevel(), ChestBlockEntity.class).isEmpty(), "asked for chests, it gives out a barrel");
        helper.setBlock(PLACE, Blocks.AIR);
        helper.assertTrue(blocks.in(helper.getLevel()).equals(List.of(beside)), "where nothing stands any more, something is given out");
        blocks.remove(beside);
        helper.assertTrue(blocks.in(helper.getLevel()).isEmpty(), "one that said it goes is given out");
        helper.succeed();
    }
}
