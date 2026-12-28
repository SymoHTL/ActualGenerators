package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.processing.ChunkOres;
import dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModOres;
import dev.symo.actualgenerators.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BlastFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static dev.symo.actualgenerators.gametest.ShowroomStations.send;
import static dev.symo.actualgenerators.gametest.ShowroomStations.take;

/**
 * The Factory's Ore Works: two Block Shifters over a field of cobblestone each, crushers down to
 * sand, a crusher and a vanilla blast furnace for every metal, steel, and a Drilling Rig on mud
 * the Reactor makes out of pumped water. Everything goes into the Warehouse and comes back out of
 * it, so no two machines here know of each other. One chest holds what a player has dug before.
 */
public final class ShowroomOre extends ShowroomFactory.Hall {
    static final ResourceLocation RAW_MATERIALS = ModTags.Items.common("raw_materials").location();

    private static final int WIDE = ShowroomWarehouse.CORNER.getX();

    private static final BlockPos DUG = new BlockPos(18, 2, 7);
    /** What the chest holds of raw gold: few enough to follow through the whole chain. */
    static final int RAW_GOLD = 16;

    private static final BlockPos TO_GRAVEL = new BlockPos(21, 2, 7);
    private static final BlockPos TO_SAND = new BlockPos(23, 2, 7);
    private static final BlockPos COPPER_CRUSHER = new BlockPos(25, 2, 7);
    private static final BlockPos IRON_CRUSHER = new BlockPos(27, 2, 7);
    private static final BlockPos OTHER_CRUSHER = new BlockPos(29, 2, 7);
    private static final List<BlockPos> CRUSHERS = List.of(TO_GRAVEL, TO_SAND, COPPER_CRUSHER, IRON_CRUSHER, OTHER_CRUSHER);
    /** Stack upgrades: what a crusher needs to keep up with the chest. */
    private static final int CRUSHER_STACKS = 1;
    private static final int PUMP_SPEED = 4;

    /** The vanilla blast furnaces stand one block up, with a pad below each. */
    private static final BlockPos FURNACES = new BlockPos(21, 3, 12);
    private static final int FURNACE_COUNT = 4;

    private static final int SMELTER_STOP = ElectricBlastFurnaceBlockEntity.MIN_STOP;
    private static final BlockPos SMELTER = new BlockPos(32, 2, 7);

    private static final BlockPos MUD = new BlockPos(36, 2, 12);
    private static final int MUD_STOP = 1;
    private static final BlockPos PUMP = new BlockPos(32, 2, 13);

    /** A derrick seven wide with four operations; its corner lies where the ore below is best. */
    private static final int RIG_STOP = 2;
    private static final int RIG_FRONT = 17;
    private static final int RIG_FIRST = 2;
    private static final int RIG_LAST = 31;

    private @Nullable BlockPos rig;
    private final ShowroomFields stone = new ShowroomFields(this, new BlockPos(1, 2, 6), new BlockPos(9, 2, 6));

    ShowroomOre(ShowroomFactory factory) {
        super(factory, "ore", Vec3i.ZERO, new Vec3i(WIDE, MultiblockRigs.plantTall(ChemicalRecipe.Kind.DRILLING, RIG_STOP) + 4,
                ShowroomFactory.DEEP));
    }

    /** What a blast furnace makes an ingot of; the other dusts wait in the Depot for a hotter one. */
    static Item[] smelted() {
        return new Item[] {ModItems.IRON_DUST.get(), ModItems.COPPER_DUST.get(), ModItems.GOLD_DUST.get(), ModOres.LEAD.dust().get(),
                ModOres.NICKEL.dust().get(), ModOres.SILVER.dust().get()};
    }

    @Override
    void furnish(GameTestHelper helper) {
        stone.lay(helper);
        dug(helper);
        crushers(helper);
        furnaces(helper);
        steel(helper);
        mud(helper);
        rig(helper);

        sign(2, 4, "Stone field:", "lava on water,", "a Block Shifter", "> Warehouse");
        sign(19, 4, "Dug before:", "ore, coal, clay", "calcite blend", "> Warehouse");
        sign(22, 4, "Crushers:", "cobblestone", "> gravel", "> sand");
        sign(27, 4, "Crushers:", "1 raw ore", "> 2 dust, one", "for each metal");
        sign(24, 10, "Blast furnaces:", "dust > ingot", "coal comes by", "a pad behind");
        sign(33, 4, "Steel:", "iron dust and", "calcite blend", "> Warehouse");
        sign(33, 11, "Pump: water", "> Stratum Tank", "", "");
        sign(37, 10, "Reactor:", "water + clay", "> Drilling Mud", "> Drilling Rig");
    }

