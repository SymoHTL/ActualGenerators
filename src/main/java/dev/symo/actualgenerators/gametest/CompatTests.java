package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.gametest.ForeignInventories.Battery;
import dev.symo.actualgenerators.gametest.ForeignInventories.DeepSlots;
import dev.symo.actualgenerators.gametest.ForeignInventories.Tanks;
import dev.symo.actualgenerators.generator.SpawnerSiphonBlockEntity;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.Distribution;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LinkTransfer;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadChannel;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import com.mojang.authlib.GameProfileRepository;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.Services;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.GameProfileCache;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.io.File;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;

import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.behindAPad;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.topTier;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.onTheFloor;
import static dev.symo.actualgenerators.gametest.ForeignInventoryTests.send;
import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;

/**
 * The pads against the pack's own mods, on a server that has them loaded: {@code ./gradlew
 * runGameTestServer -Pcompat} (the jars are {@code compat_mods} in gradle.properties). Nothing
 * here is compiled against another mod: a block is fetched by its registry id, placed by a
 * player's click (a block set into the world without its item is not the block a player gets:
 * Mekanism's sides come from the item) and spoken to through the capabilities a pad uses.
 *
 * <p>The class has no {@code @GameTestHolder} on purpose. It is registered by hand and only
 * where the compat switch is set, so a plain run does not carry tests that could only pass by
 * looking away; and where it IS registered, a test whose mod is missing fails.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class CompatTests {
    /** Set by the {@code -Pcompat} run in build.gradle. */
    static final String SWITCH = "actualgenerators.compat";
    private static final String PLATFORM = "platform";
    private static final String TOWER = "tower";
    private static final String ARENA = "arena";
    private static final String FLUX_DATA = "sonar.fluxnetworks.common.connection.FluxNetworkData";
    private static final Logger LOGGER = LogUtils.getLogger();

    /** Every mod the run is expected to carry; the sentinel below fails for each one that is missing. */
    private static final List<String> MODS = List.of("sophisticatedstorage", "functionalstorage", "ae2",
            "refinedstorage", "mekanism", "create", "powah", "enderio", "pipez", "logisticsnetworks",
            "industrialforegoing", "immersiveengineering", "modern_industrialization", "rftoolspower",
            "ftbchunks", "fluxnetworks", "dankstorage", "projecte", "laserio", "justdirethings", "entangled",
            "apothic_spawners", "dimstorage", "draconicevolution", "sfm", "integrateddynamics", "integratedtunnels",
            "oritech", "rftoolsstorage", "xnet", "buildinggadgets2", "constructionstick",
            // FTB Continuum 2's, with no rig of ours before 2026-12-20
            "kubejs", "rhino", "ftbmaterials", "ftbunearthed", "lychee", "kiwi", "patchouli", "pneumaticcraft",
            "modularrouters", "actuallyadditions", "nuclearcraft", "nuclear_radiation", "sophisticatedbackpacks",
            "xycraft_core", "xycraft_machines", "xycraft_world", "glodium", "extendedae", "advanced_ae",
            "rftoolsbuilder", "rftoolsutility", "cb_multipart", "translocators", "packagedauto",
            "mekanisticrouters", "createaddition", "tfmg", "energymeter", "quantumflux", "pocketstorage",
            "trashcans", "replication", "hostilenetworks", "excessive_utilities", "irregular_implements", "aaron",
            "curios");

    private static final BlockPos BEHIND_NEAR = NEAR.north();
    private static final BlockPos BESIDE_NEAR = NEAR.east();
    /**
     * A place that does not touch {@code SOURCE}. A Powah cell hands what it holds to every
     * neighbour that takes energy, and the stand-in takes it on every side: beside each other the
     * charge is back where it came from before anything can be counted.
     */
    private static final BlockPos APART = new BlockPos(3, 1, 1);
    private static final BlockPos APART_PAD = APART.south();
    /** {@code SpawnerSiphonTests}' rig: the siphon and the spawner side by side on the platform. */
    private static final BlockPos SIPHON = new BlockPos(2, 1, 2);
    private static final BlockPos SPAWNER = new BlockPos(3, 1, 2);
    /** Where a rig whose network needs more than one injector puts its second. */
    private static final BlockPos SECOND_INJECTOR = new BlockPos(0, 2, 4);
    /**
     * Blocks whose mod goes on running them after their chunk is gone, so a rig breaks them
     * before its batch ends. Ender IO 8.2.14 takes a capacitor bank out of its level-wide network
     * only when the BLOCK is broken; a bank whose chunk unloads stays in it, and the next tick
     * takes the server down when the bank stood on a chunk border and both chunks went in the
     * same tick ({@code knowledge/pack-compat-run.md}). A finished batch lets go of fifty rigs'
     * chunks at once, which is that unload.
     */
    private static final Set<String> OUTLIVES_ITS_CHUNK = Set.of(
            "enderio:basic_capacitor_bank", "enderio:advanced_capacitor_bank", "enderio:vibrant_capacitor_bank");
    /** Where one of those stands, until {@link #nothingOutlivesItsBatch} has broken it. */
    private static final List<BlockPos> STANDING = new ArrayList<>();
    /** Blocks whose item does something else on a plain click and is placed with a crouch. */
    private static final Set<String> PLACED_CROUCHING = Set.of("mekanism:personal_barrel", "mekanism:personal_chest");

    private CompatTests() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        if (Boolean.getBoolean(SWITCH)) {
            event.register(CompatTests.class);
            event.register(CuriosSlotTests.class);
            event.register(FtbChunksClaimTests.class);
            event.register(BuildersToolTests.class);
            event.register(ModernIndustrializationTests.class);
            event.register(MekanismChemicalTests.class);
            event.register(ForeignStructureTests.class);
            event.register(DraconicEvolutionTests.class);
            event.register(EmpowererTests.class);
            event.register(EntangledTests.class);
            event.register(ExtremeFarmTests.class);
            event.register(SystemStoreCompatTests.class);
            event.register(CardLinkCompatTests.class);
            event.register(RefinedStoragePatternTests.class);
            event.register(WrenchTests.class);
        }
    }

    /**
     * Runs when the last test of a batch is done and before the batch's chunks are let go,
     * whether the tests passed or not: what {@link #OUTLIVES_ITS_CHUNK} names is broken, which
     * is the one moment its mod is told that it is gone.
     */
    @AfterBatch(batch = "defaultBatch")
    public static void nothingOutlivesItsBatch(ServerLevel level) {
        int broken = 0;
        for (BlockPos pos : STANDING) {
            Block there = level.getBlockState(pos).getBlock();
            if (level.isLoaded(pos) && OUTLIVES_ITS_CHUNK.contains(BuiltInRegistries.BLOCK.getKey(there).toString())) {
                level.removeBlock(pos, false);
                broken++;
            }
        }
        if (!STANDING.isEmpty()) {
            LOGGER.info("[rig] broken before the batch's chunks go: {} of {} placed", broken, STANDING.size());
        }
        STANDING.clear();
    }

    /** A compat run without the mods would be a plain run with a better name. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM)
    public static void everyModOfThePackIsInTheRoom(GameTestHelper helper) {
        List<String> missing = MODS.stream().filter(mod -> !ModList.get().isLoaded(mod)).toList();
        helper.assertTrue(missing.isEmpty(), "not loaded: " + missing);
        helper.succeed();
    }

    /**
     * What each block puts behind its faces once a player has placed it facing south, one
     * {@code [compat]} row a block: which faces carry items, fluid and energy, how many slots or
     * tanks and how deep. The rigs below are built on these rows, and a row that changes with a
     * mod's version is the first thing to read.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 1500)
    public static void theTableOfWhatEachBlockPutsBehindAFace(GameTestHelper helper) {
        List<String> ids = List.of(
                "sophisticatedstorage:barrel", "sophisticatedstorage:chest", "sophisticatedstorage:netherite_barrel",
                "sophisticatedstorage:limited_barrel_1", "sophisticatedstorage:shulker_box",
                "sophisticatedstorage:controller", "sophisticatedstorage:storage_io",
                "functionalstorage:oak_1", "functionalstorage:oak_2", "functionalstorage:oak_4",
                "functionalstorage:compacting_drawer", "functionalstorage:simple_compacting_drawer",
                "functionalstorage:fluid_1", "functionalstorage:fluid_2", "functionalstorage:fluid_4",
                "functionalstorage:storage_controller", "functionalstorage:ender_drawer",
                "functionalstorage:armory_cabinet",
                "mekanism:basic_bin", "mekanism:ultimate_bin", "mekanism:basic_energy_cube",
                "mekanism:ultimate_energy_cube", "mekanism:basic_fluid_tank", "mekanism:personal_barrel",
                "mekanism:personal_chest", "mekanism:enrichment_chamber", "mekanism:crusher",
                "mekanism:energized_smelter", "mekanism:electric_pump", "mekanism:rotary_condensentrator",
                "mekanism:electrolytic_separator", "mekanism:pressurized_reaction_chamber",
                "mekanism:quantum_entangloporter",
                "create:fluid_tank", "create:item_vault", "create:depot", "create:basin", "create:creative_crate",
                "create:chute", "create:item_drain", "create:spout", "create:millstone",
                "powah:energy_cell_starter", "powah:energy_cell_nitro", "powah:energy_cell_creative",
                "powah:ender_cell_starter", "powah:furnator_starter", "powah:thermo_generator_starter",
                "powah:energy_hopper_starter",
                "enderio:fluid_tank", "enderio:pressurized_fluid_tank", "enderio:vacuum_chest",
                "enderio:basic_capacitor_bank", "enderio:vibrant_capacitor_bank", "enderio:alloy_smelter",
                "enderio:sag_mill", "enderio:stirling_generator", "enderio:vat", "enderio:creative_power",
                "enderio:xp_obelisk",
                "ae2:interface", "ae2:drive", "ae2:chest", "ae2:creative_energy_cell", "ae2:energy_cell",
                "ae2:energy_acceptor", "ae2:pattern_provider", "ae2:condenser", "ae2:inscriber", "ae2:charger",
                "ae2:io_port", "ae2:vibration_chamber", "ae2:molecular_assembler", "ae2:sky_stone_chest",
                "ae2:sky_stone_tank",
                "refinedstorage:creative_controller", "refinedstorage:controller", "refinedstorage:interface",
                "refinedstorage:disk_drive", "refinedstorage:1k_storage_block",
                "refinedstorage:creative_storage_block", "refinedstorage:64b_fluid_storage_block",
                "refinedstorage:importer", "refinedstorage:exporter", "refinedstorage:external_storage",
                "refinedstorage:disk_interface",
                "pipez:item_pipe", "pipez:universal_pipe",
                "industrialforegoing:dissolution_chamber", "industrialforegoing:fluid_extractor",
                "industrialforegoing:resourceful_furnace", "industrialforegoing:material_stonework_factory",
                "industrialforegoing:biofuel_generator",
                "immersiveengineering:crate", "immersiveengineering:reinforced_crate",
                "immersiveengineering:wooden_barrel", "immersiveengineering:metal_barrel",
                "immersiveengineering:capacitor_lv", "immersiveengineering:capacitor_hv",
                "immersiveengineering:capacitor_creative",
                "modern_industrialization:bronze_barrel", "modern_industrialization:quantum_barrel",
                "modern_industrialization:bronze_tank", "modern_industrialization:configurable_chest",
                "modern_industrialization:configurable_tank", "modern_industrialization:lv_storage_unit",
                "rftoolspower:cell1", "rftoolspower:cell3",
                "fluxnetworks:basic_flux_storage", "fluxnetworks:flux_plug", "fluxnetworks:flux_point",
                "fluxnetworks:flux_controller",
                "dankstorage:dock",
                "projecte:alchemical_chest", "projecte:condenser_mk1", "projecte:collector_mk1",
                "projecte:relay_mk1", "projecte:dm_furnace", "projecte:transmutation_table",
                "laserio:laser_node", "laserio:laser_connector",
                "justdirethings:inventory_holder", "justdirethings:generatort1", "justdirethings:generatorfluidt1",
                "justdirethings:fluidcollectort1", "justdirethings:itemcollector", "justdirethings:blockbreakert1",
                "justdirethings:energytransmitter", "justdirethings:experienceholder", "justdirethings:droppert1",
                "entangled:block",
                "dimstorage:dimensional_chest", "dimstorage:dimensional_tank",
                "draconicevolution:draconium_chest", "draconicevolution:creative_op_capacitor",
                "draconicevolution:generator", "draconicevolution:grinder", "draconicevolution:energy_transfuser",
                "sfm:manager", "sfm:cable",
                "integrateddynamics:energy_battery", "integrateddynamics:energy_battery_creative",
                "integrateddynamics:cable", "integrateddynamics:drying_basin", "integrateddynamics:mechanical_squeezer",
                "integrateddynamics:coal_generator",
                "oritech:small_storage_block", "oritech:small_tank_block", "oritech:pulverizer_block",
                "oritech:powered_furnace_block", "oritech:basic_generator_block", "oritech:charger_block",
                "oritech:item_pipe", "oritech:energy_pipe", "oritech:fluid_pipe",
                "rftoolsstorage:modular_storage",
                "xnet:controller", "xnet:connector",
                // FTB Continuum 2's (2026-12-20)
                "pneumaticcraft:reinforced_chest", "pneumaticcraft:smart_chest", "pneumaticcraft:small_tank",
                "pneumaticcraft:medium_tank", "pneumaticcraft:omnidirectional_hopper", "pneumaticcraft:liquid_hopper",
                "pneumaticcraft:charging_station", "pneumaticcraft:pneumatic_dynamo", "pneumaticcraft:flux_compressor",
                "pneumaticcraft:thermopneumatic_processing_plant", "pneumaticcraft:aerial_interface",
                "modularrouters:modular_router",
                "actuallyadditions:battery_box", "actuallyadditions:coal_generator", "actuallyadditions:crusher",
                "actuallyadditions:powered_furnace", "actuallyadditions:item_interface",
                "actuallyadditions:phantom_itemface", "actuallyadditions:fermenting_barrel",
                "actuallyadditions:canola_press", "actuallyadditions:lava_factory_controller",
                "actuallyadditions:laser_relay", "actuallyadditions:laser_relay_item",
                "actuallyadditions:laser_relay_fluids", "actuallyadditions:energizer",
                "actuallyadditions:fluid_collector",
                "advanced_ae:adv_pattern_provider", "advanced_ae:reaction_chamber",
                "extendedae:ex_pattern_provider", "extendedae:ex_interface", "extendedae:oversize_interface",
                "extendedae:ingredient_buffer", "extendedae:ex_molecular_assembler", "extendedae:ex_inscriber",
                "extendedae:ex_drive", "extendedae:crystal_assembler",
                "createaddition:modular_accumulator", "createaddition:portable_energy_interface",
                "createaddition:electric_motor", "createaddition:alternator", "createaddition:rolling_mill",
                "tfmg:accumulator", "tfmg:steel_fluid_tank", "tfmg:generator",
                "quantumflux:quantum_pylon",
                "packagedauto:packager", "packagedauto:unpackager", "packagedauto:crafter",
                "replication:matter_tank", "replication:chip_storage", "replication:replicator",
                "replication:disintegrator",
                "rftoolsutility:tank", "rftoolsbuilder:builder",
                "hostilenetworks:sim_chamber", "hostilenetworks:loot_fabricator",
                "energymeter:meter",
                "trashcans:item_trash_can", "trashcans:liquid_trash_can", "trashcans:energy_trash_can",
                "trashcans:ultimate_trash_can",
                "xycraft_machines:buffer", "xycraft_machines:soaryn_box", "xycraft_machines:collector",
                "xycraft_machines:charger", "xycraft_machines:extractor", "xycraft_machines:fabricator",
                "xycraft_machines:item_io", "xycraft_machines:void_container", "xycraft_machines:power_core",
                "xycraft_machines:hydro_pump", "xycraft_machines:fluid_void",
                "nuclearcraft:basic_barrel", "nuclearcraft:basic_storage_container",
                "nuclearcraft:basic_lithium_ion_battery", "nuclearcraft:basic_voltaic_pile",
                "nuclearcraft:uranium_rtg", "nuclearcraft:solar_panel_basic", "nuclearcraft:decay_generator",
                "nuclearcraft:fuel_reprocessor",
                "excessive_utilities:mini_chest", "excessive_utilities:slightly_larger_chest",
                "excessive_utilities:player_chest", "excessive_utilities:trash_can",
                "excessive_utilities:trash_can_energy", "excessive_utilities:trash_can_fluid",
                "excessive_utilities:wireless_fe_battery", "excessive_utilities:furnace_generator",
                "excessive_utilities:magmatic_generator",
                "irregular_implements:nature_chest", "irregular_implements:water_chest",
                "irregular_implements:player_interface");
        List<String> wrong = new ArrayList<>();
        int tick = 1;
        for (String id : ids) {
            helper.runAtTickTime(tick, () -> {
                try {
                    place(helper, SOURCE, id, Direction.SOUTH);
                } catch (RuntimeException thrown) {
                    wrong.add(id + ": " + thrown.getMessage());
                }
            });
            helper.runAtTickTime(tick + 3, () -> {
                LOGGER.info("[compat] {} {}", id, describe(helper, SOURCE));
                helper.setBlock(SOURCE, Blocks.AIR);
            });
            tick += 5;
        }
        helper.runAtTickTime(tick, () -> {
            helper.assertTrue(wrong.isEmpty(), "not placed: " + wrong);
            helper.succeed();
        });
    }

    /**
     * What the pack does with our materials, one {@code [compat]} row each: every {@code c:} item
     * tag an item of ours is in, with the other mods' items beside it, and every recipe of another
     * mod that takes an item of ours, by type, with what it gives, and every recipe of another mod
     * whose result sits in one of those tags (how the pack makes our materials without us). A
     * report, not a gate: the tags
     * are how the pack's recipes reach our items on purpose ("Tags over items"), and what they
     * reach is read here and written down in {@code knowledge/pack-compat-run.md}. A recipe this
     * walk cannot read (no vanilla ingredient list, and an input other than one stack) is counted
     * by its type in a row of its own, never passed over in silence.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void theTableOfWhatThePacksRecipesDoWithOurMaterials(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Set<Item> materials = new java.util.LinkedHashSet<>();
        Map<Item, List<String>> leafTagsOf = new LinkedHashMap<>();
        List<String> shared = new ArrayList<>();
        BuiltInRegistries.ITEM.getTags()
                .filter(pair -> pair.getFirst().location().getNamespace().equals("c"))
                .sorted(java.util.Comparator.comparing(pair -> pair.getFirst().location().toString()))
                .forEach(pair -> {
                    List<String> ours = new ArrayList<>();
                    List<String> others = new ArrayList<>();
                    pair.getSecond().forEach(holder -> {
                        ResourceLocation id = BuiltInRegistries.ITEM.getKey(holder.value());
                        (id.getNamespace().equals(ActualGenerators.MODID) ? ours : others).add(id.toString());
                    });
                    if (ours.isEmpty()) {
                        return;
                    }
                    pair.getSecond().forEach(holder -> {
                        if (BuiltInRegistries.ITEM.getKey(holder.value()).getNamespace().equals(ActualGenerators.MODID)) {
                            materials.add(holder.value());
                        }
                    });
                    if (!others.isEmpty()) {
                        shared.add(pair.getFirst().location().toString());
                    }
                    if (pair.getFirst().location().getPath().contains("/")) {
                        pair.getSecond().forEach(holder -> leafTagsOf.computeIfAbsent(holder.value(),
                                any -> new ArrayList<>()).add(pair.getFirst().location().toString()));
                    }
                    LOGGER.info("[compat] tag {} ours {} others {}", pair.getFirst().location(), ours,
                            others.size() > 12 ? others.subList(0, 12) + " +" + (others.size() - 12) : others);
                });

        Map<Item, Map<String, List<String>>> takes = new LinkedHashMap<>();
        Map<String, Map<String, List<String>>> makes = new java.util.TreeMap<>();
        Map<String, Integer> unread = new java.util.TreeMap<>();
        Map<String, Integer> resultless = new java.util.TreeMap<>();
        int read = 0;
        for (var holder : level.getRecipeManager().getRecipes()) {
            if (holder.id().getNamespace().equals(ActualGenerators.MODID)) {
                continue;
            }
            net.minecraft.world.item.crafting.Recipe<?> recipe = holder.value();
            ResourceLocation typeKey = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType());
            // A type nobody registered is named by the recipe that carries it.
            String type = typeKey != null ? typeKey.toString() : "unregistered type of " + holder.id();
            ItemStack made;
            try {
                made = recipe.getResultItem(level.registryAccess());
            } catch (RuntimeException noResult) {
                made = ItemStack.EMPTY;
            }
            if (made.isEmpty()) {
                resultless.merge(type, 1, Integer::sum);
            } else if (leafTagsOf.containsKey(made.getItem())) {
                String line = holder.id() + " -> " + made.getCount() + " " + BuiltInRegistries.ITEM.getKey(made.getItem());
                for (String tag : leafTagsOf.get(made.getItem())) {
                    makes.computeIfAbsent(tag, any -> new java.util.TreeMap<>())
                            .computeIfAbsent(type, any -> new ArrayList<>()).add(line);
                }
            }
            var ingredients = recipe.getIngredients();
            boolean probe = ingredients.isEmpty();
            if (probe && takesAnything(recipe, level)) {
                // Oritech's coolers and generators match whatever stack they are shown: a row
                // for them would say every material of ours is "taken".
                unread.merge(type + " (takes anything)", 1, Integer::sum);
                continue;
            }
            List<Item> found = new ArrayList<>();
            boolean readable = !probe;
            for (Item material : materials) {
                ItemStack stack = new ItemStack(material);
                if (!probe) {
                    if (ingredients.stream().anyMatch(ingredient -> ingredient.test(stack))) {
                        found.add(material);
                    }
                    continue;
                }
                try {
                    @SuppressWarnings("unchecked")
                    var single = (net.minecraft.world.item.crafting.Recipe<net.minecraft.world.item.crafting.SingleRecipeInput>) recipe;
                    readable = true;
                    if (single.matches(new net.minecraft.world.item.crafting.SingleRecipeInput(stack), level)) {
                        found.add(material);
                    }
                } catch (RuntimeException notOneStack) {
                    readable = false;
                    break;
                }
            }
            if (!readable) {
                unread.merge(type, 1, Integer::sum);
                continue;
            }
            read++;
            for (Item material : found) {
                String gives = made.isEmpty() ? "?" : made.getCount() + " " + BuiltInRegistries.ITEM.getKey(made.getItem());
                takes.computeIfAbsent(material, any -> new java.util.TreeMap<>())
                        .computeIfAbsent(type, any -> new ArrayList<>())
                        .add(holder.id() + " -> " + gives);
            }
        }
        takes.forEach((material, byType) -> byType.forEach((type, recipes) -> LOGGER.info(
                "[compat] takes {} {} x{} {}", BuiltInRegistries.ITEM.getKey(material), type, recipes.size(),
                type.startsWith("minecraft:crafting") && recipes.size() > 6
                        ? recipes.subList(0, 6) + " +" + (recipes.size() - 6) : recipes)));
        makes.forEach((tag, byType) -> byType.forEach((type, recipes) -> LOGGER.info(
                "[compat] makes {} {} x{} {}", tag, type, recipes.size(),
                recipes.size() > 8 ? recipes.subList(0, 8) + " +" + (recipes.size() - 8) : recipes)));
        LOGGER.info("[compat] recipes read {}, not read by type {}; no result to read by type {}", read, unread, resultless);

        helper.assertTrue(!shared.isEmpty(), "the walk found no c: tag another mod shares with us");
        helper.assertTrue(takes.keySet().stream().anyMatch(item -> BuiltInRegistries.ITEM.getKey(item).getPath()
                .equals("lead_ingot")), "the walk read no recipe of another mod taking our lead ingot");
        helper.succeed();
    }

    // ------------------------------------------------------------------ items: stores

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aSophisticatedChestTakesASendAndGivesItBack(GameTestHelper helper) {
        itemsThereAndBack(helper, "sophisticatedstorage:chest");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aSophisticatedBarrelTakesASendAndGivesItBack(GameTestHelper helper) {
        itemsThereAndBack(helper, "sophisticatedstorage:barrel");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aSophisticatedShulkerBoxTakesASendAndGivesItBack(GameTestHelper helper) {
        itemsThereAndBack(helper, "sophisticatedstorage:shulker_box");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aCreateItemVaultTakesASendAndGivesItBack(GameTestHelper helper) {
        itemsThereAndBack(helper, "create:item_vault");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void anAe2SkyStoneChestTakesASendAndGivesItBack(GameTestHelper helper) {
        itemsThereAndBack(helper, "ae2:sky_stone_chest");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aNuclearCraftStorageContainerTakesASendAndGivesItBack(GameTestHelper helper) {
        itemsThereAndBack(helper, "nuclearcraft:basic_storage_container");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aXyCraftBoxTakesASendAndGivesItBack(GameTestHelper helper) {
        itemsThereAndBack(helper, "xycraft_machines:soaryn_box");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void anExcessiveUtilitiesChestTakesASendAndGivesItBack(GameTestHelper helper) {
        itemsThereAndBack(helper, "excessive_utilities:slightly_larger_chest");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void anExtendedAeIngredientBufferTakesASendAndGivesItBack(GameTestHelper helper) {
        // Its slots say they hold the largest int and take a stack each (36 x 64 of 4,096 sent,
        // 2026-12-20): a store of thirty-six stacks, not a deep slot.
        itemsThereAndBack(helper, "extendedae:ingredient_buffer");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aPneumaticCraftReinforcedChestTakesASendAndGivesItBack(GameTestHelper helper) {
        itemsThereAndBack(helper, "pneumaticcraft:reinforced_chest");
    }

    /**
     * The real version of the store that answers for the whole of itself on every slot: a
     * Sophisticated barrel with room for ten more, fed from a face that only gives. Ten go in and
     * fifty-four never leave.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aSophisticatedBarrelWithRoomForTenCostsNoItems(GameTestHelper helper) {
        DeepSlots output = behindAPad(helper, SOURCE, new DeepSlots(1, 64, true).with(0, new ItemStack(Items.TUFF), 64));
        output.givesOnly = true;
        helper.startSequence()
                .thenExecute(() -> store(helper, NEAR, "sophisticatedstorage:barrel", Direction.SOUTH))
                .thenIdle(2)
                .thenExecute(() -> {
                    IItemHandler barrel = itemsOf(helper, NEAR);
                    for (int slot = 0; slot < barrel.getSlots() - 1; slot++) {
                        barrel.insertItem(slot, new ItemStack(Items.COBBLESTONE, 64), false);
                    }
                    barrel.insertItem(barrel.getSlots() - 1, new ItemStack(Items.TUFF, 54), false);
                    helper.assertValueEqual(held(helper, NEAR, Items.COBBLESTONE), (barrel.getSlots() - 1) * 64L,
                            "the rig: every slot but one full of cobblestone");
                    helper.assertValueEqual(held(helper, NEAR, Items.TUFF), 54L, "the rig: and the last ten short of full");
                    send(helper, TransferKind.ITEM);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertValueEqual(held(helper, NEAR, Items.TUFF), 64L, "the barrel takes the ten it has room for");
                    helper.assertValueEqual(output.total(), 54L, "and every other item is still in the machine");
                    helper.assertValueEqual(onTheFloor(helper, Items.TUFF), 0, "none of it on the floor");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ items: deep slots

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aFunctionalDrawerGivesAWholeSendEverySend(GameTestHelper helper) {
        aDeepSlotGives(helper, "functionalstorage:oak_1", 2_048);
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aFunctionalDrawerTakesAWholeSendEverySend(GameTestHelper helper) {
        aDeepSlotTakes(helper, "functionalstorage:oak_1", 2_048);
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aMekanismBinGivesAWholeSendEverySend(GameTestHelper helper) {
        aDeepSlotGives(helper, "mekanism:basic_bin", 4_096);
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aMekanismBinTakesAWholeSendEverySend(GameTestHelper helper) {
        aDeepSlotTakes(helper, "mekanism:basic_bin", 4_096);
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aSophisticatedLimitedBarrelGivesAWholeSendEverySend(GameTestHelper helper) {
        aDeepSlotGives(helper, "sophisticatedstorage:limited_barrel_1", 2_048);
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aSophisticatedLimitedBarrelTakesAWholeSendEverySend(GameTestHelper helper) {
        aDeepSlotTakes(helper, "sophisticatedstorage:limited_barrel_1", 2_048);
    }

    /**
     * Four thousand and ninety-six slots of one item each, the goods in the last: what a send has
     * to walk past in the largest inventory the pack has. Logged for the report; the bound only
     * catches a walk that got worse by an order of magnitude.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aSendOutOfAnArmoryCabinetStaysCheap(GameTestHelper helper) {
        behindAPad(helper, NEAR, new DeepSlots(1, Integer.MAX_VALUE, true));
        helper.startSequence()
                .thenExecute(() -> store(helper, SOURCE, "functionalstorage:armory_cabinet", Direction.SOUTH))
                .thenIdle(2)
                .thenExecute(() -> {
                    IItemHandler cabinet = face(helper, SOURCE_PAD).targetItems();
                    helper.assertTrue(cabinet != null, "the pad sees the cabinet");
                    int last = cabinet.getSlots() - 1;
                    // No network: the mover is called by hand, and a pad left sending would walk the cabinet for the rest of the run.
                    PadChannel sender = LogicPadTests.items(helper, SOURCE_PAD);
                    List<PadFace> receivers = List.of(face(helper, NEAR_PAD));
                    long best = Long.MAX_VALUE;
                    for (int round = 0; round < 30; round++) {
                        helper.assertTrue(cabinet.insertItem(last, new ItemStack(Items.IRON_SWORD), false).isEmpty(),
                                "the rig: a sword in the last slot");
                        long started = System.nanoTime();
                        int moved = LinkTransfer.moveItems(sender, Distribution.NEAREST_FIRST, cabinet, receivers, ITEMS, 32);
                        best = Math.min(best, System.nanoTime() - started);
                        helper.assertValueEqual(moved, 1, "a send out of the last slot");
                    }
                    LOGGER.info("[perf] a send out of the {} slots of an armory cabinet, its goods in the last: {} us",
                            cabinet.getSlots(), best / 1_000);
                    helper.assertTrue(best < 5_000_000, "one send walked " + cabinet.getSlots() + " slots in " + best / 1_000 + " us");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ fluid

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aMekanismTankTakesASendAndGivesItBack(GameTestHelper helper) {
        fluidThereAndBack(helper, "mekanism:basic_fluid_tank");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aCreateTankTakesASendAndGivesItBack(GameTestHelper helper) {
        fluidThereAndBack(helper, "create:fluid_tank");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void anEnderIoTankTakesASendAndGivesItBack(GameTestHelper helper) {
        fluidThereAndBack(helper, "enderio:fluid_tank");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void anAe2SkyStoneTankTakesASendAndGivesItBack(GameTestHelper helper) {
        fluidThereAndBack(helper, "ae2:sky_stone_tank");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aFunctionalFluidDrawerTakesASendAndGivesItBack(GameTestHelper helper) {
        fluidThereAndBack(helper, "functionalstorage:fluid_1");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aNuclearCraftBarrelTakesASendAndGivesItBack(GameTestHelper helper) {
        fluidThereAndBack(helper, "nuclearcraft:basic_barrel");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void anRfToolsTankTakesASendAndGivesItBack(GameTestHelper helper) {
        fluidThereAndBack(helper, "rftoolsutility:tank");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aPneumaticCraftTankTakesASendAndGivesItBack(GameTestHelper helper) {
        fluidThereAndBack(helper, "pneumaticcraft:small_tank");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aTfmgSteelTankTakesASendAndGivesItBack(GameTestHelper helper) {
        fluidThereAndBack(helper, "tfmg:steel_fluid_tank");
    }

    /** The real block with two tanks behind one face: water in the first, lava in the second, a pad told to send lava. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aLavaFilterFindsTheLavaBehindTheWaterInAFluidDrawer(GameTestHelper helper) {
        Tanks tank = behindAPad(helper, NEAR, new Tanks(8_000, FluidStack.EMPTY));
        helper.startSequence()
                .thenExecute(() -> store(helper, SOURCE, "functionalstorage:fluid_2", Direction.SOUTH))
                .thenIdle(2)
                .thenExecute(() -> {
                    IFluidHandler drawer = fluidOf(helper, SOURCE);
                    drawer.fill(new FluidStack(Fluids.WATER, 4_000), IFluidHandler.FluidAction.EXECUTE);
                    drawer.fill(new FluidStack(Fluids.LAVA, 4_000), IFluidHandler.FluidAction.EXECUTE);
                    helper.assertTrue(drawer.getFluidInTank(0).is(Fluids.WATER) && drawer.getFluidInTank(1).is(Fluids.LAVA),
                            "the rig: water in the first tank and lava in the second, but " + drawer.getFluidInTank(0)
                                    + " and " + drawer.getFluidInTank(1));
                    send(helper, TransferKind.FLUID);
                    ItemStack filter = ModItems.FILTER.toStack();
                    FilterItem.setContents(filter, FilterContents.EMPTY.add(
                            FilterContents.Entry.ofFluid(new FluidStack(Fluids.LAVA, 1_000))));
                    face(helper, SOURCE_PAD).filterHandler().setStackInSlot(PadFace.filterSlot(ITEMS, TransferKind.FLUID), filter);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(tank.amountOf(Fluids.LAVA), 4_000, "the lava behind the water is sent, all of it");
                    helper.assertValueEqual(tank.amountOf(Fluids.WATER), 0, "the water the filter refuses is not");
                    helper.assertValueEqual(fluidHeld(helper, SOURCE, Fluids.WATER), 4_000L, "and stays where it was");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ energy

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aPowahCellTakesChargeAndGivesItBack(GameTestHelper helper) {
        energyThereAndBack(helper, "powah:energy_cell_starter");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void anEnderIoCapacitorBankTakesChargeAndGivesItBack(GameTestHelper helper) {
        energyThereAndBack(helper, "enderio:basic_capacitor_bank");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aNuclearCraftBatteryTakesChargeAndGivesItBack(GameTestHelper helper) {
        energyThereAndBack(helper, "nuclearcraft:basic_lithium_ion_battery");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aTfmgAccumulatorTakesChargeAndGivesItBack(GameTestHelper helper) {
        energyThereAndBack(helper, "tfmg:accumulator");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aCreateAdditionsAccumulatorTakesChargeAndGivesItBack(GameTestHelper helper) {
        energyThereAndBack(helper, "createaddition:modular_accumulator");
    }

    /**
     * Mekanism's cube gives from its front and takes everywhere else, so two of them: a pad on
     * the front of a charged one, a pad on the back of an empty one. Mekanism counts joules, so a
     * figure read back as FE may be one off; more than that would be charge gone missing.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aMekanismCubeGivesFromItsFrontAndTakesOnItsBack(GameTestHelper helper) {
        long[] charged = new long[1];
        helper.startSequence()
                .thenExecute(() -> {
                    store(helper, SOURCE, "mekanism:basic_energy_cube", Direction.SOUTH);
                    store(helper, NEAR, "mekanism:basic_energy_cube", Direction.NORTH);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    IEnergyStorage back = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                            helper.absolutePos(SOURCE), Direction.NORTH);
                    helper.assertTrue(back != null && back.canReceive(), "the rig: a cube takes charge on its back");
                    for (int call = 0; call < 200 && energyHeld(helper, SOURCE) < 200_000; call++) {
                        back.receiveEnergy(100_000, false);
                    }
                    charged[0] = energyHeld(helper, SOURCE);
                    helper.assertTrue(charged[0] >= 200_000, "the rig: the first cube is charged, but holds " + charged[0]);
                    send(helper, TransferKind.ENERGY);
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    long arrived = energyHeld(helper, NEAR);
                    long left = energyHeld(helper, SOURCE);
                    helper.assertTrue(arrived > 0, "charge crosses from the front of one cube to the back of the other");
                    helper.assertTrue(Math.abs(charged[0] - left - arrived) <= 2,
                            "what left one cube is in the other: " + (charged[0] - left) + " left, " + arrived + " arrived");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the door: blocks that push by themselves

    /**
     * A Powah cell hands its charge to every neighbour that takes energy, with nobody asking it
     * to: the pad's door. What it pushes crosses the network and none of it is lost on the way.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aPowahCellPushesItsChargeThroughAPadsDoor(GameTestHelper helper) {
        aBlockPushesItsChargeThroughTheDoor(helper, "powah:energy_cell_starter", null, 0);
    }

    /**
     * Mekanism's cube ejects from its front, and it is the pusher the promise rule is for: it
     * asks what would be taken and then sends that. Joules read back as FE may be off by one.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aMekanismCubePushesItsChargeThroughAPadsDoor(GameTestHelper helper) {
        aBlockPushesItsChargeThroughTheDoor(helper, "mekanism:basic_energy_cube", Direction.NORTH, 2);
    }

    // ------------------------------------------------------------------ a machine

    /**
     * The whole use of pads on another mod's machine: a pad on five faces of an Energized
     * Smelter, every one told both to take what the first channel brings and to send on the
     * second. The ore finds the face that takes it, the ingot is found behind the face that gives
     * it, the ore is not pulled back out, and none of it is anywhere it should not be.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 900)
    public static void aMekanismSmelterIsFedAndEmptiedThroughPadsOnItsFaces(GameTestHelper helper) {
        aSmelterIsFedAndEmptiedThroughPadsOnItsFaces(helper, "mekanism:energized_smelter", false);
    }

    /**
     * The same on Industrial Foregoing's Resourceful Furnace, a Titanium machine. Every face of
     * it opens on its input slots as well as its output slots, and an input slot hands back what
     * it holds, so each sending pad wears a filter that lets only the ingot out: what a player
     * does there with any mover that pulls. It is kept in power from below while it works.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 1200)
    public static void anIndustrialForegoingFurnaceIsFedAndEmptiedThroughPadsThatFilterWhatTheySend(GameTestHelper helper) {
        aSmelterIsFedAndEmptiedThroughPadsOnItsFaces(helper, "industrialforegoing:resourceful_furnace", true);
    }

    /**
     * Why the filter: the same furnace, its sending pads with none. The ore it took is handed
     * back out and carried past it. This holds what {@code knowledge/pack-compat-run.md} says of
     * the other mod; red here means Industrial Foregoing changed and that entry is out of date.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void anIndustrialForegoingFurnaceGivesItsOreBackToASendingPadWithNoFilter(GameTestHelper helper) {
        String id = "industrialforegoing:resourceful_furnace";
        BlockPos machine = new BlockPos(2, 1, 2);
        BlockPos ore = new BlockPos(0, 1, 0);
        BlockPos ingots = new BlockPos(4, 1, 0);
        helper.startSequence()
                .thenExecute(() -> place(helper, machine, id, Direction.SOUTH))
                .thenIdle(2)
                .thenExecute(() -> aSmelterAmongPads(helper, id, machine, ore, ingots, false))
                .thenWaitUntil(() -> helper.assertTrue(LogicPadTests.count(helper, ingots, Items.RAW_IRON) >= 1,
                        "ore the furnace took is handed back out and carried past it"))
                .thenExecute(() -> LOGGER.info("[compat] {}, its sending pads with no filter: {} ore carried past the machine",
                        id, LogicPadTests.count(helper, ingots, Items.RAW_IRON)))
                .thenSucceed();
    }

    /**
     * A barrel of eight raw iron, the machine with power in it and a pad on five of its faces,
     * a barrel for what comes out: every machine pad takes what the first channel brings and
     * sends on the second, with a filter for the ingot alone where {@code onlyTheIngotLeaves}.
     */
    private static void aSmelterAmongPads(GameTestHelper helper, String id, BlockPos machine, BlockPos ore, BlockPos ingots,
            boolean onlyTheIngotLeaves) {
        int out = ITEMS + 1;
        LogicPadTests.barrel(helper, ore).setItem(0, new ItemStack(Items.RAW_IRON, 8));
        LogicPadTests.barrel(helper, ingots);
        // Through a face: what Mekanism hands out for no side at all can be read and not written.
        IEnergyStorage power = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                helper.absolutePos(machine), Direction.DOWN);
        helper.assertTrue(power != null && power.canReceive(), "the rig: the " + id + " takes power from below");
        for (int call = 0; call < 200 && power.getEnergyStored() < power.getMaxEnergyStored(); call++) {
            if (power.receiveEnergy(100_000, false) <= 0) {
                break;
            }
        }
        helper.assertTrue(power.getEnergyStored() >= 4_000, "the rig: the " + id + " has power for an ingot, but holds "
                + power.getEnergyStored());
        LogicPadTests.linkAll(helper, ore.south(), ingots.south());
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        UUID network = face(helper, ore.south()).networkId();
        face(helper, ore.south()).link(ITEMS, TransferKind.ITEM).setRole(false, true);
        face(helper, ore.south()).link(ITEMS, TransferKind.ITEM).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        face(helper, ingots.south()).link(out, TransferKind.ITEM).setRole(true, false);
        for (Direction side : List.of(Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP)) {
            PadFace pad = padOn(helper, machine, side);
            manager.join(pad, network);
            pad.link(ITEMS, TransferKind.ITEM).setRole(true, false);
            pad.link(out, TransferKind.ITEM).setRole(false, true);
            pad.link(out, TransferKind.ITEM).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
            if (onlyTheIngotLeaves) {
                ItemStack filter = ModItems.FILTER.toStack();
                FilterItem.setContents(filter, FilterContents.EMPTY.add(FilterContents.Entry.ofItem(new ItemStack(Items.IRON_INGOT))));
                pad.filterHandler().setStackInSlot(PadFace.filterSlot(out, TransferKind.ITEM), filter);
            }
        }
    }

    /** Every slot of a machine: what it hands out for no side, or what is behind its front where a mod hands out nothing for none. */
    private static IItemHandler lookedInto(GameTestHelper helper, BlockPos machine) {
        IItemHandler inside = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(machine), null);
        if (inside == null) {
            inside = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(machine), Direction.SOUTH);
        }
        if (inside == null) {
            throw new GameTestAssertException("the rig: nothing at " + machine + " can be looked into");
        }
        return inside;
    }

    private static void aSmelterIsFedAndEmptiedThroughPadsOnItsFaces(GameTestHelper helper, String id, boolean onlyTheIngotLeaves) {
        BlockPos machine = new BlockPos(2, 1, 2);
        BlockPos ore = new BlockPos(0, 1, 0);
        BlockPos ingots = new BlockPos(4, 1, 0);
        helper.startSequence()
                .thenExecute(() -> place(helper, machine, id, Direction.SOUTH))
                .thenIdle(2)
                .thenExecute(() -> aSmelterAmongPads(helper, id, machine, ore, ingots, onlyTheIngotLeaves))
                .thenWaitUntil(() -> {
                    // The rig is the power line: a buffer of one operation would stop the machine after its first.
                    IEnergyStorage power = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                            helper.absolutePos(machine), Direction.DOWN);
                    if (power != null) {
                        power.receiveEnergy(100_000, false);
                    }
                    if (LogicPadTests.count(helper, ingots, Items.IRON_INGOT) < 1) {
                        throw new GameTestAssertException("no ingot has arrived in the barrel at the other end of the " + id
                                + ": " + whereTheOreIs(helper, machine, ore, ingots));
                    }
                })
                .thenExecute(() -> {
                    IItemHandler inside = lookedInto(helper, machine);
                    int oreInside = 0;
                    int ingotsInside = 0;
                    for (int slot = 0; slot < inside.getSlots(); slot++) {
                        ItemStack stack = inside.getStackInSlot(slot);
                        oreInside += stack.is(Items.RAW_IRON) ? stack.getCount() : 0;
                        ingotsInside += stack.is(Items.IRON_INGOT) ? stack.getCount() : 0;
                    }
                    int oreLeft = LogicPadTests.count(helper, ore, Items.RAW_IRON);
                    int made = LogicPadTests.count(helper, ingots, Items.IRON_INGOT);
                    LOGGER.info("[compat] {} through pads: {} ore still in the barrel, {} in the machine, {} ingots in the machine, {} delivered",
                            id, oreLeft, oreInside, ingotsInside, made);
                    helper.assertValueEqual(oreLeft + oreInside + ingotsInside + made, 8,
                            "every piece of ore is in the barrel, in the machine or an ingot");
                    helper.assertValueEqual(LogicPadTests.count(helper, ingots, Items.RAW_IRON), 0, "no ore is carried past the machine");
                    helper.assertValueEqual(LogicPadTests.count(helper, ore, Items.IRON_INGOT), 0, "and no ingot back to the ore");
                    helper.assertValueEqual(onTheFloor(helper, Items.RAW_IRON) + onTheFloor(helper, Items.IRON_INGOT), 0,
                            "none of it on the floor");
                })
                .thenSucceed();
    }

    /** What a smelter rig that delivers nothing says: the barrel, every slot of the machine, its power, what each padded face takes and gives. */
    private static String whereTheOreIs(GameTestHelper helper, BlockPos machine, BlockPos ore, BlockPos ingots) {
        StringBuilder said = new StringBuilder(LogicPadTests.count(helper, ore, Items.RAW_IRON) + " ore in the barrel, "
                + LogicPadTests.count(helper, ingots, Items.RAW_IRON) + " carried past the machine");
        IItemHandler inside = lookedInto(helper, machine);
        for (int slot = 0; slot < inside.getSlots(); slot++) {
            ItemStack stack = inside.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                said.append(", slot ").append(slot).append(' ').append(stack.getCount()).append(' ')
                        .append(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath());
            }
        }
        IEnergyStorage power = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(machine), Direction.DOWN);
        said.append(", ").append(power == null ? -1 : power.getEnergyStored()).append(" FE");
        for (Direction side : List.of(Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP)) {
            IItemHandler face = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(machine), side);
            said.append(", ").append(side.getName()).append(':');
            if (face == null) {
                said.append(" nothing");
                continue;
            }
            int takes = 0;
            int gives = 0;
            for (int slot = 0; slot < face.getSlots(); slot++) {
                takes += face.insertItem(slot, new ItemStack(Items.RAW_IRON), true).isEmpty() ? 1 : 0;
                gives += face.extractItem(slot, 1, true).isEmpty() ? 0 : 1;
            }
            said.append(' ').append(face.getSlots()).append(" slots, ").append(takes).append(" take ore, ").append(gives).append(" give");
        }
        return said.toString();
    }

    // ------------------------------------------------------------------ other mods' pipes on our faces

    /**
     * Another mod's pipes on a multiblock of ours, laid as a player lays them: a Resonance Crusher of the
     * smallest size, a Pipez item pipe and a barrel of raw iron at its input hatch, a pipe and a barrel at its
     * output hatch, and an energy pipe to a creative Powah cell at its energy hatch. Each pipe pulls out of its
     * barrel, its hatch or its cell (the wrench's setting); nothing of ours moves on its own. The dust arrives in
     * its barrel, no ore is carried past the machine and nothing lands on the floor.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = TOWER, timeoutTicks = 900)
    public static void aCrusherIsFedPoweredAndEmptiedByPipezPipesOnItsHatches(GameTestHelper helper) {
        MultiblockRigs.Fork fork = MultiblockRigs.Fork.at(new BlockPos(2, 2, 2));
        BlockPos into = fork.itemIn().west();
        BlockPos in = into.above();
        BlockPos from = fork.itemOut().east();
        BlockPos out = from.below();
        BlockPos power = fork.power().south();
        BlockPos cell = power.south();
        helper.startSequence()
                .thenExecute(() -> {
                    aProfileCacheAsOnARealServer(helper.getLevel().getServer());
                    ServerPlayer player = aPlayerWhoCanBeToldThings(helper);
                    Block itemPipe = block("pipez:item_pipe");
                    Block energyPipe = block("pipez:energy_pipe");
                    Block creative = block("powah:energy_cell_creative");
                    helper.setBlock(out, Blocks.BARREL);
                    fork.build(helper, MachineTier.NONE);
                    click(helper, player, new ItemStack(itemPipe), fork.itemOut(), Direction.EAST, true);
                    click(helper, player, new ItemStack(itemPipe), fork.itemIn(), Direction.WEST, true);
                    click(helper, player, new ItemStack(Blocks.BARREL), into, Direction.UP, true);
                    click(helper, player, new ItemStack(energyPipe), fork.power(), Direction.SOUTH, true);
                    click(helper, player, new ItemStack(creative), power, Direction.SOUTH, true);
                    assertStands(helper, from, itemPipe);
                    assertStands(helper, into, itemPipe);
                    assertStands(helper, in, Blocks.BARREL);
                    assertStands(helper, power, energyPipe);
                    assertStands(helper, cell, creative);
                    pipezPullsFrom(helper, from, Direction.WEST, Direction.DOWN);
                    pipezPullsFrom(helper, into, Direction.UP, Direction.EAST);
                    pipezPullsFrom(helper, power, Direction.SOUTH, Direction.NORTH);
                    if (!(helper.getBlockEntity(in) instanceof Container ore)) {
                        throw new GameTestAssertException("the rig: no barrel at " + in);
                    }
                    ore.setItem(0, new ItemStack(Items.RAW_IRON, 64));
                })
                .thenWaitUntil(() -> helper.assertTrue(LogicPadTests.count(helper, out, ModItems.IRON_DUST.get()) >= 2,
                        "iron dust arrives in the barrel behind the output hatch"))
                .thenExecute(() -> {
                    int oreLeft = LogicPadTests.count(helper, in, Items.RAW_IRON);
                    int dust = LogicPadTests.count(helper, out, ModItems.IRON_DUST.get());
                    LOGGER.info("[compat] pipez on the crusher: {} ore left, {} dust made", oreLeft, dust);
                    helper.assertTrue(oreLeft < 64, "the pipe took ore out of its barrel");
                    helper.assertValueEqual(LogicPadTests.count(helper, out, Items.RAW_IRON), 0,
                            "no ore is pulled out of the output hatch");
                    helper.assertValueEqual(LogicPadTests.count(helper, in, ModItems.IRON_DUST.get()), 0,
                            "and no dust goes back to the ore");
                    helper.assertValueEqual(onTheFloor(helper, Items.RAW_IRON) + onTheFloor(helper, ModItems.IRON_DUST.get()), 0,
                            "none of it on the floor");
                })
                .thenSucceed();
    }

    /**
     * The Pipez rig again through an XNet network, set up by the commands its controller's window
     * sends: a connector at each hatch of a Resonance Crusher, a barrel of raw iron on the first
     * and one for the dust under the second, cables from both to the connector at the power
     * hatch, the controller beside that one, and a creative Powah cell on the controller and
     * beside a connector of its own. Three channels, each made, given
     * its two connectors and switched on: ore out of its barrel into the input hatch, the
     * cell's power into the energy hatch, dust out of the output hatch into the barrel
     * below. Nothing of ours moves on its own. The
     * dust arrives in its barrel, no ore is carried past the machine and nothing lands on
     * the floor. A pad stands on the cell's connector, and the row says whether the
     * controller lists it among the blocks it can serve (2026-12-18: it does). Nothing is
     * moved through that pad here.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = TOWER, timeoutTicks = 1200)
    public static void aCrusherIsFedPoweredAndEmptiedByAnXNetControllersChannels(GameTestHelper helper) {
        MultiblockRigs.Fork fork = MultiblockRigs.Fork.at(new BlockPos(2, 2, 2));
        BlockPos into = fork.itemIn().west();
        BlockPos in = into.above();
        BlockPos from = fork.itemOut().east();
        BlockPos out = from.below();
        BlockPos power = fork.power().south();
        BlockPos feed = power.above();
        BlockPos controller = power.south();
        BlockPos cell = controller.above();
        BlockPos pad = feed.above();
        boolean[] padOffered = new boolean[1];
        int[] offered = new int[1];
        helper.startSequence()
                .thenExecute(() -> {
                    aProfileCacheAsOnARealServer(helper.getLevel().getServer());
                    ServerPlayer player = aPlayerWhoCanBeToldThings(helper);
                    // One block for every colour; the colour is the item's.
                    Block connector = block("xnet:connector");
                    Block cable = block("xnet:netcable");
                    Block brain = block("xnet:controller");
                    Item blueConnector = item("xnet:connector_blue");
                    Item blueCable = item("xnet:netcable_blue");
                    Block creative = block("powah:energy_cell_creative");
                    helper.setBlock(out, Blocks.BARREL);
                    fork.build(helper, MachineTier.NONE);
                    click(helper, player, new ItemStack(blueConnector), fork.itemOut(), Direction.EAST, true);
                    click(helper, player, new ItemStack(blueConnector), fork.itemIn(), Direction.WEST, true);
                    click(helper, player, new ItemStack(Blocks.BARREL), into, Direction.UP, true);
                    click(helper, player, new ItemStack(blueConnector), fork.power(), Direction.SOUTH, true);
                    click(helper, player, new ItemStack(blueConnector), power, Direction.UP, true);
                    for (BlockPos end : List.of(into, from)) {
                        click(helper, player, new ItemStack(blueCable), end, Direction.SOUTH, true);
                        click(helper, player, new ItemStack(blueCable), end.south(), end == into ? Direction.EAST : Direction.WEST, true);
                        assertStands(helper, end, connector);
                        assertStands(helper, end.south(), cable);
                        assertStands(helper, end.south().relative(end == into ? Direction.EAST : Direction.WEST), cable);
                    }
                    click(helper, player, new ItemStack(blueCable), from.south().west(), Direction.WEST, true);
                    assertStands(helper, from.south().west(2), cable);
                    click(helper, player, new ItemStack(blueCable), power.below(2), Direction.UP, true);
                    assertStands(helper, power.below(), cable);
                    click(helper, player, new ItemStack(brain), power, Direction.SOUTH, true);
                    click(helper, player, new ItemStack(creative), controller, Direction.UP, true);
                    assertStands(helper, in, Blocks.BARREL);
                    assertStands(helper, power, connector);
                    assertStands(helper, feed, connector);
                    assertStands(helper, controller, brain);
                    assertStands(helper, cell, creative);
                    LogicPadTests.pad(helper, pad, Direction.DOWN);
                    if (!(helper.getBlockEntity(in) instanceof Container ore)) {
                        throw new GameTestAssertException("the rig: no barrel at " + in);
                    }
                    ore.setItem(0, new ItemStack(Items.RAW_IRON, 64));

                    Object index = ae2Field(XNET_CONTROLLER, "PARAM_INDEX");
                    Object type = ae2Field(XNET_CONTROLLER, "PARAM_TYPE");
                    Object channel = ae2Field(XNET_CONTROLLER, "PARAM_CHANNEL");
                    int extract = 1;
                    int insert = 0;
                    int aStack = 1;
                    xnet(helper, player, controller, "controller.createChannel", index, 0, type, "xnet.item");
                    xnetConnector(helper, player, controller, 0, in, Direction.DOWN, xnetItems("mode", extract, "stack", aStack, "speed", "20"));
                    xnetConnector(helper, player, controller, 0, fork.itemIn(), Direction.WEST, xnetItems("mode", insert, "stack", aStack, "speed", "20"));
                    xnet(helper, player, controller, "controller.updateChannel", channel, 0, "enabled", true, "name", "ore");
                    xnet(helper, player, controller, "controller.createChannel", index, 1, type, "xnet.energy");
                    xnetConnector(helper, player, controller, 1, cell, Direction.NORTH, "mode", extract);
                    xnetConnector(helper, player, controller, 1, fork.power(), Direction.SOUTH, "mode", insert);
                    xnet(helper, player, controller, "controller.updateChannel", channel, 1, "enabled", true, "name", "power");
                    xnet(helper, player, controller, "controller.createChannel", index, 2, type, "xnet.item");
                    xnetConnector(helper, player, controller, 2, fork.itemOut(), Direction.EAST, xnetItems("mode", extract, "stack", aStack, "speed", "20"));
                    xnetConnector(helper, player, controller, 2, out, Direction.UP, xnetItems("mode", insert, "stack", aStack, "speed", "20"));
                    xnet(helper, player, controller, "controller.updateChannel", channel, 2, "enabled", true, "name", "dust");

                    List<?> listed = (List<?>) call(XNET_CONTROLLER, helper.getBlockEntity(controller), "getConnectedBlockPositions");
                    helper.assertTrue(listed != null && listed.contains(make(XNET_SIDED_POS, helper.absolutePos(fork.itemIn()), Direction.WEST)),
                            "the rig: the XNet controller offers the input hatch, as its window would: " + listed);
                    offered[0] = listed.size();
                    padOffered[0] = listed.contains(make(XNET_SIDED_POS, helper.absolutePos(pad), Direction.DOWN));
                })
                .thenWaitUntil(() -> {
                    helper.assertTrue(energyHeld(helper, controller) > 0, "the rig: the creative cell charges the XNet controller");
                    helper.assertTrue(energyHeld(helper, fork.power()) > 0, "the XNet energy channel charges the crusher through its hatch");
                })
                .thenWaitUntil(() -> helper.assertTrue(LogicPadTests.count(helper, out, ModItems.IRON_DUST.get()) >= 2,
                        "iron dust arrives in the barrel behind the output hatch"))
                .thenExecute(() -> {
                    int oreLeft = LogicPadTests.count(helper, in, Items.RAW_IRON);
                    int dust = LogicPadTests.count(helper, out, ModItems.IRON_DUST.get());
                    LOGGER.info("[compat] xnet on the crusher: {} ore left, {} dust made, {} FE in the crusher;"
                                    + " the controller offers {} faces, the pad on a connector among them: {}",
                            oreLeft, dust, energyHeld(helper, fork.power()), offered[0], padOffered[0]);
                    helper.assertTrue(oreLeft < 64, "the ore channel took ore out of its barrel");
                    helper.assertValueEqual(LogicPadTests.count(helper, out, Items.RAW_IRON), 0,
                            "no ore is pulled out of the output hatch");
                    helper.assertValueEqual(LogicPadTests.count(helper, in, ModItems.IRON_DUST.get()), 0,
                            "and no dust goes back to the ore");
                    helper.assertValueEqual(onTheFloor(helper, Items.RAW_IRON) + onTheFloor(helper, ModItems.IRON_DUST.get()), 0,
                            "none of it on the floor");
                })
                .thenSucceed();
    }

    /**
     * A Pipez fluid pipe between two of our hatches standing on their own: one that gives, placed
     * carrying four buckets of water as it left the world, and one that takes. The pipe pulls out
     * of the giving hatch's face and fills the taking one, and every millibucket arrives.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aPipezFluidPipeEmptiesOneOfOurHatchesIntoAnother(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1, 1, 2);
        BlockPos giving = floor.above();
        BlockPos pipe = giving.east();
        BlockPos taking = pipe.east();
        int water = 4_000;
        helper.startSequence()
                .thenExecute(() -> {
                    aProfileCacheAsOnARealServer(helper.getLevel().getServer());
                    ServerPlayer player = aPlayerWhoCanBeToldThings(helper);
                    Block fluidPipe = block("pipez:fluid_pipe");
                    ItemStack full = new ItemStack(ModBlocks.FLUID_OUTPUT_HATCH.get());
                    full.set(ModDataComponents.FLUIDS.get(),
                            List.of(SimpleFluidContent.copyOf(new FluidStack(Fluids.WATER, water))));
                    click(helper, player, full, floor, Direction.UP, true);
                    click(helper, player, new ItemStack(fluidPipe), giving, Direction.EAST, true);
                    click(helper, player, new ItemStack(ModBlocks.FLUID_INPUT_HATCH.get()), pipe, Direction.EAST, true);
                    assertStands(helper, giving, ModBlocks.FLUID_OUTPUT_HATCH.get());
                    assertStands(helper, pipe, fluidPipe);
                    assertStands(helper, taking, ModBlocks.FLUID_INPUT_HATCH.get());
                    helper.assertValueEqual(fluidInside(helper, giving, Fluids.WATER), (long) water,
                            "the rig: the hatch is placed holding the water its item carried");
                    pipezPullsFrom(helper, pipe, Direction.WEST, Direction.EAST);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(fluidInside(helper, taking, Fluids.WATER), (long) water,
                        "all the water arrives in the hatch that takes"))
                .thenExecute(() -> helper.assertValueEqual(fluidInside(helper, giving, Fluids.WATER), 0L,
                        "and the hatch that gives is empty"))
                .thenSucceed();
    }

    /**
     * The Pipez rig again with Mekanism's transmitters: a barrel, a basic logistical transporter,
     * a Resonance Crusher, a transporter and a barrel of raw iron, stacked, and beside the crusher
     * a basic universal cable to a creative Powah cell. Each transmitter pulls out of the block
     * above it or beside it (the configurator's crouch-click on that side); the crusher keeps its
     * hatches as they ship and nothing of ours moves on its own. The dust arrives in its
     * barrel, no ore is carried past the machine and nothing lands on the floor.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = TOWER, timeoutTicks = 1200)
    public static void aCrusherIsFedPoweredAndEmptiedByMekanismTransmittersOnItsHatches(GameTestHelper helper) {
        MultiblockRigs.Fork fork = MultiblockRigs.Fork.at(new BlockPos(2, 2, 2));
        BlockPos into = fork.itemIn().west();
        BlockPos in = into.above();
        BlockPos from = fork.itemOut().east();
        BlockPos out = from.below();
        BlockPos power = fork.power().south();
        BlockPos cell = power.south();
        helper.startSequence()
                .thenExecute(() -> {
                    aProfileCacheAsOnARealServer(helper.getLevel().getServer());
                    ServerPlayer player = aPlayerWhoCanBeToldThings(helper);
                    Block transporter = block("mekanism:basic_logistical_transporter");
                    Block cable = block("mekanism:basic_universal_cable");
                    Block creative = block("powah:energy_cell_creative");
                    helper.setBlock(out, Blocks.BARREL);
                    fork.build(helper, MachineTier.NONE);
                    click(helper, player, new ItemStack(transporter), fork.itemOut(), Direction.EAST, true);
                    click(helper, player, new ItemStack(transporter), fork.itemIn(), Direction.WEST, true);
                    click(helper, player, new ItemStack(Blocks.BARREL), into, Direction.UP, true);
                    click(helper, player, new ItemStack(cable), fork.power(), Direction.SOUTH, true);
                    click(helper, player, new ItemStack(creative), power, Direction.SOUTH, true);
                    assertStands(helper, from, transporter);
                    assertStands(helper, into, transporter);
                    assertStands(helper, in, Blocks.BARREL);
                    assertStands(helper, power, cable);
                    assertStands(helper, cell, creative);
                    mekanismPullsFrom(helper, from, Direction.WEST, Direction.DOWN);
                    mekanismPullsFrom(helper, into, Direction.UP, Direction.EAST);
                    mekanismPullsFrom(helper, power, Direction.SOUTH, Direction.NORTH);
                    if (!(helper.getBlockEntity(in) instanceof Container ore)) {
                        throw new GameTestAssertException("the rig: no barrel at " + in);
                    }
                    ore.setItem(0, new ItemStack(Items.RAW_IRON, 64));
                })
                .thenWaitUntil(() -> helper.assertTrue(LogicPadTests.count(helper, out, ModItems.IRON_DUST.get()) >= 2,
                        "iron dust arrives in the barrel behind the output hatch"))
                .thenExecute(() -> {
                    int oreLeft = LogicPadTests.count(helper, in, Items.RAW_IRON);
                    int dust = LogicPadTests.count(helper, out, ModItems.IRON_DUST.get());
                    LOGGER.info("[compat] mekanism on the crusher: {} ore left, {} dust made", oreLeft, dust);
                    helper.assertTrue(oreLeft < 64, "the transporter took ore out of its barrel");
                    helper.assertValueEqual(LogicPadTests.count(helper, out, Items.RAW_IRON), 0,
                            "no ore is pulled out of the output hatch");
                    helper.assertValueEqual(LogicPadTests.count(helper, in, ModItems.IRON_DUST.get()), 0,
                            "and no dust goes back to the ore");
                    helper.assertValueEqual(onTheFloor(helper, Items.RAW_IRON) + onTheFloor(helper, ModItems.IRON_DUST.get()), 0,
                            "none of it on the floor");
                })
                .thenSucceed();
    }

    /**
     * A basic mechanical pipe between two of our hatches standing on their own, as the Pipez rig
     * lays it: one that gives, placed carrying four buckets of water, and one that takes. The pipe
     * pulls out of the giving hatch's face and every millibucket arrives in the other.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aMekanismPipeEmptiesOneOfOurHatchesIntoAnother(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1, 1, 2);
        BlockPos giving = floor.above();
        BlockPos pipe = giving.east();
        BlockPos taking = pipe.east();
        int water = 4_000;
        helper.startSequence()
                .thenExecute(() -> {
                    aProfileCacheAsOnARealServer(helper.getLevel().getServer());
                    ServerPlayer player = aPlayerWhoCanBeToldThings(helper);
                    Block fluidPipe = block("mekanism:basic_mechanical_pipe");
                    ItemStack full = new ItemStack(ModBlocks.FLUID_OUTPUT_HATCH.get());
                    full.set(ModDataComponents.FLUIDS.get(),
                            List.of(SimpleFluidContent.copyOf(new FluidStack(Fluids.WATER, water))));
                    click(helper, player, full, floor, Direction.UP, true);
                    click(helper, player, new ItemStack(fluidPipe), giving, Direction.EAST, true);
                    click(helper, player, new ItemStack(ModBlocks.FLUID_INPUT_HATCH.get()), pipe, Direction.EAST, true);
                    assertStands(helper, giving, ModBlocks.FLUID_OUTPUT_HATCH.get());
                    assertStands(helper, pipe, fluidPipe);
                    assertStands(helper, taking, ModBlocks.FLUID_INPUT_HATCH.get());
                    helper.assertValueEqual(fluidInside(helper, giving, Fluids.WATER), (long) water,
                            "the rig: the hatch is placed holding the water its item carried");
                    mekanismPullsFrom(helper, pipe, Direction.WEST, Direction.EAST);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(fluidInside(helper, taking, Fluids.WATER), (long) water,
                        "all the water arrives in the hatch that takes"))
                .thenExecute(() -> helper.assertValueEqual(fluidInside(helper, giving, Fluids.WATER), 0L,
                        "and the hatch that gives is empty"))
                .thenSucceed();
    }

    /**
     * Power out of ours into Mekanism's cable, set up as it ships: a creative Powah cell, a Surge
     * Bank (it pulls on every face but its front and pushes out of the front from the first
     * tick), a basic universal cable at that front and a Mekanism energy cube behind it, its back
     * to the cable (a cube takes on every face but its front). Nobody sets anything: the cube
     * fills through the cable, as fast as the same cable and cube fill from the creative cell
     * pushing into the cable itself (Powah's cell pushes out of every side every tick), two rows
     * along. The bank's pass gave the cable a tenth of that before its front was served every
     * tick (330 of 3,200 FE/t, 2026-12-12; {@code PerTickStoreTests}).
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aSurgeBankPushesIntoAMekanismCableAndItReachesACube(GameTestHelper helper) {
        BlockPos floor = new BlockPos(0, 1, 2);
        BlockPos cell = floor.above();
        BlockPos bank = cell.east();
        BlockPos cable = bank.east();
        BlockPos cube = cable.east();
        BlockPos plainFloor = new BlockPos(0, 1, 0);
        BlockPos plainCell = plainFloor.above();
        BlockPos plainCable = plainCell.east();
        BlockPos plainCube = plainCable.east();
        int window = 100;
        long[] mark = new long[2];
        helper.startSequence()
                .thenExecute(() -> {
                    aProfileCacheAsOnARealServer(helper.getLevel().getServer());
                    ServerPlayer player = aPlayerWhoCanBeToldThings(helper);
                    Block creative = block("powah:energy_cell_creative");
                    Block universal = block("mekanism:basic_universal_cable");
                    Block energyCube = block("mekanism:basic_energy_cube");
                    click(helper, player, new ItemStack(creative), floor, Direction.UP, true);
                    click(helper, player, new ItemStack(ModBlocks.SURGE_BANK.get()), cell, Direction.EAST, true);
                    click(helper, player, new ItemStack(universal), bank, Direction.EAST, true);
                    click(helper, player, new ItemStack(energyCube), cable, Direction.EAST, true);
                    click(helper, player, new ItemStack(creative), plainFloor, Direction.UP, true);
                    click(helper, player, new ItemStack(universal), plainCell, Direction.EAST, true);
                    click(helper, player, new ItemStack(energyCube), plainCable, Direction.EAST, true);
                    assertStands(helper, cell, creative);
                    assertStands(helper, bank, ModBlocks.SURGE_BANK.get());
                    assertStands(helper, cable, universal);
                    assertStands(helper, cube, energyCube);
                    assertStands(helper, plainCell, creative);
                    assertStands(helper, plainCable, universal);
                    assertStands(helper, plainCube, energyCube);
                    helper.assertValueEqual(helper.getBlockState(bank).getValue(MachineBlock.FACING), Direction.EAST,
                            "the rig: the bank's front is at the cable");
                })
                .thenWaitUntil(() -> {
                    helper.assertTrue(energyHeld(helper, cube) > 0, "the cube fills through the cable from the bank");
                    helper.assertTrue(energyHeld(helper, plainCube) > 0,
                            "the rig: the cube fills through the cable from the creative cell alone");
                })
                // The bank is placed empty: its first pass can run out of power before the cable
                // stops taking, and then its door is found by the pass after. Read the line running.
                .thenIdle(40)
                .thenExecute(() -> {
                    mark[0] = energyHeld(helper, cube);
                    mark[1] = energyHeld(helper, plainCube);
                })
                .thenIdle(window)
                .thenExecute(() -> {
                    long ours = (energyHeld(helper, cube) - mark[0]) / window;
                    long plain = (energyHeld(helper, plainCube) - mark[1]) / window;
                    LOGGER.info("[compat] mekanism cable into a basic cube: {} FE/t from a surge bank, {} FE/t from the cable's own feed",
                            ours, plain);
                    helper.assertTrue(plain > 0, "the rig: the creative cell's line moves nothing");
                    helper.assertTrue(ours >= PipeBenchmark.HELD * plain, String.format(Locale.ROOT,
                            "the cube fills through the cable from the bank at %d FE/t, where the same cable and cube "
                                    + "carry %d FE/t: the bank's pass is the cap", ours, plain));
                })
                .thenSucceed();
    }

    /**
     * Flux Networks, the pack's wireless power, with ours at both ends: a Surge Bank fed by a
     * creative Powah cell pushes out of its front into a Flux Plug, and a Flux Point on the same
     * network fills a second Surge Bank through that bank's back. Beside it the same plug, point
     * and bank fed by the creative cell alone. Ours carries what the plain line carries: the
     * plug takes a pass whole into its buffer (its limit is 800,000 FE a tick as the pack ships
     * it), and the point gives the bank its face rate every tick, so both lines carry a bank's
     * face rate. The networks are made and the devices joined with the calls Flux's own window
     * makes; nothing of ours is set.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aSurgeBankFeedsAFluxNetworkAndAFluxPointFillsABank(GameTestHelper helper) {
        BlockPos plainCell = new BlockPos(0, 2, 0);
        BlockPos plainPlug = plainCell.east();
        BlockPos cell = new BlockPos(0, 2, 2);
        BlockPos bank = cell.east();
        BlockPos plug = bank.east();
        BlockPos point = new BlockPos(0, 2, 4);
        BlockPos sink = point.east();
        BlockPos plainPoint = new BlockPos(3, 2, 4);
        BlockPos plainSink = plainPoint.east();
        int window = 100;
        long[] mark = new long[2];
        helper.startSequence()
                .thenExecute(() -> {
                    aProfileCacheAsOnARealServer(helper.getLevel().getServer());
                    ServerPlayer player = aPlayerWhoCanBeToldThings(helper);
                    Block creative = block("powah:energy_cell_creative");
                    Block fluxPlug = block("fluxnetworks:flux_plug");
                    Block fluxPoint = block("fluxnetworks:flux_point");
                    Block surgeBank = ModBlocks.SURGE_BANK.get();
                    click(helper, player, new ItemStack(creative), plainCell.below(), Direction.UP, true);
                    click(helper, player, new ItemStack(fluxPlug), plainCell, Direction.EAST, true);
                    click(helper, player, new ItemStack(creative), cell.below(), Direction.UP, true);
                    click(helper, player, new ItemStack(surgeBank), cell, Direction.EAST, true);
                    click(helper, player, new ItemStack(fluxPlug), bank, Direction.EAST, true);
                    click(helper, player, new ItemStack(fluxPoint), point.below(), Direction.UP, true);
                    click(helper, player, new ItemStack(surgeBank), point, Direction.EAST, true);
                    click(helper, player, new ItemStack(fluxPoint), plainPoint.below(), Direction.UP, true);
                    click(helper, player, new ItemStack(surgeBank), plainPoint, Direction.EAST, true);
                    assertStands(helper, plainPlug, fluxPlug);
                    assertStands(helper, bank, surgeBank);
                    assertStands(helper, plug, fluxPlug);
                    assertStands(helper, point, fluxPoint);
                    assertStands(helper, sink, surgeBank);
                    assertStands(helper, plainPoint, fluxPoint);
                    assertStands(helper, plainSink, surgeBank);
                    helper.assertValueEqual(helper.getBlockState(bank).getValue(MachineBlock.FACING), Direction.EAST,
                            "the rig: the bank's front is at the plug");
                    helper.assertValueEqual(helper.getBlockState(sink).getValue(MachineBlock.FACING), Direction.EAST,
                            "the rig: the sink's back is at the point");
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    ServerPlayer owner = aPlayerWhoCanBeToldThings(helper);
                    Object ours = aFluxNetwork(owner, "ours");
                    Object plain = aFluxNetwork(owner, "plain");
                    joinFlux(helper, plug, ours);
                    joinFlux(helper, point, ours);
                    joinFlux(helper, plainPlug, plain);
                    joinFlux(helper, plainPoint, plain);
                })
                .thenWaitUntil(() -> {
                    helper.assertTrue(energyHeld(helper, sink) > 0, "the bank behind the point fills from the bank before the plug");
                    helper.assertTrue(energyHeld(helper, plainSink) > 0,
                            "the rig: the bank behind the plain point fills from the creative cell alone");
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    mark[0] = energyHeld(helper, sink);
                    mark[1] = energyHeld(helper, plainSink);
                })
                .thenIdle(window)
                .thenExecute(() -> {
                    long ours = (energyHeld(helper, sink) - mark[0]) / window;
                    long plain = (energyHeld(helper, plainSink) - mark[1]) / window;
                    int faceRate = Math.min(
                            ((MachineBlockEntity) helper.getBlockEntity(bank)).energyStorage().getMaxExtract(),
                            ((MachineBlockEntity) helper.getBlockEntity(sink)).energyStorage().getMaxReceive());
                    LOGGER.info("[compat] flux networks, a surge bank into a plug and a point into a bank: {} FE/t, the creative cell's line {} FE/t, a bank's face {} FE/t",
                            ours, plain, faceRate);
                    helper.assertTrue(plain > 0, "the rig: the creative cell's line moves nothing");
                    helper.assertTrue(ours >= PipeBenchmark.HELD * plain, String.format(Locale.ROOT,
                            "the bank behind the point fills at %d FE/t through a plug the other bank pushes into, where the "
                                    + "creative cell's line carries %d FE/t", ours, plain));
                    helper.assertTrue(ours >= PipeBenchmark.HELD * faceRate, String.format(Locale.ROOT,
                            "the bank behind the point fills at %d FE/t, where a bank's face moves %d FE/t", ours, faceRate));
                })
                .thenSucceed();
    }

    /**
     * LaserIO, the pack's laser logistics, with ours at both ends: a Surge Bank fed by a creative
     * Powah cell has its front at a laser node whose side toward it holds an energy card set to
     * extract, and a second node, linked to the first, holds one set to insert on its side toward a
     * second Surge Bank's back. Beside it the same two nodes and cards between the creative cell
     * and a bank, so the line's own rate is read beside ours. An energy card moves up to LaserIO's
     * {@code max_fe_tick} (1,000,000 as the pack ships it) every tick, so both lines carry a bank's
     * face rate. The nodes are linked and the cards put in with the calls LaserIO's wrench and node
     * window make; nothing of ours is set.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aSurgeBankFeedsALaserNodeAndALinkedNodeFillsABank(GameTestHelper helper) {
        BlockPos plainCell = new BlockPos(0, 2, 0);
        BlockPos plainFrom = plainCell.east();
        BlockPos plainTo = new BlockPos(3, 2, 0);
        BlockPos plainSink = plainTo.east();
        BlockPos cell = new BlockPos(0, 2, 2);
        BlockPos bank = cell.east();
        BlockPos from = bank.east();
        BlockPos to = new BlockPos(3, 2, 4);
        BlockPos sink = to.east();
        int window = 100;
        long[] mark = new long[2];
        helper.startSequence()
                .thenExecute(() -> {
                    ServerPlayer player = aPlayerWhoCanBeToldThings(helper);
                    Block creative = block("powah:energy_cell_creative");
                    Block node = block("laserio:laser_node");
                    Block surgeBank = ModBlocks.SURGE_BANK.get();
                    click(helper, player, new ItemStack(creative), plainCell.below(), Direction.UP, true);
                    click(helper, player, new ItemStack(node), plainCell, Direction.EAST, true);
                    click(helper, player, new ItemStack(node), plainTo.below(), Direction.UP, true);
                    click(helper, player, new ItemStack(surgeBank), plainTo, Direction.EAST, true);
                    click(helper, player, new ItemStack(creative), cell.below(), Direction.UP, true);
                    click(helper, player, new ItemStack(surgeBank), cell, Direction.EAST, true);
                    click(helper, player, new ItemStack(node), bank, Direction.EAST, true);
                    click(helper, player, new ItemStack(node), to.below(), Direction.UP, true);
                    click(helper, player, new ItemStack(surgeBank), to, Direction.EAST, true);
                    assertStands(helper, plainFrom, node);
                    assertStands(helper, plainTo, node);
                    assertStands(helper, plainSink, surgeBank);
                    assertStands(helper, bank, surgeBank);
                    assertStands(helper, from, node);
                    assertStands(helper, to, node);
                    assertStands(helper, sink, surgeBank);
                    helper.assertValueEqual(helper.getBlockState(bank).getValue(MachineBlock.FACING), Direction.EAST,
                            "the rig: the bank's front is at the first node");
                    helper.assertValueEqual(helper.getBlockState(sink).getValue(MachineBlock.FACING), Direction.EAST,
                            "the rig: the sink's back is at the second node");
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    linkLasers(helper, plainFrom, plainTo);
                    linkLasers(helper, from, to);
                    laserCard(helper, plainFrom, Direction.WEST, "laserio:card_energy", LASER_EXTRACT);
                    laserCard(helper, plainTo, Direction.EAST, "laserio:card_energy", LASER_INSERT);
                    laserCard(helper, from, Direction.WEST, "laserio:card_energy", LASER_EXTRACT);
                    laserCard(helper, to, Direction.EAST, "laserio:card_energy", LASER_INSERT);
                })
                .thenWaitUntil(() -> {
                    helper.assertTrue(energyHeld(helper, sink) > 0, "the bank behind the second node fills from the bank before the first");
                    helper.assertTrue(energyHeld(helper, plainSink) > 0,
                            "the rig: the bank behind the plain line's second node fills from the creative cell alone");
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    mark[0] = energyHeld(helper, sink);
                    mark[1] = energyHeld(helper, plainSink);
                })
                .thenIdle(window)
                .thenExecute(() -> {
                    long ours = (energyHeld(helper, sink) - mark[0]) / window;
                    long plain = (energyHeld(helper, plainSink) - mark[1]) / window;
                    int faceRate = Math.min(
                            ((MachineBlockEntity) helper.getBlockEntity(bank)).energyStorage().getMaxExtract(),
                            ((MachineBlockEntity) helper.getBlockEntity(sink)).energyStorage().getMaxReceive());
                    LOGGER.info("[compat] laserio, a surge bank into a node and a linked node into a bank: {} FE/t, the creative cell's line {} FE/t, a bank's face {} FE/t",
                            ours, plain, faceRate);
                    helper.assertTrue(plain > 0, "the rig: the creative cell's line moves nothing");
                    helper.assertTrue(ours >= PipeBenchmark.HELD * plain, String.format(Locale.ROOT,
                            "the bank behind the second node fills at %d FE/t out of the bank before the first, where the "
                                    + "creative cell's line carries %d FE/t", ours, plain));
                    helper.assertTrue(ours >= PipeBenchmark.HELD * faceRate, String.format(Locale.ROOT,
                            "the bank behind the second node fills at %d FE/t, where a bank's face moves %d FE/t", ours, faceRate));
                })
                .thenSucceed();
    }

    /**
     * Super Factory Manager, the pack's programmable logistics, as a player first writes it: a
     * manager with a line of its cables, and beside the cables a barrel of raw iron, the three
     * hatches of a Resonance Crusher, a barrel for the dust, a creative Powah cell, a fluid output
     * hatch placed carrying four buckets of water and a fluid input hatch. The program names no side,
     * so SFM asks every block with none: ore into one hatch and the results out of another every 20
     * ticks, the water across every 20 ticks, power into the third every tick (the pack's SFM runs a
     * trigger that fast only when it moves energy alone). So the dust arrives, no ore is carried past the crusher, every
     * millibucket arrives and nothing lands on the floor. The labels and the program go onto the
     * disk as the label gun and the disk's editor put them there; nothing of ours is set.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = TOWER, timeoutTicks = 1200)
    public static void aSuperFactoryManagerFeedsPowersAndEmptiesACrusherAndAHatch(GameTestHelper helper) {
        BlockPos manager = new BlockPos(0, 2, 1);
        MultiblockRigs.Fork fork = MultiblockRigs.Fork.at(new BlockPos(2, 2, 2));
        BlockPos ore = new BlockPos(2, 2, 0);
        BlockPos dust = new BlockPos(4, 2, 0);
        BlockPos cell = new BlockPos(1, 2, 0);
        BlockPos giving = new BlockPos(3, 2, 0);
        BlockPos taking = new BlockPos(4, 2, 2);
        int water = 4_000;
        String program = String.join("\n",
                "NAME \"actual generators\"",
                "EVERY 20 TICKS DO",
                "    INPUT FROM ore",
                "    OUTPUT TO ore_hatch",
                "END",
                "EVERY 20 TICKS DO",
                "    INPUT FROM dust_hatch",
                "    OUTPUT TO dust",
                "END",
                "EVERY 20 TICKS DO",
                "    INPUT fluid:: FROM giving",
                "    OUTPUT fluid:: TO taking",
                "END",
                "EVERY TICK DO",
                "    INPUT fe:: FROM cell",
                "    OUTPUT fe:: TO power_hatch",
                "END");
        helper.startSequence()
                .thenExecute(() -> {
                    aProfileCacheAsOnARealServer(helper.getLevel().getServer());
                    ServerPlayer player = aPlayerWhoCanBeToldThings(helper);
                    Block managerBlock = block("sfm:manager");
                    Block cable = block("sfm:cable");
                    Block creative = block("powah:energy_cell_creative");
                    click(helper, player, new ItemStack(managerBlock), manager.below(), Direction.UP, true);
                    for (int x = 1; x <= 4; x++) {
                        click(helper, player, new ItemStack(cable), new BlockPos(x, 1, 1), Direction.UP, true);
                    }
                    for (BlockPos up = fork.itemOut().north(); up.getY() < fork.power().getY(); up = up.above()) {
                        click(helper, player, new ItemStack(cable), up, Direction.UP, true);
                        assertStands(helper, up.above(), cable);
                    }
                    click(helper, player, new ItemStack(Blocks.BARREL), ore.below(), Direction.UP, true);
                    fork.build(helper, MachineTier.NONE);
                    click(helper, player, new ItemStack(Blocks.BARREL), dust.below(), Direction.UP, true);
                    click(helper, player, new ItemStack(creative), cell.below(), Direction.UP, true);
                    ItemStack full = new ItemStack(ModBlocks.FLUID_OUTPUT_HATCH.get());
                    full.set(ModDataComponents.FLUIDS.get(),
                            List.of(SimpleFluidContent.copyOf(new FluidStack(Fluids.WATER, water))));
                    click(helper, player, full, giving.below(), Direction.UP, true);
                    click(helper, player, new ItemStack(ModBlocks.FLUID_INPUT_HATCH.get()), taking.below(), Direction.UP, true);
                    assertStands(helper, manager, managerBlock);
                    for (int x = 1; x <= 4; x++) {
                        assertStands(helper, new BlockPos(x, 2, 1), cable);
                    }
                    assertStands(helper, ore, Blocks.BARREL);
                    assertStands(helper, dust, Blocks.BARREL);
                    assertStands(helper, cell, creative);
                    assertStands(helper, giving, ModBlocks.FLUID_OUTPUT_HATCH.get());
                    assertStands(helper, taking, ModBlocks.FLUID_INPUT_HATCH.get());
                    helper.assertValueEqual(fluidInside(helper, giving, Fluids.WATER), (long) water,
                            "the rig: the hatch is placed holding the water its item carried");
                    if (!(helper.getBlockEntity(ore) instanceof Container barrel)) {
                        throw new GameTestAssertException("the rig: no barrel at " + ore);
                    }
                    barrel.setItem(0, new ItemStack(Items.RAW_IRON, 64));
                    ItemStack disk = new ItemStack(item("sfm:disk"));
                    Object labels = call(SFM_LABELS, null, "empty");
                    for (Map.Entry<String, BlockPos> label : Map.of("ore", ore, "ore_hatch", fork.itemIn(), "dust_hatch", fork.itemOut(),
                            "power_hatch", fork.power(), "dust", dust, "cell", cell, "giving", giving, "taking", taking).entrySet()) {
                        call(SFM_LABELS, labels, "add", label.getKey(), helper.absolutePos(label.getValue()));
                    }
                    call(SFM_LABELS, labels, "save", disk);
                    call("ca.teamdman.sfm.common.item.DiskItem", null, "setProgram", disk, program);
                    call(SFM_MANAGER, helper.getBlockEntity(manager), "setItem", 0, disk);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    Object state = call(SFM_MANAGER, helper.getBlockEntity(manager), "getState");
                    if (!"RUNNING".equals(String.valueOf(state))) {
                        Object disk = call(SFM_MANAGER, helper.getBlockEntity(manager), "getDisk");
                        throw new GameTestAssertException("the rig: the manager is " + state + ", the disk says "
                                + call("ca.teamdman.sfm.common.item.DiskItem", null, "getErrors", disk));
                    }
                })
                .thenWaitUntil(() -> {
                    // first, so a wait that runs out on ore carried past the crusher says so
                    helper.assertValueEqual(LogicPadTests.count(helper, dust, Items.RAW_IRON), 0,
                            "no ore is carried out of the crusher's inputs into the dust barrel");
                    helper.assertTrue(LogicPadTests.count(helper, dust, ModItems.IRON_DUST.get()) >= 2,
                            "iron dust arrives in the barrel the manager empties the crusher into");
                    helper.assertValueEqual(fluidInside(helper, taking, Fluids.WATER), (long) water,
                            "all the water arrives in the hatch that takes");
                })
                .thenExecute(() -> {
                    int oreLeft = LogicPadTests.count(helper, ore, Items.RAW_IRON);
                    int made = LogicPadTests.count(helper, dust, ModItems.IRON_DUST.get());
                    LOGGER.info("[compat] super factory manager on the crusher: {} ore left in its barrel, {} dust out, "
                            + "{} FE in the crusher", oreLeft, made, energyHeld(helper, fork.power()));
                    helper.assertTrue(oreLeft < 64, "the manager took ore out of its barrel");
                    helper.assertValueEqual(LogicPadTests.count(helper, ore, ModItems.IRON_DUST.get()), 0,
                            "and no dust goes back to the ore");
                    helper.assertValueEqual(fluidInside(helper, giving, Fluids.WATER), 0L,
                            "the hatch that gives is empty");
                    helper.assertValueEqual(onTheFloor(helper, Items.RAW_IRON) + onTheFloor(helper, ModItems.IRON_DUST.get()), 0,
                            "none of it on the floor");
                })
                .thenSucceed();
    }

    static final String SFM_LABELS = "ca.teamdman.sfm.common.label.LabelPositionHolder";
    static final String SFM_MANAGER = "ca.teamdman.sfm.common.blockentity.ManagerBlockEntity";

    private static final String LASER_NODE = "com.direwolf20.laserio.common.blockentities.LaserNodeBE";
    static final byte LASER_INSERT = 0;
    static final byte LASER_EXTRACT = 1;

    /** Links the laser nodes at {@code a} and {@code b}, the call LaserIO's wrench makes on the second click. */
    static void linkLasers(GameTestHelper helper, BlockPos a, BlockPos b) {
        call("com.direwolf20.laserio.common.blockentities.basebe.BaseLaserBE", helper.getBlockEntity(a), "handleConnection",
                helper.getBlockEntity(b));
        if (!Boolean.TRUE.equals(call("com.direwolf20.laserio.common.blockentities.basebe.BaseLaserBE", helper.getBlockEntity(a),
                "isNodeConnected", helper.absolutePos(b)))) {
            throw new GameTestAssertException("the rig: the laser nodes at " + a + " and " + b + " are not linked");
        }
    }

    /**
     * Puts a LaserIO card of {@code id} in {@code mode} into the first card slot of the node at
     * {@code at}, on its side toward {@code side}: what a player does in the node's window.
     */
    static void laserCard(GameTestHelper helper, BlockPos at, Direction side, String id, byte mode) {
        ItemStack card = new ItemStack(item(id));
        call("com.direwolf20.laserio.common.items.cards.BaseCard", null, "setTransferMode", card, mode);
        Object node = helper.getBlockEntity(at);
        try {
            Object[] sides = (Object[]) foreign(LASER_NODE).getField("nodeSideCaches").get(node);
            Object slots = sides[side.ordinal()].getClass().getField("itemHandler").get(sides[side.ordinal()]);
            ((net.neoforged.neoforge.items.ItemStackHandler) slots).setStackInSlot(0, card);
        } catch (ReflectiveOperationException | ClassCastException thrown) {
            throw new GameTestAssertException("the rig: no card slots on the laser node at " + at + ": " + thrown);
        }
    }

    /** A public Flux network owned by {@code owner}, made as Flux's own window makes one. */
    static Object aFluxNetwork(ServerPlayer owner, String name) {
        Object data = call(FLUX_DATA, null, "getInstance");
        @SuppressWarnings({"unchecked", "rawtypes"})
        Object open = Enum.valueOf((Class) foreign("sonar.fluxnetworks.api.network.SecurityLevel"), "PUBLIC");
        Object network = call(FLUX_DATA, data, "createNetwork", owner, name, 0x40A0FF, open, "");
        if (network == null) {
            throw new GameTestAssertException("the rig: Flux Networks made no network " + name);
        }
        return network;
    }

    /** Joins the Flux device at {@code at} to {@code network}, the call Flux's window makes on a pick. */
    static void joinFlux(GameTestHelper helper, BlockPos at, Object network) {
        Object device = helper.getBlockEntity(at);
        if (!Boolean.TRUE.equals(call("sonar.fluxnetworks.common.device.TileFluxDevice", device, "connect", network))) {
            throw new GameTestAssertException("the rig: the Flux device at " + at + " did not join its network");
        }
    }

    static void assertStands(GameTestHelper helper, BlockPos pos, Block block) {
        if (!helper.getBlockState(pos).is(block)) {
            throw new GameTestAssertException("the rig: no " + block + " at " + pos + ", there is " + helper.getBlockState(pos));
        }
    }

    /**
     * Sets the Pipez pipe at {@code pipe} to pull out of the block on {@code from}, through the
     * block's own setter (in the game, the wrench), and checks that it is joined to that block
     * and to the one on {@code to}.
     */
    private static void pipezPullsFrom(GameTestHelper helper, BlockPos pipe, Direction from, Direction to) {
        String type = "de.maxhenkel.pipez.blocks.PipeBlock";
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(pipe);
        Block block = helper.getBlockState(pipe).getBlock();
        call(type, block, "setExtracting", level, at, from, true);
        if (!Boolean.TRUE.equals(call(type, block, "isExtracting", level, at, from))) {
            throw new GameTestAssertException("the rig: the pipe at " + pipe + " does not pull from " + from);
        }
        for (Direction side : List.of(from, to)) {
            if (!Boolean.TRUE.equals(call(type, block, "isConnected", level, at, side))) {
                throw new GameTestAssertException("the pipe at " + pipe + " does not join the " + helper.getBlockState(pipe.relative(side))
                        + " on its " + side + " side");
            }
        }
    }

    /**
     * Sets the Mekanism transmitter at {@code at} to pull out of the block on {@code from} with the
     * calls the configurator's crouch-click on that side makes (the connection type, then
     * {@code onModeChange}, {@code refreshConnections} and {@code notifyTileChange}), and checks
     * that it is joined to that block and to the one on {@code to}.
     */
    static void mekanismPullsFrom(GameTestHelper helper, BlockPos at, Direction from, Direction to) {
        String type = "mekanism.common.content.network.transmitter.Transmitter";
        Object transmitter = call("mekanism.common.tile.transmitter.TileEntityTransmitter", helper.getBlockEntity(at),
                "getTransmitter");
        @SuppressWarnings({"unchecked", "rawtypes"})
        Object pull = Enum.valueOf((Class) foreign("mekanism.common.lib.transmitter.ConnectionType"), "PULL");
        call(type, transmitter, "setConnectionTypeRaw", from, pull);
        call(type, transmitter, "onModeChange", from);
        call(type, transmitter, "refreshConnections");
        call(type, transmitter, "notifyTileChange");
        if (call(type, transmitter, "getConnectionTypeRaw", from) != pull) {
            throw new GameTestAssertException("the rig: the transmitter at " + at + " does not pull from " + from);
        }
        Object connections = call(type, transmitter, "getAllCurrentConnections");
        for (Direction side : List.of(from, to)) {
            if (!Boolean.TRUE.equals(call(type, null, "connectionMapContainsSide", connections, side))) {
                throw new GameTestAssertException("the transmitter at " + at + " does not join the "
                        + helper.getBlockState(at.relative(side)) + " on its " + side + " side");
            }
        }
    }

    // ------------------------------------------------------------------ networks

    /**
     * An ME interface with no network behind it is nine slots, and what a pad sends lies in them.
     * It is also what makes the next test mean something: there the slots are empty afterwards.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 300)
    public static void anAe2InterfaceWithNoNetworkKeepsWhatItIsSent(GameTestHelper helper) {
        Container barrel = LogicPadTests.barrel(helper, SOURCE);
        barrel.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        barrel.setItem(1, new ItemStack(Items.COBBLESTONE, 64));
        barrel.setItem(2, new ItemStack(Items.COBBLESTONE, 64));
        helper.startSequence()
                .thenExecute(() -> store(helper, NEAR, "ae2:interface", Direction.SOUTH))
                .thenIdle(40)
                .thenExecute(() -> {
                    topTier(helper, SOURCE_PAD);
                    topTier(helper, NEAR_PAD);
                    send(helper, TransferKind.ITEM);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    long there = held(helper, NEAR, Items.COBBLESTONE);
                    long here = LogicPadTests.count(helper, SOURCE, Items.COBBLESTONE);
                    LOGGER.info("[compat] an ae2:interface with no network: {} of 192 in its slots, {} still in the barrel", there, here);
                    helper.assertValueEqual(there + here, 192L, "every item is in the interface or still in the barrel");
                    helper.assertValueEqual(onTheFloor(helper, Items.COBBLESTONE), 0, "none of it on the floor");
                })
                .thenSucceed();
    }

    /**
     * The use a pad has beside AE2: an interface on a powered network with a cell in a drive. A
     * send goes into the interface and from there into the cell, which is read off the drive's
     * own save data, the only place it shows without AE2's API.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void anAe2InterfaceTakesASendIntoItsNetwork(GameTestHelper helper) {
        Container barrel = LogicPadTests.barrel(helper, SOURCE);
        barrel.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        barrel.setItem(1, new ItemStack(Items.COBBLESTONE, 64));
        barrel.setItem(2, new ItemStack(Items.COBBLESTONE, 64));
        helper.startSequence()
                .thenExecute(() -> {
                    store(helper, NEAR, "ae2:interface", Direction.SOUTH);
                    place(helper, BEHIND_NEAR, "ae2:creative_energy_cell", Direction.SOUTH);
                    place(helper, BESIDE_NEAR, "ae2:drive", Direction.SOUTH);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    ItemStack cell = new ItemStack(item("ae2:item_storage_cell_1k"));
                    helper.assertTrue(itemsOf(helper, BESIDE_NEAR).insertItem(0, cell, false).isEmpty(),
                            "the rig: a 1k cell goes into the drive");
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    topTier(helper, SOURCE_PAD);
                    topTier(helper, NEAR_PAD);
                    send(helper, TransferKind.ITEM);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(LogicPadTests.count(helper, SOURCE, Items.COBBLESTONE), 0, "the barrel is emptied");
                    helper.assertValueEqual(held(helper, NEAR, Items.COBBLESTONE), 0L, "nothing is left lying in the interface");
                    helper.assertValueEqual(onTheFloor(helper, Items.COBBLESTONE), 0, "none of it on the floor");
                    String saved = saved(helper, BESIDE_NEAR);
                    helper.assertTrue(saved.contains("minecraft:cobblestone"),
                            "and the cell in the drive holds cobblestone, but the drive saves as " + saved);
                })
                .thenSucceed();
    }

    /**
     * And back out of the network, the way a player takes goods out of AE2 for a machine: the
     * interface's first config slot set to a stack of cobblestone as a player sets it (the window
     * opened by an empty hand, the stack on the cursor, a click on the slot; the click is the
     * server half of AE2's own click packet), and the pad on the interface sending. The interface
     * stocks its slot out of the cell and the pad empties it, until all 192 are in the barrel.
     * The network is filled by the rig, straight into the interface as a hopper would, so a
     * broken pad shows here and not in the filling.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 2400)
    public static void anAe2InterfaceSetToStockHandsTheNetworksGoodsToAPad(GameTestHelper helper) {
        LogicPadTests.barrel(helper, SOURCE);
        helper.startSequence()
                .thenExecute(() -> {
                    store(helper, NEAR, "ae2:interface", Direction.SOUTH);
                    place(helper, BEHIND_NEAR, "ae2:creative_energy_cell", Direction.SOUTH);
                    place(helper, BESIDE_NEAR, "ae2:drive", Direction.SOUTH);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    ItemStack cell = new ItemStack(item("ae2:item_storage_cell_1k"));
                    helper.assertTrue(itemsOf(helper, BESIDE_NEAR).insertItem(0, cell, false).isEmpty(),
                            "the rig: a 1k cell goes into the drive");
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    IItemHandler hopperSide = itemsOf(helper, NEAR);
                    for (int stack = 0; stack < 3; stack++) {
                        ItemStack left = ItemHandlerHelper.insertItem(hopperSide, new ItemStack(Items.COBBLESTONE, 64), false);
                        helper.assertTrue(left.isEmpty(), "the rig: the interface takes the cobblestone, but left " + left);
                    }
                })
                .thenWaitUntil(() -> helper.assertValueEqual(held(helper, NEAR, Items.COBBLESTONE), 0L,
                        "the rig: the interface hands the cobblestone on into its network"))
                .thenExecute(() -> {
                    stockAnAe2Interface(helper, NEAR, new ItemStack(Items.COBBLESTONE, 64));
                    topTier(helper, SOURCE_PAD);
                    topTier(helper, NEAR_PAD);
                    send(helper, TransferKind.ITEM);
                    turnRound(helper, TransferKind.ITEM);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(LogicPadTests.count(helper, SOURCE, Items.COBBLESTONE), 192,
                        "every item comes out of the network through the interface into the barrel"))
                .thenExecute(() -> {
                    helper.assertValueEqual(held(helper, NEAR, Items.COBBLESTONE), 0L, "and none is left in the interface");
                    helper.assertValueEqual(onTheFloor(helper, Items.COBBLESTONE), 0, "none of it on the floor");
                })
                .thenSucceed();
    }

    /**
     * The same for Refined Storage: a creative controller, a storage block and an interface, laid
     * ticks apart as a player lays them. A network block set beside one placed in the same tick is
     * refused ("no permission"): the neighbour has no network yet to ask.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aRefinedStorageInterfaceTakesASendIntoItsNetwork(GameTestHelper helper) {
        Container barrel = LogicPadTests.barrel(helper, SOURCE);
        barrel.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        barrel.setItem(1, new ItemStack(Items.COBBLESTONE, 64));
        barrel.setItem(2, new ItemStack(Items.COBBLESTONE, 64));
        helper.startSequence()
                .thenExecute(() -> store(helper, NEAR, "refinedstorage:interface", Direction.SOUTH))
                .thenIdle(10)
                .thenExecute(() -> place(helper, BEHIND_NEAR, "refinedstorage:creative_controller", Direction.SOUTH))
                .thenIdle(10)
                .thenExecute(() -> place(helper, BESIDE_NEAR, "refinedstorage:1k_storage_block", Direction.SOUTH))
                .thenIdle(60)
                .thenExecute(() -> {
                    topTier(helper, SOURCE_PAD);
                    topTier(helper, NEAR_PAD);
                    send(helper, TransferKind.ITEM);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(LogicPadTests.count(helper, SOURCE, Items.COBBLESTONE), 0, "the barrel is emptied");
                    helper.assertValueEqual(held(helper, NEAR, Items.COBBLESTONE), 0L, "nothing is left lying in the interface");
                    helper.assertValueEqual(onTheFloor(helper, Items.COBBLESTONE), 0, "none of it on the floor");
                })
                .thenSucceed();
    }

    /**
     * And out of Refined Storage: the network above takes the barrel's cobblestone through the
     * interface, a player sets the interface's first export slot to 64 cobblestone in its window,
     * and the pad on the interface, turned round, sends every item of it back into the barrel.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 2400)
    public static void aRefinedStorageInterfaceSetToExportHandsTheNetworksGoodsToAPad(GameTestHelper helper) {
        Container barrel = LogicPadTests.barrel(helper, SOURCE);
        barrel.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        barrel.setItem(1, new ItemStack(Items.COBBLESTONE, 64));
        barrel.setItem(2, new ItemStack(Items.COBBLESTONE, 64));
        helper.startSequence()
                .thenExecute(() -> store(helper, NEAR, "refinedstorage:interface", Direction.SOUTH))
                .thenIdle(10)
                .thenExecute(() -> place(helper, BEHIND_NEAR, "refinedstorage:creative_controller", Direction.SOUTH))
                .thenIdle(10)
                .thenExecute(() -> place(helper, BESIDE_NEAR, "refinedstorage:1k_storage_block", Direction.SOUTH))
                .thenIdle(60)
                .thenExecute(() -> {
                    topTier(helper, SOURCE_PAD);
                    topTier(helper, NEAR_PAD);
                    send(helper, TransferKind.ITEM);
                })
                .thenWaitUntil(() -> {
                    helper.assertValueEqual(LogicPadTests.count(helper, SOURCE, Items.COBBLESTONE), 0,
                            "the rig: the barrel's cobblestone goes into the network");
                    helper.assertValueEqual(held(helper, NEAR, Items.COBBLESTONE), 0L,
                            "the rig: the interface hands the cobblestone on into its network");
                })
                .thenExecute(() -> {
                    exportFromARefinedStorageInterface(helper, NEAR, new ItemStack(Items.COBBLESTONE, 64));
                    turnRound(helper, TransferKind.ITEM);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(LogicPadTests.count(helper, SOURCE, Items.COBBLESTONE), 192,
                        "every item comes out of the network through the interface into the barrel"))
                .thenExecute(() -> {
                    helper.assertValueEqual(held(helper, NEAR, Items.COBBLESTONE), 0L, "and none is left in the interface");
                    helper.assertValueEqual(onTheFloor(helper, Items.COBBLESTONE), 0, "none of it on the floor");
                })
                .thenSucceed();
    }

    /** And without a network: what the interface does not take stays in the barrel. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 300)
    public static void aRefinedStorageInterfaceWithNoNetworkLosesNothing(GameTestHelper helper) {
        Container barrel = LogicPadTests.barrel(helper, SOURCE);
        barrel.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        barrel.setItem(1, new ItemStack(Items.COBBLESTONE, 64));
        barrel.setItem(2, new ItemStack(Items.COBBLESTONE, 64));
        helper.startSequence()
                .thenExecute(() -> store(helper, NEAR, "refinedstorage:interface", Direction.SOUTH))
                .thenIdle(40)
                .thenExecute(() -> {
                    topTier(helper, SOURCE_PAD);
                    topTier(helper, NEAR_PAD);
                    send(helper, TransferKind.ITEM);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    long there = held(helper, NEAR, Items.COBBLESTONE);
                    long here = LogicPadTests.count(helper, SOURCE, Items.COBBLESTONE);
                    LOGGER.info("[compat] a refinedstorage:interface with no network: {} of 192 in its slots, {} still in the barrel", there, here);
                    helper.assertValueEqual(there + here, 192L, "every item is in the interface or still in the barrel");
                    helper.assertValueEqual(onTheFloor(helper, Items.COBBLESTONE), 0, "none of it on the floor");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ AE2's pattern provider

    /**
     * An ME pattern provider with a pad on one face, the pad's door open and nothing scheduled to
     * draw: what arrives at the other end, the provider pushed. {@code pushPattern} is the call a
     * crafting CPU makes when a job reaches this pattern, with the ingredients it took out of the
     * network; the CPU and the job are AE2's own and are not built here. The pad is a crafting
     * machine to AE2 ({@code compat/ae2/PadCraftingMachine}), so the provider hands it the
     * pattern whole and the door plans every part into one block before it moves any: a hundred
     * cobblestone and three iron arrive in the call itself, and the provider keeps nothing.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 900)
    public static void anAe2PatternProviderPushesAPatternThroughAPadsDoor(GameTestHelper helper) {
        Object[] provider = new Object[1];
        int[] atOnce = new int[2];
        long[] pushedAt = new long[1];
        helper.startSequence()
                .thenExecute(() -> aPatternProviderBehindADoor(helper))
                .thenIdle(80)
                .thenExecute(() -> {
                    provider[0] = providerAt(helper, SOURCE);
                    helper.assertTrue(pushAPattern(helper, provider[0], new ItemStack(Items.COBBLESTONE, 100),
                                    new ItemStack(Items.IRON_INGOT, 3)),
                            "the provider pushes its pattern into the pad: " + stateOf(provider[0]));
                    pushedAt[0] = helper.getTick();
                    atOnce[0] = LogicPadTests.count(helper, APART, Items.COBBLESTONE);
                    atOnce[1] = LogicPadTests.count(helper, APART, Items.IRON_INGOT);
                    helper.assertValueEqual(atOnce[0], 100, "every cobblestone arrives with the push");
                    helper.assertValueEqual(atOnce[1], 3, "and every iron ingot");
                })
                .thenWaitUntil(() -> {
                    helper.assertValueEqual(LogicPadTests.count(helper, APART, Items.COBBLESTONE), 100,
                            "all the cobblestone arrives at the other end");
                    helper.assertValueEqual(LogicPadTests.count(helper, APART, Items.IRON_INGOT), 3, "and all the iron");
                })
                .thenExecute(() -> {
                    LOGGER.info("[compat] an ae2:pattern_provider pushing 100 cobblestone + 3 iron ingot through a pad's door: "
                                    + "{} + {} with the push, the rest {} ticks later", atOnce[0], atOnce[1],
                            helper.getTick() - pushedAt[0]);
                    helper.assertTrue(!busy(provider[0]), "the provider is free for its next pattern: " + stateOf(provider[0]));
                    helper.assertValueEqual(stillInTheProvider(provider[0], Items.COBBLESTONE)
                            + stillInTheProvider(provider[0], Items.IRON_INGOT), 0, "nothing is left in the provider");
                    helper.assertValueEqual(onTheFloor(helper, Items.COBBLESTONE) + onTheFloor(helper, Items.IRON_INGOT), 0,
                            "none of it on the floor");
                })
                .thenSucceed();
    }

    /**
     * The other end has room for one stack and the pattern is a hundred: the pad refuses the
     * pattern whole, so nothing moves, the provider keeps nothing and stays free, and the crafting
     * CPU still holds the ingredients and asks again later. Once a second slot is free the same
     * pattern goes, all of it in the call.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 900)
    public static void anAe2PatternProviderWaitsUntilTheWholePatternFitsAndThenSendsIt(GameTestHelper helper) {
        Object[] provider = new Object[1];
        helper.startSequence()
                .thenExecute(() -> {
                    aPatternProviderBehindADoor(helper);
                    if (!(helper.getBlockEntity(APART) instanceof Container barrel)) {
                        throw new GameTestAssertException("the rig: no barrel at " + APART);
                    }
                    for (int slot = 1; slot < barrel.getContainerSize(); slot++) {
                        barrel.setItem(slot, new ItemStack(Items.DIRT, 64));
                    }
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    provider[0] = providerAt(helper, SOURCE);
                    boolean pushed = pushAPattern(helper, provider[0], new ItemStack(Items.COBBLESTONE, 100));
                    int there = LogicPadTests.count(helper, APART, Items.COBBLESTONE);
                    int kept = stillInTheProvider(provider[0], Items.COBBLESTONE);
                    LOGGER.info("[compat] an ae2:pattern_provider pushing 100 cobblestone at a receiver with one slot free: "
                            + "taken {}, {} arrived, {} kept in the provider, busy {}", pushed, there, kept, busy(provider[0]));
                    helper.assertFalse(pushed, "the pad refuses a pattern the receiver cannot take whole: " + stateOf(provider[0]));
                    helper.assertValueEqual(there, 0, "none of it arrives");
                    helper.assertValueEqual(kept, 0, "the provider keeps none of it");
                    helper.assertTrue(!busy(provider[0]), "and stays free: " + stateOf(provider[0]));
                    helper.assertValueEqual(onTheFloor(helper, Items.COBBLESTONE), 0, "none of it on the floor");
                    if (helper.getBlockEntity(APART) instanceof Container barrel) {
                        barrel.setItem(5, ItemStack.EMPTY);
                    }
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    helper.assertTrue(pushAPattern(helper, provider[0], new ItemStack(Items.COBBLESTONE, 100)),
                            "with a second slot free the pad takes the pattern: " + stateOf(provider[0]));
                    helper.assertValueEqual(LogicPadTests.count(helper, APART, Items.COBBLESTONE), 100,
                            "all of it arrives with the push");
                    helper.assertTrue(!busy(provider[0]), "the provider is free again: " + stateOf(provider[0]));
                    helper.assertValueEqual(onTheFloor(helper, Items.COBBLESTONE), 0, "and still none on the floor");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ a whole AE2 crafting job

    /** The channel the crusher's dust goes back to the provider on. */
    private static final int BACK = 1;

    /**
     * A whole AE2 crafting job through the pads, set up as a player sets up a first one: a
     * pattern provider on an ad-hoc network (a creative energy cell, a drive with a 1k cell, one
     * 1k crafting storage as the CPU) holding a processing pattern of one raw iron for two iron
     * dust, a pad on the provider's face, and a Resonance Crusher with a pad under its input hatch and one
     * under its output hatch, a creative Powah cell behind it. The provider's pad is a door on one channel to
     * the input hatch and takes in on a second, on which the pad under the output hatch sends its
     * dust. Eight raw iron go into the network and four dust are asked for as a terminal asks
     * ({@code beginCraftingCalculation}, then {@code submitJob} with no requester and no CPU
     * named). The job finishes when its dust is back in the network: two ore spent, nothing left
     * in the provider, no ore in the crusher, nothing on the floor.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = TOWER, timeoutTicks = 2400)
    public static void anAe2CraftingJobCrushesItsOreThroughThePadsAndGetsItsDustBack(GameTestHelper helper) {
        MultiblockRigs.Fork fork = MultiblockRigs.Fork.at(new BlockPos(3, 3, 3));
        Item ore = Items.RAW_IRON;
        Item dust = ModItems.IRON_DUST.get();
        Object[] job = new Object[1];
        long[] submittedAt = new long[1];
        helper.startSequence()
                .thenExecute(() -> {
                    aCraftingNetworkAroundAProvider(helper);
                    fork.build(helper, MachineTier.NONE);
                    Block creative = block("powah:energy_cell_creative");
                    click(helper, aPlayerWhoCanBeToldThings(helper), new ItemStack(creative), fork.power(), Direction.SOUTH, true);
                    assertStands(helper, fork.power().south(), creative);
                    LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
                    LogicPadTests.pad(helper, fork.itemIn().below(), Direction.UP);
                    LogicPadTests.pad(helper, fork.itemOut().below(), Direction.UP);
                    PadFace atTheProvider = face(helper, SOURCE_PAD);
                    PadFace underTheOre = LogicPadTests.face(helper, fork.itemIn().below(), Direction.UP);
                    PadFace underTheDust = LogicPadTests.face(helper, fork.itemOut().below(), Direction.UP);
                    LogicPadTests.linkAll(helper, atTheProvider, underTheOre, underTheDust);
                    PadChannel door = atTheProvider.link(ITEMS, TransferKind.ITEM);
                    door.setRole(false, false);
                    door.setPush(true);
                    underTheOre.link(ITEMS, TransferKind.ITEM).setRole(true, false);
                    underTheDust.link(BACK, TransferKind.ITEM).setRole(false, true);
                    underTheDust.link(BACK, TransferKind.ITEM).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    atTheProvider.link(BACK, TransferKind.ITEM).setRole(true, false);
                    putAPattern(helper, providerAt(helper, SOURCE), List.of(new ItemStack(ore)), List.of(new ItemStack(dust, 2)));
                })
                .thenIdle(80)
                .thenExecute(() -> helper.assertValueEqual(intoTheNetwork(gridAt(helper), ore, 8), 8L,
                        "the rig: the drive's cell takes the ore"))
                // a calculation reads the network's inventory as it was last cached, once a tick
                .thenIdle(5)
                .thenExecute(() -> {
                    Object crafting = call(AE2_GRID, gridAt(helper), "getCraftingService");
                    helper.assertTrue((Boolean) call(AE2_CRAFTING, crafting, "isCraftable", key(dust)),
                            "the rig: the network knows the provider's pattern: " + stateOf(providerAt(helper, SOURCE)));
                    job[0] = call(AE2_CRAFTING, crafting, "beginCraftingCalculation", helper.getLevel(),
                            aTerminalsRequest(helper), key(dust), 4L, ae2Enum(AE2_STRATEGY, "REPORT_MISSING_ITEMS"));
                })
                .thenWaitUntil(() -> helper.assertTrue(((Future<?>) job[0]).isDone(), "the rig: AE2 works the job out"))
                .thenExecute(() -> {
                    Object plan = resultOf((Future<?>) job[0]);
                    Object missing = call(AE2_PLAN, plan, "missingItems");
                    helper.assertTrue((Boolean) call(AE2_COUNTER, missing, "isEmpty"), "the rig: the plan misses " + listed(missing));
                    Object crafting = call(AE2_GRID, gridAt(helper), "getCraftingService");
                    Object submitted = call(AE2_CRAFTING, crafting, "submitJob", plan, null, null, true, nobody());
                    helper.assertTrue((Boolean) call(AE2_SUBMITTED, submitted, "successful"), "the rig: the job is refused: "
                            + call(AE2_SUBMITTED, submitted, "errorCode") + " " + call(AE2_SUBMITTED, submitted, "errorDetail"));
                    // a job nobody waits on has no link: it is done when its CPU is free again
                    helper.assertTrue(aCpuIsBusy(helper), "the rig: no crafting CPU took the job");
                    submittedAt[0] = helper.getTick();
                })
                .thenWaitUntil(() -> helper.assertTrue(!aCpuIsBusy(helper),
                        "the crafting job finishes: " + inTheNetwork(gridAt(helper), dust) + " dust in the network, "
                                + itemsIn(helper, fork.itemIn(), ore) + " ore and " + itemsIn(helper, fork.itemOut(), dust)
                                + " dust in the crusher, the provider " + stateOf(providerAt(helper, SOURCE))))
                .thenExecute(() -> {
                    Object grid = gridAt(helper);
                    long made = inTheNetwork(grid, dust);
                    long oreLeft = inTheNetwork(grid, ore);
                    LOGGER.info("[compat] a whole ae2 crafting job through the pads and a crusher: done {} ticks after it was "
                            + "submitted, {} dust and {} ore in the network", helper.getTick() - submittedAt[0], made, oreLeft);
                    helper.assertTrue(made >= 4, "the job's four dust are in the network, there are " + made);
                    helper.assertValueEqual(oreLeft, 6L, "the job spent two ore and no more");
                    Object provider = providerAt(helper, SOURCE);
                    helper.assertValueEqual(stillInTheProvider(provider, ore) + stillInTheProvider(provider, dust), 0,
                            "nothing is left in the provider");
                    helper.assertValueEqual(itemsIn(helper, fork.itemIn(), ore), 0, "no ore is left in the crusher");
                    helper.assertValueEqual(onTheFloor(helper, ore) + onTheFloor(helper, dust), 0, "none of it on the floor");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ a pattern goes whole to one machine

    /**
     * The four Metallurgic Infusers of the rig below, one block over the floor: the infusion slot's
     * face is the bottom as Mekanism ships it, so the pad under each stands in the floor.
     */
    private static final List<BlockPos> INFUSERS = List.of(new BlockPos(4, 2, 3), new BlockPos(7, 2, 3),
            new BlockPos(4, 2, 7), new BlockPos(7, 2, 7));
    /** The faces of an infuser a pad goes on: all six. */
    private static final List<Direction> PADDED = List.of(Direction.NORTH, Direction.SOUTH, Direction.WEST,
            Direction.EAST, Direction.UP, Direction.DOWN);
    /** The provider's second door, on its top, for the infusing network. */
    static final BlockPos ABOVE_THE_PROVIDER = SOURCE.above();

    /**
     * Four Metallurgic Infusers fed by pads: an AE2 crafting network around a pattern provider that
     * holds a processing
     * pattern of a copper ingot and a redstone for one Infused Alloy (Mekanism's recipe; iron and
     * redstone make nothing), blocking on, and two pads on
     * the provider, each on a network of its own. The I/O network's door sends on the first
     * channel and takes in on the second; the infusing network's door sends on the first. Every
     * infuser has its I/O pad on the face that takes the copper (in on the first channel, out on the
     * second), its infusing pad on the face that takes the redstone and coal (not the energy
     * face, which takes redstone too), and a pad sending on the second channel on each other
     * face, so the alloy goes back from whichever face
     * gives it. Four alloys are asked for as a terminal asks. Each infuser gets one pattern, copper
     * and redstone together, none ever holds two coppers, the job finishes, and nothing is left in
     * the provider, the infusers or on the floor. Before the change the provider found no face
     * that takes both and the job waited for good.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = ARENA, timeoutTicks = 3000)
    public static void anAe2JobOfFourAlloysGoesOnePatternEachToFourInfusersWithTwoPadsEach(GameTestHelper helper) {
        Item alloy = item("mekanism:alloy_infused");
        Object[] job = new Object[1];
        long[] submittedAt = new long[1];
        Set<BlockPos> fedCopper = new java.util.HashSet<>();
        int[] mostCopperAtOnce = new int[1];
        helper.startSequence()
                .thenExecute(() -> {
                    aCraftingNetworkAroundAProvider(helper);
                    for (BlockPos infuser : INFUSERS) {
                        place(helper, infuser, "mekanism:metallurgic_infuser", Direction.SOUTH);
                    }
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    powerTheInfusers(helper);
                    LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
                    LogicPadTests.pad(helper, ABOVE_THE_PROVIDER, Direction.DOWN);
                    PadFace ioDoor = face(helper, SOURCE_PAD);
                    PadFace infusingDoor = LogicPadTests.face(helper, ABOVE_THE_PROVIDER, Direction.DOWN);
                    List<PadFace> ioPads = new ArrayList<>();
                    List<PadFace> infusingPads = new ArrayList<>();
                    List<PadFace> outPads = new ArrayList<>();
                    for (BlockPos infuser : INFUSERS) {
                        Direction copperFace = faceThatTakes(helper, infuser, List.of(Items.COPPER_INGOT), Items.REDSTONE);
                        // The energy slot's face takes redstone too (Mekanism burns it for power) and holds it
                        // while the buffer is full; the infusing face is the one that also takes coal, and it is
                        // the bottom.
                        Direction redstoneFace = faceThatTakes(helper, infuser, List.of(Items.REDSTONE, Items.COAL), Items.COPPER_INGOT);
                        for (Direction side : PADDED) {
                            PadFace pad = padOn(helper, infuser, side);
                            (side == copperFace ? ioPads : side == redstoneFace ? infusingPads : outPads).add(pad);
                        }
                    }
                    List<PadFace> io = new ArrayList<>(List.of(ioDoor));
                    io.addAll(ioPads);
                    io.addAll(outPads);
                    LogicPadTests.linkAll(helper, io.toArray(PadFace[]::new));
                    LinkNetworkManager manager = LogicPadTests.manager(helper);
                    UUID infusing = manager.join(infusingDoor, null);
                    for (PadFace pad : infusingPads) {
                        manager.join(pad, infusing);
                        pad.link(ITEMS, TransferKind.ITEM).setRole(true, false);
                    }
                    manager.joinInjector(LogicPadTests.injectorAt(helper, SECOND_INJECTOR), infusing);
                    for (PadFace door : List.of(ioDoor, infusingDoor)) {
                        door.link(ITEMS, TransferKind.ITEM).setRole(false, false);
                        door.link(ITEMS, TransferKind.ITEM).setPush(true);
                    }
                    ioDoor.link(BACK, TransferKind.ITEM).setRole(true, false);
                    for (PadFace pad : ioPads) {
                        pad.link(ITEMS, TransferKind.ITEM).setRole(true, false);
                        pad.link(BACK, TransferKind.ITEM).setRole(false, true);
                        pad.link(BACK, TransferKind.ITEM).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    }
                    for (PadFace pad : outPads) {
                        pad.link(BACK, TransferKind.ITEM).setRole(false, true);
                        pad.link(BACK, TransferKind.ITEM).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    }
                    Object provider = providerAt(helper, SOURCE);
                    putAPattern(helper, provider, List.of(new ItemStack(Items.COPPER_INGOT), new ItemStack(Items.REDSTONE)),
                            List.of(new ItemStack(alloy)));
                    call(AE2_CONFIG, call(AE2_PROVIDER_LOGIC, provider, "getConfigManager"), "putSetting",
                            ae2Field(AE2_SETTINGS, "BLOCKING_MODE"), ae2Enum(AE2_YES_NO, "YES"));
                    helper.assertTrue((Boolean) call(AE2_PROVIDER_LOGIC, provider, "isBlocking"), "the rig: the provider blocks");
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    Object grid = gridAt(helper);
                    helper.assertValueEqual(intoTheNetwork(grid, Items.COPPER_INGOT, 4), 4L, "the rig: the drive's cell takes the copper");
                    helper.assertValueEqual(intoTheNetwork(grid, Items.REDSTONE, 4), 4L, "and the redstone");
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    Object crafting = call(AE2_GRID, gridAt(helper), "getCraftingService");
                    helper.assertTrue((Boolean) call(AE2_CRAFTING, crafting, "isCraftable", key(alloy)),
                            "the rig: the network knows the provider's pattern: " + stateOf(providerAt(helper, SOURCE)));
                    job[0] = call(AE2_CRAFTING, crafting, "beginCraftingCalculation", helper.getLevel(),
                            aTerminalsRequest(helper), key(alloy), 4L, ae2Enum(AE2_STRATEGY, "REPORT_MISSING_ITEMS"));
                })
                .thenWaitUntil(() -> helper.assertTrue(((Future<?>) job[0]).isDone(), "the rig: AE2 works the job out"))
                .thenExecute(() -> {
                    Object plan = resultOf((Future<?>) job[0]);
                    Object missing = call(AE2_PLAN, plan, "missingItems");
                    helper.assertTrue((Boolean) call(AE2_COUNTER, missing, "isEmpty"), "the rig: the plan misses " + listed(missing));
                    Object submitted = call(AE2_CRAFTING, call(AE2_GRID, gridAt(helper), "getCraftingService"), "submitJob",
                            plan, null, null, true, nobody());
                    helper.assertTrue((Boolean) call(AE2_SUBMITTED, submitted, "successful"), "the rig: the job is refused: "
                            + call(AE2_SUBMITTED, submitted, "errorCode") + " " + call(AE2_SUBMITTED, submitted, "errorDetail"));
                    helper.assertTrue(aCpuIsBusy(helper), "the rig: no crafting CPU took the job");
                    submittedAt[0] = helper.getTick();
                })
                .thenWaitUntil(() -> {
                    powerTheInfusers(helper);
                    StringBuilder held = new StringBuilder();
                    for (BlockPos infuser : INFUSERS) {
                        int copper = heldBy(helper, infuser, Items.COPPER_INGOT);
                        if (copper > 0) {
                            fedCopper.add(infuser);
                        }
                        mostCopperAtOnce[0] = Math.max(mostCopperAtOnce[0], copper);
                        held.append(' ').append(copper).append('/').append(heldBy(helper, infuser, Items.REDSTONE))
                                .append('/').append(heldBy(helper, infuser, alloy));
                    }
                    helper.assertTrue(!aCpuIsBusy(helper), "the crafting job finishes: " + inTheNetwork(gridAt(helper), alloy)
                            + " alloy in the network, copper/redstone/alloy in the infusers" + held + ", the provider "
                            + stateOf(providerAt(helper, SOURCE)));
                })
                .thenExecute(() -> {
                    Object grid = gridAt(helper);
                    long made = inTheNetwork(grid, alloy);
                    LOGGER.info("[compat] an ae2 job of four alloys over four metallurgic infusers with two pads each: done {} ticks "
                                    + "after it was submitted, {} alloy in the network, {} infusers fed, at most {} copper in one at once",
                            helper.getTick() - submittedAt[0], made, fedCopper.size(), mostCopperAtOnce[0]);
                    helper.assertValueEqual(made, 4L, "the job's four alloys are in the network");
                    helper.assertValueEqual(inTheNetwork(grid, Items.COPPER_INGOT) + inTheNetwork(grid, Items.REDSTONE), 0L,
                            "every copper and redstone was spent");
                    helper.assertValueEqual(fedCopper.size(), INFUSERS.size(), "each infuser got a pattern");
                    helper.assertValueEqual(mostCopperAtOnce[0], 1, "and none ever held a second while blocking");
                    Object provider = providerAt(helper, SOURCE);
                    helper.assertValueEqual(stillInTheProvider(provider, Items.COPPER_INGOT) + stillInTheProvider(provider, Items.REDSTONE)
                            + stillInTheProvider(provider, alloy), 0, "nothing is left in the provider");
                    for (BlockPos infuser : INFUSERS) {
                        helper.assertValueEqual(heldBy(helper, infuser, Items.COPPER_INGOT) + heldBy(helper, infuser, Items.REDSTONE)
                                + heldBy(helper, infuser, alloy), 0, "nothing is left in the infuser at " + infuser);
                    }
                    helper.assertValueEqual(onTheFloor(helper, Items.COPPER_INGOT) + onTheFloor(helper, Items.REDSTONE)
                            + onTheFloor(helper, alloy), 0, "none of it on the floor");
                })
                .thenSucceed();
    }

    /** Tops up each infuser's buffer from below, as a creative cell under it would. */
    private static void powerTheInfusers(GameTestHelper helper) {
        for (BlockPos infuser : INFUSERS) {
            IEnergyStorage power = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                    helper.absolutePos(infuser), Direction.DOWN);
            helper.assertTrue(power != null && power.canReceive(), "the rig: the infuser at " + infuser + " takes power from below");
            for (int call = 0; call < 20 && power.getEnergyStored() < power.getMaxEnergyStored(); call++) {
                if (power.receiveEnergy(1_000_000, false) <= 0) {
                    break;
                }
            }
        }
    }

    /** The first padded face of a Mekanism machine that takes every one of these items and not that one, as it ships. */
    static Direction faceThatTakes(GameTestHelper helper, BlockPos machine, List<Item> wanted, Item not) {
        StringBuilder seen = new StringBuilder();
        for (Direction side : PADDED) {
            IItemHandler items = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(machine), side);
            boolean takesWanted = items != null;
            for (Item item : wanted) {
                takesWanted &= items != null && ItemHandlerHelper.insertItem(items, new ItemStack(item), true).isEmpty();
            }
            boolean takesNot = items != null && ItemHandlerHelper.insertItem(items, new ItemStack(not), true).isEmpty();
            seen.append(' ').append(side.getName()).append(takesWanted ? "+" : "-").append(takesNot ? "+" : "-");
            if (takesWanted && !takesNot) {
                return side;
            }
        }
        throw new GameTestAssertException("the rig: no face of " + machine + " takes " + wanted + " and not " + not + ":" + seen);
    }

    /** What a machine of another mod holds of an item, every slot, as it shows them to nobody in particular. */
    static int heldBy(GameTestHelper helper, BlockPos pos, Item item) {
        IItemHandler items = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(pos), null);
        int found = 0;
        for (int slot = 0; items != null && slot < items.getSlots(); slot++) {
            if (items.getStackInSlot(slot).is(item)) {
                found += items.getStackInSlot(slot).getCount();
            }
        }
        return found;
    }

    /**
     * Around the provider at {@code SOURCE}, as a player lays a first autocrafting network: a
     * creative energy cell behind it, a drive with a 1k item cell on one side of the cell and a
     * 1k crafting storage, a CPU of its own, on the other. Neither touches the provider, which
     * pushes into everything beside it that takes items. The cell goes in as the drive's window
     * puts it in, into the drive's own inventory.
     */
    static void aCraftingNetworkAroundAProvider(GameTestHelper helper) {
        BlockPos drive = SOURCE.north().west();
        place(helper, SOURCE, "ae2:pattern_provider", Direction.SOUTH);
        place(helper, SOURCE.north(), "ae2:creative_energy_cell", Direction.SOUTH);
        place(helper, drive, "ae2:drive", Direction.SOUTH);
        place(helper, SOURCE.north().east(), "ae2:1k_crafting_storage", Direction.SOUTH);
        Object inventory = call(AE2_DRIVE, helper.getBlockEntity(drive), "getInternalInventory");
        ItemStack left = (ItemStack) call(AE2_INVENTORY, inventory, "addItems", new ItemStack(item("ae2:item_storage_cell_1k")));
        helper.assertTrue(left.isEmpty(), "the rig: the drive takes the cell");
    }

    private static Object gridAt(GameTestHelper helper) {
        return gridAt(helper, SOURCE);
    }

    /** The network of the pattern provider at {@code provider}. */
    static Object gridAt(GameTestHelper helper, BlockPos provider) {
        Object grid = call(AE2_PROVIDER_LOGIC, providerAt(helper, provider), "getGrid");
        if (grid == null) {
            throw new GameTestAssertException("the rig: the provider at " + provider + " is on no network");
        }
        return grid;
    }

    /**
     * What a terminal hands AE2 when a player asks for a craft: who asks, and the terminal's own
     * node on the network, here the provider's. A request with no node is worked out against the
     * network's stock alone, and everything it would have to craft comes back missing.
     */
    private static Object aTerminalsRequest(GameTestHelper helper) {
        return aTerminalsRequest(helper, SOURCE);
    }

    /** {@code aTerminalsRequest}, through the node of the block at {@code on}. */
    static Object aTerminalsRequest(GameTestHelper helper, BlockPos on) {
        Class<?> type = foreign(AE2_REQUESTER);
        Object source = nobody();
        Object node = call(AE2_ACTION_HOST, helper.getBlockEntity(on), "getActionableNode");
        if (node == null) {
            throw new GameTestAssertException("the rig: the block at " + on + " has no node on the network");
        }
        return Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (proxy, method, arguments) ->
                switch (method.getName()) {
                    case "getActionSource" -> source;
                    case "getGridNode" -> node;
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == arguments[0];
                    case "toString" -> "a gametest's request";
                    default -> null;
                });
    }

    static Object resultOf(Future<?> calculation) {
        try {
            return calculation.get();
        } catch (InterruptedException thrown) {
            Thread.currentThread().interrupt();
            throw new GameTestAssertException("the rig: interrupted waiting for AE2's calculation");
        } catch (ExecutionException thrown) {
            throw new GameTestAssertException("the rig: AE2's calculation threw " + thrown.getCause());
        }
    }

    static long intoTheNetwork(Object grid, Item item, long amount) {
        return (Long) call(AE2_ME_STORAGE, storageOf(grid), "insert", key(item), amount, ae2Enum(AE2_ACTIONABLE, "MODULATE"), nobody());
    }

    /** How many of that many it would take. */
    static long fitsIntoTheNetwork(Object grid, Item item, long amount) {
        return (Long) call(AE2_ME_STORAGE, storageOf(grid), "insert", key(item), amount, ae2Enum(AE2_ACTIONABLE, "SIMULATE"), nobody());
    }

    static long outOfTheNetwork(Object grid, Item item, long amount) {
        return (Long) call(AE2_ME_STORAGE, storageOf(grid), "extract", key(item), amount, ae2Enum(AE2_ACTIONABLE, "MODULATE"), nobody());
    }

    static long inTheNetwork(Object grid, Item item) {
        return (Long) call(AE2_ME_STORAGE, storageOf(grid), "extract", key(item), Long.MAX_VALUE,
                ae2Enum(AE2_ACTIONABLE, "SIMULATE"), nobody());
    }

    private static boolean aCpuIsBusy(GameTestHelper helper) {
        return aCpuIsBusy(gridAt(helper));
    }

    static boolean aCpuIsBusy(Object grid) {
        for (Object cpu : (Iterable<?>) call(AE2_CRAFTING, call(AE2_GRID, grid, "getCraftingService"), "getCpus")) {
            if ((Boolean) call(AE2_CPU, cpu, "isBusy")) {
                return true;
            }
        }
        return false;
    }

    /** A KeyCounter as its entries, which its own toString does not show. */
    static String listed(Object counter) {
        List<String> entries = new ArrayList<>();
        for (Object entry : (Iterable<?>) counter) {
            entries.add(String.valueOf(entry));
        }
        return entries.toString();
    }

    static Object storageOf(Object grid) {
        return call(AE2_STORAGE, call(AE2_GRID, grid, "getStorageService"), "getInventory");
    }

    static Object key(Item item) {
        return call(AE2_ITEM_KEY, null, "of", item);
    }

    static Object nobody() {
        return call(AE2_ACTION_SOURCE, null, "empty");
    }

    static Object ae2Field(String type, String name) {
        try {
            return foreign(type).getField(name).get(null);
        } catch (ReflectiveOperationException thrown) {
            throw new GameTestAssertException("no " + type + "." + name + ": another version of the mod?");
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static Object ae2Enum(String type, String name) {
        return Enum.valueOf((Class) foreign(type), name);
    }

    /** What a machine of ours holds of an item, inputs and outputs. */
    private static int itemsIn(GameTestHelper helper, BlockPos pos, Item item) {
        if (!(helper.getBlockEntity(pos) instanceof MachineBlockEntity machine) || machine.itemsForSide(null) == null) {
            throw new GameTestAssertException("the rig: no machine with items at " + pos);
        }
        IItemHandler items = machine.itemsForSide(null);
        int found = 0;
        for (int slot = 0; slot < items.getSlots(); slot++) {
            if (items.getStackInSlot(slot).is(item)) {
                found += items.getStackInSlot(slot).getCount();
            }
        }
        return found;
    }

    // ------------------------------------------------------------------ the bench world's stations of other mods

    /**
     * The bench world's Pipez stop: the pipe benchmark's hall and its Pipez rig, built where no
     * test stands and held to the matched job ({@link BenchStations#prove}).
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = "empty", batch = BenchStations.BATCH, timeoutTicks = 900)
    public static void pipezDoesTheMatchedJobAtItsStation(GameTestHelper helper) {
        BenchStations.prove(helper, "pipez");
    }

    /** The same for the Logistics Network stop. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = "empty", batch = BenchStations.BATCH, timeoutTicks = 900)
    public static void logisticsNetworkDoesTheMatchedJobAtItsStation(GameTestHelper helper) {
        BenchStations.prove(helper, "logistics_network");
    }

    /**
     * The showroom with its mods area ({@link ShowroomMods}): every rig of the other mods seen
     * running on the base's power and stock, then the Create rig's lever pulled and both AE2
     * jobs asked for at the terminal, each delivered. Three slots past the plain showroom's, so
     * the two never share a heat pocket.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = "empty", batch = BenchStations.BATCH, timeoutTicks = 8000)
    public static void theShowroomsModsRunOnTheirOwn(GameTestHelper helper) {
        ShowroomStations.prove(helper, (BenchStations.all().size() + 3) * BenchStations.FAR_STEP, true);
    }

    // ------------------------------------------------------------------ Infinity Legacy II's other mods

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void anImmersiveCrateTakesASendAndGivesItBack(GameTestHelper helper) {
        itemsThereAndBack(helper, "immersiveengineering:crate");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aModernIndustrializationChestTakesASendAndGivesItBack(GameTestHelper helper) {
        itemsThereAndBack(helper, "modern_industrialization:configurable_chest");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aModernIndustrializationBarrelGivesAWholeSendEverySend(GameTestHelper helper) {
        aDeepSlotGives(helper, "modern_industrialization:bronze_barrel", 2_048);
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aModernIndustrializationBarrelTakesAWholeSendEverySend(GameTestHelper helper) {
        aDeepSlotTakes(helper, "modern_industrialization:bronze_barrel", 2_048);
    }

    /** A slot of {@code Integer.MAX_VALUE}: the room a send works out must not overflow. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aQuantumBarrelTakesAWholeSendEverySend(GameTestHelper helper) {
        aDeepSlotTakes(helper, "modern_industrialization:quantum_barrel", 4_096);
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aQuantumBarrelGivesAWholeSendEverySend(GameTestHelper helper) {
        aDeepSlotGives(helper, "modern_industrialization:quantum_barrel", 4_096);
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aModernIndustrializationTankTakesASendAndGivesItBack(GameTestHelper helper) {
        fluidThereAndBack(helper, "modern_industrialization:bronze_tank");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aModernIndustrializationNineTankTakesASendAndGivesItBack(GameTestHelper helper) {
        fluidThereAndBack(helper, "modern_industrialization:configurable_tank");
    }

    /**
     * Immersive Engineering's barrels hand their tank to the top and the bottom and to no side,
     * and as placed the top only takes and the bottom only gives: a send goes in through a pad on
     * the lid and comes back through a pad underneath.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void anImmersiveBarrelTakesThroughItsLidAndGivesThroughItsFoot(GameTestHelper helper) {
        Tanks ours = behindAPad(helper, SOURCE, new Tanks(16_000, new FluidStack(Fluids.WATER, 4_000)));
        PadFace[] lid = new PadFace[1];
        PadFace[] foot = new PadFace[1];
        helper.startSequence()
                .thenExecute(() -> {
                    place(helper, NEAR, "immersiveengineering:metal_barrel", Direction.SOUTH);
                    lid[0] = padOn(helper, NEAR, Direction.UP);
                    foot[0] = padOn(helper, NEAR, Direction.DOWN);
                })
                .thenIdle(5)
                .thenExecute(() -> sendTo(helper, TransferKind.FLUID, lid[0]))
                .thenIdle(100)
                .thenExecute(() -> {
                    helper.assertValueEqual(fluidInside(helper, NEAR, Fluids.WATER), 4_000L, "all of it arrives in the barrel");
                    helper.assertValueEqual(ours.amountOf(Fluids.WATER), 0, "and none stays behind");
                    lid[0].link(ITEMS, TransferKind.FLUID).setRole(false, false);
                    LogicPadTests.manager(helper).join(foot[0], face(helper, SOURCE_PAD).networkId());
                    turnRound(helper, TransferKind.FLUID, foot[0]);
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    helper.assertValueEqual(ours.amountOf(Fluids.WATER), 4_000, "all of it comes back");
                    helper.assertValueEqual(fluidInside(helper, NEAR, Fluids.WATER), 0L, "out of the barrel");
                })
                .thenSucceed();
    }

    /** An Immersive capacitor as placed takes on its top and gives on no face until a hammer says so. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void anImmersiveCapacitorTakesChargeThroughItsTop(GameTestHelper helper) {
        energyGoesIn(helper, "immersiveengineering:capacitor_lv", Direction.UP);
    }

    /**
     * An RFTools cell as placed takes on no face (every face NONE, though {@code canReceive()}
     * answers true on all six): a click with its Smart Wrench sets a face to input, and charge
     * goes in there.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void anRfToolsCellTakesChargeOnAFaceItsWrenchSetToInput(GameTestHelper helper) {
        energyGoesIn(helper, "rftoolspower:cell1", Direction.SOUTH, "rftoolsbase:smartwrench");
    }

    /**
     * A modular storage hands nothing to a pipe or a pad until a storage module is in its card
     * slot AND the lock of its window is on: RFTools Storage refuses every insert and extract
     * through a face of a storage that is not locked (the lock is what keeps the module in
     * under a mover). A player does both through the window. The pad is on the block and
     * sending BEFORE either, so whatever the pad learnt of the shut block must not outlive it:
     * with no module, and with a module and no lock, nothing a pad sent is lost; locked, the
     * whole send arrives and comes back.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 500)
    public static void anRfToolsModularStorageTakesASendOnceItsModuleIsInAndLocked(GameTestHelper helper) {
        Container barrel = LogicPadTests.barrel(helper, SOURCE);
        for (int slot = 0; slot < 3; slot++) {
            barrel.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
        helper.startSequence()
                .thenExecute(() -> store(helper, NEAR, "rftoolsstorage:modular_storage", Direction.SOUTH))
                .thenIdle(5)
                .thenExecute(() -> {
                    topTier(helper, SOURCE_PAD);
                    topTier(helper, NEAR_PAD);
                    send(helper, TransferKind.ITEM);
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    nothingLeftTheBarrelForTheModularStorage(helper, "no module");
                    aStorageModuleGoesInThroughTheWindow(helper, NEAR);
                })
                // Longer than the wait after a pass that moved nothing, so the pad has asked again.
                .thenIdle(60)
                .thenExecute(() -> {
                    nothingLeftTheBarrelForTheModularStorage(helper, "a module and no lock");
                    aModularStorageIsLockedAsItsWindowLocksIt(helper, NEAR);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(held(helper, NEAR, Items.COBBLESTONE), 192L,
                        "with the module in and the lock on, all of it arrives in the modular storage"))
                .thenExecute(() -> {
                    helper.assertValueEqual(LogicPadTests.count(helper, SOURCE, Items.COBBLESTONE), 0, "and none stays behind");
                    turnRound(helper, TransferKind.ITEM);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(LogicPadTests.count(helper, SOURCE, Items.COBBLESTONE), 192,
                        "all of it comes back out of the modular storage"))
                .thenExecute(() -> {
                    helper.assertValueEqual(held(helper, NEAR, Items.COBBLESTONE), 0L, "none is left in the modular storage");
                    helper.assertValueEqual(onTheFloor(helper, Items.COBBLESTONE), 0, "none of it on the floor");
                })
                .thenSucceed();
    }

    /**
     * A source that never runs dry behind an ultimate pad, so the pad asks for
     * {@code Integer.MAX_VALUE} FE in one call and the capacitor answers it in full: the receiver
     * fills to its brim and nothing in the sum overflows. The second injector is from when moving
     * energy paid a toll (until 2026-12-15) and one full one paid it on less than that.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void anImmersiveCreativeCapacitorFillsAReceiverAtTheTopTier(GameTestHelper helper) {
        Battery ours = behindAPad(helper, SOURCE, new Battery(1_000_000, 0, Integer.MAX_VALUE));
        helper.startSequence()
                .thenExecute(() -> store(helper, APART, "immersiveengineering:capacitor_creative", Direction.SOUTH))
                .thenIdle(5)
                .thenExecute(() -> {
                    sendTo(helper, TransferKind.ENERGY, APART_PAD);
                    LogicPadTests.manager(helper).joinInjector(LogicPadTests.injectorAt(helper, SECOND_INJECTOR),
                            face(helper, SOURCE_PAD).networkId());
                    turnRound(helper, TransferKind.ENERGY, APART_PAD);
                    topTier(helper, SOURCE_PAD);
                    topTier(helper, APART_PAD);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertValueEqual(ours.stored(), 1_000_000L, "the receiver is full");
                    helper.assertValueEqual(energyHeld(helper, APART), (long) Integer.MAX_VALUE, "and the capacitor still answers in full");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ Just Dire Things

    /** Forty-one slots laid out as a player's inventory: a send goes in and comes back. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aJustDireInventoryHolderTakesASendAndGivesItBack(GameTestHelper helper) {
        itemsThereAndBack(helper, "justdirethings:inventory_holder");
    }

    /**
     * A generator that only gives: coal sent into it through the pad on its face burns, and
     * the same pad sends what it makes to a battery two blocks away, which touches nothing
     * that could have handed it a charge. No coal is lost on the way in.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 600)
    public static void aJustDireGeneratorIsFuelledThroughItsPadAndGivesItsPowerThroughIt(GameTestHelper helper) {
        BlockPos away = new BlockPos(4, 1, 1);
        int power = ITEMS + 1;
        LogicPadTests.barrel(helper, SOURCE).setItem(0, new ItemStack(Items.COAL, 8));
        Battery battery = new Battery(10_000_000, 0, 100_000);
        helper.startSequence()
                .thenExecute(() -> {
                    store(helper, NEAR, "justdirethings:generatort1", Direction.SOUTH);
                    behindAPad(helper, away, battery);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertValueEqual(battery.stored(), 0L, "the rig: the battery starts flat and nothing beside it fills it");
                    send(helper, TransferKind.ITEM);
                    LinkNetworkManager manager = LogicPadTests.manager(helper);
                    UUID network = face(helper, SOURCE_PAD).networkId();
                    manager.join(face(helper, away.south()), network);
                    face(helper, NEAR_PAD).link(power, TransferKind.ENERGY).setRole(false, true);
                    face(helper, NEAR_PAD).link(power, TransferKind.ENERGY).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
                    face(helper, away.south()).link(power, TransferKind.ENERGY).setRole(true, false);
                })
                .thenWaitUntil(() -> helper.assertTrue(battery.stored() > 0, "what the generator makes arrives in the battery"))
                .thenExecute(() -> {
                    int inBarrel = LogicPadTests.count(helper, SOURCE, Items.COAL);
                    long inGenerator = held(helper, NEAR, Items.COAL);
                    LOGGER.info("[compat] the Just Dire generator: {} coal still in the barrel, {} in the generator, {} FE in the battery",
                            inBarrel, inGenerator, battery.stored());
                    helper.assertTrue(inBarrel < 8, "coal went into the generator through the pad, but " + inBarrel + " of 8 is in the barrel");
                    helper.assertTrue(inBarrel + inGenerator >= 7, "at most the one piece burning is gone, but " + inBarrel
                            + " is in the barrel and " + inGenerator + " in the generator");
                    helper.assertValueEqual(onTheFloor(helper, Items.COAL), 0, "none of it on the floor");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the FTB pack's CurseForge mods

    /** A chest of 104 slots, each a stack. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aProjectEAlchemicalChestTakesASendAndGivesItBack(GameTestHelper helper) {
        itemsThereAndBack(helper, "projecte:alchemical_chest");
    }

    /**
     * A dock holds nothing of its own and hands out the dank put into it. A dank has no
     * inventory until it is first opened (a right-click in the air gives it its frequency), so
     * the player opens it, closes it and puts it in with a plain right-click on the dock; then a
     * send goes into the dank and comes back. A dank never opened offers the dock nothing.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aDankInItsDockTakesASendAndGivesItBack(GameTestHelper helper) {
        itemsThereAndBack(helper, "dankstorage:dock", () -> {
            ServerPlayer player = aPlayerWhoCanBeToldThings(helper);
            ItemStack dank = new ItemStack(item("dankstorage:dank_1"));
            player.setItemInHand(InteractionHand.MAIN_HAND, dank);
            player.setShiftKeyDown(false);
            player.gameMode.useItem(player, helper.getLevel(), dank, InteractionHand.MAIN_HAND);
            player.closeContainer();
            helper.assertTrue(((Number) call("tfar.dankstorage.item.DankItem", null, "getFrequency", dank)).intValue() >= 0,
                    "the rig: the dank opened once has a frequency");
            LogicPadTests.rightClick(helper, player, NEAR, false);
            helper.assertTrue(player.getMainHandItem().isEmpty(), "the rig: the dank went into the dock");
        });
    }

    /**
     * An entangled block hands out the block it is bound to. A player binds it the way the mod
     * says: a crouching click with the binder on a barrel apart from it, then a click on the
     * entangled block. A send to the entangled block lands in that barrel and comes back.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void anEntangledBlockPassesASendToItsBarrelAndBack(GameTestHelper helper) {
        itemsThereAndBack(helper, "entangled:block", () -> {
            helper.setBlock(APART, Blocks.BARREL);
            ServerPlayer player = aPlayerWhoCanBeToldThings(helper);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item("entangled:item")));
            LogicPadTests.rightClick(helper, player, APART, true);
            LogicPadTests.rightClick(helper, player, NEAR, false);
            helper.assertTrue(helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(NEAR), Direction.SOUTH) != null,
                    "the rig: the entangled block is bound to the barrel and hands it out");
        });
    }

    /** A DimStorage chest on its default frequency; no other test of the run uses that frequency. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aDimensionalChestTakesASendAndGivesItBack(GameTestHelper helper) {
        itemsThereAndBack(helper, "dimstorage:dimensional_chest");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void aDimensionalTankTakesASendAndGivesItBack(GameTestHelper helper) {
        fluidThereAndBack(helper, "dimstorage:dimensional_tank");
    }

    /** 260 slots and a furnace of its own that runs on FE; unpowered, the furnace does nothing to the cobblestone. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 200)
    public static void aDraconiumChestTakesASendAndGivesItBack(GameTestHelper helper) {
        itemsThereAndBack(helper, "draconicevolution:draconium_chest");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void anOritechTankTakesASendAndGivesItBack(GameTestHelper helper) {
        fluidThereAndBack(helper, "oritech:small_tank_block");
    }

    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 400)
    public static void anIntegratedDynamicsBatteryTakesChargeAndGivesItBack(GameTestHelper helper) {
        energyThereAndBack(helper, "integrateddynamics:energy_battery");
    }

    /**
     * An Apothic spawner a player has raised with a fermented spider eye pays the siphon for
     * the mobs it now releases: the siphon reads the spawner, never a table of its own.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 300)
    public static void aSiphonReadsAnApothicSpawnerAPlayerRaised(GameTestHelper helper) {
        int[] count = new int[1];
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(SPAWNER, Blocks.SPAWNER);
                    helper.assertTrue(foreign("dev.shadowsoffire.apothic_spawners.block.ApothSpawnerTile").isInstance(helper.getBlockEntity(SPAWNER)),
                            "the rig: Apothic Spawners has the spawner block");
                    ServerPlayer player = aPlayerWhoCanBeToldThings(helper);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FERMENTED_SPIDER_EYE));
                    LogicPadTests.rightClick(helper, player, SPAWNER, false);
                    count[0] = spawnerTag(helper).getShort("SpawnCount");
                    helper.assertTrue(count[0] > 4, "the rig: the eye raised the spawner's count, which is " + count[0]);
                    helper.setBlock(SIPHON, ModBlocks.SPAWNER_SIPHON.get());
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    SpawnerSiphonBlockEntity siphon = (SpawnerSiphonBlockEntity) helper.getBlockEntity(SIPHON);
                    helper.assertValueEqual(siphon.spawnCount(), count[0], "the siphon reads the count the player gave the spawner");
                    int average = siphon.averageDelay();
                    helper.assertValueEqual(siphon.ratedEnergyPerTick(),
                            (int) ((siphon.energyPerSpawn() * (long) count[0] + average - 1) / average),
                            "and is paid for every mob of it");
                })
                .thenSucceed();
    }

    /**
     * An Apothic spawner that ignores players and spawns every second or two, first left alone so
     * the rig is seen to spawn, then with a siphon beside it: it spawns nothing more. Apothic runs
     * its own spawner logic, and the countdown the siphon writes has to reach it.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 600)
    public static void aSiphonHoldsAnApothicSpawnerShut(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    helper.setBlock(SPAWNER, Blocks.SPAWNER);
                    ServerPlayer player = aPlayerWhoCanBeToldThings(helper);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHER_STAR));
                    LogicPadTests.rightClick(helper, player, SPAWNER, false);
                    helper.assertTrue(player.getMainHandItem().isEmpty(), "the rig: the nether star went into the spawner");
                    SpawnerBlockEntity spawner = (SpawnerBlockEntity) helper.getBlockEntity(SPAWNER);
                    spawner.setEntityId(EntityType.ARMOR_STAND, helper.getLevel().getRandom());
                    CompoundTag tag = spawnerTag(helper);
                    tag.putShort("MinSpawnDelay", (short) 20);
                    tag.putShort("MaxSpawnDelay", (short) 40);
                    tag.putShort("Delay", (short) 20);
                    spawner.getSpawner().load(helper.getLevel(), spawner.getBlockPos(), tag);
                })
                .thenWaitUntil(() -> helper.assertTrue(armorStands(helper) > 0, "the rig: the spawner spawns with no siphon beside it"))
                .thenExecute(() -> {
                    killArmorStands(helper);
                    helper.setBlock(SIPHON, ModBlocks.SPAWNER_SIPHON.get());
                })
                .thenIdle(15)
                .thenExecute(() -> killArmorStands(helper))
                .thenIdle(200)
                .thenExecute(() -> {
                    int spawned = armorStands(helper);
                    killArmorStands(helper);
                    helper.assertValueEqual(spawned, 0, "armor stands the spawner spawned with the siphon beside it");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the rigs

    /** Charge into a block whose faces only take, as placed: it arrives and none goes missing. */
    private static void energyGoesIn(GameTestHelper helper, String id, Direction side) {
        energyGoesIn(helper, id, side, null);
    }

    /** @param wrenchId a wrench the player first clicks that face with, standing, or null */
    private static void energyGoesIn(GameTestHelper helper, String id, Direction side, @Nullable String wrenchId) {
        Battery ours = behindAPad(helper, SOURCE, new Battery(10_000_000, 1_000_000, 100_000));
        PadFace[] pad = new PadFace[1];
        helper.startSequence()
                .thenExecute(() -> {
                    place(helper, APART, id, Direction.SOUTH);
                    if (wrenchId != null) {
                        wrench(helper, APART, side, wrenchId);
                        IEnergyStorage there = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(APART), side);
                        helper.assertTrue(there != null && there.receiveEnergy(1_000, true) > 0,
                                "the rig: after a click with " + wrenchId + " the " + side + " face of the " + id + " takes charge");
                    }
                    pad[0] = padOn(helper, APART, side);
                })
                .thenIdle(5)
                .thenExecute(() -> sendTo(helper, TransferKind.ENERGY, pad[0]))
                .thenIdle(100)
                .thenExecute(() -> {
                    long arrived = energyHeld(helper, APART);
                    helper.assertTrue(arrived > 0, "charge arrives in the " + id + " through its " + side + " face");
                    helper.assertValueEqual(ours.stored() + arrived, 1_000_000L, "and every FE is at one end or the other");
                })
                .thenSucceed();
    }

    /** Three stacks out of a barrel into the store and, the roles turned round, back again. */
    private static void itemsThereAndBack(GameTestHelper helper, String id) {
        itemsThereAndBack(helper, id, () -> {
        });
    }

    /** The same, with what a player does to the store once it is placed. */
    private static void itemsThereAndBack(GameTestHelper helper, String id, Runnable thenAPlayer) {
        Container barrel = LogicPadTests.barrel(helper, SOURCE);
        barrel.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        barrel.setItem(1, new ItemStack(Items.COBBLESTONE, 64));
        barrel.setItem(2, new ItemStack(Items.COBBLESTONE, 64));
        helper.startSequence()
                .thenExecute(() -> {
                    store(helper, NEAR, id, Direction.SOUTH);
                    thenAPlayer.run();
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    topTier(helper, SOURCE_PAD);
                    topTier(helper, NEAR_PAD);
                    send(helper, TransferKind.ITEM);
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    helper.assertValueEqual(held(helper, NEAR, Items.COBBLESTONE), 192L, "all of it arrives in the " + id);
                    helper.assertValueEqual(LogicPadTests.count(helper, SOURCE, Items.COBBLESTONE), 0, "and none stays behind");
                    turnRound(helper, TransferKind.ITEM);
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    helper.assertValueEqual(LogicPadTests.count(helper, SOURCE, Items.COBBLESTONE), 192, "all of it comes back");
                    helper.assertValueEqual(held(helper, NEAR, Items.COBBLESTONE), 0L, "out of the " + id);
                    helper.assertValueEqual(onTheFloor(helper, Items.COBBLESTONE), 0, "none of it on the floor");
                })
                .thenSucceed();
    }

    /** A top-tier pad on a real deep slot: twenty ticks are four sends of 2,048, so all of it is across. */
    private static void aDeepSlotGives(GameTestHelper helper, String id, int count) {
        DeepSlots bin = behindAPad(helper, NEAR, new DeepSlots(1, 1_000_000, false));
        helper.startSequence()
                .thenExecute(() -> store(helper, SOURCE, id, Direction.SOUTH))
                .thenIdle(5)
                .thenExecute(() -> {
                    fill(helper, SOURCE, Items.COBBLESTONE, count);
                    topTier(helper, SOURCE_PAD);
                    topTier(helper, NEAR_PAD);
                    send(helper, TransferKind.ITEM);
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertValueEqual(bin.total(), (long) count, "every one of the " + count + " is out of the " + id);
                    helper.assertValueEqual(held(helper, SOURCE, Items.COBBLESTONE), 0L, "which is empty");
                })
                .thenSucceed();
    }

    private static void aDeepSlotTakes(GameTestHelper helper, String id, int count) {
        DeepSlots bin = behindAPad(helper, SOURCE, new DeepSlots(1, 1_000_000, false).with(0, new ItemStack(Items.COBBLESTONE), count));
        helper.startSequence()
                .thenExecute(() -> store(helper, NEAR, id, Direction.SOUTH))
                .thenIdle(5)
                .thenExecute(() -> {
                    topTier(helper, SOURCE_PAD);
                    topTier(helper, NEAR_PAD);
                    send(helper, TransferKind.ITEM);
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertValueEqual(held(helper, NEAR, Items.COBBLESTONE), (long) count, "every one of the " + count + " is in the " + id);
                    helper.assertValueEqual(bin.total(), 0L, "and none stays behind");
                    helper.assertValueEqual(onTheFloor(helper, Items.COBBLESTONE), 0, "none of it on the floor");
                })
                .thenSucceed();
    }

    /** Four buckets of water into the tank and, the roles turned round, back again. */
    private static void fluidThereAndBack(GameTestHelper helper, String id) {
        Tanks ours = behindAPad(helper, SOURCE, new Tanks(8_000, new FluidStack(Fluids.WATER, 4_000)));
        helper.startSequence()
                .thenExecute(() -> store(helper, NEAR, id, Direction.SOUTH))
                .thenIdle(5)
                .thenExecute(() -> send(helper, TransferKind.FLUID))
                .thenIdle(100)
                .thenExecute(() -> {
                    helper.assertValueEqual(fluidHeld(helper, NEAR, Fluids.WATER), 4_000L, "all of it arrives in the " + id);
                    helper.assertValueEqual(ours.amountOf(Fluids.WATER), 0, "and none stays behind");
                    turnRound(helper, TransferKind.FLUID);
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    helper.assertValueEqual(ours.amountOf(Fluids.WATER), 4_000, "all of it comes back");
                    helper.assertValueEqual(fluidHeld(helper, NEAR, Fluids.WATER), 0L, "out of the " + id);
                })
                .thenSucceed();
    }

    /**
     * A charged block with a pad on its south face that only has its door open: nothing is
     * scheduled to draw from it, so whatever arrives at the other end the block pushed.
     *
     * @param chargedFrom the side the rig charges it through, or null for no side
     * @param slack       FE a read-back may be off by
     */
    private static void aBlockPushesItsChargeThroughTheDoor(GameTestHelper helper, String id,
                                                             @Nullable Direction chargedFrom, int slack) {
        Battery ours = behindAPad(helper, SOURCE, new Battery(10_000_000, 0, 100_000));
        long[] charged = new long[1];
        helper.startSequence()
                .thenExecute(() -> place(helper, APART, id, Direction.SOUTH))
                .thenIdle(2)
                .thenExecute(() -> {
                    IEnergyStorage in = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                            helper.absolutePos(APART), chargedFrom);
                    helper.assertTrue(in != null && in.canReceive(), "the rig: the " + id + " takes charge");
                    for (int call = 0; call < 2_000 && energyHeld(helper, APART) < 50_000; call++) {
                        if (in.receiveEnergy(50_000, false) <= 0) {
                            break;
                        }
                    }
                    charged[0] = energyHeld(helper, APART);
                    helper.assertTrue(charged[0] > 0, "the rig: the " + id + " is charged");
                    // The pad only now: the block pushes from the tick it has a neighbour that takes.
                    LogicPadTests.pad(helper, APART_PAD, Direction.NORTH);
                    LogicPadTests.linkAll(helper, SOURCE_PAD, APART_PAD);
                    face(helper, SOURCE_PAD).link(ITEMS, TransferKind.ENERGY).setRole(true, false);
                    PadChannel door = face(helper, APART_PAD).link(ITEMS, TransferKind.ENERGY);
                    door.setRole(false, false);
                    door.setPush(true);
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    long left = energyHeld(helper, APART);
                    LOGGER.info("[compat] the door of a pad on a {}: {} FE charged, {} left in it, {} at the other end",
                            id, charged[0], left, ours.stored());
                    helper.assertTrue(ours.stored() > 0, "what the " + id + " pushes into the pad arrives at the other end");
                    helper.assertTrue(Math.abs(charged[0] - left - ours.stored()) <= slack,
                            "and none is lost: " + (charged[0] - left) + " left the " + id + ", " + ours.stored() + " arrived");
                })
                .thenSucceed();
    }

    /** Charge into the cell and back, with every FE at one end or the other at each stop. */
    private static void energyThereAndBack(GameTestHelper helper, String id) {
        Battery ours = behindAPad(helper, SOURCE, new Battery(10_000_000, 1_000_000, 100_000));
        long[] midway = new long[1];
        helper.startSequence()
                .thenExecute(() -> store(helper, APART, id, Direction.SOUTH))
                .thenIdle(5)
                .thenExecute(() -> sendTo(helper, TransferKind.ENERGY, APART_PAD))
                .thenIdle(100)
                .thenExecute(() -> {
                    long arrived = energyHeld(helper, APART);
                    helper.assertTrue(arrived > 0, "charge arrives in the " + id);
                    helper.assertValueEqual(ours.stored() + arrived, 1_000_000L, "and every FE is at one end or the other");
                    midway[0] = ours.stored();
                    turnRound(helper, TransferKind.ENERGY, APART_PAD);
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    helper.assertTrue(ours.stored() > midway[0], "charge comes back out of the " + id);
                    helper.assertValueEqual(ours.stored() + energyHeld(helper, APART), 1_000_000L, "and still none is missing");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ helpers

    private static CompoundTag spawnerTag(GameTestHelper helper) {
        if (!(helper.getBlockEntity(SPAWNER) instanceof SpawnerBlockEntity spawner)) {
            throw new GameTestAssertException("the rig: no spawner at " + SPAWNER);
        }
        return spawner.getSpawner().save(new CompoundTag());
    }

    private static List<ArmorStand> armorStandList(GameTestHelper helper) {
        return Plot.all(helper, ArmorStand.class);
    }

    private static int armorStands(GameTestHelper helper) {
        return armorStandList(helper).size();
    }

    private static void killArmorStands(GameTestHelper helper) {
        armorStandList(helper).forEach(stand -> stand.discard());
    }

    /** The block of that id, from a mod that has to be here: a missing mod fails the test that wanted it. */
    static Block block(String id) {
        ResourceLocation key = ResourceLocation.parse(id);
        if (!ModList.get().isLoaded(key.getNamespace())) {
            throw new GameTestAssertException(key.getNamespace() + " is not loaded, and this test is about it");
        }
        return BuiltInRegistries.BLOCK.getOptional(key)
                .orElseThrow(() -> new GameTestAssertException("no block " + id));
    }

    static Item item(String id) {
        ResourceLocation key = ResourceLocation.parse(id);
        if (!ModList.get().isLoaded(key.getNamespace())) {
            throw new GameTestAssertException(key.getNamespace() + " is not loaded, and this test is about it");
        }
        return BuiltInRegistries.ITEM.getOptional(key)
                .orElseThrow(() -> new GameTestAssertException("no item " + id));
    }

    /**
     * Places the block as a player does: its item in hand, standing two blocks off on the side
     * the block is to face, a click on a plain block next to the spot. What the item carries
     * (Mekanism's side configuration) and what the block does when it is placed by someone both
     * happen. The rigs stand IN the platform's floor (a helper's y 1 is the template's y 0), so
     * the spot is emptied first and the block clicked is a floor block beside it, the one behind
     * the spot where there is one.
     */
    static void place(GameTestHelper helper, BlockPos pos, String id, Direction front) {
        place(helper, aPlayerWhoCanBeToldThings(helper), pos, id, front);
    }

    /**
     * The same by a player the rig already has. A connected test player among the pack's mods
     * holds some megabytes, and eight hundred of them ran the server out of memory.
     */
    static void place(GameTestHelper helper, ServerPlayer player, BlockPos pos, String id, Direction front) {
        Block block = block(id);
        ItemStack stack = new ItemStack(block.asItem());
        if (stack.isEmpty()) {
            throw new GameTestAssertException(id + " has no item to place it with");
        }
        ServerLevel level = helper.getLevel();
        aProfileCacheAsOnARealServer(level.getServer());
        helper.setBlock(pos, Blocks.AIR);
        Direction towards = null;
        for (Direction side : List.of(front.getOpposite(), Direction.DOWN, front.getClockWise(),
                front.getCounterClockWise(), front, Direction.UP)) {
            BlockState beside = helper.getBlockState(pos.relative(side));
            if (beside.isSolidRender(level, helper.absolutePos(pos.relative(side))) && !beside.hasBlockEntity()) {
                towards = side;
                break;
            }
        }
        BlockPos lent = null;
        if (towards == null) {
            // Everything round it is air or opens a window: a stone is lent for the click.
            towards = Arrays.stream(Direction.values()).filter(side -> helper.getBlockState(pos.relative(side)).isAir()).findFirst().orElse(null);
            lent = towards == null ? null : pos.relative(towards);
        }
        if (lent != null) {
            helper.setBlock(lent, Blocks.STONE);
        }
        if (towards == null) {
            throw new GameTestAssertException("the rig: no plain block beside " + pos + " to place " + id + " against");
        }
        BlockPos clicked = helper.absolutePos(pos.relative(towards));
        Vec3 stance = Vec3.atBottomCenterOf(helper.absolutePos(pos)).relative(front, 2);
        player.moveTo(stance.x, stance.y, stance.z, front.getOpposite().toYRot(), 0);
        player.setYHeadRot(front.getOpposite().toYRot());
        player.setShiftKeyDown(PLACED_CROUCHING.contains(id));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(clicked).relative(towards.getOpposite(), 0.5),
                towards.getOpposite(), clicked, false);
        try {
            player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND, hit);
        } catch (RuntimeException thrown) {
            // NeoForge collects what a click places and lets go of it after the click. A click that
            // dies in between leaves the level collecting for good, and every later test with it.
            level.captureBlockSnapshots = false;
            level.capturedBlockSnapshots.clear();
            LOGGER.error("[compat] {} threw when a player placed it", id, thrown);
            throw new GameTestAssertException(id + " threw when a player placed it: " + thrown);
        }
        if (lent != null) {
            helper.setBlock(lent, Blocks.AIR);
        }
        if (!helper.getBlockState(pos).is(block)) {
            throw new GameTestAssertException(id + " was not placed at " + pos + ", there is " + helper.getBlockState(pos));
        }
        if (OUTLIVES_ITS_CHUNK.contains(id)) {
            STANDING.add(helper.absolutePos(pos).immutable());
        }
    }

    /**
     * A click of a player's main hand on one face of a block, standing two blocks off that face.
     * Crouching, it lays the held block against one that opens a window when clicked.
     */
    static void click(GameTestHelper helper, ServerPlayer player, ItemStack stack, BlockPos on, Direction face,
                      boolean crouching) {
        ServerLevel level = helper.getLevel();
        BlockPos clicked = helper.absolutePos(on);
        Vec3 stance = Vec3.atBottomCenterOf(clicked).relative(face, 2);
        player.moveTo(stance.x, stance.y, stance.z, face.getOpposite().toYRot(), 0);
        player.setShiftKeyDown(crouching);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(clicked).relative(face, 0.5), face, clicked, false);
        try {
            player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND, hit);
        } catch (RuntimeException thrown) {
            // As in place: a click that dies leaves the level collecting block snapshots.
            level.captureBlockSnapshots = false;
            level.capturedBlockSnapshots.clear();
            throw new GameTestAssertException("a click with " + stack.getItem() + " on " + on + " threw " + thrown);
        }
    }

    /**
     * The test player of the other suites has no connection at all, which is a null where a real
     * player never has one: Refined Storage and Mekanism both tell whoever places a block
     * something. This one has a connection, and what is sent down it goes nowhere.
     */
    static ServerPlayer aPlayerWhoCanBeToldThings(GameTestHelper helper) {
        return LogicPadTests.withAConnection(helper, LogicPadTests.testPlayer(helper, "compat"));
    }

    /**
     * A gametest server is built without a profile cache ({@code GameTestServer.NO_SERVICES}) and
     * a real server never is. Mekanism asks it for the owner's name whenever a player places one
     * of its blocks, and the server dies of the null. So the compat run, and only it, gets an
     * empty cache behind a repository that finds nobody and never goes online. The field is final
     * and has no setter, hence the reflection; when that fails the test says so.
     */
    static void aProfileCacheAsOnARealServer(MinecraftServer server) {
        if (server.getProfileCache() != null) {
            return;
        }
        try {
            Field field = MinecraftServer.class.getDeclaredField("services");
            field.setAccessible(true);
            Services bare = (Services) field.get(server);
            GameProfileRepository nobody = (names, callback) -> {
            };
            GameProfileCache cache = new GameProfileCache(nobody, new File("usercache.json"));
            // As the server's own start does it: without these a name looked up is an exception, or anybody's.
            cache.setExecutor(server);
            GameProfileCache.setUsesAuthentication(true);
            field.set(server, new Services(bare.sessionService(), bare.servicesKeySet(), nobody, cache));
        } catch (ReflectiveOperationException | RuntimeException thrown) {
            throw new GameTestAssertException("the gametest server could not be given a profile cache: " + thrown);
        }
        if (server.getProfileCache() == null) {
            throw new GameTestAssertException("the gametest server still has no profile cache");
        }
    }

    // ------------------------------------------------------------------ AE2, by name

    static final String AE2_PROVIDER = "appeng.blockentity.crafting.PatternProviderBlockEntity";
    static final String AE2_PROVIDER_LOGIC = "appeng.helpers.patternprovider.PatternProviderLogic";
    static final String AE2_PATTERNS = "appeng.api.crafting.PatternDetailsHelper";
    static final String AE2_PATTERN = "appeng.api.crafting.IPatternDetails";
    static final String AE2_PATTERN_INPUT = "appeng.api.crafting.IPatternDetails$IInput";
    static final String AE2_INVENTORY = "appeng.api.inventories.InternalInventory";
    static final String AE2_STACK = "appeng.api.stacks.GenericStack";
    static final String AE2_ITEM_KEY = "appeng.api.stacks.AEItemKey";
    static final String AE2_FLUID_KEY = "appeng.api.stacks.AEFluidKey";
    static final String AE2_COUNTER = "appeng.api.stacks.KeyCounter";
    static final String AE2_DRIVE = "appeng.blockentity.storage.DriveBlockEntity";
    static final String AE2_GRID = "appeng.api.networking.IGrid";
    static final String AE2_CRAFTING = "appeng.api.networking.crafting.ICraftingService";
    static final String AE2_REQUESTER = "appeng.api.networking.crafting.ICraftingSimulationRequester";
    static final String AE2_STRATEGY = "appeng.api.networking.crafting.CalculationStrategy";
    static final String AE2_PLAN = "appeng.api.networking.crafting.ICraftingPlan";
    static final String AE2_SUBMITTED = "appeng.api.networking.crafting.ICraftingSubmitResult";
    static final String AE2_CPU = "appeng.api.networking.crafting.ICraftingCPU";
    static final String AE2_STORAGE = "appeng.api.networking.storage.IStorageService";
    static final String AE2_ME_STORAGE = "appeng.api.storage.MEStorage";
    static final String AE2_ACTION_SOURCE = "appeng.api.networking.security.IActionSource";
    static final String AE2_ACTIONABLE = "appeng.api.config.Actionable";
    static final String AE2_ACTION_HOST = "appeng.api.networking.security.IActionHost";
    static final String AE2_CONFIG = "appeng.api.util.IConfigManager";
    static final String AE2_SETTINGS = "appeng.api.config.Settings";
    static final String AE2_YES_NO = "appeng.api.config.YesNo";

    /**
     * A pattern provider at {@code SOURCE} on a network of its own (a creative energy cell behind
     * it, which is all an ad-hoc network needs), a pad on its south face with only the door open,
     * and a barrel with a receiving pad at {@code APART}. The network takes some eighty ticks to
     * come up; a provider pushes nothing before that.
     */
    private static void aPatternProviderBehindADoor(GameTestHelper helper) {
        place(helper, SOURCE, "ae2:pattern_provider", Direction.SOUTH);
        place(helper, SOURCE.north(), "ae2:creative_energy_cell", Direction.SOUTH);
        LogicPadTests.barrel(helper, APART);
        LogicPadTests.pad(helper, SOURCE_PAD, Direction.NORTH);
        LogicPadTests.linkAll(helper, SOURCE_PAD, APART_PAD);
        face(helper, APART_PAD).link(ITEMS, TransferKind.ITEM).setRole(true, false);
        PadChannel door = face(helper, SOURCE_PAD).link(ITEMS, TransferKind.ITEM);
        door.setRole(false, false);
        door.setPush(true);
    }

    /** In the Pattern Access Terminal a provider with a pad goes by the machine at the other end, as one beside that machine would. */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM)
    public static void aPatternProviderGoesByTheMachineBehindItsPad(GameTestHelper helper) {
        aPatternProviderBehindADoor(helper);
        Object group = call(AE2_PROVIDER_LOGIC, providerAt(helper, SOURCE), "getTerminalGroup");
        String kind = "appeng.api.implementations.blockentities.PatternContainerGroup";
        List<String> lines = new ArrayList<>();
        ((List<?>) call(kind, group, "tooltip")).forEach(line -> lines.add(PatternTargetTests.said((Component) line)));
        String says = "gui.actualgenerators.pattern_targets.";
        helper.assertValueEqual(PatternTargetTests.said((Component) call(kind, group, "name")), says + "pad[block.minecraft.barrel]",
                "a pattern provider with a pad that leads to a barrel goes by");
        helper.assertValueEqual(lines.toString(), List.of(says + "through", says + "network[" + face(helper, SOURCE_PAD).networkName() + "]").toString(),
                "and says below it");
        helper.assertValueEqual(((ItemStack) call(AE2_ITEM_KEY, call(kind, group, "icon"), "toStack")).getItem(), Items.BARREL, "its picture");
        helper.succeed();
    }

    /** The provider's logic, which is where AE2 keeps everything a provider does. */
    static Object providerAt(GameTestHelper helper, BlockPos pos) {
        BlockEntity blockEntity = helper.getBlockEntity(pos);
        if (blockEntity == null || !foreign(AE2_PROVIDER).isInstance(blockEntity)) {
            throw new GameTestAssertException("the rig: no pattern provider at " + pos + ", there is " + helper.getBlockState(pos));
        }
        return call(AE2_PROVIDER, blockEntity, "getLogic");
    }

    /**
     * Encodes a processing pattern of these ingredients (for one diamond, which nobody makes),
     * puts it into the provider and has the provider push it, with the ingredients a crafting CPU
     * would hand it.
     *
     * @return what the provider answered: whether it took the job
     */
    private static boolean pushAPattern(GameTestHelper helper, Object provider, ItemStack... ingredients) {
        return pushAPattern(helper, provider, ae2Stacks(List.of(ingredients)));
    }

    /** {@code pushAPattern}, of AE2's own stacks: items and fluids in one pattern. */
    static boolean pushAPattern(GameTestHelper helper, Object provider, List<Object> ingredients) {
        Object pattern = putAPatternOf(helper, provider, ingredients, ae2Stacks(List.of(new ItemStack(Items.DIAMOND))));
        Object[] inputs = (Object[]) call(AE2_PATTERN, pattern, "getInputs");
        helper.assertValueEqual(inputs.length, ingredients.size(), "the rig: the pattern has an input for each ingredient");
        Object holder = Array.newInstance(foreign(AE2_COUNTER), inputs.length);
        for (int index = 0; index < inputs.length; index++) {
            Object one = ((Object[]) call(AE2_PATTERN_INPUT, inputs[index], "getPossibleInputs"))[0];
            long amount = (Long) call(AE2_STACK, one, "amount") * (Long) call(AE2_PATTERN_INPUT, inputs[index], "getMultiplier");
            Object counter = make(AE2_COUNTER);
            call(AE2_COUNTER, counter, "add", call(AE2_STACK, one, "what"), amount);
            Array.set(holder, index, counter);
        }
        return (Boolean) call(AE2_PROVIDER_LOGIC, provider, "pushPattern", pattern, holder);
    }

    /**
     * Encodes a processing pattern of these ingredients and results and puts it into the
     * provider's first pattern slot.
     *
     * @return the pattern as the provider knows it
     */
    static Object putAPattern(GameTestHelper helper, Object provider, List<ItemStack> ingredients, List<ItemStack> results) {
        return putAPatternOf(helper, provider, ae2Stacks(ingredients), ae2Stacks(results));
    }

    private static Object putAPatternOf(GameTestHelper helper, Object provider, List<Object> ingredients, List<Object> results) {
        Object encoded = call(AE2_PATTERNS, null, "encodeProcessingPattern", ingredients, results);
        call(AE2_INVENTORY, call(AE2_PROVIDER_LOGIC, provider, "getPatternInv"), "setItemDirect", 0, encoded);
        call(AE2_PROVIDER_LOGIC, provider, "updatePatterns");
        List<?> known = (List<?>) call(AE2_PROVIDER_LOGIC, provider, "getAvailablePatterns");
        helper.assertValueEqual(known.size(), 1, "the rig: the provider knows the one pattern in it");
        return known.get(0);
    }

    /** A fluid as AE2 lists it in a pattern. */
    static Object ae2Fluid(FluidStack fluid) {
        return make(AE2_STACK, call(AE2_FLUID_KEY, null, "of", fluid.getFluid()), (long) fluid.getAmount());
    }

    /** So many millibuckets of a chemical as AE2 has them with Applied Mekanistics. */
    static Object ae2Chemical(GameTestHelper helper, ResourceLocation chemical, long amount) {
        Object kind = call("appeng.api.stacks.AEKeyTypes", null, "get", ResourceLocation.parse("appmek:chemical"));
        CompoundTag saved = new CompoundTag();
        saved.putString("id", chemical.toString());
        return make(AE2_STACK, call("appeng.api.stacks.AEKeyType", kind, "loadKeyFromTag", helper.getLevel().registryAccess(), saved), amount);
    }

    static List<Object> ae2Stacks(List<ItemStack> stacks) {
        List<Object> generic = new ArrayList<>();
        for (ItemStack stack : stacks) {
            generic.add(make(AE2_STACK, key(stack.getItem()), (long) stack.getCount()));
        }
        return generic;
    }

    static boolean busy(Object provider) {
        return (Boolean) call(AE2_PROVIDER_LOGIC, provider, "isBusy");
    }

    /** What a provider has not handed out yet, counted the way it would drop it if it were broken. */
    static int stillInTheProvider(Object provider, Item item) {
        List<ItemStack> drops = new ArrayList<>();
        call(AE2_PROVIDER_LOGIC, provider, "addDrops", drops);
        int found = 0;
        for (ItemStack stack : drops) {
            if (stack.is(item)) {
                found += stack.getCount();
            }
        }
        return found;
    }

    static String stateOf(Object provider) {
        return "on a network " + (call(AE2_PROVIDER_LOGIC, provider, "getGrid") != null) + ", patterns "
                + ((List<?>) call(AE2_PROVIDER_LOGIC, provider, "getAvailablePatterns")).size() + ", busy " + busy(provider);
    }

    /**
     * A public method of another mod's class, called by name: nothing here is compiled against
     * another mod. A method that is not there is another version of that mod, and the test that
     * wanted it fails saying so.
     */
    static @Nullable Object call(String type, @Nullable Object on, String name, Object... arguments) {
        for (Method method : foreign(type).getMethods()) {
            if (method.getName().equals(name) && fits(method.getParameterTypes(), arguments)) {
                try {
                    return method.invoke(on, arguments);
                } catch (InvocationTargetException thrown) {
                    LOGGER.error("[compat] {}.{} threw", type, name, thrown.getCause());
                    throw new GameTestAssertException(type + "." + name + " threw " + thrown.getCause());
                } catch (IllegalAccessException | RuntimeException thrown) {
                    throw new GameTestAssertException(type + "." + name + " cannot be called: " + thrown);
                }
            }
        }
        throw new GameTestAssertException("no " + type + "." + name + " for " + arguments.length
                + " such arguments: another version of the mod?");
    }

    static Object make(String type, Object... arguments) {
        for (Constructor<?> constructor : foreign(type).getConstructors()) {
            if (fits(constructor.getParameterTypes(), arguments)) {
                try {
                    return constructor.newInstance(arguments);
                } catch (ReflectiveOperationException | RuntimeException thrown) {
                    throw new GameTestAssertException("new " + type + " cannot be made: " + thrown);
                }
            }
        }
        throw new GameTestAssertException("no " + type + " made of " + arguments.length + " such arguments: another version of the mod?");
    }

    static Class<?> foreign(String type) {
        try {
            return Class.forName(type);
        } catch (ClassNotFoundException | LinkageError thrown) {
            throw new GameTestAssertException("no class " + type + ": the mod is missing, or another version of it");
        }
    }

    private static boolean fits(Class<?>[] wanted, Object[] given) {
        if (wanted.length != given.length) {
            return false;
        }
        for (int index = 0; index < wanted.length; index++) {
            Class<?> type = wanted[index] == long.class ? Long.class
                    : wanted[index] == int.class ? Integer.class
                    : wanted[index] == boolean.class ? Boolean.class
                    : wanted[index] == byte.class ? Byte.class : wanted[index];
            if (given[index] == null ? wanted[index].isPrimitive() : !type.isInstance(given[index])) {
                return false;
            }
        }
        return true;
    }

    /** The block placed by a player, with a pad on its south face, as every pad rig is laid. */
    private static void store(GameTestHelper helper, BlockPos pos, String id, Direction front) {
        place(helper, pos, id, front);
        LogicPadTests.pad(helper, pos.south(), Direction.NORTH);
    }

    /**
     * Sets a Refined Storage interface's first export slot the way a player does: an empty hand
     * opens its window, and a click on the slot with the stack on the cursor (the server half of
     * RS's own slot packet, {@code handleResourceSlotChange}) sets it to that item and count.
     */
    private static void exportFromARefinedStorageInterface(GameTestHelper helper, BlockPos pos, ItemStack wanted) {
        ServerPlayer player = aPlayerWhoCanBeToldThings(helper);
        click(helper, player, ItemStack.EMPTY, pos, Direction.UP, false);
        AbstractContainerMenu menu = player.containerMenu;
        helper.assertTrue(menu.getClass().getName().equals(RS_INTERFACE_MENU),
                "the rig: an empty hand on the interface opens its window, but the player has " + menu.getClass().getName());
        menu.setCarried(wanted.copy());
        call(RS_RESOURCE_MENU, menu, "handleResourceSlotChange", 0, false);
        menu.setCarried(ItemStack.EMPTY);
        player.closeContainer();
        String saved = saved(helper, pos);
        helper.assertTrue(saved.contains(BuiltInRegistries.ITEM.getKey(wanted.getItem()).toString()),
                "the rig: the interface's export slot holds " + wanted + ", but it saves as " + saved);
    }

    private static final String RS_INTERFACE_MENU = "com.refinedmods.refinedstorage.common.iface.InterfaceContainerMenu";
    private static final String RS_RESOURCE_MENU =
            "com.refinedmods.refinedstorage.common.support.containermenu.AbstractResourceContainerMenu";

    /**
     * A player opens the ME interface with an empty hand and clicks its first config slot with
     * this stack on the cursor. AE2's screen sends that click as its own packet, whose server
     * half is {@code AEBaseMenu.doAction}; a config slot keeps a copy and the cursor keeps the stack.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void stockAnAe2Interface(GameTestHelper helper, BlockPos pos, ItemStack wanted) {
        ServerPlayer player = aPlayerWhoCanBeToldThings(helper);
        click(helper, player, ItemStack.EMPTY, pos, Direction.UP, false);
        AbstractContainerMenu menu = player.containerMenu;
        helper.assertTrue(menu.getClass().getName().equals("appeng.menu.implementations.InterfaceMenu"),
                "the rig: an empty hand on the interface opens its window, but the player has " + menu.getClass().getName());
        Object config;
        try {
            config = foreign("appeng.menu.SlotSemantics").getField("CONFIG").get(null);
        } catch (ReflectiveOperationException thrown) {
            throw new GameTestAssertException("no appeng.menu.SlotSemantics.CONFIG: another version of AE2? " + thrown);
        }
        List<?> slots = (List<?>) call("appeng.menu.AEBaseMenu", menu, "getSlots", config);
        helper.assertTrue(slots != null && !slots.isEmpty(), "the rig: the interface's window has config slots");
        Slot first = (Slot) slots.getFirst();
        Object action = Enum.valueOf((Class) foreign("appeng.helpers.InventoryAction"), "PICKUP_OR_SET_DOWN");
        menu.setCarried(wanted.copy());
        call("appeng.menu.AEBaseMenu", menu, "doAction", player, action, first.index, 0L);
        menu.setCarried(ItemStack.EMPTY);
        player.closeContainer();
        String saved = saved(helper, pos);
        helper.assertTrue(saved.contains(BuiltInRegistries.ITEM.getKey(wanted.getItem()).toString()),
                "the rig: the interface's config holds " + wanted + ", but it saves as " + saved);
    }

    /**
     * A player opens the modular storage with an empty hand and sets a storage module, on the
     * cursor, into the slot of its window that takes one.
     */
    private static void aStorageModuleGoesInThroughTheWindow(GameTestHelper helper, BlockPos pos) {
        ServerPlayer player = aPlayerWhoCanBeToldThings(helper);
        click(helper, player, ItemStack.EMPTY, pos, Direction.UP, false);
        AbstractContainerMenu menu = player.containerMenu;
        helper.assertTrue(menu != player.inventoryMenu, "the rig: an empty hand on the modular storage opens its window");
        ItemStack module = new ItemStack(item("rftoolsstorage:storage_module0"));
        // The module's own slot is the one that takes a module and not a stone: the window's
        // other slots, the player's among them, are item handler slots that take anything.
        Slot card = null;
        for (Slot slot : menu.slots) {
            if (slot.mayPlace(module) && !slot.mayPlace(new ItemStack(Items.COBBLESTONE))) {
                card = slot;
                break;
            }
        }
        if (card == null) {
            throw new GameTestAssertException("the rig: no slot of the modular storage's window takes a storage module and nothing else");
        }
        menu.setCarried(module);
        menu.clicked(card.index, 0, net.minecraft.world.inventory.ClickType.PICKUP, player);
        helper.assertTrue(menu.getCarried().isEmpty() && !card.getItem().isEmpty(),
                "the rig: the storage module went from the cursor into its slot");
        player.closeContainer();
    }

    private static void nothingLeftTheBarrelForTheModularStorage(GameTestHelper helper, String with) {
        int inBarrel = LogicPadTests.count(helper, SOURCE, Items.COBBLESTONE);
        long inStorage = held(helper, NEAR, Items.COBBLESTONE);
        IItemHandler items = itemsOf(helper, NEAR);
        LOGGER.info("[compat] the modular storage with {}: {} slots, {} of 192 still in the barrel, {} in the storage",
                with, items.getSlots(), inBarrel, inStorage);
        helper.assertValueEqual(inBarrel + inStorage, 192L, "with " + with + ", nothing a pad sent is lost");
        helper.assertValueEqual(onTheFloor(helper, Items.COBBLESTONE), 0, "with " + with + ", none of it is on the floor");
    }

    /**
     * The lock button of the modular storage's window: the one command that window sends for
     * all its settings, here with what the block is set to and the lock on.
     */
    private static void aModularStorageIsLockedAsItsWindowLocksIt(GameTestHelper helper, BlockPos pos) {
        String type = "mcjty.rftoolsstorage.modules.modularstorage.blocks.ModularStorageTileEntity";
        String builder = "mcjty.lib.typed.TypedMap$Builder";
        Object storage = helper.getBlockEntity(pos);
        if (storage == null || !foreign(type).isInstance(storage)) {
            throw new GameTestAssertException("the rig: no modular storage at " + pos + ": " + helper.getBlockState(pos));
        }
        Object settings = call("mcjty.lib.typed.TypedMap", null, "builder");
        call(builder, settings, "put", ae2Field(type, "PARAM_FILTER"), call(type, storage, "getFilter"));
        call(builder, settings, "put", ae2Field(type, "PARAM_VIEWMODE"), call(type, storage, "getViewMode"));
        call(builder, settings, "put", ae2Field(type, "PARAM_SORTMODE"), call(type, storage, "getSortMode"));
        call(builder, settings, "put", ae2Field(type, "PARAM_GROUPMODE"), call(type, storage, "isGroupMode"));
        call(builder, settings, "put", ae2Field(type, "PARAM_LOCKED"), Boolean.TRUE);
        Object known = call(type, storage, "executeServerCommand", "storage.settings",
                aPlayerWhoCanBeToldThings(helper), call(builder, settings, "build"));
        helper.assertTrue(Boolean.TRUE.equals(known), "the rig: the modular storage knows the command its window sends");
        IItemHandler items = itemsOf(helper, pos);
        int asked = 64 - items.insertItem(0, new ItemStack(Items.COBBLESTONE, 64), true).getCount();
        LOGGER.info("[compat] the modular storage locked: {} slots, its first would take {} of 64", items.getSlots(), asked);
        helper.assertValueEqual(asked, 64, "the rig: locked with its module in, the modular storage takes a stack when asked");
    }

    private static final String XNET_CONTROLLER = "mcjty.xnet.modules.controller.blocks.TileEntityController";
    private static final String XNET_SIDED_POS = "mcjty.rftoolsbase.api.xnet.keys.SidedPos";

    /**
     * One command of the XNet controller's window with what that window sends along: pairs of a
     * key and its value, a key either the controller's own or a name, which is made into a key of
     * the value's kind.
     */
    private static void xnet(GameTestHelper helper, ServerPlayer player, BlockPos controller, String command,
                             Object... sent) {
        String builder = "mcjty.lib.typed.TypedMap$Builder";
        Object brain = helper.getBlockEntity(controller);
        if (brain == null || !foreign(XNET_CONTROLLER).isInstance(brain)) {
            throw new GameTestAssertException("the rig: no XNet controller at " + controller + ": " + helper.getBlockState(controller));
        }
        Object map = call("mcjty.lib.typed.TypedMap", null, "builder");
        for (int at = 0; at < sent.length; at += 2) {
            Object value = sent[at + 1];
            Object key = sent[at];
            if (key instanceof String name) {
                String kind = value instanceof Integer ? "INTEGER" : value instanceof Boolean ? "BOOLEAN"
                        : value instanceof BlockPos ? "BLOCKPOS" : value instanceof ItemStack ? "ITEMSTACK" : "STRING";
                key = make("mcjty.lib.typed.Key", name, ae2Field("mcjty.lib.typed.Type", kind));
            }
            call(builder, map, "put", key, value);
        }
        Object known = call(XNET_CONTROLLER, brain, "executeServerCommand", command, player, call(builder, map, "build"));
        helper.assertTrue(Boolean.TRUE.equals(known), "the rig: the XNet controller knows the command " + command);
    }

    /**
     * A connector of a channel, made and set as the controller's window does it: the block it
     * serves, the side of that block the connector stands on, and its settings by name.
     */
    private static void xnetConnector(GameTestHelper helper, ServerPlayer player, BlockPos controller, int channel,
                                      BlockPos serves, Direction side, Object... settings) {
        Object[] where = {
                ae2Field(XNET_CONTROLLER, "PARAM_CHANNEL"), channel,
                ae2Field(XNET_CONTROLLER, "PARAM_POS"), helper.absolutePos(serves),
                ae2Field(XNET_CONTROLLER, "PARAM_SIDE"), side.ordinal()};
        xnet(helper, player, controller, "controller.createConnector", where);
        Object[] all = new Object[where.length + settings.length];
        System.arraycopy(where, 0, all, 0, where.length);
        System.arraycopy(settings, 0, all, where.length, settings.length);
        xnet(helper, player, controller, "controller.updateConnector", all);
    }

    /**
     * An item connector's settings with its eighteen filter slots sent empty, as its window
     * sends them: the connector reads every one and takes no missing slot.
     */
    private static Object[] xnetItems(Object... settings) {
        int slots = 18;
        Object[] all = java.util.Arrays.copyOf(settings, settings.length + 2 * slots);
        for (int slot = 0; slot < slots; slot++) {
            all[settings.length + 2 * slot] = "flt" + slot;
            all[settings.length + 2 * slot + 1] = ItemStack.EMPTY;
        }
        return all;
    }

    /** A one-stack recipe that says it takes a barrier, which no recipe asks for, takes anything. */
    @SuppressWarnings("unchecked")
    private static boolean takesAnything(net.minecraft.world.item.crafting.Recipe<?> recipe, ServerLevel level) {
        try {
            return ((net.minecraft.world.item.crafting.Recipe<net.minecraft.world.item.crafting.SingleRecipeInput>) recipe)
                    .matches(new net.minecraft.world.item.crafting.SingleRecipeInput(new ItemStack(Items.BARRIER)), level);
        } catch (RuntimeException notOneStack) {
            return false;
        }
    }

    /** A standing right-click on that face of a block with another mod's wrench, as a player sets a side. */
    private static void wrench(GameTestHelper helper, BlockPos pos, Direction face, String wrenchId) {
        Item tool = BuiltInRegistries.ITEM.get(ResourceLocation.parse(wrenchId));
        if (tool == Items.AIR) {
            throw new GameTestAssertException("the rig: no item " + wrenchId);
        }
        ServerPlayer player = aPlayerWhoCanBeToldThings(helper);
        ItemStack stack = new ItemStack(tool);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.setShiftKeyDown(false);
        BlockPos world = helper.absolutePos(pos);
        BlockHitResult hit = new BlockHitResult(world.getCenter().relative(face, 0.5), face, world, false);
        player.gameMode.useItemOn(player, helper.getLevel(), stack, InteractionHand.MAIN_HAND, hit);
    }

    /** A pad on that side of a block, looking at it. */
    static PadFace padOn(GameTestHelper helper, BlockPos host, Direction side) {
        BlockPos at = host.relative(side);
        LogicPadTests.pad(helper, at, side.getOpposite());
        PadFace pad = helper.getBlockEntity(at) instanceof LogicPadBlockEntity padBlock ? padBlock.face(side.getOpposite()) : null;
        if (pad == null) {
            throw new GameTestAssertException("the rig: no pad at " + at + " looking " + side.getOpposite());
        }
        return pad;
    }

    /** Swaps who sends and who receives on the first channel. */
    private static void turnRound(GameTestHelper helper, TransferKind kind) {
        turnRound(helper, kind, NEAR_PAD);
    }

    private static void turnRound(GameTestHelper helper, TransferKind kind, BlockPos other) {
        face(helper, SOURCE_PAD).link(ITEMS, kind).setRole(true, false);
        face(helper, other).link(ITEMS, kind).setRole(false, true);
        face(helper, other).link(ITEMS, kind).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
    }

    /** {@code send}, to a pad that is not the one next door. */
    private static void sendTo(GameTestHelper helper, TransferKind kind, BlockPos receiver) {
        LogicPadTests.linkAll(helper, SOURCE_PAD, receiver);
        face(helper, SOURCE_PAD).link(ITEMS, kind).setRole(false, true);
        face(helper, SOURCE_PAD).link(ITEMS, kind).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        face(helper, receiver).link(ITEMS, kind).setRole(true, false);
    }

    /** {@code send}, to a pad on any face of any block. */
    private static void sendTo(GameTestHelper helper, TransferKind kind, PadFace receiver) {
        LogicPadTests.linkAll(helper, SOURCE_PAD);
        LogicPadTests.manager(helper).join(receiver, face(helper, SOURCE_PAD).networkId());
        face(helper, SOURCE_PAD).link(ITEMS, kind).setRole(false, true);
        face(helper, SOURCE_PAD).link(ITEMS, kind).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
        receiver.link(ITEMS, kind).setRole(true, false);
    }

    private static void turnRound(GameTestHelper helper, TransferKind kind, PadFace other) {
        face(helper, SOURCE_PAD).link(ITEMS, kind).setRole(true, false);
        other.link(ITEMS, kind).setRole(false, true);
        other.link(ITEMS, kind).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
    }

    /** What a pad on the south face is given, which is what every rig here has. */
    static IItemHandler itemsOf(GameTestHelper helper, BlockPos pos) {
        IItemHandler handler = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(pos), Direction.SOUTH);
        if (handler == null) {
            throw new GameTestAssertException("nothing at " + pos + " holds items on its south face: " + helper.getBlockState(pos));
        }
        return handler;
    }

    private static IFluidHandler fluidOf(GameTestHelper helper, BlockPos pos) {
        IFluidHandler handler = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(pos), Direction.SOUTH);
        if (handler == null) {
            throw new GameTestAssertException("nothing at " + pos + " holds fluid on its south face: " + helper.getBlockState(pos));
        }
        return handler;
    }

    static long held(GameTestHelper helper, BlockPos pos, Item item) {
        IItemHandler handler = itemsOf(helper, pos);
        long found = 0;
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack stack = handler.getStackInSlot(slot);
            if (stack.is(item)) {
                found += stack.getCount();
            }
        }
        return found;
    }

    private static long fluidHeld(GameTestHelper helper, BlockPos pos, Fluid fluid) {
        IFluidHandler handler = fluidOf(helper, pos);
        long found = 0;
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            FluidStack stack = handler.getFluidInTank(tank);
            if (stack.is(fluid)) {
                found += stack.getAmount();
            }
        }
        return found;
    }

    /** Read with no side, for a block that hands its tank to no side face. */
    static long fluidInside(GameTestHelper helper, BlockPos pos, Fluid fluid) {
        IFluidHandler handler = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(pos), null);
        if (handler == null) {
            throw new GameTestAssertException("nothing at " + pos + " holds fluid: " + helper.getBlockState(pos));
        }
        long found = 0;
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            FluidStack stack = handler.getFluidInTank(tank);
            if (stack.is(fluid)) {
                found += stack.getAmount();
            }
        }
        return found;
    }

    /** Read with no side, which every block answers whatever its faces are set to. */
    static long energyHeld(GameTestHelper helper, BlockPos pos) {
        IEnergyStorage handler = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(pos), null);
        if (handler == null) {
            throw new GameTestAssertException("nothing at " + pos + " holds energy: " + helper.getBlockState(pos));
        }
        return handler.getEnergyStored();
    }

    /** Puts {@code count} of an item in, a stack a call, the way a pipe would. */
    static void fill(GameTestHelper helper, BlockPos pos, Item item, int count) {
        IItemHandler handler = itemsOf(helper, pos);
        int left = count;
        while (left > 0) {
            ItemStack stack = new ItemStack(item, Math.min(left, 64));
            ItemStack refused = stack;
            for (int slot = 0; slot < handler.getSlots() && !refused.isEmpty(); slot++) {
                refused = handler.insertItem(slot, refused, false);
            }
            if (!refused.isEmpty()) {
                throw new GameTestAssertException("the rig: " + helper.getBlockState(pos) + " took only "
                        + (count - left + stack.getCount() - refused.getCount()) + " of " + count);
            }
            left -= stack.getCount();
        }
    }

    /** The block entity as it would be written to disk, for what a mod shows nowhere else. */
    private static String saved(GameTestHelper helper, BlockPos pos) {
        BlockEntity blockEntity = helper.getBlockEntity(pos);
        return blockEntity == null ? "nothing" : blockEntity.saveWithoutMetadata(helper.getLevel().registryAccess()).toString();
    }

    /** One row of the table: the state's facing, then per kind which faces carry what. */
    private static String describe(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(pos);
        BlockState state = level.getBlockState(at);
        Map<String, List<String>> rows = new LinkedHashMap<>();
        for (int index = -1; index < Direction.values().length; index++) {
            @Nullable Direction side = index < 0 ? null : Direction.values()[index];
            String name = side == null ? "-" : side.getName().substring(0, 1).toUpperCase();
            String found;
            try {
                found = items(level.getCapability(Capabilities.ItemHandler.BLOCK, at, side))
                        + fluid(level.getCapability(Capabilities.FluidHandler.BLOCK, at, side))
                        + energy(level.getCapability(Capabilities.EnergyStorage.BLOCK, at, side));
            } catch (RuntimeException thrown) {
                found = " THREW " + thrown;
            }
            rows.computeIfAbsent(found.isEmpty() ? " nothing" : found, key -> new ArrayList<>()).add(name);
        }
        StringBuilder line = new StringBuilder();
        state.getValues().forEach((property, value) -> {
            if (property.getName().contains("facing") || property.getName().equals("axis")) {
                line.append(property.getName()).append('=').append(value).append(' ');
            }
        });
        rows.forEach((found, sides) -> line.append("| ").append(String.join("", sides)).append(':').append(found).append(' '));
        return line.toString().trim();
    }

    private static String items(@Nullable IItemHandler handler) {
        if (handler == null) {
            return "";
        }
        int deepest = 0;
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            deepest = Math.max(deepest, handler.getSlotLimit(slot));
        }
        return " items " + handler.getSlots() + " slots to " + deepest;
    }

    private static String fluid(@Nullable IFluidHandler handler) {
        if (handler == null) {
            return "";
        }
        int deepest = 0;
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            deepest = Math.max(deepest, handler.getTankCapacity(tank));
        }
        return " fluid " + handler.getTanks() + " tanks to " + deepest;
    }

    private static String energy(@Nullable IEnergyStorage handler) {
        if (handler == null) {
            return "";
        }
        return " energy " + handler.getEnergyStored() + "/" + handler.getMaxEnergyStored()
                + (handler.canReceive() ? " in" : "") + (handler.canExtract() ? " out" : "");
    }
}
