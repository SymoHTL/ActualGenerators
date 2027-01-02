package dev.symo.actualgenerators.compat.jei;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.Fits;
import dev.symo.actualgenerators.menu.MachineLayout;
import dev.symo.actualgenerators.recipe.BreakUp;
import dev.symo.actualgenerators.recipe.Calculator;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.recipe.OreMapRecipe;
import dev.symo.actualgenerators.recipe.RecipePage;
import dev.symo.actualgenerators.recipe.Worth;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModRecipes;
import dev.symo.actualgenerators.storage.FluxRackBlockEntity;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IClickableIngredientFactory;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.recipe.IFocusFactory;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.runtime.IClickableIngredient;
import mezz.jei.api.runtime.IRecipesGui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Teaches JEI about the recipes only this mod's machines can run.
 *
 * <p>Loaded by JEI itself, so nothing here runs when JEI is absent — which is why the mod has no
 * hard dependency on it.
 */
@JeiPlugin
public class ActualGeneratorsJeiPlugin implements IModPlugin {
    private static final ResourceLocation UID =
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "jei");

    /** Every multiblock's calculator, shared by its page and the strips; read with the recipes. */
    private final Calculators calculators = new Calculators();

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper helper = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new CrushingCategory(helper, calculators), new BlastSmeltingCategory(helper, calculators));
        for (ChemicalRecipe.Kind kind : ChemicalRecipe.Kind.values()) {
            registration.addRecipeCategories(new ChemicalCategory(helper, kind, calculators));
        }
        registration.addRecipeCategories(
                new WorthCategory(helper, WorthCategory.FUEL, Component.translatable("jei.actualgenerators.fuel"), Items.COAL),
                named(helper, WorthCategory.PHOTOVORE, ModBlocks.PHOTOVORE.get()),
                named(helper, WorthCategory.COMBUSTOR, ModBlocks.ENCHANTMENT_COMBUSTOR.get()),
                named(helper, WorthCategory.BRINE, ModBlocks.GEOTHERMAL_TAP.get()),
                new CalculatorCategory(helper));
    }

    /** Every ore's map is an item of its own in the list, told apart by the ore on it. */
    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        registration.registerSubtypeInterpreter(ModItems.ORE_MAP.get(), new ISubtypeInterpreter<ItemStack>() {
            @Override
            public @Nullable Object getSubtypeData(ItemStack map, UidContext context) {
                return map.get(ModDataComponents.ORE.get());
            }

            @Override
            public String getLegacyStringSubtypeInfo(ItemStack map, UidContext context) {
                return String.valueOf(map.get(ModDataComponents.ORE.get()));
            }
        });
    }

    /** A machine's page called what the machine is. */
    private static WorthCategory named(IGuiHelper helper, RecipeType<Worth> type, Block machine) {
        return new WorthCategory(helper, type, machine.getName(), machine);
    }

    /**
     * Dragging an ingredient out of JEI onto a filter slot is how a filter gets filled, and the
     * bay off a window's right edge is ours, not JEI's.
     *
     * <p>JEI lays its item list from {@code guiLeft + xSize} rightwards, which is exactly where a
     * tab in the bay stands ({@link MachineLayout#BAY_WIDTH}: the controller's Build tab, the
     * pad's export and import tabs). Undeclared, JEI draws over it and swallows the click — a
     * button that does nothing and says nothing. Every window of ours reserves the strip.
     */
    @Override
    public void registerGuiHandlers(mezz.jei.api.registration.IGuiHandlerRegistration registration) {
        registration.addGhostIngredientHandler(dev.symo.actualgenerators.client.FilterScreen.class,
                new FilterGhostHandler());
        registration.addGhostIngredientHandler(dev.symo.actualgenerators.client.LogicPadScreen.class,
                new PadFilterGhostHandler());
        bay(registration, dev.symo.actualgenerators.client.MachineScreen.class);
        bay(registration, dev.symo.actualgenerators.client.LogicPadScreen.class);
        bay(registration, dev.symo.actualgenerators.client.FilterScreen.class);
        bay(registration, dev.symo.actualgenerators.client.GearScreen.class);
        bay(registration, dev.symo.actualgenerators.client.AddOnScreen.class);
    }

    private static <T extends AbstractContainerScreen<?>> void bay(
            mezz.jei.api.registration.IGuiHandlerRegistration registration, Class<T> screen) {
        registration.addGuiContainerHandler(screen, new IGuiContainerHandler<T>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(T gui) {
                List<Rect2i> areas = new java.util.ArrayList<>();
                areas.add(new Rect2i(gui.getGuiLeft() + gui.getXSize(), gui.getGuiTop(),
                        MachineLayout.BAY_WIDTH, gui.getYSize()));
                if (gui instanceof dev.symo.actualgenerators.client.MachineScreen<?> machine && machine.isSidePanelOpen()) {
                    // The side panel and its one-pixel border, while it is out.
                    MachineLayout.Box panel = machine.getMenu().sidePanel();
                    areas.add(new Rect2i(gui.getGuiLeft() + panel.x() - 1, gui.getGuiTop() + panel.y() - 1,
                            panel.width() + 2, panel.height() + 2));
                }
                if (gui instanceof dev.symo.actualgenerators.client.MachineScreen<?> machine && machine.isUpgradePanelOpen()) {
                    // And the upgrade panel off the left edge, the same.
                    MachineLayout.Box panel = machine.getMenu().upgradePanel();
                    areas.add(new Rect2i(gui.getGuiLeft() + panel.x() - 1, gui.getGuiTop() + panel.y() - 1,
                            panel.width() + 2, panel.height() + 2));
                }
                if (gui instanceof dev.symo.actualgenerators.client.GearScreen gear && gear.getMenu().panel() != null) {
                    // A tool's modules stand in the same place.
                    MachineLayout.Box panel = gear.getMenu().panel().grow(1);
                    areas.add(new Rect2i(gui.getGuiLeft() + panel.x(), gui.getGuiTop() + panel.y(), panel.width(), panel.height()));
                }
                return areas;
            }

            /** What a store's cells show is an item like one in a slot: its recipe is a key press away. */
            @Override
            public Optional<? extends IClickableIngredient<?>> getClickableIngredientUnderMouse(
                    IClickableIngredientFactory builder, T gui, double mouseX, double mouseY) {
                if (!(gui instanceof dev.symo.actualgenerators.client.ShowsItems window) || window.isCovered()) {
                    return Optional.empty();
                }
                ItemStack shown = window.itemAt(mouseX, mouseY);
                return shown == null ? Optional.empty() : builder.createBuilder(shown).buildWithArea(window.areaAt(mouseX, mouseY));
            }

            /** The arrow of a machine with pages opens them, as in the game's own furnace; under the resize popover it lies below Rebuild. */
            @Override
            public Collection<IGuiClickableArea> getGuiClickableAreas(T gui, double mouseX, double mouseY) {
                return gui instanceof dev.symo.actualgenerators.client.MachineScreen<?> machine && !machine.isCovered()
                        && machine.getMenu().hasProgressArrow() && machine.getMenu().arrowOpensRecipes()
                        ? List.of(new ArrowClick(machine.getMenu().machine().getBlockState().getBlock(), machine.getMenu().progressBox())) : List.of();
            }
        });
    }

    /**
     * A click on a machine's arrow: every page the machine stands on, its calculator with them. The
     * window's own tooltip says so, so the viewer draws none over it.
     */
    private record ArrowClick(Block machine, MachineLayout.Box arrow) implements IGuiClickableArea {
        @Override
        public Rect2i getArea() {
            return new Rect2i(arrow.x(), arrow.y(), arrow.width(), arrow.height());
        }

        @Override
        public boolean isTooltipEnabled() {
            return false;
        }

        @Override
        public void onClick(IFocusFactory focuses, IRecipesGui recipes) {
            ItemStack stack = new ItemStack(machine);
            recipes.show(List.of(focuses.createFocus(RecipeIngredientRole.CATALYST, VanillaTypes.ITEM_STACK, stack),
                    focuses.createFocus(RecipeIngredientRole.INPUT, VanillaTypes.ITEM_STACK, stack)));
        }
    }

    /** The "+" on a crafting page marks the ingredients in a Depot's grid. */
    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(new GridTransfer(registration.getTransferHelper()), RecipeTypes.CRAFTING);
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        calculators.read(level.getRecipeManager(), level.registryAccess());
        // A controller whose recipe a pack took out has no calculator, and what only it runs no page.
        if (calculators.of(ModBlocks.RESONANCE_CRUSHER.get()) != null) {
            registration.addRecipes(CrushingCategory.TYPE,
                    level.getRecipeManager().getAllRecipesFor(ModRecipes.CRUSHING.get()));
        }
        Calculator crude = calculators.of(ModBlocks.CRUDE_BLAST_FURNACE.get());
        Calculator electric = calculators.of(ModBlocks.ELECTRIC_BLAST_FURNACE.get());
        registration.addRecipes(BlastSmeltingCategory.TYPE,
                level.getRecipeManager().getAllRecipesFor(ModRecipes.BLAST_SMELTING.get()).stream()
                        .filter(holder -> RecipePage.hasAPage(holder.value(), crude, electric)).toList());
        for (ChemicalRecipe.Kind kind : ChemicalRecipe.Kind.values()) {
            if (calculators.of(ModBlocks.plant(kind)) != null) {
                registration.addRecipes(ChemicalCategory.type(kind), level.getRecipeManager().getAllRecipesFor(kind.type()).stream()
                        .map(holder -> BreakUp.shown(holder, level.getRecipeManager())).toList());
            }
        }
        if (crude != null) {
            registration.addRecipes(WorthCategory.FUEL, Worth.blastFuel());
        }
        if (calculators.of(ModBlocks.GEOTHERMAL_TAP.get()) != null) {
            registration.addRecipes(WorthCategory.BRINE, Worth.brine());
        }
        registration.addRecipes(WorthCategory.PHOTOVORE, Worth.photovore());
        registration.addRecipes(WorthCategory.COMBUSTOR, Worth.combustor(level.registryAccess()));
        registration.addRecipes(CalculatorCategory.TYPE, calculators.all());
        registration.addRecipes(RecipeTypes.CRAFTING, racksWithCrystals());
        registration.addRecipes(RecipeTypes.CRAFTING, OreMapRecipe.crafts(level.getRecipeManager()));

        // The items whose point is not obvious from a recipe.
        for (var crystal : ModItems.fluxCrystals()) {
            registration.addItemStackInfo(crystal.get().getDefaultInstance(),
                    Component.translatable("jei.actualgenerators.flux_crystal"));
        }
        registration.addItemStackInfo(ModItems.LINKING_TOOL.get().getDefaultInstance(),
                Component.translatable("jei.actualgenerators.linking_tool"));
        registration.addItemStackInfo(ModItems.FILTER.get().getDefaultInstance(),
                Component.translatable("jei.actualgenerators.filter"));
        // What it takes, and no more: how it is done is there to be found out.
        registration.addItemStackInfo(ModItems.EXOTIC_MATTER.get().getDefaultInstance(),
                Component.translatable("jei.actualgenerators.exotic_matter"));
        Fits.pages().forEach((item, page) -> registration.addItemStackInfo(item.getDefaultInstance(), page.toArray(Component[]::new)));
    }

    /** The one recipe no file spells out: a Flux Rack and four crystals of a kind, for each kind (RackCrystalsRecipe). */
    private static List<RecipeHolder<CraftingRecipe>> racksWithCrystals() {
        List<RecipeHolder<CraftingRecipe>> pages = new java.util.ArrayList<>();
        for (var crystal : ModItems.fluxCrystals()) {
            ItemStack full = ModItems.FLUX_RACK.get().getDefaultInstance();
            FluxRackBlockEntity.setCrystals(full, NonNullList.withSize(FluxRackBlockEntity.CELLS, crystal.get().getDefaultInstance()));
            NonNullList<Ingredient> in = NonNullList.create();
            in.add(Ingredient.of(ModItems.FLUX_RACK.get()));
            for (int cell = 0; cell < FluxRackBlockEntity.CELLS; cell++) {
                in.add(Ingredient.of(crystal.get()));
            }
            pages.add(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID,
                    "jei/" + crystal.getId().getPath() + "_rack"),
                    new ShapelessRecipe("", CraftingBookCategory.MISC, full, in)));
        }
        return pages;
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        // The viewer asks for the catalysts before it asks for the recipes.
        calculators.read(level.getRecipeManager(), level.registryAccess());
        controllerRuns(registration, ModBlocks.RESONANCE_CRUSHER.get(), CrushingCategory.TYPE);
        controllerRuns(registration, ModBlocks.CRUDE_BLAST_FURNACE.get(), BlastSmeltingCategory.TYPE);
        controllerRuns(registration, ModBlocks.CRUDE_BLAST_FURNACE.get(), WorthCategory.FUEL);
        // The page's heat line says which furnace a recipe needs: 1 the crude one, 2 and 3 this one's coils.
        controllerRuns(registration, ModBlocks.ELECTRIC_BLAST_FURNACE.get(), BlastSmeltingCategory.TYPE);
        // Set to Smelting, both of them do what a plain furnace does.
        controllerRuns(registration, ModBlocks.CRUDE_BLAST_FURNACE.get(), RecipeTypes.SMELTING);
        controllerRuns(registration, ModBlocks.ELECTRIC_BLAST_FURNACE.get(), RecipeTypes.SMELTING);
        for (ChemicalRecipe.Kind kind : ChemicalRecipe.Kind.values()) {
            controllerRuns(registration, ModBlocks.plant(kind), ChemicalCategory.type(kind));
        }
        registration.addRecipeCatalyst(ModBlocks.PHOTOVORE.get(), WorthCategory.PHOTOVORE);
        registration.addRecipeCatalyst(ModBlocks.ENCHANTMENT_COMBUSTOR.get(), WorthCategory.COMBUSTOR);
        controllerRuns(registration, ModBlocks.GEOTHERMAL_TAP.get(), WorthCategory.BRINE);
    }

    /** A controller stands beside what it runs, unless a pack took its recipe out: nobody can have that one. */
    private void controllerRuns(IRecipeCatalystRegistration registration, Block controller, RecipeType<?> page) {
        if (calculators.of(controller) != null) {
            registration.addRecipeCatalyst(controller, page);
        }
    }
}
