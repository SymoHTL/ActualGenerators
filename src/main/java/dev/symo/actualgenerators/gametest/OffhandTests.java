package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Clicks with the offhand, which a packet may bring for anything: what comes of the click goes into that hand, and the main hand keeps what it holds. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class OffhandTests {
    private static final String ARENA = "arena";
    private static final BlockPos CORNER = new BlockPos(3, 1, 3);
    private static final BlockPos FLOOR = CORNER.offset(1, 1, 1);

    private OffhandTests() {
    }

    /** A player with a diamond in the main hand and this in the other. */
    private static ServerPlayer holding(GameTestHelper helper, ItemStack offhand) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND, 3));
        player.setItemInHand(InteractionHand.OFF_HAND, offhand);
        return player;
    }

    private static void assertDiamondsKept(GameTestHelper helper, ServerPlayer player, String click) {
        ItemStack main = player.getMainHandItem();
        helper.assertTrue(main.is(Items.DIAMOND) && main.getCount() == 3, "three diamonds in the main hand after " + click + ", which has " + main);
    }

    /** The floor of an Annihilation Furnace filled and emptied with a bucket in the offhand. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void aBucketInTheOffhandPoursAndIsThatHands(GameTestHelper helper) {
        ServerPlayer player = holding(helper, new ItemStack(Items.LAVA_BUCKET));
        BlockPos controller = helper.absolutePos(MultiblockRigs.controllerPos(CORNER, 3));
        BlockHitResult hit = new BlockHitResult(controller.getCenter().relative(Direction.NORTH, 0.5), Direction.NORTH, controller, false);
        MultiblockRigs.buildBox(helper, CORNER, ModBlocks.ANNIHILATION_FURNACE.get(), 3, 7, 3, pos -> true);
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    player.gameMode.useItemOn(player, helper.getLevel(), player.getOffhandItem(), InteractionHand.OFF_HAND, hit);
                    helper.assertBlock(FLOOR, block -> block == Blocks.LAVA, "the lava of a bucket in the offhand is on the floor");
                    helper.assertTrue(player.getOffhandItem().is(Items.BUCKET), "the offhand's bucket is empty: " + player.getOffhandItem());
                    assertDiamondsKept(helper, player, "a bucket poured from the offhand");
                    player.gameMode.useItemOn(player, helper.getLevel(), player.getOffhandItem(), InteractionHand.OFF_HAND, hit);
                    helper.assertBlock(FLOOR, block -> block == Blocks.AIR, "the lava an offhand's bucket took is off the floor");
                    helper.assertTrue(player.getOffhandItem().is(Items.LAVA_BUCKET), "the offhand's bucket is full: " + player.getOffhandItem());
                    assertDiamondsKept(helper, player, "a bucket filled in the offhand");
                })
                .thenSucceed();
    }

    /** The Arc Cutter lends its place in the hand to a pair of shears for a moment: it is the offhand's place it gets back. */
    @GameTest(template = ARENA)
    public static void aCutterInTheOffhandComesBackThere(GameTestHelper helper) {
        ServerPlayer player = holding(helper, GearRigs.fitted(ModItems.ARC_CUTTER.toStack(), GearRigs.crystal(1, 1_000_000)));
        Wolf wolf = new Wolf(EntityType.WOLF, helper.getLevel()) {
            // It looks its owner up among the players of the level, and a test's player never joined.
            @Override
            public LivingEntity getOwner() {
                return player;
            }
        };
        wolf.tame(player);
        wolf.setNoAi(true);
        wolf.setPos(helper.absoluteVec(new Vec3(4.5, 2, 4.5)));
        helper.getLevel().addFreshEntity(wolf);
        wolf.setBodyArmorItem(new ItemStack(Items.WOLF_ARMOR));
        player.setPos(wolf.position().add(1, 0, 0));
        player.interactOn(wolf, InteractionHand.OFF_HAND);
        helper.assertTrue(!wolf.hasArmor(), "a cutter in the offhand takes the wolf's armour off");
        helper.assertTrue(player.getOffhandItem().is(ModItems.ARC_CUTTER.get()), "the cutter is in the offhand again, which has " + player.getOffhandItem());
        assertDiamondsKept(helper, player, "a wolf sheared with the offhand");
        helper.assertValueEqual(helper.getEntities(EntityType.ITEM, new BlockPos(4, 2, 4), 4).stream().map(ItemEntity::getItem)
                .filter(stack -> stack.is(Items.WOLF_ARMOR)).count(), 1L, "the armour that lies there");
        wolf.discard();
        helper.getEntities(EntityType.ITEM, new BlockPos(4, 2, 4), 4).forEach(ItemEntity::discard);
        helper.succeed();
    }
}
