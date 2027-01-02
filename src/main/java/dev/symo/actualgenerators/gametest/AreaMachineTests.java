package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.MachineConfigSnapshot;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.menu.AreaMachineMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.world.ArcPylonBlockEntity;
import dev.symo.actualgenerators.world.AreaMachineBlock;
import dev.symo.actualgenerators.world.AreaMachineBlockEntity;
import dev.symo.actualgenerators.machine.AreaWatch;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import dev.symo.actualgenerators.world.HarvesterBlockEntity;
import dev.symo.actualgenerators.world.PumpBlockEntity;
import dev.symo.actualgenerators.world.SearchingMachineBlockEntity;
import dev.symo.actualgenerators.world.WorkArea;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.stream.Stream;

/** What the four machines that work an area have in common; each has a class of its own for what it does there. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class AreaMachineTests {
    private static final String PLATFORM = "platform";
    private static final String FIELD = "field";
    private static final String ARENA = "arena";
    private static final BlockPos MACHINE = new BlockPos(2, 2, 2);
    /** The longest edge by tier. */
    private static final int[] EDGES = {5, 9, 13, 17, 25, 33};
    private static final int[] AT_ONCE = {1, 2, 4, 6, 10, 14};

    private AreaMachineTests() {
    }

    private static List<Block> machines(GameTestHelper helper) {
        List<Block> machines = ModBlocks.BLOCKS.getEntries().stream().<Block>map(entry -> entry.get())
                .filter(block -> block instanceof AreaMachineBlock).toList();
        helper.assertTrue(machines.size() >= 4, "the walk found the machines that work an area: " + machines);
        return machines;
    }

    private static String nameOf(AreaMachineBlockEntity machine) {
        return machine.getBlockState().getBlock().getName().getString();
    }

    static ItemStack upgradeTo(MachineTier tier) {
        return tier == MachineTier.NONE ? ItemStack.EMPTY : Stream.of(ModItems.IRON_TIER_UPGRADE, ModItems.GOLD_TIER_UPGRADE,
                        ModItems.DIAMOND_TIER_UPGRADE, ModItems.NETHERITE_TIER_UPGRADE, ModItems.ULTIMATE_TIER_UPGRADE)
                .toList().get(tier.ordinal() - 1).toStack();
    }

    /**
     * What lies in a machine's area is somebody's: none of the four takes an item or an orb that it
     * did not bring about itself.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void whatLiesInItsAreaIsLeftThere(GameTestHelper helper) {
        BlockPos at = new BlockPos(4, 2, 4);
        GameTestSequence steps = helper.startSequence();
        for (Block block : machines(helper)) {
            ItemEntity[] apple = new ItemEntity[1];
            ExperienceOrb[] orb = new ExperienceOrb[1];
            steps.thenExecute(() -> {
                AreaMachineBlockEntity machine = WorldMachineRigs.stand(helper, at, block, AreaMachineBlockEntity.class);
                machine.setArea(new WorkArea(5, 3, 5, 0, 0, 0));
                WorldMachineRigs.power(machine);
                apple[0] = WorldMachineRigs.lying(helper, Items.APPLE, at.offset(2, 0, 0));
                Vec3 there = Vec3.atBottomCenterOf(helper.absolutePos(at.offset(-2, 0, 0)));
                orb[0] = new ExperienceOrb(helper.getLevel(), there.x, there.y, there.z, 5);
                orb[0].setDeltaMovement(Vec3.ZERO);
                helper.getLevel().addFreshEntity(orb[0]);
            }).thenIdle(50).thenExecute(() -> {
                AreaMachineBlockEntity machine = EnergyBalanceTests.at(helper, at, AreaMachineBlockEntity.class);
                helper.assertTrue(apple[0].isAlive(), "an item that lay in the area of the " + nameOf(machine) + " is gone");
                helper.assertTrue(orb[0].isAlive(), "an orb that lay in the area of the " + nameOf(machine) + " is gone");
                helper.assertTrue(machine.box().isInside(apple[0].blockPosition()) && machine.box().isInside(orb[0].blockPosition()),
                        "the rig: they lie in the area");
                apple[0].discard();
                orb[0].discard();
                helper.setBlock(at.above(), Blocks.AIR);
                helper.setBlock(at, Blocks.AIR);
            });
        }
        steps.thenSucceed();
    }

    /** Ticks a machine has to do something about what a hand put into its area: a look, the first block of a kind, and some to spare. */
    private static final int AT_ONCE_BY_HAND = 60;
    /** And within so many it is at it: the tick it hears of a change, and the next. */
    private static final int HEARS_WITHIN = 2;

    /** The Arc Pylon hears of no mob, it asks who is there each time an idle machine looks up. */
    private static int hearsWithin(AreaMachineBlockEntity machine) {
        return machine instanceof ArcPylonBlockEntity ? ServerConfig.idleRecheckTicks() + 1 : HEARS_WITHIN;
    }

    /**
     * A machine a player has set down and left alone, which found nothing and sleeps, takes at once what a player then puts into the area
     * it has by itself: a block before the face of the Block Shifter, a bucket of lava under the Pump, bone meal on a crop beside the
     * Harvester, a mob beside the Arc Pylon. All of it by hand, and the machine facing each way. While it is at that it does not say that
     * there is nothing, not even for the block it has to learn first.
     */
    @GameTest(template = ARENA, timeoutTicks = 2400)
    public static void whatAHandPutsIntoItsFirstAreaIsTakenAtOnce(GameTestHelper helper) {
        BlockPos floor = new BlockPos(4, 3, 4);
        BlockPos at = floor.above();
        List<String> wrong = new ArrayList<>();
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        GameTestSequence steps = helper.startSequence();
        for (Block block : machines(helper)) {
            for (Direction looks : Direction.Plane.HORIZONTAL) {
                AreaMachineBlockEntity[] machine = new AreaMachineBlockEntity[1];
                // A step that fails is followed by the next in the same tick, which would end the whole server on a null.
                BooleanSupplier[] taken = {() -> false};
                long[] put = new long[1];
                long[] emptyFor = new long[1];
                steps.thenExecute(() -> {
                    clear(helper);
                    helper.setBlock(floor, Blocks.STONE);
                    player.setYRot(looks.toYRot());
                    machine[0] = WorldMachineRigs.placedBy(helper, player, block, floor, AreaMachineBlockEntity.class);
                }).thenIdle(AT_ONCE_BY_HAND).thenExecute(() -> {
                    String who = nameOf(machine[0]) + ", its player looking " + looks;
                    Halt idle = machine[0].halt();
                    if (!EnumSet.of(Halt.NOTHING_TO_BREAK, Halt.NO_SOURCE, Halt.NOTHING_RIPE, Halt.NO_TARGET).contains(idle)) {
                        wrong.add(who + " says " + idle + " with nothing there");
                    }
                    WorldMachineRigs.power(machine[0]);
                    taken[0] = byHand(helper, player, machine[0], at);
                    helper.assertTrue(!taken[0].getAsBoolean(), "the rig: what was put there by hand is there, for the " + who);
                    put[0] = helper.getLevel().getGameTime();
                    emptyFor[0] = 0;
                }).thenExecuteFor(AT_ONCE_BY_HAND, () -> {
                    if (!taken[0].getAsBoolean() && machine[0].halt() != Halt.NONE) {
                        emptyFor[0] = helper.getLevel().getGameTime() - put[0];
                    }
                }).thenExecute(() -> {
                    if (emptyFor[0] > hearsWithin(machine[0])) {
                        wrong.add(nameOf(machine[0]) + ", its player looking " + looks + ", says nothing is there for " + emptyFor[0] + " ticks");
                    }
                    if (!taken[0].getAsBoolean()) {
                        wrong.add(nameOf(machine[0]) + ", its player looking " + looks + ", left it there and says " + machine[0].halt() + "; mobs there: "
                                + Plot.all(helper, Mob.class).stream().map(mob -> mob + " with " + mob.getHealth() + " of " + mob.getMaxHealth()).toList());
                    }
                });
            }
        }
        steps.thenExecute(() -> {
            clear(helper);
            helper.assertTrue(wrong.isEmpty(), "put there by hand " + AT_ONCE_BY_HAND + " ticks ago: " + wrong);
        }).thenSucceed();
    }

    /**
     * A machine that finds nothing says beside it on which side of itself its area lies and how far away, as it is seen from before its
     * face: a block put down on another side is none of its business. On every side, near and far, and facing each way.
     */
    @GameTest(template = ARENA, timeoutTicks = 1200)
    public static void aMachineThatFindsNothingSaysWhereItsAreaLies(GameTestHelper helper) {
        BlockPos floor = new BlockPos(4, 1, 4);
        List<String> wrong = new ArrayList<>();
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        GameTestSequence steps = helper.startSequence();
        Map<Class<?>, String> first = Map.of(BlockShifterBlockEntity.class, "Area: 1×1×1, 1 block in front of the machine",
                PumpBlockEntity.class, "Area: 5×5×5, 1 to 5 blocks below the machine", HarvesterBlockEntity.class, "Area: 5×3×5, around the machine",
                ArcPylonBlockEntity.class, "Area: 5×5×5, around the machine");
        Map<RelativeSide, String> sides = Map.of(RelativeSide.FRONT, " in front of the machine", RelativeSide.BACK, " behind the machine",
                RelativeSide.LEFT, " to the left", RelativeSide.RIGHT, " to the right", RelativeSide.TOP, " above the machine",
                RelativeSide.BOTTOM, " below the machine");
        for (Block block : machines(helper)) {
            for (Direction looks : Direction.Plane.HORIZONTAL) {
                steps.thenExecute(() -> {
                    clear(helper);
                    player.setYRot(looks.toYRot());
                    WorldMachineRigs.placedBy(helper, player, block, floor, AreaMachineBlockEntity.class);
                }).thenIdle(AT_ONCE_BY_HAND).thenExecute(() -> {
                    LogicPadTests.rightClick(helper, player, floor.above(), false);
                    if (!(player.containerMenu instanceof AreaMachineMenu<?> window)) {
                        throw new GameTestAssertException("the rig: no window of " + block + " is open");
                    }
                    AreaMachineBlockEntity machine = EnergyBalanceTests.at(helper, floor.above(), AreaMachineBlockEntity.class);
                    String who = nameOf(machine) + ", its player looking " + looks;
                    List<String> said = window.statusTooltip().stream().map(Component::getString).toList();
                    if (said.size() != 3 || !said.getLast().equals(first.get(machine.getClass()))) {
                        wrong.add(who + " says " + said + " and not " + first.get(machine.getClass()));
                    }
                    for (RelativeSide side : RelativeSide.all()) {
                        // Whoever placed it stands before its face and looks the other way: their left is what the side panel calls its left.
                        Direction way = side.toDirection(looks.getOpposite());
                        machine.setArea(new WorkArea(1, 1, 1, 2 * way.getStepX(), 2 * way.getStepY(), 2 * way.getStepZ()));
                        String near = window.whereItLies().getString();
                        machine.setArea(new WorkArea(3, 3, 3, 3 * way.getStepX(), 3 * way.getStepY(), 3 * way.getStepZ()));
                        String far = window.whereItLies().getString();
                        if (!near.equals("Area: 1×1×1, 2 blocks" + sides.get(side)) || !far.equals("Area: 3×3×3, 2 to 4 blocks" + sides.get(side))) {
                            wrong.add(who + ", its area on the side " + side + ": " + near + "; " + far);
                        }
                    }
                    machine.setArea(new WorkArea(1, 1, 1, 0, 3, 0).with(3, 4));
                    if (!window.whereItLies().getString().matches("Area: 1×1×1, 4 blocks[a-z ]+, 3 blocks above the machine")) {
                        wrong.add(who + ", its area on two sides: " + window.whereItLies().getString());
                    }
                    player.closeContainer();
                });
            }
        }
        steps.thenExecute(() -> {
            clear(helper);
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " windows say wrongly where the area lies: " + wrong);
        }).thenSucceed();
    }

    private static void clear(GameTestHelper helper) {
        Plot.all(helper, Mob.class).forEach(Entity::discard);
        Plot.all(helper, ItemEntity.class).forEach(Entity::discard);
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(1, 2, 1), new BlockPos(7, 7, 7))) {
            helper.setBlock(pos.immutable(), Blocks.AIR);
        }
    }

    /** Puts there by hand what this machine is for, and says how to tell that it was taken. */
    private static BooleanSupplier byHand(GameTestHelper helper, ServerPlayer player, AreaMachineBlockEntity machine, BlockPos at) {
        if (machine instanceof BlockShifterBlockEntity) {
            BlockPos before = at.relative(machine.getBlockState().getValue(MachineBlock.FACING));
            helper.setBlock(before.below(), Blocks.STONE);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.MACHINE_CASING.get()));
            LogicPadTests.rightClick(helper, player, before.below(), false);
            return () -> helper.getBlockState(before).isAir();
        }
        if (machine instanceof PumpBlockEntity) {
            WorldMachineRigs.setMode(machine, "drain"); // a single block of lava is no endless pool, which is all that the other mode takes
            BlockPos hole = at.offset(2, -2, 0);
            Direction.Plane.HORIZONTAL.forEach(side -> helper.setBlock(hole.relative(side), Blocks.STONE));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LAVA_BUCKET));
            GearRigs.stand(helper, player, hole.above(2).getBottomCenter(), hole.below());
            GearRigs.useInTheAir(helper, player, false);
            return () -> !helper.getBlockState(hole).getFluidState().isSource();
        }
        if (machine instanceof HarvesterBlockEntity) {
            BlockPos crop = at.east();
            helper.setBlock(crop.below(), Blocks.FARMLAND);
            helper.setBlock(crop, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE - 1));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BONE_MEAL));
            LogicPadTests.rightClick(helper, player, crop, false);
            return () -> helper.getBlockState(crop).getValue(CropBlock.AGE) < CropBlock.MAX_AGE - 1;
        }
        if (machine instanceof ArcPylonBlockEntity) {
            BlockPos ground = at.offset(2, -1, 0);
            helper.setBlock(ground, Blocks.STONE);
            // Nothing rides on a creeper or brings one along; one zombie in four hundred comes on a chicken.
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CREEPER_SPAWN_EGG));
            LogicPadTests.rightClick(helper, player, ground, false);
            List<Mob> mobs = Plot.all(helper, Mob.class);
            helper.assertValueEqual(mobs.size(), 1, "the rig: mobs out of the egg");
            // One that walks is out of the area before the pylon asks, now and then: another test's player stands within its sight.
            mobs.getFirst().setNoAi(true);
            return () -> mobs.getFirst().getHealth() < mobs.getFirst().getMaxHealth();
        }
        throw new GameTestAssertException("nothing here puts by hand what the " + nameOf(machine) + " is for");
    }

    /**
     * The size of an area goes with the upgrade tier and its range can be set on x, y and z; speed
     * comes from the upgrades. The largest area works at the pace of the smallest, or a tier would be
     * no more than a range upgrade. So a tier makes the area and the batch larger and no operation
     * shorter, on every one of them.
     */
    @GameTest(template = PLATFORM)
    public static void aTierMakesTheAreaAndTheBatchLargerAndNothingFaster(GameTestHelper helper) {
        for (Block block : machines(helper)) {
            AreaMachineBlockEntity machine = WorldMachineRigs.stand(helper, MACHINE, block, AreaMachineBlockEntity.class);
            int batch = machine.maxBatch();
            int ticks = machine.ticksForOperation(100);
            for (MachineTier tier : MachineTier.values()) {
                machine.tierSlot().setStackInSlot(0, upgradeTo(tier));
                String of = nameOf(machine) + " with the tier " + tier;
                int edge = EDGES[tier.ordinal()];
                for (int index = 0; index < WorkArea.NUMBERS; index++) {
                    machine.setAreaNumber(index, 999);
                    helper.assertValueEqual(machine.area().number(index), edge, of + ", the most of number " + index);
                    machine.setAreaNumber(index, -999);
                    helper.assertValueEqual(machine.area().number(index), index < 3 ? 1 : -edge, of + ", the least of number " + index);
                }
                helper.assertValueEqual(machine.maxBatch(), batch * AT_ONCE[tier.ordinal()], of + ", its batch");
                helper.assertValueEqual(machine.ticksForOperation(100), ticks, of + ", its ticks an operation");
            }
            helper.setBlock(MACHINE, Blocks.AIR);
        }
        helper.succeed();
    }

    /** With every upgrade in, each of them ends an operation in a whole number of ticks: rounded up, a tick of two was half wasted. */
    @GameTest(template = PLATFORM)
    public static void everyUpgradeInWastesNoTickToRounding(GameTestHelper helper) {
        for (Block block : machines(helper)) {
            AreaMachineBlockEntity machine = WorldMachineRigs.stand(helper, MACHINE, block, AreaMachineBlockEntity.class);
            EnergyBalanceTests.fit(machine, true);
            EnergyBalanceTests.prime(machine);
            int ticks = machine instanceof SearchingMachineBlockEntity searching ? searching.baseTicks() : ((ArcPylonBlockEntity) machine).baseTicks();
            helper.assertValueEqual(machine.ticksForOperation(ticks) * 9, ticks, nameOf(machine) + ", ticks at nine times the speed, nine times over");
            helper.assertValueEqual(machine.maxBatch(), 9 * 14, nameOf(machine) + ", what it takes at once");
            helper.setBlock(MACHINE, Blocks.AIR);
        }
        helper.succeed();
    }

    /** They had nine slots before 2027-01-01: what lay in those of a world of before lies there, and the rest is open. */
    @GameTest(template = PLATFORM)
    public static void whatLayInNineSlotsIsThereInSixteen(GameTestHelper helper) {
        List<String> gather = new ArrayList<>();
        for (Block block : machines(helper)) {
            AreaMachineBlockEntity machine = WorldMachineRigs.stand(helper, MACHINE, block, AreaMachineBlockEntity.class);
            if (machine.outputHandler().getSlots() == 1) {
                helper.setBlock(MACHINE, Blocks.AIR);
                continue;
            }
            gather.add(nameOf(machine));
            ListTag items = new ListTag();
            for (int slot = 0; slot < 9; slot++) {
                CompoundTag item = (CompoundTag) new ItemStack(Items.DIAMOND, slot + 1).save(helper.getLevel().registryAccess());
                item.putInt("Slot", slot);
                items.add(item);
            }
            CompoundTag nine = new CompoundTag();
            nine.putInt("Size", 9);
            nine.put("Items", items);
            AreaMachineBlockEntity back = (AreaMachineBlockEntity) Saves.reload(helper, MACHINE, saved -> {
                helper.assertTrue(saved.contains("Outputs"), "the rig: " + nameOf(machine) + " saves its results as " + saved.getAllKeys());
                saved.put("Outputs", nine);
            });
            helper.assertValueEqual(back.outputHandler().getSlots(), 16, nameOf(back) + ", its slots");
            for (int slot = 0; slot < 16; slot++) {
                helper.assertValueEqual(back.outputHandler().getStackInSlot(slot).getCount(), slot < 9 ? slot + 1 : 0, nameOf(back) + ", slot " + slot);
            }
            helper.setBlock(MACHINE, Blocks.AIR);
        }
        helper.assertValueEqual(gather.size(), 3, "the machines that gather, of " + gather);
        helper.succeed();
    }

    /** A tier taken out for a minute does not cost its owner the numbers they set. */
    @GameTest(template = PLATFORM)
    public static void anAreaIsThereAgainWhenItsTierComesBack(GameTestHelper helper) {
        for (Block block : machines(helper)) {
            AreaMachineBlockEntity machine = WorldMachineRigs.stand(helper, MACHINE, block, AreaMachineBlockEntity.class);
            machine.tierSlot().setStackInSlot(0, upgradeTo(MachineTier.ULTIMATE));
            WorkArea wide = new WorkArea(33, 9, 21, 4, -12, 30);
            for (int index = 0; index < WorkArea.NUMBERS; index++) {
                machine.setAreaNumber(index, wide.number(index));
            }
            helper.assertValueEqual(machine.area(), wide, nameOf(machine) + ", the area it was given");
            machine.tierSlot().setStackInSlot(0, ItemStack.EMPTY);
            helper.assertValueEqual(machine.area(), new WorkArea(5, 5, 5, 4, -5, 5), nameOf(machine) + " without its tier");
            helper.assertValueEqual(machine.box(), machine.area().around(machine.getBlockPos()), nameOf(machine) + ", the box it works then");
            machine.tierSlot().setStackInSlot(0, upgradeTo(MachineTier.ULTIMATE));
            helper.assertValueEqual(machine.area(), wide, nameOf(machine) + " with its tier back");
            helper.setBlock(MACHINE, Blocks.AIR);
        }
        helper.succeed();
    }

    /** The area and what its button says come back from a save, and a Config Card carries both to the next one. */
    @GameTest(template = PLATFORM)
    public static void theAreaAndTheModeComeBackFromASaveAndGoOnACard(GameTestHelper helper) {
        BlockPos next = new BlockPos(4, 2, 4);
        for (Block block : machines(helper)) {
            AreaMachineBlockEntity machine = WorldMachineRigs.stand(helper, MACHINE, block, AreaMachineBlockEntity.class);
            WorkArea small = new WorkArea(3, 2, 1, -1, 2, 1);
            for (int index = 0; index < WorkArea.NUMBERS; index++) {
                machine.setAreaNumber(index, small.number(index));
            }
            int last = machine.modes().size() - 1;
            machine.setMode(last);
            AreaMachineBlockEntity back = (AreaMachineBlockEntity) Saves.reload(helper, MACHINE);
            helper.assertValueEqual(back.area(), small, nameOf(back) + ", the area after a load");
            helper.assertValueEqual(back.mode(), last, nameOf(back) + ", the mode after a load");

            AreaMachineBlockEntity other = WorldMachineRigs.stand(helper, next, block, AreaMachineBlockEntity.class);
            MachineConfigSnapshot.copyOf(back).applyTo(other);
            helper.assertValueEqual(other.area(), small, nameOf(back) + ", the area off a card");
            helper.assertValueEqual(other.mode(), last, nameOf(back) + ", the mode off a card");

            // One nobody has set stays in front of whatever machine the card is used on.
            back.setArea(null);
            MachineConfigSnapshot.copyOf(back).applyTo(other);
            WorldMachineRigs.put(helper, MACHINE, block);
            helper.assertValueEqual(other.area(), EnergyBalanceTests.at(helper, MACHINE, AreaMachineBlockEntity.class).area(),
                    nameOf(back) + ", no area of its own off a card");
            helper.setBlock(MACHINE, Blocks.AIR);
            helper.setBlock(next, Blocks.AIR);
        }
        helper.succeed();
    }

    /**
     * The outline in the world is drawn from the machine as the client has it: an area set in another
     * player's window or off a card and a tier in or out reach whoever watches it.
     */
    @GameTest(template = ARENA)
    public static void whoWatchesAMachineHearsOfItsNewArea(GameTestHelper helper) {
        List<AreaMachineBlockEntity> all = new ArrayList<>();
        Map<String, Consumer<AreaMachineBlockEntity>> ways = new LinkedHashMap<>();
        ways.put("a number of its area", machine -> machine.setAreaNumber(0, machine.area().number(0) == 1 ? 2 : 1));
        ways.put("a tier", machine -> machine.tierSlot().setStackInSlot(0, upgradeTo(MachineTier.IRON)));
        ways.put("an area off a card", machine -> machine.setArea(new WorkArea(3, 2, 1, -1, 2, 1)));
        ways.put("the area it began with off a card", machine -> machine.setArea(null));
        List<String> wrong = new ArrayList<>();
        var sequence = helper.startSequence().thenExecute(() -> {
            for (Block block : machines(helper)) {
                BlockPos at = new BlockPos(1 + 3 * (all.size() % 3), 2, 1 + 4 * (all.size() / 3));
                helper.setBlock(at, block);
                all.add(EnergyBalanceTests.at(helper, at, AreaMachineBlockEntity.class));
            }
        });
        ways.forEach((what, way) -> sequence.thenIdle(3).thenExecute(() -> {
            for (AreaMachineBlockEntity machine : all) {
                helper.assertTrue(!Told.queued(helper, machine.getBlockPos()), "the rig: " + nameOf(machine) + " is quiet before " + what);
                way.accept(machine);
                AreaMachineBlockEntity theirs = (AreaMachineBlockEntity) ((EntityBlock) machine.getBlockState().getBlock())
                        .newBlockEntity(machine.getBlockPos(), machine.getBlockState());
                theirs.handleUpdateTag(machine.getUpdateTag(helper.getLevel().registryAccess()), helper.getLevel().registryAccess());
                if (!Told.queued(helper, machine.getBlockPos()) || !theirs.area().equals(machine.area())) {
                    wrong.add(nameOf(machine) + ", " + what);
                }
            }
        }));
        sequence.thenExecute(() -> helper.assertTrue(wrong.isEmpty(), "a client is told nothing of: " + wrong)).thenSucceed();
    }

    /**
     * A machine that is broken, given another area or loaded again is told of no change where it
     * worked before: what it is told goes by a list, and one forgotten on it is held in memory
     * with everything in it for as long as the world runs.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 60)
    public static void aMachineThatGoesLetsGoOfItsArea(GameTestHelper helper) {
        List<Block> searching = machines(helper).stream().filter(block -> {
            WorldMachineRigs.put(helper, MACHINE, block);
            boolean searches = helper.getBlockEntity(MACHINE) instanceof SearchingMachineBlockEntity;
            helper.setBlock(MACHINE, Blocks.AIR);
            return searches;
        }).toList();
        helper.assertTrue(searching.size() >= 3, "the walk found the machines that search: " + searching);
        var steps = helper.startSequence();
        for (Block block : searching) {
            SearchingMachineBlockEntity[] stood = new SearchingMachineBlockEntity[2];
            steps.thenExecute(() -> {
                stood[0] = WorldMachineRigs.stand(helper, MACHINE, block, SearchingMachineBlockEntity.class);
                stood[0].setArea(new WorkArea(5, 5, 5, 0, 0, 0));
            }).thenIdle(3).thenExecute(() -> {
                int chunks = chunksOf(stood[0]);
                helper.assertValueEqual(AreaWatch.chunksWatchedFor(stood[0]), chunks, nameOf(stood[0]) + ", the chunks it is told of");
                stood[0].setArea(new WorkArea(1, 1, 1, 1, 0, 0));
            }).thenIdle(3).thenExecute(() -> {
                helper.assertValueEqual(AreaWatch.chunksWatchedFor(stood[0]), 1, nameOf(stood[0]) + " with an area of one block");
                stood[1] = (SearchingMachineBlockEntity) Saves.reload(helper, MACHINE);
            }).thenIdle(3).thenExecute(() -> {
                helper.assertValueEqual(AreaWatch.chunksWatchedFor(stood[0]), 0, nameOf(stood[0]) + ", the one before a load");
                helper.assertValueEqual(AreaWatch.chunksWatchedFor(stood[1]), 1, nameOf(stood[0]) + ", the one after a load");
                helper.setBlock(MACHINE, Blocks.AIR);
                helper.assertValueEqual(AreaWatch.chunksWatchedFor(stood[1]), 0, nameOf(stood[0]) + " that was taken down");
            });
        }
        steps.thenSucceed();
    }

    /**
     * What looking costs: a Pump with the largest area there is, a puddle that would run dry in
     * every corner of it and nothing to do. The figures are a reading; the limit is the ticks a
     * pass takes, which come to its positions shared out at 1,024 a tick, however many puddles
     * there are. Each of them used to cost a pass of its own.
     */
    @GameTest(template = FIELD)
    public static void theLargestAreaIsLookedThroughInTwoSeconds(GameTestHelper helper) {
        BlockPos at = new BlockPos(12, 2, 12);
        ServerLevel level = helper.getLevel();
        PumpBlockEntity pump = WorldMachineRigs.stand(helper, at, ModBlocks.PUMP.get(), PumpBlockEntity.class);
        pump.tierSlot().setStackInSlot(0, upgradeTo(MachineTier.ULTIMATE));
        WorkArea largest = new WorkArea(33, 33, 33, 0, 16, 0);
        List<BlockPos> puddles = new ArrayList<>();
        for (int x = 2; x <= 22; x += 5) {
            for (int z = 2; z <= 22; z += 5) {
                for (int y = 4; y <= 20; y += 4) {
                    puddles.add(new BlockPos(x, y, z));
                }
            }
        }
        // Set and gone again in one tick, so none of them ever runs.
        puddles.forEach(pos -> helper.setBlock(pos, Blocks.STONE_SLAB.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true)));
        int passes = 120;
        int warm = 20;
        int ticks = 0;
        long looking = 0;
        for (int pass = 0; pass < passes; pass++) {
            pump.setArea(largest);
            ticks = 0;
            long start = System.nanoTime();
            do {
                pump.serverTick(level, pump.getBlockPos(), pump.getBlockState());
                ticks++;
            } while (pump.halt() == Halt.LOOKING && ticks < 1_000);
            looking += pass < warm ? 0 : System.nanoTime() - start;
        }
        WorldMachineRigs.assertHalt(helper, pump, Halt.NOT_ENDLESS, "over " + puddles.size() + " puddles");

        int calls = 20_000;
        long asleep = nanosOf(calls, () -> pump.serverTick(level, pump.getBlockPos(), pump.getBlockState()));
        BlockState stone = Blocks.STONE.defaultBlockState();
        long inside = nanosOf(calls, () -> AreaWatch.onNeighborNotify(new BlockEvent.NeighborNotifyEvent(level,
                helper.absolutePos(at.above(3)), stone, EnumSet.allOf(Direction.class), false)));
        long outside = nanosOf(calls, () -> AreaWatch.onNeighborNotify(new BlockEvent.NeighborNotifyEvent(level,
                helper.absolutePos(at).offset(0, 0, 1_000_000), stone, EnumSet.allOf(Direction.class), false)));
        puddles.forEach(pos -> helper.setBlock(pos, Blocks.AIR));
        ActualGenerators.LOGGER.info("[perf] an area of 33 x 33 x 33 ({} positions, {} puddles in it): looked through in {} ticks"
                        + " at {} ns a tick; asleep {} ns a tick; a block that changes in it {} ns, one that changes elsewhere {} ns",
                33 * 33 * 33, puddles.size(), ticks, looking / ((passes - warm) * (long) ticks), asleep, inside, outside);
        helper.assertTrue(ticks <= 60, "a pass through the largest area with " + puddles.size() + " puddles in it took " + ticks
                + " ticks, where its positions come to 40");
        helper.succeed();
    }

    private static long nanosOf(int calls, Runnable call) {
        for (int warm = 0; warm < calls / 10; warm++) {
            call.run();
        }
        long start = System.nanoTime();
        for (int done = 0; done < calls; done++) {
            call.run();
        }
        return (System.nanoTime() - start) / calls;
    }

    private static int chunksOf(AreaMachineBlockEntity machine) {
        var box = machine.box();
        return ((box.maxX() >> 4) - (box.minX() >> 4) + 1) * ((box.maxZ() >> 4) - (box.minZ() >> 4) + 1);
    }
}
