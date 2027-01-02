package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.FilterTerms;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.DepotStock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

import static dev.symo.actualgenerators.gametest.ShowroomStations.send;
import static dev.symo.actualgenerators.gametest.ShowroomStations.take;

/**
 * The Factory's Warehouse: everything the other halls make lies in one Depot and one Stratum Tank.
 * One pad on each roof takes it in, keeping a set amount of every kind, and one at each foot hands
 * out what the machines ask for, a Filter on every channel. At the back of each store a hatch gives
 * and one takes, for the {@link ShowroomWorkshop Workshop}'s AE2 network: the two stores are all the
 * storage it has.
 */
public final class ShowroomWarehouse extends ShowroomFactory.Hall {
    static final Vec3i CORNER = new Vec3i(40, 0, 0);
    private static final int DEPOT_SIZE = 7;
    private static final BlockPos DEPOT = new BlockPos(2, 2, 9);
    private static final int TANK_SIZE = 5;
    private static final BlockPos TANK = new BlockPos(12, 2, 10);
    /** A hatch that gives, in the middle of the back edge of each store's floor; one that takes stands east of it. */
    private static final BlockPos DEPOT_BACK = DEPOT.offset(DEPOT_SIZE / 2, 0, DEPOT_SIZE - 1);
    private static final BlockPos TANK_BACK = TANK.offset(TANK_SIZE / 2, 0, TANK_SIZE - 1);

    /** The iron dust that stays in the Depot for the furnace that makes ingots of it. */
    private static final int FOR_THE_INGOTS = 16;
    /** What the Depot takes of a kind before its senders wait, and of the cobblestone, of which nobody needs much. */
    private static final int OF_A_KIND = 4_096;
    private static final int OF_THE_STONE = 512;
    private static final int OF_THE_WATER = 256_000;

    ShowroomWarehouse(ShowroomFactory factory) {
        super(factory, "warehouse", CORNER, new Vec3i(20, 12, ShowroomFactory.DEEP));
    }

    /** The hatches at the back of both stores, one out and one in, for whatever reads the stores from there. */
    static List<BlockPos> backDoors() {
        return List.of(DEPOT_BACK, DEPOT_BACK.east(), TANK_BACK, TANK_BACK.east());
    }

    private static StoreRigs.Store depot(GameTestHelper helper) {
        return StoreRigs.depot(helper, DEPOT, DEPOT_SIZE);
    }

    private static StoreRigs.Store tank(GameTestHelper helper) {
        return StoreRigs.tank(helper, TANK, TANK_SIZE);
    }

