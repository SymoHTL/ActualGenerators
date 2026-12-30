package dev.symo.actualgenerators.datagen;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.WornCurios;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;

import java.util.concurrent.CompletableFuture;

/**
 * The slot Curios gives every player for the Flux Coupler: what the slot is, and who has it. What goes into it is
 * the tag of its name ({@link WornCurios#FITS_COUPLER_SLOT}). Without that mod nothing reads these files.
 */
public class CuriosSlotProvider implements DataProvider {
    /** Curios draws it into the empty slot, out of {@code textures/slot} of any mod. */
    public static final ResourceLocation ICON = ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "slot/empty_flux_coupler_slot");

    private final PackOutput.PathProvider slots;
    private final PackOutput.PathProvider entities;

    public CuriosSlotProvider(PackOutput output) {
        this.slots = output.createPathProvider(PackOutput.Target.DATA_PACK, WornCurios.MOD + "/slots");
        this.entities = output.createPathProvider(PackOutput.Target.DATA_PACK, WornCurios.MOD + "/entities");
    }

    @Override
    public CompletableFuture<?> run(CachedOutput output) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, WornCurios.COUPLER_SLOT);
        JsonObject slot = new JsonObject();
        // Between its belt (180) and its charm (200).
        slot.addProperty("order", 190);
        slot.addProperty("size", 1);
        slot.addProperty("icon", ICON.toString());
        slot.add("validators", listOf(WornCurios.MOD + ":tag"));
        // Nothing of it is drawn on the player, so there is nothing to hide.
        slot.addProperty("render_toggle", false);

        JsonObject has = new JsonObject();
        has.add("entities", listOf("minecraft:player"));
        has.add("slots", listOf(WornCurios.COUPLER_SLOT));
        return CompletableFuture.allOf(DataProvider.saveStable(output, slot, slots.json(id)), DataProvider.saveStable(output, has, entities.json(id)));
    }

    private static JsonArray listOf(String only) {
        JsonArray list = new JsonArray();
        list.add(only);
        return list;
    }

    @Override
    public String getName() {
        return "Actual Generators: the slot in Curios";
    }
}
