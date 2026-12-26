package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.generator.EnchantmentCombustorBlockEntity;
import dev.symo.actualgenerators.generator.ImpactDynamoBlockEntity;
import dev.symo.actualgenerators.item.UpgradeItem;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.Movers;
import dev.symo.actualgenerators.machine.PerTickDoors;
import dev.symo.actualgenerators.machine.UpgradeInventory;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import dev.symo.actualgenerators.world.HarvesterBlockEntity;
import dev.symo.actualgenerators.world.WorkArea;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.PitcherCropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The finds of the bug hunt of 2026-12-26 that belong to no part's own tests: what must hold for
 * every item, every mover and every handler of another mod, whatever it says and then does.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class HardeningTests {
    private static final String EMPTY = "empty";
    private static final String PLATFORM = "platform";
    private static final TicketType<ChunkPos> HELD =
            TicketType.create("actualgenerators_gametest_edge", Comparator.comparingLong(ChunkPos::toLong));

    private HardeningTests() {
    }

    // ------------------------------------------------------------------ nothing is made of nothing

    /**
     * Two worn tools of ours in a crafting grid never leave more than two. The game mends two of a
     * kind into one, and a tool that comes back from every recipe comes back from that one too.
     */
    @GameTest(template = EMPTY)
    public static void twoWornToolsNeverMakeAThird(GameTestHelper helper) {
        List<String> walked = new ArrayList<>();
        List<String> wrong = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack worn = new ItemStack(item);
            if (!BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(ActualGenerators.MODID) || !worn.isDamageableItem()) {
                continue;
            }
            walked.add(item.toString());
            worn.setDamageValue(worn.getMaxDamage() / 2);
            CraftingInput grid = CraftingInput.of(2, 1, List.of(worn.copy(), worn.copy()));
            for (var recipe : helper.getLevel().getRecipeManager().getRecipesFor(RecipeType.CRAFTING, grid, helper.getLevel())) {
                ItemStack made = recipe.value().assemble(grid, helper.getLevel().registryAccess());
                int after = made.is(item) ? made.getCount() : 0;
                for (ItemStack left : recipe.value().getRemainingItems(grid)) {
                    after += left.is(item) ? left.getCount() : 0;
                }
                if (after > 2) {
                    wrong.add("two of " + item + " leave " + after + " by " + recipe.id());
                }
            }
        }
        helper.assertTrue(walked.size() >= 1, "the walk found the tools that wear out: " + walked);
        helper.assertTrue(wrong.isEmpty(), String.join("\n", wrong));
        helper.succeed();
    }

    /** Whatever the other side says it would take, what it did not take is still on this side. */
    @GameTest(template = EMPTY)
    public static void aHandlerThatTakesLessThanItSaidLosesNothing(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (boolean push : new boolean[]{true, false}) {
            ItemStackHandler from = new ItemStackHandler(1);
            from.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 64));
            ItemStackHandler to = new ItemStackHandler(1) {
                @Override
                public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                    if (simulate || getStackInSlot(slot).getCount() >= 20) {
                        return simulate ? ItemStack.EMPTY : stack;
                    }
                    ItemStack rest = super.insertItem(slot, stack.copyWithCount(Math.min(10, stack.getCount())), false);
                    return stack.copyWithCount(stack.getCount() - Math.min(10, stack.getCount()) + rest.getCount());
                }
            };
            boolean moved = push ? Movers.pushItems(from, to) : Movers.pullItems(to, from);
            int after = from.getStackInSlot(0).getCount() + to.getStackInSlot(0).getCount();
            if (!moved || after != 64) {
                wrong.add((push ? "pushed" : "pulled") + ": 64 iron before, " + after + " after, moved " + moved);
            }
        }

        EnergyStorage full = new EnergyStorage(1_000, 1_000, 1_000, 1_000);
        EnergyStorage taker = new EnergyStorage(1_000) {
            @Override
            public int receiveEnergy(int amount, boolean simulate) {
                return super.receiveEnergy(simulate ? amount : Math.min(10, amount), simulate);
            }
        };
        Movers.moveEnergy(full, taker, 1_000, 1, new PerTickDoors(), Direction.NORTH, true);
        if (taker.getEnergyStored() != 10 || full.getEnergyStored() != 990) {
            wrong.add("pushed 1000 FE into one that takes 10: it holds " + taker.getEnergyStored() + ", " + full.getEnergyStored() + " are left");
        }
        EnergyStorage giver = new EnergyStorage(1_000, 1_000, 1_000, 1_000) {
            @Override
            public int extractEnergy(int amount, boolean simulate) {
                return super.extractEnergy(simulate ? amount : Math.min(10, amount), simulate);
            }
        };
        EnergyStorage ours = new EnergyStorage(1_000);
        Movers.moveEnergy(giver, ours, 1_000, 1, new PerTickDoors(), Direction.NORTH, false);
        if (ours.getEnergyStored() != 10 || giver.getEnergyStored() != 990) {
            wrong.add("pulled 1000 FE from one that gives 10: " + ours.getEnergyStored() + " came, " + giver.getEnergyStored() + " are left");
        }
        helper.assertTrue(wrong.isEmpty(), String.join("\n", wrong));
        helper.succeed();
    }

    /** A lowered limit in the config costs nobody an upgrade that is already in: it only stops new ones. */
    @GameTest(template = EMPTY)
    public static void aLowerUpgradeLimitDeletesNoUpgrade(GameTestHelper helper) {
        int[] limit = {8};
        UpgradeInventory upgrades = new UpgradeInventory(type -> true, type -> limit[0], () -> {
        });
        int slot = UpgradeType.SPEED.ordinal();
        Item speed = BuiltInRegistries.ITEM.stream()
                .filter(item -> item instanceof UpgradeItem upgrade && upgrade.type() == UpgradeType.SPEED)
                .findFirst().orElseThrow(() -> new GameTestAssertException("no Speed Upgrade is registered"));
        upgrades.setStackInSlot(slot, new ItemStack(speed, 8));
        limit[0] = 4;
        upgrades.setStackInSlot(slot, new ItemStack(speed, 7));
        helper.assertValueEqual(upgrades.getStackInSlot(slot).getCount(), 7, "upgrades left after one of 8 was taken out under a limit of 4");
        upgrades.setStackInSlot(slot, new ItemStack(speed, 8));
        helper.assertValueEqual(upgrades.getStackInSlot(slot).getCount(), 7, "upgrades after one more was put in over the limit");
        upgrades.setStackInSlot(slot, ItemStack.EMPTY);
        upgrades.setStackInSlot(slot, new ItemStack(speed, 8));
        helper.assertValueEqual(upgrades.getStackInSlot(slot).getCount(), 4, "upgrades an empty slot takes at the limit");
        helper.succeed();
    }

    // ------------------------------------------------------------------ what comes out is whole

    /** Gear out of the Enchantment Combustor is that gear as it was made: it stacks and can be enchanted again. */
    @GameTest(template = EMPTY)
    public static void strippedGearIsAsGoodAsNew(GameTestHelper helper) {
        Holder<Enchantment> unbreaking = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.UNBREAKING);
        List<String> wrong = new ArrayList<>();
        int walked = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack fresh = new ItemStack(item);
            if (!fresh.isEnchantable()) {
                continue;
            }
            walked++;
            ItemStack enchanted = fresh.copy();
            enchanted.enchant(unbreaking, 3);
            ItemStack stripped = EnchantmentCombustorBlockEntity.stripped(enchanted);
            // A book is stripped into itself; an enchanted book is a different item and comes back as one.
            if (!ItemStack.isSameItemSameComponents(stripped, fresh) || !stripped.isEnchantable()) {
                wrong.add(item + " (enchantable again: " + stripped.isEnchantable() + ")");
            }
        }
        helper.assertTrue(walked > 40, "the walk found the gear that can be enchanted: " + walked);
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " of " + walked + " items come back spoilt, the first: "
                + (wrong.isEmpty() ? "" : wrong.getFirst()));
        helper.succeed();
    }

    /** A falling block that carries something in it lands: the dynamo would keep the block and lose what is in it. */
    @GameTest(template = PLATFORM)
    public static void theImpactDynamoLeavesABlockWithSomethingInIt(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        helper.setBlock(at, ModBlocks.IMPACT_DYNAMO.get());
        ImpactDynamoBlockEntity dynamo = helper.getBlockEntity(at);
        FallingBlockEntity falling = FallingBlockEntity.fall(helper.getLevel(), helper.absolutePos(at.above(2)), Blocks.SAND.defaultBlockState());
        falling.discard();
        helper.assertTrue(dynamo.absorb(falling, 10.0F), "it takes a plain block");
        falling.blockData = new CompoundTag();
        falling.blockData.putString("CustomName", "\"Mine\"");
        helper.assertTrue(!dynamo.absorb(falling, 10.0F), "it took a block with data in it, and the data is gone");
        helper.succeed();
    }

    /** A plant set back to young keeps everything about it that is not its age. */
    @GameTest(template = EMPTY)
    public static void aReplantedCropKeepsEverythingButItsAge(GameTestHelper helper) {
        // The game's own crops have nothing but an age; the pitcher crop's half stands in for what
        // another mod's crop carries beside it, such as water round it.
        BlockState young = Blocks.PITCHER_CROP.defaultBlockState();
        BlockState grown = young.setValue(PitcherCropBlock.AGE, PitcherCropBlock.MAX_AGE);
        BlockState upper = grown.setValue(PitcherCropBlock.HALF, DoubleBlockHalf.UPPER);
        helper.assertValueEqual(HarvesterBlockEntity.keepingTheRest(upper, grown, young),
                young.setValue(PitcherCropBlock.HALF, DoubleBlockHalf.UPPER), "the plant after the harvest");
        for (var block : List.of(Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS)) {
            CropBlock crop = (CropBlock) block;
            BlockState ripe = crop.getStateForAge(crop.getMaxAge());
            helper.assertValueEqual(HarvesterBlockEntity.keepingTheRest(ripe, ripe, crop.getStateForAge(0)),
                    crop.getStateForAge(0), "the game's own crop after the harvest");
        }
        helper.succeed();
    }

    /**
     * A machine at the edge of what is loaded leaves the last row of blocks alone: a block that goes
     * tells its neighbours, and the server read the chunk next door, or made it, on the spot.
     */
    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void aMachineAtTheEdgeOfWhatIsLoadedLoadsNothing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerChunkCache chunks = level.getChunkSource();
        ChunkPos chunk = new ChunkPos(-71_000, -71_000);
        BlockPos machine = chunk.getBlockAt(14, 100, 8);
        int unheard = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        // The chunk itself and none beside it.
        chunks.addRegionTicket(HELD, chunk, 0, chunk);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(LiveChunks.isThere(level, chunk.x, chunk.z), "the chunk is there"))
                .thenExecute(() -> {
                    helper.assertTrue(!LiveChunks.isThere(level, chunk.x + 1, chunk.z), "the rig: the chunk next to it is not");
                    for (int x = 13; x <= 15; x++) {
                        level.setBlock(chunk.getBlockAt(x, 102, 8), Blocks.STONE.defaultBlockState(), unheard);
                    }
                    level.setBlock(machine, ModBlocks.BLOCK_SHIFTER.get().defaultBlockState(), unheard);
                    if (!(level.getBlockEntity(machine) instanceof BlockShifterBlockEntity shifter)) {
                        throw new GameTestAssertException("the rig: no shifter far away");
                    }
                    shifter.applyLearned(List.of("mode=break", "kind=minecraft:stone"));
                    shifter.setArea(new WorkArea(3, 1, 1, 0, 2, 0));
                    for (int tick = 0; tick < 400; tick++) {
                        WorldMachineRigs.power(shifter);
                        shifter.serverTick(level, machine, shifter.getBlockState());
                    }
                    helper.assertTrue(level.getBlockState(chunk.getBlockAt(13, 102, 8)).isAir()
                            && level.getBlockState(chunk.getBlockAt(14, 102, 8)).isAir(), "the rig: it takes the stone inside the chunk");
                    helper.assertTrue(!LiveChunks.isThere(level, chunk.x + 1, chunk.z), "the machine loaded the chunk next to its own");
                    helper.assertTrue(level.getBlockState(chunk.getBlockAt(15, 102, 8)).is(Blocks.STONE), "the stone at the edge stays");
                    level.setBlock(machine, Blocks.AIR.defaultBlockState(), unheard);
                    chunks.removeRegionTicket(HELD, chunk, 0, chunk);
                })
                .thenSucceed();
    }
}