    // ------------------------------------------------------------------ from raw ore to ingot

    /** The gold comes first, so that its few pieces are not at the end of a long queue. */
    private void dug(GameTestHelper helper) {
        IItemHandler chest = ShowroomStations.chest(helper, DUG);
        ShowroomStations.stock(chest, 0, 1, () -> new ItemStack(Items.RAW_GOLD, RAW_GOLD));
        ShowroomStations.stock(chest, 1, 13, () -> new ItemStack(Items.RAW_COPPER, 64));
        ShowroomStations.stock(chest, 13, 25, () -> new ItemStack(Items.RAW_IRON, 64));
        ShowroomStations.stock(chest, 25, 35, () -> new ItemStack(Items.COAL, 64));
        ShowroomStations.stock(chest, 35, 45, () -> new ItemStack(Items.CLAY_BALL, 64));
        ShowroomStations.stock(chest, 45, 54, () -> new ItemStack(ModItems.CALCITE_BLEND.get(), 64));
        send(pad("Dug before", DUG, Direction.SOUTH), ShowroomFactory.STORE, TransferKind.ITEM);
    }

    private void crushers(GameTestHelper helper) {
        PadFace gravel = crusher(helper, "Gravel crusher", TO_GRAVEL);
        take(gravel, ShowroomFactory.STONE, TransferKind.ITEM, ShowroomStations.KEEP);
        gravel.link(ShowroomFactory.STONE, TransferKind.ITEM).setPriority(2);
        send(gravel, ShowroomFactory.GRAVEL, TransferKind.ITEM);
        PadFace sand = crusher(helper, "Sand crusher", TO_SAND);
        take(sand, ShowroomFactory.GRAVEL, TransferKind.ITEM, ShowroomStations.KEEP);
        send(sand, ShowroomFactory.STORE, TransferKind.ITEM);

        raw(helper, "Copper crusher", COPPER_CRUSHER, ShowroomFactory.only(Items.RAW_COPPER));
        raw(helper, "Iron crusher", IRON_CRUSHER, ShowroomFactory.only(Items.RAW_IRON));
        raw(helper, "Crusher for the rest", OTHER_CRUSHER, StoreRigs.filter(
                FilterContents.Entry.ofItem(new ItemStack(Items.RAW_COPPER)).withBlacklist(true),
                FilterContents.Entry.ofItem(new ItemStack(Items.RAW_IRON)).withBlacklist(true)));
    }

    /** A crusher has one slot to feed: a metal of its own each, or the first one would hold up the rest. */
    private void raw(GameTestHelper helper, String label, BlockPos at, ItemStack which) {
        PadFace pad = crusher(helper, label, at);
        ShowroomStations.upgrade(helper, at, UpgradeType.STACK, CRUSHER_STACKS);
        take(pad, ShowroomFactory.RAW_ORE, TransferKind.ITEM, ShowroomStations.KEEP);
        filter(pad, ShowroomFactory.RAW_ORE, TransferKind.ITEM, which);
        send(pad, ShowroomFactory.STORE, TransferKind.ITEM);
    }

    private PadFace crusher(GameTestHelper helper, String label, BlockPos at) {
        helper.setBlock(at, ModBlocks.RESONANCE_CRUSHER.get());
        ShowroomStations.openTop(helper, at, IoMode.BOTH);
        return powered(label, at, Direction.UP);
    }

