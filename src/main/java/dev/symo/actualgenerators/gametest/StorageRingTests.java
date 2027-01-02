package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.machine.MachineSummary;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Extent;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.menu.FluxVaultMenu;
import dev.symo.actualgenerators.menu.MultiblockControllerMenu;
import dev.symo.actualgenerators.menu.StoreMenu;
import dev.symo.actualgenerators.menu.TextWidth;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.FluxRackBlockEntity;
import dev.symo.actualgenerators.storage.FluxVaultBlockEntity;
import dev.symo.actualgenerators.storage.StorageRing;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The band of Storage Rings round a store: what it is worth, how it gets there and comes off again, and that nothing in the store
 * is lost or doubled on the way.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class StorageRingTests {
    private static final String ARENA = "arena";
    private static final String FIELD = "field";
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);
    private static final int STANDS = 5;
    private static final int LEAD = 0;
    private static final ItemStack IRON = new ItemStack(Items.IRON_INGOT);
    /** How many times as much each grade lets a store hold: written out, since the config is what is asked. */
    private static final Map<StorageRing, Long> WORTH = new EnumMap<>(Map.of(StorageRing.STEEL, 3L, StorageRing.TUNGSTEN, 10L,
            StorageRing.DARMSTADTIUM, 40L, StorageRing.EXOTIC_MATTER, 1_000_000L));

    private StorageRingTests() {
    }

    /** The three stores, each with one rack of lead crystals, one Crate or nothing inside: how full one is and how much more goes in. */
    private enum Kept {
        /** Millibuckets; 256 buckets a block. */
        TANK(HatchKind.FLUID, 256_000) {
            @Override
            StoreRigs.Store rig(GameTestHelper helper, BlockPos corner, int size) {
                return StoreRigs.tank(helper, corner, size);
            }

            @Override
            void furnish(GameTestHelper helper, StoreRigs.Store rig) {
            }

            @Override
            long put(StoreRigs.Store rig, int most, boolean simulate) {
                return rig.tank().tank().fill(new FluidStack(Fluids.WATER, most), simulate ? FluidAction.SIMULATE : FluidAction.EXECUTE);
            }

            @Override
            long take(StoreRigs.Store rig, int most) {
                return rig.tank().tank().drain(most, FluidAction.EXECUTE).getAmount();
            }
        },
        /** FE: ten times what its four crystals hold on their own, and a hair more because there are four. */
        VAULT(HatchKind.ENERGY, 0) {
            @Override
            StoreRigs.Store rig(GameTestHelper helper, BlockPos corner, int size) {
                return StoreRigs.vault(helper, corner, size);
            }

            @Override
            void furnish(GameTestHelper helper, StoreRigs.Store rig) {
                StoreRigs.rack(helper, rig.inside(0, 0, 0), LEAD);
            }

            @Override
            long put(StoreRigs.Store rig, int most, boolean simulate) {
                return door(rig).receiveEnergy(most, simulate);
            }

            @Override
            long take(StoreRigs.Store rig, int most) {
                return door(rig).extractEnergy(most, false);
            }

            @Override
            long base(StoreRigs.Store rig) {
                return FluxVaultBlockEntity.capacityOf(new int[]{FluxRackBlockEntity.CELLS, 0, 0, 0, 0}, null);
            }
        },
        /** Ingots. */
        DEPOT(HatchKind.ITEM, 65_536) {
            @Override
            StoreRigs.Store rig(GameTestHelper helper, BlockPos corner, int size) {
                return StoreRigs.depot(helper, corner, size);
            }

            @Override
            void furnish(GameTestHelper helper, StoreRigs.Store rig) {
                StoreRigs.crate(helper, rig.inside(0, 0, 0), ItemStack.EMPTY, 0);
            }

            @Override
            long put(StoreRigs.Store rig, int most, boolean simulate) {
                return rig.depot().stock().insert(IRON, most, simulate);
            }

            @Override
            long take(StoreRigs.Store rig, int most) {
                long taken = 0;
                while (taken < most && rig.depot().stock().slotFor(IRON) >= 0) {
                    int out = rig.depot().stock().extractItem(rig.depot().stock().slotFor(IRON), (int) Math.min(64, most - taken), false).getCount();
                    if (out == 0) {
                        break;
                    }
                    taken += out;
                }
                return taken;
            }
        };

        final HatchKind door;
        private final long base;

        Kept(HatchKind door, long base) {
            this.door = door;
            this.base = base;
        }

        abstract StoreRigs.Store rig(GameTestHelper helper, BlockPos corner, int size);

        abstract void furnish(GameTestHelper helper, StoreRigs.Store rig);

        /** In through the front, up to {@code most}; how much went. */
        abstract long put(StoreRigs.Store rig, int most, boolean simulate);

        abstract long take(StoreRigs.Store rig, int most);

        /** What one three blocks wide holds with no ring. */
        long base(StoreRigs.Store rig) {
            return base;
        }

        StoreRigs.Store stand(GameTestHelper helper, BlockPos corner, int size, StorageRing ring) {
            StoreRigs.Store rig = rig(helper, corner, size).with(ring);
            furnish(helper, rig);
            return rig.lay(door);
        }

        /** What is in it, the sealed part of a vault not counted. */
        long held(StoreRigs.Store rig) {
            return rig.at(StoreBlockEntity.class).held();
        }

        /** Puts in all there is room for; how much is in it then. */
        long fill(StoreRigs.Store rig) {
            while (put(rig, Integer.MAX_VALUE, false) > 0) {
                // Again: no door takes more than an int at once.
            }
            return held(rig);
        }

        static IEnergyStorage door(StoreRigs.Store rig) {
            return rig.vault().energyForSide(Direction.NORTH);
        }
    }

    /** What each store has room for with a band of a grade: {@code base} times so much, a vault's to the rounding of its crystals. */
    private static void assertRoom(GameTestHelper helper, Kept kept, StoreRigs.Store rig, long base, long times, String when) {
        long wanted = base * times;
        long room = kept.held(rig);
        for (long went = Integer.MAX_VALUE; went == Integer.MAX_VALUE; ) {
            went = kept.put(rig, Integer.MAX_VALUE, false);
            room += went;
        }
        if (Math.abs(room - wanted) > (kept == Kept.VAULT ? times : 0)) {
            throw new GameTestAssertException("a " + kept + " " + when + " has room for " + room + " and not for " + wanted);
        }
    }

    // ------------------------------------------------------------------ what it is worth

    /** Every store with a whole band of every grade, filled from empty to its top. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aWholeBandMultipliesWhatAStoreHolds(GameTestHelper helper) {
        var sequence = helper.startSequence();
        List<StorageRing> grades = new ArrayList<>(List.of(StorageRing.values()));
        grades.addFirst(null);
        for (Kept kept : Kept.values()) {
            for (StorageRing ring : grades) {
                StoreRigs.Store[] rig = new StoreRigs.Store[1];
                sequence.thenExecute(() -> {
                            clear(helper);
                            rig[0] = kept.stand(helper, CORNER, 3, ring);
                        })
                        .thenExecuteAfter(STANDS, () -> {
                            assertRing(rig[0].at(StoreBlockEntity.class).ring(), ring, "the grade a " + kept + " counts by");
                            assertRoom(helper, kept, rig[0], kept.base(rig[0]), ring == null ? 1 : WORTH.get(ring), "with a band of " + ring);
                        });
            }
        }
        sequence.thenSucceed();
    }

    // ------------------------------------------------------------------ by hand

    /**
     * A sneak-click with a ring on each of the eight blocks of the band, of every store: the ring is in the wall and the old block in
     * the bag. Until the last one is in, nothing changes; of a band of two grades the weaker counts.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aRingTakesTheClickedBlocksPlaceAndTheWeakestCounts(GameTestHelper helper) {
        Map<Kept, StoreRigs.Store> rigs = new EnumMap<>(Kept.class);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        var sequence = helper.startSequence()
                .thenExecute(() -> {
                    rigs.put(Kept.TANK, Kept.TANK.stand(helper, CORNER, 3, null));
                    rigs.put(Kept.VAULT, Kept.VAULT.stand(helper, CORNER.east(4), 3, null));
                    rigs.put(Kept.DEPOT, Kept.DEPOT.stand(helper, CORNER.south(5), 3, null));
                })
                .thenIdle(STANDS);
        long[] worth = {1};
        for (StorageRing ring : List.of(StorageRing.STEEL, StorageRing.TUNGSTEN)) {
            Block block = ModBlocks.STORAGE_RINGS.get(ring).get();
            for (int place = 0; place < 8; place++) {
                int nth = place;
                sequence.thenExecute(() -> rigs.forEach((kept, rig) -> {
                            BlockPos pos = rig.band().get(nth);
                            Item before = helper.getBlockState(pos).getBlock().asItem();
                            // What the last click handed back lies in the hand: it makes room for the next ring.
                            ItemStack inHand = player.getMainHandItem();
                            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(block));
                            player.getInventory().placeItemBackInInventory(inHand);
                            int had = player.getInventory().countItem(before);
                            StoreTests.click(helper, player, pos, outward(rig, pos), 0.5, 0.5, true);
                            helper.assertTrue(helper.getBlockState(pos).is(block), ring + " ring " + nth + " of a " + kept + " stands where it was clicked, not "
                                    + helper.getBlockState(pos));
                            helper.assertTrue(!player.getMainHandItem().is(block.asItem()), "and is out of the hand");
                            helper.assertValueEqual(player.getInventory().countItem(before), had + 1, before + " in the bag after ring " + nth + " of a " + kept);
                        }))
                        .thenExecuteAfter(STANDS, () -> {
                            worth[0] = nth == 7 ? WORTH.get(ring) : worth[0];
                            rigs.forEach((kept, rig) -> {
                                StoreBlockEntity store = rig.at(StoreBlockEntity.class);
                                helper.assertValueEqual(StorageRing.factorOf(store.ring()), (double) worth[0], "what the band of a " + kept + " is worth with "
                                        + (nth + 1) + " " + ring + " rings in it");
                                helper.assertValueEqual(store.rings(), ring == StorageRing.STEEL ? nth + 1 : 8, "rings a " + kept + " counts");
                                helper.assertValueEqual(store.weakestRings(), ring == StorageRing.STEEL || nth == 7 ? store.rings() : 7 - nth,
                                        "those of the weakest grade in it");
                                if (nth == 7) {
                                    assertRoom(helper, kept, rig, kept.base(rig), worth[0], "whose last ring of " + ring + " is in");
                                }
                            });
                        });
            }
        }
        sequence.thenSucceed();
    }

    /** Over the whole outside of a store five blocks wide a ring goes into the sixteen blocks of its band and nowhere else, and says so. */
    @GameTest(template = ARENA)
    public static void aRingGoesIntoTheBandAndNowhereElse(GameTestHelper helper) {
        StoreRigs.Store rig = StoreRigs.tank(helper, CORNER, 5).lay(HatchKind.FLUID);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        ItemStack ring = ModBlocks.STORAGE_RINGS.get(StorageRing.STEEL).toStack();
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    List<BlockPos> went = new ArrayList<>();
                    int refused = 0;
                    for (BlockPos at : BlockPos.betweenClosed(CORNER, CORNER.offset(4, 4, 4))) {
                        BlockPos pos = at.immutable();
                        boolean outside = helper.getBlockState(pos).is(ModBlocks.FLUX_GLASS.get()) || helper.getBlockState(pos).is(ModBlocks.MACHINE_CASING.get());
                        if (!outside) {
                            continue;
                        }
                        player.setItemInHand(InteractionHand.MAIN_HAND, ring.copy());
                        int told = LogicPadTests.heard(player).size();
                        StoreTests.click(helper, player, pos, outward(rig, pos), 0.5, 0.5, true);
                        List<String> heard = LogicPadTests.heard(player);
                        if (helper.getBlockState(pos).is(ModBlocks.STORAGE_RINGS.get(StorageRing.STEEL).get())) {
                            went.add(pos);
                        } else {
                            helper.assertValueEqual(heard.subList(told, heard.size()), List.of("message.actualgenerators.ring.not_here"), "what is said at " + pos);
                            helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "rings left in the hand after a click at " + pos);
                            refused++;
                        }
                    }
                    helper.assertValueEqual(went, rig.band(), "where a ring went in");
                    helper.assertTrue(refused > 50, "blocks it was refused at: " + refused);
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ and off again

    /**
     * A full tank and a full Depot whose ring is taken out, or exchanged for a weaker one: everything is still there, comes out, and
     * nothing goes in until there is room again. Mutation: a tank or a Depot cut to its room when the band is read.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aTankAndADepotKeepAllWhenTheirRingGoes(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        var sequence = helper.startSequence();
        for (Kept kept : List.of(Kept.TANK, Kept.DEPOT)) {
            for (boolean weaker : new boolean[]{false, true}) {
                StoreRigs.Store[] rig = new StoreRigs.Store[1];
                long[] full = new long[1];
                long left = weaker ? WORTH.get(StorageRing.STEEL) : 1;
                String when = weaker ? " with one ring exchanged for steel" : " with one ring broken out and glass in its place";
                sequence.thenExecute(() -> {
                            clear(helper);
                            rig[0] = kept.stand(helper, CORNER, 3, StorageRing.TUNGSTEN);
                        })
                        .thenExecuteAfter(STANDS, () -> {
                            full[0] = kept.fill(rig[0]);
                            helper.assertValueEqual(full[0], kept.base(rig[0]) * 10, "what goes into a " + kept + " with a band of tungsten");
                            BlockPos pos = rig[0].band().getLast();
                            if (weaker) {
                                player.setItemInHand(InteractionHand.MAIN_HAND, ModBlocks.STORAGE_RINGS.get(StorageRing.STEEL).toStack());
                                StoreTests.click(helper, player, pos, outward(rig[0], pos), 0.5, 0.5, true);
                            } else {
                                ItemStack ring = StoreTests.takenDown(helper, player, pos);
                                helper.assertTrue(ring.is(ModBlocks.STORAGE_RINGS.get(StorageRing.TUNGSTEN).asItem()), "the broken ring is on the floor, not " + ring);
                            }
                        })
                        .thenExecuteAfter(STANDS, () -> {
                            if (!weaker) {
                                helper.setBlock(rig[0].band().getLast(), ModBlocks.FLUX_GLASS.get());
                            }
                        })
                        .thenExecuteAfter(STANDS, () -> {
                            helper.assertValueEqual(kept.held(rig[0]), full[0], "what is in a " + kept + when);
                            helper.assertValueEqual(kept.put(rig[0], 1, false), 0L, "what goes into it while it holds too much");
                            Saves.reload(helper, rig[0].controllerPos());
                        })
                        .thenExecuteAfter(STANDS, () -> {
                            helper.assertValueEqual(kept.held(rig[0]), full[0], "what is in it once it was saved and loaded," + when);
                            long room = kept.base(rig[0]) * left;
                            long out = full[0] - room + 64;
                            helper.assertValueEqual(kept.take(rig[0], (int) out), out, "what comes out of a " + kept + when);
                            helper.assertValueEqual(kept.held(rig[0]), room - 64, "and what is left");
                            helper.assertValueEqual(kept.put(rig[0], 1_000, false), 64L, "what goes in again now that there is room for it");
                        });
            }
        }
        sequence.thenSucceed();
    }

    /**
     * A full vault whose ring is taken out keeps what it has no room for and gives nobody any of it: not under a weaker ring either but
     * for what that one has room for, and all of it under one as good. Neither a save nor an exchange makes or loses an FE, and no crystal leaves
     * that the sealed part needs. Mutations: {@code settle} without its {@code sealed +=}, {@code isOpenAgain} true with any ring,
     * {@code KEY_SEALED} not read, {@code keepsAll} without its second half.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void aVaultSealsWhatItsRingHeldUntilItIsBack(GameTestHelper helper) {
        StoreRigs.Store rig = Kept.VAULT.stand(helper, CORNER, 3, StorageRing.TUNGSTEN);
        StoreRigs.Store steel = rig.with(StorageRing.STEEL);
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        long[] full = new long[1];
        long[] drawn = new long[1];
        long[] onCrystals = new long[1];
        long base = Kept.VAULT.base(rig);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    full[0] = Kept.VAULT.fill(rig);
                    helper.setBlock(rig.band().getFirst(), Blocks.AIR);
                })
                .thenExecuteAfter(STANDS, () -> helper.setBlock(rig.band().getFirst(), ModBlocks.FLUX_GLASS.get()))
                .thenExecuteAfter(STANDS, () -> {
                    FluxVaultBlockEntity vault = rig.vault();
                    helper.assertValueEqual(vault.held(), base, "FE a vault gives once its ring has a gap");
                    // While the wall was open its crystals took what they hold on their own, and they give it back once there is room.
                    onCrystals[0] = VaultChargeTests.inRacks(helper, rig);
                    helper.assertValueEqual(vault.sealed() + onCrystals[0], full[0] - base, "FE it keeps sealed and on its crystals");
                    helper.assertTrue(vault.sealed() > base * 8, "most of that is sealed, not only " + vault.sealed());
                    Saves.reload(helper, rig.controllerPos());
                })
                .thenExecuteAfter(STANDS, () -> {
                    FluxVaultBlockEntity vault = rig.vault();
                    helper.assertValueEqual(vault.held() + vault.sealed() + VaultChargeTests.inRacks(helper, rig), full[0], "FE in it once it was saved and loaded");
                    helper.assertValueEqual(vault.spare(LEAD, 4), 0, "crystals that may leave while some of the charge is sealed");
                    drawn[0] += empty(rig);
                    helper.assertValueEqual(drawn[0], base, "FE that came out of it");
                    helper.assertValueEqual(vault.sealed(), full[0] - base - onCrystals[0], "FE still sealed");
                    helper.assertValueEqual(vault.spare(LEAD, 4), 0, "crystals that may leave while nothing is open and the rest is sealed");
                    rig.band().forEach(pos -> helper.setBlock(pos, ModBlocks.STORAGE_RINGS.get(StorageRing.STEEL).get()));
                })
                .thenExecuteAfter(STANDS, () -> {
                    FluxVaultBlockEntity vault = steel.vault();
                    assertRing(vault.ring(), StorageRing.STEEL, "the rig: the ring round it");
                    helper.assertValueEqual(vault.held(), vault.energyStorage().capacity(), "FE a weaker ring lets out: what it has room for");
                    drawn[0] += empty(rig);
                    helper.assertValueEqual(vault.held(), 0L, "FE it lets out after that");
                    helper.assertValueEqual(drawn[0] + vault.sealed(), full[0], "FE that came out and FE still sealed");
                    helper.assertTrue(vault.sealed() > base * 5, "most of it stays sealed under a weaker ring, not only " + vault.sealed());
                    // One by one in the hand: the band is mixed until the last, and that is still steel.
                    for (BlockPos pos : rig.band()) {
                        player.setItemInHand(InteractionHand.MAIN_HAND, ModBlocks.STORAGE_RINGS.get(StorageRing.TUNGSTEN).toStack());
                        StoreTests.click(helper, player, pos, outward(rig, pos), 0.5, 0.5, true);
                    }
                })
                .thenExecuteAfter(STANDS, () -> {
                    FluxVaultBlockEntity vault = rig.vault();
                    helper.assertValueEqual(vault.sealed(), 0L, "FE still sealed once the ring it came in with is back");
                    drawn[0] += empty(rig);
                    helper.assertValueEqual(drawn[0], full[0], "FE that came out of it in all");
                })
                .thenSucceed();
    }

    /**
     * Where the sealed charge has no room even under the ring it came in with, a config that gives less since for one, it comes out
     * as room is made and nothing of it is lost. Mutation: no {@code energy.generate(sealed)} in {@code bufferChanged}.
     */
    @GameTest(template = ARENA)
    public static void whatIsSealedComesOutAsRoomIsMade(GameTestHelper helper) {
        StoreRigs.Store rig = Kept.VAULT.stand(helper, CORNER, 3, StorageRing.STEEL);
        long[] full = new long[1];
        long more = 123_456_789;
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    full[0] = Kept.VAULT.fill(rig);
                    Saves.reload(helper, rig.controllerPos(), saved -> {
                        saved.putLong("Sealed", more);
                        saved.putString("SealedFrom", StorageRing.STEEL.getSerializedName());
                    });
                })
                .thenExecuteAfter(STANDS, () -> {
                    helper.assertValueEqual(rig.vault().held(), full[0], "FE in the open part of a full vault");
                    helper.assertValueEqual(rig.vault().sealed(), more, "FE sealed in it");
                    helper.assertValueEqual(Kept.VAULT.take(rig, 1_000), 1_000L, "FE that come out first");
                    helper.assertValueEqual(rig.vault().sealed(), more - 1_000, "FE sealed after that");
                    helper.assertValueEqual(1_000 + empty(rig), full[0] + more, "FE that come out in all");
                    helper.assertValueEqual(rig.vault().sealed(), 0L, "FE that stay sealed");
                })
                .thenSucceed();
    }

    /** A controller broken while nothing but sealed charge is in it fills its crystals from that. Mutation: no {@code energy.bring} in {@code onRemovedFromWorld}. */
    @GameTest(template = ARENA)
    public static void aControllerTakenDownFillsItsCrystalsFromTheSealedChargeToo(GameTestHelper helper) {
        StoreRigs.Store rig = Kept.VAULT.stand(helper, CORNER, 3, StorageRing.TUNGSTEN);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> {
                    Kept.VAULT.fill(rig);
                    helper.setBlock(rig.band().getFirst(), Blocks.AIR);
                })
                .thenExecuteAfter(STANDS, () -> helper.setBlock(rig.band().getFirst(), ModBlocks.FLUX_GLASS.get()))
                .thenExecuteAfter(STANDS, () -> {
                    empty(rig);
                    // What the crystals took while the wall was open comes back into the vault with the next look, now that there is room.
                    rig.vault().requestRevalidation();
                })
                .thenExecuteAfter(STANDS, () -> {
                    empty(rig);
                    helper.assertTrue(rig.vault().held() == 0 && VaultChargeTests.inRacks(helper, rig) == 0 && rig.vault().sealed() > 0,
                            "the rig: only the sealed part is left");
                    helper.setBlock(rig.controllerPos(), Blocks.AIR);
                })
                .thenExecuteAfter(STANDS, () -> {
                    FluxRackBlockEntity rack = EnergyBalanceTests.at(helper, rig.inside(0, 0, 0), FluxRackBlockEntity.class);
                    long alone = ModItems.fluxCrystals().get(LEAD).get().capacity();
                    for (int cell = 0; cell < FluxRackBlockEntity.CELLS; cell++) {
                        helper.assertValueEqual(FluxCrystalItem.energyOf(rack.crystal(cell)), alone, "FE on crystal " + cell + " of the vault whose controller is gone");
                    }
                })
                .thenSucceed();
    }

    /** Resize to a smaller vault loses what has no room there, the sealed part first: said before the press though the open part is empty. */
    @GameTest(template = ARENA)
    public static void aSmallerVaultWarnsOfItsSealedChargeToo(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        StoreRigs.Store rig = Kept.VAULT.stand(helper, CORNER, 5, null);
        helper.startSequence()
                .thenExecuteAfter(STANDS, () -> Saves.reload(helper, rig.controllerPos(), saved -> {
                    saved.putLong("Sealed", 123_456_789);
                    saved.putString("SealedFrom", StorageRing.STEEL.getSerializedName());
                }))
                .thenExecuteAfter(STANDS, () -> {
                    empty(rig);
                    helper.assertTrue(rig.vault().held() == 0 && rig.vault().sealed() > 0, "the rig: only the sealed part is left");
                    FluxVaultMenu window = (FluxVaultMenu) rig.vault().createMenu(1, player.getInventory(), player);
                    rig.vault().setPreviewSize(Extent.WIDTH, 5);
                    helper.assertValueEqual(said(window.rebuildHints()), List.of(), "what Resize warns of at the size that stands");
                    rig.vault().setPreviewSize(Extent.WIDTH, 3);
                    helper.assertValueEqual(said(window.rebuildHints()), List.of("Energy that no longer fits is lost"), "what Resize warns of before a smaller one");
                })
                .thenSucceed();
    }

    private static List<String> said(List<Component> lines) {
        return NumberTests.readIn("en_us", () -> lines.stream().map(Component::getString).filter(line -> line.contains("lost")).toList());
    }

    // ------------------------------------------------------------------ Build and Rebuild

    /** What a player has for a band of eight, and what Build makes of it. */
    private record Bag(int steel, int tungsten, StorageRing laid, Component says) {
    }

    /**
     * Build lays a whole band of the best grade there is enough of, never a part of one: what is left stays in the bag, glass goes there
     * instead, and the button says before what is missing.
     */
    @GameTest(template = ARENA, timeoutTicks = 600)
    public static void buildLaysAWholeBandOrNone(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        BlockPos corner = CORNER.above();
        var sequence = helper.startSequence();
        for (Kept kept : Kept.values()) {
            for (Bag bag : List.of(new Bag(0, 0, null, missing(8, StorageRing.STEEL)), new Bag(0, 7, null, missing(1, StorageRing.TUNGSTEN)),
                    new Bag(8, 7, StorageRing.STEEL, null), new Bag(8, 9, StorageRing.TUNGSTEN, null), new Bag(5, 3, null, missing(3, StorageRing.STEEL)))) {
                StoreRigs.Store rig = kept.rig(helper, corner, 3);
                String what = "a " + kept + " built out of " + bag.steel() + " steel and " + bag.tungsten() + " tungsten rings";
                sequence.thenExecute(() -> {
                            clear(helper);
                            player.getInventory().clearContent();
                            player.getInventory().add(ModBlocks.FLUX_GLASS.toStack(8));
                            player.getInventory().add(ModBlocks.STORAGE_RINGS.get(StorageRing.STEEL).toStack(Math.max(0, bag.steel())));
                            player.getInventory().add(ModBlocks.STORAGE_RINGS.get(StorageRing.TUNGSTEN).toStack(Math.max(0, bag.tungsten())));
                            helper.setBlock(rig.controllerPos(), rig.controller().defaultBlockState().setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
                            player.setPos(helper.absoluteVec(Vec3.atCenterOf(rig.controllerPos().north())));
                            StoreBlockEntity store = EnergyBalanceTests.at(helper, rig.controllerPos(), StoreBlockEntity.class);
                            // A floor and a crown of nine, the controller one of them.
                            player.getInventory().add(new ItemStack(store.shellCasing(), 17));
                            store.setPreviewSize(Extent.WIDTH, 3);
                            List<Component> said = MultiblockControllerMenu.roundLines(store.round(player, 3, 3, 3), player);
                            helper.assertValueEqual(NumberTests.readIn("en_us", () -> said.stream().map(Component::getString).toList()),
                                    bag.says() == null ? List.of() : NumberTests.readIn("en_us", () -> List.of(bag.says().getString())), "what the button says before " + what);
                            store.startBuild(player);
                        })
                        .thenExecuteAfter(25, () -> {
                            StoreBlockEntity store = EnergyBalanceTests.at(helper, rig.controllerPos(), StoreBlockEntity.class);
                            helper.assertTrue(store.isFormed(), what + " stands; the player was told " + LogicPadTests.heard(player) + " and has " + player.getInventory().items);
                            assertRing(store.ring(), bag.laid(), "the band of " + what);
                            helper.assertValueEqual(store.rings(), bag.laid() == null ? 0 : 8, "rings in " + what);
                            helper.assertValueEqual(rings(player, StorageRing.STEEL), bag.steel() - (bag.laid() == StorageRing.STEEL ? 8 : 0), "steel rings left after " + what);
                            helper.assertValueEqual(rings(player, StorageRing.TUNGSTEN), bag.tungsten() - (bag.laid() == StorageRing.TUNGSTEN ? 8 : 0),
                                    "tungsten rings left after " + what);
                        });
            }
        }
        sequence.thenSucceed();
    }

    /** With a block laid by hand where the band goes none is laid, though the bag has all of it: the button says so before. */
    @GameTest(template = ARENA)
    public static void aBlockInThePlaceOfTheBandIsNamed(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        for (Kept kept : Kept.values()) {
            clear(helper);
            StoreRigs.Store rig = kept.rig(helper, CORNER, 3);
            player.getInventory().clearContent();
            player.getInventory().add(ModBlocks.STORAGE_RINGS.get(StorageRing.STEEL).toStack(8));
            helper.setBlock(rig.controllerPos(), rig.controller().defaultBlockState().setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
            StoreBlockEntity store = EnergyBalanceTests.at(helper, rig.controllerPos(), StoreBlockEntity.class);
            store.setPreviewSize(Extent.WIDTH, 3);
            List<Component> free = MultiblockControllerMenu.roundLines(store.round(player, 3, 3, 3), player);
            helper.assertTrue(free.isEmpty(), "with all its places free the button of a " + kept + " says " + free);
            helper.setBlock(rig.band().getFirst(), ModBlocks.FLUX_GLASS.get());
            List<Component> said = MultiblockControllerMenu.roundLines(store.round(player, 3, 3, 3), player);
            helper.assertValueEqual(NumberTests.readIn("en_us", () -> said.stream().map(Component::getString).toList()),
                    List.of("No band: another block is in its place"), "what the button of a " + kept + " says with glass in the band");
        }
        clear(helper);
        helper.succeed();
    }

    /**
     * A store made larger with too few rings for the longer band loses the ring and nothing else, and its button says so before; with
     * eight more it keeps it. Made smaller it takes the eight it needs out of the sixteen that come down.
     */
    @GameTest(template = ARENA, timeoutTicks = 1_200)
    public static void aRebuildTakesTheRingAlong(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setGameMode(GameType.SURVIVAL);
        BlockPos controller = CORNER.offset(2, 1, 0);
        var sequence = helper.startSequence();
        for (Kept kept : Kept.values()) {
            for (int more : new int[]{0, 8}) {
                StoreRigs.Store small = kept.rig(helper, controller.west(), 3);
                StoreRigs.Store large = kept.rig(helper, controller.west(2), 5);
                long[] held = new long[1];
                String what = "a " + kept + " made larger with " + more + " rings more";
                sequence.thenExecute(() -> {
                            clear(helper);
                            player.getInventory().clearContent();
                            kept.stand(helper, controller.west(), 3, StorageRing.STEEL);
                        })
                        .thenExecuteAfter(STANDS, () -> {
                            held[0] = kept.fill(small);
                            player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller.north())));
                            player.getInventory().add(ModBlocks.FLUX_GLASS.toStack(64));
                            player.getInventory().add(new ItemStack(small.at(StoreBlockEntity.class).shellCasing(), 64));
                            player.getInventory().add(ModBlocks.STORAGE_RINGS.get(StorageRing.STEEL).toStack(more));
                            StoreBlockEntity store = small.at(StoreBlockEntity.class);
                            store.setPreviewSize(Extent.WIDTH, 5);
                            List<Component> said = MultiblockControllerMenu.roundLines(store.round(player, 5, 5, 5), player);
                            helper.assertValueEqual(NumberTests.readIn("en_us", () -> said.stream().map(Component::getString).toList()),
                                    more > 0 ? List.of() : List.of("Loses its band: 8 × Steel Storage Ring missing"), "what the button says before " + what);
                            store.startRebuild(player);
                        })
                        .thenExecuteAfter(60, () -> {
                            StoreBlockEntity store = large.at(StoreBlockEntity.class);
                            assertRing(store.ring(), more > 0 ? StorageRing.STEEL : null, "the ring of " + what);
                            helper.assertValueEqual(rings(player, StorageRing.STEEL), more > 0 ? 0 : 8, "rings in the bag after " + what);
                            helper.assertValueEqual(allIn(helper, kept, large), held[0], "what is in " + what);
                            if (more == 0) {
                                return;
                            }
                            store.setPreviewSize(Extent.WIDTH, 3);
                            store.startRebuild(player);
                        })
                        .thenExecuteAfter(60, () -> {
                            if (more == 0) {
                                return;
                            }
                            assertRing(small.at(StoreBlockEntity.class).ring(), StorageRing.STEEL, "the ring of a " + kept + " made smaller again");
                            helper.assertValueEqual(rings(player, StorageRing.STEEL), 8, "rings that are left over in the bag");
                            helper.assertValueEqual(allIn(helper, kept, small), held[0], "what is in a " + kept + " made smaller again");
                        });
            }
        }
        sequence.thenSucceed();
    }

    // ------------------------------------------------------------------ what is said

    /** What a store's window, its Jade lines and its page in the calculator say of a ring, in both languages. */
    private record Said(StorageRing ring, int gap, String english, String german) {
    }

    /**
     * The window and Jade name the grade and its factor, and the last one's is words: nowhere is its number written. A gap and a mixed
     * band are said so.
     */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void everyTextSaysWhatTheRingIsWorth(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        var sequence = helper.startSequence();
        for (Kept kept : Kept.values()) {
            for (Said said : List.of(new Said(StorageRing.STEEL, 0, "Steel ×3", "Stahl ×3"), new Said(StorageRing.DARMSTADTIUM, 0, "Darmstadtium ×40", "Darmstadtium ×40"),
                    new Said(StorageRing.EXOTIC_MATTER, 0, "Exotic Matter: Too much", "Exotische Materie: Zu viel"),
                    new Said(StorageRing.TUNGSTEN, 1, "Band 7/8", "Band 7/8"), new Said(StorageRing.TUNGSTEN, 8, "weakest: Steel ×3", "schwächster: Stahl ×3"))) {
                StoreRigs.Store[] rig = new StoreRigs.Store[1];
                sequence.thenExecute(() -> {
                            clear(helper);
                            rig[0] = kept.stand(helper, CORNER, 3, said.ring());
                            if (said.gap() > 0) {
                                helper.setBlock(rig[0].band().getFirst(), said.gap() == 1 ? ModBlocks.FLUX_GLASS.get() : ModBlocks.STORAGE_RINGS.get(StorageRing.STEEL).get());
                            }
                        })
                        .thenExecuteAfter(STANDS, () -> {
                            StoreBlockEntity store = rig[0].at(StoreBlockEntity.class);
                            LogicPadTests.rightClick(helper, player, rig[0].controllerPos(), false);
                            StoreMenu<?> window = (StoreMenu<?>) player.containerMenu;
                            window.broadcastChanges();
                            CompoundTag told = new CompoundTag();
                            MachineSummary.tell(told, store);
                            for (String language : List.of("en_us", "de_de")) {
                                String wanted = language.equals("en_us") ? said.english() : said.german();
                                List<String> texts = NumberTests.readIn(language, () -> {
                                    List<String> all = new ArrayList<>(window.storeLines().stream()
                                            .map(line -> line.fit(form -> TextWidth.width(form.getString())).getString()).toList());
                                    all.add("JADE");
                                    all.addAll(MachineSummary.lines(told).stream().map(line -> line.text().getString()).toList());
                                    all.add("TIPS");
                                    all.addAll(window.togetherTooltip().stream().map(Component::getString).toList());
                                    return all;
                                });
                                int jade = texts.indexOf("JADE");
                                helper.assertTrue(texts.subList(0, jade).stream().anyMatch(text -> text.contains(wanted)), "the window of a " + kept + " says " + wanted + ", not " + texts);
                                helper.assertTrue(texts.subList(jade, texts.indexOf("TIPS")).stream().anyMatch(text -> text.contains(wanted)), "Jade says it too: " + texts);
                                helper.assertTrue(texts.stream().noneMatch(text -> text.contains("1,000,000") || text.contains("1.000.000") || text.contains("×1M")),
                                        "nothing writes the last ring's factor as a number: " + texts);
                            }
                            player.closeContainer();
                        });
            }
        }
        sequence.thenSucceed();
    }

    /**
     * The calculator's page of a store: every grade is a step of its ring row, the blocks it lists are a whole band of it, and its other
     * tab says what the store holds. Mutation: {@code blockAt} without the ring.
     */
    @GameTest(template = ARENA)
    public static void theCalculatorListsAWholeBandAndSaysWhatTheStoreHolds(GameTestHelper helper) {
        int stores = 0;
        for (MultiblockPlan plan : MultiblockPlan.all()) {
            if (!plan.hasRings()) {
                continue;
            }
            stores++;
            String name = plan.block().getName().getString();
            MultiblockPlan at = plan.copy();
            while (at.canStep(Extent.WIDTH, -1)) {
                at.step(Extent.WIDTH, -1);
            }
            int glass = at.blocks().getOrDefault(ModBlocks.FLUX_GLASS.asItem(), 0);
            List<String> held = new ArrayList<>();
            while (true) {
                if (at.ring() != null) {
                    helper.assertValueEqual(at.blocks().getOrDefault(ModBlocks.STORAGE_RINGS.get(at.ring()).asItem(), 0), 8, "rings on the page of a " + name + " with " + at.ring());
                    helper.assertValueEqual(at.blocks().getOrDefault(ModBlocks.FLUX_GLASS.asItem(), 0), glass - 8, "Flux Glass on it");
                }
                held.add(at.rooms().getFirst().shortly().getString());
                if (!at.canChangeRing(1)) {
                    break;
                }
                at.changeRing(1);
            }
            assertRing(at.ring(), StorageRing.EXOTIC_MATTER, "the last step of the ring row of a " + name);
            helper.assertValueEqual(held.stream().distinct().count(), 5L, "different amounts a " + name + " holds over its five steps: " + held);
        }
        helper.assertValueEqual(stores, 3, "stores with a ring row in the calculator");
        helper.succeed();
    }

    // ------------------------------------------------------------------ the rig

    /** Which grade counts, {@code null} for none: the game's own comparison ends the server over a null. */
    private static void assertRing(StorageRing got, StorageRing wanted, String what) {
        if (got != wanted) {
            throw new GameTestAssertException(what + " is " + got + " and not " + wanted);
        }
    }

    private static void clear(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(CORNER, new BlockPos(8, 8, 8))) {
            helper.setBlock(pos, Blocks.AIR);
        }
        Plot.all(helper, net.minecraft.world.entity.item.ItemEntity.class).forEach(net.minecraft.world.entity.Entity::discard);
    }

    /** The side of a wall's block that looks out of the store. */
    private static Direction outward(StoreRigs.Store rig, BlockPos pos) {
        BlockPos in = pos.subtract(rig.corner());
        int last = rig.size() - 1;
        return in.getY() == last ? Direction.UP : in.getZ() == 0 ? Direction.NORTH : in.getZ() == last ? Direction.SOUTH : in.getX() == 0 ? Direction.WEST
                : in.getX() == last ? Direction.EAST : Direction.DOWN;
    }

    private static Component missing(int rings, StorageRing ring) {
        return Component.literal("Band: " + rings + " × " + (ring == StorageRing.STEEL ? "Steel" : "Tungsten") + " Storage Ring missing");
    }

    private static int rings(ServerPlayer player, StorageRing ring) {
        return player.getInventory().countItem(ModBlocks.STORAGE_RINGS.get(ring).asItem());
    }

    /** What is in a store in all: in a vault the sealed part too, and what its crystals kept for want of room. */
    private static long allIn(GameTestHelper helper, Kept kept, StoreRigs.Store rig) {
        return kept.held(rig) + (kept == Kept.VAULT ? rig.vault().sealed() + VaultChargeTests.inRacks(helper, rig) : 0);
    }

    /** Draws all a vault gives through its front. */
    private static long empty(StoreRigs.Store rig) {
        long out = 0;
        for (long went = 1; went > 0; out += went) {
            went = Kept.VAULT.take(rig, Integer.MAX_VALUE);
        }
        return out;
    }
}
