package dev.symo.actualgenerators.gametest;

import com.mojang.logging.LogUtils;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadRef;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.storage.FluxVaultBlockEntity;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

/**
 * What the machines of a place in the showroom make and spend, added up tick by tick, and what its Flux Vaults and its Energy
 * Injectors, which fill themselves first, hold before and after: the numbers that say whether the place runs for ever. Made once
 * the place stands; {@link #count} is called once a tick. What a pad takes for carrying something is in the second pair alone.
 */
final class PowerBook {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final class Sum {
        long made;
        long spent;
    }

    private final String place;
    private final List<MachineBlockEntity> machines = new ArrayList<>();
    private final Map<LongSupplier, Long> stores = new LinkedHashMap<>();
    private final Map<String, Sum> kinds = new TreeMap<>();
    private int ticks;

    PowerBook(String place, ServerLevel level, List<? extends BenchStations.Station> stations) {
        this.place = place;
        for (BenchStations.Station station : stations) {
            for (BlockEntity found : blockEntities(level, station)) {
                if (found instanceof FluxVaultBlockEntity vault) {
                    stores.put(vault::held, vault.held());
                } else if (found instanceof EnergyInjectorBlockEntity injector) {
                    stores.put(injector::held, injector.held());
                } else if (found instanceof MachineBlockEntity machine && !(found instanceof StoreBlockEntity) && !(found instanceof HatchBlockEntity)) {
                    machines.add(machine);
                }
            }
        }
    }

    private static List<BlockEntity> blockEntities(ServerLevel level, BenchStations.Station station) {
        BlockPos from = station.origin();
        if (from == null) {
            throw new GameTestAssertException(station.name() + " stands nowhere, so nothing says what it makes and spends");
        }
        Vec3i size = station.claim();
        BoundingBox room = BoundingBox.fromCorners(from, from.offset(size.getX() - 1, size.getY(), size.getZ() - 1));
        List<BlockEntity> found = new ArrayList<>();
        for (int x = SectionPos.blockToSectionCoord(room.minX()); x <= SectionPos.blockToSectionCoord(room.maxX()); x++) {
            for (int z = SectionPos.blockToSectionCoord(room.minZ()); z <= SectionPos.blockToSectionCoord(room.maxZ()); z++) {
                level.getChunk(x, z).getBlockEntities().values().stream().filter(one -> room.isInside(one.getBlockPos())).forEach(found::add);
            }
        }
        return found;
    }

    void count() {
        for (MachineBlockEntity machine : machines) {
            int rate = machine.displayedEnergyRate();
            if (rate != 0) {
                Sum sum = kinds.computeIfAbsent(nameOf(machine), name -> new Sum());
                sum.made += Math.max(0, rate);
                sum.spent -= Math.min(0, rate);
            }
        }
        ticks++;
    }

    private static String nameOf(BlockEntity of) {
        return of.getBlockState().getBlock().getName().getString();
    }

    /** FE a tick made by the kinds of machine whose name passes, over all the ticks counted. */
    long made(Predicate<String> name) {
        return kinds.entrySet().stream().filter(one -> name.test(one.getKey())).mapToLong(one -> one.getValue().made).sum() / Math.max(1, ticks);
    }

    /** The same for what is spent. */
    long spent(Predicate<String> name) {
        return kinds.entrySet().stream().filter(one -> name.test(one.getKey())).mapToLong(one -> one.getValue().spent).sum() / Math.max(1, ticks);
    }

    /** FE the place's vaults and injectors lost since this was made; below nought they gained. */
    long lost() {
        return held() - hold();
    }

    private long hold() {
        return stores.keySet().stream().mapToLong(LongSupplier::getAsLong).sum();
    }

    private long held() {
        return stores.values().stream().mapToLong(Long::longValue).sum();
    }

    void row() {
        List<String> makes = new ArrayList<>();
        List<String> takes = new ArrayList<>();
        kinds.forEach((name, sum) -> {
            if (sum.made > 0) {
                makes.add(String.format(Locale.ROOT, "%s %,d", name, sum.made / ticks));
            }
            if (sum.spent > 0) {
                takes.add(String.format(Locale.ROOT, "%s %,d", name, sum.spent / ticks));
            }
        });
        LOGGER.info(String.format(Locale.ROOT, "[showroom-power] %s, FE a tick over %d ticks: makes %,d %s, spends %,d %s; its %d Flux Vaults and Energy Injectors held %,d FE and hold %,d",
                place, ticks, made(any -> true), makes, spent(any -> true), takes, stores.size(), held(), hold()));
    }

