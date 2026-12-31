package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.FluxRackBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Our recipes that move things about in a crafting grid, at a real crafting table: what lies in the grid and the hand after a click is what lay there before. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class GridRecipeTests {
    private static final String EMPTY = "empty";
    private static final int RESULT = 0;
    private static final int FIRST = 1;

    private GridRecipeTests() {
    }

    /** Crystals go into a rack and come out of it, one at a time and with what they hold, however many lie in a slot of the grid. */
    @GameTest(template = EMPTY)
    public static void aRackFilledInAGridMakesNoCrystalAndLosesNone(GameTestHelper helper) {
        List<List<ItemStack>> grids = List.of(
                List.of(rack(), crystal(0, 1, 40)),
                List.of(rack(), crystal(0, 3, 40)),
                List.of(crystal(0, 2, 0), crystal(1, 5, 700), rack(), crystal(0, 1, 9), crystal(2, 2, 1_000)),
                List.of(rack(crystal(0, 1, 11), crystal(0, 1, 12), crystal(1, 1, 13), crystal(1, 1, 14)), crystal(2, 3, 5)),
                List.of(rack(crystal(0, 1, 11)), crystal(1, 4, 5), crystal(1, 4, 5), crystal(1, 4, 5), crystal(1, 4, 5)));
        for (List<ItemStack> grid : grids) {
            for (ClickType click : List.of(ClickType.PICKUP, ClickType.QUICK_MOVE)) {
                sameAfter(helper, grid, click, true);
            }
        }
        helper.succeed();
    }

    /** A set Filter and a blank one are two set ones; with more blanks than one laid out nothing is made that would cost them. */
    @GameTest(template = EMPTY)
    public static void aFilterCopiedInAGridCostsNoBlankOne(GameTestHelper helper) {
        ItemStack set = StoreRigs.only(Items.IRON_INGOT);
        ItemStack blank = ModItems.FILTER.toStack();
        for (ClickType click : List.of(ClickType.PICKUP, ClickType.QUICK_MOVE)) {
            sameAfter(helper, List.of(set, blank), click, true);
            sameAfter(helper, List.of(set, blank.copyWithCount(5)), click, true);
            sameAfter(helper, List.of(set.copyWithCount(3), blank.copyWithCount(2)), click, true);
            sameAfter(helper, List.of(set), click, true);
            sameAfter(helper, List.of(set, blank, blank), click, false);
            sameAfter(helper, List.of(set, set, blank), click, false);
        }
        helper.succeed();
    }

    /** Lays this out at a crafting table and clicks the result: something comes of it or nothing, and as much is there as before. */
    private static void sameAfter(GameTestHelper helper, List<ItemStack> grid, ClickType click, boolean makes) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        CraftingMenu table = new CraftingMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(BlockPos.ZERO)));
        player.containerMenu = table;
        for (int slot = 0; slot < grid.size(); slot++) {
            table.getSlot(FIRST + slot).set(grid.get(slot).copy());
        }
        String how = click + " on what " + grid + " make";
        helper.assertValueEqual(table.getSlot(RESULT).hasItem(), makes, "whether there is a result: " + how);
        Map<String, Long> before = allOf(table, false);
        table.clicked(RESULT, 0, click, player);
        helper.assertValueEqual(allOf(table, true), before, "what is there after a " + how);
        player.containerMenu = player.inventoryMenu;
    }

    /** Every item in the grid, the bag and on the cursor, and what is in the racks among them, with the FE in it all. A set Filter and a blank one count the same. */
    private static Map<String, Long> allOf(CraftingMenu table, boolean after) {
        Map<String, Long> all = new TreeMap<>();
        for (Slot slot : table.slots) {
            if (slot.index != RESULT) {
                count(all, slot.getItem());
            }
        }
        if (after) {
            count(all, table.getCarried());
        }
        return all;
    }

    private static void count(Map<String, Long> all, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        all.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath(), (long) stack.getCount(), Long::sum);
        if (stack.getItem() instanceof FluxCrystalItem) {
            all.merge("FE", stack.getCount() * FluxCrystalItem.energyOf(stack), Long::sum);
        } else if (stack.is(ModItems.FLUX_RACK)) {
            FluxRackBlockEntity.crystalsIn(stack).forEach(crystal -> count(all, crystal));
        }
    }

    private static ItemStack crystal(int rung, int count, long each) {
        ItemStack crystal = new ItemStack(ModItems.fluxCrystals().get(rung).get(), count);
        FluxCrystalItem.setEnergy(crystal, each);
        return crystal;
    }

    private static ItemStack rack(ItemStack... crystals) {
        ItemStack rack = ModItems.FLUX_RACK.toStack();
        if (crystals.length > 0) {
            NonNullList<ItemStack> cells = NonNullList.withSize(FluxRackBlockEntity.CELLS, ItemStack.EMPTY);
            for (int cell = 0; cell < crystals.length; cell++) {
                cells.set(cell, crystals[cell]);
            }
            FluxRackBlockEntity.setCrystals(rack, cells);
        }
        return rack;
    }
}
