package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.generator.PhotovoreBlockEntity;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.menu.PhotovoreMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Tests for the generator that eats the room's lighting.
 *
 * <p>The interesting promises here are about restraint: it must eat only what the food tag lists,
 * it must leave everything else alone, and it must pay by how brightly the block burned.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PhotovoreTests {
    static final String TOWER = "tower";
    static final BlockPos PHOTOVORE = new BlockPos(2, 1, 2);

    /** Matches the config default. */
    private static final int FE_PER_LIGHT = 600;

    /** What the two value tags multiply a block's light by, matching the config defaults. */
    private static final int RICH = 4;

    private PhotovoreTests() {
    }

    @GameTest(template = TOWER, timeoutTicks = 600)
    public static void eatsATorchAndPaysByItsLight(GameTestHelper helper) {
        BlockPos torch = new BlockPos(2, 2, 2);
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(PHOTOVORE, ModBlocks.PHOTOVORE.get());
                    helper.setBlock(torch, Blocks.TORCH);
                })
                .thenIdle(10)
                .thenExecute(() -> helper.assertValueEqual(photovore(helper).foodInRange(), 1,
                        "it should have noticed the torch"))
                // One meal is 200 ticks at base speed.
                .thenIdle(220)
                .thenExecute(() -> {
                    helper.assertBlockPresent(Blocks.AIR, torch);

                    int light = Blocks.TORCH.defaultBlockState().getLightEmission();
                    helper.assertValueEqual(photovore(helper).energyStorage().getEnergyStored(),
                            light * FE_PER_LIGHT, "a torch is worth its light level");
                })
                .thenSucceed();
    }

    /**
     * Light level alone would put a torch and a block of glowstone within a hair of each other, so
     * what a block is worth to eat is its light times what the pack says the block is worth: plain,
     * rich (glowstone and the rest of the farmed light), or precious (the froglights).
     */
    @GameTest(template = TOWER, timeoutTicks = 600)
    public static void richerFoodIsWorthMore(GameTestHelper helper) {
        BlockPos glowstone = new BlockPos(2, 2, 2);
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(PHOTOVORE, ModBlocks.PHOTOVORE.get());
                    helper.setBlock(glowstone, Blocks.GLOWSTONE);
                })
                .thenIdle(230)
                .thenExecute(() -> {
                    int glow = Blocks.GLOWSTONE.defaultBlockState().getLightEmission();
                    helper.assertValueEqual(photovore(helper).energyStorage().getEnergyStored(),
                            glow * FE_PER_LIGHT * RICH, "a block a player farms pays its own multiple");

                    // The ladder itself: hunted light over farmed light over a stick and some coal.
                    int precious = PhotovoreBlockEntity.richnessPermille(
                            Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState());
                    int rich = PhotovoreBlockEntity.richnessPermille(Blocks.GLOWSTONE.defaultBlockState());
                    int plain = PhotovoreBlockEntity.richnessPermille(Blocks.TORCH.defaultBlockState());
                    helper.assertTrue(precious > rich && rich > plain,
                            "froglight beats glowstone beats a torch, got " + precious + "/" + rich + "/" + plain);
                })
                .thenSucceed();
    }

    @GameTest(template = TOWER, timeoutTicks = 600)
    public static void leavesAloneWhatIsNotOnTheMenu(GameTestHelper helper) {
        BlockPos beacon = new BlockPos(2, 2, 2);
        BlockPos stone = new BlockPos(3, 2, 2);
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(PHOTOVORE, ModBlocks.PHOTOVORE.get());
                    // A beacon is bright, valuable, and must never be food.
                    helper.setBlock(beacon, Blocks.BEACON);
                    helper.setBlock(stone, Blocks.STONE);
                })
                .thenIdle(240)
                .thenExecute(() -> {
                    helper.assertBlockPresent(Blocks.BEACON, beacon);
                    helper.assertBlockPresent(Blocks.STONE, stone);
                    helper.assertValueEqual(photovore(helper).foodInRange(), 0, "neither block is food");
                    helper.assertValueEqual(photovore(helper).energyStorage().getEnergyStored(), 0,
                            "and nothing was earned");
                })
                .thenSucceed();
    }

    @GameTest(template = TOWER, timeoutTicks = 200)
    public static void generatesNothingInAnEmptyRoom(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> helper.setBlock(PHOTOVORE, ModBlocks.PHOTOVORE.get()))
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(photovore(helper).foodInRange(), 0, "nothing to eat");
                    helper.assertValueEqual(photovore(helper).energyStorage().getEnergyStored(), 0,
                            "and so nothing generated");
                })
                .thenSucceed();
    }

    @GameTest(template = TOWER)
    public static void knowsWhatCountsAsFood(GameTestHelper helper) {
        helper.assertTrue(PhotovoreBlockEntity.isFood(Blocks.TORCH.defaultBlockState()), "torches are food");
        helper.assertTrue(PhotovoreBlockEntity.isFood(Blocks.GLOWSTONE.defaultBlockState()), "glowstone is food");
        helper.assertTrue(PhotovoreBlockEntity.isFood(Blocks.SEA_LANTERN.defaultBlockState()), "sea lanterns are food");

        // Fire would regrow off netherrack forever, so it is deliberately not on the tag.
        helper.assertTrue(!PhotovoreBlockEntity.isFood(Blocks.FIRE.defaultBlockState()), "fire must not be food");
        helper.assertTrue(!PhotovoreBlockEntity.isFood(Blocks.LAVA.defaultBlockState()), "lava must not be food");
        helper.assertTrue(!PhotovoreBlockEntity.isFood(Blocks.BEACON.defaultBlockState()), "beacons must not be food");
        helper.assertTrue(!PhotovoreBlockEntity.isFood(Blocks.STONE.defaultBlockState()), "dark blocks are not food");

        helper.succeed();
    }

    @GameTest(template = TOWER, timeoutTicks = 300)
    public static void eatsTheNearestLightFirst(GameTestHelper helper) {
        BlockPos near = new BlockPos(2, 2, 2);
        BlockPos far = new BlockPos(2, 5, 2);
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(PHOTOVORE, ModBlocks.PHOTOVORE.get());
                    helper.setBlock(near, Blocks.GLOWSTONE);
                    helper.setBlock(far, Blocks.GLOWSTONE);
                })
                .thenIdle(230)
                .thenExecute(() -> {
                    helper.assertBlockPresent(Blocks.AIR, near);
                    helper.assertBlockPresent(Blocks.GLOWSTONE, far);
                })
                .thenSucceed();
    }

    /**
     * A meal is a break in the world, so it is asked for as its placer would ask: a claim that
     * refuses the placer the nearer light keeps it lit, and the machine eats the farther one
     * instead of waiting on the refused one. The claim here is a break listener that refuses
     * the placer at one position, which is what a claim mod is to the game.
     */
    @GameTest(template = TOWER, timeoutTicks = 300)
    public static void eatsNothingItsPlacerMayNotBreak(GameTestHelper helper) {
        // PHOTOVORE is a floor block the other tests set over; a player's click on the floor lays
        // it on top, one higher.
        BlockPos placed = PHOTOVORE.above();
        BlockPos near = placed.above();
        BlockPos far = placed.above(4);
        ServerPlayer placer = LogicPadTests.testPlayer(helper, "photovore-placer");
        BlockPos claimed = helper.absolutePos(near);
        Consumer<BlockEvent.BreakEvent> claim = event -> {
            if (event.getPos().equals(claimed) && event.getPlayer().getUUID().equals(placer.getUUID())) {
                event.setCanceled(true);
            }
        };
        helper.startSequence()
                .thenExecute(() -> {
                    placer.setItemInHand(InteractionHand.MAIN_HAND, ModBlocks.PHOTOVORE.toStack());
                    LogicPadTests.rightClick(helper, placer, PHOTOVORE, false);
                    helper.assertBlockPresent(ModBlocks.PHOTOVORE.get(), placed);
                    helper.setBlock(near, Blocks.GLOWSTONE);
                    helper.setBlock(far, Blocks.GLOWSTONE);
                    NeoForge.EVENT_BUS.addListener(claim);
                })
                .thenIdle(230)
                .thenExecute(() -> {
                    NeoForge.EVENT_BUS.unregister(claim);
                    helper.assertBlockPresent(Blocks.GLOWSTONE, near);
                    helper.assertBlockPresent(Blocks.AIR, far);
                })
                .thenSucceed();
        // A failed run leaves the listener registered; it refuses one position to one player
        // nobody else is, so it cannot touch another test.
    }

    /** A light another mod took down while it was asked is no meal: the block paid that mod's player already. */
    @GameTest(template = TOWER, timeoutTicks = 300)
    public static void aLightSomebodyElseTookMeanwhileIsNoMeal(GameTestHelper helper) {
        BlockPos light = PHOTOVORE.above(2);
        BlockPos at = helper.absolutePos(light);
        boolean[] asked = new boolean[1];
        Consumer<BlockEvent.BreakEvent> other = event -> {
            if (event.getPos().equals(at)) {
                asked[0] = true;
                helper.setBlock(light, Blocks.AIR);
            }
        };
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(PHOTOVORE, ModBlocks.PHOTOVORE.get());
                    helper.setBlock(light, Blocks.GLOWSTONE);
                    NeoForge.EVENT_BUS.addListener(other);
                })
                .thenIdle(230)
                .thenExecute(() -> {
                    NeoForge.EVENT_BUS.unregister(other);
                    helper.assertTrue(asked[0], "the rig: it went for the glowstone");
                    helper.assertValueEqual(photovore(helper).energyStorage().stored(), 0L, "FE out of a light another mod took");
                })
                .thenSucceed();
    }

    @GameTest(template = TOWER, timeoutTicks = 200)
    public static void menuReportsTheRoomToTheScreen(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(PHOTOVORE, ModBlocks.PHOTOVORE.get());
                    helper.setBlock(new BlockPos(2, 2, 2), Blocks.TORCH);
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    Player player = helper.makeMockPlayer(GameType.SURVIVAL);
                    PhotovoreMenu menu = new PhotovoreMenu(1, player.getInventory(), photovore(helper));

                    helper.assertValueEqual(menu.foodInRange(), 1, "the screen should see the torch");
                    helper.assertValueEqual(menu.nextMealEnergy(),
                            Blocks.TORCH.defaultBlockState().getLightEmission() * FE_PER_LIGHT,
                            "and what the next meal is worth");
                    helper.assertValueEqual(menu.upgradeSlotCount(), 4,
                            "it burns fuel, so all four upgrades apply");
                })
                .thenSucceed();
    }

    private static PhotovoreBlockEntity photovore(GameTestHelper helper) {
        if (helper.getBlockEntity(PHOTOVORE) instanceof PhotovoreBlockEntity photovore) {
            return photovore;
        }
        throw new GameTestAssertException("no photovore at " + PHOTOVORE);
    }

    // ------------------------------------------------------------------ in a claim (2026-12-26)

    /** Among lights its placer may not take it said that there was no light. */
    @GameTest(template = "arena", timeoutTicks = 400)
    public static void amongLightsItsPlacerMayNotTakeItSaysSo(GameTestHelper helper) {
        inAClaim(helper, 1, null, () -> WorldMachineRigs.assertHalt(helper, inTheArena(helper), Halt.CLAIMED, "among lights its placer may not take"));
    }

    /** It remembers 32 lights, the nearest ones; when all of those were refused it never came to the next one. */
    @GameTest(template = "arena", timeoutTicks = 400)
    public static void refusedLightsHideNoneThatIsAllowed(GameTestHelper helper) {
        BlockPos allowed = CLAIMED.offset(4, 0, 0);
        inAClaim(helper, 35, allowed, () -> helper.assertBlockPresent(Blocks.AIR, allowed));
    }

    private static final BlockPos CLAIMED = new BlockPos(4, 2, 4);

    private static PhotovoreBlockEntity inTheArena(GameTestHelper helper) {
        return EnergyBalanceTests.at(helper, CLAIMED, PhotovoreBlockEntity.class);
    }

    /** So many lights right around it that a claim refuses, and one farther away that it does not. */
    private static void inAClaim(GameTestHelper helper, int refused, @Nullable BlockPos allowed, Runnable then) {
        ServerPlayer placer = LogicPadTests.testPlayer(helper, "photovore-" + refused);
        BlockPos free = allowed == null ? null : helper.absolutePos(allowed);
        int[] asked = new int[1];
        Consumer<BlockEvent.BreakEvent> claim = event -> {
            if (event.getPlayer().getUUID().equals(placer.getUUID()) && !event.getPos().equals(free)) {
                asked[0]++;
                event.setCanceled(true);
            }
        };
        helper.startSequence()
                .thenExecute(() -> {
                    placer.setItemInHand(InteractionHand.MAIN_HAND, ModBlocks.PHOTOVORE.toStack());
                    LogicPadTests.rightClick(helper, placer, CLAIMED.below(), false);
                    helper.assertBlockPresent(ModBlocks.PHOTOVORE.get(), CLAIMED);
                    int left = refused;
                    for (BlockPos pos : BlockPos.betweenClosed(CLAIMED.offset(-1, -1, -1), CLAIMED.offset(1, 2, 1))) {
                        if (!pos.equals(CLAIMED) && left-- > 0) {
                            helper.setBlock(pos, Blocks.GLOWSTONE);
                        }
                    }
                    if (allowed != null) {
                        helper.setBlock(allowed, Blocks.GLOWSTONE);
                    }
                    NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, claim);
                })
                .thenIdle(240)
                .thenExecute(() -> {
                    NeoForge.EVENT_BUS.unregister(claim);
                    helper.assertTrue(asked[0] >= Math.min(refused, 32), "the rig: the claim was asked " + asked[0] + " times");
                    then.run();
                })
                .thenSucceed();
    }
}
