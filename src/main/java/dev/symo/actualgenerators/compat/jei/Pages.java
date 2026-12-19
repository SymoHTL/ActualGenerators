package dev.symo.actualgenerators.compat.jei;

import dev.symo.actualgenerators.recipe.RecipePage;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Arrays;
import java.util.Iterator;
import java.util.List;

/**
 * How a category puts a {@link RecipePage} on the screen: every slot where its cell says, in the
 * frame its cell says, the amount beside it, the arrow and the line under them. A category lays
 * nothing out itself.
 */
final class Pages {
    private static final int TEXT_COLOUR = 0x404040;
    /** A fluid fills its square whatever its amount: the amount is the text beside it. */
    private static final int FLUID_FILLS_AT = 1;

    private Pages() {
    }

    static IRecipeSlotBuilder slot(IRecipeLayoutBuilder builder, RecipePage.Cell cell) {
        // One frame for both ways: the wide result frame is twenty-six pixels and stood in its neighbour.
        return builder.addSlot(cell.output() ? RecipeIngredientRole.OUTPUT : RecipeIngredientRole.INPUT, cell.x(), cell.y())
                .setStandardSlotBackground();
    }

    /** Every item an ingredient takes, each stamped with the count the recipe takes of it. */
    static void items(IRecipeLayoutBuilder builder, Iterator<RecipePage.Cell> cells, SizedIngredient ingredient) {
        List<ItemStack> stacks = Arrays.stream(ingredient.ingredient().getItems())
                .map(stack -> stack.copyWithCount(ingredient.count()))
                .toList();
        slot(builder, cells.next()).addItemStacks(stacks);
    }

    static void item(IRecipeLayoutBuilder builder, Iterator<RecipePage.Cell> cells, ItemStack stack) {
        slot(builder, cells.next()).addItemStack(stack);
    }

    static void fluids(IRecipeLayoutBuilder builder, Iterator<RecipePage.Cell> cells, List<FluidStack> stacks) {
        slot(builder, cells.next()).setFluidRenderer(FLUID_FILLS_AT, false, 16, 16)
                .addIngredients(NeoForgeTypes.FLUID_STACK, stacks);
    }

    static void draw(GuiGraphics graphics, RecipePage page, IDrawable arrow, Component line) {
        arrow.draw(graphics, page.arrow().x(), page.arrow().y());
        for (RecipePage.Cell cell : page.cells()) {
            if (!cell.amount().isEmpty()) {
                fitted(graphics, cell.amount(), cell.label().x(), cell.label().y(), cell.label().width());
            }
        }
        graphics.drawString(Minecraft.getInstance().font, line, page.text().x(), page.text().y(), TEXT_COLOUR, false);
    }

    /** Drawn smaller when it is wider than its room, which only a pack's recipe with an odd amount is. */
    private static void fitted(GuiGraphics graphics, String text, int x, int y, int room) {
        int wide = Minecraft.getInstance().font.width(text);
        if (wide <= room) {
            graphics.drawString(Minecraft.getInstance().font, text, x, y, TEXT_COLOUR, false);
            return;
        }
        float scale = room / (float) wide;
        graphics.pose().pushPose();
        graphics.pose().translate(x, y + (1 - scale) * 4, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(Minecraft.getInstance().font, text, 0, 0, TEXT_COLOUR, false);
        graphics.pose().popPose();
    }

    /** "5" for a hundred ticks, "1.5" for thirty. */
    static String seconds(int ticks) {
        return ticks % 20 == 0 ? Integer.toString(ticks / 20) : String.format(java.util.Locale.ROOT, "%.1f", ticks / 20.0);
    }
}
