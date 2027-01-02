package dev.symo.actualgenerators.storage;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.CardContents;
import dev.symo.actualgenerators.machine.CardPart;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.multiblock.HatchIntake;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.HatchSignal;
import dev.symo.actualgenerators.machine.multiblock.StoreItems;
import dev.symo.actualgenerators.menu.DepotMenu;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/**
 * A room of Crates as one inventory ({@link DepotStock}). The items are the Crates' and stay in
 * them whatever happens to the walls; the controller counts them and holds nothing.
 */
public class DepotBlockEntity extends StoreBlockEntity {
    private static final String KEY_SHOWN_AS = "ShownAs";
    private static final String CARD_SHOWN_AS = "show_as";

    /** In which form each kind is shown outside. Saved here and not with an add-on: one that is put back finds it as it was. */
    private final ShownForms shownForms = new ShownForms();
    /** Finds nothing once this controller is gone: the Crates are counted by the one that stands there now. */
    private final DepotStock stock = new DepotStock(this::eachCrate, this::chunksMissing, () -> isRemoved() ? null : getLevel(), this::ringFactor,
            this::stockChanged, () -> counting().open(this), () -> has(StoreAddOn.COMPRESSION), this::surplus, shownForms);
    /** Goes up with every change: what a window compares to know that its list is old. */
    @dev.symo.actualgenerators.machine.NotSaved("a counter for open windows: starts again with the world")
    private int changes;

