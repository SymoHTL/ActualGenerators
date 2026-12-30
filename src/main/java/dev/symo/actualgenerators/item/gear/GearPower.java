package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.item.FluxCouplerItem;
import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.machine.MachineEnergyStorage;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.ComponentItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;

/**
 * The Flux Crystal in a piece of {@link Gear}: what it holds, how good it makes the tool, and the
 * one way anything is paid out of it.
 *
 * <p>The charge stays in the crystal, which stays a crystal: taken out it is worth what is in it.
 * Nothing draws on the tool from outside; a charger fills it through the standard FE door.
 */
public final class GearPower {
    /** The crystal's slot; the modules' come after it ({@link GearModules}). */
    public static final int SLOT_CRYSTAL = 0;
    public static final int SLOT_COUNT = 1 + GearModules.TOOL_SLOTS;
    /** The player is told once a crystal falls below this share of itself. */
    private static final int LOW_PERCENT = 10;

    private GearPower() {
    }

    /** The slots of a tool, read and written straight through to the stack. */
    public static IItemHandlerModifiable slots(ItemStack gear) {
        return new ComponentItemHandler(gear, ModDataComponents.SLOTS.get(), SLOT_COUNT);
    }

    /** What lies in one of its slots: a copy, to look at. */
    public static ItemStack in(ItemStack gear, int slot) {
        ItemContainerContents contents = gear.get(ModDataComponents.SLOTS.get());
        // Empty slots at the end are not stored, so the component can be shorter than the slots.
        return contents == null || slot >= contents.getSlots() ? ItemStack.EMPTY : contents.getStackInSlot(slot);
    }

    public static ItemStack crystal(ItemStack gear) {
        ItemStack crystal = in(gear, SLOT_CRYSTAL);
        return crystal.getItem() instanceof FluxCrystalItem ? crystal : ItemStack.EMPTY;
    }

    /** The place of its crystal in {@link ModItems#fluxCrystals()}, or -1 with none in it. */
    public static int grade(ItemStack gear) {
        return FluxCrystalItem.rung(crystal(gear)) - 1;
    }

    /** The metal of the crystal of this grade, as ids and textures have it: "lead". */
    public static String metal(int grade) {
        return ModItems.fluxCrystals().get(grade).getId().getPath().replace("_flux_crystal", "");
    }

    /** The crystal its picture shows: 0 for none, else one more than its place in the ladder. */
    public static final ResourceLocation SHOWN_CRYSTAL = FluxCouplerItem.SHOWN_CRYSTAL;

    public static float shownValue(ItemStack gear) {
        return grade(gear) + 1;
    }

    /** The grade that counts now: -1 as well when what is left in the crystal is good for nothing. */
    public static int liveGrade(ItemStack gear) {
        return energy(gear) >= least(gear) ? grade(gear) : -1;
    }

    private static long least(ItemStack gear) {
        return gear.getItem() instanceof Gear kind ? kind.least(gear) : 1;
    }

    /** The FE one of these costs with the crystal and the modules that are in it; nothing without a crystal. */
    public static long cost(ItemStack gear, GearCost what) {
        long fe = what.fe(capacity(gear));
        int extra = percent(gear, what) - 100;
        // In two parts, as the share itself: a crystal can be as large as a number gets.
        return extra <= 0 ? fe : fe + fe / 100 * extra + (fe % 100 * extra + 99) / 100;
    }

    private static int percent(ItemStack gear, GearCost what) {
        return gear.getItem() instanceof Gear kind ? GearModules.percent(kind, what, GearModules.on(gear)) : 100;
    }

    /** A price as a line says it: what it is of any crystal, and the FE that makes of the one in it. */
    public static Component saysPrice(ItemStack gear, GearCost what) {
        String percent = Numbers.trimmed(GearCost.percent(what.share() * percent(gear, what) / 100.0), 4);
        return crystal(gear).isEmpty() ? Component.translatable("gui.actualgenerators.gear.price.share", percent)
                : Component.translatable("gui.actualgenerators.gear.price", Numbers.grouped(cost(gear, what)), percent);
    }

    public static long energy(ItemStack gear) {
        return FluxCrystalItem.energyOf(crystal(gear));
    }

    public static long capacity(ItemStack gear) {
        return FluxCrystalItem.capacity(crystal(gear));
    }

    /** Whether it does anything in these hands. In creative nothing is paid, but a crystal has to be in it. */
    public static boolean works(Player player, ItemStack gear) {
        return player.hasInfiniteMaterials() ? grade(gear) >= 0 : liveGrade(gear) >= 0;
    }

    /** Whether it works and this much is there. */
    public static boolean canPay(Player player, ItemStack gear, long fe) {
        return works(player, gear) && (player.hasInfiniteMaterials() || energy(gear) >= fe);
    }