    /**
     * That no vault of the place pays for what its machines do: over the ticks counted they all together lost less than a tenth of
     * what was spent. What lies in a machine's own buffer and on its way is what the tenth is for.
     */
    void assertTheVaultsAreKeptFull() {
        long lost = lost();
        long spent = spent(any -> true) * ticks;
        if (spent <= 0) {
            throw new GameTestAssertException(place + ": nothing was spent in " + ticks + " ticks, so nothing says what fills its Flux Vault");
        }
        if (lost * 10 > spent) {
            throw new GameTestAssertException(String.format(Locale.ROOT, "%s empties its Flux Vault: %,d FE less in %d ticks, while its machines spent %,d",
                    place, lost, ticks, spent));
        }
    }

    /** The Flux Vaults of a place that nothing fills: no creative source and no pad that gets what another block makes. */
    static List<String> unfed(ServerLevel level, BenchStations.Station station, LinkNetworkManager networks) {
        List<String> found = new ArrayList<>();
        for (BlockEntity one : blockEntities(level, station)) {
            if (one instanceof FluxVaultBlockEntity vault && !isFed(level, vault, networks)) {
                found.add(station.name() + "'s at " + vault.getBlockPos().subtract(station.origin()).toShortString());
            }
        }
        return found;
    }

    /** The Block Shifters of a station that turn their face away from what they work on: a block set before it would be none of theirs. */
    static List<String> turnedAway(ServerLevel level, BenchStations.Station station) {
        List<String> found = new ArrayList<>();
        for (BlockEntity one : blockEntities(level, station)) {
            if (one instanceof BlockShifterBlockEntity shifter) {
                BlockPos at = shifter.getBlockPos();
                Direction front = shifter.getBlockState().getValue(MachineBlock.FACING);
                BoundingBox box = shifter.box();
                int furthest = switch (front) {
                    case WEST -> at.getX() - box.minX();
                    case EAST -> box.maxX() - at.getX();
                    case NORTH -> at.getZ() - box.minZ();
                    default -> box.maxZ() - at.getZ();
                };
                if (furthest <= 0) {
                    found.add(station.name() + "'s at " + at.subtract(station.origin()).toShortString() + " faces " + front.getSerializedName());
                }
            }
        }
        return found;
    }

    private static boolean isFed(ServerLevel level, FluxVaultBlockEntity vault, LinkNetworkManager networks) {
        var structure = vault.structure();
        if (structure == null) {
            return false;
        }
        for (BlockPos at : structure.hatches()) {
            if (!(level.getBlockEntity(at) instanceof HatchBlockEntity hatch) || hatch.kind() != HatchKind.ENERGY || hatch.direction() != HatchDirection.INPUT) {
                continue;
            }
            for (Direction side : Direction.values()) {
                BlockPos beside = at.relative(side);
                if (level.getBlockState(beside).is(CreativeSource.BLOCK) && hatch.auto()) {
                    return true;
                }
                PadFace pad = padAt(level, beside, side.getOpposite());
                if (pad != null && receives(level, pad, networks.pads(pad.networkId()))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static @Nullable PadFace padAt(ServerLevel level, BlockPos at, Direction towards) {
        return level.getBlockEntity(at) instanceof LogicPadBlockEntity pads ? pads.face(towards) : null;
    }

    /** Whether a pad gets power on a channel on which a block that makes some sends it: a vault that gives on the same one makes none. */
    private static boolean receives(ServerLevel level, PadFace pad, Set<PadRef> others) {
        for (int channel = 0; channel < PadFace.CHANNELS; channel++) {
            PadChannel link = pad.linkIfSet(channel, TransferKind.ENERGY);
            if (link == null || !link.insertEnabled()) {
                continue;
            }
            for (PadRef other : others) {
                PadFace sender = padAt(level, other.at().pos(), other.face());
                PadChannel sends = sender == null ? null : sender.linkIfSet(channel, TransferKind.ENERGY);
                if (sends != null && sends.extractEnabled() && !isStore(level, sender.targetPos())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isStore(ServerLevel level, BlockPos at) {
        return level.getBlockEntity(at) instanceof HatchBlockEntity hatch && hatch.controller() instanceof StoreBlockEntity;
    }
}