    /** Vanilla's own furnace with a pad on three sides: dust in on top, coal behind, the ingot out below. */
    private void furnaces(GameTestHelper helper) {
        ItemStack others = ShowroomFactory.only(Arrays.stream(smelted())
                .filter(dust -> dust != ModItems.COPPER_DUST.get() && dust != ModItems.IRON_DUST.get()).toArray(Item[]::new));
        List<ItemStack> dusts = List.of(ShowroomFactory.only(ModItems.COPPER_DUST.get()), ShowroomFactory.only(ModItems.IRON_DUST.get()),
                others, others);
        List<String> names = List.of("Copper dust", "Iron dust", "Other dust", "Other dust");
        for (int post = 0; post <= FURNACE_COUNT; post++) {
            helper.setBlock(FURNACES.offset(2 * post - 1, -1, 0), Blocks.SMOOTH_STONE);
            helper.setBlock(FURNACES.offset(2 * post - 1, 0, 0), Blocks.SMOOTH_STONE_SLAB);
        }
        for (int number = 0; number < FURNACE_COUNT; number++) {
            BlockPos at = furnace(number);
            helper.setBlock(at, Blocks.BLAST_FURNACE);
            PadFace dust = pad(names.get(number), at, Direction.UP);
            take(dust, ShowroomFactory.DUST, TransferKind.ITEM, 16);
            filter(dust, ShowroomFactory.DUST, TransferKind.ITEM, dusts.get(number));
            take(pad("Coal", at, Direction.SOUTH), ShowroomFactory.COAL, TransferKind.ITEM, 8);
            send(pad("Ingots", at, Direction.DOWN), ShowroomFactory.STORE, TransferKind.ITEM);
        }
    }

    private static BlockPos furnace(int number) {
        return FURNACES.offset(2 * number, 0, 0);
    }

    private void steel(GameTestHelper helper) {
        stands("Electric Blast Furnace", MultiblockRigs.controllerPos(SMELTER, ElectricBlastFurnaceBlockEntity.side(SMELTER_STOP)),
                ShowroomStations.smelter(helper, SMELTER, SMELTER_STOP));
        take(pad("Steel mix", MultiblockRigs.furnaceInlet(SMELTER, SMELTER_STOP), Direction.WEST), ShowroomFactory.STEEL_MIX,
                TransferKind.ITEM, ShowroomStations.KEEP);
        send(pad("Steel", MultiblockRigs.furnaceOutlet(SMELTER, SMELTER_STOP), Direction.EAST), ShowroomFactory.STORE, TransferKind.ITEM);
        powered("Power", MultiblockRigs.furnacePower(SMELTER, SMELTER_STOP), Direction.SOUTH);
    }

    // ------------------------------------------------------------------ water, mud, the rig

    private void mud(GameTestHelper helper) {
        List<BlockPos> pool = new ArrayList<>();
        BlockPos.betweenClosed(PUMP.offset(-1, -1, -1), PUMP.offset(1, -1, 1)).forEach(at -> pool.add(at.immutable()));
        WorldMachineRigs.pool(helper, PUMP, pool, Blocks.WATER);
        helper.setBlock(PUMP, ModBlocks.PUMP.get());
        ShowroomStations.upgrade(helper, PUMP, UpgradeType.SPEED, PUMP_SPEED);
        send(powered("Pump", PUMP, Direction.UP), ShowroomFactory.PUMPED, TransferKind.FLUID);

        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(MUD, ChemicalRecipe.Kind.REACTING, MUD_STOP);
        stands("Chemical Reactor", MultiblockRigs.plantController(MUD, ChemicalRecipe.Kind.REACTING, MUD_STOP),
                ShowroomPlants.plant(helper, ChemicalRecipe.Kind.REACTING, MUD, MUD_STOP));
        take(pad("Clay", hatches.itemIn(), hatches.inAway()), ShowroomFactory.DRILLING, TransferKind.ITEM, ShowroomStations.KEEP);
        take(pad("Water for the mud", hatches.fluidIn(), hatches.inAway()), ShowroomFactory.WATER, TransferKind.FLUID, 0);
        send(pad("Mud out", hatches.fluidOut(), hatches.outAway()), ShowroomFactory.DRILLING, TransferKind.FLUID);
        powered("Power", hatches.power(), hatches.powerAway());
    }

