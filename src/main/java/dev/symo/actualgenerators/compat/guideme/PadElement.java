package dev.symo.actualgenerators.compat.guideme;

import dev.symo.actualgenerators.logistics.LogicPadBlock;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadLook;
import dev.symo.actualgenerators.registry.ModBlocks;
import guideme.compiler.PageCompiler;
import guideme.compiler.tags.MdxAttrs;
import guideme.document.LytErrorSink;
import guideme.libs.mdast.mdx.model.MdxJsxElementFields;
import guideme.scene.GuidebookScene;
import guideme.scene.element.SceneElementTagCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Set;

/**
 * {@code <Pad x="0" y="1" z="0" side="down" sends="1" receives="2" />} in a scene: a Logic Pad in the block at that place, on the
 * block at that side of it, with the channels lit that it sends and receives on. A {@code <Block>} shows a pad's plate alone,
 * with a dark ring.
 */
final class PadElement implements SceneElementTagCompiler {
    @Override
    public Set<String> getTagNames() {
        return Set.of("Pad");
    }

    @Override
    public void compile(GuidebookScene scene, PageCompiler compiler, LytErrorSink errors, MdxJsxElementFields tag) {
        Direction side = Direction.byName(tag.getAttributeString("side", "down"));
        int sends;
        int receives;
        try {
            sends = channels(tag.getAttributeString("sends", ""));
            receives = channels(tag.getAttributeString("receives", ""));
        } catch (IllegalArgumentException wrong) {
            errors.appendError(compiler, wrong.getMessage(), tag);
            return;
        }
        if (side == null) {
            errors.appendError(compiler, "side is one of down, up, north, south, west and east", tag);
            return;
        }
        BlockPos pos = MdxAttrs.getPos(compiler, errors, tag);
        BlockState there = scene.getLevel().getBlockState(pos);
        BlockState pads = there.getBlock() instanceof LogicPadBlock ? there : ModBlocks.LOGIC_PAD.get().defaultBlockState();
        scene.getLevel().setBlockAndUpdate(pos, pads.setValue(LogicPadBlock.FACE_PROPERTIES.get(side), true));
        if (scene.getLevel().getBlockEntity(pos) instanceof LogicPadBlockEntity block) {
            block.showInAPicture(side, new PadLook(sends, receives, PadLook.Corners.NONE));
        }
    }

    /** "1, 2" as a bit each. */
    private static int channels(String list) {
        int channels = 0;
        for (String one : list.split(",")) {
            if (!one.isBlank()) {
                int channel = one.trim().matches("\\d{1,2}") ? Integer.parseInt(one.trim()) : 0;
                if (channel < 1 || channel > PadFace.CHANNELS) {
                    throw new IllegalArgumentException("\"" + one.trim() + "\" is no channel: they are 1 to " + PadFace.CHANNELS);
                }
                channels |= 1 << channel - 1;
            }
        }
        return channels;
    }
}
