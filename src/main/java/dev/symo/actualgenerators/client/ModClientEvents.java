package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.compat.Doors;
import dev.symo.actualgenerators.compat.guideme.GuideCompat;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.hole.PebbleFlight;
import dev.symo.actualgenerators.item.FluxCouplerItem;
import dev.symo.actualgenerators.item.StackedBar;
import dev.symo.actualgenerators.item.PictureRows;
import dev.symo.actualgenerators.item.gear.ArcSuitItem;
import dev.symo.actualgenerators.item.gear.GearPower;
import dev.symo.actualgenerators.item.gear.SuitLook;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadLook;
import dev.symo.actualgenerators.menu.ArcPylonMenu;
import dev.symo.actualgenerators.menu.BlockShifterMenu;
import dev.symo.actualgenerators.menu.ChemicalPlantMenu;
import dev.symo.actualgenerators.menu.CorrosionCellMenu;
import dev.symo.actualgenerators.menu.ElectricBlastFurnaceMenu;
import dev.symo.actualgenerators.menu.EnchantmentCombustorMenu;
import dev.symo.actualgenerators.menu.HarvesterMenu;
import dev.symo.actualgenerators.menu.PumpMenu;
import dev.symo.actualgenerators.menu.SpawnerSiphonMenu;
import dev.symo.actualgenerators.menu.SurgeBankMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModCreativeTabs;
import dev.symo.actualgenerators.registry.ModEntities;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModMenus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.model.DynamicFluidContainerModel;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;

@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
public final class ModClientEvents {

    private ModClientEvents() {
    }

