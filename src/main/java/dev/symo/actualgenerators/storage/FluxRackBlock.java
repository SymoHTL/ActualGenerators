package dev.symo.actualgenerators.storage;

import dev.symo.actualgenerators.item.FluxCrystalItem;
import dev.symo.actualgenerators.machine.multiblock.MultiblockCasingBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Four cells for Flux Crystals, what a Flux Vault is filled with. A crystal in the hand goes into
 * the cell that was clicked, into a free one when that is taken, and takes the clicked one's place
 * when all four are; an empty hand takes the clicked cell's crystal out.
 */
public class FluxRackBlock extends MultiblockCasingBlock implements EntityBlock {
    public static final String SURFACE = "flux_rack";

    public FluxRackBlock(Properties properties) {
        super(properties, SURFACE);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FluxRackBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof FluxCrystalItem) || !(level.getBlockEntity(pos) instanceof FluxRackBlockEntity rack)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            ItemStack old = rack.put(cellAt(hit), stack.copyWithCount(1));
            stack.consume(1, player);
            give(player, old);
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof FluxRackBlockEntity rack) || rack.crystal(cellAt(hit)).isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            give(player, rack.take(cellAt(hit)));
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void give(Player player, ItemStack crystal) {
        if (!crystal.isEmpty() && !player.getInventory().add(crystal)) {
            player.drop(crystal, false);
        }
    }

    /**
     * Which cell of the face was clicked, as the face is drawn: 0 and 1 the upper two from the
     * left, 2 and 3 the lower. The same four stand behind every face.
     */
    public static int cellAt(BlockHitResult hit) {
        Vec3 at = hit.getLocation().subtract(Vec3.atLowerCornerOf(hit.getBlockPos()));
        Direction face = hit.getDirection();
        double across = switch (face) {
            case NORTH -> 1 - at.x;
            case WEST -> at.z;
            case EAST -> 1 - at.z;
            default -> at.x;
        };
        double down = switch (face) {
            case UP -> at.z;
            case DOWN -> 1 - at.z;
            default -> 1 - at.y;
        };
        return (across < 0.5 ? 0 : 1) + (down < 0.5 ? 0 : 2);
    }

    static @Nullable FluxRackBlockEntity at(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof FluxRackBlockEntity rack ? rack : null;
    }
}
