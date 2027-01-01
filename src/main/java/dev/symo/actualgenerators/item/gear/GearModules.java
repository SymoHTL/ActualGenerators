package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.menu.InventoryNews;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * The modules in a piece of {@link Gear}: where each one is, whether it is switched on, and whether it does anything.
 *
 * <p>A piece of the suit has a slot for each of its modules. A tool has slots any of its modules goes into, one more
 * with every better crystal, and never more than it has modules, which makes four for the Arc Cutter. With a smaller
 * crystal put in, what is in the slots past it stays there and rests.
 */
public final class GearModules {
    /** The most slots for modules any tool has, which is what its component holds; how many this one has is {@link #slots}. */
    static final int TOOL_SLOTS = 5;
    /** The bits below hold how the drill digs ({@link TuningDrillItem#mode}); a tool's switches come after them. */
    private static final int TOOL_SWITCHES = 8;
    /** Past every module's switch: set while the Servo in these leggings does not step up a block. */
    private static final int NO_STEP = 1 << 16;
    /** Set while the Servo's speed does not show in the wearer's field of view. */
    private static final int STEADY_VIEW = 1 << 17;

    private GearModules() {
    }

    private static @Nullable Gear kind(ItemStack gear) {
        return gear.getItem() instanceof Gear kind ? kind : null;
    }

    /** The module in this slot, or null. */
    public static @Nullable GearModule in(ItemStack gear, int slot) {
        return GearPower.in(gear, slot).getItem() instanceof GearModuleItem item ? item.module() : null;
    }

    /** Slots for modules this has at the most: one for each of the suit's, and a tool no more than it has modules to put in. */
    public static int slots(Gear kind) {
        return kind.host().isTool() ? Math.min(TOOL_SLOTS, kind.modules().size()) : kind.modules().size();
    }

    /** How many slots for modules are open at this grade: every one of the suit's, and of a tool's as many as the crystal is worth. */
    public static int openSlots(Gear kind, int grade) {
        if (!kind.host().isTool()) {
            return slots(kind);
        }
        return grade < 0 ? 0 : Math.clamp(GearStats.toolSlots(grade), 0, slots(kind));
    }

    /** The least grade at which this slot is open, or -1 when none opens it. */
    public static int opensAt(Gear kind, int slot) {
        for (int grade = 0; grade < ModItems.fluxCrystals().size(); grade++) {
            if (slot <= openSlots(kind, grade)) {
                return grade;
            }
        }
        return -1;
    }

    // ---- fitting one

    /** The slot this module goes into now, or -1 ({@link #whyNotInto} says why). */
    static int slotFor(ItemStack gear, GearModule module) {
        Gear kind = kind(gear);
        if (kind == null || !kind.modules().contains(module)) {
            return -1;
        }
        if (!kind.host().isTool()) {
            return 1 + kind.modules().indexOf(module);
        }
        for (int slot = 1; slot <= slots(kind); slot++) {
            if (GearPower.in(gear, slot).isEmpty() && whyNotInto(gear, module, slot) == null) {
                return slot;
            }
        }
        return -1;
    }

    /** Why this module does not go into this slot of a tool that takes it, or null where it does. */
    public static @Nullable Component whyNotInto(ItemStack gear, GearModule module, int slot) {
        Gear kind = kind(gear);
        if (kind == null || !kind.modules().contains(module)) {
            return Component.translatable("message.actualgenerators.gear.module.other", ModItems.gearModule(module).get().getDescription());
        }
        if (!kind.host().isTool()) {
            return slot == 1 + kind.modules().indexOf(module) ? null : Component.translatable("gui.actualgenerators.gear.module.slot");
        }
        if (slot > openSlots(kind, GearPower.grade(gear))) {
            return noSlot(gear, kind);
        }
        for (int other = 1; other <= TOOL_SLOTS; other++) {
            GearModule there = other == slot ? null : in(gear, other);
            if (there == module) {
                return Component.translatable("message.actualgenerators.gear.module.twice", ModItems.gearModule(module).get().getDescription());
            }
            if (there != null && areAgainst(there, module)) {
                return Component.translatable("message.actualgenerators.gear.module.against", ModItems.gearModule(module).get().getDescription(),
                        ModItems.gearModule(there).get().getDescription());
            }
        }
        return null;
    }

    /** Whether the two do not go into one tool. */
    public static boolean areAgainst(GearModule one, GearModule other) {
        return undoes(one, other) || undoes(other, one);
    }

