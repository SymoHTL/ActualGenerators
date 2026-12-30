package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.WorkLights;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.QuadTransformers;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;

/**
 * The shining part of a texture: {@code <texture>_glow} beside it, a picture of nothing but the pixels that shine. A block of a
 * machine at work ({@link WorkLights}) is drawn with it over its own faces, at full light, on the cutout layer.
 *
 * <p>Laid with the very corners of the face under it, so the two lie at one depth and never fight over it; and only where the part
 * of the texture a face shows has a pixel that shines.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
final class WorkGlow {
    /** That a block shines; a heating coil keeps in the bits above the first past which of its sides the run goes on. */
    static final ModelProperty<Integer> LIT = new ModelProperty<>();
    static final String SUFFIX = "_glow";
    /** The game draws a face a hair inside its part of a texture. */
    private static final float HAIR = 1.0E-3F;

    private final TextureAtlasSprite sprite;
    private final int wide;
    private final int high;
    /** Copied while the models are baked: a resource reload closes the pictures, and faces are laid when a chunk asks. */
    private final int[] pixels;

    private WorkGlow(TextureAtlasSprite sprite) {
        SpriteContents contents = sprite.contents();
        this.sprite = sprite;
        this.wide = contents.width();
        this.high = contents.height();
        this.pixels = contents.getOriginalImage().getPixelsRGBA();
    }

    /** What shines of a texture of ours, or null for one nothing does of. Asked while the models are baked. */
    static @Nullable WorkGlow of(TextureAtlasSprite texture, Function<Material, TextureAtlasSprite> sprites) {
        ResourceLocation name = texture.contents().name();
        if (!name.getNamespace().equals(ActualGenerators.MODID)) {
            return null;
        }
        // The file is asked for first: the game writes a line to the log for every texture that is not there.
        ResourceLocation glow = name.withSuffix(SUFFIX);
        if (Minecraft.getInstance().getResourceManager().getResource(SpriteSource.TEXTURE_ID_CONVERTER.idToFile(glow)).isEmpty()) {
            return null;
        }
        return new WorkGlow(sprites.apply(new Material(TextureAtlas.LOCATION_BLOCKS, glow)));
    }

    /** Whether the block there is to be drawn shining: in the world the player is in, not in a picture of a structure or a guide's scene. */
    static boolean isLit(BlockAndTintGetter level, BlockPos pos) {
        return WorkLights.at(pos) && !(level instanceof BoxPicture.OnPaper)
                && !(level instanceof Level whole && whole != Minecraft.getInstance().level);
    }

    /** Its pixels where they lie on the texture's own, {@code size} in a row, else null. */
    int @Nullable [] pixels(int size) {
        return wide == size && high == size ? pixels : null;
    }

    /** What shines of a face, over it; null where the part of the texture it shows has nothing that does. */
    @Nullable BakedQuad over(BakedQuad face) {
        TextureAtlasSprite texture = face.getSprite();
        int[] vertices = face.getVertices().clone();
        float fromU = 1.0F;
        float fromV = 1.0F;
        float toU = 0.0F;
        float toV = 0.0F;
        for (int at = IQuadTransformer.UV0; at < vertices.length; at += IQuadTransformer.STRIDE) {
            float u = texture.getUOffset(Float.intBitsToFloat(vertices[at]));
            float v = texture.getVOffset(Float.intBitsToFloat(vertices[at + 1]));
            fromU = Math.min(fromU, u);
            fromV = Math.min(fromV, v);
            toU = Math.max(toU, u);
            toV = Math.max(toV, v);
            vertices[at] = Float.floatToRawIntBits(sprite.getU(u));
            vertices[at + 1] = Float.floatToRawIntBits(sprite.getV(v));
        }
        if (!shines(Mth.floor(fromU * wide + HAIR), Mth.floor(fromV * high + HAIR), Mth.ceil(toU * wide - HAIR), Mth.ceil(toV * high - HAIR))) {
            return null;
        }
        BakedQuad shining = new BakedQuad(vertices, face.getTintIndex(), face.getDirection(), sprite, false, false);
        QuadTransformers.settingMaxEmissivity().processInPlace(shining);
        return shining;
    }

    private boolean shines(int fromX, int fromY, int toX, int toY) {
        for (int y = Math.max(fromY, 0); y < Math.min(toY, high); y++) {
            for (int x = Math.max(fromX, 0); x < Math.min(toX, wide); x++) {
                if (pixels[y * wide + x] >>> 24 != 0) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The world is left: nothing in the next one shines before its machines say so. */
    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            WorkLights.clear();
        }
    }
}
