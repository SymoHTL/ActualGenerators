package dev.symo.actualgenerators.gametest;

import com.google.gson.JsonObject;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.registry.ModCreativeTabs;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** The mod's icon, which the creative tab and the mods list show. What it looks like is the check of {@code art/mockups/generate_logo_candidates.py}. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class ModIconTests {
    private static final String CUSTOM_MODEL_DATA = "minecraft:custom_model_data";

    private ModIconTests() {
    }

    /**
     * The tab shows an item with a number on it that its model has to know, and no error says so when it does not: the tab then
     * wears the item's own picture. The item itself keeps that picture, and the logo is the icon enlarged, so the two are one.
     */
    @GameTest(template = "empty")
    public static void theTabAndTheModsListShowOneIcon(GameTestHelper helper) {
        ItemStack icon = ModCreativeTabs.MAIN.get().getIconItem();
        CustomModelData look = icon.get(DataComponents.CUSTOM_MODEL_DATA);
        helper.assertTrue(look != null, "the tab's icon, " + icon + ", has no look of its own");
        String item = BuiltInRegistries.ITEM.getKey(icon.getItem()).getPath();
        JsonObject model = PadLookTests.json("models/item/" + item + ".json");
        String picked = FluxCrystalTests.picked(model, CUSTOM_MODEL_DATA, look.value());
        helper.assertTrue(picked != null, "the model of " + item + " knows no look " + look.value() + ": the tab shows the item");
        helper.assertTrue(FluxCrystalTests.picked(model, CUSTOM_MODEL_DATA, 0) == null, "every " + item + " wears the tab's icon");

        String texture = PadLookTests.json("models/" + own(picked) + ".json").getAsJsonObject("textures").get("layer0").getAsString();
        BufferedImage drawn = PadLookTests.image("textures/" + own(texture) + ".png");
        helper.assertValueEqual(drawn.getWidth() + "x" + drawn.getHeight(), "16x16", "the size of the tab's icon");
        BufferedImage logo = logo();
        int times = logo.getWidth() / drawn.getWidth();
        helper.assertTrue(logo.getWidth() == logo.getHeight() && logo.getWidth() == times * drawn.getWidth(),
                "the logo is " + logo.getWidth() + "x" + logo.getHeight() + ", no whole number of times the icon");
        for (int y = 0; y < logo.getHeight(); y++) {
            for (int x = 0; x < logo.getWidth(); x++) {
                helper.assertTrue(logo.getRGB(x, y) == drawn.getRGB(x / times, y / times), "the logo is not the tab's icon at " + x + ", " + y);
            }
        }
        helper.succeed();
    }

    /** {@code item/…} of {@code actualgenerators:item/…}. */
    private static String own(String path) {
        if (!path.startsWith(ActualGenerators.MODID + ":")) {
            throw new GameTestAssertException(path + " is none of our files");
        }
        return path.substring(ActualGenerators.MODID.length() + 1);
    }

    /** The picture the mods list shows, by the name the mod's own description gives it. */
    private static BufferedImage logo() {
        String name = ModList.get().getModContainerById(ActualGenerators.MODID).orElseThrow().getModInfo().getLogoFile()
                .orElseThrow(() -> new GameTestAssertException("the mod names no logo"));
        Path file = ModList.get().getModFileById(ActualGenerators.MODID).getFile().findResource(name);
        try (InputStream stream = Files.newInputStream(file)) {
            return ImageIO.read(stream);
        } catch (IOException failed) {
            throw new GameTestAssertException("cannot read the logo " + name + ": " + failed);
        }
    }
}