    /** A Focus takes the jumps away that these two add to. */
    private static boolean undoes(GearModule module, GearModule other) {
        return module == GearModule.FOCUS && (other == GearModule.WIDE_FIELD || other == GearModule.LIVE_EDGE);
    }

    /** Why a click with this module onto the tool puts it nowhere. */
    static Component whyNowhere(ItemStack gear, GearModule module) {
        Gear kind = kind(gear);
        if (kind != null) {
            for (int slot = 1; slot <= openSlots(kind, GearPower.grade(gear)); slot++) {
                // A reason that is the module's own comes before the slots that are taken.
                Component why = whyNotInto(gear, module, slot);
                if (why != null) {
                    return why;
                }
            }
        }
        return noSlot(gear, kind);
    }

    private static Component noSlot(ItemStack gear, @Nullable Gear kind) {
        int open = kind == null ? 0 : openSlots(kind, GearPower.grade(gear));
        int next = kind == null ? -1 : opensAt(kind, open + 1);
        return next < 0 ? Component.translatable("message.actualgenerators.gear.module.full", gear.getHoverName())
                : Component.translatable("message.actualgenerators.gear.module.next_slot", crystalName(next));
    }

    /** The crystal of this grade by its name. */
    public static Component crystalName(int grade) {
        return ModItems.fluxCrystals().get(grade).get().getDescription();
    }

    /**
     * A module that went into this one in an earlier version and does not any more goes back to its player: an Induction Module
     * or a Live Edge Module in an Arc Cutter. One of its own in a slot it has no more, the Arc Cutter's fifth, moves into a free
     * one. Asked when the thing is taken into a hand or put on, and when its window opens.
     */
    public static void giveBackWhatIsNoneOfIts(ServerPlayer player, ItemStack gear) {
        Gear kind = kind(gear);
        for (int slot = 1; kind != null && slot < GearPower.SLOT_COUNT; slot++) {
            GearModule module = in(gear, slot);
            if (module != null && !kind.modules().contains(module)) {
                ItemStack out = GearPower.in(gear, slot).copy();
                GearPower.slots(gear).setStackInSlot(slot, ItemStack.EMPTY);
                set(gear, setting(gear) & ~bit(kind, module));
                InventoryNews.ofThePress(player).giveBack(out);
            }
        }
        // After the others are out: what they leave free is room for these.
        for (int slot = kind == null ? GearPower.SLOT_COUNT : 1 + slots(kind); slot < GearPower.SLOT_COUNT; slot++) {
            ItemStack beyond = GearPower.in(gear, slot).copy();
            if (beyond.isEmpty()) {
                continue;
            }
            GearPower.slots(gear).setStackInSlot(slot, ItemStack.EMPTY);
            int free = 1;
            while (free <= slots(kind) && !GearPower.in(gear, free).isEmpty()) {
                free++;
            }
            if (free <= slots(kind)) {
                GearPower.slots(gear).setStackInSlot(free, beyond);
            } else {
                InventoryNews.ofThePress(player).giveBack(beyond);
            }
        }
    }

    // ---- its switches

    private static int bit(Gear kind, GearModule module) {
        return 1 << module.placeOfSwitch(kind.host()) + (kind.host().isTool() ? TOOL_SWITCHES : 0);
    }

    static int setting(ItemStack gear) {
        return gear.getOrDefault(ModDataComponents.GEAR_SETTING.get(), 0);
    }

    /** Nought is not written down, so a tool that is set back is as it was made. */
    static void set(ItemStack gear, int setting) {
        if (setting == 0) {
            gear.remove(ModDataComponents.GEAR_SETTING.get());
        } else {
            gear.set(ModDataComponents.GEAR_SETTING.get(), setting);
        }
    }

    public static boolean isSwitchedOn(ItemStack gear, GearModule module) {
        Gear kind = kind(gear);
        return kind != null && kind.modules().contains(module) && (setting(gear) & bit(kind, module)) == 0;
    }

    public static void flip(ItemStack gear, GearModule module) {
        Gear kind = kind(gear);
        if (kind != null && kind.modules().contains(module)) {
            set(gear, setting(gear) ^ bit(kind, module));
        }
    }

    /** Whether the Servo in these leggings steps up a block: a switch of its own, whatever its slider says. */
    public static boolean stepsUp(ItemStack leggings) {
        return (setting(leggings) & NO_STEP) == 0;
    }

