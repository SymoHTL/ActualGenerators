package dev.symo.actualgenerators.datagen;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FluxCouplerItem;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.item.gear.GearPower;
import dev.symo.actualgenerators.item.gear.SuitLook;
import dev.symo.actualgenerators.item.gear.SuitShape;
import dev.symo.actualgenerators.registry.ModCreativeTabs;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModOres;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.neoforge.client.model.generators.ItemModelBuilder;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.client.model.generators.loaders.DynamicFluidContainerModelBuilder;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.registries.DeferredItem;

public class ModItemModelProvider extends ItemModelProvider {

    public ModItemModelProvider(PackOutput output, ExistingFileHelper existingFileHelper) {
        super(output, ActualGenerators.MODID, existingFileHelper);
    }

    /** One side of a Containment Cell's base in small, as it stands in the world: a projector at each end and the three hatches between them. */
    private void sideOfACell() {
        String[] row = {"containment_projector", "item_input_hatch", "redstone_hatch", "energy_input_hatch", "containment_projector"};
        float side = 16F / row.length;
        float low = 8 - side / 2;
        ItemModelBuilder base = withExistingParent("containment_base", mcLoc("block/block")).texture("particle", modLoc("block/beam_magnet"));
        for (int at = 0; at < row.length; at++) {
            String picture = "part" + at;
            base.texture(picture, modLoc("block/" + row[at]));
            base.element().from(at * side, low, low).to((at + 1) * side, low + side, low + side)
                    .allFaces((face, builder) -> builder.uvs(0, 0, 16, 16).texture("#" + picture)).end();
        }
        // Six times as long as high, so it is shown larger than a block is.
        base.transforms().transform(ItemDisplayContext.GUI).rotation(30, 225, 0).scale(1.05F).end().end();
    }

