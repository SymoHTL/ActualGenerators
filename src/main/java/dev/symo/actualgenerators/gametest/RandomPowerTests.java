package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.item.FluxCouplerItem;
import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.item.gear.GearPower;
import dev.symo.actualgenerators.machine.IoMode;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.RelativeSide;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.CrystalChargerBlockEntity;
import dev.symo.actualgenerators.storage.SurgeBankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.math.BigInteger;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Blocks that hold FE side by side, with crystals, Couplers and tools, at random: faces and modes changed, crystals moved,
 * upgrades put in and taken out, FE carried by hand from face to face, blocks broken and loaded anew. FE is never made,
 * and none is lost but what a bank leaks and what a broken block held. And a machine that has come to rest has nothing
 * left to do: loaded anew it moves nothing that did not move before.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class RandomPowerTests {
    private static final String FIELD = "field";
    private static final int PLAY = 400;
    private static final int REST = 400;
    private static final int WATCH = 60;
    private static final int ROUND = PLAY + REST + 2 * WATCH;
    private static final int WIDE = 3;
    private static final int RIGS = 4;
    private static final int ROUNDS = 2 * RandomClickTests.ROUNDS;

    private RandomPowerTests() {
    }

    @GameTest(template = FIELD, batch = "random_power", timeoutTicks = 100_000_000)
    public static void feIsNeverMadeAndNoMachineSleepsBesideIt(GameTestHelper helper) {
        List<Rig> rigs = new ArrayList<>();
        ServerPlayer player = LogicPadTests.testPlayer(helper, "ag-power");
        for (int x = 0; x < RIGS; x++) {
            for (int z = 0; z < RIGS; z++) {
                rigs.add(new Rig(helper, player, new BlockPos(2 + x * (WIDE + 2), 2, 2 + z * (WIDE + 2)), x * RIGS + z));
            }
        }
        List<String> wrong = new ArrayList<>();
        int[] tick = {0};
        int[] moved = {0};
        int[] rested = {0};
        int[] over = {0};
        helper.startSequence().thenExecuteFor(ROUND * ROUNDS, () -> {
            int now = tick[0] % ROUND;
            Reload.once(helper.getLevel(), tick[0], ROUND * ROUNDS);
            int round = tick[0]++ / ROUND;
            if (now == PLAY / 2) {
                Reload.recipes(helper.getLevel());
            }
            for (Rig rig : rigs) {
                if (now == 0) {
                    rig.begin(round);
                } else if (rig.wrong == null) {
                    rig.tick(now);
                    if (rig.wrong != null) {
                        wrong.add(rig.wrong);
                    }
                }
                if (now == ROUND - 1) {
                    moved[0] += rig.moved;
                    rested[0] += rig.atRest ? 1 : 0;
                    over[0] += rig.over;
                }
            }
        }).thenExecute(() -> {
            rigs.forEach(Rig::clear);
            int played = ROUNDS * rigs.size();
            ActualGenerators.LOGGER.info("[random] power: {} rigs played, {} ticks with FE moving, {} came to rest, {} went wrong",
                    played, moved[0], rested[0], wrong.size());
            wrong.forEach(line -> ActualGenerators.LOGGER.info("[random] {}", line));
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " rigs went wrong, each in the log as [random]; the first: "
                    + (wrong.isEmpty() ? "" : wrong.getFirst().substring(0, Math.min(500, wrong.getFirst().length()))));
            helper.assertTrue(ConfigAtItsEdge.inUse() || moved[0] > 20 * played, "FE moves: " + moved[0] + " ticks in " + played);
            helper.assertTrue(ConfigAtItsEdge.inUse() || rested[0] * 3 > played, "rigs come to rest: " + rested[0] + " of " + played);
            helper.assertTrue(ConfigAtItsEdge.inUse() || over[0] * 4 > played, "upgrades come out of full machines: " + over[0] + " times in " + played);
        }).thenSucceed();
    }

    /** Turns a machine's redstone to any of its three: no signal reaches a rig, so one of them holds it. */
    static RedstoneMode hold(RandomSource random, MachineBlockEntity machine) {
        machine.setRedstoneMode(RedstoneMode.values()[random.nextInt(RedstoneMode.values().length)]);
        return machine.redstoneMode();
    }

    private static final class Rig {
        private final GameTestHelper helper;
        private final ServerLevel level;
        private final ServerPlayer player;
        private final BlockPos corner;
        private final int number;
        private final List<BlockPos> places = new ArrayList<>();
        private final List<ItemStack> bag = new ArrayList<>();
        private final Deque<String> last = new ArrayDeque<>();
        private RandomSource random = RandomSource.create();
        /** What another mod's time wand does, by a random of its own. */
        private RandomSource hurry = RandomSource.create();
        private long seed;
        /** FE that is in nobody's block or crystal: carried by hand from one to the other. */
        private long purse;
        /** Exact, and no long: a config at its edge fills several machines with the most a long can say, and a tick may leak two of them. */
        private BigInteger all = BigInteger.ZERO;
        private long worked;
        /** Which machine holds how much, but for the banks: at rest it is every one's the same on every tick. */
        private List<Long> lay = List.of();
        private List<String> looked = List.of();
        private long stood;
        private BigInteger mayLeak;
        private BigInteger mostBefore;
        private int moved;
        /** How often an upgrade that came out left more FE in a machine than it holds without. */
        private int over;
        private boolean atRest;
        private String wrong;

        Rig(GameTestHelper helper, ServerPlayer player, BlockPos corner, int number) {
            this.helper = helper;
            this.level = helper.getLevel();
            this.player = player;
            this.corner = helper.absolutePos(corner);
            this.number = number;
            BlockPos end = helper.absolutePos(corner.offset(WIDE - 1, 1, WIDE - 1));
            BlockPos.betweenClosed(this.corner, end).forEach(at -> places.add(at.immutable()));
        }

        private void clear() {
            for (BlockPos at : places) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
            floor().forEach(ItemEntity::discard);
        }

        private void begin(int round) {
            clear();
            bag.clear();
            last.clear();
            wrong = null;
            moved = 0;
            over = 0;
            atRest = false;
            purse = 0;
            mayLeak = BigInteger.ZERO;
            mostBefore = BigInteger.ZERO;
            seed = round * 7919L + number * 104_729L;
            random = RandomSource.create(seed);
            hurry = RandomSource.create(seed + 1);
            random.nextInt();
            for (BlockPos at : places) {
                if (random.nextInt(4) != 0) {
                    lay(at);
                }
            }
            var crystals = ModItems.fluxCrystals();
            for (int kinds = 4; kinds > 0; kinds--) {
                ItemStack crystal = new ItemStack(crystals.get(random.nextInt(crystals.size())).get(), 1 + random.nextInt(random.nextBoolean() ? 1 : 24));
                long most = FluxCrystalItem.capacity(crystal);
                FluxCrystalItem.setEnergy(crystal, random.nextInt(3) == 0 ? 0 : random.nextInt(3) == 0 ? random.nextInt(50) : (long) (random.nextDouble() * most));
                bag.add(crystal);
            }
            bag.add(ModItems.FLUX_COUPLER.toStack());
            bag.add(ModItems.TUNING_DRILL.toStack());
            bag.add(ModItems.ARC_CHESTPLATE.toStack());
            bag.add(ModItems.ENERGY_UPGRADE.toStack(24));
            bag.add(ModItems.DIAMOND_TIER_UPGRADE.toStack(4));
            all = total();
            // It starts with full banks, and a config at its edge lets them leak in the first tick.
            mostBefore = share();
            stood = lies();
        }

        private void tick(int now) {
            sweep();
            // What the rig's own hand has done since is looked at below, so this is what went by itself.
            moved += check("tick " + now, leak()) ? 1 : 0;
            if (wrong != null) {
                return;
            }
            if (now < PLAY) {
                if (random.nextInt(3) == 0) {
                    String what = act();
                    last.addLast(now + " " + what);
                    if (last.size() > 10) {
                        last.removeFirst();
                    }
                    sweep();
                    check("tick " + now + ", at once", BigInteger.ZERO);
                    // What the hand has just put in may be gone by the next look.
                    mostBefore = ConfigAtItsEdge.inUse() ? mostBefore.max(share()) : mostBefore;
                }
                for (BlockPos at : now % WindowSays.EVERY == 0 ? places : List.<BlockPos>of()) {
                    if (WindowSays.wrong(level, at) instanceof String says) {
                        fail("tick " + now + ", the window of the " + named(at) + ": " + says);
                    }
                }
                int times = Hurried.timesNow(hurry);
                BlockPos at = places.get(hurry.nextInt(places.size()));
                Hurried.tick(level, at, times, () -> {
                    sweep();
                    check("tick " + now + ", the " + named(at) + " hurried " + times + " times", mayLeak);
                });
            } else if (now == PLAY + REST - 1) {
                worked = work();
                lay = inEach();
                // Banks as large as a config allows level out for minutes, which looks like rest on every tick.
                atRest = !ConfigAtItsEdge.inUse();
            } else if (now >= PLAY + REST && now < PLAY + REST + WATCH - 1) {
                // On every tick: FE that goes round in a ring of open faces looks the same every tenth. And of every machine for itself: a
                // charger's crystals that empty through a bank into an injector leave the sum as it is on every tick.
                atRest &= work() == worked && inEach().equals(lay);
            } else if (now == PLAY + REST + WATCH - 1) {
                looked = looks();
                atRest &= !goesRound();
                for (BlockPos at : places) {
                    if (level.getBlockEntity(at) != null) {
                        reload(at);
                    }
                }
            } else if (now == ROUND - 1 && atRest && work() != worked) {
                List<String> now_ = looks();
                List<String> other = new ArrayList<>();
                for (int i = 0; i < now_.size(); i++) {
                    if (!now_.get(i).equals(looked.get(i))) {
                        other.add(looked.get(i) + " -> " + now_.get(i));
                    }
                }
                fail("at rest, and loaded anew it goes on: " + worked + " -> " + work() + " FE in crystals and machines that are no bank: " + other);
            }
        }

        /**
         * What the banks may have lost since the last look. Each loses its share once a second at most, and may be in use again
         * before the tick is over, so it is their word on neither side of it: what they may lose grows by a twentieth of
         * that a tick, to no more than all of them three times over: what one has leaked from may be the next one's at once.
         */
        private BigInteger leak() {
            BigInteger most = share();
            BigInteger whole = most.max(mostBefore);
            mostBefore = most;
            // A config may let a bank leak a whole second's share the tick after it was used.
            BigInteger threeTimes = whole.multiply(BigInteger.valueOf(3));
            mayLeak = ConfigAtItsEdge.inUse() ? threeTimes : threeTimes.min(mayLeak.add(whole.divide(BigInteger.valueOf(20))).add(BigInteger.ONE));
            return mayLeak;
        }

        /**
         * What the banks would lose at once of what they hold. A config at its edge has a machine push all it holds into a bank and the bank
         * leak it whole, in one tick between two looks: there what any machine holds counts.
         */
        private BigInteger share() {
            int permille = ServerConfig.SURGE_BANK_LEAK_PERMILLE.get();
            BigInteger most = BigInteger.ZERO;
            for (BlockPos at : places) {
                if (permille > 0 && level.getBlockEntity(at) instanceof MachineBlockEntity machine
                        && (machine instanceof SurgeBankBlockEntity || ConfigAtItsEdge.inUse())) {
                    most = most.add(BigInteger.valueOf(machine.energyStorage().stored() / 1000 * permille)).add(BigInteger.valueOf(permille));
                }
            }
            return most;
        }

        /**
         * Whether FE could go round here for good: in a ring of open faces, or out of a full block into a bank that leaks. Or whether it
         * is still on its way from bank to bank: a row of them that empties through a charger's open face into the next bank leaves that
         * charger's crystals as they are on every tick, and which of the two gets it is a matter of who comes first, after a load too.
         */
        private boolean goesRound() {
            int many = places.size();
            int[] pool = new int[many];
            boolean[][] flows = new boolean[many][many];
            for (int i = 0; i < many; i++) {
                pool[i] = i;
            }
            for (int pass = 0; pass < 2; pass++) {
                for (int one = 0; one < many; one++) {
                    for (Direction side : Direction.values()) {
                        int other = places.indexOf(places.get(one).relative(side));
                        if (other < 0 || !(level.getBlockEntity(places.get(one)) instanceof MachineBlockEntity from)
                                || !(level.getBlockEntity(places.get(other)) instanceof MachineBlockEntity to)) {
                            continue;
                        }
                        IoMode out = from.sideConfig().get(TransferKind.ENERGY, from.getBlockState().getValue(MachineBlock.FACING), side);
                        IoMode in = to.sideConfig().get(TransferKind.ENERGY, to.getBlockState().getValue(MachineBlock.FACING), side.getOpposite());
                        boolean pooled = from instanceof SurgeBankBlockEntity && to instanceof SurgeBankBlockEntity && out.isActive() && in.isActive() && (out.isWorked() || in.isWorked());
                        if (pass == 0 && pooled) {
                            int gone = pool[one];
                            for (int i = 0; i < many; i++) {
                                pool[i] = pool[i] == gone ? pool[other] : pool[i];
                            }
                        } else if (pass == 1 && !pooled && (from.sideConfig().autoPush(TransferKind.ENERGY) && out.pushes() && in.canInput()
                                || to.sideConfig().autoPull(TransferKind.ENERGY) && in.pulls() && out.canOutput())) {
                            flows[pool[one]][pool[other]] = true;
                            if (to instanceof SurgeBankBlockEntity && from.energyStorage().stored() > 0) {
                                return true;
                            }
                        }
                    }
                }
            }
            for (int by = 0; by < many; by++) {
                for (int from = 0; from < many; from++) {
                    for (int to = 0; to < many; to++) {
                        flows[from][to] |= flows[from][by] && flows[by][to];
                    }
                }
            }
            for (int i = 0; i < many; i++) {
                if (flows[i][i]) {
                    return true;
                }
                if (level.getBlockEntity(places.get(i)) instanceof SurgeBankBlockEntity bank && bank.energyStorage().stored() > 0) {
                    for (int to = 0; to < many; to++) {
                        if (flows[pool[i]][to] && level.getBlockEntity(places.get(to)) instanceof SurgeBankBlockEntity) {
                            return true;
                        }
                    }
                }
            }
            return false;
        }

        /** Fails the rig when FE was made or lost; true when some of it lies elsewhere than at the last look. */
        private boolean check(String when, BigInteger mayFall) {
            BigInteger now = total();
            BigInteger gone = all.subtract(now);
            if (gone.signum() < 0 || gone.compareTo(mayFall) > 0) {
                fail(when + ": there were " + all + " FE and there are " + now + ", with at most " + mayFall + " to leak");
            }
            mayLeak = mayLeak.subtract(gone);
            all = now;
            long there = lies();
            boolean went = there != stood;
            stood = there;
            return went;
        }

        /** One number for how much of it lies in which machine. */
        private long lies() {
            long there = 0;
            for (BlockPos at : places) {
                there = 31 * there + (level.getBlockEntity(at) instanceof MachineBlockEntity machine ? machine.energyStorage().stored() + inCrystals(machine).longValue() : 0L);
            }
            return there;
        }

        // -------------------------------------------------------------- what is done

        private String act() {
            BlockPos at = places.get(random.nextInt(places.size()));
            MachineBlockEntity machine = level.getBlockEntity(at) instanceof MachineBlockEntity there ? there : null;
            int chance = random.nextInt(100);
            if (chance < 25) {
                return crystals();
            }
            if (chance < 40) {
                return carry();
            }
            if (chance < 55) {
                return gear();
            }
            if (machine == null) {
                lay(at);
                return "lays " + named(at);
            }
            if (chance < 72) {
                RelativeSide side = RelativeSide.values()[random.nextInt(RelativeSide.values().length)];
                IoMode mode = IoMode.values()[random.nextInt(IoMode.values().length)];
                machine.sideConfig().set(TransferKind.ENERGY, side, mode);
                machine.invalidateCapabilitiesOnSideChange();
                return named(at) + " " + side + " " + mode;
            }
            if (chance < 80) {
                boolean push = random.nextBoolean();
                boolean on = random.nextInt(4) != 0;
                machine.sideConfig().setAuto(TransferKind.ENERGY, push, on);
                machine.wake();
                machine.requestAutoIo();
                machine.setChanged();
                return named(at) + (push ? " pushes " : " pulls ") + on;
            }
            if (chance < 87) {
                ItemStackHandler slots = random.nextInt(4) == 0 ? machine.tierSlot() : machine.upgradeInventory();
                if (random.nextBoolean()) {
                    ItemStack out = slots.extractItem(0, 1 + random.nextInt(8), false);
                    give(out);
                    over += machine.energyStorage().stored() > machine.energyStorage().capacity() ? 1 : 0;
                } else {
                    put(slots, 0, 1 + random.nextInt(8));
                }
                return "upgrades " + named(at) + " to " + machine.energyStorage().capacity();
            }
            if (chance < 89) {
                return "holds " + named(at) + ": " + hold(random, machine);
            }
            if (chance < 92 && machine instanceof CrystalChargerBlockEntity charger) {
                charger.toggleMode();
                return "turns " + named(at) + " round to " + (charger.isDischarging() ? "empty" : "fill");
            }
            if (chance < 97) {
                reload(at);
                return "loads " + named(at) + " anew";
            }
            String what = "breaks " + named(at);
            long held = machine.energyStorage().stored();
            level.destroyBlock(at, true);
            // What was in its buffer goes with it.
            all = all.subtract(BigInteger.valueOf(held));
            return what;
        }

        private void lay(BlockPos at) {
            Block block = switch (random.nextInt(8)) {
                case 0, 1, 2 -> ModBlocks.SURGE_BANK.get();
                case 3, 4, 5 -> ModBlocks.CRYSTAL_CHARGER.get();
                case 6 -> ModBlocks.ENERGY_INJECTOR.get();
                default -> ModBlocks.RESONANCE_CRUSHER.get();
            };
            level.setBlock(at, block.defaultBlockState().setValue(MachineBlock.FACING, Direction.Plane.HORIZONTAL.getRandomDirection(random)), Block.UPDATE_ALL);
            if (random.nextInt(3) == 0 && level.getBlockEntity(at) instanceof MachineBlockEntity machine) {
                // Full, and with upgrades somebody can take out of it: two full ones side by side hardly ever came about by play.
                machine.upgradeInventory().insertItem(UpgradeType.ENERGY.ordinal(), ModItems.ENERGY_UPGRADE.toStack(1 + random.nextInt(8)), false);
                all = all.add(BigInteger.valueOf(machine.energyStorage().generate(machine.energyStorage().room())));
            }
        }

        /** Crystals between the bag and a charger's slots. */
        private String crystals() {
            List<BlockPos> chargers = places.stream().filter(at -> level.getBlockEntity(at) instanceof CrystalChargerBlockEntity).toList();
            if (chargers.isEmpty()) {
                return "no charger";
            }
            BlockPos at = chargers.get(random.nextInt(chargers.size()));
            CrystalChargerBlockEntity charger = (CrystalChargerBlockEntity) level.getBlockEntity(at);
            if (random.nextInt(3) == 0) {
                ItemStack out = (random.nextInt(4) == 0 ? charger.inputHandler() : charger.outputHandler()).extractItem(0, 1 + random.nextInt(32), false);
                give(out);
                return "takes " + out + " out of " + short_(at);
            }
            return "puts " + put(charger.inputHandler(), 0, 1 + random.nextInt(32)) + " into " + short_(at);
        }

        /** FE by hand: out of one face, into another, or into a crystal and out of it. */
        private String carry() {
            IEnergyStorage door = door();
            if (door == null) {
                return "no door";
            }
            int many = random.nextInt(4) == 0 ? Integer.MAX_VALUE : random.nextInt(5_000_000);
            if (purse > 0 && random.nextInt(3) != 0) {
                int took = door.receiveEnergy((int) Math.min(purse, many), false);
                purse -= took;
                return "gives " + took;
            }
            int got = door.extractEnergy(many, false);
            purse += got;
            return "takes " + got;
        }

        private IEnergyStorage door() {
            if (random.nextInt(3) == 0) {
                ItemStack item = bag.get(random.nextInt(bag.size()));
                return item.getCapability(Capabilities.EnergyStorage.ITEM);
            }
            Direction side = random.nextInt(7) == 0 ? null : Direction.getRandom(random);
            return level.getCapability(Capabilities.EnergyStorage.BLOCK, places.get(random.nextInt(places.size())), side);
        }

        /** The Coupler and what it charges: crystals in and out of them, a pass, a tool that pays for something. */
        private String gear() {
            List<ItemStack> holders = bag.stream().filter(stack -> stack.has(ModDataComponents.SLOTS.get()) || stack.is(ModItems.FLUX_COUPLER.get())
                    || stack.is(ModItems.TUNING_DRILL.get()) || stack.is(ModItems.ARC_CHESTPLATE.get())).toList();
            ItemStack holder = holders.get(random.nextInt(holders.size()));
            boolean coupler = holder.is(ModItems.FLUX_COUPLER.get());
            int chance = random.nextInt(10);
            if (coupler && chance < 5) {
                FluxCouplerItem.run(holder, bag.stream().filter(stack -> stack != holder && !(stack.getItem() instanceof FluxCrystalItem)
                        && stack.getCount() == 1 && stack.getCapability(Capabilities.EnergyStorage.ITEM) != null).toList());
                return "the Coupler hands out";
            }
            if (!coupler && chance < 3) {
                long paid = GearPower.pay(player, holder, random.nextInt(100_000));
                all = all.subtract(BigInteger.valueOf(paid));
                return holder + " pays " + paid;
            }
            IItemHandlerModifiable slots = coupler ? FluxCouplerItem.slots(holder) : GearPower.slots(holder);
            if (chance < 8) {
                int slot = coupler ? random.nextInt(FluxCouplerItem.SLOT_COUNT) : GearPower.SLOT_CRYSTAL;
                ItemStack out = slots.extractItem(slot, 1 + random.nextInt(8), false);
                give(out);
                return "takes " + out + " out of " + holder;
            }
            int slot = coupler ? FluxCouplerItem.SLOT_INPUT : GearPower.SLOT_CRYSTAL;
            int most = coupler ? 1 + random.nextInt(8) : slots.getStackInSlot(slot).isEmpty() ? 1 : 0;
            return "puts " + (most == 0 ? "nothing" : put(slots, slot, most)) + " into " + holder;
        }

        private void give(ItemStack stack) {
            if (!stack.isEmpty()) {
                bag.add(stack.copy());
            }
        }

        /** A stack out of the bag that is a crystal or an upgrade, as many as fit. */
        private String put(net.neoforged.neoforge.items.IItemHandler into, int slot, int most) {
            List<ItemStack> fits = bag.stream().filter(stack -> stack.getItem() instanceof FluxCrystalItem || stack.is(ModItems.ENERGY_UPGRADE.get())
                    || stack.is(ModItems.DIAMOND_TIER_UPGRADE.get())).filter(stack -> !(into instanceof IItemHandlerModifiable) || into.isItemValid(slot, stack))
                    .filter(stack -> stack.getItem() instanceof FluxCrystalItem || !(into instanceof net.neoforged.neoforge.items.ComponentItemHandler)).toList();
            if (fits.isEmpty()) {
                return "nothing";
            }
            ItemStack chosen = fits.get(random.nextInt(fits.size()));
            ItemStack in = chosen.split(Math.min(most, chosen.getCount()));
            String shown = in + " with " + FluxCrystalItem.energyOf(in);
            give(into.insertItem(slot, in, false));
            bag.removeIf(ItemStack::isEmpty);
            return shown;
        }

        private void reload(BlockPos at) {
            var registries = level.registryAccess();
            var saved = level.getBlockEntity(at).saveWithFullMetadata(registries);
            level.removeBlockEntity(at);
            level.setBlockEntity(BlockEntity.loadStatic(at, level.getBlockState(at), saved, registries));
            level.invalidateCapabilities(new ChunkPos(at));
        }

        private List<ItemEntity> floor() {
            return level.getEntitiesOfClass(ItemEntity.class, AABB.encapsulatingFullBlocks(places.getFirst(), places.getLast()).inflate(1));
        }

        private void sweep() {
            for (ItemEntity dropped : floor()) {
                give(dropped.getItem());
                dropped.discard();
            }
        }

        // -------------------------------------------------------------- what there is

        private BigInteger total() {
            BigInteger fe = BigInteger.valueOf(purse);
            for (ItemStack stack : bag) {
                fe = fe.add(in(stack));
            }
            for (BlockPos at : places) {
                if (level.getBlockEntity(at) instanceof MachineBlockEntity machine) {
                    fe = fe.add(BigInteger.valueOf(machine.energyStorage().stored())).add(inCrystals(machine));
                }
            }
            return fe;
        }

        private static BigInteger inCrystals(MachineBlockEntity machine) {
            return machine instanceof CrystalChargerBlockEntity charger
                    ? in(charger.inputHandler().getStackInSlot(0)).add(in(charger.outputHandler().getStackInSlot(0))).add(in(charger.processing()))
                    : BigInteger.ZERO;
        }

        /** FE in all that no bank holds: what a machine at rest would go on with. */
        private long work() {
            long fe = 0;
            for (BlockPos at : places) {
                if (level.getBlockEntity(at) instanceof MachineBlockEntity machine && !(machine instanceof SurgeBankBlockEntity)) {
                    fe += machine.energyStorage().stored() + inCrystals(machine).longValue();
                }
            }
            return fe;
        }

        /** The same for each of them. */
        private List<Long> inEach() {
            List<Long> each = new ArrayList<>();
            for (BlockPos at : places) {
                each.add(level.getBlockEntity(at) instanceof MachineBlockEntity machine && !(machine instanceof SurgeBankBlockEntity)
                        ? machine.energyStorage().stored() + inCrystals(machine).longValue() : 0L);
            }
            return each;
        }

        private static BigInteger in(ItemStack stack) {
            BigInteger fe = BigInteger.valueOf(FluxCrystalItem.energyOf(stack));
            for (ItemStack inside : stack.getOrDefault(ModDataComponents.SLOTS.get(), ItemContainerContents.EMPTY).nonEmptyItems()) {
                fe = fe.add(in(inside));
            }
            return fe.multiply(BigInteger.valueOf(stack.getCount()));
        }

        private void fail(String what) {
            if (wrong == null) {
                wrong = "power, seed " + seed + ", " + what + "; the last: " + String.join(" | ", last) + "; there is " + String.join("; ", looks());
            }
        }

        /** Every block with what it holds, how its faces stand in the world and what it says. */
        private List<String> looks() {
            List<String> there = new ArrayList<>();
            for (BlockPos at : places) {
                if (level.getBlockEntity(at) instanceof MachineBlockEntity machine) {
                    Direction facing = level.getBlockState(at).getValue(MachineBlock.FACING);
                    StringBuilder look = new StringBuilder(named(at)).append(' ').append(machine.energyStorage().stored()).append('/')
                            .append(machine.energyStorage().capacity());
                    for (Direction side : Direction.values()) {
                        look.append(' ').append(side.getName().charAt(0)).append(machine.sideConfig().get(TransferKind.ENERGY, facing, side).ordinal());
                    }
                    look.append(machine.sideConfig().autoPush(TransferKind.ENERGY) ? " pushes" : "")
                            .append(machine.sideConfig().autoPull(TransferKind.ENERGY) ? " pulls" : "").append(' ').append(machine.halt());
                    if (machine instanceof CrystalChargerBlockEntity charger) {
                        look.append(charger.isDischarging() ? " empties " : " fills ").append(charger.inputHandler().getStackInSlot(0))
                                .append(' ').append(charger.processing()).append(' ').append(charger.outputHandler().getStackInSlot(0));
                    }
                    there.add(look.toString());
                }
            }
            return there;
        }

        private String named(BlockPos at) {
            return BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).getPath() + " " + short_(at);
        }

        private String short_(BlockPos at) {
            return (at.getX() - corner.getX()) + "," + (at.getY() - corner.getY()) + "," + (at.getZ() - corner.getZ());
        }
    }
}