    public DepotBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DEPOT.get(), pos, state, () -> 0L,
                () -> ServerConfig.valueOr(ServerConfig.DEPOT_MAX_SIZE, 9));
    }

    @Override
    public Block shellCasing() {
        return ModBlocks.MACHINE_CASING.get();
    }

    /** Decking does as well, in any mix: it is what every Depot was built of before, and what a later one may look like. */
    @Override
    protected List<Block> casings() {
        return List.of(ModBlocks.MACHINE_CASING.get(), ModBlocks.POLYMER_DECKING.get());
    }

    @Override
    protected List<Block> interiorBlocks() {
        return List.of(ModBlocks.CRATE.get());
    }

    @Override
    protected HatchKind keeps() {
        return HatchKind.ITEM;
    }

    /** All of them: it is the one that keeps items. */
    @Override
    public boolean acceptsAddOn(StoreAddOn kind) {
        return true;
    }

    /** What one Crate holds on its own. */
    @Override
    public long startsToKeep() {
        return CrateBlockEntity.itemsFor(1, MOST_KEPT);
    }

    // ------------------------------------------------------------------ the crates

    @Override
    public List<Room> roomFor(int inside, @Nullable StorageRing ring) {
        long items = DepotStock.itemsIn(inside, ring);
        ItemStack crate = new ItemStack(ModBlocks.CRATE.get());
        return List.of(items >= DepotStock.MOST_ITEMS
                ? new Room(crate, StorageRing.tooMuch(), Component.translatable(Counted.key("gui.actualgenerators.depot.would_hold.too_much", inside),
                        Numbers.grouped(inside), StorageRing.tooMuch()))
                : new Room(crate, Component.translatable("jei.actualgenerators.calculator.items", Numbers.scaled(items)),
                        Component.translatable(Counted.key("gui.actualgenerators.depot.would_hold", inside), Numbers.grouped(inside), Numbers.scaled(items))));
    }

    public DepotStock stock() {
        return stock;
    }

    public int changes() {
        return changes;
    }

    /**
     * So many of them as a hand puts them in: what has no room is not destroyed, whatever add-on there is.
     *
     * @return how many went in, or would
     */
    public int putByHand(ItemStack stack, int amount, boolean simulate) {
        int[] put = new int[1];
        if (isFormed() && amount > 0 && !stack.isEmpty()) {
            byHand(() -> put[0] = stock.insert(stack, amount, simulate));
        }
        return put[0];
    }

    @Override
    public TransferKind counts() {
        return TransferKind.ITEM;
    }

    @Override
    public long held() {
        return stock.items();
    }

    private void stockChanged() {
        changes++;
    }

    // ------------------------------------------------------------------ in which form it is shown

    /** From here on pipes, pads and storage systems see a kind in this form, or in {@link ShownForms#ALL all} of them. Nothing in the Crates changes. */
    public void showAs(ItemFamily family, int form) {
        if (shownForms.choose(family, form)) {
            shownAnew();
        }
    }

    private void shownAnew() {
        setChanged();
        stock.shownAnew();
        if (level instanceof ServerLevel server && isFormed()) {
            tellReaders(server, worldPosition);
            Structure box = structure();
            for (BlockPos hatch : box == null ? List.<BlockPos>of() : box.hatches()) {
                tellReaders(server, hatch);
            }
        }
    }

    /** Whoever stands at a door and keeps what it read looks again: at most six places at each of its doors, when somebody chose. */
    private static void tellReaders(ServerLevel level, BlockPos door) {
        for (Direction side : Direction.values()) {
            BlockPos beside = door.relative(side);
            if (LiveChunks.isThere(level, beside)) {
                StoreReaders.lookAgain(level, beside);
            }
        }
    }

    @Override
    protected void onCard(CardContents card) {
        super.onCard(card);
        for (int line = 0; line < ShownForms.CARD_LINES; line++) {
            int place = line;
            card.setting(CardPart.WORK, place == 0 ? CARD_SHOWN_AS : CARD_SHOWN_AS + "." + (place + 1), () -> {
                List<String> lines = shownForms.lines();
                // The first is always there: it is the one that says what was chosen before is no more.
                return place < lines.size() ? lines.get(place) : place == 0 ? "" : null;
            }, text -> {
                shownForms.read(text, place == 0);
                shownAnew();
            });
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        shownForms.load(tag.getCompound(KEY_SHOWN_AS));
        super.loadAdditional(tag, registries);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!shownForms.isEmpty()) {
            tag.put(KEY_SHOWN_AS, shownForms.save());
        }
    }

    private void eachCrate(Consumer<CrateBlockEntity> to) {
        if (level == null) {
            return;
        }
        for (BlockPos pos : inside()) {
            CrateBlockEntity crate = LiveChunks.entityAt(level, pos, CrateBlockEntity.class);
            if (crate != null) {
                to.accept(crate);
            }
        }
    }

    /** Which of the box's chunks are away, one bit each. One that only stays in memory goes and comes back without a word. */
    private long chunksMissing() {
        Structure box = structure();
        if (box == null || !(level instanceof ServerLevel server)) {
            return 0;
        }
        long missing = 0;
        ChunkPos last = new ChunkPos(box.max());
        for (int x = new ChunkPos(box.min()).x; x <= last.x; x++) {
            for (int z = new ChunkPos(box.min()).z; z <= last.z; z++) {
                missing = missing << 1 | (LiveChunks.isThere(server, x, z) ? 0 : 1);
            }
        }
        return missing;
    }

    /** What stood in it stands on its own again, and shows how full it is as that. */
    @Override
    protected void onStructureLeaving(ServerLevel level) {
        super.onStructureLeaving(level);
        stock.forget();
        eachCrate(crate -> {
            crate.countedBy(null, false);
            crate.standsWith(1);
        });
    }

    @Override
    protected void onStructureValidated(ServerLevel level) {
        // First: what lies in a hatch goes into the Crates that stand there now.
        stock.forget();
        super.onStructureValidated(level);
    }

    @Override
    public int report(HatchSignal mode) {
        return mode == HatchSignal.ITEMS ? level(stock.fillPermille(), 1000) : super.report(mode);
    }

    // ------------------------------------------------------------------ doors

    @Override
    public @Nullable IEnergyStorage hatchEnergy() {
        return null;
    }

    @Override
    public @Nullable IEnergyStorage energyForSide(@Nullable Direction side) {
        return null;
    }

    @Override
    public StoreItems doorItems() {
        return stock;
    }

    /** Anything: which of it comes in is the hatch's own Filter's to say. */
    @Override
    protected HatchIntake buildIntake(ServerLevel level) {
        return HatchIntake.anyOf(stack -> true);
    }

    @Override
    public @Nullable IItemHandler itemsForSide(@Nullable Direction side) {
        return isDoor(side) ? stock : null;
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new DepotMenu(containerId, playerInventory, this);
    }
}
