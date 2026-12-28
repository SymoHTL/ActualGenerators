package dev.symo.actualgenerators.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.symo.actualgenerators.item.gear.ArcSuitItem;
import dev.symo.actualgenerators.item.gear.SuitLook;
import dev.symo.actualgenerators.item.gear.SuitShape;
import net.minecraft.client.model.EndermanModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * The lights of a worn Arc Suit, drawn over it at full light whatever the light round the wearer: the faces that shine and no
 * others, on everyone the game draws armour on.
 */
final class ArcSuitGlow<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    private static final EquipmentSlot[] WORN = {EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.HEAD};

    private ArcSuitGlow(RenderLayerParent<T, M> wearer) {
        super(wearer);
    }

    static void addToEveryWearer(EntityRenderersEvent.AddLayers event) {
        event.getSkins().forEach(skin -> addTo(event.getSkin(skin)));
        event.getEntityTypes().forEach(type -> addTo(event.getRenderer(type)));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addTo(Object renderer) {
        // The Enderman alone has the model and draws no armour.
        if (renderer instanceof LivingEntityRenderer living && living.getModel() instanceof HumanoidModel model && !(model instanceof EndermanModel)) {
            living.addLayer(new ArcSuitGlow(living));
        }
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T wearer, float limbSwing, float limbSwingAmount, float partialTick,
                       float ageInTicks, float netHeadYaw, float headPitch) {
        int grade = ArcSuitItem.wornCrystal(wearer);
        if (grade < 0) {
            return;
        }
        for (EquipmentSlot slot : WORN) {
            ItemStack stack = wearer.getItemBySlot(slot);
            if (stack.getItem() instanceof ArcSuitItem piece && piece.getEquipmentSlot() == slot) {
                SuitLook look = SuitLook.of(stack);
                ArcSuitModel model = ArcSuitModel.shining(look, piece.getType());
                copyPose(getParentModel(), model);
                model.renderToBuffer(pose, buffers.getBuffer(ModRenderTypes.SUIT_GLOW.apply(SuitShape.glow(look, grade))),
                        LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends LivingEntity> void copyPose(HumanoidModel<T> from, ArcSuitModel to) {
        from.copyPropertiesTo((HumanoidModel<T>) (HumanoidModel<?>) to);
    }
}
