package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModFluids;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * What Corium does to the world around it, each half beside lava doing the same thing in the
 * same rig: it burns what lives and stands in it ten times as hard, as fire damage, and it lights
 * nothing and does not meet water, both of which lava does here.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class CoriumTests {
    private static final String ARENA = "arena";
    /** More than any number of hits a test waits for takes off. */
    private static final float HEALTH = 1_000.0F;
    /** What lava takes a hit; the figure Corium's is ten times of. */
    private static final float LAVAS_HIT = 4.0F;
    private static final int RANDOM_TICKS = 400;

    private CoriumTests() {
    }

    /**
     * A pig stands in Corium, one in lava and one in Corium under Fire Resistance, each in a
     * pit of its own. The first hit takes the config's figure off the first, four off the
     * second and nothing ever off the third; the config ships ten times lava's; the pig in
     * Corium is alight. What is dropped into Corium burns as it does in lava, or Corium would be far
     * too strong for mob farms: cobblestone dropped into each is gone, and a netherite ingot, which no
     * fire takes, lies in both.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void coriumBurnsWhatStandsInItTenTimesAsHardAsLava(GameTestHelper helper) {
        Pig inCorium = pigIn(helper, new BlockPos(2, 1, 2), ModBlocks.CORIUM.get(), false);
        Pig inLava = pigIn(helper, new BlockPos(6, 1, 2), Blocks.LAVA, false);
        BlockPos fireproofPit = new BlockPos(2, 1, 6);
        Pig fireproof = pigIn(helper, fireproofPit, ModBlocks.CORIUM.get(), true);
        ItemEntity dropped = dropInto(helper, Items.COBBLESTONE, fireproofPit);
        ItemEntity fireproofItem = dropInto(helper, Items.NETHERITE_INGOT, fireproofPit);
        ItemEntity droppedInLava = dropInto(helper, Items.COBBLESTONE, new BlockPos(6, 1, 2));
        ItemEntity fireproofInLava = dropInto(helper, Items.NETHERITE_INGOT, new BlockPos(6, 1, 2));
        BlockPos coriumPit = new BlockPos(2, 1, 2);
        StringBuilder seen = new StringBuilder();
        float[] first = new float[1];

        helper.startSequence()
                .thenWaitUntil(() -> {
                    if (lost(inCorium) <= 0 || lost(inLava) <= 0) {
                        throw new GameTestAssertException("not both hurt yet: the pig in Corium has lost " + lost(inCorium)
                                + ", the pig in lava " + lost(inLava));
                    }
                })
                .thenExecute(() -> {
                    // Lava's hit is MEASURED, never taken for the game's 4: among FTB Continuum 2's
                    // mods it is 4.8 (2026-12-20), and Corium is ten times what lava does there.
                    float lavas = lost(inLava);
                    first[0] = lost(inCorium);
                    float tenTimes = lavas * (float) ServerConfig.coriumDamage() / LAVAS_HIT;
                    helper.assertTrue(lavas >= LAVAS_HIT, "the rig: lava's first hit took " + lavas
                            + " off a pig, less than the game's own " + LAVAS_HIT);
                    helper.assertTrue(Math.abs(first[0] - tenTimes) <= 0.01F * tenTimes, "Corium's first hit took "
                            + first[0] + " off a pig where lava's took " + lavas + ": corium.damagePerHit "
                            + ServerConfig.coriumDamage() + " over lava's " + LAVAS_HIT + " makes that " + tenTimes);
                    helper.assertValueEqual((float) ServerConfig.CORIUM_DAMAGE.getDefault(), 10 * LAVAS_HIT,
                            "corium.damagePerHit as shipped, against ten times lava's hit");
                    helper.assertTrue(inCorium.isOnFire(), "the pig in Corium is not alight");
                    // A server that sets the damage to 0 has a Corium that does nothing to anybody, and sets nobody alight.
                    int shipped = ServerConfig.CORIUM_DAMAGE.get();
                    ServerConfig.CORIUM_DAMAGE.set(0);
                    try {
                        inCorium.clearFire();
                        helper.getBlockState(coriumPit).entityInside(helper.getLevel(), helper.absolutePos(coriumPit), inCorium);
                        helper.assertTrue(!inCorium.isOnFire(), "with damagePerHit at 0 Corium still sets a pig alight");
                    } finally {
                        ServerConfig.CORIUM_DAMAGE.set(shipped);
                    }
                })
                .thenExecuteFor(40, () -> seen.append(String.format(Locale.ROOT, " [y %+.2f, in %b, safe %d, fire %d, lost %.0f]",
                        inCorium.getY() - helper.absolutePos(coriumPit).getY(), inCorium.isInFluidType(ModFluids.CORIUM_TYPE.get()),
                        inCorium.invulnerableTime, inCorium.getRemainingFireTicks(), lost(inCorium))))
                .thenExecute(() -> {
                    helper.assertValueEqual(lost(fireproof), 0.0F, "what Corium takes off a pig under Fire Resistance");
                    helper.assertTrue(lost(inCorium) >= 2 * first[0],
                            "Corium hit once and not again in two seconds: the pig has lost " + lost(inCorium) + ", its pit holds "
                                    + helper.getBlockState(coriumPit) + ", tick by tick:" + seen);
                    helper.assertTrue(!droppedInLava.isAlive(), "the rig: cobblestone dropped into lava is still there after two seconds");
                    helper.assertTrue(fireproofInLava.isAlive(), "the rig: a netherite ingot dropped into lava is gone");
                    helper.assertTrue(!dropped.isAlive(), "cobblestone dropped into Corium is still there after two seconds:"
                            + " Corium burns what is dropped into it as lava does");
                    helper.assertTrue(fireproofItem.isAlive(), "a netherite ingot dropped into Corium is gone: no fire takes it");
                    for (BlockPos pit : new BlockPos[] {coriumPit, new BlockPos(6, 1, 2), fireproofPit}) {
                        helper.setBlock(pit, Blocks.AIR);
                    }
                    inCorium.discard();
                    inLava.discard();
                    fireproof.discard();
                    dropped.discard();
                    fireproofItem.discard();
                    droppedInLava.discard();
                    fireproofInLava.discard();
                })
                .thenSucceed();
    }

    /**
     * An item in the MIDDLE of a pit. {@code helper.spawnItem(item, BlockPos)} sets it on the
     * block's corner, inside three of the pit's walls: the game pushes such an item out with
     * its physics off, and an entity moved that way asks no block what it stands in. Lava
     * burnt it there all the same (the game asks lava on every tick of an entity), Corium
     * could not, and the item came to rest on the rim (2026-12-19: this test stayed red
     * with the fix in, with the message the missing fix gives).
     */
    private static ItemEntity dropInto(GameTestHelper helper, net.minecraft.world.item.Item item, BlockPos pit) {
        return helper.spawnItem(item, pit.getX() + 0.5F, pit.getY() + 0.5F, pit.getZ() + 0.5F);
    }

    /**
     * A source of Corium and one of lava, each in a ring of planks and given the random ticks a
     * chunk gives over a long while, and each then with water beside it: lava lights the air
     * over its planks and turns to obsidian, Corium does neither. Everything happens in one
     * tick and the rig is cleared in it, so no fire is left to spread. The gametest server
     * runs with doFireTick off, and lava asks that rule before it lights anything: the rule is
     * on for the random ticks of this one call and put back before it returns, which no other
     * test can see, since tests run one after another on the server's thread.
     */
    @GameTest(template = ARENA)
    public static void coriumLightsNothingAndDoesNotMeetWater(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos lava = new BlockPos(2, 1, 2);
        BlockPos corium = new BlockPos(7, 1, 2);
        GameRules.BooleanValue fireTick = level.getGameRules().getRule(GameRules.RULE_DOFIRETICK);
        boolean was = fireTick.get();
        int lavaLit;
        int coriumLit;
        try {
            fireTick.set(true, level.getServer());
            lavaLit = firesAfterRandomTicks(helper, lava, Blocks.LAVA);
            coriumLit = firesAfterRandomTicks(helper, corium, ModBlocks.CORIUM.get());
        } finally {
            fireTick.set(was, level.getServer());
        }
        helper.assertTrue(lavaLit > 0, "lava lit nothing over its planks in " + RANDOM_TICKS
                + " random ticks, so this rig cannot see a fluid that lights things");
        helper.assertValueEqual(coriumLit, 0, "fires Corium lit over its planks in " + RANDOM_TICKS + " random ticks");

        BlockPos lavaByWater = new BlockPos(2, 1, 7);
        BlockPos coriumByWater = new BlockPos(7, 1, 7);
        helper.setBlock(lavaByWater, Blocks.LAVA);
        helper.setBlock(lavaByWater.east(), Blocks.WATER);
        helper.setBlock(coriumByWater, ModBlocks.CORIUM.get());
        helper.setBlock(coriumByWater.east(), Blocks.WATER);
        BlockState lavaNow = helper.getBlockState(lavaByWater);
        BlockState coriumNow = helper.getBlockState(coriumByWater);
        BlockState waterNow = helper.getBlockState(coriumByWater.east());
        for (BlockPos used : new BlockPos[] {lavaByWater, lavaByWater.east(), coriumByWater, coriumByWater.east()}) {
            helper.setBlock(used, Blocks.AIR);
        }
        helper.assertTrue(lavaNow.is(Blocks.OBSIDIAN), "a lava source with water set beside it is " + lavaNow
                + ", so this rig cannot see a fluid that meets water");
        helper.assertTrue(coriumNow.is(ModBlocks.CORIUM.get()), "a Corium source with water set beside it became " + coriumNow);
        helper.assertTrue(waterNow.is(Blocks.WATER), "the water set beside a Corium source became " + waterNow);
        helper.succeed();
    }

    // ------------------------------------------------------------------ rigs

    /** A pit one block wide and two high, floored, walled and lidded with stone, a source at its foot and a pig in it. */
    private static Pig pigIn(GameTestHelper helper, BlockPos foot, Block fluid, boolean fireproof) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = -1; dy <= 2; dy++) {
                    if (dx != 0 || dz != 0 || dy == 2 || dy == -1) {
                        helper.setBlock(foot.offset(dx, dy, dz), Blocks.STONE);
                    }
                }
            }
        }
        helper.setBlock(foot, fluid);
        Pig pig = helper.spawn(EntityType.PIG, foot);
        var health = pig.getAttribute(Attributes.MAX_HEALTH);
        if (health == null) {
            throw new GameTestAssertException("the rig: a pig has no health to raise");
        }
        health.setBaseValue(HEALTH);
        pig.setHealth(HEALTH);
        if (fireproof) {
            pig.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 2_000));
        }
        return pig;
    }

    private static float lost(Pig pig) {
        return HEALTH - pig.getHealth();
    }

    /**
     * A source of {@code fluid} in a ring of planks, given {@link #RANDOM_TICKS} random ticks
     * the way a chunk gives them (the block's and the fluid's, each only if it asks for them):
     * how many fires stand in the rig after. The rig is cleared before this returns.
     */
    private static int firesAfterRandomTicks(GameTestHelper helper, BlockPos at, Block fluid) {
        ServerLevel level = helper.getLevel();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                helper.setBlock(at.offset(dx, 0, dz), Blocks.OAK_PLANKS);
            }
        }
        helper.setBlock(at.below(), Blocks.STONE);
        helper.setBlock(at, fluid);
        BlockPos absolute = helper.absolutePos(at);
        for (int tick = 0; tick < RANDOM_TICKS; tick++) {
            BlockState state = level.getBlockState(absolute);
            if (state.isRandomlyTicking()) {
                state.randomTick(level, absolute, level.random);
            }
            FluidState fluidState = level.getFluidState(absolute);
            if (fluidState.isRandomlyTicking()) {
                fluidState.randomTick(level, absolute, level.random);
            }
        }
        // Counted before anything is cleared: a fire goes out with the plank it stands on.
        int fires = 0;
        for (BlockPos here : BlockPos.betweenClosed(at.offset(-2, 0, -2), at.offset(2, 3, 2))) {
            if (helper.getBlockState(here).getBlock() instanceof BaseFireBlock) {
                fires++;
            }
        }
        for (int dy = 3; dy >= 0; dy--) {
            for (BlockPos here : BlockPos.betweenClosed(at.offset(-2, dy, -2), at.offset(2, dy, 2))) {
                helper.setBlock(here.immutable(), Blocks.AIR);
            }
        }
        return fires;
    }
}
