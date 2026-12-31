package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Set;
import java.util.TreeSet;

/** What a press in a machine's window does to the save of the machine. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class MachineButtonTests {
    private static final BlockPos AT = new BlockPos(2, 2, 2);
    /** Past the last button any of the windows has. */
    private static final int BUTTONS = MachineMenu.BUTTON_AUTO_START + 60;

    private MachineButtonTests() {
    }

    /**
     * A setting that a press changed is written with the chunk: one that nobody marked is what it was before after the next start of
     * the world. Every button of every machine's window, pressed on a chunk that was just written.
     */
    @GameTest(template = "platform")
    public static void whatAPressChangesIsWritten(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setPos(Vec3.atCenterOf(helper.absolutePos(AT.above())));
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        LevelChunk chunk = helper.getLevel().getChunkAt(helper.absolutePos(AT));
        Set<String> wrong = new TreeSet<>();
        int machines = 0;
        int changes = 0;
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            if (!(entry.get() instanceof MachineBlock)) {
                continue;
            }
            helper.setBlock(AT, entry.get());
            MachineBlockEntity machine = EnergyBalanceTests.at(helper, AT, MachineBlockEntity.class);
            if (machine instanceof MenuProvider provider && provider.createMenu(1, player.getInventory(), player) instanceof MachineMenu<?>) {
                machines++;
                for (int button = 0; button < BUTTONS; button++) {
                    AbstractContainerMenu window = provider.createMenu(1, player.getInventory(), player);
                    player.containerMenu = window;
                    CompoundTag before = machine.saveWithoutMetadata(registries);
                    chunk.setUnsaved(false);
                    window.clickMenuButton(player, button);
                    if (!machine.saveWithoutMetadata(registries).equals(before)) {
                        changes++;
                        if (!chunk.isUnsaved()) {
                            wrong.add(entry.getId().getPath() + " " + button);
                        }
                    }
                    player.containerMenu = player.inventoryMenu;
                }
            }
            helper.setBlock(AT, Blocks.AIR);
        }
        chunk.setUnsaved(true);
        helper.assertTrue(machines > 20 && changes > 200, "the rig: windows with buttons, " + machines + ", and presses that change what is saved, " + changes);
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " presses change what is saved and nobody marks the chunk: " + wrong);
        helper.succeed();
    }
}
