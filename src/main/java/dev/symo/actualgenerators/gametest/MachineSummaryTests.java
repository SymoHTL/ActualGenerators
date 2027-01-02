package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.datagen.ModGameTestStructureProvider;
import dev.symo.actualgenerators.machine.BeamSpeed;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineConfigSnapshot;
import dev.symo.actualgenerators.machine.MachineEnergyStorage;
import dev.symo.actualgenerators.machine.MachineSummary;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity.Structure;
import dev.symo.actualgenerators.machine.multiblock.MultiblockPlan;
import dev.symo.actualgenerators.menu.FluxVaultMenu;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.processing.ParticleColliderBlockEntity;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/** What a look at a machine and its window say of it ({@link MachineSummary}, {@link MachineMenu}), against what the machine is. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class MachineSummaryTests {
    private static final String FIELD = ModGameTestStructureProvider.FIELD;
    private static final BlockPos CORNER = new BlockPos(1, 1, 1);

    private MachineSummaryTests() {
    }

    /** What does no work of its own: it holds something and hands it on, whatever redstone says. A black hole is held or it is loose. */
    private static final Set<String> ONLY_HOLDS = Set.of("containment_cell", "depot", "energy_injector", "flux_vault", "stratum_tank", "surge_bank");

    /**
     * A block without work has no redstone button, so nobody sees or changes what stands there: a Config Card brings no
     * mode to one and takes none from it, and leaves the next machine's own mode as it was. Every block of ours, hatches too.
     */
    @GameTest(template = FIELD)
    public static void aConfigCardCarriesNoRedstoneModeOfABlockWithoutWork(GameTestHelper helper) {
        BlockPos beside = CORNER.offset(3, 0, 0);
        helper.setBlock(beside, ModBlocks.HARVESTER.get());
        if (!(helper.getBlockEntity(beside) instanceof MachineBlockEntity harvester)) {
            throw new GameTestAssertException("the rig: no Harvester stands");
        }
        List<String> wrong = new ArrayList<>();
        int[] asked = new int[2];
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            BlockState state = entry.get().defaultBlockState();
            if (!state.hasBlockEntity()) {
                continue;
            }
            helper.setBlock(CORNER, state);
            if (helper.getBlockEntity(CORNER) instanceof MachineBlockEntity machine) {
                asked[machine.heedsRedstone() ? 1 : 0]++;
                String name = entry.getId().getPath();
                RedstoneMode fresh = machine.redstoneMode();
                harvester.setRedstoneMode(RedstoneMode.WITH_SIGNAL);
                MachineConfigSnapshot.copyOf(harvester).applyTo(machine);
                RedstoneMode pasted = machine.heedsRedstone() ? RedstoneMode.WITH_SIGNAL : fresh;
                if (machine.redstoneMode() != pasted) {
                    wrong.add(name + " holds " + machine.redstoneMode() + " after a Harvester's card, not " + pasted);
                }
                // As a world from before may hold it.
                machine.setRedstoneMode(RedstoneMode.WITH_SIGNAL);
                harvester.setRedstoneMode(RedstoneMode.WITHOUT_SIGNAL);
                MachineConfigSnapshot.copyOf(machine).applyTo(harvester);
                RedstoneMode carried = machine.heedsRedstone() ? RedstoneMode.WITH_SIGNAL : RedstoneMode.WITHOUT_SIGNAL;
                if (harvester.redstoneMode() != carried) {
                    wrong.add("the Harvester holds " + harvester.redstoneMode() + " after the card of " + name + ", not " + carried);
                }
            }
            helper.setBlock(CORNER, Blocks.AIR);
        }
        helper.assertTrue(asked[0] >= 10 && asked[1] >= 15, "blocks asked, without and with work: " + asked[0] + " and " + asked[1]);
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + String.join("; ", wrong.stream().limit(6).toList()));
        helper.succeed();
    }

    /**
     * Vaults once showed an overclock in Jade. Every machine of ours, and every multiblock before
     * and once it stands:
     * neither the lines a look at it gives nor its window show a thing it can not have. The ramp is
     * there exactly for what warms up or takes overclock upgrades, how far it is and how many at a
     * time for what works something off, an energy bar for what holds FE, the upgrade tab for what
     * takes an upgrade or a tier, and faces to set where something moves through them. A block added
     * later is in this walk.
     */
    @GameTest(template = FIELD, timeoutTicks = 1200)
    public static void nothingIsSaidOfAMachineItCanNotHave(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        List<String> wrong = new ArrayList<>();
        int[] asked = {0};
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            BlockState state = entry.get().defaultBlockState();
            if (!state.hasBlockEntity()) {
                continue;
            }
            helper.setBlock(CORNER, state);
            if (helper.getBlockEntity(CORNER) instanceof MachineBlockEntity machine && !(machine instanceof HatchBlockEntity)) {
                asked[0]++;
                compare(entry.getId().getPath(), machine, player, wrong);
            }
            helper.setBlock(CORNER, Blocks.AIR);
        }
        int single = asked[0];
        helper.assertTrue(single >= 25, "machines of ours asked, only " + single);

        GameTestSequence sequence = helper.startSequence();
        List<MultiblockPlan> plans = MultiblockPlan.standing();
        for (MultiblockPlan each : plans) {
            MultiblockPlan plan = each.sizes().getFirst();
            Structure box = plan.box();
            BlockPos at = CORNER.subtract(box.min());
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
                        MultiblockControllerBlockEntity standing = EnergyBalanceTests.at(helper, at, MultiblockControllerBlockEntity.class);
                        helper.assertTrue(standing.isFormed(), "the rig: " + plan.block() + " stands");
                        asked[0]++;
                        compare(plan.block().builtInRegistryHolder().key().location().getPath() + ", standing", standing, player, wrong);
                        for (BlockPos pos : BlockPos.betweenClosed(box.min(), box.max())) {
                            helper.setBlock(at.offset(pos), Blocks.AIR);
                        }
                    });
        }
        sequence.thenExecute(() -> {
            helper.assertValueEqual(asked[0], single + plans.size(), "machines asked, the standing ones with them");
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " things are said of machines that can not have them: " + wrong);
        }).thenSucceed();
    }

    /** A collider tells its particle's speed where every other machine tells its progress, at rest as well as on its way. */
    @GameTest(template = FIELD, timeoutTicks = 400)
    public static void aLookAtAColliderTellsItsParticlesSpeedAndNoProgress(GameTestHelper helper) {
        BlockPos controller = MultiblockRigs.plantController(CORNER, ChemicalRecipe.Kind.COLLIDING, 1);
        MultiblockRigs.PlantHatches hatches = MultiblockRigs.PlantHatches.of(CORNER, ChemicalRecipe.Kind.COLLIDING, 1);
        helper.startSequence()
                .thenExecute(() -> NewMachineTests.build(helper, CORNER, ChemicalRecipe.Kind.COLLIDING, 1, true))
                .thenExecuteAfter(3, () -> {
                    assertTellsTheSpeed(helper, NewMachineTests.ring(helper, controller), 0, 0, "a ring at rest");
                    NewMachineTests.put(helper, hatches.itemIn(), NewMachineTests.item("lead_ingot"), 1);
                    NewMachineTests.put(helper, hatches.itemIn(), NewMachineTests.item("nickel_ingot"), 1);
                })
                .thenExecuteFor(100, () -> NewMachineTests.power(helper, controller))
                .thenExecute(() -> {
                    ParticleColliderBlockEntity ring = NewMachineTests.ring(helper, controller);
                    int now = ring.particle().now();
                    helper.assertTrue(now > 10 && now < 103 && ring.progressFraction() > 0, "the rig: under way at " + now);
                    assertTellsTheSpeed(helper, ring, now, (int) Math.round(100 * ring.progressFraction()), "a ring under way");
                })
                .thenSucceed();
    }

    private static void assertTellsTheSpeed(GameTestHelper helper, ParticleColliderBlockEntity ring, int speed, int done, String what) {
        CompoundTag told = new CompoundTag();
        MachineSummary.tell(told, ring);
        List<MachineSummary.Line> lines = MachineSummary.lines(told);
        List<MachineSummary.Line> speeds = lines.stream().filter(line -> line.bar() == MachineSummary.Bar.SPEED).toList();
        helper.assertTrue(speeds.size() == 1 && speeds.getFirst().percent() == done && speeds.getFirst().text().equals(BeamSpeed.speedLine(speed)),
                what + " at " + speed + " with " + done + " % of its batch done tells of its speed " + speeds);
        helper.assertTrue(lines.stream().noneMatch(line -> line.bar() == MachineSummary.Bar.PROGRESS), what + " tells of a progress beside it: " + lines);
    }

    private static void compare(String name, MachineBlockEntity machine, Player player, List<String> wrong) {
        CompoundTag told = new CompoundTag();
        MachineSummary.tell(told, machine);
        List<String> lines = MachineSummary.lines(told).stream()
                .map(line -> line.text().getContents() instanceof TranslatableContents words ? words.getKey() : line.text().getString()).toList();
        MachineMenu<?> window = (MachineMenu<?>) ((MenuProvider) machine).createMenu(1, player.getInventory(), player);

        boolean ready = !(machine instanceof MultiblockControllerBlockEntity controller) || controller.isFormed();
        boolean ramps = ready && (machine.usesWarmupRamp() || machine.acceptsUpgrade(UpgradeType.OVERCLOCK));
        same(wrong, name, "a look tells of a ramp", says(lines, "jade.actualgenerators.overclock", "jade.actualgenerators.warmup"), ramps);
        same(wrong, name, "its window has a ramp", window.hasRamp(), ramps);

        // What works something off has the arrow in its window: the rest has nothing to be part of the way through.
        if (!window.hasProgressArrow()) {
            same(wrong, name, "a look tells how far it is", says(lines, "jade.actualgenerators.progress"), false);
            same(wrong, name, "a look tells how many it works at a time",
                    says(lines, "jade.actualgenerators.structure", "jade.actualgenerators.structure.one"), false);
        }

        MachineEnergyStorage buffer = MachineSummary.bufferOf(machine);
        boolean holds = buffer != null && buffer.capacity() > 0;
        // The Flux Vault has a bar of its own.
        if (ready) {
            same(wrong, name, "its window has an energy bar", window.hasEnergyBar() || window instanceof FluxVaultMenu, holds);
        }

        // A signal holds work. The Surge Bank's and the Energy Injector's buttons held nothing, and both said they were held.
        same(wrong, name, "its window has a redstone button", window.hasRedstoneButton(), !ONLY_HOLDS.contains(name.replace(", standing", "")));
        machine.setRedstoneMode(RedstoneMode.WITH_SIGNAL);
        machine.serverTick((ServerLevel) machine.getLevel(), machine.getBlockPos(), machine.getBlockState());
        same(wrong, name, "it says that a signal holds it", machine.halt() == Halt.REDSTONE, window.hasRedstoneButton());
        machine.setRedstoneMode(RedstoneMode.ALWAYS);

        boolean fitted = ready && (machine.acceptsTier() || Stream.of(UpgradeType.values()).anyMatch(machine::acceptsUpgrade));
        same(wrong, name, "its window has the upgrade tab", window.hasUpgradeTab(), fitted);
    }

    private static boolean says(List<String> lines, String... keys) {
        return Stream.of(keys).anyMatch(lines::contains);
    }

    private static void same(List<String> wrong, String name, String what, boolean said, boolean is) {
        if (said != is) {
            wrong.add(name + (said ? ": " + what + " and there is none" : ": not that " + what + ", and there is one"));
        }
    }
}
