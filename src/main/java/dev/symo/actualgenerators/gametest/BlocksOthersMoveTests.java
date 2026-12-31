package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.LogicPadBlock;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Our blocks moved, copied, overwritten and turned by a command, a structure or another mod's tool, which
 * all go past a player's hand (2026-12-26): what a block holds is neither there twice nor gone, a copy
 * works for nobody else's box, and a turned building has its pads and hatches on the side they were.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class BlocksOthersMoveTests {
    private static final String ARENA = "arena";
    static final BlockPos FROM = new BlockPos(2, 2, 2);
    private static final BlockPos TO = new BlockPos(6, 2, 6);
    private static final int KEPT_AT_LEAST = 20;

    private BlocksOthersMoveTests() {
    }

    /** {@code /clone … move} left the items behind on the floor as well as in the copy, and {@code /setblock} spilled them. */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void whatABlockHoldsIsThereOnceAfterACommandMovedIt(GameTestHelper helper) {
        int[] held = new int[1];
        forEachOfOurs(helper, (block, name) -> {
            fill(helper, FROM);
            int full = stones(helper, FROM);
            command(helper, "clone " + at(helper, FROM.below()) + " " + at(helper, FROM.above()) + " " + at(helper, TO.below()) + " replace move");
            helper.assertBlockPresent(Blocks.AIR, FROM);
            helper.assertBlockPresent(block, TO);
            helper.assertValueEqual(lying(helper), List.of(), name + ": on the floor after it was moved");
            helper.assertValueEqual(stones(helper, TO), full, name + ": stones in it after it was moved");
            command(helper, "setblock " + at(helper, TO) + " minecraft:glass");
            helper.assertValueEqual(lying(helper), List.of(), name + ": on the floor after a command put glass in its place");
            held[0] += full > 0 ? 1 : 0;
        }, () -> helper.assertTrue(held[0] >= KEPT_AT_LEAST, "the rig: " + held[0] + " blocks held something"));
    }

    /**
     * A mod that lets a player carry a block takes its data off first and then the block, and where it is set down puts a block entity
     * read from that data over the one that came with the block. What was in it is there once, and none of it on the floor.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void whatABlockHoldsIsThereOnceAfterAPlayerCarriedIt(GameTestHelper helper) {
        int[] held = new int[1];
        forEachOfOurs(helper, (block, name) -> {
            BlockState state = helper.getBlockState(FROM);
            if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
                // Two blocks high, and what is carried is one.
                return;
            }
            fill(helper, FROM);
            int full = stones(helper, FROM);
            ServerLevel level = helper.getLevel();
            BlockPos from = helper.absolutePos(FROM);
            BlockPos to = helper.absolutePos(TO);
            CompoundTag saved = helper.getBlockEntity(FROM).saveWithId(level.registryAccess());
            level.removeBlockEntity(from);
            level.removeBlock(from, false);
            helper.assertValueEqual(lying(helper), List.of(), name + ": on the floor after it was picked up");
            helper.setBlock(TO.below(), Blocks.STONE);
            level.setBlockAndUpdate(to, state);
            BlockEntity carried = BlockEntity.loadStatic(to, state, saved, level.registryAccess());
            helper.assertTrue(carried != null, "the rig: " + name + " comes back out of its data");
            level.setBlockEntity(carried);
            level.updateNeighborsAt(to.below(), block);
            helper.assertBlockPresent(block, TO);
            helper.assertTrue(helper.getBlockEntity(TO) == carried && !carried.isRemoved(), name + ": what was carried is not what stands there");
            helper.assertValueEqual(stones(helper, TO), full, name + ": stones in it after it was set down");
            helper.assertValueEqual(lying(helper), List.of(), name + ": on the floor after it was set down");
            held[0] += full > 0 ? 1 : 0;
        }, () -> helper.assertTrue(held[0] >= KEPT_AT_LEAST, "the rig: " + held[0] + " blocks held something"));
    }

    /**
     * The other two ways past a hand: {@code /fill}, and a building with a block that has data of its own in that place.
     * Neither spills what it takes away. Where a building has a plain block the game empties nobody, and a chest spills as well.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void whatABlockHoldsIsGoneWithItUnderAFillOrABuilding(GameTestHelper helper) {
        int[] held = new int[1];
        forEachOfOurs(helper, (block, name) -> {
            BlockState state = helper.getBlockState(FROM);
            fill(helper, FROM);
            held[0] += stones(helper, FROM) > 0 ? 1 : 0;
            command(helper, "fill " + at(helper, FROM) + " " + at(helper, FROM) + " minecraft:glass");
            helper.assertBlockPresent(Blocks.GLASS, FROM);
            helper.assertValueEqual(lying(helper), List.of(), name + ": on the floor after /fill put glass in its place");
            StructureTemplate barrel = new StructureTemplate();
            helper.setBlock(FROM, Blocks.BARREL);
            barrel.fillFromWorld(helper.getLevel(), helper.absolutePos(FROM), new BlockPos(1, 1, 1), false, null);
            helper.setBlock(FROM, state);
            fill(helper, FROM);
            barrel.placeInWorld(helper.getLevel(), helper.absolutePos(FROM), helper.absolutePos(FROM), new StructurePlaceSettings(), RandomSource.create(1),
                    Block.UPDATE_CLIENTS);
            helper.assertBlockPresent(Blocks.BARREL, FROM);
            helper.assertValueEqual(lying(helper), List.of(), name + ": on the floor after a building with a barrel in its place");
        }, () -> helper.assertTrue(held[0] >= KEPT_AT_LEAST, "the rig: " + held[0] + " blocks held something"));
    }

    /** Data with fewer slots than the block has, out of {@code /data} or another mod's hands, was a crash at the block's next tick. */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aBlockKeepsItsSlotsWhateverItsDataSays(GameTestHelper helper) {
        int[] with = new int[1];
        forEachOfOurs(helper, (block, name) -> {
            BlockEntity entity = helper.getBlockEntity(FROM);
            CompoundTag saved = entity.saveWithFullMetadata(helper.getLevel().registryAccess());
            Set<String> before = sizes(saved);
            slots(saved, "", (key, slots) -> {
                slots.putInt("Size", 0);
                slots.put("Items", new ListTag());
            });
            entity.loadWithComponents(saved, helper.getLevel().registryAccess());
            helper.assertValueEqual(sizes(entity.saveWithFullMetadata(helper.getLevel().registryAccess())), before, name + ": its slots");
            with[0] += before.isEmpty() ? 0 : 1;
        }, () -> helper.assertTrue(with[0] >= KEPT_AT_LEAST, "the rig: " + with[0] + " blocks with slots"));
    }

    /** Every block of ours that looks some way, or lies some way, does the other way in a building that was turned or mirrored. */
    @GameTest(template = ARENA)
    public static void everyBlockThatLooksSomewhereTurnsWithItsBuilding(GameTestHelper helper) {
        List<String> stay = new ArrayList<>();
        int looked = 0;
        int lying = 0;
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            BlockState state = entry.get().defaultBlockState();
            for (Property<?> property : state.getProperties()) {
                if (property == BlockStateProperties.AXIS) {
                    lying++;
                    for (Direction.Axis axis : Direction.Axis.values()) {
                        for (Rotation rotation : Rotation.values()) {
                            Direction.Axis turned = rotation.rotate(Direction.get(Direction.AxisDirection.POSITIVE, axis)).getAxis();
                            if (state.setValue(BlockStateProperties.AXIS, axis).rotate(rotation).getValue(BlockStateProperties.AXIS) != turned) {
                                stay.add(entry.getId() + " " + axis + " " + rotation);
                            }
                        }
                    }
                }
                if (!(property instanceof DirectionProperty facing)) {
                    continue;
                }
                looked++;
                for (Direction side : facing.getPossibleValues()) {
                    BlockState turned = state.setValue(facing, side);
                    for (Rotation rotation : Rotation.values()) {
                        if (turned.rotate(rotation).getValue(facing) != rotation.rotate(side)) {
                            stay.add(entry.getId() + " " + side + " " + rotation);
                        }
                    }
                    for (Mirror mirror : Mirror.values()) {
                        if (turned.mirror(mirror).getValue(facing) != mirror.mirror(side)) {
                            stay.add(entry.getId() + " " + side + " " + mirror);
                        }
                    }
                }
            }
        }
        helper.assertTrue(looked >= KEPT_AT_LEAST && lying > 0, "the rig: blocks that look somewhere, " + looked + ", that lie some way, " + lying);
        helper.assertValueEqual(stay, List.of(), "blocks that do not turn");
        helper.succeed();
    }

    /** A pad in a turned building lay on the floor and its settings were gone: its block showed the old side. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void thePadsOfATurnedBuildingAreOnTheSideTheyWere(GameTestHelper helper) {
        var sequence = helper.startSequence();
        for (Mirror mirror : Mirror.values()) {
            // Two sides next to each other are mirrored into what a quarter turn makes of them as well.
            List<Direction> sides = mirror == Mirror.NONE ? List.of(Direction.NORTH, Direction.EAST, Direction.UP) : List.of(Direction.EAST, Direction.UP);
            for (Rotation rotation : Rotation.values()) {
                sequence.thenExecuteAfter(1, () -> {
                    String how = mirror + " " + rotation;
                    empty(helper);
                    BlockState pads = ModBlocks.LOGIC_PAD.get().defaultBlockState();
                    for (Direction side : sides) {
                        helper.setBlock(FROM.relative(side), Blocks.STONE);
                        pads = pads.setValue(LogicPadBlock.FACE_PROPERTIES.get(side), true);
                    }
                    helper.setBlock(FROM, pads);
                    sides.forEach(side -> pad(helper, FROM, side, how).setLabel("on " + side));
                    ServerLevel level = helper.getLevel();
                    StructureTemplate building = new StructureTemplate();
                    building.fillFromWorld(level, helper.absolutePos(FROM.offset(-1, -1, -1)), new BlockPos(3, 3, 3), false, null);
                    empty(helper);
                    StructurePlaceSettings settings = new StructurePlaceSettings().setMirror(mirror).setRotation(rotation);
                    BlockPos corner = building.getZeroPositionWithTransform(helper.absolutePos(TO.offset(-1, -1, -1)), mirror, rotation);
                    building.placeInWorld(level, corner, corner, settings, RandomSource.create(1), Block.UPDATE_CLIENTS);
                    for (Direction side : sides) {
                        Direction now = rotation.rotate(mirror.mirror(side));
                        helper.assertBlockPresent(Blocks.STONE, TO.relative(now));
                        helper.assertValueEqual(pad(helper, TO, now, how).label(), "on " + side, how + ": the pad that was " + side);
                    }
                }).thenExecuteAfter(8, () -> helper.assertValueEqual(lying(helper), List.of(), mirror + " " + rotation + ": pads on the floor"));
            }
        }
        sequence.thenSucceed();
    }

    /** A hatch of a formed box, copied somewhere else, was a door into that box from there. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aCopyOfAHatchIsNoDoorIntoTheBoxOfTheOther(GameTestHelper helper) {
        BlockPos corner = new BlockPos(1, 1, 1);
        BlockPos apart = new BlockPos(8, 7, 8);
        MultiblockRigs.buildElectricFurnace(helper, corner, ElectricBlastFurnaceBlockEntity.MIN_STOP, ModBlocks.COPPER_HEATING_COIL.get(), pos -> true);
        BlockPos inlet = MultiblockRigs.furnaceInlet(corner, ElectricBlastFurnaceBlockEntity.MIN_STOP);
        helper.setBlock(inlet, ModBlocks.ITEM_INPUT_HATCH.get());
        helper.startSequence()
                .thenIdle(25)
                .thenExecute(() -> {
                    helper.assertTrue(hatch(helper, inlet).controller() != null, "the rig: the box is formed");
                    command(helper, "clone " + at(helper, inlet) + " " + at(helper, inlet) + " " + at(helper, apart));
                    helper.assertTrue(hatch(helper, apart).controller() == null, "a copy that stands apart serves the box of the other");
                    helper.assertTrue(hatch(helper, inlet).controller() != null, "the hatch in the wall no longer does");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ rigs

    interface Look {
        void at(Block block, String name);
    }

    /** Every block of ours with something in it, one a tick, on a stone at {@link #FROM}. */
    static void forEachOfOurs(GameTestHelper helper, Look look, Runnable then) {
        var sequence = helper.startSequence();
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            Block block = entry.get();
            if (!(block instanceof EntityBlock)) {
                continue;
            }
            String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
            sequence.thenExecuteAfter(1, () -> {
                empty(helper);
                helper.setBlock(FROM.below(), Blocks.STONE);
                BlockState state = block.defaultBlockState();
                if (block == ModBlocks.LOGIC_PAD.get()) {
                    state = state.setValue(LogicPadBlock.FACE_PROPERTIES.get(Direction.DOWN), true);
                }
                helper.setBlock(FROM, state);
                if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
                    helper.setBlock(FROM.above(), state.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
                }
                look.at(block, name);
            }).thenIdle(2);
        }
        sequence.thenExecute(then).thenSucceed();
    }

    private static void empty(GameTestHelper helper) {
        // Bare air and no drops: what lies there is what the last block left, and was looked at.
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(0, 1, 0), new BlockPos(9, 8, 9))) {
            if (!helper.getBlockState(pos).isAir()) {
                command(helper, "setblock " + at(helper, pos) + " minecraft:air");
            }
        }
        found(helper).forEach(ItemEntity::discard);
    }

    static void fill(GameTestHelper helper, BlockPos pos) {
        BlockEntity entity = helper.getBlockEntity(pos);
        CompoundTag saved = entity.saveWithFullMetadata(helper.getLevel().registryAccess());
        Tag stone = new ItemStack(Items.STONE).save(helper.getLevel().registryAccess());
        slots(saved, "", (key, slots) -> {
            ListTag items = new ListTag();
            for (int slot = 0; slot < slots.getInt("Size"); slot++) {
                CompoundTag item = (CompoundTag) stone.copy();
                item.putInt("Slot", slot);
                items.add(item);
            }
            slots.put("Items", items);
        });
        entity.loadWithComponents(saved, helper.getLevel().registryAccess());
    }

    private interface Slots {
        void at(String key, CompoundTag slots);
    }

    /** Every set of slots in a save, wherever it is in it. */
    private static void slots(Tag tag, String key, Slots look) {
        if (tag instanceof ListTag list) {
            for (int index = 0; index < list.size(); index++) {
                slots(list.get(index), key + "[" + index + "]", look);
            }
        } else if (tag instanceof CompoundTag compound) {
            if (compound.contains("Size", Tag.TAG_INT) && compound.contains("Items", Tag.TAG_LIST)) {
                look.at(key, compound);
                return;
            }
            for (String inside : List.copyOf(compound.getAllKeys())) {
                slots(compound.get(inside), key + "." + inside, look);
            }
        }
    }

    private static Set<String> sizes(CompoundTag saved) {
        Set<String> sizes = new TreeSet<>();
        slots(saved, "", (key, slots) -> sizes.add(key + "=" + slots.getInt("Size")));
        return sizes;
    }

    private static int stones(GameTestHelper helper, BlockPos pos) {
        int[] stones = new int[1];
        slots(helper.getBlockEntity(pos).saveWithFullMetadata(helper.getLevel().registryAccess()), "",
                (key, slots) -> stones[0] += slots.getList("Items", Tag.TAG_COMPOUND).size());
        return stones[0];
    }

    private static PadFace pad(GameTestHelper helper, BlockPos pos, Direction side, String how) {
        PadFace face = helper.getBlockEntity(pos) instanceof LogicPadBlockEntity pads ? pads.face(side) : null;
        if (face == null) {
            throw new GameTestAssertException(how + ": no pad on the " + side + " side");
        }
        return face;
    }

    private static HatchBlockEntity hatch(GameTestHelper helper, BlockPos pos) {
        if (helper.getBlockEntity(pos) instanceof HatchBlockEntity hatch) {
            return hatch;
        }
        throw new GameTestAssertException("no hatch at " + pos);
    }

    static String at(GameTestHelper helper, BlockPos pos) {
        BlockPos at = helper.absolutePos(pos);
        return at.getX() + " " + at.getY() + " " + at.getZ();
    }

    static void command(GameTestHelper helper, String command) {
        var server = helper.getLevel().getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(helper.getLevel()).withSuppressedOutput(), command);
    }

    private static List<ItemEntity> found(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, AABB.encapsulatingFullBlocks(
                helper.absolutePos(new BlockPos(0, 0, 0)), helper.absolutePos(new BlockPos(9, 9, 9))));
    }

    private static List<String> lying(GameTestHelper helper) {
        return found(helper).stream().map(item -> item.getItem().toString()).toList();
    }
}
