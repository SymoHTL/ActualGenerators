package dev.symo.actualgenerators.recipe;

import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.generator.AnnihilationFurnaceBlockEntity;
import dev.symo.actualgenerators.generator.EnchantmentCombustorBlockEntity;
import dev.symo.actualgenerators.generator.PhotovoreBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.menu.PadWindowText;
import dev.symo.actualgenerators.processing.CrudeBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModTags;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.ToLongFunction;

/**
 * What a machine that eats things pays for one of them, as a page of the recipe viewer. Every
 * thing worth the same is on one page, so a pack's thousand blocks are a few dozen of them; the
 * figures are the machines' own functions, asked for the item.
 *
 * @param name  the page's path, the same as long as what it is worth is
 * @param items what goes in, any of them; none for a page of something a machine brings up
 * @param left  what comes back out, or nothing
 * @param fluid what a machine brings up, or empty
 */
public record Worth(String name, List<ItemStack> items, List<ItemStack> left, FluidStack fluid, RecipePage page) {

    /** Every block the Annihilation Furnace takes, by what it is worth. */
    public static List<Worth> annihilation() {
        int ticks = AnnihilationFurnaceBlockEntity.baseTicksPerOperation();
        return grouped("annihilation/", AnnihilationFurnaceBlockEntity::energyFor, fe -> RecipePage.worth(ticks, true, false, fe(fe)));
    }

    /** Every light the Photovore eats. A meal has no time of its own: it pays when it is eaten. */
    public static List<Worth> photovore() {
        return grouped("photovore/", stack -> {
            Block block = Block.byItem(stack.getItem());
            return block.defaultBlockState().is(ModTags.Blocks.PHOTOVORE_FOOD)
                    ? PhotovoreBlockEntity.worthOf(block.defaultBlockState()) : 0;
        }, fe -> RecipePage.worth(0, true, false, fe(fe)));
    }

    /** What burns under the Crude Blast Furnace, by how many items one of it smelts. */
    public static List<Worth> blastFuel() {
        int each = Math.max(1, CrudeBlastFurnaceBlockEntity.fuelTicksPerItem());
        return grouped("blast_fuel/", stack -> CrudeBlastFurnaceBlockEntity.isFuel(stack) ? stack.getBurnTime(null) : 0,
                ticks -> RecipePage.worth(0, false, false,
                        Component.translatable("jei.actualgenerators.smelts", CalculatorPage.perMinute(ticks / (double) each))));
    }

    /** An enchanted book of every level there is, by the level: any other item pays by its levels too. */
    public static List<Worth> combustor(HolderLookup.Provider registries) {
        Map<Integer, List<ItemStack>> books = new TreeMap<>();
        registries.lookupOrThrow(Registries.ENCHANTMENT).listElements().forEach(enchantment -> {
            for (int level = 1; level <= enchantment.value().getMaxLevel(); level++) {
                books.computeIfAbsent(level, any -> new ArrayList<>())
                        .add(EnchantedBookItem.createForEnchantment(new EnchantmentInstance(enchantment, level)));
            }
        });
        int ticks = ServerConfig.valueOr(ServerConfig.COMBUSTOR_TICKS_PER_ITEM, 100);
        long each = ServerConfig.valueOr(ServerConfig.COMBUSTOR_FE_PER_ENCHANTMENT_LEVEL, 2_000);
        List<Worth> pages = new ArrayList<>();
        books.forEach((level, stacks) -> pages.add(new Worth("combustor/" + level, List.copyOf(stacks),
                List.of(EnchantmentCombustorBlockEntity.stripped(new ItemStack(Items.ENCHANTED_BOOK))), FluidStack.EMPTY,
                RecipePage.worth(ticks, true, true, fe(level * each)))));
        return pages;
    }

    /**
     * A bucket of the brine the Geothermal Fissure Tap brings up, a page a square plate: how long it takes one warm and at full
     * depth, and the FE it makes meanwhile. A config that has it make nothing has no page.
     */
    public static List<Worth> brine() {
        MultiblockPlan.Choice choice = MultiblockPlan.brine();
        FluidStack bucket = new FluidStack(ModFluids.THERMAL_BRINE.source().get(), 1000);
        List<Worth> pages = new ArrayList<>();
        for (MultiblockPlan plan : MultiblockPlan.of(ModBlocks.GEOTHERMAL_TAP.get()).sizes()) {
            int side = plan.box().sizeX();
            MultiblockPlan.Figures figures = plan.figures(choice);
            if (side == plan.box().sizeZ() && figures.lot() > 0) {
                double ticks = (double) bucket.getAmount() * figures.ticks() / figures.lot();
                pages.add(new Worth("brine/" + side, List.of(), List.of(), bucket, RecipePage.byproduct(bucket.getAmount(),
                        (int) Math.round(Math.min(Integer.MAX_VALUE, ticks)), plan.sizeName(),
                        fe(Math.round(ticks * figures.fe())))));
            }
        }
        return pages;
    }

    private static Component[] fe(long amount) {
        return new Component[]{Component.translatable("jei.actualgenerators.worth", Numbers.grouped(amount)),
                Component.translatable("jei.actualgenerators.worth", PadWindowText.compact(amount))};
    }

    /** One page for everything worth the same, the least first; what is worth nothing is refused and has none. */
    private static List<Worth> grouped(String path, ToLongFunction<ItemStack> worth, Function<Long, RecipePage> page) {
        Map<Long, List<ItemStack>> found = new TreeMap<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack stack = new ItemStack(item);
            long value = worth.applyAsLong(stack);
            if (value > 0) {
                found.computeIfAbsent(value, any -> new ArrayList<>()).add(stack);
            }
        }
        List<Worth> pages = new ArrayList<>();
        found.forEach((value, stacks) -> pages.add(new Worth(path + value, List.copyOf(stacks), List.of(), FluidStack.EMPTY, page.apply(value))));
        return pages;
    }
}
