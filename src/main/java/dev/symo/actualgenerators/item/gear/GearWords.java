package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.item.PictureRows;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * What a crystal makes of a tool or of the suit, in numbers. The lines of its window and those of its tooltip both come out
 * of here, each with what the next better crystal would make of it.
 */
public final class GearWords {
    private static final String KEY = "gui.actualgenerators.gear.";

    /** One number of a tool's. {@code better} is what the next better crystal makes of it, or null where that is the same. */
    public record Stat(String id, Component now, @Nullable Component better) {
        public Component name(Component value) {
            return Component.translatable(KEY + "stat." + id, value);
        }

        /** As a window writes it, the next crystal's after an arrow. */
        public Component line() {
            return name(better == null ? now : Component.translatable(KEY + "next", now, better));
        }
    }

    /** One that a grade of the crystal and the modules that work with it make. */
    private record Number(String id, BiFunction<Integer, Set<GearModule>, Component> at) {
    }

    private GearWords() {
    }

    /** Every number of this tool that hangs on its crystal, with its modules counted in; nothing without a crystal. */
    public static List<Stat> of(ItemStack gear) {
        int grade = GearPower.grade(gear);
        if (grade < 0 || !(gear.getItem() instanceof Gear kind)) {
            return List.of();
        }
        // The next crystal opens the next slot too: what is in it counts there.
        Set<GearModule> on = GearModules.on(gear, grade);
        Set<GearModule> then = GearModules.on(gear, grade + 1);
        return numbers(kind).stream().map(number -> stat(number, grade, on, then)).toList();
    }

    /** What the Servo adds to a walk or a sprint at this setting, by the crystal in the chestplate that feeds it. */
    public static Stat servo(int grade, Gait gait, int level) {
        return stat(new Number(gait.id(), (at, on) -> plain(Numbers.grouped(Math.round(GearStats.servoSpeed(at) * level)))), grade, Set.of(), Set.of());
    }

    private static Stat stat(Number number, int grade, Set<GearModule> on, Set<GearModule> then) {
        Component now = number.at.apply(grade, on);
        Component better = nextCrystal(grade) == null ? null : number.at.apply(grade + 1, then);
        return new Stat(number.id, now, now.equals(better) ? null : better);
    }

    /** The next better crystal, or null for the best. */
    public static @Nullable Component nextCrystal(int grade) {
        return grade < 0 || grade + 1 >= ModItems.fluxCrystals().size() ? null : GearModules.crystalName(grade + 1);
    }

    private static List<Number> numbers(Gear kind) {
        return switch (kind) {
            case TuningDrillItem drill -> List.of(new Number("speed", (grade, on) -> decimal(GearStats.digSpeed(grade, on))),
                    new Number("digs_like", (grade, on) -> material(grade)), new Number("hit", (grade, on) -> decimal(1 + drill.hit(grade))));
            case ArcCutterItem cutter -> List.of(new Number("speed", (grade, on) -> decimal(GearStats.digSpeed(grade, on))),
                    new Number("digs_like", (grade, on) -> material(grade)), new Number("hit", (grade, on) -> decimal(1 + cutter.hit(grade))));
            case ArcCasterItem caster -> List.of(new Number("damage", (grade, on) -> decimal(GearStats.casterDamage(grade, on))),
                    new Number("jumps", (grade, on) -> plain(Numbers.grouped(GearStats.casterJumps(grade, on)))),
                    new Number("reach", (grade, on) -> plain(Numbers.grouped(GearStats.casterReach(grade)))));
            case ArcSuitItem piece when piece.takesCrystal() -> List.of(new Number("blocks", (grade, on) -> percent(GearStats.blocks(grade))),
                    new Number("armour", (grade, on) -> decimal(GearStats.armour(grade))),
                    new Number("toughness", (grade, on) -> decimal(GearStats.toughness(grade))),
                    new Number("stands_firm", (grade, on) -> percent(GearStats.standsFirm(grade))));
            default -> List.of();
        };
    }

    private static Component plain(String value) {
        return Component.literal(value);
    }

    private static Component decimal(double value) {
        return plain(Numbers.trimmed(value, 1));
    }

    private static Component percent(double share) {
        return plain(Numbers.trimmed(share * 100, 1) + "%");
    }

    /** One of the game's tool materials by its name; another mod's by what its id says. */
    private static Component material(int grade) {
        ResourceLocation like = GearStats.digsAs(grade);
        return Component.translatableWithFallback(KEY + "material." + like.getPath(), like.getPath().replace('_', ' '));
    }

    /** What the crystal in it makes of it, and under that what the next one would change. */
    static void tooltip(ItemStack stack, List<Component> tooltip) {
        int grade = GearPower.grade(stack);
        if (grade < 0) {
            return;
        }
        List<Component> now = new ArrayList<>();
        List<Component> next = new ArrayList<>();
        for (Stat stat : of(stack)) {
            now.add(stat.name(stat.now()));
            if (stat.better() != null) {
                next.add(stat.name(stat.better()));
            }
        }
        tooltip.add(joined(now).withStyle(ChatFormatting.GRAY));
        Component better = nextCrystal(grade);
        if (better != null && !next.isEmpty()) {
            tooltip.add(Component.translatable(KEY + "with_next", better, joined(next)).withStyle(ChatFormatting.DARK_AQUA));
        }
    }

    // ---- the modules it takes

    /** Every module this one takes, by its picture, and what each does in it: its tooltip has them while Shift is held. */
    static PictureRows takes(Gear kind) {
        return new PictureRows(Component.translatable(KEY + "takes"), rows(kind, kind.modules()), true);
    }

    static Component hint() {
        return PictureRows.hint(Component.translatable(KEY + "takes.hint"));
    }

    /** A row for each of these modules: its picture, its name and what it does in this one. */
    public static List<PictureRows.Row> rows(Gear kind, List<GearModule> modules) {
        return modules.stream().map(module -> {
            ItemStack picture = ModItems.gearModule(module).toStack();
            return new PictureRows.Row(picture, picture.getHoverName(),
                    kind.host().isTool() ? joined(module.inShort(kind.host())) : module.tells(kind.host()));
        }).toList();
    }

    private static MutableComponent joined(List<Component> parts) {
        MutableComponent line = Component.empty();
        for (int place = 0; place < parts.size(); place++) {
            line.append(place == 0 ? "" : " · ").append(parts.get(place));
        }
        return line;
    }
}
