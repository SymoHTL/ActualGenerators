package dev.symo.actualgenerators.item.gear;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * The boxes one look of the Arc Suit is made of, as {@code art/mockups/generate_arc_suit.py} writes them together with the
 * textures they are painted on: {@code assets/actualgenerators/arc_suit/<look>.json}. The client builds its models from them,
 * and a gametest measures them without a client.
 */
public record SuitShape(int width, int height, List<Box> boxes) {
    /** The game's names for the faces of a wearer who looks north. */
    private static final Map<String, Direction> FACES = Map.of("front", Direction.NORTH, "back", Direction.SOUTH,
            "right", Direction.WEST, "left", Direction.EAST, "top", Direction.DOWN, "bottom", Direction.UP);
    private static final List<List<ResourceLocation>> PAINTED = textures(-1, "");
    private static final List<List<ResourceLocation>> SHINING = textures(0, "_glow");

    /**
     * One box on one part of the wearer, in the part's own space, where y runs down.
     *
     * @param part   the part of the game's humanoid it moves with, by the game's name for it
     * @param shines the faces drawn a second time at full light
     * @param pivot  what {@code turn} (x, y and z, in radians) turns it about; null for a box that stands straight
     */
    public record Box(ArmorItem.Type piece, String part, String name, Vec from, Vec size, int u, int v, float grow, boolean mirror,
                      Set<Direction> shines, @Nullable Vec pivot, @Nullable Vec turn) {
    }

    public record Vec(float x, float y, float z) {
        private static @Nullable Vec of(@Nullable JsonElement three) {
            JsonArray numbers = three == null ? null : three.getAsJsonArray();
            return numbers == null ? null : new Vec(numbers.get(0).getAsFloat(), numbers.get(1).getAsFloat(), numbers.get(2).getAsFloat());
        }
    }

    public static SuitShape of(SuitLook look) {
        String file = "/assets/" + ActualGenerators.MODID + "/arc_suit/" + look.id() + ".json";
        try (InputStream stream = SuitShape.class.getResourceAsStream(file)) {
            if (stream == null) {
                throw new IllegalStateException("the mod's jar lacks " + file);
            }
            Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8);
            return read(JsonParser.parseReader(reader).getAsJsonObject());
        } catch (IOException broken) {
            throw new IllegalStateException(file, broken);
        }
    }

    private static SuitShape read(JsonObject shape) {
        List<Box> boxes = new ArrayList<>();
        for (JsonElement each : shape.getAsJsonArray("boxes")) {
            JsonObject box = each.getAsJsonObject();
            Set<Direction> shines = EnumSet.noneOf(Direction.class);
            box.getAsJsonArray("shines").forEach(face -> shines.add(FACES.get(face.getAsString())));
            JsonArray uv = box.getAsJsonArray("uv");
            boxes.add(new Box(ArmorItem.Type.valueOf(box.get("piece").getAsString().toUpperCase(Locale.ROOT)), box.get("part").getAsString(),
                    box.get("name").getAsString(), Vec.of(box.get("from")), Vec.of(box.get("size")), uv.get(0).getAsInt(), uv.get(1).getAsInt(),
                    box.get("grow").getAsFloat(), box.get("mirror").getAsBoolean(), shines, Vec.of(box.get("pivot")), Vec.of(box.get("turn"))));
        }
        JsonArray texture = shape.getAsJsonArray("texture");
        return new SuitShape(texture.get(0).getAsInt(), texture.get(1).getAsInt(), List.copyOf(boxes));
    }

    /** What a piece in this look is painted with, by the crystal in the worn chestplate; -1 for none. */
    public static ResourceLocation texture(SuitLook look, int grade) {
        return PAINTED.get(look.ordinal()).get(grade + 1);
    }

    /** What shines of it, for a second pass at full light. There is none without a crystal. */
    public static ResourceLocation glow(SuitLook look, int grade) {
        return SHINING.get(look.ordinal()).get(grade);
    }

    /** One for each look and crystal: they are asked for every frame. */
    private static List<List<ResourceLocation>> textures(int first, String end) {
        return Arrays.stream(SuitLook.values()).map(look -> IntStream.range(first, ModItems.fluxCrystals().size())
                .mapToObj(grade -> ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID,
                        "textures/models/armor/arc_suit_" + look.id() + "_" + colour(grade) + end + ".png")).toList()).toList();
    }

    /** How a crystal is called in the names of the suit's textures; -1 for none. */
    public static String colour(int grade) {
        return grade < 0 ? "empty" : GearPower.metal(grade);
    }
}