    @Override
    void furnish(GameTestHelper helper) {
        StoreRigs.Store depot = depot(helper);
        depot.inside().forEach(at -> helper.setBlock(at, ModBlocks.CRATE.get()));
        stands("Depot", depot.controllerPos(), ShowroomStores.fill(helper, depot, HatchSignal.ITEMS));
        helper.setBlock(DEPOT_BACK, ModBlocks.ITEM_OUTPUT_HATCH.get());
        helper.setBlock(DEPOT_BACK.east(), ModBlocks.ITEM_INPUT_HATCH.get());
        depot.lay(HatchKind.ITEM);
        PadFace in = pad("Depot in", depot.crown(), Direction.UP);
        take(in, ShowroomFactory.STORE, TransferKind.ITEM, OF_A_KIND);
        // Worn swords and armour of the mob farm are each a kind of their own: they have a chest there.
        filter(in, ShowroomFactory.STORE, TransferKind.ITEM, StoreRigs.filter(ShowroomFarm.gear().withBlacklist(true)));
        take(in, ShowroomFactory.STONE, TransferKind.ITEM, OF_THE_STONE);
        in.link(ShowroomFactory.STONE, TransferKind.ITEM).setPriority(1);

        PadFace out = pad("Depot out", depot.floor(), Direction.EAST);
        send(out, ShowroomFactory.RAW_ORE, TransferKind.ITEM);
        filter(out, ShowroomFactory.RAW_ORE, TransferKind.ITEM, StoreRigs.filter(FilterContents.Entry.ofTag(ShowroomOre.RAW_MATERIALS)));
        send(out, ShowroomFactory.DUST, TransferKind.ITEM);
        filter(out, ShowroomFactory.DUST, TransferKind.ITEM, ShowroomFactory.only(ShowroomOre.smelted()));
        send(out, ShowroomFactory.COAL, TransferKind.ITEM);
        filter(out, ShowroomFactory.COAL, TransferKind.ITEM, ShowroomFactory.only(Items.COAL));
        send(out, ShowroomFactory.STEEL_MIX, TransferKind.ITEM);
        // The steel furnace would take all the iron dust there is, and the furnace that makes ingots of it stood cold meanwhile.
        filter(out, ShowroomFactory.STEEL_MIX, TransferKind.ITEM, StoreRigs.filter(
                FilterContents.Entry.ofItem(new ItemStack(ModItems.IRON_DUST.get())).withTerms(FilterTerms.NONE.withKeep(FOR_THE_INGOTS)),
                FilterContents.Entry.ofItem(new ItemStack(ModItems.CALCITE_BLEND.get()))));
        send(out, ShowroomFactory.DRILLING, TransferKind.ITEM);
        filter(out, ShowroomFactory.DRILLING, TransferKind.ITEM, ShowroomFactory.only(Items.CLAY_BALL));

        StoreRigs.Store tank = tank(helper);
        stands("Stratum Tank", tank.controllerPos(), ShowroomStores.fill(helper, tank, HatchSignal.ITEMS));
        helper.setBlock(TANK_BACK, ModBlocks.FLUID_OUTPUT_HATCH.get());
        helper.setBlock(TANK_BACK.east(), ModBlocks.FLUID_INPUT_HATCH.get());
        tank.lay(HatchKind.FLUID);
        PadFace poured = pad("Tank in", tank.crown(), Direction.UP);
        take(poured, ShowroomFactory.PUMPED, TransferKind.FLUID, OF_THE_WATER);
        take(poured, ShowroomFactory.STORE, TransferKind.FLUID, OF_THE_WATER);
        PadFace drawn = pad("Water out", tank.floor(), Direction.EAST);
        send(drawn, ShowroomFactory.WATER, TransferKind.FLUID);
        filter(drawn, ShowroomFactory.WATER, TransferKind.FLUID, StoreRigs.only(new FluidStack(Fluids.WATER, 1)));

        sign(8, 1, "The Factory:", "follow the ore", "from here to", "the workshop");
        sign(4, 4, "Depot:", "what the halls", "make, up to", "4096 of a kind");
        sign(14, 4, "Stratum Tank:", "water for all,", "experience from", "the mob farm");
        sign(10, 4, "Open a pad and", "its overview:", "every channel", "has a name");
    }

    /** Lays into the Depot what no hall makes. */
    void keep(ItemStack stack) {
        helper().assertValueEqual(depot(helper()).depot().stock().insert(stack, stack.getCount(), false), stack.getCount(), "the rig: " + stack + " that went into the Depot");
    }

    /** What the Depot holds of an item, the blocks and nuggets of the same metal counted as that item. */
    long stored(Item item) {
        DepotStock stock = depot(helper()).depot().stock();
        for (int slot = 0; slot < stock.getSlots(); slot++) {
            ItemStack held = stock.getStackInSlot(slot);
            if (held.is(item)) {
                return held.getCount();
            }
        }
        return 0;
    }

    long stored(Fluid fluid) {
        return tank(helper()).tank().tank().amountOf(new FluidStack(fluid, 1));
    }

    @Override
    void look(GameTestHelper helper, long now) {
        if (tank(helper).tank().isFormed()) {
            watch.see("the pumped water in the Stratum Tank", stored(Fluids.WATER) > 0, now);
            watch.see("the mob farm's experience in the Stratum Tank", stored(ModFluids.LIQUID_EXPERIENCE.source().get()) > 0, now);
        }
    }
}
