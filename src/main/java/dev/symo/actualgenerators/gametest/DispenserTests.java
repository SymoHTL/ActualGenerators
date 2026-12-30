package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/** What the game's own dispenser does with our items. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class DispenserTests {
    private static final BlockPos AT = new BlockPos(1, 2, 2);
    private static final BlockPos FRONT = AT.east();

    private DispenserTests() {
    }

    /** Every bucket of ours pours into the block in front, leaves the empty one behind, and is filled again; before a wall it falls out whole. */
    @GameTest(template = "platform")
    public static void aDispenserPoursOurBuckets(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int buckets = 0;
        for (var entry : ModItems.ITEMS.getEntries()) {
            if (!(entry.get() instanceof BucketItem bucket)) {
                continue;
            }
            buckets++;
            String name = entry.getId().getPath();
            DispenserBlockEntity dispenser = with(helper, new ItemStack(bucket));
            press(helper);
            if (!helper.getBlockState(FRONT).getFluidState().isSourceOfType(bucket.content) || !dispenser.getItem(0).is(Items.BUCKET)) {
                wrong.add(name + " leaves " + helper.getBlockState(FRONT) + " and " + dispenser.getItem(0));
            }
            press(helper);
            if (!helper.getBlockState(FRONT).isAir() || !dispenser.getItem(0).is(bucket)) {
                wrong.add(name + " comes back as " + dispenser.getItem(0) + " and leaves " + helper.getBlockState(FRONT));
            }
            helper.setBlock(FRONT, Blocks.STONE);
            press(helper);
            if (!helper.getBlockState(FRONT).is(Blocks.STONE) || !dispenser.isEmpty() || lying(helper, bucket) != 1) {
                wrong.add(name + " before a wall leaves " + helper.getBlockState(FRONT) + ", " + dispenser.getItem(0) + " and " + lying(helper, bucket) + " lying");
            }
            clear(helper);
        }
        helper.assertTrue(buckets >= 7, "the rig: buckets of ours, " + buckets);
        helper.assertTrue(wrong.isEmpty(), "buckets a dispenser does not pour: " + wrong);
        helper.succeed();
    }

    /** Everything else of ours comes out one at a time and whole. */
    @GameTest(template = "platform")
    public static void aDispenserLosesNothingOfOurs(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (var entry : ModItems.ITEMS.getEntries()) {
            Item item = entry.get();
            if (item instanceof BucketItem) {
                continue;
            }
            ItemStack stack = item.getDefaultInstance();
            stack.setCount(Math.min(3, stack.getMaxStackSize()));
            DispenserBlockEntity dispenser = with(helper, stack.copy());
            press(helper);
            int left = dispenser.getItem(0).getCount();
            if (left != stack.getCount() - 1 || lying(helper, item) != 1 || !helper.getBlockState(FRONT).isAir()) {
                wrong.add(BuiltInRegistries.ITEM.getKey(item).getPath() + ": " + left + " left of " + stack.getCount() + ", " + lying(helper, item)
                        + " lying, " + helper.getBlockState(FRONT));
            }
            clear(helper);
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " items a dispenser does something else with: " + wrong.stream().limit(12).toList());
        helper.succeed();
    }

    private static DispenserBlockEntity with(GameTestHelper helper, ItemStack stack) {
        helper.setBlock(AT, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.EAST));
        DispenserBlockEntity dispenser = helper.getBlockEntity(AT);
        dispenser.setItem(0, stack);
        return dispenser;
    }

    /** What the redstone's tick does. */
    private static void press(GameTestHelper helper) {
        BlockState state = helper.getBlockState(AT);
        state.tick(helper.getLevel(), helper.absolutePos(AT), helper.getLevel().getRandom());
    }

    private static int lying(GameTestHelper helper, Item item) {
        return helper.getEntities(EntityType.ITEM).stream().map(ItemEntity::getItem).filter(stack -> stack.is(item))
                .mapToInt(ItemStack::getCount).sum();
    }

    private static void clear(GameTestHelper helper) {
        DispenserBlockEntity dispenser = helper.getBlockEntity(AT);
        dispenser.clearContent();
        helper.setBlock(AT, Blocks.AIR);
        helper.setBlock(FRONT, Blocks.AIR);
        helper.getEntities(EntityType.ITEM).forEach(ItemEntity::discard);
    }
}
