package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.NamePattern;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.network.ClientTag;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.CrateBlockEntity;
import dev.symo.actualgenerators.storage.FluidLayer;
import dev.symo.actualgenerators.storage.FluxRackBlockEntity;
import dev.symo.actualgenerators.storage.StratumTankBlockEntity;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** What clients are told of a block goes with its chunk, and has to be something they can read ({@link ClientTag}). */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class ClientTagTests {
    private static final String EMPTY = "empty";
    private static final BlockPos SPOT = new BlockPos(1, 1, 1);

    private ClientTagTests() {
    }

    /**
     * Each block of ours with every slot full of things that carry a great deal, and a pad on each side of one block with every
     * Filter slot full: written into the chunk's packet and read out of it as a client does.
     */
    @GameTest(template = EMPTY, timeoutTicks = 400)
    public static void whateverLiesInABlockAClientCanReadItsChunk(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        List<String> wrong = new ArrayList<>();
        int filled = 0;
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            BlockState state = entry.get().defaultBlockState();
            if (!state.hasBlockEntity()) {
                continue;
            }
            helper.setBlock(SPOT, state);
            List<ItemStackHandler> slots;
            if (helper.getBlockEntity(SPOT) instanceof LogicPadBlockEntity) {
                slots = new ArrayList<>();
                for (Direction side : Direction.values()) {
                    LogicPadTests.pad(helper, SPOT, side);
                    slots.add(LogicPadTests.face(helper, SPOT, side).filterHandler());
                }
                slots.forEach(filters -> fill(filters, fullFilter(), fullFilter()));
            } else {
                slots = slotsOf(helper.getBlockEntity(SPOT));
                slots.forEach(handler -> fill(handler, paperWith(2_200_000), paperWith(100_000)));
            }
            // A Flux Rack keeps its crystals in no handler.
            FluxRackBlockEntity rack = helper.getBlockEntity(SPOT) instanceof FluxRackBlockEntity cells ? cells : null;
            for (int cell = 0; rack != null && cell < FluxRackBlockEntity.CELLS; cell++) {
                rack.put(cell, carrying(ModItems.fluxCrystals().getFirst().get(), cell == 0 ? 2_200_000 : 100_000));
            }
            filled += slots.isEmpty() && rack == null ? 0 : 1;
            BlockEntity block = helper.getBlockEntity(SPOT);
            CompoundTag told = block.getUpdateTag(registries);
            FriendlyByteBuf chunk = new FriendlyByteBuf(Unpooled.buffer());
            chunk.writeNbt(told);
            int bytes = chunk.readableBytes();
            try {
                CompoundTag read = chunk.readNbt();
                BlockEntity theirs = ((EntityBlock) entry.get()).newBlockEntity(block.getBlockPos(), block.getBlockState());
                theirs.handleUpdateTag(read, registries);
            } catch (RuntimeException e) {
                wrong.add(entry.getId().getPath() + ", " + bytes + " bytes (" + e.getMessage() + ")");
            }
            // Nothing of it is to drop when the next one takes the spot.
            slots.forEach(handler -> fill(handler, ItemStack.EMPTY, ItemStack.EMPTY));
            for (int cell = 0; rack != null && cell < FluxRackBlockEntity.CELLS; cell++) {
                rack.take(cell);
            }
        }
        helper.assertTrue(filled > 20, "the rig: only " + filled + " blocks had slots to fill");
        helper.assertTrue(wrong.isEmpty(), "a client is thrown out by the chunk with: " + wrong);
        helper.succeed();
    }

    /**
     * What is taken out of a block is gone from its picture too, the last Flux Crystal of a rack
     * included. Each block of ours with all it holds filled and emptied again: a client that was sent
     * both shows what one shows that was only ever sent the empty block, and the block itself has the
     * state it had. A rack with nothing in it had an empty tag, and a client reads no empty tag.
     */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void whatIsTakenOutOfABlockIsGoneForAClientToo(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        List<String> wrong = new ArrayList<>();
        List<String> seen = new ArrayList<>();
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            BlockState state = entry.get().defaultBlockState();
            if (!state.hasBlockEntity()) {
                continue;
            }
            helper.setBlock(SPOT, state);
            if (helper.getBlockEntity(SPOT) instanceof LogicPadBlockEntity) {
                // A client is told of no Filter in a pad (PadFace.saveForClients), and it holds nothing else.
                helper.setBlock(SPOT, Blocks.AIR);
                continue;
            }
            BlockState empty = helper.getBlockState(SPOT);
            BlockEntity never = client(entry.get(), helper.getBlockEntity(SPOT));
            BlockEntity theirs = client(entry.get(), helper.getBlockEntity(SPOT));
            send(helper.getBlockEntity(SPOT), never, registries);

            contents(helper, true);
            BlockState full = helper.getBlockState(SPOT);
            send(helper.getBlockEntity(SPOT), theirs, registries);
            String name = entry.getId().getPath();
            if (!full.equals(empty) || !theirs.getUpdateTag(registries).equals(never.getUpdateTag(registries))) {
                seen.add(name);
            }

            contents(helper, false);
            send(helper.getBlockEntity(SPOT), theirs, registries);
            if (!helper.getBlockState(SPOT).equals(empty)) {
                wrong.add(name + " stands there as " + helper.getBlockState(SPOT));
            }
            CompoundTag shown = theirs.getUpdateTag(registries);
            CompoundTag meant = never.getUpdateTag(registries);
            if (!shown.equals(meant)) {
                wrong.add(name + " still has " + shown.getAllKeys().stream().filter(key -> !shown.get(key).equals(meant.get(key))).toList());
            }
            helper.setBlock(SPOT, Blocks.AIR);
        }
        helper.assertTrue(seen.size() > 25 && seen.containsAll(List.of("flux_rack", "crate", "stratum_tank", "crystal_charger")),
                "the rig: a client sees what is put into " + seen);
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " blocks are empty and a client still sees something in them: " + wrong);
        helper.succeed();
    }

    /** What a client keeps of a block: one of its own that hears of the server's. */
    private static BlockEntity client(Block block, BlockEntity of) {
        return ((EntityBlock) block).newBlockEntity(of.getBlockPos(), of.getBlockState());
    }

    /** The packet a changed block sends, written and read, and taken as a client takes it. */
    private static void send(BlockEntity block, BlockEntity theirs, HolderLookup.Provider registries) {
        if (!(block.getUpdatePacket() instanceof ClientboundBlockEntityDataPacket packet)) {
            return;
        }
        RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), block.getLevel().registryAccess());
        ClientboundBlockEntityDataPacket.STREAM_CODEC.encode(wire, packet);
        theirs.onDataPacket(null, ClientboundBlockEntityDataPacket.STREAM_CODEC.decode(wire), registries);
    }

    /** Fills every place of the block at {@link #SPOT} that holds something, or empties them all. */
    private static void contents(GameTestHelper helper, boolean full) {
        BlockEntity block = helper.getBlockEntity(SPOT);
        ItemStack paper = full ? new ItemStack(Items.PAPER, 3) : ItemStack.EMPTY;
        slotsOf(block).forEach(handler -> fill(handler, paper, paper));
        if (block instanceof FluxRackBlockEntity rack) {
            for (int cell = 0; cell < FluxRackBlockEntity.CELLS; cell++) {
                if (full) {
                    rack.put(cell, new ItemStack(ModItems.fluxCrystals().getFirst().get()));
                } else {
                    rack.take(cell);
                }
            }
        }
        if (block instanceof CrateBlockEntity crate) {
            if (full) {
                crate.insert(new ItemStack(Items.PAPER), 1_000, false);
            } else {
                crate.extract(0, 1_000, false);
            }
        }
        if (block instanceof MachineBlockEntity machine) {
            machine.energyStorage().setEnergy(full ? machine.energyStorage().capacity() : 0);
        }
        if (block instanceof StratumTankBlockEntity tank) {
            tank.tank().set(full ? List.of(FluidLayer.of(new FluidStack(Fluids.WATER, 1_000)), FluidLayer.of(new FluidStack(Fluids.LAVA, 500))) : List.of());
        }
        for (FluidTank tank : fieldsOf(block, FluidTank.class)) {
            tank.setFluid(full ? new FluidStack(Fluids.WATER, 1_000) : FluidStack.EMPTY);
        }
    }

    /** What is left out is what lies in the slots and nothing else, and what fits is told whole. */
    @GameTest(template = EMPTY)
    public static void onlyTheBiggestIsLeftOutOfWhatAClientIsTold(GameTestHelper helper) {
        CompoundTag told = new CompoundTag();
        told.putInt("Energy", 5);
        told.putByteArray("Inputs", new byte[1_400_000]);
        told.putByteArray("Outputs", new byte[900_000]);
        told.putString("Name", "a machine");
        CompoundTag whole = told.copy();
        CompoundTag cut = ClientTag.fitted(told);
        helper.assertValueEqual(cut.getAllKeys(), Set.of("Energy", "Outputs", "Name"), "what is told of a block with too much in it");
        whole.remove("Inputs");
        helper.assertValueEqual(ClientTag.fitted(whole.copy()), whole, "what is told of a block whose slots fit");
        helper.succeed();
    }

    private static void fill(ItemStackHandler handler, ItemStack first, ItemStack others) {
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            handler.setStackInSlot(slot, (slot == 0 ? first : others).copy());
        }
    }

    private static ItemStack paperWith(int bytes) {
        return carrying(Items.PAPER, bytes);
    }

    private static ItemStack carrying(Item item, int bytes) {
        CompoundTag much = new CompoundTag();
        much.putByteArray("Much", new byte[bytes]);
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(much));
        return stack;
    }

    private static ItemStack fullFilter() {
        List<FilterContents.Entry> entries = new ArrayList<>();
        for (int index = 0; index < FilterContents.MAX_ENTRIES; index++) {
            entries.add(FilterContents.Entry.ofName(NamePattern.of("a long name to look for that nothing in the game will ever have " + index)));
        }
        ItemStack filter = ModItems.FILTER.toStack();
        FilterItem.setContents(filter, new FilterContents(entries));
        return filter;
    }

    /** Every handler a block entity keeps its things in, its superclasses' with it. */
    private static List<ItemStackHandler> slotsOf(BlockEntity entity) {
        return fieldsOf(entity, ItemStackHandler.class);
    }

    private static <T> List<T> fieldsOf(BlockEntity entity, Class<T> kind) {
        List<T> found = new ArrayList<>();
        for (Class<?> type = entity.getClass(); type != BlockEntity.class; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (!kind.isAssignableFrom(field.getType())) {
                    continue;
                }
                field.setAccessible(true);
                try {
                    if (field.get(entity) != null) {
                        found.add(kind.cast(field.get(entity)));
                    }
                } catch (IllegalAccessException e) {
                    throw new GameTestAssertException("the rig: " + field + " cannot be read: " + e);
                }
            }
        }
        return found;
    }
}