    @Override
    protected void registerModels() {
        // Held as the game holds its tools, their handle in the picture's lower left. The Thermal Probe is a device that stands
        // upright in its picture, held like a clock. Gate: check() of art/mockups/generate_holo_icons.py.
        handheldItem(ModItems.WRENCH.get());
        handheldItem(ModItems.LINKING_TOOL.get());
        handheldItem(ModItems.HAMMER.get());
        basicItem(ModItems.THERMAL_PROBE.get());
        basicItem(ModItems.ORE_MAP.get());
        basicItem(ModItems.ENERGY_UPGRADE.get());
        basicItem(ModItems.SPEED_UPGRADE.get());
        // The creative tab's icon is an Overclock Upgrade with this look. In a folder of its own, as the coupler's models below.
        basicItem(ModItems.OVERCLOCK_UPGRADE.get()).override().predicate(mcLoc("custom_model_data"), ModCreativeTabs.ICON_LOOK)
                .model(withExistingParent("item/icon/creative_tab", mcLoc("item/generated")).texture("layer0", modLoc("item/icon/creative_tab"))).end();
        basicItem(ModItems.STACK_UPGRADE.get());
        basicItem(ModItems.IRON_TIER_UPGRADE.get());
        basicItem(ModItems.GOLD_TIER_UPGRADE.get());
        basicItem(ModItems.DIAMOND_TIER_UPGRADE.get());
        basicItem(ModItems.NETHERITE_TIER_UPGRADE.get());
        basicItem(ModItems.ULTIMATE_TIER_UPGRADE.get());
        basicItem(ModItems.COAL_DUST.get());
        basicItem(ModItems.CALCITE_DUST.get());
        basicItem(ModItems.CALCITE_BLEND.get());
        basicItem(ModItems.STEEL_INGOT.get());
        basicItem(ModItems.SILICON.get());
        basicItem(ModItems.POLYMER.get());
        basicItem(ModItems.LITHIUM_CARBONATE.get());
        basicItem(ModItems.CIRCUIT_BOARD.get());
        basicItem(ModItems.CONSTANTAN_INGOT.get());
        basicItem(ModItems.SCINTILLATOR_CRYSTAL.get());
        basicItem(ModItems.DARMSTADTIUM_INGOT.get());
        basicItem(ModItems.DARMSTADTIUM_NUGGET.get());
        basicItem(ModItems.LONSDALEITE.get());
        basicItem(ModItems.LONSDALEITE_NUGGET.get());
        basicItem(ModItems.QUARK_GLUE.get());
        basicItem(ModItems.CONTAINMENT_CELL.get());
        withExistingParent("containment_projector", modLoc("block/containment_projector"));
        sideOfACell();
        basicItem(ModItems.EXOTIC_MATTER.get());
        basicItem(ModItems.COMPOUND_PEBBLE.get());
        // Drawn in three pictures, as a bow is.
        ItemModelBuilder slingshot = withExistingParent("slingshot", mcLoc("item/handheld")).texture("layer0", modLoc("item/slingshot"));
        float[] drawn = {0, 0.65F, 0.9F};
        for (int stage = 0; stage < drawn.length; stage++) {
            String path = "item/slingshot/pulling_" + stage;
            slingshot.override().predicate(mcLoc("pulling"), 1).predicate(mcLoc("pull"), drawn[stage])
                    .model(withExistingParent(path, mcLoc("item/handheld")).texture("layer0", modLoc(path))).end();
        }
        basicItem(ModItems.MAGNET.get());
        basicItem(ModItems.IRON_DUST.get());
        basicItem(ModItems.COPPER_DUST.get());
        basicItem(ModItems.GOLD_DUST.get());
        basicItem(ModItems.FILTER.get());
        basicItem(ModItems.CONFIG_CARD.get());
        ModItems.fluxCrystals().forEach(crystal -> basicItem(crystal.get()));
        // The coupler shows the crystal it holds in its clip: a model a crystal, that crystal's
        // own picture under the clip, picked by FluxCouplerItem.SHOWN_CRYSTAL. The game takes the
        // LAST override whose value the property reaches, so they stand lowest first.
        ItemModelBuilder coupler = basicItem(ModItems.FLUX_COUPLER.get());
        var crystals = ModItems.fluxCrystals();
        for (int place = 0; place < crystals.size(); place++) {
            String crystal = crystals.get(place).getId().getPath();
            // In a folder of their own: a model beside the items' is taken for an item by the
            // guide's checks (checkTheGuideNamesEveryItem, checkTheGuidePagesParse). One picture
            // a crystal, the clip with a shard in that crystal's colors (generate_holo_icons.py,
            // coupler), and not the crystal's own item texture under the clip.
            ItemModelBuilder holding = withExistingParent("item/flux_coupler/holding_" + crystal, mcLoc("item/generated"))
                    .texture("layer0", modLoc("item/flux_coupler/holding_" + crystal));
            coupler.override().predicate(FluxCouplerItem.SHOWN_CRYSTAL, place + 1).model(holding).end();
        }
        // Drill, cutter and caster wear the crystal's colour the same way, the suit its look as well.
        holdsACrystal(ModItems.TUNING_DRILL, "item/handheld");
        holdsACrystal(ModItems.ARC_CUTTER, "item/handheld");
        holdsACrystal(ModItems.ARC_CASTER, "item/handheld");
        ModItems.arcSuit().forEach(this::hasLooks);
        for (GearModule module : GearModule.values()) {
            basicItem(ModItems.gearModule(module).get());
        }
        basicItem(ModItems.LINK_RANGE_UPGRADE.get());
        basicItem(ModItems.UNBOUND_LINK_CARD.get());
        for (ModOres.Metal metal : ModOres.METALS) {
            basicItem(metal.raw().get());
            basicItem(metal.dust().get());
            basicItem(metal.ingot().get());
        }
        basicItem(ModOres.SALT.get());
        // The bucket draws its fluid through NeoForge's model: the vanilla bucket shape, the corium's sprite inside.
        withExistingParent("corium_bucket", ResourceLocation.fromNamespaceAndPath("neoforge", "item/bucket"))
                .customLoader(DynamicFluidContainerModelBuilder::begin)
                .fluid(ModFluids.CORIUM.get())
                .end();
        // The chemicals are water in their own colour: the tint is the fluid's, through the bucket's colour handler.
        for (ModFluids.Chemical chemical : ModFluids.CHEMICALS) {
            withExistingParent(chemical.name() + "_bucket", ResourceLocation.fromNamespaceAndPath("neoforge", "item/bucket"))
                    .customLoader(DynamicFluidContainerModelBuilder::begin)
                    .fluid(chemical.source().get())
                    .applyTint(true)
                    .end();
        }
    }

    /** A model a look and crystal, {@code item/<piece>/<look>_<crystal>}: the look first, for the last one that fits is taken. */
    private void hasLooks(DeferredItem<?> piece) {
        String folder = "item/" + piece.getId().getPath() + "/";
        ItemModelBuilder item = withExistingParent(piece.getId().getPath(), mcLoc("item/generated"))
                .texture("layer0", modLoc(folder + SuitLook.BULWARK.id() + "_" + SuitShape.colour(-1)));
        for (SuitLook look : SuitLook.values()) {
            for (int grade = -1; grade < ModItems.fluxCrystals().size(); grade++) {
                String path = folder + look.id() + "_" + SuitShape.colour(grade);
                item.override().predicate(SuitLook.SHOWN, look.ordinal()).predicate(GearPower.SHOWN_CRYSTAL, grade + 1)
                        .model(withExistingParent(path, mcLoc("item/generated")).texture("layer0", modLoc(path))).end();
            }
        }
    }

    /** A model a crystal, {@code item/<gear>/<crystal>}, and the item's own without one. */
    private void holdsACrystal(DeferredItem<?> gear, String parent) {
        String name = gear.getId().getPath();
        ItemModelBuilder empty = withExistingParent(name, mcLoc(parent)).texture("layer0", modLoc("item/" + name));
        var crystals = ModItems.fluxCrystals();
        for (int place = 0; place < crystals.size(); place++) {
            String path = "item/" + name + "/" + crystals.get(place).getId().getPath();
            ItemModelBuilder holding = withExistingParent(path, mcLoc(parent)).texture("layer0", modLoc(path));
            empty.override().predicate(GearPower.SHOWN_CRYSTAL, place + 1).model(holding).end();
        }
    }
}
