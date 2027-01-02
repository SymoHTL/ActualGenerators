package dev.symo.actualgenerators.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.gear.ArcSuit;
import dev.symo.actualgenerators.item.gear.ArcSuitItem;
import dev.symo.actualgenerators.item.gear.Gait;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.item.gear.GearModules;
import dev.symo.actualgenerators.item.gear.GearPower;
import dev.symo.actualgenerators.item.gear.SuitLook;
import dev.symo.actualgenerators.item.gear.SuitShape;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.menu.GearMenu;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import io.netty.buffer.Unpooled;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.joml.Matrix3f;
import org.joml.Vector3f;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static dev.symo.actualgenerators.gametest.GearRigs.DARMSTADTIUM;
import static dev.symo.actualgenerators.gametest.GearRigs.SILVER;
import static dev.symo.actualgenerators.gametest.GearRigs.fitted;
import static dev.symo.actualgenerators.gametest.GearRigs.full;
import static dev.symo.actualgenerators.gametest.GearRigs.module;

/** What the pieces of the Arc Suit look like, each in a look of its own, and the Servo's switch for stepping up. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class SuitLookTests {
    private static final String EMPTY = "empty";
    /**
     * How far above the neck a box of a look may stand, in the sixteenths a model is made of. A player is drawn at 15/16 and the
     * neck is 24 of these over the ground, so whoever walks through a passage two blocks high has 10.1 left above it.
     */
    private static final float HIGHEST = 10.1F;
    /** Where the game hangs each part of its humanoid, below the neck. */
    private static final Map<String, Integer> HANGS = Map.of("head", 0, "body", 0, "right_arm", 2, "left_arm", 2, "right_leg", 12, "left_leg", 12);
    /** What each piece is made of at least. */
    private static final Map<ArmorItem.Type, Set<String>> COVERS = Map.of(ArmorItem.Type.HELMET, Set.of("head"),
            ArmorItem.Type.CHESTPLATE, Set.of("body", "right_arm", "left_arm"), ArmorItem.Type.LEGGINGS, Set.of("right_leg", "left_leg"),
            ArmorItem.Type.BOOTS, Set.of("right_leg", "left_leg"));

    private SuitLookTests() {
    }

    /** All four pieces, the Servo in the leggings and this crystal, or none, in the chestplate. */
    private static ServerPlayer wearing(GameTestHelper helper, ItemStack crystal) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setPos(helper.absoluteVec(new Vec3(1.5, 2, 1.5)));
        for (var piece : ModItems.arcSuit()) {
            ItemStack stack = piece.toStack();
            if (piece.get().modules().contains(GearModule.SERVO)) {
                fitted(stack, module(GearModule.SERVO));
            }
            if (piece.get().takesCrystal() && !crystal.isEmpty()) {
                fitted(stack, crystal);
            }
            player.setItemSlot(piece.get().getEquipmentSlot(), stack);
        }
        player.doTick();
        return player;
    }

    private static GearMenu opened(ServerPlayer player, EquipmentSlot worn) {
        GearMenu.open(player, Inventory.INVENTORY_SIZE + worn.getIndex());
        if (!(player.containerMenu instanceof GearMenu menu) || menu.gear() != player.getItemBySlot(worn)) {
            throw new GameTestAssertException("the rig: the window of what is worn on the " + worn.getName() + " is not open");
        }
        return menu;
    }

    /** The piece as another player's game gets it, and as a save gives it back. */
    private static List<ItemStack> sentAndSaved(GameTestHelper helper, ItemStack piece) {
        var registries = helper.getLevel().registryAccess();
        RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries, ConnectionType.NEOFORGE);
        ItemStack.STREAM_CODEC.encode(wire, piece);
        return List.of(ItemStack.STREAM_CODEC.decode(wire), OversizedStacks.read(OversizedStacks.write(piece, registries), registries));
    }

    /**
     * A left click on the button goes one look on and a right click one back, on every piece, free and without an end; the piece
     * keeps it over a save and tells others of it, and back at the first it is as it was made.
     */
    @GameTest(template = EMPTY)
    public static void aPiecesLookTurnsBothWaysAndIsKept(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, full(SILVER));
        SuitLook[] looks = SuitLook.values();
        for (var piece : ModItems.arcSuit()) {
            EquipmentSlot slot = piece.get().getEquipmentSlot();
            GearMenu menu = opened(player, slot);
            ItemStack made = player.getItemBySlot(slot).copy();
            long charge = GearPower.energy(player.getItemBySlot(EquipmentSlot.CHEST));
            for (boolean back : new boolean[] {false, true}) {
                for (int press = 1; press <= looks.length; press++) {
                    String when = piece.getId().getPath() + " after " + press + (back ? " right clicks" : " left clicks");
                    helper.assertTrue(menu.clickMenuButton(player, back ? GearMenu.BUTTON_LOOK_BACK : GearMenu.BUTTON_LOOK), "the button is there: " + when);
                    ItemStack now = player.getItemBySlot(slot);
                    SuitLook expected = looks[Math.floorMod(back ? -press : press, looks.length)];
                    helper.assertValueEqual(SuitLook.of(now), expected, "the look of " + when);
                    for (ItemStack kept : sentAndSaved(helper, now)) {
                        helper.assertValueEqual(SuitLook.of(kept), expected, "the look, sent or saved, of " + when);
                    }
                }
                helper.assertTrue(ItemStack.matches(made, player.getItemBySlot(slot)), piece.getId().getPath() + " set back is not as it was made: "
                        + player.getItemBySlot(slot).getComponentsPatch());
            }
            helper.assertValueEqual(GearPower.energy(player.getItemBySlot(EquipmentSlot.CHEST)), charge, "the charge after picking looks for " + piece.getId());
            player.closeContainer();
        }
        helper.succeed();
    }

    /** A press in one piece's window changes that piece. */
    @GameTest(template = EMPTY)
    public static void aLookIsThatPiecesAlone(GameTestHelper helper) {
        for (var turned : ModItems.arcSuit()) {
            ServerPlayer player = wearing(helper, full(SILVER));
            opened(player, turned.get().getEquipmentSlot()).clickMenuButton(player, GearMenu.BUTTON_LOOK);
            for (var piece : ModItems.arcSuit()) {
                EquipmentSlot slot = piece.get().getEquipmentSlot();
                ItemStack stack = player.getItemBySlot(slot);
                SuitLook expected = piece == turned ? SuitLook.VECTOR : SuitLook.BULWARK;
                String what = piece.getId().getPath() + " after a press for " + turned.getId().getPath();
                helper.assertValueEqual(SuitLook.of(stack), expected, "the look of " + what);
                String painted = piece.get().getArmorTexture(stack, player, slot, piece.get().getMaterial().value().layers().getFirst(), false).getPath();
                helper.assertValueEqual(painted, "textures/models/armor/arc_suit_" + expected.id() + "_silver.png", "what is worn, of " + what);
            }
        }
        helper.succeed();
    }

    /** A number no look has, from a command or a later version: the first look, and a press goes on from there. */
    @GameTest(template = EMPTY)
    public static void aLookNobodyKnowsIsTheFirst(GameTestHelper helper) {
        for (int odd : new int[] {-1, SuitLook.values().length, 1_000, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
            ServerPlayer player = wearing(helper, ItemStack.EMPTY);
            ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
            helmet.set(ModDataComponents.SUIT_LOOK.get(), odd);
            helper.assertValueEqual(SuitLook.of(helmet), SuitLook.BULWARK, "the look of a helmet that says " + odd);
            GearMenu menu = opened(player, EquipmentSlot.HEAD);
            helper.assertTrue(!menu.lines().isEmpty() && menu.clickMenuButton(player, GearMenu.BUTTON_LOOK), "the window of a helmet that says " + odd);
            helper.assertValueEqual(SuitLook.of(helmet), SuitLook.VECTOR, "the look after a press on a helmet that said " + odd);
        }
        helper.succeed();
    }

    /**
     * Stepping up a block has a switch of its own, on from the start, whatever the slider says; the slider's speed
     * does not know of it, and without a Servo at work or a charge there is no step.
     */
    @GameTest(template = EMPTY)
    public static void theServoStepsUpByASwitchOfItsOwn(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, full(DARMSTADTIUM));
        ItemStack leggings = player.getItemBySlot(EquipmentSlot.LEGS);
        helper.assertTrue(GearModules.stepsUp(leggings) && !leggings.has(ModDataComponents.GEAR_SETTING.get()), "fresh leggings step up, and say nothing of it");
        GearMenu menu = opened(player, EquipmentSlot.LEGS);
        for (int percent : new int[] {0, 50, 100}) {
            menu.clickMenuButton(player, GearMenu.Slider.of(Gait.WALK).button(percent * GearMenu.SERVO_STEPS / 100));
            for (boolean on : new boolean[] {false, true}) {
                helper.assertTrue(menu.clickMenuButton(player, GearMenu.BUTTON_STEP), "the switch is there at " + percent + " %");
                ArcSuit.refresh(player);
                String when = " at " + percent + " % with the switch " + (on ? "on" : "off");
                helper.assertValueEqual(step(player), on ? 1.1 : 0.6, "how high it steps" + when);
                helper.assertValueEqual(Math.round(player.getAttributeValue(Attributes.MOVEMENT_SPEED) * 1_000), 100L + percent, "how fast it walks" + when);
                for (ItemStack kept : sentAndSaved(helper, player.getItemBySlot(EquipmentSlot.LEGS))) {
                    helper.assertValueEqual(GearModules.stepsUp(kept), on, "the switch, sent or saved," + when);
                }
            }
        }
        GearModules.flip(player.getItemBySlot(EquipmentSlot.LEGS), GearModule.SERVO);
        ArcSuit.refresh(player);
        helper.assertValueEqual(step(player), 0.6, "how high it steps with the Servo switched off");
        helper.assertTrue(GearModules.stepsUp(player.getItemBySlot(EquipmentSlot.LEGS)), "the Servo's switch leaves the step's alone");

        helper.assertValueEqual(step(wearing(helper, ItemStack.EMPTY)), 0.6, "how high a suit steps that nothing feeds");
        ServerPlayer without = wearing(helper, full(DARMSTADTIUM));
        without.setItemSlot(EquipmentSlot.LEGS, ModItems.ARC_LEGGINGS.toStack());
        helper.assertTrue(!opened(without, EquipmentSlot.LEGS).clickMenuButton(without, GearMenu.BUTTON_STEP), "no switch for a step without a Servo");
        helper.succeed();
    }

    private static double step(ServerPlayer player) {
        return Math.round(player.getAttributeValue(Attributes.STEP_HEIGHT) * 1_000) / 1_000.0;
    }

    /** Worn, a piece shines like the crystal in the chestplate; its picture does too for whoever wears that, and a chestplate shows its own. */
    @GameTest(template = EMPTY)
    public static void everyPieceShowsTheCrystalOfTheWornChestplate(GameTestHelper helper) {
        for (int grade = -1; grade < ModItems.fluxCrystals().size(); grade++) {
            ServerPlayer player = wearing(helper, grade < 0 ? ItemStack.EMPTY : full(grade));
            helper.assertValueEqual(ArcSuitItem.wornCrystal(player), grade, "the crystal that is worn");
            for (var piece : ModItems.arcSuit()) {
                boolean chest = piece.get().takesCrystal();
                helper.assertValueEqual(ArcSuitItem.shownCrystal(player.getItemBySlot(piece.get().getEquipmentSlot()), player), grade + 1.0F, "the picture of the worn " + piece.getId());
                helper.assertValueEqual(ArcSuitItem.shownCrystal(piece.toStack(), player), chest ? 0 : grade + 1.0F, "the picture of a fresh " + piece.getId() + " beside it");
                helper.assertValueEqual(ArcSuitItem.shownCrystal(piece.toStack(), null), 0.0F, "the picture nobody looks at, of " + piece.getId());
            }
        }
        helper.succeed();
    }

    /** What the client picks for an item: the last of the model's overrides it reaches. That one is the look and the crystal, for every pair. */
    @GameTest(template = EMPTY)
    public static void aPiecesPictureIsItsLookInItsCrystalsColour(GameTestHelper helper) {
        for (var piece : ModItems.arcSuit()) {
            String name = piece.getId().getPath();
            JsonObject item = json("models/item/" + name + ".json");
            for (SuitLook look : SuitLook.values()) {
                for (int grade = -1; grade < ModItems.fluxCrystals().size(); grade++) {
                    String model = "";
                    for (JsonElement each : item.getAsJsonArray("overrides")) {
                        JsonObject predicate = each.getAsJsonObject().getAsJsonObject("predicate");
                        if (look.ordinal() >= predicate.get(SuitLook.SHOWN.toString()).getAsFloat() && grade + 1 >= predicate.get(GearPower.SHOWN_CRYSTAL.toString()).getAsFloat()) {
                            model = each.getAsJsonObject().get("model").getAsString();
                        }
                    }
                    String expected = "item/" + name + "/" + look.id() + "_" + SuitShape.colour(grade);
                    helper.assertValueEqual(model, ActualGenerators.MODID + ":" + expected, "the model of " + name + " as " + look.id() + " at grade " + grade);
                    BufferedImage picture = picture("textures/" + expected + ".png");
                    helper.assertTrue(picture.getWidth() == 16 && picture.getHeight() == 16, expected + " is 16 by 16");
                }
            }
        }
        helper.succeed();
    }

    /** Every look has boxes for every piece on every part it covers, all of them painted inside their texture, in every crystal's colour. */
    @GameTest(template = EMPTY)
    public static void everyLookIsWholeAndPainted(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (SuitLook look : SuitLook.values()) {
            SuitShape shape = SuitShape.of(look);
            COVERS.forEach((piece, parts) -> {
                Set<String> has = new TreeSet<>(shape.boxes().stream().filter(box -> box.piece() == piece).map(SuitShape.Box::part).toList());
                if (!has.containsAll(parts) || !HANGS.keySet().containsAll(has)) {
                    wrong.add(look.id() + ": its " + piece.getName() + " is on " + has + " and has to be on " + parts);
                }
                if (shape.boxes().stream().noneMatch(box -> box.piece() == piece && !box.shines().isEmpty())) {
                    wrong.add(look.id() + ": nothing shines on its " + piece.getName());
                }
            });
            for (SuitShape.Box box : shape.boxes()) {
                if (!inside(box, shape)) {
                    wrong.add(look.id() + ": " + box.name() + " of its " + box.piece().getName() + " is painted outside its texture, at " + box.u() + "," + box.v());
                }
            }
            for (int grade = -1; grade < ModItems.fluxCrystals().size(); grade++) {
                sized(SuitShape.texture(look, grade).getPath(), shape, wrong);
                if (grade >= 0) {
                    lit(look, shape, sized(SuitShape.glow(look, grade).getPath(), shape, wrong), wrong);
                }
            }
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong with the looks: " + String.join("; ", wrong.stream().limit(6).toList()));
        helper.succeed();
    }

    private static boolean inside(SuitShape.Box box, SuitShape shape) {
        return box.u() >= 0 && box.v() >= 0 && box.u() + 2 * (box.size().x() + box.size().z()) <= shape.width()
                && box.v() + box.size().y() + box.size().z() <= shape.height();
    }

    private static BufferedImage sized(String path, SuitShape shape, List<String> wrong) {
        BufferedImage picture = picture(path);
        if (picture.getWidth() != shape.width() || picture.getHeight() != shape.height()) {
            wrong.add(path + " is " + picture.getWidth() + " by " + picture.getHeight() + ", and its boxes are cut for " + shape.width() + " by " + shape.height());
        }
        return picture;
    }

    /** Whatever is drawn a second time has a light on it: a face without one costs and shows nothing. */
    private static void lit(SuitLook look, SuitShape shape, BufferedImage glow, List<String> wrong) {
        for (SuitShape.Box box : shape.boxes()) {
            if (!inside(box, shape)) {
                continue;
            }
            int wide = Math.round(box.size().x());
            int high = Math.round(box.size().y());
            int deep = Math.round(box.size().z());
            for (Direction face : box.shines()) {
                int x = box.u() + switch (face) {
                    case WEST -> 0;
                    case DOWN, NORTH -> deep;
                    case UP, EAST -> deep + wide;
                    case SOUTH -> deep + wide + deep;
                };
                boolean flat = face.getAxis() == Direction.Axis.Y;
                int y = box.v() + (flat ? 0 : deep);
                int across = face.getAxis() == Direction.Axis.X ? deep : wide;
                int down = flat ? deep : high;
                if (java.util.Arrays.stream(glow.getRGB(x, y, across, down, null, 0, across)).noneMatch(texel -> texel >>> 24 != 0)) {
                    wrong.add(look.id() + ": no light on the " + face + " face of " + box.name());
                }
            }
        }
    }

    /** No box reaches over what a player fits under who walks through a passage two blocks high, looking ahead. */
    @GameTest(template = EMPTY)
    public static void noLookPokesIntoTheCeiling(GameTestHelper helper) {
        for (SuitLook look : SuitLook.values()) {
            float highest = Float.NEGATIVE_INFINITY;
            String named = "";
            for (SuitShape.Box box : SuitShape.of(look).boxes()) {
                float top = top(box);
                if (top > highest) {
                    highest = top;
                    named = box.name();
                }
            }
            ActualGenerators.LOGGER.info("[look] {}: {} boxes, the highest is {} at {} over the neck", look.id(), SuitShape.of(look).boxes().size(), named, highest);
            helper.assertTrue(highest > 8, "the rig: the helmet of " + look.id() + " covers a head, and its highest box is at " + highest);
            helper.assertTrue(highest <= HIGHEST, look.id() + ": " + named + " stands " + highest + " over the neck, and there is room for " + HIGHEST);
        }
        helper.succeed();
    }

    /** How far over the neck a box reaches, turned as it is. In a model y runs down. */
    private static float top(SuitShape.Box box) {
        SuitShape.Vec about = box.pivot() == null ? new SuitShape.Vec(0, 0, 0) : box.pivot();
        Matrix3f turn = new Matrix3f();
        if (box.turn() != null) {
            turn.rotationZYX(box.turn().z(), box.turn().y(), box.turn().x());
        }
        float highest = Float.POSITIVE_INFINITY;
        for (int corner = 0; corner < 8; corner++) {
            Vector3f at = new Vector3f(
                    box.from().x() - box.grow() + ((corner & 1) == 0 ? 0 : box.size().x() + 2 * box.grow()) - about.x(),
                    box.from().y() - box.grow() + ((corner & 2) == 0 ? 0 : box.size().y() + 2 * box.grow()) - about.y(),
                    box.from().z() - box.grow() + ((corner & 4) == 0 ? 0 : box.size().z() + 2 * box.grow()) - about.z());
            highest = Math.min(highest, turn.transform(at).y() + about.y());
        }
        return -(highest + HANGS.get(box.part()));
    }

    /** A trim is cut for the game's own armour and nothing of it would be seen on the suit, so the smithing table takes no piece for one. */
    @GameTest(template = EMPTY)
    public static void noTrimIsWastedOnTheSuit(GameTestHelper helper) {
        for (var piece : ModItems.arcSuit()) {
            helper.assertTrue(!piece.toStack().is(ItemTags.TRIMMABLE_ARMOR), piece.getId() + " takes a trim that is not drawn");
        }
        helper.succeed();
    }

    // ---- the files

    private static JsonObject json(String path) {
        try (InputStream stream = PadLookTests.open(path)) {
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException broken) {
            throw new GameTestAssertException(path + ": " + broken);
        }
    }

    private static BufferedImage picture(String path) {
        try (InputStream stream = PadLookTests.open(path)) {
            return ImageIO.read(stream);
        } catch (IOException broken) {
            throw new GameTestAssertException(path + ": " + broken);
        }
    }
}
