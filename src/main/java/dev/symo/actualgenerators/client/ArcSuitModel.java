package dev.symo.actualgenerators.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.symo.actualgenerators.item.gear.SuitLook;
import dev.symo.actualgenerators.item.gear.SuitShape;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SpriteCoordinateExpander;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One piece of the Arc Suit in one look: the boxes of a {@link SuitShape} on the parts of the game's humanoid, so it takes the
 * pose of whoever wears it the way the game's own armour does. Made twice: whole, and again of the faces that shine, which
 * {@link ArcSuitGlow} draws a second time.
 *
 * <p>Arms are the wide ones for a slim wearer as well: the sleeve is a closed box round either, and only its outer side
 * stands a pixel further out.
 */
final class ArcSuitModel extends HumanoidModel<LivingEntity> {
    private static final List<String> PARTS = List.of("head", "hat", "body", "right_arm", "left_arm", "right_leg", "left_leg");
    private static final Map<SuitLook, Map<ArmorItem.Type, ArcSuitModel>> WORN = every(false);
    private static final Map<SuitLook, Map<ArmorItem.Type, ArcSuitModel>> SHINING = every(true);

    private ArcSuitModel(ModelPart root) {
        super(root);
    }

    static ArcSuitModel worn(SuitLook look, ArmorItem.Type piece) {
        return WORN.get(look).get(piece);
    }

    static ArcSuitModel shining(SuitLook look, ArmorItem.Type piece) {
        return SHINING.get(look).get(piece);
    }

    private static Map<SuitLook, Map<ArmorItem.Type, ArcSuitModel>> every(boolean shining) {
        Map<SuitLook, Map<ArmorItem.Type, ArcSuitModel>> models = new EnumMap<>(SuitLook.class);
        for (SuitLook look : SuitLook.values()) {
            SuitShape shape = SuitShape.of(look);
            Map<ArmorItem.Type, ArcSuitModel> pieces = new EnumMap<>(ArmorItem.Type.class);
            for (ArmorItem.Type piece : ArmorItem.Type.values()) {
                pieces.put(piece, new ArcSuitModel(root(shape, piece, shining)));
            }
            models.put(look, pieces);
        }
        return models;
    }

    private static ModelPart root(SuitShape shape, ArmorItem.Type piece, boolean shining) {
        Map<String, ModelPart> parts = new HashMap<>();
        for (String part : PARTS) {
            List<ModelPart.Cube> straight = new ArrayList<>();
            Map<String, ModelPart> turned = new HashMap<>();
            for (SuitShape.Box box : shape.boxes()) {
                Set<Direction> faces = shining ? box.shines() : EnumSet.allOf(Direction.class);
                if (box.piece() != piece || !box.part().equals(part) || faces.isEmpty()) {
                    continue;
                }
                if (box.pivot() == null || box.turn() == null) {
                    straight.add(cube(shape, box, box.from(), faces));
                } else {
                    SuitShape.Vec about = box.pivot();
                    SuitShape.Vec from = new SuitShape.Vec(box.from().x() - about.x(), box.from().y() - about.y(), box.from().z() - about.z());
                    ModelPart leaning = new ModelPart(List.of(cube(shape, box, from, faces)), Map.of());
                    leaning.setPos(about.x(), about.y(), about.z());
                    leaning.setRotation(box.turn().x(), box.turn().y(), box.turn().z());
                    turned.put(box.name() + " " + turned.size(), leaning);
                }
            }
            parts.put(part, new ModelPart(straight, turned));
        }
        return new ModelPart(List.of(), parts);
    }

    private static ModelPart.Cube cube(SuitShape shape, SuitShape.Box box, SuitShape.Vec from, Set<Direction> faces) {
        return new ModelPart.Cube(box.u(), box.v(), from.x(), from.y(), from.z(), box.size().x(), box.size().y(), box.size().z(),
                box.grow(), box.grow(), box.grow(), box.mirror(), shape.width(), shape.height(), faces);
    }

    /** An armour trim is cut for the game's two layers and would lie on these boxes at random: it is not drawn. */
    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer to, int light, int overlay, int colour) {
        if (!(to instanceof SpriteCoordinateExpander)) {
            super.renderToBuffer(pose, to, light, overlay, colour);
        }
    }
}
