package dev.symo.actualgenerators.logistics;

import dev.symo.actualgenerators.item.TierUpgradeItem;
import dev.symo.actualgenerators.machine.MachineTier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Tier upgrades between the pads of a label and the one player whose hand changed it
 * ({@link LinkNetworkManager#publishTier}). What a pad is to have comes off the player's cursor, then
 * out of the inventory; what the pads had is kept until every pad is done and goes back in whole
 * stacks, at the player's feet where the inventory is full.
 *
 * <p>A pad gives up what it has only once the new one is in hand, so none is worse off for a player
 * who carries too few; and for one item that goes in one is taken, so none is made and none is lost.
 */
final class TierSwap {
    private final Player player;
    private final MachineTier tier;
    private final List<ItemStack> out = new ArrayList<>();
    /** The player has no more of the tier: the rest of a thousand pads need not look again. */
    private boolean dry;

    TierSwap(Player player, MachineTier tier) {
        this.player = player;
        this.tier = tier;
    }

    /**
     * Whether somebody is there to pay and to be paid. Whoever left was saved with what they carried
     * before their window closed, and whoever is dead has dropped it: what is taken from them is there
     * twice, and what they are given is gone. A machine that plays a player is nobody.
     */
    static boolean isThere(@Nullable Player player) {
        return player instanceof ServerPlayer there && there.isAlive() && !there.isRemoved() && !there.hasDisconnected() && !there.isFakePlayer();
    }

    /** The pad gets the tier, or keeps what it has when the player has none for it. */
    void fit(PadFace pad) {
        if (pad.tier() == tier) {
            return;
        }
        ItemStack in = tier == MachineTier.NONE ? ItemStack.EMPTY : takeOne();
        if (in.isEmpty() && tier != MachineTier.NONE) {
            return;
        }
        ItemStackHandler slots = pad.upgradeHandler();
        keep(slots.getStackInSlot(PadFace.SLOT_TIER).copy());
        slots.setStackInSlot(PadFace.SLOT_TIER, in);
    }

    /** What came out of the pads, to the player. */
    void giveBack() {
        out.forEach(stack -> PadSnapshot.giveBack(player, stack));
        out.clear();
    }

    private void keep(ItemStack old) {
        if (old.isEmpty()) {
            return;
        }
        for (ItemStack each : out) {
            if (ItemStack.isSameItemSameComponents(each, old)) {
                each.grow(old.getCount());
                return;
            }
        }
        out.add(old);
    }

    /** One of the tier, whatever name an anvil gave it; the stack a player is putting in slot by slot is on the cursor. */
    private ItemStack takeOne() {
        if (dry) {
            return ItemStack.EMPTY;
        }
        AbstractContainerMenu window = player.containerMenu;
        if (TierUpgradeItem.tierOf(window.getCarried()) == tier) {
            ItemStack one = window.getCarried().split(1);
            if (window.getCarried().isEmpty()) {
                window.setCarried(ItemStack.EMPTY);
            }
            return one;
        }
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (TierUpgradeItem.tierOf(inventory.getItem(slot)) == tier) {
                return inventory.removeItem(slot, 1);
            }
        }
        dry = true;
        return ItemStack.EMPTY;
    }
}
