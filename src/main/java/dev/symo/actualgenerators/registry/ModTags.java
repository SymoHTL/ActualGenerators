package dev.symo.actualgenerators.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.tags.FluidTags;
import dev.symo.actualgenerators.ActualGenerators;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/** Tags the mod defines. Anything a machine treats as food or fuel goes through one of these. */
public final class ModTags {

    private ModTags() {
    }

    /** Common tags the mod's own materials live under, so other mods' equivalents work. */
    public static final class Items {
        public static final TagKey<Item> DUSTS_IRON = common("dusts/iron");
        public static final TagKey<Item> DUSTS_COPPER = common("dusts/copper");
        public static final TagKey<Item> DUSTS_GOLD = common("dusts/gold");
        public static final TagKey<Item> DUSTS_COAL = common("dusts/coal");
        public static final TagKey<Item> DUSTS_CALCITE = common("dusts/calcite");
        public static final TagKey<Item> INGOTS_STEEL = common("ingots/steel");
        /** What the Electric Blast Furnace makes of quartz and carbon; AE2's silicon is under it too. */
        public static final TagKey<Item> SILICON = common("silicon");
        public static final TagKey<Item> INGOTS_CONSTANTAN = common("ingots/constantan");
        public static final TagKey<Item> INGOTS_DARMSTADTIUM = common("ingots/darmstadtium");
        public static final TagKey<Item> NUGGETS_DARMSTADTIUM = common("nuggets/darmstadtium");
        public static final TagKey<Item> STORAGE_BLOCKS_DARMSTADTIUM = common("storage_blocks/darmstadtium");
        public static final TagKey<Item> GEMS_LONSDALEITE = common("gems/lonsdaleite");
        public static final TagKey<Item> NUGGETS_LONSDALEITE = common("nuggets/lonsdaleite");
        public static final TagKey<Item> STORAGE_BLOCKS_LONSDALEITE = common("storage_blocks/lonsdaleite");
        /**
         * Nine Blocks of Diamond in one block, whoever made it: other mods have the same three steps, and a crafting grid
         * with two recipes for the same nine blocks gives only one of the two. Datapack-editable.
         */
        public static final TagKey<Item> COMPRESSED_DIAMOND = ours("compressed_diamond");
        public static final TagKey<Item> DOUBLE_COMPRESSED_DIAMOND = ours("double_compressed_diamond");
        public static final TagKey<Item> TRIPLE_COMPRESSED_DIAMOND = ours("triple_compressed_diamond");
        /** What a blast furnace burns: any coal, and a block of it for nine. Datapack-editable. */
        public static final TagKey<Item> BLAST_FUEL = ours("blast_fuel");

        private Items() {
        }

        /** {@code c:<name>}: the tag another mod's equivalent is under too. */
        public static TagKey<Item> common(String name) {
            return ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", name));
        }

        private static TagKey<Item> ours(String name) {
            return ItemTags.create(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, name));
        }
    }

    public static final class Entities {
        /** Whoever and whatever a black hole neither pulls at nor hurts nor eats. */
        public static final TagKey<EntityType<?>> BLACK_HOLE_IMMUNE = TagKey.create(Registries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "black_hole_immune"));

        private Entities() {
        }
    }

    public static final class Effects {
        /** What the Arc Suit's Purifier takes off its wearer. */
        public static final TagKey<MobEffect> PURIFIED = TagKey.create(Registries.MOB_EFFECT,
                ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "purified"));

        private Effects() {
        }
    }

    public static final class Fluids {
        /** What a Pump draws from without end once a pool of it is large enough: water and lava, and what a pack adds. */
        public static final TagKey<Fluid> ENDLESS_IN_LARGE_POOLS = tag("endless_in_large_pools");
        /** The chemicals under the common names other mods use, so their ethanol runs our Refinery and ours their machines. */
        public static final TagKey<Fluid> ETHANOL = common("ethanol");
        public static final TagKey<Fluid> ETHYLENE = common("ethylene");
        public static final TagKey<Fluid> BRINE = common("brine");
        /**
         * The brine the Refinery splits into the sludge Corium is made of: our own and no other mod's, so there is no Corium
         * without a Geothermal Fissure Tap. A pack that wants it otherwise adds to this tag.
         */
        public static final TagKey<Fluid> THERMAL_BRINE = tag("thermal_brine");

        /** Experience as a fluid, under the name the mods that have one share. */
        public static final TagKey<Fluid> EXPERIENCE = common("experience");

        private Fluids() {
        }

        private static TagKey<Fluid> common(String name) {
            return FluidTags.create(ResourceLocation.fromNamespaceAndPath("c", name));
        }

        private static TagKey<Fluid> tag(String name) {
            return FluidTags.create(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, name));
        }
    }

    public static final class Blocks {
        /**
         * What a Photovore will graze on. A whitelist rather than "anything that glows", so it
         * never eats a beacon, a portal, or a lava lake — and so packs can decide what counts.
         */
        public static final TagKey<Block> PHOTOVORE_FOOD = tag("photovore_food");

        /**
         * What may stand in the middle of a Tesla Array's rods: any copper block, at any stage of
         * its weathering and waxed or not. All eight, deliberately — an array whose core went
         * green with age and came apart because of it would be a bug, not a feature.
         */
        public static final TagKey<Block> TESLA_CORE = tag("tesla_core");
        /** What stands in an Electric Blast Furnace's coil courses: every grade of heating coil. */
        public static final TagKey<Block> HEATING_COILS = tag("heating_coils");

        /**
         * What a light source is worth over a plain one. Light level cannot price food — a torch
         * and a block of glowstone are one light level apart and nothing like one recipe apart —
         * so the value ladder is these two tags, and a pack owns both.
         */
        public static final TagKey<Block> PHOTOVORE_FOOD_RICH = tag("photovore_food/rich");
        public static final TagKey<Block> PHOTOVORE_FOOD_PRECIOUS = tag("photovore_food/precious");

        /**
         * Blocks another mod puts where a block was for a moment while it moves or swaps it
         * (Building Gadgets' render block, which shrinks for a second where a cut block stood).
         * A pad whose block became one of these waits: the stand-in turns into air, and the pad
         * comes off as it always did, or into a block, and the pad looks at that. Without the
         * wait a wall cut out by a gadget lost every pad five ticks before the gadget reached it.
         */
        public static final TagKey<Block> PAD_HOST_STAND_INS = tag("pad_host_stand_ins");

        /** Blocks a Block Shifter leaves standing and never sets, whatever it could do with them. */
        public static final TagKey<Block> BLOCK_SHIFTER_REFUSED = tag("block_shifter_refused");

        /** What a black hole leaves standing, in a cell or not, and what no cell closes over: what a wither cannot break either, and what a pack adds. */
        public static final TagKey<Block> BLACK_HOLE_IMMUNE = tag("black_hole_immune");

        /** Plants a Harvester takes at the last value of their {@code age} and sets back to the first: nether wart. */
        public static final TagKey<Block> HARVESTED_AT_FULL_AGE = tag("harvested_at_full_age");
        /** Plants that grow by stacking, which a Harvester cuts down to their lowest block: sugar cane. */
        public static final TagKey<Block> HARVESTED_AS_COLUMN = tag("harvested_as_column");

        private Blocks() {
        }

        private static TagKey<Block> tag(String name) {
            return BlockTags.create(ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, name));
        }

        /** {@code c:<name>}: the tag another mod's equivalent is under too. */
        public static TagKey<Block> common(String name) {
            return BlockTags.create(ResourceLocation.fromNamespaceAndPath("c", name));
        }
    }
}
