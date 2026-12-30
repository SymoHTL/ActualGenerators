package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.compat.Doors;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.generator.EnchantmentCombustorBlockEntity;
import dev.symo.actualgenerators.generator.HeatPockets;
import dev.symo.actualgenerators.generator.ImpactDynamoBlockEntity;
import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.item.ThermalProbeItem;
import dev.symo.actualgenerators.item.UpgradeItem;
import dev.symo.actualgenerators.logistics.Chemicals;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.NamePattern;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.SystemStore;
import dev.symo.actualgenerators.logistics.SystemStores;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.LiveChunks;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.Movers;
import dev.symo.actualgenerators.machine.PerTickDoors;
import dev.symo.actualgenerators.machine.UpgradeInventory;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.processing.ChunkOres;
import dev.symo.actualgenerators.processing.ResonanceCrusherBlockEntity;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.recipe.HatchRecipe;
import dev.symo.actualgenerators.recipe.MultiblockRecipeInput;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModRecipes;
import dev.symo.actualgenerators.world.BlockShifterBlockEntity;
import dev.symo.actualgenerators.world.HarvesterBlockEntity;
import dev.symo.actualgenerators.world.MachineTank;
import dev.symo.actualgenerators.world.RefusedPlaces;
import dev.symo.actualgenerators.world.WorkArea;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.PitcherCropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * The finds of the bug hunt of 2026-12-26 that belong to no part's own tests: what must hold for
 * every item, every mover and every handler of another mod, whatever it says and then does.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class HardeningTests {
    private static final String EMPTY = "empty";
    private static final String PLATFORM = "platform";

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
            boolean moved = push ? Movers.pushItems(from, to) : Movers.pullItems(to, from, rest -> {
            });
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
        HeldChunks chunk = new HeldChunks(helper, -71_100, -71_000);
        BlockPos machine = chunk.at(14, 100, 8);
        int unheard = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        // The chunk itself and none beside it.
        chunk.hold(HeldChunks.ALONE);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere(), "the chunk is there"))
                .thenExecute(() -> {
                    helper.assertTrue(!chunk.isNextThere(), "the rig: the chunk next to it is not");
                    for (int x = 13; x <= 15; x++) {
                        level.setBlock(chunk.at(x, 102, 8), Blocks.STONE.defaultBlockState(), unheard);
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
                    helper.assertTrue(level.getBlockState(chunk.at(13, 102, 8)).isAir()
                            && level.getBlockState(chunk.at(14, 102, 8)).isAir(), "the rig: it takes the stone inside the chunk");
                    helper.assertTrue(!chunk.isNextThere(), "the machine loaded the chunk next to its own");
                    helper.assertTrue(level.getBlockState(chunk.at(15, 102, 8)).is(Blocks.STONE), "the stone at the edge stays");
                    level.setBlock(machine, Blocks.AIR.defaultBlockState(), unheard);
                    chunk.letGo();
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the second hunt, 2026-12-26

    /** A tank that holds more than its size (an upgrade out, a config turned down) keeps it when somebody pours more in. */
    @GameTest(template = PLATFORM)
    public static void aTankThatGotSmallerLosesNothing(GameTestHelper helper) {
        int[] size = {4_000};
        MachineTank tank = new MachineTank(() -> size[0], () -> {
        });
        tank.fill(new FluidStack(Fluids.WATER, 4_000), IFluidHandler.FluidAction.EXECUTE);
        size[0] = 1_000;
        BlockPos at = new BlockPos(2, 2, 2);
        helper.setBlock(at, ModBlocks.FLUID_INPUT_HATCH.get());
        var hatch = EnergyBalanceTests.at(helper, at, HatchBlockEntity.class).tank();
        hatch.setFluid(new FluidStack(Fluids.WATER, 3 * hatch.getCapacity()));
        for (var each : List.of(tank, hatch)) {
            int held = each.getFluidAmount();
            helper.assertValueEqual(each.fill(new FluidStack(Fluids.WATER, 100), IFluidHandler.FluidAction.EXECUTE), 0, "water that goes into a tank too full");
            helper.assertValueEqual(each.getFluidAmount(), held, "water in it after that");
        }
        helper.succeed();
    }

    /** A pack's recipe that costs nothing never ends, and one that gives nothing eats for ever: neither is read. */
    @GameTest(template = PLATFORM)
    public static void aRecipeThatCostsOrGivesNothingIsNotRead(GameTestHelper helper) {
        String crushing = "{'ingredient':{'item':'minecraft:cobblestone'},'count':%s,'result':{'id':'minecraft:gravel'}}";
        String blast = "{'ingredients':[%s],'results':[%s]}";
        String iron = "{'item':'minecraft:iron_ingot','count':1}";
        String gravel = "{'id':'minecraft:gravel'}";
        List<String> wrong = new ArrayList<>();
        reads(helper, wrong, ModRecipes.CRUSHING_SERIALIZER.get(), crushing.formatted(2), true);
        reads(helper, wrong, ModRecipes.CRUSHING_SERIALIZER.get(), crushing.formatted(0), false);
        reads(helper, wrong, ModRecipes.CRUSHING_SERIALIZER.get(), crushing.formatted(-1), false);
        reads(helper, wrong, ModRecipes.BLAST_SMELTING_SERIALIZER.get(), blast.formatted(iron, gravel), true);
        reads(helper, wrong, ModRecipes.BLAST_SMELTING_SERIALIZER.get(), blast.formatted("", gravel), false);
        reads(helper, wrong, ModRecipes.BLAST_SMELTING_SERIALIZER.get(), blast.formatted(iron, ""), false);
        for (ChemicalRecipe.Kind kind : ChemicalRecipe.Kind.values()) {
            if (kind == ChemicalRecipe.Kind.DRILLING) {
                // Takes nothing by its nature, and one that brings nothing up is kept out of the chunks (ChunkOres.canBringUp).
                continue;
            }
            reads(helper, wrong, kind.serializer(), blast.formatted(iron, gravel), true);
            reads(helper, wrong, kind.serializer(), blast.formatted("", gravel), false);
            reads(helper, wrong, kind.serializer(), blast.formatted(iron, ""), false);
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " recipes read that should not be, or not read: " + wrong);
        helper.succeed();
    }

    private static void reads(GameTestHelper helper, List<String> wrong, RecipeSerializer<?> serializer, String json, boolean wanted) {
        var read = serializer.codec().codec().parse(helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE),
                JsonParser.parseString(json.replace('\'', '"')));
        if (read.isSuccess() != wanted) {
            wrong.add(json + read.error().map(error -> ": " + error.message()).orElse(""));
        }
    }

    /** The ores of a chunk are laid out in a list as long as their shares together: shares out of a config stay short, and keep their measure. */
    @GameTest(template = PLATFORM)
    public static void oreSharesOfAnySizeFitTheList(GameTestHelper helper) {
        helper.assertValueEqual(ChunkOres.scaled(List.of(50, 25, 15, 10)), List.of(50, 25, 15, 10), "the shipped shares");
        helper.assertValueEqual(ChunkOres.scaled(List.of(2_000_000_000, 1_000_000_000, 1)), List.of(1_000, 500, 1), "shares of billions");
        helper.succeed();
    }

    /** A pocket as big as a number gets grows full, and not past it to less than nothing. */
    @GameTest(template = PLATFORM)
    public static void theLargestPocketGrowsFull(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HeatPockets pockets = HeatPockets.get(level);
        ChunkPos chunk = new ChunkPos(100_010, 100_000);
        long now = level.getGameTime();
        pockets.set(chunk, Long.MAX_VALUE - 5, Long.MAX_VALUE, now);
        helper.assertValueEqual(pockets.remaining(level, chunk, now + 100), Long.MAX_VALUE, "FE in it a hundred ticks later");
        helper.assertValueEqual(ThermalProbeItem.share(Long.MAX_VALUE, Long.MAX_VALUE), 100, "percent of it a Thermal Probe says is left");
        pockets.set(chunk, 0, 0, now);
        helper.succeed();
    }

    /** What a config says of a grade is brought to what a machine runs with: none at all would stand still for good, and less would pay. */
    @GameTest(template = PLATFORM)
    public static void noGradeStandsStillOrPays(GameTestHelper helper) {
        helper.assertValueEqual(List.of(MachineTier.within(0, 0.01, 1_000), MachineTier.within(-3, 1, 1_000), MachineTier.within(Double.NaN, 1, 1_000),
                MachineTier.within(1.0E12, 1, 1_000), MachineTier.within(12, 1, 1_000)), List.of(0.01, 1.0, 1.0, 1_000.0, 12.0), "what is made of a config's numbers");
        helper.succeed();
    }

    /**
     * A small box against the side of a larger one, a course higher, with the one wall between them: the hatch
     * in it works for one of them, however often the other looks, and goes on for the box that stands when the
     * other is taken down.
     */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aHatchInASharedWallGoesOnForTheOther(GameTestHelper helper) {
        BlockPos large = LARGE_BOX;
        BlockPos small = SMALL_BOX;
        BlockPos shared = small.offset(2, 2, 0);
        BlockPos alsoShared = shared.above();
        BlockPos[] owner = new BlockPos[1];
        helper.startSequence()
                .thenExecute(() -> {
                    twoBoxesWithOneWall(helper);
                    helper.setBlock(shared, ModBlocks.hatch(HatchKind.ENERGY, HatchDirection.OUTPUT, MachineTier.NETHERITE).get());
                    helper.setBlock(alsoShared, ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.NETHERITE).get());
                })
                .thenExecuteAfter(20, () -> {
                    for (BlockPos controller : List.of(large, small)) {
                        helper.assertTrue(EnergyBalanceTests.at(helper, controller, MultiblockControllerBlockEntity.class).isFormed(),
                                "the rig: both boxes stand");
                    }
                    owner[0] = ownerOf(helper, shared, large, small);
                    EnergyBalanceTests.at(helper, owner[0].equals(large) ? small : large, MultiblockControllerBlockEntity.class).requestRevalidation();
                })
                .thenExecuteAfter(5, () -> {
                    helper.assertValueEqual(ownerOf(helper, shared, large, small), owner[0], "the box the hatch works for once the other has looked at its walls");
                    assertSaysTheHatchIsTaken(helper, owner[0], owner[0].equals(large) ? small : large);
                    var serves = EnergyBalanceTests.at(helper, shared, HatchBlockEntity.class).controller();
                    helper.setBlock(serves.getBlockPos().equals(helper.absolutePos(large)) ? large : small, Blocks.AIR);
                })
                .thenExecuteAfter(20, () -> {
                    var serves = EnergyBalanceTests.at(helper, shared, HatchBlockEntity.class).controller();
                    helper.assertTrue(serves != null, "the hatch in the shared wall serves nobody since the other box is gone");
                    helper.assertTrue(serves.hatchEnergyBonus() > 0, "the box that has the hatch now is lent nothing by it");
                    helper.assertValueEqual(serves.takenHatches(), 0, "hatches the box that is left calls taken");
                    helper.assertTrue(serves.halt() != Halt.HATCH_TAKEN, "the box that is left says its hatch is taken");
                })
                .thenSucceed();
    }

    private static final BlockPos LARGE_CORNER = new BlockPos(2, 2, 0);
    private static final BlockPos LARGE_BOX = MultiblockRigs.controllerPos(LARGE_CORNER, 5);
    private static final BlockPos SMALL_BOX = new BlockPos(0, 3, 2);

    /** Two Annihilation Furnaces, their controllers at the two places, whose boxes have a part of a wall in common. */
    private static void twoBoxesWithOneWall(GameTestHelper helper) {
        Block furnace = ModBlocks.ANNIHILATION_FURNACE.get();
        BlockPos.betweenClosed(SMALL_BOX.north(), SMALL_BOX.offset(2, 6, 1)).forEach(pos -> helper.setBlock(pos, MultiblockRigs.shellOf(furnace)));
        BlockPos.betweenClosed(SMALL_BOX.offset(1, 1, 0), SMALL_BOX.offset(1, 5, 0)).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
        MultiblockRigs.buildBox(helper, LARGE_CORNER, furnace, 5, 7, 5, pos -> true);
        helper.setBlock(SMALL_BOX, furnace.defaultBlockState().setValue(MultiblockControllerBlock.FACING, Direction.WEST));
    }

    /** A box that stands still for another reason names that one, though a hatch it could use as well works for its neighbour. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aTakenHatchIsNotBlamedForSomethingElse(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    twoBoxesWithOneWall(helper);
                    BlockState energy = ModBlocks.hatch(HatchKind.ENERGY, HatchDirection.OUTPUT, MachineTier.NETHERITE).get().defaultBlockState();
                    helper.setBlock(SMALL_BOX.above(2), energy);
                    helper.setBlock(LARGE_CORNER.offset(4, 3, 2), energy);
                    helper.setBlock(SMALL_BOX.offset(2, 2, 0), ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.NETHERITE).get());
                })
                .thenExecuteAfter(25, () -> {
                    int taken = 0;
                    for (BlockPos controller : List.of(LARGE_BOX, SMALL_BOX)) {
                        var box = EnergyBalanceTests.at(helper, controller, MultiblockControllerBlockEntity.class);
                        helper.assertTrue(box.isFormed() && box.hatchEnergyBonus() > 0, "the rig: both boxes stand, each with an energy hatch of its own");
                        helper.assertValueEqual(box.halt(), Halt.NO_HEAT, "why the box without a coil and with " + box.takenHatches() + " hatches of its neighbour's stands still");
                        taken += box.takenHatches();
                    }
                    helper.assertValueEqual(taken, 1, "the rig: hatches in the wall between them that work for the other");
                })
                .thenSucceed();
    }

    /** Which reasons a hatch can be to blame for: one the machine cannot be without, and one that would bring what is missing. */
    @GameTest(template = PLATFORM)
    public static void onlyAReasonAHatchCouldEndIsPutOnATakenOne(GameTestHelper helper) {
        Map<String, Set<Halt>> expected = Map.of(
                "ENERGY OUTPUT", EnumSet.complementOf(EnumSet.of(Halt.NONE, Halt.REDSTONE, Halt.NOT_FORMED, Halt.HATCH_TAKEN)),
                "ITEM INPUT", EnumSet.of(Halt.NO_INPUT, Halt.NO_RECIPE, Halt.TOO_LITTLE, Halt.NO_FUEL, Halt.NO_MUD, Halt.NO_ITEM_INPUT_HATCH, Halt.NO_FLUID_INPUT_HATCH),
                "FLUID INPUT", EnumSet.of(Halt.NO_INPUT, Halt.NO_RECIPE, Halt.TOO_LITTLE, Halt.NO_FUEL, Halt.NO_MUD, Halt.NO_ITEM_INPUT_HATCH, Halt.NO_FLUID_INPUT_HATCH),
                "ITEM OUTPUT", EnumSet.of(Halt.NO_ITEM_OUTPUT_HATCH),
                "FLUID OUTPUT", EnumSet.of(Halt.NO_FLUID_OUTPUT_HATCH));
        expected.forEach((hatch, reasons) -> {
            String[] of = hatch.split(" ");
            for (Halt why : Halt.values()) {
                if (why != Halt.HATCH_TAKEN) {
                    helper.assertValueEqual(MultiblockControllerBlockEntity.couldEndWith(why, HatchKind.valueOf(of[0]), HatchDirection.valueOf(of[1])), reasons.contains(why),
                            "whether " + why + " can end with a hatch of the kind " + hatch);
                }
            }
        });
        helper.succeed();
    }

    /** The player is shown that one multiblock does not work while the other has the hatch. */
    private static void assertSaysTheHatchIsTaken(GameTestHelper helper, BlockPos owner, BlockPos other) {
        var works = EnergyBalanceTests.at(helper, owner, MultiblockControllerBlockEntity.class);
        var waits = EnergyBalanceTests.at(helper, other, MultiblockControllerBlockEntity.class);
        helper.assertValueEqual(waits.takenHatches(), 2, "hatches in its wall that work for the other box, as the box without them counts them");
        helper.assertValueEqual(waits.halt(), Halt.HATCH_TAKEN, "why the box without the hatches stands still");
        helper.assertValueEqual(works.takenHatches(), 0, "the same of the box they work for");
        helper.assertTrue(works.halt() != Halt.HATCH_TAKEN, "the box the hatches work for says they are taken");
    }

    /** Which of two standing boxes the hatch in their wall works for; that one is lent its buffer, and the other nothing. */
    private static BlockPos ownerOf(GameTestHelper helper, BlockPos hatch, BlockPos one, BlockPos two) {
        var serves = EnergyBalanceTests.at(helper, hatch, HatchBlockEntity.class).controller();
        helper.assertTrue(serves != null, "the rig: the hatch in the wall serves one of them");
        BlockPos owner = serves.getBlockPos().equals(helper.absolutePos(one)) ? one : two;
        var other = EnergyBalanceTests.at(helper, owner.equals(one) ? two : one, MultiblockControllerBlockEntity.class);
        helper.assertTrue(serves.hatchEnergyBonus() > 0, "the box the hatch in the wall works for is lent nothing by it");
        helper.assertValueEqual(other.hatchEnergyBonus(), 0L, "FE the hatch lends the box it does not work for");
        return owner;
    }

    /** A pack's recipe that makes two hatches of one, or takes two for one, does not copy or lose what is in a hatch: it takes empty ones. */
    @GameTest(template = PLATFORM)
    public static void whatAHatchCarriesGoesIntoOneHatch(GameTestHelper helper) {
        ItemStack empty = new ItemStack(ModBlocks.ENERGY_OUTPUT_HATCH.get());
        ItemStack filled = empty.copy();
        filled.set(DataComponents.CUSTOM_NAME, Component.literal("carries"));
        List<String> wrong = new ArrayList<>();
        for (int takes = 1; takes <= 2; takes++) {
            for (int makes = 1; makes <= 2; makes++) {
                NonNullList<Ingredient> hatches = NonNullList.withSize(takes, Ingredient.of(empty));
                HatchRecipe.Shapeless loose = new HatchRecipe.Shapeless(new ShapelessRecipe("", CraftingBookCategory.MISC, empty.copyWithCount(makes), hatches));
                HatchRecipe.Shaped shaped = new HatchRecipe.Shaped(new ShapedRecipe("", CraftingBookCategory.MISC,
                        ShapedRecipePattern.of(Map.of('h', Ingredient.of(empty)), "h".repeat(takes)), empty.copyWithCount(makes)));
                for (int full = 0; full <= takes; full++) {
                    List<ItemStack> grid = new ArrayList<>();
                    for (int slot = 0; slot < takes; slot++) {
                        grid.add(slot < full ? filled : empty);
                    }
                    CraftingInput input = CraftingInput.of(takes, 1, grid);
                    boolean may = full == 0 || full == 1 && makes == 1;
                    if (loose.matches(input, helper.getLevel()) != may || shaped.matches(input, helper.getLevel()) != may) {
                        wrong.add(full + " full of " + takes + " into " + makes);
                    }
                }
            }
        }
        helper.assertTrue(wrong.isEmpty(), "what a hatch carries is copied, is lost or stops a recipe it need not: " + wrong);
        helper.succeed();
    }

    /** A mod that knows this one chemical, has it nowhere, and can only say what it is called on a client. */
    private static Chemicals.Source aModWith(ResourceLocation own) {
        return (Chemicals.Source) Proxy.newProxyInstance(Chemicals.class.getClassLoader(), new Class<?>[] {Chemicals.Source.class},
                (self, method, asked) -> switch (method.getName()) {
                    case "knows" -> own.equals(asked[0]);
                    case "equals" -> self == asked[0];
                    case "hashCode" -> 1;
                    case "isIn" -> false;
                    case "all", "tags", "members" -> List.of();
                    case "behind" -> (Supplier<?>) () -> null;
                    case "name" -> throw new GameTestAssertException("the stand-in for a name only a client has");
                    default -> null;
                });
    }

    /** A pad looks for a name through everything that comes by: one that can not be read on a server is found by its id. */
    @GameTest(template = PLATFORM)
    public static void aThingThatCanNotBeNamedIsFoundByItsId(GameTestHelper helper) {
        ResourceLocation own = ResourceLocation.fromNamespaceAndPath("nameless_mod", "acid");
        Chemicals.Source nameless = aModWith(own);
        Chemicals.ask(nameless);
        boolean byId;
        boolean byName;
        try {
            byName = FilterContents.Entry.ofName(NamePattern.of("sour")).matches(own);
            byId = FilterContents.Entry.ofName(NamePattern.of("nameless_mod:ac")).matches(own);
        } catch (GameTestAssertException through) {
            throw new GameTestAssertException("a mod's name that only a client has stops the send");
        } finally {
            Chemicals.works(nameless, () -> {
                throw new NoSuchFieldError("the stand-in goes again");
            });
        }
        helper.assertTrue(byId && !byName, "found by its id " + byId + ", and by a name it has not " + byName);
        helper.succeed();
    }

    /** A mod whose version lacks what our class for it asks for is left out whole, with a line in the log. */
    @GameTest(template = PLATFORM)
    public static void aModThatMovedIsLeftOut(GameTestHelper helper) {
        ResourceLocation own = ResourceLocation.fromNamespaceAndPath("moved_mod", "acid");
        Chemicals.Source moved = aModWith(own);
        Chemicals.ask(moved);
        helper.assertTrue(Chemicals.works(moved, () -> {
        }) && Chemicals.knows(own), "one with everything in its place is asked");
        helper.assertTrue(!Chemicals.works(moved, () -> {
            throw new NoSuchFieldError("the stand-in for a mod that is too old");
        }), "one that lacks something says so");
        helper.assertTrue(!Chemicals.knows(own), "and is not asked again");

        BlockPos chest = new BlockPos(2, 2, 2);
        BlockPos theirs = helper.absolutePos(chest);
        int[] tried = new int[1];
        SystemStores.ask((level, pos, side) -> {
            if (pos.equals(theirs)) {
                tried[0]++;
                throw new NoSuchMethodError("the stand-in for a storage system that is too old");
            }
            return () -> null;
        });
        LogicPadTests.barrel(helper, chest);
        LogicPadTests.pad(helper, chest.south(), Direction.NORTH);
        try {
            LogicPadTests.face(helper, chest.south()).targetItems();
        } catch (NoSuchMethodError through) {
            throw new GameTestAssertException("a storage system that is too old throws in the middle of a send");
        }
        helper.assertValueEqual(tried[0], 1, "how often it was asked");
        helper.succeed();
    }

    /**
     * The same at the start of the game, where an error stops all of it: a mod of a version that lacks something is left out,
     * and the ones after it are asked. Mutation: {@code Doors.ask} without its catch.
     */
    @GameTest(template = PLATFORM)
    public static void aModThatMovedDoesNotStopTheGame(GameTestHelper helper) {
        List<String> asked = new ArrayList<>();
        try {
            helper.assertTrue(!Doors.ask("minecraft", () -> {
                asked.add("the one that is too old");
                throw new NoSuchMethodError("the stand-in for a mod that is too old");
            }), "one that lacks something says so");
        } catch (NoSuchMethodError through) {
            throw new GameTestAssertException("a mod that is too old stops the game at its start");
        }
        helper.assertTrue(Doors.ask("minecraft", () -> asked.add("the next")), "one with everything in its place is asked");
        helper.assertTrue(!Doors.ask("no_such_mod_at_all", () -> asked.add("one that is not there")), "one that is not there says so");
        helper.assertValueEqual(asked, List.of("the one that is too old", "the next"), "which were asked");
        helper.succeed();
    }

    /** A storage system that has its list and lacks a call only a send makes is found out before the send. Mutation: no {@code everything}. */
    @GameTest(template = PLATFORM)
    public static void aSystemThatLacksACallIsFoundOutBeforeTheSend(GameTestHelper helper) {
        BlockPos chest = new BlockPos(2, 2, 2);
        BlockPos theirs = helper.absolutePos(chest);
        SystemStore half = new HalfASystem();
        SystemStores.ask((level, pos, side) -> () -> pos.equals(theirs) ? half : null);
        LogicPadTests.barrel(helper, chest);
        LogicPadTests.pad(helper, chest.south(), Direction.NORTH);
        PadFace pad = LogicPadTests.face(helper, chest.south());
        try {
            helper.assertTrue(pad.targetSystem() == null, "a system that lacks a call is no system, and its block is a plain one");
        } catch (NoSuchMethodError through) {
            throw new GameTestAssertException("a system that lacks a call throws out of the look for it");
        }
        helper.succeed();
    }

    /** Knows itself and that it is on; everything a send asks of it is gone. */
    private static final class HalfASystem implements SystemStore {
        private static <T> T gone() {
            throw new NoSuchMethodError("the stand-in for a storage system that is too old");
        }

        @Override
        public Object identity() {
            return this;
        }

        @Override
        public boolean on() {
            return true;
        }

        @Override
        public long insert(ItemStack item, long count, boolean simulate) {
            return HalfASystem.<Long>gone();
        }

        @Override
        public long extract(ItemStack item, long count, boolean simulate) {
            return HalfASystem.<Long>gone();
        }

        @Override
        public long held(ItemStack item) {
            return HalfASystem.<Long>gone();
        }

        @Override
        public long insert(FluidStack fluid, long amount, boolean simulate) {
            return HalfASystem.<Long>gone();
        }

        @Override
        public long held(FluidStack fluid) {
            return HalfASystem.<Long>gone();
        }

        @Override
        public SystemStores.Listing listed() {
            return gone();
        }
    }

    /** What a rig holds is there when it goes on: one that waited for the chunk beside its own ran out of ticks on CI. */
    @GameTest(template = EMPTY)
    public static void whatARigHoldsIsThereAtOnce(GameTestHelper helper) {
        HeldChunks chunk = new HeldChunks(helper, -73_000, -71_100);
        chunk.hold(HeldChunks.TICKED);
        List<ChunkPos> away = new ArrayList<>();
        ChunkPos.rangeClosed(new ChunkPos(-73_000, -71_100), HeldChunks.TICKED).filter(at -> !LiveChunks.isThere(helper.getLevel(), at.x, at.z)).forEach(away::add);
        chunk.letGo();
        helper.assertValueEqual(away, List.of(), "chunks a rig holds that are not there yet");
        helper.succeed();
    }

    // ------------------------------------------------------------------ the state machines, 2026-12-26

    /**
     * A tree at the edge of what is loaded: its leaves in the last row rot by themselves, and one whose
     * wood reaches that far waits. Each log and leaf there made the server read the chunk next door.
     */
    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void aTreeAtTheEdgeOfWhatIsLoadedLoadsNothing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HeldChunks chunk = new HeldChunks(helper, -71_100, -71_100);
        BlockPos machine = chunk.at(12, 100, 8);
        BlockPos first = chunk.at(14, 100, 6);
        BlockPos second = chunk.at(14, 100, 10);
        int unheard = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        BlockState leaf = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
        chunk.hold(HeldChunks.ALONE);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere(), "the chunk is there"))
                .thenExecute(() -> {
                    helper.assertTrue(!chunk.isNextThere(), "the rig: the chunk next to it is not");
                    for (BlockPos foot : List.of(first, second)) {
                        level.setBlock(foot.below(), Blocks.DIRT.defaultBlockState(), unheard);
                        for (int up = 0; up < 3; up++) {
                            level.setBlock(foot.above(up), Blocks.OAK_LOG.defaultBlockState(), unheard);
                        }
                        for (Direction side : Direction.values()) {
                            if (side != Direction.DOWN) {
                                level.setBlock(foot.above(2).relative(side), leaf, unheard);
                            }
                        }
                    }
                    BlockPos branch = second.above(2).east();
                    level.setBlock(branch, Blocks.OAK_LOG.defaultBlockState(), unheard);
                    level.setBlock(machine, ModBlocks.HARVESTER.get().defaultBlockState(), unheard);
                    if (!(level.getBlockEntity(machine) instanceof HarvesterBlockEntity harvester)) {
                        throw new GameTestAssertException("the rig: no harvester far away");
                    }
                    for (int tick = 0; tick < 200; tick++) {
                        WorldMachineRigs.power(harvester);
                        harvester.serverTick(level, machine, harvester.getBlockState());
                    }
                    helper.assertTrue(level.getBlockState(first).is(Blocks.OAK_SAPLING), "the rig: it fells the tree inside the chunk");
                    helper.assertTrue(!chunk.isNextThere(), "the harvester loaded the chunk next to its own");
                    helper.assertTrue(level.getBlockState(second).is(Blocks.OAK_LOG) && level.getBlockState(branch).is(Blocks.OAK_LOG),
                            "a tree whose wood is at the edge waits whole");
                    level.setBlock(machine, Blocks.AIR.defaultBlockState(), unheard);
                    chunk.letGo();
                })
                .thenSucceed();
    }

    /** Each chunk by its own refusals: while a neighbour's claim went on refusing, one that had let go was never asked again. */
    @GameTest(template = "empty")
    public static void aChunkThatRefusedIsAskedAgainWhileAnotherGoesOnRefusing(GameTestHelper helper) {
        int lasts = ServerConfig.valueOr(ServerConfig.AREA_REFUSED_TICKS, 1200);
        BlockPos other = new BlockPos(64, 0, 0);
        RefusedPlaces refused = new RefusedPlaces();
        for (int x = 0; x < RefusedPlaces.A_CHUNK; x++) {
            refused.add(0, new BlockPos(x, 0, 0));
        }
        refused.add(lasts / 2, other);
        BlockPos beside = new BlockPos(9, 5, 9);
        helper.assertTrue(refused.has(lasts - 1, beside.asLong()), "a chunk that refused this often was asked again at once");
        refused.forgetOld(lasts);
        helper.assertTrue(refused.has(lasts, other.asLong()), "a refusal half as old as it lasts was forgotten");
        helper.assertFalse(refused.has(lasts, beside.asLong()), "a chunk whose refusals are over is still left alone");
        helper.succeed();
    }

    /**
     * Every controller with shell all round it up to the edge of what is loaded: the look for its box went on into
     * the next chunk block by block, and the server read, or made, that chunk on the spot.
     */
    @GameTest(template = EMPTY, timeoutTicks = 1200)
    public static void aBoxAtTheEdgeOfWhatIsLoadedLoadsNothing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HeldChunks chunk = new HeldChunks(helper, -71_200, -71_100);
        BlockPos at = chunk.at(13, 100, 8);
        int unheard = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        chunk.hold(HeldChunks.ALONE);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere(), "the chunk is there"))
                .thenExecute(() -> {
                    helper.assertTrue(!chunk.isNextThere(), "the rig: the chunk next to it is not");
                    List<String> loading = new ArrayList<>();
                    int looked = 0;
                    for (Block block : BuiltInRegistries.BLOCK) {
                        if (!(block instanceof MultiblockControllerBlock)) {
                            continue;
                        }
                        BlockState state = block.defaultBlockState().setValue(MultiblockControllerBlock.FACING, Direction.NORTH);
                        level.setBlock(at, state, unheard);
                        if (!(level.getBlockEntity(at) instanceof MultiblockControllerBlockEntity controller)) {
                            throw new GameTestAssertException("the rig: no controller of " + block);
                        }
                        Block under = block == ModBlocks.GEOTHERMAL_TAP.get() ? ModBlocks.GEOTHERMAL_CASING.get() : controller.shellCasing();
                        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-6, -1, -6), at.offset(2, 6, 6))) {
                            if (!pos.equals(at)) {
                                level.setBlock(pos, (pos.getY() < at.getY() ? under : controller.shellCasing()).defaultBlockState(), unheard);
                            }
                        }
                        looked++;
                        controller.requestRevalidation();
                        controller.serverTick(level, at, state);
                        if (chunk.isNextThere()) {
                            loading.add(BuiltInRegistries.BLOCK.getKey(block).getPath());
                            break;
                        }
                    }
                    helper.assertTrue(looked > 0, "the rig: there are controllers to look at");
                    for (BlockPos pos : BlockPos.betweenClosed(at.offset(-6, -1, -6), at.offset(2, 6, 6))) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), unheard);
                    }
                    chunk.letGo();
                    helper.assertTrue(loading.isEmpty(), "looking for its box, this one loaded the chunk next to its own: " + loading);
                })
                .thenSucceed();
    }

    /**
     * An energy tier the config allows runs the machine, whatever its buffer holds: a step dearer than the whole buffer
     * was never payable, and the machine stood with a full bar and "No power" for good. Every consumer with a price a tick
     * pays in one place, so the one with the smallest buffer stands for them.
     */
    @GameTest(template = PLATFORM, timeoutTicks = 200, batch = "crusher_at_the_highest_tier")
    public static void aStepDearerThanTheBufferIsPayable(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        int before = ServerConfig.CRUSHER_ENERGY_TIER.get();
        ServerConfig.CRUSHER_ENERGY_TIER.set(5);
        ServerConfig.invalidate();
        helper.setBlock(at, ModBlocks.RESONANCE_CRUSHER.get());
        ResonanceCrusherBlockEntity crusher = helper.getBlockEntity(at);
        helper.startSequence()
                .thenExecute(() -> {
                    // Fast and nothing else: a Stack or a Tier Upgrade would bring a bigger buffer with it.
                    ShowroomStations.upgrade(helper, at, UpgradeType.SPEED, crusher.maxUpgrades(UpgradeType.SPEED));
                    crusher.inputHandler().insertItem(0, new ItemStack(Items.RAW_IRON, 16), false);
                    helper.assertTrue(crusher.currentEnergyPerTick() > crusher.energyStorage().capacity(),
                            "the rig: a tick costs " + crusher.currentEnergyPerTick() + " FE and the buffer holds " + crusher.energyStorage().capacity());
                })
                .thenExecuteFor(100, () -> crusher.energyStorage().setEnergy(crusher.energyStorage().capacity()))
                .thenExecute(() -> {
                    ServerConfig.CRUSHER_ENERGY_TIER.set(before);
                    ServerConfig.invalidate();
                    helper.assertTrue(crusher.progressFraction() > 0 || crusher.inputHandler().getStackInSlot(0).getCount() < 16,
                            "a crusher at the fifth energy tier with Speed Upgrades, its buffer filled on every tick, did no work in 100: " + crusher.halt());
                })
                .thenSucceed();
    }

    /** What the hatches hold together is counted past what an int holds: two full tanks of a big hatch were less than nothing. */
    @GameTest(template = PLATFORM)
    public static void hatchesWithMoreThanAnIntHoldsAreNotEmpty(GameTestHelper helper) {
        int much = 1_500_000_000;
        MultiblockRecipeInput full = new MultiblockRecipeInput(List.of(new ItemStack(Items.IRON_INGOT, much), new ItemStack(Items.IRON_INGOT, much)),
                List.of(new FluidStack(Fluids.WATER, much), new FluidStack(Fluids.WATER, much)));
        List<Integer> counted = List.of(full.count(new SizedIngredient(Ingredient.of(Items.IRON_INGOT), 1)),
                full.amount(SizedFluidIngredient.of(Fluids.WATER, 1)));
        helper.assertValueEqual(counted, List.of(Integer.MAX_VALUE, Integer.MAX_VALUE), "ingots and water in two slots and two tanks of 1.500.000.000");
        helper.succeed();
    }

    /** A battery bigger than an int tells other mods its share, as a buffer does: it told every charger that it was full from two billion on. */
    @GameTest(template = PLATFORM, batch = "crystal_past_an_int")
    public static void aBatteryBiggerThanAnIntIsNotFullBeforeItIs(GameTestHelper helper) {
        long before = ServerConfig.DARMSTADTIUM_FLUX_CRYSTAL_CAPACITY.get();
        long huge = 8_000_000_000L;
        ServerConfig.DARMSTADTIUM_FLUX_CRYSTAL_CAPACITY.set(huge);
        ServerConfig.invalidate();
        List<String> wrong = new ArrayList<>();
        try {
            int top = ModItems.fluxCrystals().size() - 1;
            ItemStack crystal = GearRigs.crystal(top, huge / 4 * 3);
            helper.assertValueEqual(FluxCrystalItem.capacity(crystal), huge, "the rig: what the best crystal holds");
            for (ItemStack stack : List.of(crystal, GearRigs.fitted(ModItems.ARC_CUTTER.toStack(), crystal.copy()))) {
                IEnergyStorage battery = stack.getCapability(Capabilities.EnergyStorage.ITEM);
                double share = battery == null ? -1 : battery.getEnergyStored() / (double) battery.getMaxEnergyStored();
                if (Math.abs(share - 0.75) > 0.001) {
                    wrong.add(stack.getHoverName().getString() + " says it is " + share + " full");
                }
            }
        } finally {
            ServerConfig.DARMSTADTIUM_FLUX_CRYSTAL_CAPACITY.set(before);
            ServerConfig.invalidate();
        }
        helper.assertTrue(wrong.isEmpty(), "batteries of eight billion with six in them: " + wrong);
        helper.succeed();
    }
}
