package dev.symo.actualgenerators.gametest;

import com.google.gson.JsonObject;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.gear.ArcCasterItem;
import dev.symo.actualgenerators.item.gear.CasterMuzzle;
import dev.symo.actualgenerators.network.ArcPayload;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.world.LightQuads;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** What is drawn into the world as light: the sums behind it, which name no class of the client. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class WorldLightTests {
    private static final String PLATFORM = "platform";

    private WorldLightTests() {
    }

    /**
     * A light is seen through glass as well, the Arc Pylon's arc for one. It is drawn before the game's glass and
     * again after it, and where no glass is both together are as strong as it was asked to be, whatever is behind
     * them.
     */
    @GameTest(template = PLATFORM)
    public static void twoLayersCoverAsMuchAsOne(GameTestHelper helper) {
        for (int percent = 0; percent <= 100; percent += 5) {
            float alpha = percent / 100F;
            float half = LightQuads.eachOfTwo(alpha);
            float left = (1 - half) * (1 - half);
            helper.assertTrue(Math.abs(1 - left - alpha) < 0.001F, "two layers of " + half + " cover " + (1 - left) + " and not " + alpha);
            helper.assertTrue(percent == 0 || half >= alpha / 2, "what is left behind glass of " + alpha + ": " + half);
            for (float first = 0; first < alpha && first < 1; first += 0.1F) {
                float both = 1 - (1 - first) * (1 - LightQuads.over(first, alpha));
                helper.assertTrue(Math.abs(both - alpha) < 0.001F, first + " and the rest over it cover " + both + " and not " + alpha);
            }
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------ the Arc Caster's barrel

    /** The point an arc begins at is on the pixel that lies furthest out along the barrel, in every picture the item has. */
    @GameTest(template = PLATFORM)
    public static void theMuzzleIsTheTipOfTheBarrelInEveryPicture(GameTestHelper helper) {
        List<String> pictures = new ArrayList<>(List.of("arc_caster"));
        ModItems.fluxCrystals().forEach(crystal -> pictures.add("arc_caster/" + crystal.getId().getPath()));
        helper.assertValueEqual(pictures.size(), 6, "pictures of the Arc Caster");
        for (String picture : pictures) {
            JsonObject model = PadLookTests.json("models/item/" + picture + ".json");
            helper.assertValueEqual(model.get("parent").getAsString(), "minecraft:item/handheld", "how " + picture + " is held");
            BufferedImage image = PadLookTests.image("textures/item/" + picture + ".png");
            int furthest = Integer.MIN_VALUE;
            for (int x = 0; x < image.getWidth(); x++) {
                for (int y = 0; y < image.getHeight(); y++) {
                    if (image.getRGB(x, y) >>> 24 != 0) {
                        furthest = Math.max(furthest, x - y);
                    }
                }
            }
            int x = (int) (CasterMuzzle.X * image.getWidth());
            int y = (int) ((1 - CasterMuzzle.Y) * image.getHeight());
            helper.assertTrue(image.getRGB(x, y) >>> 24 != 0, "the muzzle is on nothing in " + picture + ", at " + x + ", " + y);
            helper.assertValueEqual(x - y, furthest, "how far out along the barrel the muzzle is in " + picture);
        }
        helper.succeed();
    }

    /**
     * The Arc Caster's arc starts at its barrel and not in front of it. A hand is drawn with a field of view, a
     * bobbing and a swing of its own: whatever they are and whatever the world's are, the arc begins at the spot of
     * the screen the barrel's tip is seen at, no further from the eye.
     */
    @GameTest(template = PLATFORM)
    public static void anArcBeginsWhereTheBarrelIsSeen(GameTestHelper helper) {
        RandomSource random = RandomSource.create(20);
        for (int look = 0; look < 400; look++) {
            float aspect = 1 + random.nextFloat();
            Matrix4f handSees = new Matrix4f().perspective((float) Math.toRadians(70), aspect, 0.05F, 512);
            boolean left = look % 2 == 0;
            // The game's own way of laying an item into a hand: the hand, its swing, then the model's transform (item/handheld).
            Matrix4f pose = new Matrix4f().translate(left ? -0.56F : 0.56F, -0.52F, -0.72F)
                    .rotateXYZ((random.nextFloat() - 0.5F) * 0.6F, (random.nextFloat() - 0.5F) * 0.6F, (random.nextFloat() - 0.5F) * 0.6F)
                    .translate((left ? -1.13F : 1.13F) / 16, 3.2F / 16, 1.13F / 16)
                    .rotateXYZ(0, (float) Math.toRadians(left ? 90 : -90), (float) Math.toRadians(left ? -25 : 25)).scale(0.68F);
            Matrix4f handView = new Matrix4f().rotateZ((random.nextFloat() - 0.5F) * 0.1F).translate(0, random.nextFloat() * 0.05F, 0);
            Vector4f seen = CasterMuzzle.seen(handSees, handView, pose);

            Matrix4f worldSees = new Matrix4f().perspective((float) Math.toRadians(30 + look % 81), aspect, 0.05F, 1024)
                    .translate((random.nextFloat() - 0.5F) * 0.1F, (random.nextFloat() - 0.5F) * 0.1F, 0).rotateX((random.nextFloat() - 0.5F) * 0.1F);
            Matrix4f worldView = new Matrix4f().rotationX((random.nextFloat() - 0.5F) * 3).rotateY(random.nextFloat() * 6.28F);
            Vector3f at = CasterMuzzle.inTheWorld(worldSees, worldView, seen);
            Vector4f there = worldSees.transform(worldView.transform(new Vector4f(at, 1)));
            float off = Math.max(Math.abs(there.x / there.w - seen.x / seen.w), Math.abs(there.y / there.w - seen.y / seen.w));
            helper.assertTrue(off < 0.002F, "look " + look + ": the arc begins " + off + " of half a screen beside the barrel, at " + at);
            helper.assertTrue(Math.abs(there.w - seen.w) < 0.002F && seen.w > 0.2F && seen.w < 1.6F,
                    "look " + look + ": the arc begins " + there.w + " blocks before the eye and the barrel is " + seen.w);
        }
        helper.assertTrue(CasterMuzzle.width(0) < 0.2F && CasterMuzzle.width(2) < 1 && CasterMuzzle.width(4) == 1 && CasterMuzzle.width(40) == 1,
                "an arc is thin at the barrel and as wide as any four blocks out");
        helper.succeed();
    }

    /** Whose barrel an arc left and in which arm goes with it: either hand, and for a left-handed player the other one. */
    @GameTest(template = PLATFORM)
    public static void aShotSaysWhichArmItCameFrom(GameTestHelper helper) {
        for (HumanoidArm main : HumanoidArm.values()) {
            for (InteractionHand hand : InteractionHand.values()) {
                ServerPlayer player = LogicPadTests.testPlayer(helper);
                player.setMainArm(main);
                ArcPayload shot = ArcCasterItem.thrown(player, hand, List.of(new Vector3f(1, 2, 3), new Vector3f(4, 5, 6)));
                RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
                ArcPayload.STREAM_CODEC.encode(wire, shot);
                ArcPayload told = ArcPayload.STREAM_CODEC.decode(wire);
                helper.assertTrue(!wire.isReadable(), "the packet is read whole");
                wire.release();
                HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? main : main.getOpposite();
                helper.assertValueEqual(told, new ArcPayload(shot.arcs(), Optional.of(new ArcPayload.Barrel(player.getId(), arm == HumanoidArm.LEFT))),
                        "a shot from the " + hand + " of a player whose main arm is the " + main);
            }
        }
        helper.succeed();
    }
}
