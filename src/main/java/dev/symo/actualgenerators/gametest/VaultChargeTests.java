package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.menu.DepotMenu.Take;
import dev.symo.actualgenerators.menu.FluxVaultMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.FluxRackBlockEntity;
import dev.symo.actualgenerators.storage.FluxVaultBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * Where a Flux Vault's charge goes when a part of it does: no more is ever in it than its crystals have
 * room for, a crystal that leaves with its rack or under a broken controller is full, and what no crystal
 * has room for is lost. A wall taken out loses nothing, and a rack taken out of the open vault takes its
 * share as it does from one that stands.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class VaultChargeTests {
    private static final String ARENA = "arena";
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    private static final int STANDS = 5;
    private static final int LEAD = 0;
    private static final int NICKEL = 1;
    private static final int CELLS = FluxRackBlockEntity.CELLS;

    private VaultChargeTests() {
    }

    /** The ways a rack comes out of a standing vault; each hands over the rack's item. */
    private enum Way {
        A_HAND, A_CREATIVE_HAND, A_BREAKER, A_RESIZE;

        ItemStack takesOut(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
            BlockPos at = helper.absolutePos(pos);
            ServerLevel level = helper.getLevel();
            return switch (this) {
                case A_HAND, A_CREATIVE_HAND -> {
                    player.setGameMode(this == A_HAND ? GameType.SURVIVAL : GameType.CREATIVE);
                    yield only(helper, broken(helper, player, pos), "a rack broken by " + this);
                }
                // An explosion and a machine of another mod ask for the drops while the block is there.
                case A_BREAKER -> {
                    ItemStack drop = only(helper, Block.getDrops(level.getBlockState(at), level, at, level.getBlockEntity(at)), "a rack taken by a breaker");
                    helper.setBlock(pos, Blocks.AIR);
                    yield drop;
                }
                case A_RESIZE -> {
                    ItemStack back = MultiblockControllerBlockEntity.asItem(level.getBlockState(at), level.getBlockEntity(at));
                    helper.setBlock(pos, Blocks.AIR);
                    yield back;
                }
            };
        }
    }

    /**
     * A rack leaves with its crystals full, whoever takes it out, and the vault is left with no more than the
     * other rack has room for; with little in the vault nothing is lost. Mutations: no {@code fill} in
     * {@code FluxRackBlockEntity.collectImplicitComponents}, no {@code consume} of what is too much.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aRackLeavesFullAndTheRestHasToFit(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        var sequence = helper.startSequence();
        for (Way way : Way.values()) {
            for (boolean full : new boolean[]{true, false}) {
                StoreRigs.Store rig = StoreRigs.vault(helper, CORNER, 5);
                BlockPos taken = rig.inside(1, 0, 0);
                long[] held = new long[1];
                String when = " after " + way + " took one of two racks out of a vault that was " + (full ? "full" : "nearly empty");
                sequence.thenExecute(() -> {
                            clear(helper);
                            StoreRigs.rack(helper, rig.inside(0, 0, 0), LEAD);
                            StoreRigs.rack(helper, taken, LEAD);
                            rig.lay(HatchKind.ENERGY);
                        })
                        .thenExecuteAfter(STANDS, () -> {
                            held[0] = full ? rig.vault().energyStorage().capacity() : alone() * CELLS + alone() / 2;
                            rig.vault().energyStorage().setEnergy(held[0]);
                            ItemStack rack = way.takesOut(helper, player, taken);
                            helper.assertValueEqual(chargesOn(rack), fullRack(), "FE on the crystals of the rack's item" + when);
                        })
                        .thenExecuteAfter(STANDS, () -> {
                            long room = FluxVaultBlockEntity.capacityOf(new int[]{CELLS, 0, 0, 0, 0});
                            helper.assertValueEqual(rig.vault().energyStorage().capacity(), room, "FE the vault has room for" + when);
                            helper.assertValueEqual(rig.vault().energyStorage().stored(), full ? room : alone() / 2, "FE in it" + when);
                        });
            }
        }
        sequence.thenSucceed();
    }

    /**
     * A wall taken out and put back loses nothing: meanwhile the crystals hold what they can on their own
     * and the controller the rest. A rack that is taken out of the open vault is missed when it closes.
     * Mutations: no {@code fillFrom} in {@code onStructureLeaving}, crystals forgotten by a vault that does not stand.
     */
    @GameTest(template = ARENA)
    public static void aWallTakenOutLosesNothing(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.vault(helper, CORNER, 5);
        BlockPos wall = rig.inside(1, 0, -1).above();
        BlockPos taken = rig.inside(1, 0, 0);
        StoreRigs.rack(helper, rig.inside(0, 0, 0), LEAD);
        StoreRigs.rack(helper, taken, LEAD);
        rig.lay(HatchKind.ENERGY);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        long[] held = new long[1];
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    held[0] = rig.vault().energyStorage().capacity();
                    rig.vault().energyStorage().setEnergy(held[0]);
                    helper.setBlock(wall, Blocks.AIR);
                })
                .thenExecuteAfter(STANDS, () -> {
                    FluxVaultBlockEntity vault = open(helper, rig);
                    helper.assertValueEqual(inRacks(helper, rig), 2 * CELLS * alone(), "FE in the crystals of an open vault");
                    helper.assertValueEqual(vault.energyStorage().stored(), held[0] - 2 * CELLS * alone(), "FE its controller keeps");
                    helper.setBlock(wall, ModBlocks.FLUX_GLASS.get());
                })
                .thenExecuteAfter(STANDS, () -> {
                    helper.assertValueEqual(rig.vault().energyStorage().stored(), held[0], "FE in the vault that is closed again");
                    helper.assertValueEqual(inRacks(helper, rig), 0L, "FE left on its crystals");
                    helper.setBlock(wall, Blocks.AIR);
                })
                .thenExecuteAfter(STANDS, () -> {
                    open(helper, rig);
                    ItemStack rack = only(helper, broken(helper, player, taken), "a rack broken in an open vault");
                    helper.assertValueEqual(chargesOn(rack), fullRack(), "FE on the crystals of a rack taken out of an open vault");
                    helper.setBlock(wall, ModBlocks.FLUX_GLASS.get());
                })
                .thenExecuteAfter(STANDS, () -> {
                    long room = FluxVaultBlockEntity.capacityOf(new int[]{CELLS, 0, 0, 0, 0});
                    helper.assertValueEqual(rig.vault().energyStorage().stored(), room, "FE in the vault that closed with one rack");
                })
                .thenSucceed();
    }

    /**
     * A rack taken out of a vault with a wall missing takes its share, whoever takes it out: its crystals keep
     * what they hold, and the controller only what the crystals still in there have room for. With little
     * charge nothing is lost, and a vault that was saved open in between knows its box. Mutations: no
     * {@code consume} in the open half of {@code onStructureValidated}, no {@code KEY_OPENED} read.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aRackTakesItsShareOutOfAnOpenVault(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        var sequence = helper.startSequence();
        for (Way way : Way.values()) {
            for (String how : List.of("full", "full and saved while it was open", "nearly empty")) {
                StoreRigs.Store rig = StoreRigs.vault(helper, CORNER, 5);
                BlockPos wall = rig.inside(1, 0, -1).above();
                BlockPos taken = rig.inside(1, 0, 0);
                boolean full = how.startsWith("full");
                long[] held = new long[2];
                String when = " after " + way + " took one of two racks out of an open vault that was " + how;
                sequence.thenExecute(() -> {
                            clear(helper);
                            StoreRigs.rack(helper, rig.inside(0, 0, 0), LEAD);
                            StoreRigs.rack(helper, taken, LEAD);
                            rig.lay(HatchKind.ENERGY);
                        })
                        .thenExecuteAfter(STANDS, () -> {
                            held[0] = full ? rig.vault().energyStorage().capacity() : alone() * CELLS + alone() / 2;
                            rig.vault().energyStorage().setEnergy(held[0]);
                            helper.setBlock(wall, Blocks.AIR);
                        })
                        .thenExecuteAfter(STANDS, () -> {
                            open(helper, rig);
                            if (how.contains("saved")) {
                                Saves.reload(helper, rig.controllerPos());
                            }
                        })
                        .thenExecuteAfter(STANDS, () -> {
                            open(helper, rig);
                            ItemStack rack = way.takesOut(helper, player, taken);
                            held[1] = chargesOn(rack).stream().mapToLong(Long::longValue).sum();
                            helper.assertValueEqual(held[1] + inRacks(helper, rig), full ? 2 * CELLS * alone() : held[0], "FE on the crystals of both racks" + when);
                        })
                        .thenExecuteAfter(STANDS, () -> {
                            long room = FluxVaultBlockEntity.capacityOf(new int[]{CELLS, 0, 0, 0, 0});
                            helper.assertValueEqual(open(helper, rig).energyStorage().stored() + inRacks(helper, rig), Math.min(room, held[0] - held[1]),
                                    "FE left in the controller and the other rack" + when);
                        });
            }
        }
        sequence.thenSucceed();
    }

    /**
     * No crystal that the charge needs leaves the rack of an open vault by hand either, down to one FE; one it
     * can spare comes out with what is on it, and nothing is lost over it. A box no vault can have, out of a
     * damaged save, is forgotten and not walked. Mutations: {@code around} finds only a vault that stands, no
     * {@code allowed} in {@code loadAdditional}.
     */
    @GameTest(template = ARENA)
    public static void aCrystalTheChargeNeedsStaysInAnOpenVault(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.vault(helper, CORNER, 5);
        BlockPos wall = rig.inside(1, 0, -1).above();
        BlockPos spot = rig.inside(0, 0, 0);
        FluxRackBlockEntity rack = StoreRigs.rack(helper, spot, LEAD);
        StoreRigs.rack(helper, rig.inside(1, 0, 0), LEAD);
        rig.lay(HatchKind.ENERGY);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        long spare = FluxVaultBlockEntity.capacityOf(new int[]{2 * CELLS - 1, 0, 0, 0, 0}) - (2 * CELLS - 1) * alone();
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    rig.vault().energyStorage().setEnergy(rig.vault().energyStorage().capacity());
                    helper.setBlock(wall, Blocks.AIR);
                })
                .thenExecuteAfter(STANDS, () -> {
                    open(helper, rig).energyStorage().setEnergy(spare + 1);
                    LogicPadTests.rightClick(helper, player, spot, false);
                    helper.assertTrue(player.getInventory().isEmpty() && count(rack) == CELLS, "the charge of an open vault keeps its crystals in the rack");
                    helper.assertValueEqual(LogicPadTests.heard(player).getLast(), "gui.actualgenerators.flux_vault.charge_needs_them.why", "what the hand is told");
                    open(helper, rig).energyStorage().setEnergy(spare);
                    LogicPadTests.rightClick(helper, player, spot, false);
                    helper.assertValueEqual(FluxCrystalItem.energyOf(player.getMainHandItem()), alone(), "FE on the crystal an open vault can spare");
                    helper.assertValueEqual(count(rack), CELLS - 1, "crystals left in the rack");
                })
                .thenExecuteAfter(STANDS, () -> {
                    helper.assertValueEqual(open(helper, rig).energyStorage().stored(), spare, "FE in the controller once the crystal it could spare is out");
                    open(helper, rig).energyStorage().setEnergy(spare + 1);
                    BlockPos at = helper.absolutePos(rig.controllerPos());
                    Saves.reload(helper, rig.controllerPos(), saved -> {
                        helper.assertTrue(saved.contains("Opened"), "the rig: an open vault saves its box");
                        // Upwards, where no other test has a rack.
                        saved.putLongArray("Opened", new long[]{at.offset(-2, 0, 0).asLong(), at.offset(2, 60, 4).asLong()});
                    });
                    player.getInventory().clearContent();
                })
                .thenExecuteAfter(STANDS, () -> {
                    LogicPadTests.rightClick(helper, player, rig.inside(1, 0, 0), false);
                    helper.assertValueEqual(player.getInventory().items.stream().mapToInt(ItemStack::getCount).sum(), 1, "crystals out of the rack of a vault that knows no box");
                })
                .thenSucceed();
    }

    /**
     * Racks that another vault stands round are that one's: an open vault that remembers them keeps no charge for
     * them, also when nothing but the other one's standing tells it. Mutations: {@code itsRoom} is the whole box, no
     * {@code requestRevalidation} in {@code onStructureChanged}.
     */
    @GameTest(template = "field", timeoutTicks = 200)
    public static void anOpenVaultKeepsNothingForRacksAnotherStandsRound(GameTestHelper helper) {
        StoreRigs.Store first = StoreRigs.vault(helper, new BlockPos(5, 1, 5), 5);
        // A block further back: the first one's controller stands before it, the racks are inside of both.
        StoreRigs.Store second = StoreRigs.vault(helper, new BlockPos(5, 1, 6), 5);
        List<BlockPos> racks = List.of(first.inside(0, 0, 1), first.inside(1, 0, 1));
        racks.forEach(pos -> StoreRigs.rack(helper, pos, LEAD));
        first.lay(HatchKind.ENERGY);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    first.vault().energyStorage().setEnergy(first.vault().energyStorage().capacity());
                    for (BlockPos pos : BlockPos.betweenClosed(first.corner(), first.corner().offset(4, 4, 4))) {
                        if (!pos.equals(first.controllerPos()) && !racks.contains(pos)) {
                            helper.setBlock(pos, Blocks.AIR);
                        }
                    }
                })
                .thenExecuteAfter(STANDS, () -> {
                    long left = open(helper, first).energyStorage().stored();
                    helper.assertTrue(left > alone() * CELLS, "the rig: an open vault keeps what its racks have room for, " + left);
                    second.lay(HatchKind.ENERGY);
                })
                .thenExecuteAfter(STANDS, () -> {
                    helper.assertValueEqual(second.vault().energyStorage().stored(), 2 * CELLS * alone(), "FE the second vault got with the racks");
                    helper.assertTrue(open(helper, first).energyStorage().stored() <= 1,
                            "the open vault still holds " + open(helper, first).energyStorage().stored() + " FE for racks another stands round");
                })
                .thenSucceed();
    }

    /** A crystal put into an open vault leaves full when its controller goes, as the others do. Mutation: no {@code fillRacks} in {@code onRemovedFromWorld}. */
    @GameTest(template = ARENA)
    public static void theControllerOfAnOpenVaultFillsWhatCameSince(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        StoreRigs.Store rig = StoreRigs.vault(helper, CORNER, 5);
        FluxRackBlockEntity rack = StoreRigs.rack(helper, rig.inside(0, 0, 0), LEAD);
        rack.put(0, ItemStack.EMPTY);
        rig.lay(HatchKind.ENERGY);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    rig.vault().energyStorage().setEnergy(rig.vault().energyStorage().capacity());
                    helper.setBlock(rig.inside(1, 0, -1).above(), Blocks.AIR);
                })
                .thenExecuteAfter(STANDS, () -> {
                    open(helper, rig);
                    rack.put(0, crystal(LEAD));
                    helper.assertValueEqual(inRacks(helper, rig), (CELLS - 1) * alone(), "the rig: FE on the crystals before the controller goes");
                    broken(helper, player, rig.controllerPos());
                    helper.assertValueEqual(inRacks(helper, rig), CELLS * alone(), "FE on the crystals once the controller of an open vault is gone");
                })
                .thenSucceed();
    }

    /**
     * A build closes a box only once everything the player carries is in it, or a store would stand with the first
     * few of its racks. Mutation: the last block of the walls does not wait.
     */
    @GameTest(template = "field", timeoutTicks = 200)
    public static void aBuildClosesABoxOnceItsRacksAreIn(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        StoreRigs.Store rig = StoreRigs.vault(helper, new BlockPos(8, 2, 8), 5);
        int racks = 27;
        helper.setBlock(rig.controllerPos(), ModBlocks.FLUX_VAULT.get());
        helper.setBlock(rig.crown(), ModBlocks.hatch(HatchKind.ENERGY, HatchDirection.INPUT, MachineTier.NONE).get());
        FluxVaultBlockEntity vault = open(helper, rig);
        int[] inside = {-1};
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    player.setPos(helper.absoluteVec(net.minecraft.world.phys.Vec3.atCenterOf(rig.controllerPos().north())));
                    player.setGameMode(GameType.SURVIVAL);
                    player.getInventory().add(new ItemStack(ModItems.FLUX_RACK.get(), racks));
                    for (int stack = 0; stack < 3; stack++) {
                        player.getInventory().add(new ItemStack(ModBlocks.FLUX_GLASS.get(), 64));
                        player.getInventory().add(new ItemStack(ModBlocks.PRESSURE_CASING.get(), 64));
                    }
                    vault.setPreviewSize(MultiblockControllerBlockEntity.Extent.WIDTH, 5);
                    vault.startBuild(player);
                })
                .thenExecuteFor(40, () -> {
                    if (vault.isFormed() && inside[0] < 0) {
                        inside[0] = 0;
                        for (BlockPos pos : rig.inside()) {
                            inside[0] += helper.getBlockState(pos).is(ModBlocks.FLUX_RACK.get()) ? 1 : 0;
                        }
                    }
                })
                .thenExecute(() -> helper.assertValueEqual(inside[0], racks, "racks in the vault when it stood"))
                .thenSucceed();
    }

    /**
     * However a build ends, the controller looks at what stands then: a box somebody closed while it was being filled
     * has not counted its racks. Mutation: no {@code revalidate} in {@code endBuild}.
     */
    @GameTest(template = "field", timeoutTicks = 200)
    public static void aBuildThatLosesItsPlayerLooksAgain(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.vault(helper, new BlockPos(8, 2, 8), 5);
        helper.setBlock(rig.controllerPos(), ModBlocks.FLUX_VAULT.get());
        FluxVaultBlockEntity vault = open(helper, rig);
        var sequence = helper.startSequence();
        for (String how : List.of("walked away", "died")) {
            ServerPlayer player = LogicPadTests.testPlayer(helper);
            Boolean[] looks = {null};
            boolean[] built = {false};
            sequence.thenExecuteAfter(STANDS, () -> {
                        player.setPos(helper.absoluteVec(net.minecraft.world.phys.Vec3.atCenterOf(rig.controllerPos().north())));
                        player.setGameMode(GameType.CREATIVE);
                        // More than it lays in the ticks until its player is gone.
                        vault.setPreviewSize(MultiblockControllerBlockEntity.Extent.WIDTH, 9);
                        vault.startBuild(player);
                        built[0] = vault.isBuilding();
                    })
                    .thenExecuteAfter(2, () -> {
                        if (how.equals("died")) {
                            player.setHealth(0);
                        } else {
                            player.setPos(player.position().add(0, 200, 0));
                        }
                    })
                    .thenExecuteFor(3, () -> {
                        if (looks[0] == null && !vault.isBuilding()) {
                            looks[0] = vault.looksNext();
                        }
                    })
                    .thenExecute(() -> helper.assertTrue(built[0] && Boolean.TRUE.equals(looks[0]),
                            "the controller looks again once whoever built " + how + ": " + (built[0] ? looks[0] : "nothing was built")));
        }
        sequence.thenSucceed();
    }

    /** A Resize of a vault, how it is stopped on its way (not at all, for want of glass, or by a second press), and whether the bag is full. */
    private record Resize(int from, int to, String stop, boolean full) {
        private static final String FOR_GLASS = " that stopped for want of glass";
        private static final String BY_A_PRESS = " that a second press stopped";

        private Resize(int from, int to, String stop) {
            this(from, to, stop, false);
        }

        @Override
        public String toString() {
            return " in a Resize from " + from + " to " + to + stop + (full ? " with no room in the bag" : "");
        }
    }

    /**
     * A Resize of a full vault keeps every FE the crystals in the new size have room for: straight through, and
     * stopped half way and gone on with. From 7 to 5 the racks stand where the smaller one has no room, so they
     * are in the bag meanwhile, or on the ground where the bag is full, and the build finds them there, the one of a
     * later press too. Mutations: no {@code isBetweenSizes} in {@code onStructureValidated}, nothing {@code lying} for
     * {@code carriedPart}, nothing {@code thrownDownFor} for a new {@code Build}.
     */
    @GameTest(template = "field", timeoutTicks = 1_100)
    public static void aResizeLosesNoChargeThatHasRoom(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        BlockPos controller = new BlockPos(10, 1, 8);
        int racks = 18;
        var sequence = helper.startSequence();
        for (Resize resize : List.of(new Resize(5, 7, ""), new Resize(5, 7, Resize.FOR_GLASS), new Resize(5, 3, ""),
                new Resize(7, 5, ""), new Resize(7, 5, Resize.BY_A_PRESS), new Resize(7, 5, "", true), new Resize(7, 5, Resize.BY_A_PRESS, true))) {
            StoreRigs.Store rig = StoreRigs.vault(helper, controller.west(resize.from() / 2), resize.from());
            boolean full = resize.full();
            boolean stops = !resize.stop().isEmpty();
            long[] held = new long[1];
            sequence.thenExecute(() -> {
                        for (BlockPos pos : BlockPos.betweenClosed(controller.offset(-4, 0, -1), controller.offset(4, 8, 8))) {
                            helper.setBlock(pos, Blocks.AIR);
                        }
                        onTheGround(helper, controller).forEach(ItemEntity::discard);
                        player.getInventory().clearContent();
                        for (int spot = 0; spot < racks; spot++) {
                            StoreRigs.rack(helper, resize.from() == 7 ? rig.inside(spot % 5, 4, spot / 5) : rig.inside(spot % 3, spot / 9, spot / 3 % 3), LEAD);
                        }
                        rig.lay(HatchKind.ENERGY);
                    })
                    .thenExecuteAfter(STANDS, () -> {
                        FluxVaultBlockEntity vault = rig.vault();
                        held[0] = vault.energyStorage().capacity();
                        helper.assertValueEqual(held[0], FluxVaultBlockEntity.capacityOf(new int[]{racks * CELLS, 0, 0, 0, 0}), "the rig: FE it has room for");
                        vault.energyStorage().setEnergy(held[0]);
                        player.setPos(helper.absoluteVec(net.minecraft.world.phys.Vec3.atCenterOf(controller.north())));
                        player.setGameMode(stops || full ? GameType.SURVIVAL : GameType.CREATIVE);
                        for (int slot = 0; full && slot < player.getInventory().items.size(); slot++) {
                            player.getInventory().items.set(slot, new ItemStack(Items.DIRT, 64));
                        }
                        vault.setPreviewSize(MultiblockControllerBlockEntity.Extent.WIDTH, resize.to());
                        vault.startRebuild(player);
                    })
                    // The walls and the racks of the seven wide one are half down by then.
                    .thenExecuteAfter(8, () -> {
                        if (resize.stop().equals(Resize.BY_A_PRESS)) {
                            open(helper, rig).startBuild(player);
                        }
                    })
                    .thenExecuteAfter(60, () -> {
                        if (stops) {
                            FluxVaultBlockEntity vault = open(helper, rig);
                            helper.assertTrue(!vault.isBuilding(), "the rig: it stopped" + resize);
                            long lies = onTheGround(helper, controller).stream().mapToLong(item -> chargeOf(item.getItem())).sum();
                            helper.assertTrue(!full || lies > 0, "the rig: racks lie on the ground" + resize);
                            helper.assertValueEqual(all(helper, rig, player) + lies, held[0], "FE in the controller, in the racks, in the bag and on the ground" + resize);
                            player.setGameMode(full ? GameType.SURVIVAL : GameType.CREATIVE);
                            vault.startBuild(player);
                        }
                    })
                    .thenExecuteAfter(60, () -> {
                        FluxVaultBlockEntity vault = EnergyBalanceTests.at(helper, rig.controllerPos(), FluxVaultBlockEntity.class);
                        helper.assertTrue(vault.isFormed(), "the vault stands once the build is done" + resize);
                        helper.assertValueEqual(vault.structure().sizeX(), resize.to(), "how wide it stands" + resize);
                        long room = FluxVaultBlockEntity.capacityOf(new int[]{(resize.to() == 3 ? 1 : racks) * CELLS, 0, 0, 0, 0});
                        helper.assertValueEqual(vault.energyStorage().capacity(), room, "FE it has room for" + resize);
                        helper.assertValueEqual(vault.energyStorage().stored(), Math.min(held[0], room), "FE in it" + resize);
                    });
        }
        sequence.thenSucceed();
    }

    /**
     * A controller broken by hand, in creative or picked up with the wrench has no charge on it: the crystals
     * behind it are full, and the vault built again has what they brought. Mutation: no
     * {@code onStructureLeaving} in {@code onRemovedFromWorld}.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aControllerTakesNoChargeAlong(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        var sequence = helper.startSequence();
        for (String way : List.of("a hand", "a creative hand", "the wrench")) {
            StoreRigs.Store rig = StoreRigs.vault(helper, CORNER, 5);
            sequence.thenExecute(() -> {
                        clear(helper);
                        player.getInventory().clearContent();
                        StoreRigs.rack(helper, rig.inside(0, 0, 0), LEAD);
                        StoreRigs.rack(helper, rig.inside(1, 0, 0), LEAD);
                        rig.lay(HatchKind.ENERGY);
                    })
                    .thenExecuteAfter(STANDS, () -> {
                        rig.vault().energyStorage().setEnergy(rig.vault().energyStorage().capacity());
                        player.setGameMode(way.contains("creative") ? GameType.CREATIVE : GameType.SURVIVAL);
                        List<ItemStack> got;
                        if (way.contains("wrench")) {
                            player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.WRENCH.toStack());
                            LogicPadTests.rightClick(helper, player, rig.controllerPos(), true);
                            got = player.getInventory().items.stream().filter(stack -> stack.is(ModItems.FLUX_VAULT)).toList();
                        } else {
                            got = broken(helper, player, rig.controllerPos());
                        }
                        helper.assertBlockPresent(Blocks.AIR, rig.controllerPos());
                        helper.assertValueEqual(got.size(), way.contains("creative") ? 0 : 1, "vaults handed back by " + way);
                        helper.assertTrue(got.stream().noneMatch(stack -> stack.has(ModDataComponents.ENERGY.get())), "no charge on " + got);
                        helper.assertValueEqual(inRacks(helper, rig), 2 * CELLS * alone(), "FE in the crystals once " + way + " took the controller");
                        rig.lay();
                    })
                    .thenExecuteAfter(STANDS, () -> helper.assertValueEqual(rig.vault().energyStorage().stored(), 2 * CELLS * alone(),
                            "FE in the vault built again after " + way));
        }
        sequence.thenSucceed();
    }

    /**
     * What an older version let a vault hold over its crystals' room stays until somebody takes crystals
     * out: on a controller's item, and in one that stands. Mutation: cut to the room at every look.
     */
    @GameTest(template = ARENA)
    public static void whatAnOlderVersionLetAVaultHoldStays(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.vault(helper, CORNER, 5);
        StoreRigs.rack(helper, rig.inside(0, 0, 0), LEAD);
        rig.lay(HatchKind.ENERGY);
        long much = 100 * FluxVaultBlockEntity.capacityOf(new int[]{CELLS, 0, 0, 0, 0});
        ItemStack old = ModBlocks.FLUX_VAULT.toStack();
        old.set(ModDataComponents.ENERGY.get(), much);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    rig.vault().applyComponentsFromItemStack(old);
                    helper.assertValueEqual(rig.vault().energyStorage().stored(), much, "FE an old controller's item brings");
                    rig.vault().requestRevalidation();
                })
                .thenExecuteAfter(STANDS, () -> {
                    helper.assertValueEqual(rig.vault().energyStorage().stored(), much, "FE in it after a look with nothing changed");
                    StoreRigs.rack(helper, rig.inside(1, 0, 0), LEAD);
                })
                .thenExecuteAfter(STANDS, () -> {
                    helper.assertValueEqual(rig.vault().crystalCount(), 2 * CELLS, "the rig: crystals after a second rack");
                    helper.assertValueEqual(rig.vault().energyStorage().stored(), much, "FE in it with a rack more");
                    helper.setBlock(rig.inside(1, 0, -1).above(), Blocks.AIR);
                })
                .thenExecuteAfter(STANDS, () -> open(helper, rig).requestRevalidation())
                .thenExecuteAfter(STANDS, () -> helper.assertValueEqual(open(helper, rig).energyStorage().stored(), much - 2 * CELLS * alone(),
                        "FE its controller keeps with a wall open and no crystal gone"))
                .thenSucceed();
    }

    /**
     * No crystal that the charge needs comes out: not over the window, not by hand, not in exchange for a
     * smaller one; the player is told each time. Of a vault that is not full as many come out as it can
     * spare. Mutations: {@code spare} answers {@code most}, no {@code staysFor} in either click on a rack.
     */
    @GameTest(template = ARENA)
    public static void aCrystalTheChargeNeedsStays(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.vault(helper, CORNER, 5);
        BlockPos spot = rig.inside(0, 0, 0);
        FluxRackBlockEntity rack = StoreRigs.rack(helper, spot, NICKEL);
        StoreRigs.rack(helper, rig.inside(1, 0, 0), NICKEL);
        rig.lay(HatchKind.ENERGY);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        String why = "gui.actualgenerators.flux_vault.charge_needs_them";
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    FluxVaultBlockEntity vault = rig.vault();
                    vault.energyStorage().setEnergy(vault.energyStorage().capacity());
                    FluxVaultMenu window = StoreCrystalTests.open(helper, player, rig);
                    for (Take how : Take.values()) {
                        helper.assertTrue(!StoreCrystalTests.press(window, player, FluxVaultMenu.takeButton(NICKEL, how))
                                && window.getCarried().isEmpty(), "a full vault gives no crystal to " + how);
                        helper.assertTrue(StoreCrystalTests.says(window, why), "and its window says why to " + how);
                    }
                    helper.assertValueEqual(StoreCrystalTests.keyOf(window.takeLines(NICKEL).getFirst()), "gui.actualgenerators.flux_vault.charge_needs",
                            "what the cell of a full vault says before the click");
                    player.closeContainer();
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    LogicPadTests.rightClick(helper, player, spot, false);
                    helper.assertTrue(player.getMainHandItem().isEmpty() && count(rack) == CELLS, "nor to an empty hand on a rack");
                    helper.assertValueEqual(LogicPadTests.heard(player).getLast(), why + ".why", "what the hand is told");
                    player.setItemInHand(InteractionHand.MAIN_HAND, crystal(LEAD));
                    LogicPadTests.rightClick(helper, player, spot, false);
                    helper.assertTrue(player.getMainHandItem().getCount() == 1 && FluxCrystalItem.rung(player.getMainHandItem()) == LEAD + 1,
                            "a smaller crystal stays in the hand");
                    player.setItemInHand(InteractionHand.MAIN_HAND, crystal(NICKEL + 1));
                    LogicPadTests.rightClick(helper, player, spot, false);
                    helper.assertTrue(player.getInventory().items.stream().anyMatch(stack -> FluxCrystalItem.rung(stack) == NICKEL + 1),
                            "a larger one takes a nickel crystal's place");
                    player.getInventory().clearContent();
                })
                .thenExecuteAfter(STANDS, () -> {
                    FluxVaultBlockEntity vault = rig.vault();
                    // FE that comes in the same tick finds the room of the crystals that are left: the next look would cut the rest.
                    vault.energyStorage().setEnergy(FluxVaultBlockEntity.capacityOf(new int[]{0, 6, 1, 0, 0}));
                    LogicPadTests.rightClick(helper, player, rig.inside(1, 0, 0), false);
                    helper.assertTrue(player.getInventory().countItem(crystal(NICKEL).getItem()) == 1 && vault.energyStorage().isFull(),
                            "a hand that takes the one crystal the vault can spare leaves it full at once");
                    player.getInventory().clearContent();
                    player.setItemInHand(InteractionHand.MAIN_HAND, crystal(NICKEL));
                    LogicPadTests.rightClick(helper, player, rig.inside(1, 0, 0), false);
                    helper.assertValueEqual(vault.energyStorage().capacity(), FluxVaultBlockEntity.capacityOf(new int[]{0, 7, 1, 0, 0}),
                            "FE it has room for as soon as the crystal is back in");
                    // Room for four nickel crystals and the silver one: three of the seven can go.
                    vault.energyStorage().setEnergy(FluxVaultBlockEntity.capacityOf(new int[]{0, 4, 1, 0, 0}));
                    FluxVaultMenu window = StoreCrystalTests.open(helper, player, rig);
                    StoreCrystalTests.press(window, player, FluxVaultMenu.takeButton(NICKEL, Take.STACK));
                    helper.assertValueEqual(window.getCarried().getCount(), 3, "nickel crystals of seven that a vault with room to spare gives");
                    helper.assertTrue(vault.energyStorage().isFull(), "crystals taken over the window leave it full at once");
                    window.setCarried(ItemStack.EMPTY);
                    helper.assertTrue(!StoreCrystalTests.press(window, player, FluxVaultMenu.takeButton(NICKEL, Take.STACK)),
                            "and none a moment later, before the vault has looked again");
                    vault.energyStorage().setEnergy(0);
                    StoreCrystalTests.press(window, player, FluxVaultMenu.takeButton(NICKEL, Take.STACK));
                    helper.assertValueEqual(window.getCarried().getCount(), 4, "nickel crystals an empty vault gives");
                })
                .thenSucceed();
    }

    /**
     * A rack goes, and before the vault has looked a crystal is put into another one: the vault is left with no more than the
     * crystals in it have room for. The count for the crystal had the look find nothing fewer. Mutation: {@code crystalsMoved}
     * passes over what {@code countAgain} says.
     */
    @GameTest(template = ARENA)
    public static void aCrystalPutInAsARackGoesHidesNothing(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.vault(helper, CORNER, 5);
        StoreRigs.rack(helper, rig.inside(0, 0, 0), LEAD);
        StoreRigs.rack(helper, rig.inside(1, 0, 0), LEAD);
        helper.setBlock(rig.inside(2, 0, 0), ModBlocks.FLUX_RACK.get());
        rig.lay(HatchKind.ENERGY);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    rig.vault().energyStorage().setEnergy(rig.vault().energyStorage().capacity());
                    broken(helper, player, rig.inside(1, 0, 0));
                    player.setItemInHand(InteractionHand.MAIN_HAND, crystal(LEAD));
                    LogicPadTests.rightClick(helper, player, rig.inside(2, 0, 0), false);
                    helper.assertValueEqual(rig.vault().crystalCount(), CELLS + 1, "the rig: crystals the vault counts at once");
                })
                .thenExecuteAfter(STANDS, () -> helper.assertValueEqual(rig.vault().energyStorage().stored(),
                        FluxVaultBlockEntity.capacityOf(new int[]{CELLS + 1, 0, 0, 0, 0}), "FE in a full vault that lost a rack as a crystal came in"))
                .thenSucceed();
    }

    /**
     * A crystal is put into a full vault whose other half is not loaded: the racks there have not gone, and nothing of the charge
     * they have room for has either. Mutation: {@code crystalsMoved} without {@code isThere}.
     */
    @GameTest(template = ARENA, timeoutTicks = 1200)
    public static void aCrystalPutInBesideRacksThatAreAwayCostsNothing(GameTestHelper helper) {
        HeldChunks chunk = new HeldChunks(helper, -74_500, -71_900);
        StoreRigs.Store rig = StoreRigs.vault(helper, chunk.of(13, 100, 4), 5);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        long full = FluxVaultBlockEntity.capacityOf(new int[]{2 * CELLS, 0, 0, 0, 0});
        chunk.hold(HeldChunks.TICKED);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && chunk.isNextThere(), "both chunks are there"))
                .thenExecute(() -> {
                    StoreRigs.rack(helper, rig.inside(0, 0, 0), LEAD);
                    helper.setBlock(rig.inside(1, 0, 0), ModBlocks.FLUX_RACK.get());
                    StoreRigs.rack(helper, rig.inside(2, 0, 0), LEAD);
                    rig.lay(HatchKind.ENERGY);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(rig.vault().energyStorage().capacity(), full, "the rig: FE two racks have room for"))
                .thenExecute(() -> {
                    rig.vault().energyStorage().setEnergy(full);
                    chunk.hold(HeldChunks.ALONE);
                })
                .thenWaitUntil(() -> helper.assertTrue(chunk.isThere() && !chunk.isNextThere(), "the second rack's chunk is only in memory"))
                .thenExecute(() -> {
                    player.setItemInHand(InteractionHand.MAIN_HAND, crystal(LEAD));
                    LogicPadTests.rightClick(helper, player, rig.inside(1, 0, 0), false);
                    boolean putIn = player.getMainHandItem().isEmpty();
                    long left = rig.vault().energyStorage().stored();
                    chunk.hold(HeldChunks.TICKED);
                    helper.assertTrue(putIn, "the rig: the crystal goes in");
                    helper.assertValueEqual(left, full, "FE in a vault with a rack in a chunk that is not there, once a crystal is put in");
                })
                .thenWaitUntil(() -> helper.assertValueEqual(rig.vault().crystalCount(), 2 * CELLS + 1, "crystals it counts with the chunk back"))
                .thenExecute(() -> {
                    helper.assertValueEqual(rig.vault().energyStorage().stored(), full, "FE in it with the chunk back");
                    chunk.letGo();
                })
                .thenSucceed();
    }

    /**
     * Racks in and out, walls open and shut, the controller broken and set again, crystals over the window,
     * in any order: the FE in the vault, its crystals and the bag never get more. Mutation: {@code fillFrom}
     * without the {@code consume}.
     */
    @GameTest(template = ARENA, timeoutTicks = 600)
    public static void nothingDoneToAVaultMakesFe(GameTestHelper helper) {
        RandomSource random = RandomSource.create(helper.getLevel().getGameTime());
        StoreRigs.Store rig = StoreRigs.vault(helper, CORNER, 5);
        BlockPos wall = rig.inside(1, 0, -1).above();
        StoreRigs.rack(helper, rig.inside(0, 0, 0), LEAD);
        StoreRigs.rack(helper, rig.inside(1, 0, 0), NICKEL);
        StoreRigs.rack(helper, rig.inside(2, 0, 0), LEAD);
        rig.lay(HatchKind.ENERGY);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        long[] held = new long[1];
        StringBuilder done = new StringBuilder();
        var sequence = helper.startSequence().thenExecuteAfter(STANDS, () -> {
            rig.vault().energyStorage().setEnergy(rig.vault().energyStorage().capacity() / 2);
            held[0] = all(helper, rig, player);
        });
        for (int step = 0; step < 80; step++) {
            sequence.thenExecuteAfter(1 + step % 3, () -> {
                BlockPos spot = rig.inside(random.nextInt(3), 0, 0);
                int what = random.nextInt(6);
                done.append(' ').append(what);
                switch (what) {
                    case 0, 1 -> {
                        if (helper.getBlockState(spot).isAir()) {
                            put(helper, player, spot, ModItems.FLUX_RACK.get().getDefaultInstance());
                        } else {
                            broken(helper, player, spot).forEach(player.getInventory()::placeItemBackInInventory);
                        }
                    }
                    case 2 -> helper.setBlock(wall, helper.getBlockState(wall).isAir() ? ModBlocks.FLUX_GLASS.get() : Blocks.AIR);
                    case 3 -> {
                        if (helper.getBlockState(rig.controllerPos()).isAir()) {
                            rig.lay();
                        } else {
                            broken(helper, player, rig.controllerPos());
                        }
                    }
                    default -> {
                        if (helper.getLevel().getBlockEntity(helper.absolutePos(rig.controllerPos())) instanceof FluxVaultBlockEntity vault && vault.isFormed()) {
                            FluxVaultMenu window = StoreCrystalTests.open(helper, player, rig);
                            StoreCrystalTests.press(window, player, what == 4 ? FluxVaultMenu.BUTTON_PUT_ALL
                                    : FluxVaultMenu.takeButton(random.nextInt(2), Take.INTO_INVENTORY));
                            player.closeContainer();
                        }
                    }
                }
                long now = all(helper, rig, player);
                if (now > held[0]) {
                    throw new GameTestAssertException("FE out of nothing: " + held[0] + " became " + now + " after" + done);
                }
                held[0] = now;
            });
        }
        sequence.thenExecute(() -> helper.assertTrue(done.toString().chars().filter(sign -> sign == ' ').count() == 80, "the rig: every step was done"))
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the rig

    /** Puts the first rack of the bag down, or a new one. */
    private static void put(GameTestHelper helper, ServerPlayer player, BlockPos spot, ItemStack otherwise) {
        ItemStack rack = player.getInventory().items.stream().filter(stack -> stack.is(ModItems.FLUX_RACK)).findFirst().map(stack -> stack.split(1)).orElse(otherwise);
        helper.setBlock(spot, ModBlocks.FLUX_RACK.get());
        EnergyBalanceTests.at(helper, spot, FluxRackBlockEntity.class).applyComponentsFromItemStack(rack);
    }

    private static void clear(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(CORNER, CORNER.offset(4, 4, 4))) {
            helper.setBlock(pos, Blocks.AIR);
        }
    }

    /** What lies there after a player broke a block. */
    private static List<ItemStack> broken(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        player.getInventory().selected = 8;
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
        player.gameMode.destroyBlock(helper.absolutePos(pos));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        List<ItemEntity> dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(pos)).inflate(1.5));
        List<ItemStack> items = dropped.stream().map(item -> item.getItem().copy()).toList();
        dropped.forEach(ItemEntity::discard);
        return items;
    }

    private static ItemStack only(GameTestHelper helper, List<ItemStack> items, String what) {
        helper.assertValueEqual(items.size(), 1, "items of " + what);
        return items.getFirst();
    }

    /** The controller of a vault that does not stand. */
    private static FluxVaultBlockEntity open(GameTestHelper helper, StoreRigs.Store rig) {
        FluxVaultBlockEntity vault = EnergyBalanceTests.at(helper, rig.controllerPos(), FluxVaultBlockEntity.class);
        helper.assertTrue(!vault.isFormed(), "the rig: a vault without a wall does not stand");
        return vault;
    }

    /** FE a lead crystal holds on its own. */
    private static long alone() {
        return ModItems.fluxCrystals().get(LEAD).get().capacity();
    }

    private static List<Long> fullRack() {
        return java.util.Collections.nCopies(CELLS, alone());
    }

    private static List<Long> chargesOn(ItemStack rack) {
        return FluxRackBlockEntity.crystalsIn(rack).stream().map(FluxCrystalItem::energyOf).toList();
    }

    private static int count(FluxRackBlockEntity rack) {
        int count = 0;
        for (int cell = 0; cell < CELLS; cell++) {
            count += rack.crystal(cell).isEmpty() ? 0 : 1;
        }
        return count;
    }

    private static ItemStack crystal(int kind) {
        return new ItemStack(ModItems.fluxCrystals().get(kind).get());
    }

    private static long inRacks(GameTestHelper helper, StoreRigs.Store rig) {
        long fe = 0;
        for (BlockPos pos : rig.inside()) {
            if (helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof FluxRackBlockEntity rack) {
                for (int cell = 0; cell < CELLS; cell++) {
                    fe += FluxCrystalItem.energyOf(rack.crystal(cell));
                }
            }
        }
        return fe;
    }

    /** The FE in the controller, in the racks inside, and in the bag's crystals and racks. */
    private static long all(GameTestHelper helper, StoreRigs.Store rig, ServerPlayer player) {
        long inside = helper.getLevel().getBlockEntity(helper.absolutePos(rig.controllerPos())) instanceof FluxVaultBlockEntity vault
                ? vault.energyStorage().stored() : 0;
        return inside + inRacks(helper, rig) + player.getInventory().items.stream().mapToLong(VaultChargeTests::chargeOf).sum();
    }

    /** The FE on a stack of crystals or of racks. */
    private static long chargeOf(ItemStack stack) {
        return stack.getCount() * (FluxCrystalItem.energyOf(stack) + chargesOn(stack).stream().mapToLong(Long::longValue).sum());
    }

    /** What lies round the controller of a rig in the field. */
    private static List<ItemEntity> onTheGround(GameTestHelper helper, BlockPos controller) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(controller)).inflate(6));
    }
}
