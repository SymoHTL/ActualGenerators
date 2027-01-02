package dev.symo.actualgenerators.compat.jei;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.client.PageDrawing;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.menu.Wheel;
import dev.symo.actualgenerators.recipe.Calculator;
import dev.symo.actualgenerators.recipe.CalculatorPage;
import dev.symo.actualgenerators.registry.ModBlocks;
import mezz.jei.api.gui.builder.IIngredientConsumer;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.gui.inputs.RecipeSlotUnderMouse;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.gui.widgets.ISlottedRecipeWidget;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * The calculator: one page a multiblock. A page is not fixed the way a recipe's is, so its slots
 * are a pool made once with nothing in them, dealt out again after every press ({@link Dealt}).
 * What a page is looked up under is the controller and every block a wall of it can be.
 */
public class CalculatorCategory implements IRecipeCategory<Calculator> {
    public static final RecipeType<Calculator> TYPE = RecipeType.create(ActualGenerators.MODID, "multiblocks", Calculator.class);
    /** Where a slot that holds nothing waits. */
    private static final int AWAY = -1000;
    private static final int FLUID_FILLS_AT = 1;

    private final IDrawable icon;

    public CalculatorCategory(IGuiHelper helper) {
        this.icon = helper.createDrawableItemLike(ModBlocks.MACHINE_CASING.get());
    }

    @Override
    public RecipeType<Calculator> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.actualgenerators.multiblocks");
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public int getWidth() {
        return CalculatorPage.WIDTH;
    }

    @Override
    public int getHeight() {
        return CalculatorPage.HEIGHT;
    }

    @Override
    public ResourceLocation getRegistryName(Calculator calculator) {
        return BuiltInRegistries.BLOCK.getKey(calculator.block()).withPrefix("multiblock/");
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Calculator calculator, IFocusGroup focuses) {
        builder.addInvisibleIngredients(RecipeIngredientRole.INPUT)
                .addItemStacks(calculator.plan().blocks().keySet().stream().map(ItemStack::new).toList());
        if (calculator.plan().hasCoils()) {
            builder.addInvisibleIngredients(RecipeIngredientRole.INPUT)
                    .addItemStacks(MultiblockPlan.coils().stream().map(ItemStack::new).toList());
        }
        if (calculator.plan().hasRings()) {
            builder.addInvisibleIngredients(RecipeIngredientRole.INPUT)
                    .addItemStacks(ModBlocks.STORAGE_RINGS.values().stream().map(ring -> new ItemStack(ring.get())).toList());
        }
        for (int index = 0; index < CalculatorPage.MOST_SLOTS; index++) {
            int slot = index;
            builder.addSlot(RecipeIngredientRole.RENDER_ONLY, AWAY, AWAY)
                    .setFluidRenderer(FLUID_FILLS_AT, false, 16, 16)
                    .addRichTooltipCallback((view, tooltip) -> {
                        List<CalculatorPage.Slot> slots = calculator.page().slots();
                        if (slot < slots.size() && !slots.get(slot).exact().getString().isEmpty()) {
                            tooltip.add(slots.get(slot).exact());
                        }
                    });
        }
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, Calculator calculator, IFocusGroup focuses) {
        List<IRecipeSlotDrawable> pool = List.copyOf(builder.getRecipeSlots().getSlots());
        builder.addSlottedWidget(new Dealt(calculator, pool), pool);
        builder.addInputHandler(new PageCategory.Clicks(CalculatorPage.WIDTH, CalculatorPage.HEIGHT,
                (x, y, big, asking) -> PageDrawing.click(calculator, x, y, big, asking),
                (wheel, x, y, by) -> PageDrawing.scroll(wheel, calculator, x, y, by), new Wheel()));
    }

    @Override
    public void draw(Calculator calculator, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        PageDrawing.draw(graphics, calculator, mouseX, mouseY);
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltip, Calculator calculator, IRecipeSlotsView slots, double mouseX, double mouseY) {
        tooltip.addAll(PageDrawing.tooltip(calculator, mouseX, mouseY));
    }

    /** The pool of slots of one open page: as many as the page has are in their places, the rest are away. */
    private static final class Dealt implements ISlottedRecipeWidget {
        private final Calculator calculator;
        private final List<IRecipeSlotDrawable> pool;
        private @Nullable CalculatorPage dealt;

        Dealt(Calculator calculator, List<IRecipeSlotDrawable> pool) {
            this.calculator = calculator;
            this.pool = pool;
        }

        private List<IRecipeSlotDrawable> inUse() {
            CalculatorPage page = calculator.page();
            if (page != dealt) {
                dealt = page;
                for (int index = 0; index < pool.size(); index++) {
                    IRecipeSlotDrawable slot = pool.get(index);
                    slot.clearDisplayOverrides();
                    IIngredientConsumer shown = slot.createDisplayOverrides();
                    if (index >= page.slots().size()) {
                        slot.setPosition(AWAY, AWAY);
                        continue;
                    }
                    CalculatorPage.Slot wanted = page.slots().get(index);
                    slot.setPosition(wanted.frame().x() + 1, wanted.frame().y() + 1);
                    if (wanted.fluids().isEmpty()) {
                        shown.addItemStacks(wanted.items());
                    } else {
                        shown.addIngredients(NeoForgeTypes.FLUID_STACK, wanted.fluids());
                    }
                }
            }
            return pool.subList(0, Math.min(pool.size(), page.slots().size()));
        }

        @Override
        public ScreenPosition getPosition() {
            return new ScreenPosition(0, 0);
        }

        @Override
        public void drawWidget(GuiGraphics graphics, double mouseX, double mouseY) {
            inUse().forEach(slot -> slot.draw(graphics));
            PageDrawing.drawCounts(graphics, calculator.page());
        }

        @Override
        public Optional<RecipeSlotUnderMouse> getSlotUnderMouse(double mouseX, double mouseY) {
            for (IRecipeSlotDrawable slot : inUse()) {
                if (slot.isMouseOver(mouseX, mouseY)) {
                    return Optional.of(new RecipeSlotUnderMouse(slot, 0, 0));
                }
            }
            return Optional.empty();
        }
    }
}
