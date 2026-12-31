package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Nameable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * What a block that pushes whole patterns into a pad is called in a list of such blocks: by the machines behind
 * the network, as it would be if it stood beside them, and that a Logic Pad is between them. One kind of machine
 * gives its picture and its name, several the network's name with the kinds below.
 *
 * <p>No counts, and the kinds by name: the list asks every tick while somebody has it open and is sent anew whenever the answer is
 * another one.
 */
public record PatternTargets(ItemStack picture, Component name, List<Component> lines) {
    /**
     * How long an answer is kept, in ticks. All the pads on one block are asked anew in the same tick, so that they say the same; one
     * whose own settings changed is asked at once, and the others follow when their time is up.
     */
    static final int KEPT = 100;
    private static final int MOST_NAMED = 8;
    private static final String KEY = "gui.actualgenerators.pattern_targets.";

    /** One kind of machine, as a player knows it. */
    public record Machine(ItemStack picture, Component name) {
    }

    /** How the mod that asks sees the block at a place from a side, where that is more than the block's own name. */
    public interface Eye {
        /** Every block by its name. */
        Eye PLAIN = new Eye() {
        };

        /** Null for what it has no name of its own for. */
        default @Nullable Machine look(Level level, BlockPos pos, Direction side) {
            return null;
        }

        /** Whether two of the same block may be different things, by what is built into them: each of these is looked at. */
        default boolean isMadeOfParts(BlockEntity entity) {
            return false;
        }
    }

    private record Kind(String block, String called) {
    }

    /** What a pad says that is asked while it asks: it is a pad, and what is behind it stays out. */
    static PatternTargets aPad() {
        return new PatternTargets(pad(), pad().getHoverName(), List.of());
    }

    static PatternTargets of(PadFace asked, @Nullable LinkNetworkManager manager, List<PadFace> doors, Eye eye) {
        if (manager == null) {
            return new PatternTargets(pad(), pad().getHoverName(), List.of(Component.translatable("gui.actualgenerators.link.unlinked")));
        }
        TreeSet<String> networks = new TreeSet<>();
        doors.forEach(door -> networks.add(door.networkName()));
        if (networks.isEmpty()) {
            networks.add(asked.networkName());
        }
        Component network = Component.literal(String.join(", ", networks));
        List<Machine> machines = kinds(WholePush.behind(manager, doors).values(), eye);
        if (machines.isEmpty()) {
            return new PatternTargets(pad(), network, List.of(text("through"), text("none")));
        }
        if (machines.size() == 1) {
            Machine machine = machines.getFirst();
            return new PatternTargets(machine.picture, text("pad", machine.name), List.of(text("through"), text("network", network)));
        }
        List<Component> lines = new ArrayList<>();
        lines.add(text("through.to"));
        machines.stream().limit(MOST_NAMED).forEach(machine -> lines.add(machine.name));
        if (machines.size() > MOST_NAMED) {
            lines.add(Component.translatable("gui.actualgenerators.inventory.more", Numbers.sent(machines.size() - MOST_NAMED)));
        }
        return new PatternTargets(pad(), network, List.copyOf(lines));
    }

    /** Each kind once, by name. */
    private static List<Machine> kinds(Iterable<PadFace> receivers, Eye eye) {
        Map<Kind, Machine> looked = new HashMap<>();
        Map<Kind, Machine> kinds = new HashMap<>();
        for (PadFace receiver : receivers) {
            Level level = receiver.level();
            if (level == null) {
                continue;
            }
            BlockPos target = receiver.targetPos();
            BlockPos at = WholePush.machineAt(level, target);
            boolean itself = at.equals(target) || !LiveChunks.isThere(level, at);
            BlockPos seen = itself ? target : at;
            BlockState state = level.getBlockState(seen);
            BlockEntity entity = level.getBlockEntity(seen);
            Component called = givenName(entity);
            Kind kind = new Kind(state.getBlock().getDescriptionId(), called == null ? "" : called.getString());
            // Of a structure the controller is what a player knows it by, not the hatch the pad happens to stand on.
            Machine machine = itself && entity != null && eye.isMadeOfParts(entity) ? look(level, seen, receiver, state, called, eye)
                    : looked.computeIfAbsent(kind, none -> look(level, seen, receiver, state, called, itself ? eye : Eye.PLAIN));
            kinds.putIfAbsent(new Kind(machine.picture.getDescriptionId(), machine.name.getString()), machine);
        }
        List<Machine> machines = new ArrayList<>(kinds.values());
        machines.sort(Comparator.comparing((Machine machine) -> machine.name.getString()).thenComparing(machine -> machine.picture.getDescriptionId()));
        return machines;
    }

    private static Machine look(Level level, BlockPos pos, PadFace receiver, BlockState state, @Nullable Component called, Eye eye) {
        Machine seen = eye.look(level, pos, receiver.direction().getOpposite());
        if (seen != null && !seen.picture.isEmpty()) {
            return seen;
        }
        ItemStack picture = new ItemStack(state.getBlock());
        Component name = called != null ? called : picture.isEmpty() ? state.getBlock().getName() : picture.getHoverName();
        return new Machine(picture.isEmpty() ? pad() : picture, name);
    }

    /** What somebody named this very block in an anvil. */
    private static @Nullable Component givenName(@Nullable BlockEntity entity) {
        Component name = entity instanceof Nameable nameable ? nameable.getCustomName() : null;
        return name != null || entity == null ? name : entity.components().get(DataComponents.CUSTOM_NAME);
    }

    private static ItemStack pad() {
        return new ItemStack(ModItems.LOGIC_PAD.get());
    }

    private static Component text(String what, Object... with) {
        return Component.translatable(KEY + what, with);
    }
}
