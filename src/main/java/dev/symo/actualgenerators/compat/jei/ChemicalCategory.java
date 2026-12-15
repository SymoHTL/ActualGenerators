package dev.symo.actualgenerators.compat.jei;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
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
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import java.util.Arrays;
import java.util.List;

/**
 * The Refinery's and the Chemical Reactor's pages in JEI, one category per machine over the one
 * recipe record: items and fluids in, items and fluids out, and what one operation draws and how
 * long it takes (the lot multiplies the first, never the second).
 */
public class ChemicalCategory implements IRecipeCategory<RecipeHolder<ChemicalRecipe>> {
    public static final RecipeType<RecipeHolder<ChemicalRecipe>> REFINING = RecipeType.createRecipeHolderType(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "refining"));
    public static final RecipeType<RecipeHolder<ChemicalRecipe>> REACTING = RecipeType.createRecipeHolderType(
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "reacting"));

    private static final int WIDTH = 160;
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

    private final ChemicalRecipe.Kind kind;
    private final IDrawable icon;
    private final IDrawable arrow;

    public ChemicalCategory(IGuiHelper helper, ChemicalRecipe.Kind kind) {
        this.kind = kind;
        this.icon = helper.createDrawableItemLike(kind == ChemicalRecipe.Kind.REFINING
                ? ModBlocks.REFINERY.get() : ModBlocks.CHEMICAL_REACTOR.get());
        this.arrow = helper.createAnimatedRecipeArrow(ARROW_TICKS);
    }

    public static RecipeType<RecipeHolder<ChemicalRecipe>> type(ChemicalRecipe.Kind kind) {
        return kind == ChemicalRecipe.Kind.REFINING ? REFINING : REACTING;
    }

    @Override
    public RecipeType<RecipeHolder<ChemicalRecipe>> getRecipeType() {
        return type(kind);
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.actualgenerators." + kind.path());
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
    public ResourceLocation getRegistryName(RecipeHolder<ChemicalRecipe> holder) {
        return holder.id();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<ChemicalRecipe> holder, IFocusGroup focuses) {
        ChemicalRecipe recipe = holder.value();
        int x = INPUT_X;
        for (SizedIngredient ingredient : recipe.ingredients()) {
            List<ItemStack> stacks = Arrays.stream(ingredient.ingredient().getItems())
                    .map(stack -> stack.copyWithCount(ingredient.count()))
                    .toList();
            builder.addInputSlot(x, SLOT_Y).setStandardSlotBackground().addItemStacks(stacks);
            x += SLOT_STEP;
        }
        for (SizedFluidIngredient ingredient : recipe.fluidIngredients()) {
            builder.addSlot(RecipeIngredientRole.INPUT, x, SLOT_Y).setStandardSlotBackground()
                    .addIngredients(NeoForgeTypes.FLUID_STACK, List.of(ingredient.getFluids()));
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
    public void draw(RecipeHolder<ChemicalRecipe> holder,
                     IRecipeSlotsView slots,
                     GuiGraphics graphics,
                     double mouseX,
                     double mouseY) {
        arrow.draw(graphics, ARROW_X, ARROW_Y);
        graphics.drawString(Minecraft.getInstance().font,
                Component.translatable("jei.actualgenerators.chemical.needs", energyPerTick(),
                        holder.value().ticks() / 20),
                INPUT_X, TEXT_Y, TEXT_COLOUR, false);
    }

    /** The server's figure once a world is joined (server configs ride the login), the default before. */
    private int energyPerTick() {
        ModConfigSpec.IntValue value = kind == ChemicalRecipe.Kind.REFINING
                ? ServerConfig.REFINERY_ENERGY_PER_OPERATION_TICK
                : ServerConfig.REACTOR_ENERGY_PER_OPERATION_TICK;
        return ServerConfig.SPEC.isLoaded() ? value.get() : value.getDefault();
    }
}
