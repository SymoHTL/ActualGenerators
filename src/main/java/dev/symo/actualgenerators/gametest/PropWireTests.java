package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.machine.EnergyMeter;
import dev.symo.actualgenerators.registry.ModItems;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeSet;
import java.util.UUID;

/** What goes over the wire comes out as it went in, and small counters say what adding up says: at random, from a fixed seed. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class PropWireTests {
    private static final String EMPTY = "empty";
    private static final long SEED = 20261230L;

    private PropWireTests() {
    }

    /** Something of this type a packet could carry: numbers small enough for the narrowest that is written, a byte, and no empty stacks, which the lists of our windows never hold. */
    private static Object any(Type type, RandomSource random, RegistryAccess registries) throws ReflectiveOperationException {
        Class<?> raw = type instanceof ParameterizedType generic ? (Class<?>) generic.getRawType() : (Class<?>) type;
        if (raw == int.class || raw == Integer.class) {
            return random.nextInt(28);
        } else if (raw == byte.class || raw == Byte.class) {
            return (byte) (random.nextInt(29) - 1);
        } else if (raw == long.class || raw == Long.class) {
            return random.nextLong() >> random.nextInt(64);
        } else if (raw == float.class || raw == Float.class) {
            return random.nextFloat() * 100;
        } else if (raw == double.class || raw == Double.class) {
            return random.nextDouble() * 1e6 - 5e5;
        } else if (raw == boolean.class || raw == Boolean.class) {
            return random.nextBoolean();
        } else if (raw == String.class) {
            return List.of("", "ores", "Lager \u00e4 {1}", "\ud83d\ude00\ud83d\ude00", "a".repeat(16)).get(random.nextInt(5));
        } else if (raw.isEnum()) {
            return raw.getEnumConstants()[random.nextInt(raw.getEnumConstants().length)];
        } else if (raw == UUID.class) {
            return new UUID(random.nextLong(), random.nextLong());
        } else if (raw == BlockPos.class) {
            return new BlockPos(random.nextInt(60_000_000) - 30_000_000, random.nextInt(4_000) - 2_000, random.nextInt(60_000_000) - 30_000_000);
        } else if (raw == GlobalPos.class) {
            return GlobalPos.of(random.nextBoolean() ? Level.NETHER : Level.OVERWORLD, (BlockPos) any(BlockPos.class, random, registries));
        } else if (raw == Vec3.class) {
            return new Vec3(random.nextDouble() * 1e5, random.nextDouble(), -random.nextDouble() * 1e5);
        } else if (raw == org.joml.Vector3f.class) {
            return new org.joml.Vector3f(random.nextFloat(), random.nextFloat() * 1e5F, -random.nextFloat());
        } else if (raw == ResourceKey.class) {
            return random.nextBoolean() ? Level.END : Level.OVERWORLD;
        } else if (raw == ResourceLocation.class) {
            return ResourceLocation.parse(random.nextBoolean() ? "minecraft:stone" : "actualgenerators:some/thing");
        } else if (raw == Item.class) {
            return List.of(Items.STONE, Items.AIR, ModItems.FILTER.get()).get(random.nextInt(3));
        } else if (raw == Block.class) {
            return BuiltInRegistries.BLOCK.byId(random.nextInt(BuiltInRegistries.BLOCK.size()));
        } else if (raw == BlockState.class) {
            return Block.stateById(random.nextInt(Block.BLOCK_STATE_REGISTRY.size()));
        } else if (raw == Fluid.class) {
            return PropHandlersTests.fluids().get(random.nextInt(PropHandlersTests.fluids().size()));
        } else if (raw == ItemStack.class) {
            return new ItemStack(BuiltInRegistries.ITEM.byId(1 + random.nextInt(900)), 1 + random.nextInt(99));
        } else if (raw == FluidStack.class) {
            return new FluidStack((Fluid) any(Fluid.class, random, registries), 1 + random.nextInt(Integer.MAX_VALUE));
        } else if (raw == Component.class) {
            return Component.literal("text " + random.nextInt(9));
        } else if (raw == CompoundTag.class) {
            CompoundTag tag = new CompoundTag();
            tag.putInt("Number", random.nextInt());
            return tag;
        } else if (raw == FilterContents.Entry.class) {
            return PropPadTests.entry(random, registries);
        } else if (raw == PadSnapshot.class) {
            return new PadSnapshot((CompoundTag) any(CompoundTag.class, random, registries));
        } else if (raw == Optional.class) {
            return random.nextBoolean() ? Optional.empty() : Optional.of(any(((ParameterizedType) type).getActualTypeArguments()[0], random, registries));
        } else if (raw == List.class) {
            List<Object> list = new ArrayList<>();
            for (int each = random.nextInt(4); each > 0; each--) {
                list.add(any(((ParameterizedType) type).getActualTypeArguments()[0], random, registries));
            }
            return List.copyOf(list);
        } else if (raw.isArray()) {
            Object array = Array.newInstance(raw.getComponentType(), random.nextInt(9));
            for (int at = 0; at < Array.getLength(array); at++) {
                Array.set(array, at, any(raw.getComponentType(), random, registries));
            }
            return array;
        } else if (raw.isRecord()) {
            RecordComponent[] parts = raw.getRecordComponents();
            Class<?>[] types = new Class<?>[parts.length];
            Object[] values = new Object[parts.length];
            for (int part = 0; part < parts.length; part++) {
                types[part] = parts[part].getType();
                values[part] = any(parts[part].getGenericType(), random, registries);
            }
            Constructor<?> made = raw.getDeclaredConstructor(types);
            made.setAccessible(true);
            return made.newInstance(values);
        }
        throw new NoSuchMethodException("nothing here makes a " + type);
    }

    private static boolean same(Object one, Object other) throws ReflectiveOperationException {
        if (one == null || other == null || one.getClass() != other.getClass() && !(one instanceof List<?>)) {
            return one == other;
        } else if (one instanceof ItemStack stack) {
            return ItemStack.matches(stack, (ItemStack) other);
        } else if (one instanceof FluidStack stack) {
            return FluidStack.matches(stack, (FluidStack) other);
        } else if (one instanceof Optional<?> maybe) {
            return maybe.isPresent() == ((Optional<?>) other).isPresent() && (maybe.isEmpty() || same(maybe.get(), ((Optional<?>) other).get()));
        } else if (one instanceof List<?> list) {
            boolean same = list.size() == ((List<?>) other).size();
            for (int at = 0; same && at < list.size(); at++) {
                same = same(list.get(at), ((List<?>) other).get(at));
            }
            return same;
        } else if (one.getClass().isArray()) {
            return Objects.deepEquals(one, other);
        } else if (one instanceof Record && !(one instanceof FilterContents.Entry)) {
            for (RecordComponent part : one.getClass().getRecordComponents()) {
                part.getAccessor().setAccessible(true);
                if (!same(part.getAccessor().invoke(one), part.getAccessor().invoke(other))) {
                    return false;
                }
            }
            return true;
        }
        return one.equals(other);
    }

    /** Every packet of ours, filled at random, is read as it was written, to the last byte. */
    @GameTest(template = EMPTY)
    @SuppressWarnings("unchecked")
    public static void everyPacketIsReadAsItWasWritten(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        RandomSource random = RandomSource.create(SEED);
        TreeSet<String> read = new TreeSet<>();
        TreeSet<String> unmade = new TreeSet<>();
        List<String> wrong = new ArrayList<>();
        for (var scanned : ModList.get().getModFileById(ActualGenerators.MODID).getFile().getScanResult().getClasses()) {
            if (scanned.interfaces().stream().noneMatch(each -> each.getClassName().equals(CustomPacketPayload.class.getName()))) {
                continue;
            }
            String name = scanned.clazz().getClassName().replaceAll(".*\\.", "");
            try {
                Class<?> packet = Class.forName(scanned.clazz().getClassName());
                StreamCodec<RegistryFriendlyByteBuf, Object> codec = (StreamCodec<RegistryFriendlyByteBuf, Object>) packet.getField("STREAM_CODEC").get(null);
                for (int round = 0; round < 200; round++) {
                    Object sent = any(packet, random, registries);
                    RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries, ConnectionType.NEOFORGE);
                    codec.encode(wire, sent);
                    Object got = codec.decode(wire);
                    if (!same(sent, got) || wire.isReadable()) {
                        wrong.add(name + ": " + sent + " is read as " + got + " with " + wire.readableBytes() + " bytes left");
                        break;
                    }
                }
                read.add(name);
            } catch (NoSuchMethodException | NoSuchFieldException none) {
                unmade.add(name + " (" + none.getMessage() + ")");
            } catch (ReflectiveOperationException | RuntimeException thrown) {
                Throwable cause = thrown.getCause() == null ? thrown : thrown.getCause();
                wrong.add(name + " throws " + cause);
            }
        }
        ActualGenerators.LOGGER.info("[prop] packets: {} read, not made {}", read.size(), unmade);
        wrong.forEach(what -> ActualGenerators.LOGGER.info("[prop] {}", what.substring(0, Math.min(700, what.length()))));
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " packets are read as something else: " + wrong.stream().map(what -> what.substring(0, Math.min(200, what.length()))).toList());
        helper.assertTrue(read.size() > 20 && unmade.isEmpty(), "the rig: " + read.size() + " packets read, and nothing made for " + unmade);
        helper.succeed();
    }

    /** What the last second's FE meter says is the sum of what was counted in it, however the clock goes on. */
    @GameTest(template = EMPTY)
    public static void aMeterSaysWhatTheLastSecondAddsUpTo(GameTestHelper helper) {
        RandomSource random = RandomSource.create(SEED);
        for (int round = 0; round < 200; round++) {
            EnergyMeter meter = new EnergyMeter();
            long now = random.nextInt(1_000);
            List<long[]> counted = new ArrayList<>();
            for (int step = 0; step < 200; step++) {
                now += random.nextInt(4) == 0 ? random.nextInt(30) : random.nextInt(2);
                long at = now;
                if (random.nextInt(3) > 0) {
                    long fe = random.nextInt(2_000_000) - 1_000_000;
                    meter.add(now, fe);
                    counted.add(new long[]{now, fe});
                }
                long sum = counted.stream().filter(each -> each[0] > at - EnergyMeter.TICKS).mapToLong(each -> each[1]).sum();
                long tick = now - random.nextInt(25);
                long then = tick <= at - EnergyMeter.TICKS ? 0 : counted.stream().filter(each -> each[0] == tick).mapToLong(each -> each[1]).sum();
                if (meter.sum(now) != sum || meter.at(now, tick) != then) {
                    throw new GameTestAssertException("in round " + round + " the meter says " + meter.sum(now) + " and " + meter.at(now, tick) + " for tick " + (now - tick)
                            + " ago, and it was " + sum + " and " + then);
                }
            }
        }
        helper.succeed();
    }

    /** Everything of ours with a door for FE as an item, a crystal in it where it takes one: what the door says is what it does. */
    @GameTest(template = EMPTY)
    public static void everyBatteryDoesWhatItSaid(GameTestHelper helper) {
        RandomSource random = RandomSource.create(SEED);
        List<String> wrong = new ArrayList<>();
        int[] moved = {0};
        int batteries = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            if (!BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(ActualGenerators.MODID)) {
                continue;
            }
            for (var crystal : ModItems.fluxCrystals()) {
                ItemStack stack = new ItemStack(item);
                IEnergyStorage door = stack.getCapability(Capabilities.EnergyStorage.ITEM);
                if (door == null && item instanceof dev.symo.actualgenerators.item.gear.Gear) {
                    dev.symo.actualgenerators.item.gear.GearPower.slots(stack).setStackInSlot(0, crystal.toStack());
                    door = stack.getCapability(Capabilities.EnergyStorage.ITEM);
                }
                if (door == null) {
                    break;
                }
                batteries++;
                for (int step = 0; step < 200; step++) {
                    // Asked anew each time, as a charger does.
                    String what = PropHandlersTests.moves(stack.getCapability(Capabilities.EnergyStorage.ITEM), () -> stored(stack), random, moved);
                    if (what != null) {
                        wrong.add(stack + ": " + what);
                        break;
                    }
                }
            }
        }
        ActualGenerators.LOGGER.info("[prop] batteries: {} of them moved {} times, {} wrong", batteries, moved[0], wrong.size());
        wrong.stream().limit(10).forEach(what -> ActualGenerators.LOGGER.info("[prop] {}", what));
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " batteries do something else than they said: " + wrong.stream().limit(5).toList());
        helper.assertTrue(batteries > 10 && moved[0] > 1_000, "the rig: " + batteries + " batteries moved " + moved[0] + " times");
        helper.succeed();
    }

    private static long stored(ItemStack stack) {
        return dev.symo.actualgenerators.item.FluxCrystalItem.energyOf(stack.getItem() instanceof dev.symo.actualgenerators.item.FluxCrystalItem
                ? stack : dev.symo.actualgenerators.item.gear.GearPower.crystal(stack));
    }
}
