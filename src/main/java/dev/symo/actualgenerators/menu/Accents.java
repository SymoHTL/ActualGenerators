package dev.symo.actualgenerators.menu;

import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

/**
 * The colour each machine's window is lit in: the line its name stands on, the corners of its glass, the key that is picked.
 * It is taken from the block's own picture, so a window says whose it is before a word of it is read. Beside the menus, so a
 * test sees that no machine is without one ({@code everyMachineHasAColourOfItsOwn}).
 */
public final class Accents {
    /** What belongs to no machine: the Logic Pads, their Filter, the overview. */
    public static final int PADS = WindowColours.ACCENT;
    /** The tools and the Arc Suit. */
    public static final int GEAR = 0xFF9FC4DC;
    public static final int COUPLER = 0xFF7FD0FF;

    private static final Map<String, Integer> OF = Map.ofEntries(
            Map.entry("corrosion_cell", 0xFFD88F5C),
            Map.entry("hydrostatic_generator", 0xFF4F9BE8),
            Map.entry("geothermal_tap", 0xFFE8622C),
            Map.entry("photovore", 0xFF6FBF4A),
            Map.entry("impact_dynamo", 0xFFE3B341),
            Map.entry("spawner_siphon", 0xFF45C4B0),
            Map.entry("enchantment_combustor", 0xFFA06BE0),
            Map.entry("crude_blast_furnace", 0xFFE08A3C),
            Map.entry("electric_blast_furnace", 0xFFF07A3C),
            Map.entry("refinery", 0xFF5FC8C0),
            Map.entry("chemical_reactor", 0xFF9BC84A),
            Map.entry("growth_chamber", 0xFF58C878),
            Map.entry("drilling_rig", 0xFFD8A04A),
            Map.entry("particle_collider", 0xFF7F92F5),
            Map.entry("tesla_array", 0xFF74A8FF),
            Map.entry("resonance_crusher", 0xFF5FB7E8),
            Map.entry("surge_bank", 0xFFF0C84A),
            Map.entry("crystal_charger", 0xFFE070C0),
            Map.entry("energy_injector", 0xFFFF6B5E),
            Map.entry("block_shifter", 0xFFB08CE8),
            Map.entry("harvester", 0xFFA8C84A),
            Map.entry("pump", 0xFF4FA8E8),
            Map.entry("arc_pylon", 0xFFC08CFF),
            Map.entry("flux_vault", 0xFF4FD0E8),
            Map.entry("stratum_tank", 0xFF6FA5EA),
            Map.entry("depot", 0xFFD8A860),
            Map.entry("containment_cell", 0xFF8A63E8),
            // The hatches, by what goes through them, whatever they are made of.
            Map.entry("item_input_hatch", 0xFFC8B08A),
            Map.entry("item_output_hatch", 0xFFC8B08A),
            Map.entry("fluid_input_hatch", 0xFF6FC3FF),
            Map.entry("fluid_output_hatch", 0xFF6FC3FF),
            Map.entry("energy_input_hatch", 0xFFFF6B5E),
            Map.entry("energy_output_hatch", 0xFFFF6B5E),
            Map.entry("redstone_hatch", 0xFFE5534B),
            // What a store's floor and crown take beside hatches.
            Map.entry("compression_add_on", 0xFF8FD0B0),
            Map.entry("void_add_on", 0xFF8A78E8),
            Map.entry("crafting_add_on", 0xFFC79A6A));

    private Accents() {
    }

    /** The colour of that block's window; a machine without a line in the table is lit as a pad is. */
    public static int of(Block block) {
        Integer own = own(block);
        return own == null ? PADS : own;
    }

    /** The line of that block, or of the plain hatch a hatch of a better metal is. */
    public static @Nullable Integer own(Block block) {
        String path = BuiltInRegistries.BLOCK.getKey(block).getPath();
        while (true) {
            Integer own = OF.get(path);
            int first = path.indexOf('_');
            if (own != null || !path.endsWith("_hatch") || first < 0) {
                return own;
            }
            path = path.substring(first + 1);
        }
    }
}