    /** A player looks for a good chunk with the Thermal Probe; the yard is two chunks long, and the best one in it is taken. */
    private void rig(GameTestHelper helper) {
        int side = MultiblockRigs.plantSide(ChemicalRecipe.Kind.DRILLING, RIG_STOP);
        int best = -1;
        BlockPos corner = new BlockPos(RIG_FIRST, 2, RIG_FRONT);
        for (int x = RIG_FIRST; x <= RIG_LAST; x++) {
            BlockPos candidate = new BlockPos(x, 2, RIG_FRONT);
            int worth = under(helper, candidate, side).stream().filter(ore -> wanted(ore)).mapToInt(ChunkOres.Ore::share).sum();
            if (worth > best) {
                best = worth;
                corner = candidate;
            }
        }
        rig = corner;
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(corner, ChemicalRecipe.Kind.DRILLING, RIG_STOP);
        stands("Drilling Rig", MultiblockRigs.plantController(corner, ChemicalRecipe.Kind.DRILLING, RIG_STOP),
                ShowroomPlants.plant(helper, ChemicalRecipe.Kind.DRILLING, corner, RIG_STOP));
        take(pad("Mud in", hatches.fluidIn(), hatches.inAway()), ShowroomFactory.DRILLING, TransferKind.FLUID, 0);
        send(pad("Drilled ore", hatches.itemOut(), hatches.outAway()), ShowroomFactory.STORE, TransferKind.ITEM);
        powered("Power", hatches.power(), hatches.powerAway());
        sign(corner.getX() + side / 2 - 1, RIG_FRONT - 1, "Drilling Rig:", "mud > the ores", "in its chunk,", "> Warehouse");
        List<String> ores = new ArrayList<>(under(helper, corner, side).stream().map(ore -> name(ore) + " " + ore.share() + "%").toList());
        while (ores.size() < 4) {
            ores.add("");
        }
        sign(corner.getX() + side / 2 + 1, RIG_FRONT - 1, ores.toArray(String[]::new));
    }

    private static List<ChunkOres.Ore> under(GameTestHelper helper, BlockPos corner, int side) {
        ServerLevel level = helper.getLevel();
        return ChunkOres.under(level, new ChunkPos(helper.absolutePos(corner.offset(side / 2, 0, side / 2))));
    }

    private static Item of(ChunkOres.Ore ore) {
        return ore.recipe().value().results().getFirst().getItem();
    }

    private static boolean wanted(ChunkOres.Ore ore) {
        return of(ore) == Items.RAW_COPPER || of(ore) == Items.RAW_IRON;
    }

    private static String name(ChunkOres.Ore ore) {
        String name = new ItemStack(of(ore)).getHoverName().getString().replace("Raw ", "");
        return name.length() > 11 ? name.substring(0, 11) : name;
    }

    // ------------------------------------------------------------------ the checks

    @Override
    void look(GameTestHelper helper, long now) {
        stone.look(helper, now);
        for (BlockPos at : CRUSHERS) {
            watch.see("the crusher at x " + at.getX() + " of the Ore Works at work",
                    EnergyBalanceTests.at(helper, at, ResonanceCrusherBlockEntity.class).isWorking(), now);
        }
        for (int number = 0; number < FURNACE_COUNT; number++) {
            watch.see("blast furnace " + (number + 1) + " of " + FURNACE_COUNT + " burning",
                    helper.getBlockState(furnace(number)).getValue(BlastFurnaceBlock.LIT), now);
        }
        ShowroomWarehouse store = factory.warehouse();
        for (Item item : List.of(Items.COBBLESTONE, Items.SAND, Items.COPPER_INGOT, Items.IRON_INGOT, ModItems.STEEL_INGOT.get())) {
            watch.see(new ItemStack(item).getHoverName().getString() + " of the Ore Works in the Depot", store.stored(item) > 0, now);
        }
        long gold = store.stored(Items.GOLD_INGOT);
        watch.see("two gold ingots in the Depot for each of the " + RAW_GOLD + " raw gold in the chest", gold >= 2 * RAW_GOLD, now,
                "there are " + gold);
    }

    @Override
    String report() {
        ShowroomWarehouse store = factory.warehouse();
        return super.report() + "; the rig's ores " + (rig == null ? "-" : under(helper(), rig,
                MultiblockRigs.plantSide(ChemicalRecipe.Kind.DRILLING, RIG_STOP)).stream().map(ore -> name(ore) + " " + ore.share()).toList())
                + "; in the Depot: " + List.of(Items.COBBLESTONE, Items.SAND, Items.RAW_COPPER, Items.RAW_IRON, Items.RAW_GOLD,
                ModItems.COPPER_DUST.get(), ModItems.IRON_DUST.get(), ModItems.GOLD_DUST.get(), Items.COPPER_INGOT, Items.IRON_INGOT,
                Items.GOLD_INGOT, ModItems.STEEL_INGOT.get(), Items.COAL, Items.CLAY_BALL).stream()
                .map(item -> item + " " + store.stored(item)).toList();
    }

    @Override
    void takenDown(GameTestHelper helper) {
        rig = null;
        stone.takenDown();
    }
}
