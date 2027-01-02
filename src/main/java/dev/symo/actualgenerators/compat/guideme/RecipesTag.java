package dev.symo.actualgenerators.compat.guideme;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.machine.BeamSpeed;
import dev.symo.actualgenerators.processing.ParticleColliderBlockEntity;
import dev.symo.actualgenerators.recipe.BlastSmeltingRecipe;
import dev.symo.actualgenerators.recipe.BreakUp;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.recipe.LotRecipe;
import dev.symo.actualgenerators.recipe.RecipePage;
import guideme.color.SymbolicColor;
import guideme.compiler.IndexingContext;
import guideme.compiler.IndexingSink;
import guideme.compiler.PageCompiler;
import guideme.compiler.tags.BlockTagCompiler;
import guideme.document.block.LytBlock;
import guideme.document.block.LytBlockContainer;
import guideme.document.block.LytBox;
import guideme.document.block.LytHBox;
import guideme.document.block.LytParagraph;
import guideme.document.block.LytSlot;
import guideme.document.block.LytVBox;
import guideme.document.LytRect;
import guideme.layout.LayoutContext;
import guideme.libs.mdast.mdx.model.MdxJsxElementFields;
import guideme.style.BorderStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * {@code <Recipes type="refining" />}: everything a multiblock makes, out of the game's own recipes, so a recipe a pack changed
 * is changed here. One line a recipe: what goes in, what comes out, how long it takes, and the heat or the particle it needs.
 */
final class RecipesTag extends BlockTagCompiler {
    @Override
    public Set<String> getTagNames() {
        return Set.of("Recipes");
    }

    @Override
    protected void compile(PageCompiler compiler, LytBlockContainer parent, MdxJsxElementFields tag) {
        String type = tag.getAttributeString("type", "");
        Optional<RecipeType<?>> wanted = BuiltInRegistries.RECIPE_TYPE.getOptional(GuideCompat.id(type));
        if (wanted.isEmpty()) {
            parent.appendError(compiler, "There are no recipes of the type \"" + type + "\"", tag);
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            parent.append(LytParagraph.of(I18n.get("guide.actualgenerators.recipes.no_world")));
            return;
        }
        List<LotRecipe> recipes = level.getRecipeManager().getRecipes().stream().map(RecipeHolder::value)
                .filter(recipe -> recipe.getType() == wanted.get() && recipe instanceof LotRecipe).map(LotRecipe.class::cast)
                .map(recipe -> recipe instanceof ChemicalRecipe chemical && chemical.outcome() == ChemicalRecipe.Outcome.BREAK_UP
                        ? BreakUp.shown(chemical, level.getRecipeManager()) : recipe)
                .sorted(Comparator.comparing(RecipesTag::makes)).toList();
        if (recipes.isEmpty()) {
            parent.append(LytParagraph.of(I18n.get("guide.actualgenerators.recipes.none")));
            return;
        }
        LytVBox list = new LytVBox();
        list.setGap(2);
        list.setMarginBottom(GuideCompat.BELOW);
        recipes.forEach(recipe -> list.append(new Line(recipe)));
        parent.append(list);
    }

    /** What is made here is found by its name; only with a world open are there recipes to look through. */
    @Override
    public void index(IndexingContext indexer, MdxJsxElementFields tag, IndexingSink sink) {
    }

    private static String makes(LotRecipe recipe) {
        return isABlackHole(recipe) ? ChemicalRecipe.blackHole().getString() : recipe.results().isEmpty() ? recipe.fluidResults().isEmpty() ? "" : recipe.fluidResults().getFirst().getHoverName().getString()
                : recipe.results().getFirst().getHoverName().getString();
    }

    private static boolean isABlackHole(LotRecipe recipe) {
        return recipe instanceof ChemicalRecipe chemical && chemical.outcome() == ChemicalRecipe.Outcome.BLACK_HOLE;
    }

    /** What goes in at the left, what comes out from the same place in every line, and the time at the right. */
    private static final class Line extends LytBox {
        private final LytBlock in;
        private final LytBlock arrow = LytParagraph.of("→");
        private final LytBlock out;
        private final LytBlock needs;

        Line(LotRecipe recipe) {
            List<Ingredient> itemsIn = recipe.ingredients().stream().map(sized -> Ingredient.of(Arrays.stream(sized.getItems()))).toList();
            List<FluidStack> fluidsIn = recipe.fluidIngredients().stream().map(sized -> sized.getFluids())
                    .filter(fluids -> fluids.length > 0).map(fluids -> fluids[0]).toList();
            in = side(itemsIn, fluidsIn);
            out = isABlackHole(recipe) ? LytParagraph.of(ChemicalRecipe.blackHole().getString())
                    : side(recipe.results().stream().map(stack -> Ingredient.of(stack)).toList(), recipe.fluidResults());
            List<String> lines = new ArrayList<>();
            if (recipe instanceof BlastSmeltingRecipe smelting) {
                lines.add(I18n.get(Counted.key("guide.actualgenerators.ticks", smelting.ticks()), Numbers.grouped(smelting.ticks())));
                lines.add(I18n.get("jei.actualgenerators.heat", Numbers.grouped(smelting.heat())));
            } else if (recipe instanceof ChemicalRecipe chemical) {
                lines.add(I18n.get(Counted.key("guide.actualgenerators.ticks", chemical.ticks()), Numbers.grouped(chemical.ticks())));
                if (chemical.beam() > 0) {
                    // The far right of the slider has more digits than the column is wide, and no blank to go on after.
                    lines.add(chemical.beam() > ParticleColliderBlockEntity.topAt(ParticleColliderBlockEntity.MAX_STOP)
                            ? I18n.get("guide.actualgenerators.highest_speed") : BeamSpeed.tev(chemical.beam()).getString());
                }
                if (chemical.vein() != null) {
                    chemical.vein().dimensions().forEach(dimension -> lines.add(RecipePage.dimension(dimension).getString()));
                }
            }
            LytVBox texts = new LytVBox();
            lines.forEach(line -> {
                LytParagraph text = LytParagraph.of(line);
                text.modifyStyle(style -> style.color(SymbolicColor.GRAY));
                texts.append(text);
            });
            needs = texts;
            setPadding(3);
            setBorder(new BorderStyle(SymbolicColor.TABLE_BORDER, 1));
            setBackgroundColor(SymbolicColor.BLOCKQUOTE_BACKGROUND);
            append(in);
            append(arrow);
            append(out);
            append(needs);
        }

        private static LytBlock side(List<Ingredient> items, List<FluidStack> fluids) {
            LytVBox side = new LytVBox();
            side.setGap(1);
            if (!items.isEmpty()) {
                LytHBox slots = new LytHBox();
                slots.setWrap(true);
                items.forEach(item -> slots.append(new LytSlot(item)));
                side.append(slots);
            }
            fluids.forEach(fluid -> side.append(LytParagraph.of(I18n.get("guide.actualgenerators.fluid",
                    Numbers.grouped(fluid.getAmount()), fluid.getHoverName().getString()))));
            return side;
        }

        @Override
        protected LytRect computeBoxLayout(LayoutContext context, int x, int y, int width) {
            int last = 66;
            int half = (width - last - 16) / 2;
            LytRect left = in.layout(context, x, y, half);
            LytRect right = out.layout(context, x + half + 16, y, half);
            int height = Math.max(left.height(), right.height());
            arrow.layout(context, x + half + 3, y + Math.max(0, height - 8) / 2, 13);
            LytRect end = needs.layout(context, x + width - last + 2, y, last);
            return new LytRect(x, y, width, Math.max(height, end.height()));
        }
    }
}
