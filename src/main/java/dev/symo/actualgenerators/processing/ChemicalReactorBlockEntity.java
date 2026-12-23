package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.machine.EnergyTier;
import dev.symo.actualgenerators.menu.ChemicalPlantMenu;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Chemical Reactor (Symo's call 2 A): a cube {@code 2N+1} every way, casing along its twelve
 * edges and Reactor Glass in the six faces, seen through since 2026-12-23. The lot is the interior, 1, 27 and
 * 125. Polymer out of ethylene, Corium out of sludge, circuit boards
 * ({@code actualgenerators:reacting}).
 */
public class ChemicalReactorBlockEntity extends ChemicalPlantBlockEntity {

    public ChemicalReactorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CHEMICAL_REACTOR.get(), pos, state,
                () -> ServerConfig.valueOr(ServerConfig.REACTOR_CAPACITY, 800_000L));
    }

    @Override
    public ChemicalRecipe.Kind recipeKind() {
        return ChemicalRecipe.Kind.REACTING;
    }

    @Override
    public int energyPerOperationTick() {
        return EnergyTier.perTick(ServerConfig.REACTOR_ENERGY_TIER, 3);
    }

    public static int side(int stop) {
        return 2 * stop + 1;
    }

    @Override
    public int sideAt(int stop) {
        return side(stop);
    }

    @Override
    public int tallAt(int stop) {
        return side(stop);
    }

    @Override
    public Block ownBlock() {
        return ModBlocks.REACTOR_GLASS.get();
    }

    /** Whether a position of the box's surface is on one of its twelve edges: two of its coordinates on a face. */
    public static boolean onEdge(BlockPos min, BlockPos max, BlockPos pos) {
        int faces = 0;
        if (pos.getX() == min.getX() || pos.getX() == max.getX()) {
            faces++;
        }
        if (pos.getY() == min.getY() || pos.getY() == max.getY()) {
            faces++;
        }
        if (pos.getZ() == min.getZ() || pos.getZ() == max.getZ()) {
            faces++;
        }
        return faces >= 2;
    }

    /** Casing on the edges, glass in the faces, air inside. */
    @Override
    public Requirement requirementAt(BlockPos min, BlockPos max, BlockPos pos) {
        if (!Structure.onSurface(min, max, pos)) {
            return Requirement.INTERIOR;
        }
        return onEdge(min, max, pos) ? Requirement.SHELL : Requirement.SPECIAL;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.actualgenerators.chemical_reactor");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new ChemicalPlantMenu(ModMenus.CHEMICAL_REACTOR.get(), containerId, playerInventory, this);
    }
}
