package dev.symo.actualgenerators.item.gear;

import dev.symo.actualgenerators.ActualGenerators;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The Magnet module: what a swing, a blow or a shot brings goes to the player and not to the ground. The player picks each stack
 * up as if they had walked over it, so whatever has a say in that has it here, and what finds no room lies where it always did.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
final class Magnet {
    /**
     * One use of a tool: a swing, a whole tree, a blow or a shot. It is paid once, in however many pieces and ticks its drops come,
     * and only when something of it came: what a full bag has no room for costs nothing.
     */
    static final class Pull {
        private boolean paid;

        private boolean canPay(ServerPlayer player, ItemStack tool) {
            return paid || GearPower.canPay(player, tool, GearPower.cost(tool, GearCost.PULL));
        }

        private void pay(ServerPlayer player, ItemStack tool) {
            if (!paid) {
                paid = true;
                GearPower.pay(player, tool, GearPower.cost(tool, GearCost.PULL));
            }
        }

        /** Leaves in the list what the player has no room for, and all of it where there is no charge for the pull. */
        void bring(ServerPlayer player, ItemStack tool, List<ItemStack> drops) {
            if (canPay(player, tool) && pickUp(player, drops)) {
                pay(player, tool);
            }
        }

        /** Whether it came. */
        boolean bring(ServerPlayer player, ItemStack tool, int experience) {
            if (experience <= 0 || !canPay(player, tool)) {
                return false;
            }
            pay(player, tool);
            spill(player.serverLevel(), player.position().add(0, 0.5, 0), experience);
            return true;
        }
    }

    /** Whoever strikes, what with, and the one pull of it. */
    private record Use(ServerPlayer player, ItemStack tool, Pull pull) {
    }

    /** Set while a caster shoots: it may be in either hand, and everything it strikes down is one shot's. */
    private static @Nullable Use shot;
    /** The newest blow that killed, until the tick is over: a sweep kills several at once. */
    private static @Nullable Use blow;
    /** Set from the moment something dies until it has dropped what it drops. */
    private static @Nullable Use kill;
    private static @Nullable LivingEntity victim;

    private Magnet() {
    }

    /** Whether there is a Magnet at work. A stand-in's machine takes what lies there, and has no bag to fill. */
    static boolean reachesFor(ServerPlayer player, ItemStack tool) {
        return !(player instanceof FakePlayer) && player.isAlive() && !player.isRemoved() && GearModules.isOn(tool, GearModule.MAGNET);
    }
    /** Leaves in the list what the player has no room for. Whether there was room for anything. */
    private static boolean pickUp(ServerPlayer player, List<ItemStack> drops) {
        boolean any = false;
        for (ItemStack drop : drops) {
            any |= pickUp(player, drop);
        }
        if (any) {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.2F,
                    1.4F + player.getRandom().nextFloat() * 0.6F);
        }
        return any;
    }

    /** Each piece is off the stack before anybody is asked about it: where a mod throws then, what is in the bag already does not lie on the ground too. */
    private static boolean pickUp(ServerPlayer player, ItemStack stack) {
        int before = stack.getCount();
        boolean room = true;
        while (room && !stack.isEmpty()) {
            ItemEntity item = new ItemEntity(player.serverLevel(), player.getX(), player.getY(), player.getZ(), stack.split(stack.getMaxStackSize()));
            item.setNoPickUpDelay();
            try {
                item.playerTouch(player);
            } finally {
                // A backpack of another mod takes what is in it and leaves the game to clear the empty one away.
                if (!item.isRemoved() && !item.getItem().isEmpty()) {
                    stack.grow(item.getItem().getCount());
                    room = false;
                }
            }
        }
        return stack.getCount() < before;
    }

    /** In one lump, or in as few as hold it: an orb is saved with no more than 32,767. */
    static void spill(ServerLevel level, Vec3 at, int experience) {
        for (int left = experience; left > 0; left -= Short.MAX_VALUE) {
            level.addFreshEntity(new ExperienceOrb(level, at.x, at.y, at.z, Math.min(left, Short.MAX_VALUE)));
        }
    }

    // ---- what is killed

    static void whileShooting(ServerPlayer player, ItemStack caster, Runnable shooting) {
        shot = new Use(player, caster, new Pull());
        try {
            shooting.run();
        } finally {
            shot = null;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        // A client says so of its own copy too, in singleplayer on another thread than the server's.
        if (event.getEntity().level().isClientSide) {
            return;
        }
        kill = null;
        victim = null;
        // What another player had on them lies where they died.
        if (!(event.getSource().getDirectEntity() instanceof ServerPlayer player) || event.getEntity() instanceof Player) {
            return;
        }
        Use use = shot != null && shot.player == player ? shot : blowOf(player);
        if (use.tool.getItem() instanceof ArcToolItem && reachesFor(player, use.tool)) {
            kill = use;
            victim = event.getEntity();
        }
    }

    private static Use blowOf(ServerPlayer player) {
        ItemStack tool = player.getMainHandItem();
        if (blow == null || blow.player != player || blow.tool != tool) {
            blow = new Use(player, tool, new Pull());
        }
        return blow;
    }

    /** The game asks for this one first. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onExperience(LivingExperienceDropEvent event) {
        Use use = kill;
        if (use != null && event.getEntity() == victim && use.pull.bring(use.player, use.tool, event.getDroppedExperience())) {
            event.setDroppedExperience(0);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDrops(LivingDropsEvent event) {
        Use use = kill;
        if (use == null || event.getEntity() != victim) {
            return;
        }
        kill = null;
        victim = null;
        List<ItemEntity> plain = event.getDrops().stream().filter(item -> item.getClass() == ItemEntity.class).toList();
        List<ItemStack> stacks = new ArrayList<>(plain.stream().map(ItemEntity::getItem).toList());
        try {
            use.pull.bring(use.player, use.tool, stacks);
        } catch (RuntimeException | LinkageError thrown) {
            // Out of a drop event the game would throw away all of it, what is in the bag and what is not: what was left goes on to the ground.
            ActualGenerators.LOGGER.error("Another mod threw while a Magnet brought what {} dropped", event.getEntity().getType(), thrown);
        }
        for (int place = 0; place < plain.size(); place++) {
            if (stacks.get(place).isEmpty()) {
                event.getDrops().remove(plain.get(place));
            } else {
                plain.get(place).setItem(stacks.get(place));
            }
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        blow = null;
        kill = null;
        victim = null;
    }
}
