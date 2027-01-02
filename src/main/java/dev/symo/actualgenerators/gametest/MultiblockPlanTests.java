package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.datagen.ModGameTestStructureProvider;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.multiblock.AddOnBlock;
import dev.symo.actualgenerators.machine.multiblock.HatchBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Need;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Structure;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan.Choice;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.menu.MultiblockControllerMenu;
import dev.symo.actualgenerators.processing.ChunkOres;
import dev.symo.actualgenerators.processing.ElectricBlastFurnaceBlockEntity;
import dev.symo.actualgenerators.recipe.Calculator;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.recipe.RawBill;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.StorageRing;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * The calculator against the machines themselves, forward and in reverse: what a page says a box
 * is built of is exactly what Build takes out of a player for it, and a goal gives the smallest
 * box that reaches it. What it says a box does is held to the running machine by the {@code plan}
 * reading of every multiblock's row in {@link EnergyBalanceTests}.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class MultiblockPlanTests {
    private static final String EMPTY = ModGameTestStructureProvider.EMPTY;
    private static final String FIELD = ModGameTestStructureProvider.FIELD;
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    /** The sizes a controller is built at: its smallest and the next. */
    private static final int SIZES = 2;
    /** How many of the controllers are stores, which may have a Storage Ring. */
    private static final int STORES = 3;

    private MultiblockPlanTests() {
    }

    /** The plan of what stands in the world: its size, and its coils where it has any. Bare. */
    static MultiblockPlan standing(GameTestHelper helper, MultiblockControllerBlockEntity controller) {
        Structure box = controller.structure();
        Block block = controller.getBlockState().getBlock();
        helper.assertTrue(box != null, block + " stands, or there is nothing to plan");
        for (MultiblockPlan plan : MultiblockPlan.of(block).sizes()) {
            Structure on = plan.box();
            if (on.sizeX() == box.sizeX() && on.sizeY() == box.sizeY() && on.sizeZ() == box.sizeZ()) {
                if (controller instanceof ElectricBlastFurnaceBlockEntity furnace) {
                    plan.coilFor(furnace.heat());
                }
                return plan;
            }
        }
        throw new GameTestAssertException("no size of the calculator is the standing " + box.sizeX() + "x" + box.sizeY() + "x"
                + box.sizeZ() + " of " + block);
    }

    /**
     * Every multiblock at every size it can be built: its controller is in the lowest course, in
     * the front wall and in the middle of it. A multiblock added later is in this walk. The one
     * exception is the Geothermal Fissure Tap: in the plate's front edge a bigger plate was laid
     * through it, so it would be in its own way at every resize. It stands in the middle of the
     * cap's front side, over the plate, and stays there at every size.
     */
    @GameTest(template = EMPTY)
    public static void everyControllerIsInTheMiddleOfTheFrontOfTheLowestCourse(GameTestHelper helper) {
        Map<String, String> wrong = new TreeMap<>();
        int looked = 0;
        for (MultiblockPlan plan : MultiblockPlan.all()) {
            for (MultiblockPlan size : plan.sizes()) {
                Structure box = size.box();
                BlockPos at = null;
                int front = box.max().getZ();
                for (BlockPos pos : BlockPos.betweenClosed(box.min(), box.max())) {
                    Block laid = size.blockAt(box, pos);
                    if (laid != null) {
                        front = Math.min(front, pos.getZ());
                    }
                    if (laid == size.block()) {
                        at = pos.immutable();
                    }
                }
                String name = BuiltInRegistries.BLOCK.getKey(plan.block()).getPath();
                int course = box.min().getY();
                if (size.block() == ModBlocks.GEOTHERMAL_TAP.get()) {
                    course++;
                    front = box.min().getZ() + box.sizeZ() / 2 - 1;
                }
                // The plan's controller looks north, so the front is the lowest z anything of it stands
                // at (the Array's six sides leave a row of its box empty); an even wall has two middles.
                int left = at == null ? 0 : at.getX() - box.min().getX();
                int right = at == null ? 0 : box.max().getX() - at.getX();
                if (at == null || at.getY() != course || at.getZ() != front || Math.abs(left - right) > 1) {
                    wrong.putIfAbsent(name, name + " at " + size.sizeName().getString() + ": the controller is "
                            + (at == null ? "nowhere in its box" : (at.getY() - course) + " above its course, "
                            + (at.getZ() - front) + " behind the front, with " + left + " and " + right + " blocks beside it"));
                }
                looked++;
            }
        }
        helper.assertTrue(looked >= 10 * 3, "sizes looked at: " + looked);
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " controllers are not in the bottommost middle: " + String.join("; ", wrong.values()));
        helper.succeed();
    }

    /**
     * The smallest size of a machine that comes in stops, on a floor laid for the next one: it
     * stands, as the small one. The finder read the floor, took it for the larger size and gave up
     * when the rest of that was not there.
     */
    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void theSmallestStopStandsOnTheFloorOfTheNext(GameTestHelper helper) {
        List<MultiblockPlan> stops = inStops().stream().filter(plan -> plan.sizes().get(1).box().sizeX() < 24).toList();
        helper.assertTrue(stops.size() >= 7, "seven controllers come in stops, not " + stops.size());
        GameTestSequence sequence = helper.startSequence();
        List<String> wrong = new ArrayList<>();
        for (MultiblockPlan plan : stops) {
            MultiblockPlan small = plan.sizes().get(0);
            MultiblockPlan next = plan.sizes().get(1);
            Structure box = small.box();
            Structure wide = next.box();
            BlockPos controller = CORNER.subtract(wide.min());
            BlockPos far = CORNER.offset(wide.max().subtract(wide.min()));
            sequence.thenExecute(() -> {
                        for (BlockPos pos : BlockPos.betweenClosed(box.min(), box.max())) {
                            Block wanted = small.blockAt(box, pos);
                            if (wanted != null && wanted != small.block()) {
                                helper.setBlock(controller.offset(pos), wanted);
                            }
                        }
                        for (BlockPos pos : BlockPos.betweenClosed(wide.min(), wide.max().atY(wide.min().getY()))) {
                            Block wanted = next.blockAt(wide, pos);
                            if (wanted != null && wanted != next.block() && helper.getBlockState(controller.offset(pos)).isAir()) {
                                helper.setBlock(controller.offset(pos), wanted);
                            }
                        }
                        helper.setBlock(controller, small.block().defaultBlockState()
                                .setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
                    })
                    .thenExecuteAfter(3, () -> {
                        Structure stands = controller(helper, controller).structure();
                        if (stands == null || stands.sizeX() != box.sizeX() || stands.sizeY() != box.sizeY()) {
                            wrong.add(BuiltInRegistries.BLOCK.getKey(small.block()).getPath() + (stands == null ? " does not stand"
                                    : " stands " + stands.sizeX() + " across and " + stands.sizeY() + " tall"));
                        }
                        for (BlockPos pos : BlockPos.betweenClosed(CORNER, far)) {
                            helper.setBlock(pos, Blocks.AIR);
                        }
                    });
        }
        sequence.thenExecute(() -> helper.assertTrue(wrong.isEmpty(), "on the floor of the next size " + String.join(", ", wrong)))
                .thenSucceed();
    }

    /** The controllers whose one slider counts sizes and not blocks. */
    private static List<MultiblockPlan> inStops() {
        return MultiblockPlan.all().stream().filter(plan -> plan.sliders().length == 1
                && plan.sizes().getFirst().size(plan.sliders()[0]) == 1).toList();
    }

    /** The one recipe both blast furnaces run. */
    static Choice steel(GameTestHelper helper) {
        for (Choice choice : MultiblockPlan.of(dev.symo.actualgenerators.registry.ModBlocks.CRUDE_BLAST_FURNACE.get())
                .choices(helper.getLevel().getRecipeManager())) {
            if (choice.face().items().getFirst().is(ModItems.STEEL_INGOT.get())) {
                return choice;
            }
        }
        throw new GameTestAssertException("no steel recipe in the Crude Blast Furnace's calculator");
    }

    /**
     * A player with exactly what the Blocks tab lists, a wall block for each hatch and no
     * controller, presses Build: the box stands and nothing is left over, at the two smallest
     * sizes of every controller of the mod.
     */
    @GameTest(template = FIELD, timeoutTicks = 4000)
    public static void everyBoxIsBuiltOfExactlyWhatItsPageLists(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        GameTestSequence sequence = helper.startSequence();
        int perTick = Math.max(1, ServerConfig.valueOr(ServerConfig.MULTIBLOCK_BUILD_PER_TICK, 16));
        int[] built = {0};
        List<MultiblockPlan> all = MultiblockPlan.all();
        for (MultiblockPlan each : all) {
            for (MultiblockPlan plan : withTheirRings(each.sizes().subList(0, SIZES), StorageRing.STEEL)) {
                Structure box = plan.box();
                BlockPos controller = CORNER.subtract(box.min());
                BlockPos far = CORNER.offset(box.sizeX() - 1, box.sizeY() - 1, box.sizeZ() - 1);
                String name = BuiltInRegistries.BLOCK.getKey(plan.block()).getPath() + " " + box.sizeX() + "x" + box.sizeY() + "x" + box.sizeZ();
                Map<Item, Integer> bill = walls(plan);
                int blocks = bill.values().stream().mapToInt(Integer::intValue).sum();
                sequence.thenExecute(() -> {
                            for (BlockPos pos : BlockPos.betweenClosed(CORNER, far)) {
                                helper.setBlock(pos, Blocks.AIR);
                            }
                            helper.setBlock(controller, plan.block().defaultBlockState()
                                    .setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
                            player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                            player.getInventory().clearContent();
                            bill.forEach((item, count) -> give(helper, player, item, count));
                            MultiblockControllerBlockEntity standing = controller(helper, controller);
                            for (var extent : plan.sliders()) {
                                standing.setPreviewSize(extent, plan.size(extent));
                            }
                            standing.startBuild(player);
                            helper.assertTrue(standing.isBuilding(), name + ": Build started");
                        })
                        .thenIdle(blocks / perTick + 10)
                        .thenExecute(() -> {
                            MultiblockControllerBlockEntity standing = controller(helper, controller);
                            List<String> left = new ArrayList<>();
                            for (ItemStack stack : player.getInventory().items) {
                                if (!stack.isEmpty()) {
                                    left.add(stack.toString());
                                }
                            }
                            helper.assertTrue(standing.isFormed(), name + ": built out of the " + blocks
                                    + " blocks its page lists it does not stand; " + standing.buildLeft() + " left to lay, in the bag " + left);
                            helper.assertTrue(left.isEmpty(), name + ": its page lists more than the box takes: " + left);
                            helper.assertTrue(!(standing instanceof StoreBlockEntity store) || store.ring() == plan.ring(),
                                    name + ": its page is that of one with the ring " + plan.ring() + ", and another band went round it");
                            built[0]++;
                            for (BlockPos pos : BlockPos.betweenClosed(CORNER, far)) {
                                helper.setBlock(pos, Blocks.AIR);
                            }
                        });
            }
        }
        sequence.thenExecute(() -> {
            helper.assertTrue(all.size() >= 7, "every controller of the mod has a plan, found " + all.size());
            helper.assertValueEqual(built[0], all.size() * SIZES + STORES * SIZES, "boxes built, those of the stores once with a ring as well");
        }).thenSucceed();
    }

    /** Each size, and a store's once more with a band of each of these. */
    static List<MultiblockPlan> withTheirRings(List<MultiblockPlan> sizes, StorageRing... grades) {
        List<MultiblockPlan> all = new ArrayList<>();
        for (MultiblockPlan size : sizes) {
            all.add(size);
            for (StorageRing grade : size.hasRings() ? grades : new StorageRing[0]) {
                MultiblockPlan ringed = size.copy();
                ringed.changeRing(StorageRing.numberOf(grade));
                all.add(ringed);
            }
        }
        return all;
    }

    /**
     * The list on the Build tab, for every controller of the mod: on bare ground it is the walls of
     * the size set; a wall laid by hand comes off it; one block short is one red line and the rest
     * green; a player with exactly what it asks for builds the box and has nothing left; and for
     * the next size up it counts what the resize hands back, so exactly what it asks for on top
     * finishes the bigger one, and a standing box asks for nothing.
     */
    @GameTest(template = FIELD, timeoutTicks = 4000)
    public static void theShoppingListIsWhatBuildTakes(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        GameTestSequence sequence = helper.startSequence();
        int perTick = Math.max(1, ServerConfig.valueOr(ServerConfig.MULTIBLOCK_BUILD_PER_TICK, 16));
        int[] stood = {0};
        int[] handedBack = {0};
        List<MultiblockPlan> all = MultiblockPlan.all();
        for (MultiblockPlan each : all) {
            MultiblockPlan small = each.sizes().get(0);
            MultiblockPlan next = each.sizes().get(1);
            Structure room = next.box();
            // Where the bigger one has its controller: both stand on the same one.
            BlockPos controller = CORNER.subtract(room.min());
            BlockPos far = CORNER.offset(room.sizeX() - 1, room.sizeY() - 1, room.sizeZ() - 1);
            String name = BuiltInRegistries.BLOCK.getKey(small.block()).getPath();
            int blocks = small.blocks().values().stream().mapToInt(Integer::intValue).sum();
            int more = next.blocks().values().stream().mapToInt(Integer::intValue).sum();
            sequence.thenExecute(() -> {
                        for (BlockPos pos : BlockPos.betweenClosed(CORNER, far)) {
                            helper.setBlock(pos, Blocks.AIR);
                        }
                        helper.setBlock(controller, small.block().defaultBlockState()
                                .setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
                        player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                        player.getInventory().clearContent();
                        MultiblockControllerBlockEntity standing = controller(helper, controller);
                        for (var extent : small.sliders()) {
                            standing.setPreviewSize(extent, small.size(extent));
                        }
                        Map<Item, Integer> walls = walls(small);
                        helper.assertValueEqual(listed(small, standing), new java.util.HashMap<>(walls), name + ": the list on bare ground");
                        Structure box = small.box();
                        for (BlockPos pos : BlockPos.betweenClosed(box.min(), box.max())) {
                            Block wanted = small.blockAt(box, pos);
                            if (wanted != null && wanted != small.block()) {
                                helper.setBlock(controller.offset(pos), wanted);
                                walls.merge(wanted.asItem(), -1, Integer::sum);
                                break;
                            }
                        }
                        helper.assertValueEqual(listed(small, standing), new java.util.HashMap<>(walls), name + ": the list with one wall laid by hand");
                        List<Need> needs = needs(small, standing);
                        Need first = needs.getFirst();
                        needs.forEach(need -> give(helper, player, need.block().asItem(), need.lay() - (need == first ? 1 : 0)));
                        colours(helper, name + ", one block short", needs, player, first);
                        give(helper, player, first.block().asItem(), 1);
                        colours(helper, name + ", with all of it", needs, player, null);
                        standing.startBuild(player);
                    })
                    .thenIdle(blocks / perTick + 10)
                    .thenExecute(() -> {
                        MultiblockControllerBlockEntity standing = controller(helper, controller);
                        helper.assertTrue(standing.isFormed(), name + ": built out of what the list asked for it does not stand, "
                                + standing.buildLeft() + " left to lay");
                        helper.assertTrue(player.getInventory().isEmpty(), name + ": the list asked for more than Build took");
                        helper.assertTrue(needs(small, standing).isEmpty(), name + ": a standing box still asks for " + needs(small, standing));
                        for (var extent : next.sliders()) {
                            standing.setPreviewSize(extent, next.size(extent));
                        }
                        List<Need> needs = needs(next, standing);
                        if (needs.stream().anyMatch(need -> need.back() > 0)) {
                            handedBack[0]++;
                        }
                        needs.forEach(need -> give(helper, player, need.block().asItem(), need.bring()));
                        colours(helper, name + ", for the next size", needs, player, null);
                        standing.startRebuild(player);
                    })
                    .thenIdle((blocks + more) / perTick + 10)
                    .thenExecute(() -> {
                        MultiblockControllerBlockEntity standing = controller(helper, controller);
                        helper.assertTrue(standing.isFormed() && standing.structure().sizeX() == room.sizeX()
                                        && standing.structure().sizeY() == room.sizeY() && standing.structure().sizeZ() == room.sizeZ(),
                                name + ": the next size does not stand out of what the list asked for, " + standing.buildLeft() + " left to lay");
                        helper.assertTrue(player.getInventory().isEmpty(), name + ": the list asked for more than the resize took");
                        stood[0]++;
                        for (BlockPos pos : BlockPos.betweenClosed(CORNER, far)) {
                            helper.setBlock(pos, Blocks.AIR);
                        }
                    });
        }
        sequence.thenExecute(() -> {
            helper.assertTrue(all.size() >= 7, "every controller of the mod has a list, found " + all.size());
            helper.assertValueEqual(stood[0], all.size(), "controllers built and resized out of their lists");
            // A tap's plate only grows; a box gives its old walls back.
            helper.assertTrue(handedBack[0] >= 4, "controllers whose list counts what a resize hands back, only " + handedBack[0]);
        }).thenSucceed();
    }

    /**
     * A click while sneaking with a hatch or an add-on the machine has no use for, on a wall of the standing box, for
     * every controller of the mod and every kind of hatch and every add-on it does not take: the wall stays, the
     * hatch stays in the hand and the player is told why. The swap went through, and one wrong
     * hatch took the whole structure down (the judge, 2026-12-23). Mutation: no {@code acceptsHatch}
     * in {@code whoTakesNoHatchAt}.
     */
    @GameTest(template = FIELD, timeoutTicks = 1000)
    public static void aHatchTheMachineHasNoUseForIsRefused(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        GameTestSequence sequence = helper.startSequence();
        List<Block> hatches = new ArrayList<>(ModBlocks.allHatches().stream().map(hatch -> hatch.get())
                .filter(hatch -> hatch.tier() == MachineTier.NONE).toList());
        hatches.add(ModBlocks.REDSTONE_HATCH.get());
        List<Block> addOns = BuiltInRegistries.BLOCK.stream().filter(AddOnBlock.class::isInstance).toList();
        helper.assertTrue(!addOns.isEmpty(), "the rig: no add-on is looked at");
        hatches.addAll(addOns);
        List<String> wrong = new ArrayList<>();
        int[] refused = {0};
        for (MultiblockPlan each : MultiblockPlan.all()) {
            MultiblockPlan plan = each.sizes().get(0);
            Structure box = plan.box();
            BlockPos at = CORNER.subtract(box.min());
            BlockPos far = CORNER.offset(box.sizeX() - 1, box.sizeY() - 1, box.sizeZ() - 1);
            String name = BuiltInRegistries.BLOCK.getKey(plan.block()).getPath();
            sequence.thenExecute(() -> {
                        for (BlockPos pos : BlockPos.betweenClosed(box.min(), box.max())) {
                            Block wanted = plan.blockAt(box, pos);
                            if (wanted != plan.block()) {
                                helper.setBlock(at.offset(pos), wanted == null ? Blocks.AIR : wanted);
                            }
                        }
                        helper.setBlock(at, plan.block().defaultBlockState().setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
                    })
                    .thenExecuteAfter(4, () -> {
                        MultiblockControllerBlockEntity standing = controller(helper, at);
                        helper.assertTrue(standing.isFormed(), "the rig: the " + name + " stands");
                        Structure stands = standing.structure();
                        BlockPos spot = null;
                        for (BlockPos pos : BlockPos.betweenClosed(CORNER, far)) {
                            Block there = helper.getBlockState(pos).getBlock();
                            if (!pos.equals(at) && !(there instanceof HatchBlock)
                                    && standing.requirementAt(stands.min(), stands.max(), helper.absolutePos(pos))
                                    == MultiblockControllerBlockEntity.Requirement.SHELL) {
                                spot = pos.immutable();
                            }
                        }
                        helper.assertTrue(spot != null, "the rig: a wall of the " + name + " a hatch may sit in");
                        Block wall = helper.getBlockState(spot).getBlock();
                        for (Block hatch : hatches) {
                            if (hatch instanceof HatchBlock door ? standing.acceptsHatch(door.kind(), door.direction())
                                    : standing.acceptsAddOn((AddOnBlock) hatch)) {
                                continue;
                            }
                            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(hatch));
                            int told = LogicPadTests.heard(player).size();
                            LogicPadTests.rightClick(helper, player, spot, true);
                            List<String> heard = LogicPadTests.heard(player);
                            if (!helper.getBlockState(spot).is(wall) || player.getMainHandItem().getCount() != 1) {
                                wrong.add(name + " let " + BuiltInRegistries.BLOCK.getKey(hatch).getPath() + " into its wall");
                                helper.setBlock(spot, wall);
                            } else if (!heard.subList(told, heard.size()).equals(List.of("message.actualgenerators.hatch.not_this_kind"))) {
                                wrong.add(name + " refused " + BuiltInRegistries.BLOCK.getKey(hatch).getPath() + " and said "
                                        + heard.subList(told, heard.size()));
                            }
                            refused[0]++;
                        }
                        // A floor or a crown takes no ring, and a machine that is no store takes none anywhere.
                        Block ring = ModBlocks.STORAGE_RINGS.get(StorageRing.STEEL).get();
                        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ring));
                        int told = LogicPadTests.heard(player).size();
                        LogicPadTests.rightClick(helper, player, spot, true);
                        List<String> heard = LogicPadTests.heard(player);
                        if (!helper.getBlockState(spot).is(wall) || player.getMainHandItem().getCount() != 1 || !heard.subList(told, heard.size()).equals(
                                List.of(plan.hasRings() ? "message.actualgenerators.ring.not_here" : "message.actualgenerators.ring.no_store"))) {
                            wrong.add(name + " met a Storage Ring at " + spot + ", where " + helper.getBlockState(spot) + " is now, and said " + heard.subList(told, heard.size()));
                            helper.setBlock(spot, wall);
                        }
                    })
                    .thenExecuteAfter(4, () -> {
                        if (!controller(helper, at).isFormed()) {
                            wrong.add(name + " no longer stands");
                        }
                        for (BlockPos pos : BlockPos.betweenClosed(CORNER, far)) {
                            helper.setBlock(pos, Blocks.AIR);
                        }
                    });
        }
        sequence.thenExecute(() -> {
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + wrong);
            helper.assertTrue(refused[0] >= 20, "hatches refused over the whole mod, only " + refused[0]);
        }).thenSucceed();
    }

    /**
     * Wall blocks somebody named on an anvil: the list counts them, so Build lays them. It looked
     * for the block as it is crafted and said it had nothing to lay with.
     */
    @GameTest(template = FIELD, timeoutTicks = 200)
    public static void buildLaysTheBlocksAPlayerHasNamed(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        MultiblockPlan plan = MultiblockPlan.of(ModBlocks.CRUDE_BLAST_FURNACE.get());
        Structure box = plan.box();
        BlockPos at = CORNER.subtract(box.min());
        for (BlockPos pos : BlockPos.betweenClosed(CORNER, CORNER.offset(box.sizeX() - 1, box.sizeY() - 1, box.sizeZ() - 1))) {
            helper.setBlock(pos, Blocks.AIR);
        }
        helper.setBlock(at, plan.block().defaultBlockState().setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
        player.setPos(helper.absoluteVec(Vec3.atCenterOf(at)));
        MultiblockControllerBlockEntity standing = controller(helper, at);
        for (var extent : plan.sliders()) {
            standing.setPreviewSize(extent, plan.size(extent));
        }
        List<Need> needs = needs(plan, standing);
        for (Need need : needs) {
            ItemStack named = new ItemStack(need.block(), need.lay());
            named.set(DataComponents.CUSTOM_NAME, Component.literal("My wall"));
            helper.assertTrue(player.getInventory().add(named), "the rig: room for " + need);
        }
        colours(helper, "with every block named", needs, player, null);
        standing.startBuild(player);
        helper.startSequence()
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertTrue(controller(helper, at).isFormed(), "blocks with a name of their own build the box, "
                            + "the player was told " + LogicPadTests.heard(player));
                    helper.assertTrue(player.getInventory().isEmpty(), "and every one of them was used");
                })
                .thenSucceed();
    }

    /**
     * A rig brings up its chunk's ores in turn, so an ore never comes up faster than in the chunk
     * that has the most of it: what the calculator says a minute for every ore is what a rig over
     * the best of thousands of chunks brings up, and not that ore on every turn.
     */
    @GameTest(template = EMPTY)
    public static void aRigIsReckonedAtWhatItsBestChunkBringsUp(GameTestHelper helper) {
        List<RecipeHolder<ChemicalRecipe>> recipes = helper.getLevel().getRecipeManager().getAllRecipesFor(ChemicalRecipe.Kind.DRILLING.type());
        MultiblockPlan plan = MultiblockPlan.of(ModBlocks.DRILLING_RIG.get());
        List<Choice> choices = plan.choices(helper.getLevel().getRecipeManager());
        Set<ResourceLocation> dimensions = new HashSet<>();
        recipes.forEach(holder -> dimensions.addAll(holder.value().vein().dimensions()));
        Map<Item, Double> best = new HashMap<>();
        for (ResourceLocation dimension : dimensions) {
            for (int x = 0; x < 3_000; x++) {
                List<ChunkOres.Ore> ores = ChunkOres.among(recipes, dimension, 5, new ChunkPos(x, 0));
                int[] order = ChunkOres.order(ores);
                for (int index = 0; index < ores.size(); index++) {
                    int turn = index;
                    double share = Arrays.stream(order).filter(next -> next == turn).count() / (double) order.length;
                    best.merge(ores.get(index).recipe().value().results().getFirst().getItem(), share, Math::max);
                }
            }
        }
        helper.assertTrue(choices.size() >= 10, "ores a rig is reckoned on, only " + choices.size());
        List<String> wrong = new ArrayList<>();
        for (Choice choice : choices) {
            ItemStack ore = choice.face().items().getFirst();
            var figures = plan.figures(choice);
            double brings = best.getOrDefault(ore.getItem(), 0.0) * ore.getCount() * figures.lot() * 1_200 / figures.ticks();
            if (Math.abs(plan.rate(choice) - brings) > brings / 1_000) {
                wrong.add(ore + ": " + plan.rate(choice) + " a minute where its best chunk brings " + brings);
            }
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " of " + choices.size() + " ores are reckoned wrong: " + String.join("; ", wrong));
        helper.succeed();
    }

    private static List<Need> needs(MultiblockPlan plan, MultiblockControllerBlockEntity standing) {
        return standing.needs(null, plan.size(Extent.WIDTH), plan.size(Extent.HEIGHT), plan.size(Extent.DEPTH));
    }

    private static Map<Item, Integer> listed(MultiblockPlan plan, MultiblockControllerBlockEntity standing) {
        Map<Item, Integer> listed = new java.util.HashMap<>();
        needs(plan, standing).forEach(need -> listed.merge(need.block().asItem(), need.lay(), Integer::sum));
        return listed;
    }

    /** Every line of the list green but the one that is short, and each says its block and how many it takes. */
    private static void colours(GameTestHelper helper, String what, List<Need> needs, ServerPlayer player, @Nullable Need missing) {
        List<Component> lines = MultiblockControllerMenu.needLines(needs, player);
        helper.assertValueEqual(lines.size(), needs.size(), what + ": lines");
        for (int index = 0; index < lines.size(); index++) {
            Need need = needs.get(index);
            ChatFormatting colour = need == missing ? ChatFormatting.RED : ChatFormatting.GREEN;
            helper.assertValueEqual(lines.get(index).getStyle().getColor(), TextColor.fromLegacyFormat(colour), what + ": the colour of " + lines.get(index));
            Object[] says = ((TranslatableContents) lines.get(index).getContents()).getArgs();
            helper.assertValueEqual(says[1] + " of " + says[2], Numbers.grouped(need.lay() - (need == missing ? 1 : 0)) + " of "
                    + Numbers.grouped(need.lay()), what + ": what the line of " + need.block() + " says");
        }
    }

    /** The bill of a plan with a wall block for every hatch and the controller left out, which stands already. */
    private static Map<Item, Integer> walls(MultiblockPlan plan) {
        Map<Item, Integer> walls = new LinkedHashMap<>();
        int hatches = 0;
        for (Map.Entry<Item, Integer> entry : plan.blocks().entrySet()) {
            if (entry.getKey() instanceof BlockItem block && block.getBlock() instanceof HatchBlock) {
                hatches += entry.getValue();
            } else if (entry.getKey() != plan.block().asItem()) {
                walls.put(entry.getKey(), entry.getValue());
            } else if (entry.getValue() != 1) {
                throw new GameTestAssertException(plan.block() + " lists " + entry.getValue() + " controllers");
            }
        }
        if (hatches > 0) {
            walls.merge(((MultiblockControllerBlockEntity) ((net.minecraft.world.level.block.EntityBlock) plan.block())
                    .newBlockEntity(BlockPos.ZERO, plan.block().defaultBlockState())).shellCasing().asItem(), hatches, Integer::sum);
        }
        return walls;
    }

    private static void give(GameTestHelper helper, ServerPlayer player, Item item, int count) {
        for (int left = count; left > 0; left -= 64) {
            helper.assertTrue(player.getInventory().add(new ItemStack(item, Math.min(64, left))), "room for " + count + " of " + item);
        }
    }

    private static MultiblockControllerBlockEntity controller(GameTestHelper helper, BlockPos pos) {
        if (helper.getBlockEntity(pos) instanceof MultiblockControllerBlockEntity controller) {
            return controller;
        }
        throw new GameTestAssertException("no controller at " + pos);
    }

    /**
     * The calculator read backwards: for every thing every multiblock does and goals from the
     * least to past the most, the box it gives reaches the goal, no smaller box does with every
     * upgrade on the hottest coils, neither do cooler coils at its size, and no upgrade of it can
     * go without costing the goal or FE. Past the largest it says how many of them it takes.
     */
    @GameTest(template = EMPTY)
    public static void aGoalGivesTheSmallestBoxThatReachesIt(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int asked = 0;
        for (Calculator calculator : Calculator.all(helper.getLevel().getRecipeManager(), helper.getLevel().registryAccess())) {
            List<MultiblockPlan> sizes = calculator.plan().sizes();
            for (int index = 0; index < calculator.choices().size(); index++) {
                Choice choice = calculator.choices().get(index);
                while (calculator.choiceIndex() != index) {
                    calculator.press(Calculator.Act.CHOICE, 0, 1);
                }
                MultiblockPlan least = sizes.getFirst().copy();
                least.coilFor(choice.heat());
                double low = least.rate(choice);
                double high = calculator.plan().largest().rate(choice);
                for (double goal : new double[] {low / 2, low, low * 1.01, (low + high) / 3, high, high * 1.01, high * 7.5}) {
                    asked++;
                    calculator.reach(goal);
                    MultiblockPlan found = calculator.plan();
                    String what = BuiltInRegistries.BLOCK.getKey(calculator.block()).getPath() + ", choice " + index + ", a goal of " + goal;
                    int boxes = calculator.boxesWanted();
                    if (goal > high) {
                        // One box may still do it: where all upgrades together would draw more FE a tick than can be counted, the lot is cut,
                        // and fewer of them make more.
                        double each = found.rate(choice);
                        if (boxes * each < goal * 0.999999 || (boxes - 1) * each >= goal) {
                            wrong.add(what + ": " + boxes + " boxes of " + each);
                        }
                        continue;
                    }
                    if (boxes != 1 || !found.runs(choice) || found.rate(choice) < goal) {
                        wrong.add(what + ": the box makes " + found.rate(choice) + ", boxes wanted " + boxes);
                    }
                    for (MultiblockPlan size : sizes) {
                        if (volume(size) < volume(found) && mostOf(size, choice, MultiblockPlan.coils().getLast().heat()) >= goal) {
                            wrong.add(what + ": " + size.sizeName().getString() + " reaches it, and it gives " + found.sizeName().getString());
                            break;
                        }
                    }
                    if (found.hasCoils()) {
                        for (var cooler : MultiblockPlan.coils()) {
                            if (cooler.heat() < found.coil().heat() && mostOf(found.bare(), choice, cooler.heat()) >= goal) {
                                wrong.add(what + ": " + cooler.heat() + " heat reaches it, and it gives " + found.coil().heat());
                            }
                        }
                    }
                    for (UpgradeType type : found.upgradesTaken()) {
                        MultiblockPlan fewer = found.copy();
                        if (!fewer.canFit(type, -1)) {
                            continue;
                        }
                        fewer.fit(type, found.upgrades(type) - 1);
                        if (fewer.rate(choice) >= goal && fewer.figures(choice).fe() <= found.figures(choice).fe()) {
                            wrong.add(what + ": one " + type + " upgrade less reaches it for no more FE");
                        }
                    }
                }
            }
        }
        helper.assertTrue(asked > 100, "goals asked for, only " + asked);
        if (!wrong.isEmpty()) {
            helper.fail(wrong.size() + " of " + asked + " goals wrong: " + String.join("; ", wrong.subList(0, Math.min(8, wrong.size()))));
        }
        helper.succeed();
    }

    private static int volume(MultiblockPlan plan) {
        Structure box = plan.box();
        return box.sizeX() * box.sizeY() * box.sizeZ();
    }

    /** What a size makes with everything in it on coils of a heat; nought where they are too cold for the recipe. */
    private static double mostOf(MultiblockPlan plan, Choice choice, int heat) {
        MultiblockPlan most = plan.copy();
        for (UpgradeType type : most.upgradesTaken()) {
            most.fit(type, most.maxUpgrades(type));
        }
        most.coilFor(heat);
        return most.runs(choice) ? most.rate(choice) : 0;
    }

    /**
     * "Made of" is the world's crafting recipes and whole crafts of them. The figures are the
     * recipes worked by hand for the smallest Crude Blast Furnace and the smallest Refinery, so a
     * changed recipe shows up here as a changed bill.
     */
    @GameTest(template = EMPTY)
    public static void whatABoxIsMadeOfIsTheRecipesWorkedByHand(GameTestHelper helper) {
        RawBill raw = new RawBill(helper.getLevel().getRecipeManager(), helper.getLevel().registryAccess());
        List<String> wrong = new ArrayList<>();
        BY_HAND.forEach((controller, expected) -> {
            MultiblockPlan plan = MultiblockPlan.of(BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, controller)));
            Map<String, Integer> found = new TreeMap<>();
            for (RawBill.Material material : raw.of(plan.blocks())) {
                found.merge(BuiltInRegistries.ITEM.getKey(material.anyOf().getFirst().getItem()).getPath(), material.count(), Integer::sum);
            }
            ActualGenerators.LOGGER.info("[raw bill] {} {}: {} out of {}", controller, plan.sizeName().getString(), found, plan.blocks());
            if (!found.equals(new TreeMap<>(expected))) {
                wrong.add(controller + " " + plan.sizeName().getString() + " is made of " + found + ", by hand " + new TreeMap<>(expected));
            }
        });
        if (!wrong.isEmpty()) {
            helper.fail(String.join("; ", wrong));
        }
        helper.succeed();
    }

    private static final Map<String, Map<String, Integer>> BY_HAND = Map.of(
            // 23 walls and 6 in the controller are 29 Refractory Bricks, four crafts of eight; two hatches.
            "crude_blast_furnace", Map.of("bricks", 4 * 8 + 2 * 4, "calcite_dust", 4, "iron_ingot", 2 + 2 * 3,
                    "blast_furnace", 1, "chest", 2, "hopper", 2),
            // Sixteen trays and two in the controller are nine crafts of two; 36 casings, one in the controller and
            // nine in the trays are 46, twelve crafts of four, whose twelve Refractory Bricks are two of eight.
            "refinery", Map.ofEntries(Map.entry("steel_ingot", 12 * 4), Map.entry("bricks", 2 * 8 + 5 * 4), Map.entry("calcite_dust", 2),
                    Map.entry("constantan_ingot", 9 * 4), Map.entry("silicon", 9 * 2), Map.entry("iron_bars", 9 * 2),
                    Map.entry("copper_ingot", 2), Map.entry("iron_ingot", 5 * 3), Map.entry("hopper", 5), Map.entry("chest", 2),
                    Map.entry("bucket", 2), Map.entry("redstone_block", 1)));
}
