package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.LogicPadBlock;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.menu.MultiblockControllerMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.CrateBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * A player with our blocks and tools and hardly a free slot clicks on whatever stands there, crouched or not, with whatever is
 * at hand, breaks it, takes it down with the Wrench, copies it with the Config Card and moves things about in its windows, while
 * a machine or an explosion takes a block now and then. Nothing here has FE, so no recipe is worked: what lies in the bag, on the
 * floor, in the world and inside its blocks is the same all the time.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class RandomGestureTests {
    private static final String FIELD = "field";
    private static final BlockPos CORNER = new BlockPos(9, 2, 9);
    private static final int WIDE = 5;
    private static final int TALL = 5;
    private static final int TICKS = 150;
    private static final int STEPS = 6;
    private static final int PLAYERS = 4;

    private RandomGestureTests() {
    }

    @GameTest(template = FIELD, batch = "random_gestures", timeoutTicks = 100_000_000)
    public static void whatAPlayerDoesWithOurBlocksLosesNothing(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int[] tick = {0};
        long[] did = new long[5];
        Rig[] rig = {null};
        int rounds = PLAYERS * RandomClickTests.ROUNDS;
        helper.startSequence().thenExecuteFor(TICKS * rounds, () -> {
            int now = tick[0] % TICKS;
            int round = tick[0]++ / TICKS;
            if (now == 0) {
                rig[0] = new Rig(helper, round, did);
            } else if (rig[0].wrong == null) {
                rig[0].tick(now);
                if (rig[0].wrong != null) {
                    wrong.add(rig[0].wrong);
                }
            }
            if (now == TICKS - 1) {
                rig[0].over();
            }
        }).thenExecute(() -> {
            ActualGenerators.LOGGER.info("[random] gestures: {} players, {} blocks laid, {} taken down or broken, {} clicks that did "
                    + "something, {} windows opened, {} clicks in them, {} went wrong", rounds, did[0], did[1], did[2], did[3], did[4], wrong.size());
            wrong.forEach(line -> ActualGenerators.LOGGER.info("[random] {}", line));
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " players went wrong, each in the log as [random]; the first: "
                    + (wrong.isEmpty() ? "" : wrong.getFirst().substring(0, Math.min(500, wrong.getFirst().length()))));
            helper.assertTrue(ConfigAtItsEdge.inUse() || did[0] > 30L * rounds && did[1] > 20L * rounds && did[3] > 10L * rounds,
                    "the players did something: " + did[0] + " laid, " + did[1] + " broken, " + did[3] + " windows in " + rounds + " rounds");
        }).thenSucceed();
    }

    private static final class Rig {
        private final ServerLevel level;
        private final AABB plot;
        private final ServerPlayer player;
        private final long seed;
        private final RandomSource random;
        private final BlockPos corner;
        private final BlockPos far;
        private final long[] did;
        private final Deque<String> last = new ArrayDeque<>();
        private final ItemStack pickaxe = new ItemStack(Items.NETHERITE_PICKAXE);
        private final Tally expected;
        /** The block used last, and the one whose window was just closed: what was put into it is what may be lost when it goes. */
        private BlockPos touched;
        private BlockPos filled;
        private String wrong;

        Rig(GameTestHelper helper, int round, long[] did) {
            this.level = helper.getLevel();
            this.plot = Plot.of(helper);
            this.did = did;
            this.seed = 7_919L * round + 13;
            this.random = RandomSource.create(seed);
            random.nextInt();
            BlockPos one = helper.absolutePos(CORNER);
            BlockPos other = helper.absolutePos(CORNER.offset(WIDE - 1, TALL - 1, WIDE - 1));
            this.corner = BlockPos.min(one, other);
            this.far = BlockPos.max(one, other);
            for (BlockPos at : BlockPos.betweenClosed(corner.offset(-1, -1, -1), far.offset(1, 3, 1))) {
                level.setBlock(at.immutable(), (isInside(at) || at.getY() > far.getY() ? Blocks.AIR : Blocks.BARRIER).defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            floor().forEach(ItemEntity::discard);
            pickaxe.set(DataComponents.UNBREAKABLE, new Unbreakable(false));
            this.player = LogicPadTests.testPlayer(helper, "ag-random-hand");
            player.setPos(Vec3.atBottomCenterOf(new BlockPos(corner.getX() + WIDE / 2, far.getY() + 2, corner.getZ() + WIDE / 2)));
            player.getInventory().clearContent();
            fill();
            this.expected = count();
        }

        /** Tools, what goes into our blocks, and as many of the blocks as the bag has room for; one in three keeps free slots. */
        private void fill() {
            List<ItemStack> all = new ArrayList<>(List.of(ModItems.WRENCH.toStack(), ModItems.LINKING_TOOL.toStack(), ModItems.CONFIG_CARD.toStack(),
                    ModItems.LOGIC_PAD.toStack(24), ModItems.FILTER.toStack(5), ModItems.CRATE.toStack(3), ModItems.FLUX_RACK.toStack(2)));
            List<ItemStack> some = new ArrayList<>(List.of(ModItems.IRON_TIER_UPGRADE.toStack(3), ModItems.GOLD_TIER_UPGRADE.toStack(2),
                    ModItems.NETHERITE_TIER_UPGRADE.toStack(2), ModItems.ULTIMATE_TIER_UPGRADE.toStack(), ModItems.SPEED_UPGRADE.toStack(20),
                    ModItems.ENERGY_UPGRADE.toStack(20), ModItems.STACK_UPGRADE.toStack(8), ModItems.OVERCLOCK_UPGRADE.toStack(8),
                    ModItems.LINK_RANGE_UPGRADE.toStack(6), ModItems.UNBOUND_LINK_CARD.toStack(), ModItems.LEAD_FLUX_CRYSTAL.toStack(20),
                    ModItems.DARMSTADTIUM_FLUX_CRYSTAL.toStack(3), ModItems.FLUX_COUPLER.toStack(), ModItems.THERMAL_PROBE.toStack(),
                    ModItems.TUNING_DRILL.toStack(), ModItems.ARC_CUTTER.toStack(), ModItems.ARC_CASTER.toStack(), ModItems.ARC_CHESTPLATE.toStack(),
                    new ItemStack(Items.LAVA_BUCKET), new ItemStack(Items.WATER_BUCKET), new ItemStack(Items.BUCKET, 5),
                    new ItemStack(Items.IRON_INGOT, 40), new ItemStack(Items.IRON_BLOCK, 9), new ItemStack(Items.IRON_NUGGET, 30),
                    new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.CHEST, 3), new ItemStack(Items.BARREL, 3)));
            for (var block : ModBlocks.BLOCKS.getEntries()) {
                Item item = block.get().asItem();
                // An ore broken is not the ore laid.
                if (item != Items.AIR && !block.get().defaultBlockState().is(Tags.Blocks.ORES) && all.stream().noneMatch(stack -> stack.is(item))) {
                    some.add(new ItemStack(item, Math.min(item.getDefaultMaxStackSize(), 1 + random.nextInt(4))));
                }
            }
            int most = Inventory.INVENTORY_SIZE - (random.nextInt(3) == 0 ? 8 : 0);
            while (all.size() < most) {
                all.add(some.remove(random.nextInt(some.size())));
            }
            for (int slot = 0; slot < all.size(); slot++) {
                player.getInventory().setItem(slot, all.get(slot));
            }
        }

        private void tick(int now) {
            for (int step = 0; step < STEPS && wrong == null; step++) {
                try {
                    last.addLast(act());
                } catch (RuntimeException thrown) {
                    ActualGenerators.LOGGER.error("[random] gestures threw", thrown);
                    wrong = "gestures, seed " + seed + ", tick " + now + ": " + thrown + "; the last: " + String.join(" | ", last);
                }
                if (last.size() > 8) {
                    last.removeFirst();
                }
                check("tick " + now);
            }
            if (player.containerMenu != player.inventoryMenu && !player.containerMenu.stillValid(player)) {
                last.addLast("the window closes by itself");
                player.doCloseContainer();
            }
            check("tick " + now + ", at its end");
        }

        void over() {
            player.doCloseContainer();
            for (BlockPos at : BlockPos.betweenClosed(corner.offset(-1, -1, -1), far.offset(1, 3, 1))) {
                level.setBlock(at.immutable(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            floor().forEach(ItemEntity::discard);
        }

        // -------------------------------------------------------------- what is done

        private String act() {
            int chance = random.nextInt(100);
            boolean window = player.containerMenu != player.inventoryMenu;
            if (chance < 4) {
                BlockPos at = something();
                return at == null ? "nothing to break" : "somebody breaks " + named(at) + broken(() -> level.destroyBlock(at, true));
            }
            if (chance < 5) {
                return explode();
            }
            if (chance < 8) {
                BlockPos at = something();
                return at == null || level.getBlockEntity(at) == null ? "nothing to load anew" : "loads " + named(at) + " anew" + reload(at);
            }
            if (window && player.containerMenu.stillValid(player)) {
                if (chance < 16) {
                    player.doCloseContainer();
                    filled = touched;
                    return "closes the window";
                }
                return click(player.containerMenu);
            }
            BlockPos full = filled;
            filled = null;
            if (full != null && random.nextInt(3) == 0) {
                return use(full, ModItems.WRENCH.get());
            }
            if (chance < 18) {
                return pickUp();
            }
            if (chance < 32 || full != null && random.nextInt(3) == 0) {
                BlockPos at = full != null ? full : something();
                if (at == null || level.getBlockState(at).isAir()) {
                    return "nothing to dig";
                }
                String what = named(at);
                ItemStack held = player.getMainHandItem();
                player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
                String gone = broken(() -> player.gameMode.destroyBlock(at));
                player.setItemInHand(InteractionHand.MAIN_HAND, held);
                return "digs " + what + gone;
            }
            return use(null, null);
        }

        /** Right-clicks with something out of the bag, as the game's client asks for it: first the block, and what the block passes on the item. */
        private String use(@Nullable BlockPos wanted, @Nullable Item with) {
            Inventory bag = player.getInventory();
            int slot = random.nextInt(Inventory.INVENTORY_SIZE);
            if (with != null || random.nextInt(5) == 0) {
                // The tools more often than one slot in 36 would have it, wherever they went.
                Item tool = with != null ? with : random.nextBoolean() ? ModItems.WRENCH.get() : random.nextBoolean() ? ModItems.CONFIG_CARD.get() : ModItems.LINKING_TOOL.get();
                slot = Math.max(0, bag.findSlotMatchingItem(bag.items.stream().filter(stack -> stack.is(tool)).findFirst().orElse(ItemStack.EMPTY)));
            }
            ItemStack chosen = bag.getItem(slot);
            bag.setItem(slot, bag.getItem(bag.selected));
            bag.setItem(bag.selected, chosen);
            InteractionHand hand = random.nextInt(12) == 0 ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            if (hand == InteractionHand.OFF_HAND) {
                player.setItemInHand(InteractionHand.MAIN_HAND, player.getOffhandItem());
                player.setItemInHand(InteractionHand.OFF_HAND, chosen);
            }
            BlockPos at = wanted != null ? wanted : random.nextInt(4) == 0 ? null : something();
            Direction face = Direction.getRandom(random);
            if (at == null) {
                at = somewhere().atY(corner.getY() - 1);
                face = Direction.UP;
            }
            boolean crouched = with != null || random.nextInt(5) < 2;
            player.setShiftKeyDown(crouched);
            player.setYRot(random.nextInt(360));
            player.setXRot(random.nextInt(180) - 90);
            Vec3 where = Vec3.atCenterOf(at).add((random.nextDouble() - 0.5) * 0.9, (random.nextDouble() - 0.5) * 0.9, (random.nextDouble() - 0.5) * 0.9);
            where = where.with(face.getAxis(), Vec3.atCenterOf(at).relative(face, 0.5).get(face.getAxis()));
            touched = isInside(at) ? at : at.relative(face);
            String what = (crouched ? "crouched " : "") + (hand == InteractionHand.OFF_HAND ? "other hand " : "") + chosen + " on the "
                    + face.getName() + " of " + named(at);
            int stood = standing();
            AbstractContainerMenu before = player.containerMenu;
            InteractionResult result = player.gameMode.useItemOn(player, level, chosen, hand, new BlockHitResult(where, face, at, false));
            ItemStack held = player.getItemInHand(hand);
            if (result == InteractionResult.PASS && !held.isEmpty() && !(held.getItem() instanceof BucketItem)) {
                // A bucket is not emptied into the world: what stands in the water is washed away.
                result = player.gameMode.useItem(player, level, held, hand);
            }
            player.setShiftKeyDown(false);
            int more = standing() - stood;
            did[0] += Math.max(0, more);
            did[1] += Math.max(0, -more);
            did[2] += result.consumesAction() ? 1 : 0;
            did[3] += player.containerMenu != before && player.containerMenu != player.inventoryMenu ? 1 : 0;
            return what + ": " + result;
        }

        private String click(AbstractContainerMenu window) {
            did[4]++;
            if (window.slots.isEmpty()) {
                int button = random.nextInt(160);
                window.clickMenuButton(player, button);
                return "button " + button;
            }
            // Half of the clicks on the bag, which is where a window is filled from.
            int slot = random.nextInt(window.slots.size());
            for (int again = 0; again < 2 && !(window.slots.get(slot).container instanceof Inventory); again++) {
                slot = random.nextInt(window.slots.size());
            }
            int chance = random.nextInt(100);
            if (chance < 35) {
                int button = random.nextInt(2);
                window.clicked(slot, button, ClickType.PICKUP, player);
                return "clicks " + slot + " with " + button;
            }
            if (chance < 70) {
                window.clicked(slot, 0, ClickType.QUICK_MOVE, player);
                return "shift-clicks " + slot;
            }
            if (chance < 80) {
                int key = random.nextInt(9);
                window.clicked(slot, key, ClickType.SWAP, player);
                return "key " + key + " on " + slot;
            }
            if (chance < 85) {
                window.clicked(slot, random.nextInt(2), ClickType.THROW, player);
                return "throws " + slot;
            }
            if (window instanceof MultiblockControllerMenu) {
                // Its buttons build, and what they build does not fit in here: RandomMultiblockTests.
                return "leaves the buttons";
            }
            int button = random.nextInt(160);
            window.clickMenuButton(player, button);
            return "button " + button;
        }

        private String pickUp() {
            int picked = 0;
            for (ItemEntity dropped : floor()) {
                ItemStack stack = dropped.getItem();
                player.getInventory().add(stack);
                if (stack.isEmpty()) {
                    dropped.discard();
                    picked++;
                } else {
                    dropped.setItem(stack.copy());
                }
            }
            return "picks up " + picked;
        }

        /** TNT, whose blocks all fall: what lies on the floor it would take with it, so there is nothing there. */
        private String explode() {
            pickUp();
            if (!floor().isEmpty()) {
                return "no explosion over things on the floor";
            }
            Vec3 at = Vec3.atCenterOf(somewhere());
            return "an explosion" + broken(() -> level.explode(null, at.x, at.y, at.z, 1.5F, Level.ExplosionInteraction.TNT));
        }

        private String broken(Runnable what) {
            int stood = standing();
            what.run();
            did[1] += stood - standing();
            return " (" + (stood - standing()) + " gone)";
        }

        private String reload(BlockPos at) {
            var registries = level.registryAccess();
            var saved = level.getBlockEntity(at).saveWithFullMetadata(registries);
            level.removeBlockEntity(at);
            level.setBlockEntity(BlockEntity.loadStatic(at, level.getBlockState(at), saved, registries));
            return "";
        }

        // -------------------------------------------------------------- what there is

        private boolean isInside(BlockPos at) {
            return at.getX() >= corner.getX() && at.getY() >= corner.getY() && at.getZ() >= corner.getZ()
                    && at.getX() <= far.getX() && at.getY() <= far.getY() && at.getZ() <= far.getZ();
        }

        private BlockPos somewhere() {
            return corner.offset(random.nextInt(WIDE), random.nextInt(TALL), random.nextInt(WIDE));
        }

        private List<BlockPos> blocks() {
            List<BlockPos> blocks = new ArrayList<>();
            for (BlockPos at : BlockPos.betweenClosed(corner, far.above(3))) {
                if (!level.getBlockState(at).isAir()) {
                    blocks.add(at.immutable());
                }
            }
            return blocks;
        }

        private int standing() {
            return blocks().size();
        }

        /** A block that stands here, or null while there is none. */
        private BlockPos something() {
            if (touched != null && random.nextInt(3) == 0 && isInside(touched) && !level.getBlockState(touched).isAir()) {
                return touched;
            }
            List<BlockPos> blocks = blocks().stream().filter(this::isInside).toList();
            return blocks.isEmpty() ? null : blocks.get(random.nextInt(blocks.size()));
        }

        private List<ItemEntity> floor() {
            return level.getEntitiesOfClass(ItemEntity.class, plot);
        }

        private Tally count() {
            Tally all = Tally.inSmallestPieces(level);
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                all.addPiece(player.getInventory().getItem(slot), "in the bag");
            }
            if (player.containerMenu != player.inventoryMenu) {
                all.addPiece(player.containerMenu.getCarried(), "on the pointer");
            }
            floor().forEach(dropped -> all.addPiece(dropped.getItem(), "on the floor"));
            for (BlockPos at : blocks()) {
                add(all, level.getBlockState(at), level.getBlockEntity(at));
            }
            return all;
        }

        /** The block as the item it was laid with, and every stack and every fluid its block entity would write into the world's save. */
        private void add(Tally all, BlockState state, BlockEntity inside) {
            if (state.getBlock() instanceof LogicPadBlock) {
                int pads = 0;
                for (Direction direction : Direction.values()) {
                    pads += LogicPadBlock.hasFace(state, direction) ? 1 : 0;
                }
                all.add(new ItemStack(state.getBlock(), pads));
            } else if (inside instanceof CrateBlockEntity) {
                all.add(MultiblockControllerBlockEntity.asItem(state, inside));
                return;
            } else if (state.getOptionalValue(BlockStateProperties.DOUBLE_BLOCK_HALF).orElse(DoubleBlockHalf.LOWER) == DoubleBlockHalf.LOWER) {
                all.add(new ItemStack(state.getBlock()));
            }
            if (inside != null) {
                addSaved(all, inside.saveWithFullMetadata(level.registryAccess()));
            }
        }

        private void addSaved(Tally all, Tag tag) {
            if (tag instanceof ListTag list) {
                list.forEach(one -> addSaved(all, one));
            } else if (tag instanceof CompoundTag entry) {
                if (entry.contains("id") && entry.contains("count") || entry.contains("Item", Tag.TAG_COMPOUND) && entry.contains("Count")) {
                    all.add(OversizedStacks.read(entry, level.registryAccess()));
                } else if (entry.contains("id") && entry.contains("amount")) {
                    all.add(FluidStack.parseOptional(level.registryAccess(), entry));
                } else {
                    entry.getAllKeys().forEach(key -> addSaved(all, entry.get(key)));
                }
            }
        }

        private void check(String when) {
            if (wrong != null) {
                return;
            }
            Tally now = count();
            if (!now.equals(expected) || now.tooLarge() != null) {
                wrong = "gestures, seed " + seed + ", " + when + ": " + (now.equals(expected) ? now.tooLarge() : now.since(expected)) + "; the last: "
                        + String.join(" | ", last);
            }
        }

        private String named(BlockPos at) {
            BlockPos from = at.subtract(corner);
            return BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).getPath() + " at " + from.getX() + "," + from.getY() + "," + from.getZ();
        }
    }
}
