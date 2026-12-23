package dev.symo.actualgenerators.registry;

import dev.symo.actualgenerators.ActualGenerators;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.pathfinder.PathType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.List;
import java.util.function.Supplier;

/**
 * The mod's fluids.
 *
 * <p><b>Corium</b> is the heat the Annihilation Furnace runs on. The Chemical Reactor makes it
 * out of Thermal Sludge (Symo's call 5 a, {@code design/refinery-and-reactor.md}), and it is
 * placed on the floor of a furnace where it stays. It behaves like lava that never makes more of
 * itself: no source conversion, so a pool cannot be farmed, and it crawls rather than runs.
 *
 * <p>The <b>chemicals</b> of the Refinery and the Reactor: Ethanol, Ethylene, Thermal Brine (what
 * the Geothermal Fissure Tap fills) and Thermal Sludge. Buckets and blocks like Corium's (call 7
 * c); none of them makes new sources either. In a tank and in the world they wear the game's
 * water in a colour of their own ({@link Chemical#colour()}).
 */
public final class ModFluids {
    public static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, ActualGenerators.MODID);
    public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, ActualGenerators.MODID);

    public static final DeferredHolder<FluidType, FluidType> CORIUM_TYPE = FLUID_TYPES.register("corium",
            () -> new FluidType(FluidType.Properties.create()
                    .descriptionId("fluid_type." + ActualGenerators.MODID + ".corium")
                    .temperature(1600)
                    .viscosity(6000)
                    .density(3500)
                    .lightLevel(12)
                    .canSwim(false)
                    .canDrown(false)
                    .canConvertToSource(false)
                    .pathType(PathType.LAVA)
                    .adjacentPathType(null)));

    public static final DeferredHolder<Fluid, FlowingFluid> CORIUM =
            FLUIDS.register("corium", () -> new BaseFlowingFluid.Source(properties()));
    public static final DeferredHolder<Fluid, FlowingFluid> CORIUM_FLOWING =
            FLUIDS.register("corium_flowing", () -> new BaseFlowingFluid.Flowing(properties()));

    /** One of the chemicals: its type, its source and flowing fluid, and the colour it wears. */
    public record Chemical(String name,
                           int colour,
                           DeferredHolder<FluidType, FluidType> type,
                           DeferredHolder<Fluid, FlowingFluid> source,
                           DeferredHolder<Fluid, FlowingFluid> flowing) {
    }

    /** Pale straw. */
    public static final Chemical ETHANOL = chemical("ethanol", 0xC0E8D890, 300, 790, 1200,
            () -> ModItems.ETHANOL_BUCKET.get(), () -> ModBlocks.ETHANOL.get());
    /** Near-clear blue. */
    public static final Chemical ETHYLENE = chemical("ethylene", 0x80C8E4F0, 170, 570, 400,
            () -> ModItems.ETHYLENE_BUCKET.get(), () -> ModBlocks.ETHYLENE.get());
    /** Rust-brown. */
    public static final Chemical THERMAL_BRINE = chemical("thermal_brine", 0xE0904E2C, 370, 1250, 1400,
            () -> ModItems.THERMAL_BRINE_BUCKET.get(), () -> ModBlocks.THERMAL_BRINE.get());
    /** Black-brown, and slow. */
    public static final Chemical THERMAL_SLUDGE = chemical("thermal_sludge", 0xF02E2218, 340, 1800, 5000,
            () -> ModItems.THERMAL_SLUDGE_BUCKET.get(), () -> ModBlocks.THERMAL_SLUDGE.get());

    /** Grey-brown clay in water: what the Drilling Rig's bit is washed with. */
    public static final Chemical DRILLING_MUD = chemical("drilling_mud", 0xF08A7F70, 300, 1500, 3000,
            () -> ModItems.DRILLING_MUD_BUCKET.get(), () -> ModBlocks.DRILLING_MUD.get());

    /** The green of the orbs: what an Arc Pylon makes of the experience of the mobs it kills. */
    public static final Chemical LIQUID_EXPERIENCE = chemical("liquid_experience", 0xF08CE03C, 300, 1000, 1500,
            () -> ModItems.LIQUID_EXPERIENCE_BUCKET.get(), () -> ModBlocks.LIQUID_EXPERIENCE.get());

    /** Every one of them, in the order the creative tab and the guide list them. */
    public static final List<Chemical> CHEMICALS = List.of(ETHANOL, ETHYLENE, THERMAL_BRINE, THERMAL_SLUDGE, DRILLING_MUD,
            LIQUID_EXPERIENCE);

    private ModFluids() {
    }

    private static Chemical chemical(String name, int colour, int temperature, int density, int viscosity,
                                     Supplier<? extends Item> bucket, Supplier<? extends LiquidBlock> block) {
        DeferredHolder<FluidType, FluidType> type = FLUID_TYPES.register(name, () -> new FluidType(
                FluidType.Properties.create()
                        .descriptionId("fluid_type." + ActualGenerators.MODID + "." + name)
                        .temperature(temperature)
                        .density(density)
                        .viscosity(viscosity)
                        .canConvertToSource(false)));
        @SuppressWarnings("unchecked")
        DeferredHolder<Fluid, FlowingFluid>[] holders = new DeferredHolder[2];
        Supplier<BaseFlowingFluid.Properties> properties = () -> new BaseFlowingFluid.Properties(type, holders[0], holders[1])
                .bucket(bucket)
                .block(block)
                .tickRate(viscosity > 3000 ? 20 : 5)
                .slopeFindDistance(viscosity > 3000 ? 2 : 4)
                .levelDecreasePerBlock(viscosity > 3000 ? 2 : 1);
        holders[0] = FLUIDS.register(name, () -> new BaseFlowingFluid.Source(properties.get()));
        holders[1] = FLUIDS.register(name + "_flowing", () -> new BaseFlowingFluid.Flowing(properties.get()));
        return new Chemical(name, colour, type, holders[0], holders[1]);
    }

    /** Lava's pace: a slow tick and a short flow, so a poured floor stays where it was poured. */
    private static BaseFlowingFluid.Properties properties() {
        return new BaseFlowingFluid.Properties(CORIUM_TYPE, CORIUM, CORIUM_FLOWING)
                .bucket(ModItems.CORIUM_BUCKET)
                .block(ModBlocks.CORIUM)
                .tickRate(30)
                .slopeFindDistance(2)
                .levelDecreasePerBlock(2)
                .explosionResistance(100.0F);
    }

    public static void register(IEventBus modEventBus) {
        FLUID_TYPES.register(modEventBus);
        FLUIDS.register(modEventBus);
    }
}
