package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.item.gear.Gear;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.DepotStock;
import dev.symo.actualgenerators.storage.StorageRing;
import dev.symo.actualgenerators.storage.StoreAddOn;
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
import java.util.Locale;
import java.util.UUID;

/**
 * The showroom's station for the three stores, east of the base, each five wide with Flux Glass
 * walls. The vault's power comes off the base's network; the items run on one of their own,
 * {@link #NETWORK}, since the base's sixteen channels are all taken once other mods are there. The Flux Vault stands there charged, takes
 * the power the base's machines leave over and charges Lead Flux Crystals in a Crystal Charger at its floor; the Stratum Tank takes the Thermal Brine
 * the Growth Chamber leaves over and fills a cauldron with water out of three fluids; the Depot
 * takes a chest of goods and the charged crystals, and hands iron back out as nuggets. Beside
 * it stands a chest with the tools and the Arc Suit, ready to be used.
 *
 * <p>Built once and left alone, as the base is: the water, the lava and the charge of the racks'
 * crystals are there before the stores stand, and go over to them as they form.
 */
public final class ShowroomStores extends BenchStations.Station {
    public static final String STORES = "showroom_stores";

    public static final String NETWORK = "Showroom Stores";

    // The channels of the stores' own network.
    private static final int STOCK = 0;
    private static final int EMPTIES = 1;
    private static final int NUGGETS = 2;

    /** Empty Lead Flux Crystals in the chest beside the vault, one to a slot. */
    private static final int WAITING = 54;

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
    /** What the vault holds at the first look less what its charger's crystals take, or null before that. */
    private @Nullable Long spare;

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

    @Override
    void raise(GameTestHelper helper) {
        UUID showroom = base.network();
        if (showroom == null) {
            throw new GameTestAssertException("the rig: the stores are built after the base, whose power they take");
        }
        watch.start(helper.getLevel().getGameTime());
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        network = manager.create(NETWORK, helper.getLevel().dimension());
        vault(helper, showroom);
        tank(helper);
        depot(helper);
        manager.wake(showroom);
        manager.wake(network);
    }

    // Every grade of Storage Ring a player can build, one to a store.
    private static StoreRigs.Store vaultRig(GameTestHelper helper) {
        return StoreRigs.vault(helper, VAULT, SIZE).with(StorageRing.DARMSTADTIUM);
    }

    private static StoreRigs.Store tankRig(GameTestHelper helper) {
        return StoreRigs.tank(helper, TANK, SIZE).with(StorageRing.STEEL);
    }

    private static StoreRigs.Store depotRig(GameTestHelper helper) {
        return StoreRigs.depot(helper, DEPOT, SIZE).with(StorageRing.TUNGSTEN);
    }

    private static BlockPos lamp(StoreRigs.Store store) {
        return store.corner().offset(-1, 0, store.size() / 2);
    }

    /** A redstone hatch in the floor's west edge that tells how full the store is, a lamp behind it; hands back the lamp. */
    static BlockPos fill(GameTestHelper helper, StoreRigs.Store store, HatchSignal says) {
        BlockPos hatch = lamp(store).east();
        ShowroomStations.signal(helper, hatch, lamp(store));
        EnergyBalanceTests.at(helper, hatch, HatchBlockEntity.class).setMode(says);
        return lamp(store);
    }

    /**
     * Racks of every crystal there is, all of them charged, and the vault takes that over. It has to hold more than the crystals that
     * wait for its charger take: they drink a hundred thousand FE a tick, more than the whole base makes.
     */
    private void vault(GameTestHelper helper, UUID showroom) {
        StoreRigs.Store store = vaultRig(helper);
        int spot = 0;
        for (BlockPos at : store.inside()) {
            ShowroomMiner.charge(StoreRigs.rack(helper, at, spot++ % ModItems.fluxCrystals().size()));
        }
        fill(helper, store, HatchSignal.ENERGY);
        store.lay(HatchKind.ENERGY);
        helper.setBlock(INJECTOR.north(), ModBlocks.hatch(HatchKind.ENERGY, HatchDirection.OUTPUT, MachineTier.NONE).get());
        store.hatch(INJECTOR.north()).setAuto(true);
        EnergyInjectorBlockEntity injector = ShowroomStations.machine(helper, INJECTOR, ModBlocks.ENERGY_INJECTOR.get(),
                EnergyInjectorBlockEntity.class);
        if (LogicPadTests.manager(helper).joinInjector(injector, network) == null) {
            throw new GameTestAssertException("the rig: the stores' injector could not join " + network);
        }
        PadFace power = pad(helper, store.crown().above(), Direction.DOWN, showroom);
        ShowroomStations.take(power, ShowroomStations.POWER, TransferKind.ENERGY, 0);

        BlockPos charger = store.floor().east();
        helper.setBlock(charger, ModBlocks.CRYSTAL_CHARGER.get());
        ShowroomStations.openTop(helper, charger, IoMode.BOTH);
        store.hatch(store.floor()).setAuto(true);
        PadFace crystals = pad(helper, charger.above(), Direction.DOWN, network);
        ShowroomStations.take(crystals, EMPTIES, TransferKind.ITEM, 0);
        ShowroomStations.send(crystals, STOCK, TransferKind.ITEM);
        ShowroomStations.stock(ShowroomStations.chest(helper, EMPTY_CRYSTALS), 0, WAITING, () -> new ItemStack(ModItems.LEAD_FLUX_CRYSTAL.get()));
        ShowroomStations.send(pad(helper, EMPTY_CRYSTALS.south(), Direction.NORTH, network), EMPTIES, TransferKind.ITEM);
    }

