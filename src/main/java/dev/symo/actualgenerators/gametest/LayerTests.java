package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.NamePattern;
import dev.symo.actualgenerators.menu.Layers;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What lies on what in a window. That no window lifts by a number of its own is {@code checkWindowsShareTheirParts}. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class LayerTests {
    private LayerTests() {
    }

    /**
     * A sign on a picture of the filter preview lies on the picture and not below it: every picture
     * of the preview was lifted by 100, and an item stands 150 out by itself, so the sign at 200 lay
     * in it. Every picture stands at one depth, whatever it is of, and a sign, a number and a cross
     * lie on it, block pictures and their reach included.
     */
    @GameTest(template = "empty")
    public static void aSignOnAPictureLiesOverIt(GameTestHelper helper) {
        Map<String, FilterContents.Entry> entries = new LinkedHashMap<>();
        entries.put("an item", FilterContents.Entry.ofItem(new ItemStack(Items.STONE)));
        entries.put("a tag with an item for a picture", FilterContents.Entry.ofTag(ItemTags.LOGS.location()));
        entries.put("a tag with nothing in it", FilterContents.Entry.ofTag(ResourceLocation.fromNamespaceAndPath("nowhere", "nothing")));
        entries.put("a mod", FilterContents.Entry.ofMod(ActualGenerators.MODID));
        entries.put("a name", FilterContents.Entry.ofName(NamePattern.of("iron*")));
        entries.put("a fluid", FilterContents.Entry.ofFluid(new FluidStack(Fluids.WATER, 1000)));
        entries.put("a chemical", FilterContents.Entry.ofChemical(ResourceLocation.fromNamespaceAndPath("nowhere", "gas")));
        List<String> wrong = new ArrayList<>();
        int items = 0;
        for (Map.Entry<String, FilterContents.Entry> entry : entries.entrySet()) {
            boolean item = Layers.isItem(entry.getValue());
            items += item ? 1 : 0;
            float stands = Layers.lift(entry.getValue()) + (item ? Layers.ITEM : 0);
            if (stands != Layers.ITEM) {
                wrong.add(entry.getKey() + " stands at " + stands + ", not where an item does");
            }
            if (stands + (item ? Layers.ITEM_REACH : 0) >= Layers.ON_ITEM) {
                wrong.add("a sign on " + entry.getKey() + " lies in it: " + Layers.ON_ITEM + " and the picture reaches to "
                        + (stands + Layers.ITEM_REACH));
            }
        }
        float small = Layers.ITEM + Layers.ON_PICTURE;
        if (small - Layers.ITEM_REACH / 2 <= Layers.ITEM + 1 || small + Layers.ITEM_REACH / 2 >= Layers.ON_ITEM) {
            wrong.add("the small ore on a map does not lie between the map and its number: " + small);
        }
        if (Layers.LIGHT <= Layers.ON_ITEM) {
            wrong.add("the light under the mouse lies under the number of a cell");
        }
        if (Layers.OVERLAY <= Layers.SLOT + Layers.ITEM + Layers.ITEM_REACH) {
            wrong.add("a popover lies in the items of the slots");
        }
        helper.assertTrue(items >= 2, "entries with an item for a picture, only " + items);
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + String.join("; ", wrong));
        helper.succeed();
    }
}
