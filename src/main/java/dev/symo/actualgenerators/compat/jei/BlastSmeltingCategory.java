package dev.symo.actualgenerators.compat.jei;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.recipe.BlastSmeltingRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import java.util.Arrays;
import java.util.List;

/**
 * The blast furnaces' page in JEI: the ingredients with their counts, what comes out, and the two
 * things a furnace recipe has that a crafting recipe does not -- the heat it needs and how long
 * it takes at the shortest box. Items and fluids sit in the same rows, so the Refinery's and the
 * Reactor's recipes will read off this page too.
 */
public class BlastSmeltingCategory implements IRecipeCategory<RecipeHolder<BlastSmeltingRecipe>> {
    public static final RecipeType<RecipeHolder<BlastSmeltingRecipe>> TYPE = RecipeType.createRecipeHolderType(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "blast_smelting"));

    private static final int WIDTH = 140;
    private static final int HEIGHT = 44;
    private static final int INPUT_X = 4;
    private static final int OUTPUT_X = 100;
    private static final int SLOT_Y = 4;
    private static final int SLOT_STEP = 18;
    private static final int ARROW_X = 68;
    private static final int ARROW_Y = 5;
    private static final int TEXT_Y = 30;
    private static final int TEXT_COLOUR = 0x404040;
    private static final int ARROW_TICKS = 60;

    private final IDrawable icon;
    private final IDrawable arrow;

    public BlastSmeltingCategory(IGuiHelper helper) {
        this.icon = helper.createDrawableItemLike(ModBlocks.CRUDE_BLAST_FURNACE.get());
        this.arrow = helper.createAnimatedRecipeArrow(ARROW_TICKS);
    }

    @Override
    public RecipeType<RecipeHolder<BlastSmeltingRecipe>> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.actualgenerators.blast_smelting");
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return HEIGHT;
    }

    @Override
    public ResourceLocation getRegistryName(RecipeHolder<BlastSmeltingRecipe> holder) {
        return holder.id();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<BlastSmeltingRecipe> holder, IFocusGroup focuses) {
        BlastSmeltingRecipe recipe = holder.value();
        int x = INPUT_X;
        for (SizedIngredient ingredient : recipe.ingredients()) {
            List<ItemStack> stacks = Arrays.stream(ingredient.ingredient().getItems())
                    .map(stack -> stack.copyWithCount(ingredient.count()))
                    .toList();
            builder.addInputSlot(x, SLOT_Y).setStandardSlotBackground().addItemStacks(stacks);
            x += SLOT_STEP;
        }
        for (SizedFluidIngredient ingredient : recipe.fluidIngredients()) {
            IRecipeSlotBuilder slot = builder.addSlot(RecipeIngredientRole.INPUT, x, SLOT_Y).setStandardSlotBackground();
            slot.addIngredients(NeoForgeTypes.FLUID_STACK, List.of(ingredient.getFluids()));
            x += SLOT_STEP;
        }
        x = OUTPUT_X;
        for (ItemStack result : recipe.results()) {
            builder.addOutputSlot(x, SLOT_Y).setOutputSlotBackground().addItemStack(result);
            x += SLOT_STEP;
        }
        for (FluidStack result : recipe.fluidResults()) {
            builder.addSlot(RecipeIngredientRole.OUTPUT, x, SLOT_Y).setOutputSlotBackground()
                    .addIngredient(NeoForgeTypes.FLUID_STACK, result);
            x += SLOT_STEP;
        }
    }

    @Override
    public void draw(RecipeHolder<BlastSmeltingRecipe> holder,
                     IRecipeSlotsView slots,
                     GuiGraphics graphics,
                     double mouseX,
                     double mouseY) {
        arrow.draw(graphics, ARROW_X, ARROW_Y);
        BlastSmeltingRecipe recipe = holder.value();
        graphics.drawString(Minecraft.getInstance().font,
                Component.translatable("jei.actualgenerators.blast.needs", recipe.heat(), recipe.ticks() / 20),
                INPUT_X, TEXT_Y, TEXT_COLOUR, false);
    }
}