    private void tank(GameTestHelper helper) {
        StoreRigs.Store store = tankRig(helper).with(StoreAddOn.VOID);
        fill(helper, store, HatchSignal.ITEMS);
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
        // Iron goes in as blocks and comes out as nuggets, which takes the Compression Add-on.
        StoreRigs.Store store = depotRig(helper).with(StoreAddOn.values());
        for (BlockPos at : store.inside()) {
            helper.setBlock(at, ModBlocks.CRATE.get());
        }
        fill(helper, store, HatchSignal.ITEMS);
        store.lay(HatchKind.ITEM);
        ShowroomStations.take(pad(helper, store.crown().above(), Direction.DOWN, network), STOCK, TransferKind.ITEM, 0);
        IItemHandler goods = ShowroomStations.chest(helper, GOODS);
        for (int kind = 0; kind < KINDS.size(); kind++) {
            Item item = KINDS.get(kind);
            ShowroomStations.stock(goods, kind * 9, kind * 9 + 9, () -> new ItemStack(item, 64));
        }
        ShowroomStations.send(pad(helper, GOODS.south(), Direction.NORTH, network), STOCK, TransferKind.ITEM);

        store.hatch(store.floor()).filter().setStackInSlot(0, StoreRigs.only(new ItemStack(Items.IRON_NUGGET)));
        ShowroomStations.send(pad(helper, store.floor().east(), Direction.WEST, network), NUGGETS, TransferKind.ITEM);
        ShowroomStations.chest(helper, NUGGET_CHEST);
        gear(ShowroomStations.chest(helper, GEAR_CHEST));
        ShowroomStations.take(pad(helper, NUGGET_CHEST.south(), Direction.NORTH, network), NUGGETS, TransferKind.ITEM,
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
            ShowroomStations.stock(chest, 36 + grade, 37 + grade, () -> crystal);
        }
    }

    private PadFace pad(GameTestHelper helper, BlockPos at, Direction towards, @Nullable UUID on) {
        PadFace face = ShowroomStations.pad(helper, at, towards, on);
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
        watch.lit("Flux Vault", helper, lamp(vaultRig(helper)), now);
        if (spare == null) {
            spare = vault.held() - WAITING * FluxCrystalItem.capacity(new ItemStack(ModItems.LEAD_FLUX_CRYSTAL.get()));
        }
        if (spare < 0) {
            return String.format(Locale.ROOT, "the stores' Flux Vault goes empty: the %d crystals that wait for its charger take %,d FE more than it holds",
                    WAITING, -spare);
        }

        StratumTankBlockEntity tank = tankRig(helper).tank();
        watch.stands("Stratum Tank", tank, now);
        watch.lit("Stratum Tank", helper, lamp(tankRig(helper)), now);
        watch.see("lava, Thermal Brine and water in the Stratum Tank, from the bottom up", tank.tank().layers().stream().map(layer -> layer.fluid().getFluid())
                .toList().equals(List.of(Fluids.LAVA, ModFluids.THERMAL_BRINE.source().get(), Fluids.WATER)), now);
        watch.see("a full cauldron at the Stratum Tank", helper.getBlockState(TANK.offset(SIZE, 0, SIZE / 2)).is(Blocks.WATER_CAULDRON), now);

        DepotStock stock = depotRig(helper).depot().stock();
        watch.stands("Depot", depotRig(helper).depot(), now);
        watch.lit("Depot", helper, lamp(depotRig(helper)), now);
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
        spare = null;
        UUID gone = network;
        network = null;
        if (gone != null) {
            LogicPadTests.manager(helper()).delete(gone, LogicPadTests.testPlayer(helper(), "showroom", 2));
        }
    }
}
