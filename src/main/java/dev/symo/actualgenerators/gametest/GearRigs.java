package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.item.gear.Gear;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.item.gear.GearModuleItem;
import dev.symo.actualgenerators.item.gear.GearPower;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** What the tests of the tools and of the Arc Suit share. */
final class GearRigs {
    static final int LEAD = 0;
    static final int NICKEL = 1;
    static final int SILVER = 2;
    static final int LITHIUM = 3;
    static final int DARMSTADTIUM = 4;

    private GearRigs() {
    }

    static ItemStack crystal(int grade, long energy) {
        return FluxCrystalItem.withEnergy(ModItems.fluxCrystals().get(grade).toStack(), 1, energy);
    }

    static ItemStack full(int grade) {
        return crystal(grade, ModItems.fluxCrystals().get(grade).get().capacity());
    }

    /** A tool with this in it, each in the slot it belongs in. */
    static ItemStack fitted(ItemStack tool, ItemStack... parts) {
        for (ItemStack part : parts) {
            int slot = ((Gear) tool.getItem()).slotFor(tool, part);
            if (slot < 0) {
                throw new GameTestAssertException("the rig: " + part + " does not go into " + tool);
            }
            GearPower.slots(tool).setStackInSlot(slot, part);
        }
        return tool;
    }

    static ItemStack module(GearModule module) {
        GearModuleItem item = ModItems.gearModule(module).get();
        return new ItemStack(item);
    }

    /** Puts a player at a place, by the test's own coordinates, looking at the middle of a block. */
    static void stand(GameTestHelper helper, ServerPlayer player, Vec3 feet, BlockPos at) {
        Vec3 there = helper.absoluteVec(feet);
        player.setPos(there);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absolutePos(at).getCenter());
    }

    /** A click of the use button at nothing. */
    static void useInTheAir(GameTestHelper helper, ServerPlayer player, boolean crouching) {
        player.setShiftKeyDown(crouching);
        player.gameMode.useItem(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
        player.setShiftKeyDown(false);
    }

    static boolean breakBlock(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        return player.gameMode.destroyBlock(helper.absolutePos(pos));
    }

    /** How many of an item lie about in the test, or of every item with none named. */
    static int lying(GameTestHelper helper, Item item) {
        return drops(helper).stream().filter(drop -> item == null || drop.getItem().is(item)).mapToInt(drop -> drop.getItem().getCount()).sum();
    }

    static List<ItemEntity> drops(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, AABB.encapsulatingFullBlocks(helper.absolutePos(new BlockPos(-6, -1, -6)),
                helper.absolutePos(new BlockPos(30, 60, 30))));
    }

    static void sweep(GameTestHelper helper) {
        drops(helper).forEach(ItemEntity::discard);
    }

    static Holder<Enchantment> enchantment(GameTestHelper helper, ResourceKey<Enchantment> key) {
        return helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
    }

    /** Lays the same block in a box, by the test's own coordinates. */
    static void box(GameTestHelper helper, BlockPos from, BlockPos to, Block block) {
        BlockPos.betweenClosed(from, to).forEach(pos -> helper.setBlock(pos.immutable(), block));
    }
}