    public static void flipStep(ItemStack leggings) {
        set(leggings, setting(leggings) ^ NO_STEP);
    }

    /**
     * Whether the speed of the Servo in these leggings widens the field of view, as any other speed does: a switch of
     * its own.
     */
    public static boolean widensTheView(ItemStack leggings) {
        return (setting(leggings) & STEADY_VIEW) == 0;
    }

    public static void flipView(ItemStack leggings) {
        set(leggings, setting(leggings) ^ STEADY_VIEW);
    }

    /** A line for each module in it: at work, switched off, or what it rests for. */
    static void tooltip(ItemStack gear, List<Component> tooltip) {
        for (int slot = 1; slot < GearPower.SLOT_COUNT; slot++) {
            GearModule module = in(gear, slot);
            if (module != null) {
                tooltip.add(says(gear, slot, module).copy().withStyle(ChatFormatting.GRAY));
            }
        }
    }

    /** How the module in this slot is, in one line. */
    public static Component says(ItemStack gear, int slot, GearModule module) {
        Component name = GearPower.in(gear, slot).getHoverName();
        Component rests = restsFor(gear, slot);
        if (!isSwitchedOn(gear, module)) {
            return Component.translatable("gui.actualgenerators.gear.module.off", name);
        }
        return rests == null ? Component.translatable("gui.actualgenerators.gear.module.on", name)
                : Component.translatable("gui.actualgenerators.gear.module.rests", name, rests);
    }

    // ---- what they do

    /** Whether the crystal that is in it opens this slot. */
    public static boolean isOpen(ItemStack gear, int slot) {
        Gear kind = kind(gear);
        return kind != null && slot <= openSlots(kind, GearPower.grade(gear));
    }

    /** Why the module in this slot does nothing though it is switched on; null where it works. */
    private static @Nullable Component restsFor(ItemStack gear, int slot) {
        if (!isOpen(gear, slot)) {
            Gear kind = kind(gear);
            int opens = kind == null ? -1 : opensAt(kind, slot);
            return opens < 0 ? Component.translatable("gui.actualgenerators.gear.module.closed")
                    : Component.translatable("gui.actualgenerators.gear.module.needs", crystalName(opens));
        }
        return restsForSilkTouch(gear, slot) ? Component.translatable("gui.actualgenerators.gear.module.silk_touch") : null;
    }

    /** What comes out as itself is not smelted. */
    public static boolean restsForSilkTouch(ItemStack gear, int slot) {
        return in(gear, slot) == GearModule.INDUCTION && hasSilkTouch(gear);
    }

    private static boolean hasSilkTouch(ItemStack gear) {
        for (Holder<Enchantment> enchantment : gear.getTagEnchantments().keySet()) {
            if (enchantment.is(Enchantments.SILK_TOUCH)) {
                return true;
            }
        }
        return false;
    }

    /** The modules that work with a crystal of this grade: in an open slot, switched on, and nothing against them. */
    public static Set<GearModule> on(ItemStack gear, int grade) {
        EnumSet<GearModule> on = EnumSet.noneOf(GearModule.class);
        Gear kind = kind(gear);
        if (kind == null) {
            return on;
        }
        for (int slot = 1; slot <= openSlots(kind, grade); slot++) {
            GearModule module = in(gear, slot);
            if (module != null && isSwitchedOn(gear, module) && !(module == GearModule.INDUCTION && hasSilkTouch(gear))) {
                on.add(module);
            }
        }
        return on;
    }

    /** Those that work now. */
    public static Set<GearModule> on(ItemStack gear) {
        return on(gear, GearPower.grade(gear));
    }

    public static boolean isOn(ItemStack gear, GearModule module) {
        return on(gear).contains(module);
    }

    /** What one of these costs with these modules, in per cent of what it costs without. */
    static int percent(Gear kind, GearCost what, Set<GearModule> on) {
        int percent = 100;
        if (on.contains(GearModule.BOOSTER) && (what == GearCost.BLOCK || what == GearCost.SHOT)) {
            percent += GearStats.boosterCosts();
        }
        if (what == GearCost.SHOT && kind.host() == GearModule.Host.CASTER) {
            percent += on.contains(GearModule.WIDE_FIELD) ? GearStats.wideFieldCosts() : 0;
            percent += on.contains(GearModule.LIVE_EDGE) ? GearStats.liveEdgeCosts() : 0;
            percent += on.contains(GearModule.FOCUS) ? GearStats.focusCosts() : 0;
        }
        return percent;
    }
}