    /**
     * Takes FE out of the crystal, as much as is there, and says what that was. The player is told
     * when it runs low and when what is left is good for nothing more.
     */
    public static long pay(Player player, ItemStack gear, long fe) {
        if (player.hasInfiniteMaterials()) {
            return fe;
        }
        ItemStack crystal = crystal(gear);
        long before = FluxCrystalItem.energyOf(crystal);
        long paid = Math.min(before, fe);
        if (paid <= 0) {
            return 0;
        }
        FluxCrystalItem.setEnergy(crystal, before - paid);
        slots(gear).setStackInSlot(SLOT_CRYSTAL, crystal);
        long low = FluxCrystalItem.capacity(crystal) / 100 * LOW_PERCENT;
        if (before - paid < least(gear)) {
            player.displayClientMessage(saysWhyNot(gear), true);
        } else if (before > low && before - paid <= low) {
            player.displayClientMessage(Component.translatable("message.actualgenerators.gear.low", gear.getHoverName(), Numbers.sent(LOW_PERCENT)), true);
        }
        return paid;
    }

    /** Why a tool does nothing. */
    public static Component saysWhyNot(ItemStack gear) {
        if (energy(gear) > 0) {
            return Component.translatable("message.actualgenerators.gear.too_little", gear.getHoverName(), Numbers.sent(least(gear)));
        }
        return Component.translatable(crystal(gear).isEmpty() ? "message.actualgenerators.gear.no_crystal"
                : "message.actualgenerators.gear.empty", gear.getHoverName());
    }

    /** Its charge, in the words of every other window. */
    public static Component saysCharge(ItemStack gear) {
        return crystal(gear).isEmpty() ? Component.translatable("gui.actualgenerators.gear.no_crystal")
                : Component.translatable("gui.actualgenerators.energy", Numbers.grouped(energy(gear)), Numbers.grouped(capacity(gear)));
    }

    /** Puts FE into the crystal, as much as it has room for, and says what that was. How fast is for the caller to ask. */
    static long charge(ItemStack gear, long fe) {
        ItemStack crystal = crystal(gear);
        long stored = FluxCrystalItem.energyOf(crystal);
        long taken = Math.min(FluxCrystalItem.capacity(crystal) - stored, fe);
        if (taken <= 0) {
            return 0;
        }
        FluxCrystalItem.setEnergy(crystal, stored + taken);
        slots(gear).setStackInSlot(SLOT_CRYSTAL, crystal);
        return taken;
    }

    /** The FE door a charger finds: it takes and never gives, and asks for the crystal at every call. */
    public static @Nullable IEnergyStorage door(ItemStack gear) {
        return gear.getCount() != 1 || crystal(gear).isEmpty() ? null : new Door(gear);
    }

    private record Door(ItemStack gear) implements IEnergyStorage {
        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            ItemStack crystal = crystal(gear);
            long stored = FluxCrystalItem.energyOf(crystal);
            int taken = (int) Math.min(Math.max(0, FluxCrystalItem.capacity(crystal) - stored),
                    Math.min(FluxCrystalItem.transferRate(crystal), toReceive));
            if (taken <= 0) {
                return 0;
            }
            return simulate ? taken : (int) charge(gear, taken);
        }

        @Override
        public int extractEnergy(int toExtract, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return MachineEnergyStorage.inAnInt(energy(gear), capacity(gear));
        }

        @Override
        public int getMaxEnergyStored() {
            return (int) Math.min(capacity(gear), Integer.MAX_VALUE);
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }

    /**
     * A right click with a crystal or a module on the cursor onto the tool in the inventory: one goes
     * in, and what was there comes back, onto the cursor when that is free and else into the bag.
     */
    public static boolean clickedWith(ItemStack gear, ItemStack carried, Slot slot, ClickAction action, Player player,
            SlotAccess cursor) {
        if (action != ClickAction.SECONDARY || !slot.allowModification(player) || !(gear.getItem() instanceof Gear kind)) {
            return false;
        }
        int into = kind.slotFor(gear, carried);
        if (into < 0) {
            if (!(carried.getItem() instanceof GearModuleItem item) || !kind.modules().contains(item.module())) {
                return false;
            }
            // One of its own that finds no place: said, and the two are not swapped as if it had been anything.
            if (player instanceof ServerPlayer) {
                player.displayClientMessage(GearModules.whyNowhere(gear, item.module()), true);
            }
            return true;
        }
        IItemHandlerModifiable slots = slots(gear);
        ItemStack out = slots.getStackInSlot(into).copy();
        slots.setStackInSlot(into, carried.copyWithCount(1));
        if (carried.getCount() == 1) {
            cursor.set(out);
        } else {
            carried.shrink(1);
            if (!out.isEmpty()) {
                player.getInventory().placeItemBackInInventory(out);
            }
        }
        player.playSound(SoundEvents.BUNDLE_INSERT, 0.8F, 0.8F + player.level().getRandom().nextFloat() * 0.4F);
        return true;
    }

    // ---- the bar under the item

    /** In the crystals' own colour, so every charge in the mod reads the same. */
    static final int BAR_COLOUR = 0x4FD8E8;

    static int barWidth(ItemStack gear) {
        long capacity = capacity(gear);
        return capacity <= 0 ? 0 : (int) Math.round(Math.min(Item.MAX_BAR_WIDTH, Item.MAX_BAR_WIDTH * (double) energy(gear) / capacity));
    }
}
