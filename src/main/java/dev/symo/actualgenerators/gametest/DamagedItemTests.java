package dev.symo.actualgenerators.gametest;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.item.PadArea;
import dev.symo.actualgenerators.item.gear.Tuning;
import dev.symo.actualgenerators.logistics.CardLink;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.machine.CardPart;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineConfigSnapshot;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.CrateContents;
import dev.symo.actualgenerators.storage.FluidLayer;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.slf4j.Logger;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * An item with nonsense written on it is an odd item and no more. A command, a kit, a quest reward, a newer version of the mod or
 * another mod's tool may write any number the item's format lets through, and whoever then holds it, reads its tooltip or lays it
 * down must not end the server or be thrown off it.
 *
 * <p>The walk: every component of ours, filled as play fills it, each value of it damaged on its own as in {@link DamagedSaveTests};
 * what the format still reads goes onto every item of ours, and the item is sent to a client, read, charged, carried, used in the
 * air, on a machine, on a pad and on the floor, standing and crouched, and what it laid down there is ticked and taken away.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class DamagedItemTests {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String KEY = "value";
    private static final long SLICE_NANOS = 40_000_000L;
    private static final long SLOW_NANOS = 500_000_000L;
    private static final BlockPos MACHINE = new BlockPos(3, 1, 3);
    private static final BlockPos FLOOR = new BlockPos(1, 0, 3);

    private DamagedItemTests() {
    }

    private record Odd(DataComponentType<?> type, Object value, String what) {
    }

    @GameTest(template = "platform", batch = "damagedItems", timeoutTicks = 12_000)
    public static void anItemWithNonsenseOnItStopsNobody(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LogicPadTests.barrel(helper, LogicPadTests.SOURCE);
        LogicPadTests.pad(helper, LogicPadTests.SOURCE_PAD, Direction.NORTH);
        PadFace pad = LogicPadTests.face(helper, LogicPadTests.SOURCE_PAD);
        helper.setBlock(MACHINE, ModBlocks.RESONANCE_CRUSHER.get());
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        RegistryOps<Tag> ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        Map<DataComponentType<?>, Object> filled = filled(helper, pad);
        Set<String> forgotten = new TreeSet<>();
        Deque<Odd> odd = new ArrayDeque<>();
        int refused = 0;
        for (var entry : ModDataComponents.DATA_COMPONENTS.getEntries()) {
            DataComponentType<?> type = entry.get();
            String name = entry.getId().getPath();
            if (!filled.containsKey(type)) {
                forgotten.add(name);
                continue;
            }
            CompoundTag saved = new CompoundTag();
            saved.put(KEY, encoded(type, filled.get(type), ops));
            Deque<DamagedSaveTests.Damage> damages = new ArrayDeque<>();
            DamagedSaveTests.walk(saved, name, save -> save, damages);
            for (DamagedSaveTests.Damage damage : damages) {
                CompoundTag damaged = saved.copy();
                damage.done().accept(damaged);
                Optional<?> read = damaged.contains(KEY) ? type.codecOrThrow().parse(ops, damaged.get(KEY)).result() : Optional.empty();
                if (read.isEmpty()) {
                    refused++;
                } else {
                    odd.add(new Odd(type, read.get(), damage.what()));
                }
            }
        }
        helper.assertTrue(forgotten.isEmpty(), "no filled value of " + forgotten + " in this test: add one");
        helper.assertTrue(odd.size() > 100, "the rig: only " + odd.size() + " odd values");
        List<Item> items = BuiltInRegistries.ITEM.stream()
                .filter(item -> BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(ActualGenerators.MODID)).toList();
        LOGGER.info("[odd] {} odd values, {} the format refuses, on {} items", odd.size(), refused, items.size());
        Map<String, String> wrong = new LinkedHashMap<>();
        int[] at = new int[1];
        helper.startSequence().thenWaitUntil(() -> {
            long until = System.nanoTime() + SLICE_NANOS;
            while (!odd.isEmpty() && System.nanoTime() < until) {
                Odd one = odd.peek();
                if (at[0] >= items.size()) {
                    at[0] = 0;
                    odd.poll();
                    continue;
                }
                ItemStack stack = new ItemStack(items.get(at[0]++));
                put(stack, one);
                String fault = live(helper, player, stack);
                if (fault != null && wrong.putIfAbsent(fault, one.what() + " on " + stack.getItem()) == null) {
                    LOGGER.error("[odd] {} on {}: {}", one.what(), stack.getItem(), fault);
                }
            }
            if (!odd.isEmpty()) {
                throw new GameTestAssertException(odd.size() + " odd values to go");
            }
        }).thenExecute(() -> {
            LOGGER.info("[odd] {} kinds of fault", wrong.size());
            if (!wrong.isEmpty()) {
                String all = wrong.entrySet().stream().map(one -> one.getValue() + ": " + one.getKey()).collect(Collectors.joining("; "));
                throw new GameTestAssertException(wrong.size() + " faults: " + all.substring(0, Math.min(800, all.length())));
            }
        }).thenSucceed();
    }

    /**
     * In creative the player's own game has the say over what lies in the inventory: it sends back each item that is moved there, as it read it. What
     * the way there and back loses is gone for good, and an item the server cannot write again throws the player out.
     */
    @GameTest(template = "platform")
    public static void whatAnItemCarriesOutlastsTheCreativeInventory(GameTestHelper helper) {
        LogicPadTests.barrel(helper, LogicPadTests.SOURCE);
        LogicPadTests.pad(helper, LogicPadTests.SOURCE_PAD, Direction.NORTH);
        helper.setBlock(MACHINE, ModBlocks.RESONANCE_CRUSHER.get());
        List<String> wrong = new ArrayList<>();
        Map<DataComponentType<?>, Object> filled = filled(helper, LogicPadTests.face(helper, LogicPadTests.SOURCE_PAD));
        for (var entry : filled.entrySet()) {
            ItemStack stack = new ItemStack(ModItems.CONFIG_CARD.get());
            put(stack, new Odd(entry.getKey(), entry.getValue(), ""));
            try {
                RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
                ItemStack.OPTIONAL_STREAM_CODEC.encode(wire, stack);
                ServerboundSetCreativeModeSlotPacket.STREAM_CODEC.encode(wire, new ServerboundSetCreativeModeSlotPacket(9, ItemStack.OPTIONAL_STREAM_CODEC.decode(wire)));
                ItemStack back = ServerboundSetCreativeModeSlotPacket.STREAM_CODEC.decode(wire).itemStack();
                if (!ItemStack.matches(stack, back)) {
                    wrong.add(entry.getKey() + " came back as " + back.get(entry.getKey()) + ", not " + entry.getValue());
                }
                wire.release();
            } catch (RuntimeException e) {
                wrong.add(entry.getKey() + ": " + e);
            }
        }
        helper.assertTrue(filled.size() == ModDataComponents.DATA_COMPONENTS.getEntries().size(), "the rig: " + filled.size() + " of "
                + ModDataComponents.DATA_COMPONENTS.getEntries().size() + " kinds of data are filled");
        helper.assertTrue(wrong.isEmpty(), wrong.toString().substring(0, Math.min(800, wrong.toString().length())));
        helper.succeed();
    }

    /** One value of each component as play fills it. */
    private static Map<DataComponentType<?>, Object> filled(GameTestHelper helper, PadFace pad) {
        ItemStack filter = StoreRigs.filter(FilterContents.Entry.ofItem(new ItemStack(Items.COBBLESTONE)),
                FilterContents.Entry.ofFluid(new FluidStack(Fluids.WATER, 1_000)),
                FilterContents.Entry.ofTag(ResourceLocation.withDefaultNamespace("planks")), FilterContents.Entry.ofMod("minecraft"));
        ItemStack crystal = new ItemStack(ModItems.LEAD_FLUX_CRYSTAL.get());
        crystal.set(ModDataComponents.ENERGY.get(), 1_000L);
        pad.setLabel("ores");
        pad.filterHandler().setStackInSlot(PadFace.filterSlot(LogicPadTests.ITEMS, TransferKind.ITEM), filter.copy());
        Map<DataComponentType<?>, Object> filled = new LinkedHashMap<>();
        MachineConfigSnapshot copied = MachineConfigSnapshot.copyOf(MachineCardTests.fit((MachineBlockEntity) helper.getBlockEntity(MACHINE), "speed",
                ModItems.SPEED_UPGRADE.get(), 2));
        filled.put(ModDataComponents.MACHINE_CONFIG.get(), new MachineConfigSnapshot(copied.sideModes(), copied.redstoneMode(), List.of(ActualGenerators.MODID + ":crushing/nothing"),
                copied.kind(), Map.of("area", "1,1,1,0,1,0"), copied.fitted(), Map.of("filter", FilterItem.contents(filter)), List.of("output"),
                Set.of(CardPart.REDSTONE), Optional.of(UUID.randomUUID())));
        filled.put(ModDataComponents.CARD_LINK.get(), new CardLink("nobodys", GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(FLOOR))));
        filled.put(ModDataComponents.ENERGY.get(), 1_000L);
        filled.put(ModDataComponents.SLOTS.get(), ItemContainerContents.fromItems(List.of(crystal, crystal.copy(), filter)));
        filled.put(ModDataComponents.ACTIVE.get(), true);
        filled.put(ModDataComponents.PAD_CONFIG.get(), PadSnapshot.of(pad));
        filled.put(ModDataComponents.FILTER.get(), filter.get(ModDataComponents.FILTER.get()));
        filled.put(ModDataComponents.LAST_NETWORK.get(), UUID.randomUUID());
        filled.put(ModDataComponents.FLUIDS.get(), List.of(SimpleFluidContent.copyOf(new FluidStack(Fluids.WATER, 1_000))));
        filled.put(ModDataComponents.FLUID_LAYERS.get(), List.of(new FluidLayer(new FluidStack(Fluids.WATER, 1), 1_000L)));
        filled.put(ModDataComponents.NEXT_SEED.get(), 1_000L);
        filled.put(ModDataComponents.CALIBRATIONS.get(), List.of(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "crushing/nothing")));
        filled.put(ModDataComponents.BLOCKS_LEFT.get(), 100);
        filled.put(ModDataComponents.CRATE.get(), new CrateContents(new ItemStack(Items.IRON_NUGGET), 900, new ItemStack(Items.IRON_INGOT), 9));
        filled.put(ModDataComponents.GEAR_SETTING.get(), 1);
        filled.put(ModDataComponents.ORE.get(), ResourceLocation.withDefaultNamespace("raw_iron"));
        filled.put(ModDataComponents.SERVO_LEVEL.get(), 50);
        filled.put(ModDataComponents.SERVO_SPRINT.get(), 30);
        filled.put(ModDataComponents.SPRING_HEIGHT.get(), 30);
        filled.put(ModDataComponents.SUIT_LOOK.get(), 1);
        filled.put(ModDataComponents.FELLS_TREES.get(), false);
        filled.put(ModDataComponents.TUNING.get(), new Tuning(List.of(new Tuning.Kind(ResourceLocation.withDefaultNamespace("stone"), 40))));
        filled.put(ModDataComponents.PAD_AREA.get(), new PadArea(helper.getLevel().dimension(), helper.absolutePos(FLOOR),
                Optional.of(helper.absolutePos(MACHINE))));
        return filled;
    }

    @SuppressWarnings("unchecked")
    private static <T> Tag encoded(DataComponentType<T> type, Object value, RegistryOps<Tag> ops) {
        return type.codecOrThrow().encodeStart(ops, (T) value).getOrThrow();
    }

    @SuppressWarnings("unchecked")
    private static <T> void put(ItemStack stack, Odd odd) {
        stack.set((DataComponentType<T>) odd.type(), (T) odd.value());
    }

    /** All that is done with an item, on the server: what went wrong, or null. */
    private static String live(GameTestHelper helper, ServerPlayer player, ItemStack odd) {
        ServerLevel level = helper.getLevel();
        long began = System.nanoTime();
        String when = "sent";
        try {
            RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess(), ConnectionType.NEOFORGE);
            ItemStack.OPTIONAL_STREAM_CODEC.encode(wire, odd);
            ItemStack.OPTIONAL_STREAM_CODEC.decode(wire);
            wire.release();
            when = "saved";
            // As a chest does it.
            new SimpleContainer(1).fromTag(new SimpleContainer(odd.copy()).createTag(level.registryAccess()), level.registryAccess());
            when = "read";
            odd.getTooltipLines(Item.TooltipContext.of(level), player, TooltipFlag.ADVANCED);
            odd.getHoverName().getString();
            when = "asked";
            for (var component : odd.getComponents()) {
                ask(component.value(), 3);
            }
            when = "read";
            if (odd.isBarVisible()) {
                odd.getBarWidth();
                odd.getBarColor();
            }
            odd.getAttributeModifiers();
            odd.getDestroySpeed(Blocks.STONE.defaultBlockState());
            odd.canPerformAction(ItemAbilities.PICKAXE_DIG);
            when = "charged and filled";
            charge(odd.copy());
            when = "carried";
            ItemStack carried = odd.copy();
            carried.inventoryTick(level, player, 0, true);
            if (carried.getItem() instanceof ArmorItem armour) {
                EquipmentSlot slot = armour.getEquipmentSlot();
                player.setItemSlot(slot, carried);
                carried.inventoryTick(level, player, 36 + slot.getIndex(), false);
                player.setItemSlot(slot, ItemStack.EMPTY);
            }
            // A Wrench used crouched took them away.
            if (!helper.getBlockState(MACHINE).is(ModBlocks.RESONANCE_CRUSHER.get())) {
                helper.setBlock(MACHINE, ModBlocks.RESONANCE_CRUSHER.get());
            }
            if (!(helper.getLevel().getBlockEntity(helper.absolutePos(LogicPadTests.SOURCE_PAD)) instanceof LogicPadBlockEntity)) {
                LogicPadTests.pad(helper, LogicPadTests.SOURCE_PAD, Direction.NORTH);
            }
            for (boolean crouching : new boolean[] {false, true}) {
                when = crouching ? "used crouched" : "used";
                player.setShiftKeyDown(crouching);
                player.setItemInHand(InteractionHand.MAIN_HAND, odd.copy());
                player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
                player.containerMenu.broadcastFullState();
                player.closeContainer();
                for (BlockPos target : List.of(MACHINE, LogicPadTests.SOURCE_PAD, FLOOR)) {
                    when = (crouching ? "used crouched on " : "used on ") + (target == FLOOR ? "the floor" : target == MACHINE ? "a machine" : "a pad");
                    player.setItemInHand(InteractionHand.MAIN_HAND, odd.copy());
                    LogicPadTests.rightClick(helper, player, target, crouching);
                    player.containerMenu.broadcastFullState();
                    player.closeContainer();
                    laidDown(helper, target.above());
                }
            }
        } catch (Throwable thrown) {
            return when + ": " + DamagedSaveTests.told(thrown);
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.getInventory().clearContent();
            helper.setBlock(FLOOR.above(), Blocks.AIR);
            Plot.all(helper, ItemEntity.class).forEach(ItemEntity::discard);
        }
        return System.nanoTime() - began > SLOW_NANOS ? "it held the server up for more than half a second, " + when : null;
    }

    /** Everything a value of ours answers without being told anything, and what those answers do: a client reads it that way. */
    private static void ask(Object value, int deep) throws Throwable {
        if (value instanceof Optional<?> maybe) {
            if (maybe.isPresent()) {
                ask(maybe.get(), deep);
            }
        } else if (value instanceof Iterable<?> many) {
            for (Object one : many) {
                ask(one, deep);
            }
        } else if (deep > 0 && value != null && value.getClass().getName().startsWith(DamagedSaveTests.OURS)) {
            for (Method method : value.getClass().getMethods()) {
                if (method.getParameterCount() == 0 && !Modifier.isStatic(method.getModifiers())
                        && method.getDeclaringClass().getName().startsWith(DamagedSaveTests.OURS)) {
                    try {
                        method.setAccessible(true);
                        ask(method.invoke(value), deep - 1);
                    } catch (InvocationTargetException thrown) {
                        throw thrown.getCause();
                    }
                }
            }
        }
    }

    /** What the item became when it was laid down lives a little and is broken again. */
    private static void laidDown(GameTestHelper helper, BlockPos where) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(where);
        BlockEntity entity = level.getBlockEntity(at);
        if (entity == null) {
            return;
        }
        DamagedSaveTests.liveOn(level, at, entity);
        helper.destroyBlock(where);
        helper.setBlock(where, Blocks.AIR);
    }

    private static void charge(ItemStack stack) {
        var energy = stack.getCapability(Capabilities.EnergyStorage.ITEM);
        if (energy != null) {
            energy.receiveEnergy(1_000, false);
            energy.extractEnergy(1_000, false);
            energy.getEnergyStored();
            energy.getMaxEnergyStored();
        }
        var tank = stack.getCapability(Capabilities.FluidHandler.ITEM);
        if (tank != null) {
            tank.fill(new FluidStack(Fluids.WATER, 1_000), IFluidHandler.FluidAction.EXECUTE);
            tank.drain(1_000, IFluidHandler.FluidAction.EXECUTE);
        }
        var slots = stack.getCapability(Capabilities.ItemHandler.ITEM);
        if (slots != null) {
            for (int slot = 0; slot < slots.getSlots(); slot++) {
                slots.insertItem(slot, new ItemStack(Items.COBBLESTONE, 64), false);
                slots.extractItem(slot, 64, false);
            }
        }
    }
}
