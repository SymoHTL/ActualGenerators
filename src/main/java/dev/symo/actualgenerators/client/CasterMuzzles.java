package dev.symo.actualgenerators.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.symo.actualgenerators.item.gear.CasterMuzzle;
import dev.symo.actualgenerators.network.ArcPayload.Barrel;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Where the barrel of every Arc Caster in a hand was drawn last, for the arc that leaves it: an arc that starts
 * anywhere in front of the barrel looks wrong.
 *
 * <p>Asked of the drawing itself and not worked out again: the item's own model is wrapped, and as the game lays it into a hand the place of
 * its tip is noted. So it is right for either hand, for a left-handed player, in a swing, a walk or a crouch, at any field of view, and for another
 * player as for oneself in F5. A first person's hand is drawn after the world: what is noted there is used a frame later.
 *
 * <p>Cost: one point through a matrix for each Arc Caster drawn in a hand.
 */
final class CasterMuzzles {
    /** The barrels in the world, counted from the camera; of this frame alone. */
    private static final Map<Barrel, Vector3f> IN_THE_WORLD = new HashMap<>();
    /** The barrels in the two hands of the first person, right and left. */
    private static final OnScreen[] IN_HAND = new OnScreen[2];
    private static int frame;
    /** Whether the game is drawing the world's entities: a player in an inventory window holds the item out too. */
    private static boolean inTheWorld;
    /** Who holds what is drawn next: the game asks for the model with its holder and draws it at once. */
    private static @Nullable LivingEntity holder;

    private record OnScreen(Vector4f at, int frame) {
    }

    private CasterMuzzles() {
    }

    static void wrap(ModelEvent.ModifyBakingResult event) {
        event.getModels().computeIfPresent(ModelResourceLocation.inventory(ModItems.ARC_CASTER.getId()), (id, model) -> new Held(model));
    }

    static void worldBegins() {
        frame++;
        inTheWorld = true;
        IN_THE_WORLD.clear();
    }

    static void entitiesAreDrawn() {
        inTheWorld = false;
        holder = null;
    }

    /** The tip of a barrel counted from the camera, or null where it is not drawn: a hidden hand, a shooter out of sight. */
    static @Nullable Vector3f of(Barrel barrel, RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && barrel.shooter() == minecraft.player.getId() && minecraft.options.getCameraType().isFirstPerson()) {
            OnScreen seen = IN_HAND[barrel.left() ? 1 : 0];
            if (seen != null && frame - seen.frame() <= 1) {
                return CasterMuzzle.inTheWorld(event.getProjectionMatrix(), event.getModelViewMatrix(), seen.at());
            }
        }
        return IN_THE_WORLD.get(barrel);
    }

    private static void drawn(ItemDisplayContext how, PoseStack pose) {
        switch (how) {
            case FIRST_PERSON_RIGHT_HAND, FIRST_PERSON_LEFT_HAND -> IN_HAND[how == ItemDisplayContext.FIRST_PERSON_LEFT_HAND ? 1 : 0] = new OnScreen(
                    CasterMuzzle.seen(RenderSystem.getProjectionMatrix(), RenderSystem.getModelViewMatrix(), pose.last().pose()), frame);
            case THIRD_PERSON_RIGHT_HAND, THIRD_PERSON_LEFT_HAND -> {
                if (inTheWorld && holder != null) {
                    IN_THE_WORLD.put(new Barrel(holder.getId(), how == ItemDisplayContext.THIRD_PERSON_LEFT_HAND), CasterMuzzle.under(pose.last().pose()));
                }
            }
            default -> {
            }
        }
    }

    /** The item's model as it is, which says where it was laid. */
    private static final class Held extends BakedModelWrapper<BakedModel> {
        private final Map<BakedModel, Held> withACrystal = new IdentityHashMap<>();
        private final ItemOverrides overrides = new ItemOverrides() {
            @Override
            public @Nullable BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed) {
                // Only for the entities of the world, which come right after: in a window nobody would let go of it again.
                holder = inTheWorld ? entity : null;
                BakedModel shown = originalModel.getOverrides().resolve(originalModel, stack, level, entity, seed);
                return shown == null || shown == originalModel ? Held.this : withACrystal.computeIfAbsent(shown, Held::new);
            }
        };

        private Held(BakedModel model) {
            super(model);
        }

        @Override
        public ItemOverrides getOverrides() {
            return overrides;
        }

        @Override
        public BakedModel applyTransform(ItemDisplayContext how, PoseStack pose, boolean leftHand) {
            BakedModel laid = super.applyTransform(how, pose, leftHand);
            drawn(how, pose);
            return laid;
        }
    }
}