    /** The guide, where GuideME is there to show it. By now every mod is made, and nothing has read the game's resources yet. */
    @SubscribeEvent
    public static void registerTheGuide(RegisterClientReloadListenersEvent event) {
        Doors.ask("guideme", () -> GuideCompat.register());
    }

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(ModKeys.GEAR);
    }

    /** Whatever of ours stacks and has a bar has it over its number, not on it. */
    @SubscribeEvent
    public static void registerStackBars(RegisterItemDecorationsEvent event) {
        BuiltInRegistries.ITEM.stream().filter(StackedBar.class::isInstance).forEach(item -> event.register(item, new StackBar()));
    }

    @SubscribeEvent
    public static void registerLayers(RegisterGuiLayersEvent event) {
        InventoryMessage.register(event);
        BlackHoleView.register(event);
    }

    /** What draws a black hole with the light round it bent. */
    @SubscribeEvent
    public static void registerShaders(RegisterShadersEvent event) {
        HoleShader.register(event);
    }

    /** A black hole is drawn with the world and not as an entity: it bends what is behind it, and one in a cell is none. */
    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.BLACK_HOLE.get(), NoopRenderer::new);
        event.registerEntityRenderer(ModEntities.SHOT_PEBBLE.get(), PebbleRenderer::new);
    }

    @SubscribeEvent
    public static void registerTooltips(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(PictureRows.class, PictureRowsTooltip::new);
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.CORROSION_CELL.get(), MachineScreen<CorrosionCellMenu>::new);
        event.register(ModMenus.HYDROSTATIC_GENERATOR.get(), HydrostaticGeneratorScreen::new);
        event.register(ModMenus.GEOTHERMAL_TAP.get(), GeothermalTapScreen::new);
        event.register(ModMenus.CONTAINMENT_CELL.get(), ContainmentCellScreen::new);
        event.register(ModMenus.REDSTONE_HATCH.get(), RedstoneHatchScreen::new);
        event.register(ModMenus.HATCH.get(), HatchScreen::new);
        event.register(ModMenus.PHOTOVORE.get(), PhotovoreScreen::new);
        event.register(ModMenus.IMPACT_DYNAMO.get(), ImpactDynamoScreen::new);
        event.register(ModMenus.SPAWNER_SIPHON.get(), MachineScreen<SpawnerSiphonMenu>::new);
        event.register(ModMenus.ENCHANTMENT_COMBUSTOR.get(), MachineScreen<EnchantmentCombustorMenu>::new);
        event.register(ModMenus.CRUDE_BLAST_FURNACE.get(), CrudeBlastFurnaceScreen::new);
        event.register(ModMenus.ELECTRIC_BLAST_FURNACE.get(), BlastFurnaceScreen<ElectricBlastFurnaceMenu>::new);
        event.register(ModMenus.REFINERY.get(), MultiblockScreen<ChemicalPlantMenu>::new);
        event.register(ModMenus.CHEMICAL_REACTOR.get(), MultiblockScreen<ChemicalPlantMenu>::new);
        event.register(ModMenus.GROWTH_CHAMBER.get(), MultiblockScreen<ChemicalPlantMenu>::new);
        event.register(ModMenus.DRILLING_RIG.get(), DrillingRigScreen::new);
        event.register(ModMenus.PARTICLE_COLLIDER.get(), ParticleColliderScreen::new);
        event.register(ModMenus.TESLA_ARRAY.get(), TeslaArrayScreen::new);
        event.register(ModMenus.RESONANCE_CRUSHER.get(), ResonanceCrusherScreen::new);
        event.register(ModMenus.BLOCK_SHIFTER.get(), AreaMachineScreen<BlockShifterMenu>::new);
        event.register(ModMenus.HARVESTER.get(), AreaMachineScreen<HarvesterMenu>::new);
        event.register(ModMenus.PUMP.get(), AreaMachineScreen<PumpMenu>::new);
        event.register(ModMenus.ARC_PYLON.get(), AreaMachineScreen<ArcPylonMenu>::new);
        event.register(ModMenus.SURGE_BANK.get(), MachineScreen<SurgeBankMenu>::new);
        event.register(ModMenus.STRATUM_TANK.get(), StratumTankScreen::new);
        event.register(ModMenus.FLUX_VAULT.get(), FluxVaultScreen::new);
        event.register(ModMenus.DEPOT.get(), DepotScreen::new);
        event.register(ModMenus.COMPRESSION_ADD_ON.get(), CompressionAddOnScreen::new);
        event.register(ModMenus.VOID_ADD_ON.get(), VoidAddOnScreen::new);
        event.register(ModMenus.CRAFTING_ADD_ON.get(), CraftingAddOnScreen::new);
        event.register(ModMenus.CRYSTAL_CHARGER.get(), CrystalChargerScreen::new);
        event.register(ModMenus.FLUX_COUPLER.get(), FluxCouplerScreen::new);
        event.register(ModMenus.GEAR.get(), GearScreen::new);
        event.register(ModMenus.LOGIC_PAD.get(), LogicPadScreen::new);
        event.register(ModMenus.ENERGY_INJECTOR.get(), EnergyInjectorScreen::new);
        event.register(ModMenus.FILTER.get(), FilterScreen::new);
        event.register(ModMenus.NETWORK_PICKER.get(), NetworkPickerScreen::new);
        event.register(ModMenus.NETWORK_OVERVIEW.get(), NetworkOverviewScreen::new);
        event.register(ModMenus.PAD_AREA.get(), PadAreaScreen::new);
        event.register(ModMenus.MACHINE_CARD.get(), MachineCardScreen::new);
        event.register(ModMenus.STATISTICS.get(), StatisticsScreen::new);
    }

    /** An Ore Map shows its ore in every slot: one component read and one small item more for each map drawn. */
    @SubscribeEvent
    public static void registerDecorations(RegisterItemDecorationsEvent event) {
        event.register(ModItems.ORE_MAP.get(), new OreMapDecorator());
    }

    /**
     * The maps in the mod's tab ({@link ModCreativeTabs#addOreMaps}). Only a client has a tab to fill, and the recipes are there
     * before anybody opens it.
     */
    @SubscribeEvent
    public static void fillTab(BuildCreativeModeTabContentsEvent event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (event.getTab() == ModCreativeTabs.MAIN.get() && level != null) {
            ModCreativeTabs.addOreMaps(event, level.getRecipeManager());
        }
    }

    /** The Arc Suit's lights, on every player and mob that draws its armour. */
    @SubscribeEvent
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        ArcSuitGlow.addToEveryWearer(event);
    }

    /** Corium's look: its own still and flowing sprites, untinted. The chemicals: water's, tinted. The Arc Suit: models of its own. */
    @SubscribeEvent
    public static void registerClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel<?> getHumanoidArmorModel(LivingEntity wearer, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
                return stack.getItem() instanceof ArcSuitItem piece ? ArcSuitModel.worn(SuitLook.of(stack), piece.getType()) : original;
            }
        }, ModItems.arcSuit().toArray(new DeferredItem<?>[0]));
        event.registerFluidType(new IClientFluidTypeExtensions() {
            private static final ResourceLocation STILL =
                    ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "block/corium_still");
            private static final ResourceLocation FLOW =
                    ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "block/corium_flow");

            @Override
            public ResourceLocation getStillTexture() {
                return STILL;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return FLOW;
            }
        }, ModFluids.CORIUM_TYPE.get());
        for (ModFluids.Chemical chemical : ModFluids.CHEMICALS) {
            event.registerFluidType(new IClientFluidTypeExtensions() {
                @Override
                public ResourceLocation getStillTexture() {
                    return WATER_STILL;
                }

                @Override
                public ResourceLocation getFlowingTexture() {
                    return WATER_FLOW;
                }

                @Override
                public ResourceLocation getOverlayTexture() {
                    return WATER_OVERLAY;
                }

                @Override
                public int getTintColor() {
                    return chemical.colour();
                }
            }, chemical.type().get());
        }
    }

    /**
     * The four chemicals are the game's water in their own colour (the rule for a piece the game
     * already has), so they are drawn see-through as water is.
     */
    private static final ResourceLocation WATER_STILL = ResourceLocation.withDefaultNamespace("block/water_still");
    private static final ResourceLocation WATER_FLOW = ResourceLocation.withDefaultNamespace("block/water_flow");
    private static final ResourceLocation WATER_OVERLAY = ResourceLocation.withDefaultNamespace("block/water_overlay");

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            for (ModFluids.Chemical chemical : ModFluids.CHEMICALS) {
                ItemBlockRenderTypes.setRenderLayer(chemical.source().get(), RenderType.translucent());
                ItemBlockRenderTypes.setRenderLayer(chemical.flowing().get(), RenderType.translucent());
            }
            // The coupler's model asks which crystal the coupler holds: one component read and at
            // most three stacks looked at for every coupler a frame draws.
            ItemProperties.register(ModItems.FLUX_COUPLER.get(), FluxCouplerItem.SHOWN_CRYSTAL,
                    (stack, level, entity, seed) -> FluxCouplerItem.shownValue(stack));
            for (var tool : ModItems.gear()) {
                if (!(tool.get() instanceof ArcSuitItem)) {
                    ItemProperties.register(tool.get(), GearPower.SHOWN_CRYSTAL, (stack, level, entity, seed) -> GearPower.shownValue(stack));
                }
            }
            // By the names a bow has, and with the time its own config gives it.
            ItemProperties.register(ModItems.SLINGSHOT.get(), ResourceLocation.withDefaultNamespace("pulling"),
                    (stack, level, entity, seed) -> entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1 : 0);
            ItemProperties.register(ModItems.SLINGSHOT.get(), ResourceLocation.withDefaultNamespace("pull"),
                    (stack, level, entity, seed) -> entity != null && entity.getUseItem() == stack ? PebbleFlight.drawn(entity.getTicksUsingItem()) : 0);
            // A piece without a crystal of its own shows the one in the chestplate of whoever looks at it: the same one
            // component read a piece a frame. The item in a frame or a recipe is looked at by nobody.
            for (var piece : ModItems.arcSuit()) {
                ItemProperties.register(piece.get(), SuitLook.SHOWN, (stack, level, entity, seed) -> SuitLook.of(stack).ordinal());
                ItemProperties.register(piece.get(), GearPower.SHOWN_CRYSTAL, (stack, level, entity, seed) -> ArcSuitItem.shownCrystal(stack, entity));
            }
        });
    }

    /**
     * A placed pad's ring and corners are tinted by what the pad does ({@link PadLook}). Asked
     * once a part when the pad's chunk section is meshed, never per frame; it reads the pad's own
     * block and no other.
     */
    @SubscribeEvent
    public static void onBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tintIndex) -> level != null && pos != null
                        && level.getBlockEntity(pos) instanceof LogicPadBlockEntity pads ? pads.tint(tintIndex) : -1,
                ModBlocks.LOGIC_PAD.get());
    }

    /** A chemical's bucket shows its fluid in the fluid's colour. */
    @SubscribeEvent
    public static void onItemColors(RegisterColorHandlersEvent.Item event) {
        event.register(new DynamicFluidContainerModel.Colors(),
                ModFluids.CHEMICALS.stream().map(chemical -> chemical.source().get().getBucket()).toArray(ItemLike[]::new));
    }

    @SubscribeEvent
    public static void onRegisterGeometryLoaders(ModelEvent.RegisterGeometryLoaders event) {
        event.register(ConnectedCasingModel.ID, ConnectedCasingModel.LOADER);
    }

    /** The Arc Caster's model says where its barrel is, for the arc that leaves it; a machine's shines while it works. */
    @SubscribeEvent
    public static void onModelsMade(ModelEvent.ModifyBakingResult event) {
        CasterMuzzles.wrap(event);
        LitModel.wrap(event);
    }

    /**
     * The models were baked again (F3+T, a resource pack switched): the hologram's ghosts were
     * baked from the old ones and their sprites, so they go and the next frame bakes them anew.
     * Fired on the render thread, where the ghosts' buffers live.
     */
    @SubscribeEvent
    public static void onModelsBaked(ModelEvent.BakingCompleted event) {
        MultiblockPreviewRenderer.forgetAll();
        BoxPicture.forgetAll();
    }
}
