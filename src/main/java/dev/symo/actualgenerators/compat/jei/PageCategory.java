package dev.symo.actualgenerators.compat.jei;

import dev.symo.actualgenerators.client.PageDrawing;
import dev.symo.actualgenerators.menu.Wheel;
import dev.symo.actualgenerators.recipe.Calculator;
import dev.symo.actualgenerators.recipe.LotRecipe;
import dev.symo.actualgenerators.recipe.RecipePage;
import com.mojang.blaze3d.platform.InputConstants;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.gui.inputs.IJeiInputHandler;
import mezz.jei.api.gui.inputs.IJeiUserInput;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * A category whose pages are {@link RecipePage}s: it puts the ingredients into the cells the page
 * has, hands the drawing to {@link PageDrawing}, and passes a click on the size strip on. A
 * subclass says what the page of a recipe is and what goes into its cells, nothing more.
 */
abstract class PageCategory<T> implements IRecipeCategory<T> {
    /** A fluid fills its gauge whatever its amount: the amount is the line under it. */
    private static final int FLUID_FILLS_AT = 1;

    private final RecipeType<T> type;
    private final Component title;
    private final IDrawable icon;
    private final int height;
    private final Map<T, Laid> pages = new IdentityHashMap<>();

    /** A page as it was laid out, and the press of its calculator it was laid out at. */
    private record Laid(int revision, RecipePage page) {
    }

    PageCategory(IGuiHelper helper, RecipeType<T> type, Component title, ItemLike icon, int height) {
        this.type = type;
        this.title = title;
        this.icon = helper.createDrawableItemLike(icon);
        this.height = height;
    }

    protected abstract RecipePage lay(T recipe);

    /** Fills the page's cells in their order: inputs first, items before fluids. */
    protected abstract void fill(T recipe, Cells cells);

    /** The calculator whose size the strip of this recipe's page steps through; null for a page without one. */
    protected @Nullable Calculator calculator(T recipe) {
        return null;
    }

    /** The page as it stands, laid out again only after its size changed. */
    private RecipePage page(T recipe) {
        Calculator calculator = calculator(recipe);
        int revision = calculator == null ? 0 : calculator.revision();
        Laid laid = pages.get(recipe);
        if (laid == null || laid.revision() != revision) {
            laid = new Laid(revision, lay(recipe));
            pages.put(recipe, laid);
        }
        return laid.page();
    }

    @Override
    public RecipeType<T> getRecipeType() {
        return type;
    }

    @Override
    public Component getTitle() {
        return title;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public int getWidth() {
        return RecipePage.WIDTH;
    }

    @Override
    public int getHeight() {
        return height;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, T recipe, IFocusGroup focuses) {
        fill(recipe, new Cells(builder, page(recipe).cells().iterator()));
    }

    @Override
    public void draw(T recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        PageDrawing.draw(graphics, page(recipe), mouseX, mouseY);
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltip, T recipe, IRecipeSlotsView slots, double mouseX, double mouseY) {
        tooltip.addAll(PageDrawing.tooltip(page(recipe), mouseX, mouseY));
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, T recipe, IFocusGroup focuses) {
        Calculator calculator = calculator(recipe);
        if (calculator != null) {
            builder.addInputHandler(new Clicks(RecipePage.WIDTH, height,
                    (x, y, big, asking) -> PageDrawing.click(page(recipe), calculator, x, y, big, asking),
                    (wheel, x, y, by) -> PageDrawing.scroll(wheel, page(recipe), calculator, x, y, by), new Wheel()));
        }
    }

    /** What a press on a page does; {@code asking} only wants to know whether there is anything to press. */
    interface Press {
        boolean at(double x, double y, boolean big, boolean asking);
    }

    /** What a turn of the wheel does on a page: whether it was over a number. */
    interface Scroll {
        boolean at(Wheel wheel, double x, double y, double by);
    }

    /** The two mouse buttons and the wheel over a whole page: right, or shift, or ctrl, is the bigger step. */
    record Clicks(int width, int height, Press press, Scroll scroll, Wheel wheel) implements IJeiInputHandler {
        @Override
        public ScreenRectangle getArea() {
            return new ScreenRectangle(0, 0, width, height);
        }

        @Override
        public boolean handleInput(double x, double y, IJeiUserInput input) {
            InputConstants.Key key = input.getKey();
            if (key.getType() != InputConstants.Type.MOUSE
                    || key.getValue() != InputConstants.MOUSE_BUTTON_LEFT && key.getValue() != InputConstants.MOUSE_BUTTON_RIGHT) {
                return false;
            }
            boolean big = PageDrawing.isBigStep(key.getValue() == InputConstants.MOUSE_BUTTON_RIGHT);
            return press.at(x, y, big, input.isSimulate());
        }

        /** Over a number the wheel is that number's; anywhere else JEI turns to the next recipes with it. */
        @Override
        public boolean handleMouseScrolled(double x, double y, double sideways, double by) {
            double notches = PageDrawing.notches(sideways, by);
            return notches != 0 && scroll.at(wheel, x, y, notches);
        }
    }

    /** The cells of one page, filled one after another. */
    record Cells(IRecipeLayoutBuilder builder, Iterator<RecipePage.Cell> cells) {
        /** What a multiblock takes and what it gives, in the order {@link RecipePage} lays the cells. */
        void lot(LotRecipe recipe) {
            recipe.ingredients().forEach(this::items);
            recipe.fluidIngredients().forEach(ingredient -> fluids(List.of(ingredient.getFluids())));
            recipe.results().forEach(result -> items(List.of(result)));
            recipe.fluidResults().forEach(result -> fluids(List.of(result)));
        }

        private IRecipeSlotBuilder next() {
            RecipePage.Cell cell = cells.next();
            IRecipeSlotBuilder slot = builder.addSlot(cell.output() ? RecipeIngredientRole.OUTPUT : RecipeIngredientRole.INPUT,
                    cell.x(), cell.y());
            return cell.fluid() ? slot.setFluidRenderer(FLUID_FILLS_AT, false, cell.frame().width() - 2, cell.frame().height() - 2) : slot;
        }

        /** Every item an ingredient takes, each stamped with the count the recipe takes of it. */
        void items(SizedIngredient ingredient) {
            items(Arrays.stream(ingredient.ingredient().getItems()).map(stack -> stack.copyWithCount(ingredient.count())).toList());
        }

        void items(List<ItemStack> stacks) {
            next().addItemStacks(stacks);
        }

        void fluids(List<FluidStack> stacks) {
            next().addIngredients(NeoForgeTypes.FLUID_STACK, stacks);
        }
    }
}
