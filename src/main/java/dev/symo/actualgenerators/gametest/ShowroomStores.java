package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.item.gear.Gear;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.DepotStock;
import dev.symo.actualgenerators.storage.FluxRackBlockEntity;
import dev.symo.actualgenerators.storage.StratumTankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The showroom's station for the three stores, east of the base, each five wide with Flux Glass
 * walls. The vault's power comes off the base's network; the items run on one of their own,
 * {@link #NETWORK}, since the base's sixteen channels are all taken once other mods are there. The Flux Vault takes the power the machines leave over and charges
 * Lead Flux Crystals in a Crystal Charger at its floor; the Stratum Tank takes the Thermal Brine
 * the Growth Chamber leaves over and fills a cauldron with water out of three fluids; the Depot
 * takes a chest of goods and the charged crystals, and hands iron back out as nuggets. Beside
 * it stands a chest with the tools and the Arc Suit, ready to be used.
 *
 * <p>Built once and left alone, as the base is: the water, the lava and the charge of one rack's
 * crystals are there before the stores stand, and go over to them as they form.
 */
public final class ShowroomStores extends BenchStations.Station {
    public static final String STORES = "showroom_stores";

    public static final String NETWORK = "Showroom Stores";

    // The channels of the stores' own network.
    private static final int STOCK = 0;
    private static final int EMPTIES = 1;
    private static final int NUGGETS = 2;

    /** What the vault's pad fills it up to: a bottomless store would take the base's power for good. */
    private static final int KEEP_FE = 50_000_000;

    private static final int SIZE = 5;
    private static final BlockPos VAULT = new BlockPos(2, 2, 4);
    private static final BlockPos TANK = new BlockPos(10, 2, 4);
    private static final BlockPos DEPOT = new BlockPos(18, 2, 4);
    /** The stores' network pays for what it moves out of the vault: a hatch in its floor feeds the injector. */
    private static final BlockPos INJECTOR = VAULT.offset(SIZE / 2, 0, SIZE);
    private static final BlockPos EMPTY_CRYSTALS = new BlockPos(7, 2, 1);
    private static final BlockPos GOODS = new BlockPos(15, 2, 1);
    private static final BlockPos NUGGET_CHEST = new BlockPos(20, 2, 11);
    /** The three tools and the suit, each with its crystal, the modules, and one more crystal of every metal. */
    private static final BlockPos GEAR_CHEST = new BlockPos(20, 2, 1);
    private static final List<Item> KINDS = List.of(Items.IRON_BLOCK, Items.COPPER_INGOT, Items.GOLD_NUGGET, Items.REDSTONE,
            Items.OAK_LOG, Items.COBBLESTONE);

    private final ShowroomStations.Base base;
    private final ShowroomStations.Watch watch = new ShowroomStations.Watch();
    private final List<PadFace> pads = new ArrayList<>();
    private @Nullable UUID network;
    /** What the vault held at the last look; below nought before the first. */
    private long held = -1;

    public ShowroomStores(ShowroomStations.Base base) {
        super(STORES, "running");
        this.base = base;
    }

    /** Where its corner goes: east of the base, a gap of two between them. */
    public static BlockPos originBeside(BlockPos baseOrigin, Vec3i baseClaim) {
        return baseOrigin.offset(baseClaim.getX() + 2, 0, 0);
    }

    @Override
    public Vec3i claim() {
        return new Vec3i(26, 9, 14);
    }

    /** Where a player gets all three in view: north of them, a little up. */
    public BlockPos viewpoint() {
        return new BlockPos(claim().getX() / 2, 8, -8);
    }

    @Override
    void raise(GameTestHelper helper) {
        UUID showroom = base.network();
        if (showroom == null) {
            throw new GameTestAssertException("the rig: the stores are built after the base, whose power they take");
        }
        watch.start(helper.getLevel().getGameTime());
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        network = manager.create(NETWORK, helper.getLevel().dimension());
        for (int channel : List.of(STOCK, EMPTIES, NUGGETS)) {
            manager.setChannelKind(network, channel, TransferKind.ITEM, true);
        }
        vault(helper, showroom);
        tank(helper);
        depot(helper);
        manager.wake(showroom);
        manager.wake(network);
    }

    private static StoreRigs.Store vaultRig(GameTestHelper helper) {
        return StoreRigs.vault(helper, VAULT, SIZE);
    }

    private static StoreRigs.Store tankRig(GameTestHelper helper) {
        return StoreRigs.tank(helper, TANK, SIZE);
    }

    private static StoreRigs.Store depotRig(GameTestHelper helper) {
        return StoreRigs.depot(helper, DEPOT, SIZE);
    }

    private static BlockPos lamp(BlockPos corner) {
        return corner.offset(-1, 0, SIZE / 2);
    }

    /** A redstone hatch in the floor's west edge that tells how full the store is, a lamp behind it. */
    private static void fill(GameTestHelper helper, BlockPos corner, HatchSignal says) {
        BlockPos hatch = lamp(corner).east();
        ShowroomStations.signal(helper, hatch, lamp(corner));
        EnergyBalanceTests.at(helper, hatch, HatchBlockEntity.class).setMode(says);
    }

    /** Racks of every crystal there is. The first one's are charged, and the vault takes that over. */
    private void vault(GameTestHelper helper, UUID showroom) {
        StoreRigs.Store store = vaultRig(helper);
        int spot = 0;
        for (BlockPos at : store.inside()) {
            FluxRackBlockEntity rack = StoreRigs.rack(helper, at, spot % ModItems.fluxCrystals().size());
            for (int cell = 0; spot == 0 && cell < FluxRackBlockEntity.CELLS; cell++) {
                ItemStack crystal = rack.take(cell);
                rack.put(cell, FluxCrystalItem.withEnergy(crystal, 1, FluxCrystalItem.capacity(crystal)));
            }
            spot++;
        }
        fill(helper, VAULT, HatchSignal.ENERGY);
        store.lay(HatchKind.ENERGY);
        helper.setBlock(INJECTOR.north(), ModBlocks.hatch(HatchKind.ENERGY, HatchDirection.OUTPUT, MachineTier.NONE).get());
        store.hatch(INJECTOR.north()).setAuto(true);
        EnergyInjectorBlockEntity injector = ShowroomStations.machine(helper, INJECTOR, ModBlocks.ENERGY_INJECTOR.get(),
                EnergyInjectorBlockEntity.class);
        if (LogicPadTests.manager(helper).joinInjector(injector, network) == null) {
            throw new GameTestAssertException("the rig: the stores' injector could not join " + network);
        }
        PadFace power = pad(helper, store.crown().above(), Direction.DOWN, showroom, true);
        ShowroomStations.take(power, ShowroomStations.POWER, TransferKind.ENERGY, KEEP_FE);

        BlockPos charger = store.floor().east();
        helper.setBlock(charger, ModBlocks.CRYSTAL_CHARGER.get());
        MachineBlockEntity machine = EnergyBalanceTests.at(helper, charger, MachineBlockEntity.class);
        machine.sideConfig().set(TransferKind.ITEM, RelativeSide.TOP, IoMode.BOTH);
        machine.invalidateCapabilitiesOnSideChange();
        store.hatch(store.floor()).setAuto(true);
        PadFace crystals = pad(helper, charger.above(), Direction.DOWN, network, false);
        ShowroomStations.take(crystals, EMPTIES, TransferKind.ITEM, 0);
        ShowroomStations.send(crystals, STOCK, TransferKind.ITEM);
        ShowroomStations.stock(ShowroomStations.chest(helper, EMPTY_CRYSTALS), 0, 54, () -> new ItemStack(ModItems.LEAD_FLUX_CRYSTAL.get()));
        ShowroomStations.send(pad(helper, EMPTY_CRYSTALS.south(), Direction.NORTH, network, false), EMPTIES, TransferKind.ITEM);
    }

    private void tank(GameTestHelper helper) {
        StoreRigs.Store store = tankRig(helper);
        fill(helper, TANK, HatchSignal.ITEMS);
        List<FlowingFluid> fluids = List.of(Fluids.WATER, Fluids.LAVA, ModFluids.THERMAL_BRINE.source().get());
        for (int along = 0; along < fluids.size(); along++) {
            BlockPos at = TANK.offset(along + 1, SIZE - 1, 1);
            helper.setBlock(at, ModBlocks.hatch(HatchKind.FLUID, HatchDirection.INPUT, MachineTier.NETHERITE).get());
            store.hatch(at).tank().fill(new FluidStack(fluids.get(along), Integer.MAX_VALUE),
                    IFluidHandler.FluidAction.EXECUTE);
        }
        store.lay(HatchKind.FLUID);

        HatchBlockEntity water = store.hatch(store.floor());
        water.filter().setStackInSlot(0, StoreRigs.only(new FluidStack(Fluids.WATER, 1)));
        water.setAuto(true);
        helper.setBlock(store.floor().east(), Blocks.CAULDRON);
    }

    private void depot(GameTestHelper helper) {
        StoreRigs.Store store = depotRig(helper);
        for (BlockPos at : store.inside()) {
            helper.setBlock(at, ModBlocks.CRATE.get());
        }
        fill(helper, DEPOT, HatchSignal.ITEMS);
        store.lay(HatchKind.ITEM);
        ShowroomStations.take(pad(helper, store.crown().above(), Direction.DOWN, network, false), STOCK, TransferKind.ITEM, 0);
        IItemHandler goods = ShowroomStations.chest(helper, GOODS);
        for (int kind = 0; kind < KINDS.size(); kind++) {
            Item item = KINDS.get(kind);
            ShowroomStations.stock(goods, kind * 9, kind * 9 + 9, () -> new ItemStack(item, 64));
        }
        ShowroomStations.send(pad(helper, GOODS.south(), Direction.NORTH, network, false), STOCK, TransferKind.ITEM);

        store.hatch(store.floor()).filter().setStackInSlot(0, StoreRigs.only(new ItemStack(Items.IRON_NUGGET)));
        ShowroomStations.send(pad(helper, store.floor().east(), Direction.WEST, network, false), NUGGETS, TransferKind.ITEM);
        ShowroomStations.chest(helper, NUGGET_CHEST);
        gear(ShowroomStations.chest(helper, GEAR_CHEST));
        ShowroomStations.take(pad(helper, NUGGET_CHEST.south(), Direction.NORTH, network, false), NUGGETS, TransferKind.ITEM,
                ShowroomStations.KEEP);
    }

    private static void gear(IItemHandler chest) {
        for (int place = 0; place < ModItems.gear().size(); place++) {
            ItemStack tool = ModItems.gear().get(place).toStack();
            ItemStack ready = ((Gear) tool.getItem()).takesCrystal() ? GearRigs.fitted(tool, GearRigs.full(GearRigs.LITHIUM)) : tool;
            ShowroomStations.stock(chest, place, place + 1, () -> ready);
        }
        for (GearModule module : GearModule.values()) {
            ShowroomStations.stock(chest, 9 + module.ordinal(), 10 + module.ordinal(), () -> GearRigs.module(module));
        }
        for (int grade = 0; grade < ModItems.fluxCrystals().size(); grade++) {
            ItemStack crystal = GearRigs.full(grade);
            ShowroomStations.stock(chest, 18 + grade, 19 + grade, () -> crystal);
        }
    }

    private PadFace pad(GameTestHelper helper, BlockPos at, Direction towards, @Nullable UUID on, boolean diamond) {
        PadFace face = ShowroomStations.pad(helper, at, towards, on, diamond);
        pads.add(face);
        return face;
    }

    @Override
    String report() {
        return watch.report();
    }

    @Override
    @Nullable String fault() {
        GameTestHelper helper = helper();
        long now = helper.getLevel().getGameTime();
        watch.see("every pad of the stores in reach", !pads.isEmpty() && pads.stream().allMatch(PadFace::inReach), now);

        var vault = vaultRig(helper).vault();
        watch.stands("Flux Vault", vault, now);
        watch.lit("Flux Vault", helper, lamp(VAULT), now);
        long holds = vault.energyStorage().stored();
        watch.see("power coming into the Flux Vault", held >= 0 && holds > held, now, "it holds " + holds + " FE");
        held = holds;

        StratumTankBlockEntity tank = tankRig(helper).tank();
        watch.stands("Stratum Tank", tank, now);
        watch.lit("Stratum Tank", helper, lamp(TANK), now);
        watch.see("lava, Thermal Brine and water in the Stratum Tank, from the bottom up", tank.tank().fluids().stream().map(FluidStack::getFluid)
                .toList().equals(List.of(Fluids.LAVA, ModFluids.THERMAL_BRINE.source().get(), Fluids.WATER)), now);
        watch.see("a full cauldron at the Stratum Tank", helper.getBlockState(TANK.offset(SIZE, 0, SIZE / 2)).is(Blocks.WATER_CAULDRON), now);

        DepotStock stock = depotRig(helper).depot().stock();
        watch.stands("Depot", depotRig(helper).depot(), now);
        watch.lit("Depot", helper, lamp(DEPOT), now);
        watch.see("a charged crystal from the vault's charger in the Depot", holdsCharged(stock), now);
        IItemHandler chest = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(NUGGET_CHEST), null);
        watch.see("iron blocks out of the Depot as nuggets", chest != null && ShowroomStations.holds(chest, Items.IRON_NUGGET), now);
        return watch.missing(now);
    }

    private static boolean holdsCharged(DepotStock stock) {
        for (int slot = 0; slot < stock.getSlots(); slot++) {
            ItemStack held = stock.getStackInSlot(slot);
            if (held.is(ModItems.LEAD_FLUX_CRYSTAL.get()) && FluxCrystalItem.energyOf(held) == FluxCrystalItem.capacity(held)) {
                return true;
            }
        }
        return false;
    }

    @Override
    void clear() {
        pads.clear();
        held = -1;
        UUID gone = network;
        network = null;
        if (gone != null) {
            LogicPadTests.manager(helper()).delete(gone, LogicPadTests.testPlayer(helper(), "showroom", 2));
        }
    }
}
