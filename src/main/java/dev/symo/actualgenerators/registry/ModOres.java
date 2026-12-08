package dev.symo.actualgenerators.registry;

import net.minecraft.tags.TagKey;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The ores and what comes out of them (Symo's go and the numbers: {@code design/ores.md}).
 *
 * <p>One row a material. Everything that has to exist per ore -- the model, the loot table, the
 * tags, the recipes, the vein, the name -- is a loop over {@link #METALS} in the provider for it,
 * so a sixth ore is one line here and a texture. The blocks and items go into
 * {@link ModBlocks#BLOCKS} and {@link ModItems#ITEMS}, so everything that walks those two
 * registers (the pickaxe tag, the loot tables' known blocks, the craftability gate) sees them.
 *
 * <p>Wolframite and bauxite stop at the raw lump and its block: what they become is the Electric
 * Blast Furnace's, and tungsten and aluminium are registered with it. Their ore has to be in the
 * world before a pack's world is made, which is why they are here already.
 */
public final class ModOres {

    /** The least pickaxe that gets a drop; the vanilla ore each mirrors sets it. */
    public enum Pick { ANY, STONE, IRON }

    /**
     * @param tag     the material's name in the {@code c:} tags: wolframite is {@code tungsten}
     *                there and bauxite {@code aluminum}, so a pack's ore processing takes ours
     * @param display the name in front of "Ore": "Lead"
     * @param dust    null where nothing of ours smelts the ore yet, and so for ingot and block
     */
    public record Metal(String name, String tag, String display, Pick pick,
                        DeferredBlock<Block> ore, DeferredBlock<Block> deepslateOre,
                        DeferredItem<Item> raw, DeferredBlock<Block> rawBlock,
                        @Nullable DeferredItem<Item> dust, @Nullable DeferredItem<Item> ingot,
                        @Nullable DeferredBlock<Block> block) {

        /** Whether a furnace of ours turns it into an ingot. */
        public boolean smelts() {
            return ingot != null;
        }

        public TagKey<Block> oreBlocks() {
            return ModTags.Blocks.common("ores/" + tag);
        }

        public TagKey<Item> ores() {
            return ModTags.Items.common("ores/" + tag);
        }

        public TagKey<Item> raws() {
            return ModTags.Items.common("raw_materials/" + tag);
        }

        public TagKey<Item> dusts() {
            return ModTags.Items.common("dusts/" + tag);
        }

        public TagKey<Item> ingots() {
            return ModTags.Items.common("ingots/" + tag);
        }

        public TagKey<Block> rawStorageBlocks() {
            return ModTags.Blocks.common("storage_blocks/raw_" + tag);
        }

        public TagKey<Item> rawStorage() {
            return ModTags.Items.common("storage_blocks/raw_" + tag);
        }

        public TagKey<Block> storageBlocks() {
            return ModTags.Blocks.common("storage_blocks/" + tag);
        }

        public TagKey<Item> storage() {
            return ModTags.Items.common("storage_blocks/" + tag);
        }
    }

    public static final Metal LEAD = metal("lead", "lead", "Lead", Pick.STONE, MapColor.COLOR_GRAY, true);
    public static final Metal NICKEL = metal("nickel", "nickel", "Nickel", Pick.IRON, MapColor.SAND, true);
    public static final Metal SILVER = metal("silver", "silver", "Silver", Pick.IRON, MapColor.CLAY, true);
    public static final Metal WOLFRAMITE = metal("wolframite", "tungsten", "Wolframite", Pick.IRON, MapColor.COLOR_BLACK, false);
    public static final Metal BAUXITE = metal("bauxite", "aluminum", "Bauxite", Pick.STONE, MapColor.TERRACOTTA_RED, false);

    public static final List<Metal> METALS = List.of(LEAD, NICKEL, SILVER, WOLFRAMITE, BAUXITE);

    /** The rock itself: it replaces stone, has no deepslate form, and drops Salt like coal ore drops coal. */
    public static final DeferredBlock<Block> ROCK_SALT = ModBlocks.BLOCKS.registerBlock(
            "rock_salt",
            properties -> new DropExperienceBlock(UniformInt.of(0, 2), properties),
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_WHITE)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .requiresCorrectToolForDrops()
                    .strength(1.5F, 3.0F)
                    .sound(SoundType.CALCITE));

    public static final DeferredItem<Item> SALT = ModItems.ITEMS.registerSimpleItem("salt");

    public static final DeferredBlock<Block> SALT_BLOCK = ModBlocks.BLOCKS.registerSimpleBlock(
            "salt_block",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.QUARTZ)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .requiresCorrectToolForDrops()
                    .strength(1.5F, 3.0F)
                    .sound(SoundType.CALCITE));

    public static final TagKey<Block> SALT_ORE_BLOCKS = ModTags.Blocks.common("ores/salt");
    public static final TagKey<Item> SALT_ORES = ModTags.Items.common("ores/salt");
    public static final TagKey<Item> SALT_DUSTS = ModTags.Items.common("dusts/salt");
    public static final TagKey<Block> SALT_STORAGE_BLOCKS = ModTags.Blocks.common("storage_blocks/salt");
    public static final TagKey<Item> SALT_STORAGE = ModTags.Items.common("storage_blocks/salt");

    static {
        ModItems.ITEMS.registerSimpleBlockItem(ROCK_SALT);
        ModItems.ITEMS.registerSimpleBlockItem(SALT_BLOCK);
    }

    private ModOres() {
    }

    /**
     * Loads this class, and with it every registration above. The mod's constructor calls it
     * before the registers are handed to the event bus: nothing else touches this class that
     * early, and an entry added after the registry event has fired is an entry that is not there.
     */
    public static void init() {
    }

    /** Everything here, in the order the creative tab shows it. */
    public static List<ItemLike> everything() {
        List<ItemLike> out = new ArrayList<>();
        for (Metal metal : METALS) {
            out.add(metal.ore());
            out.add(metal.deepslateOre());
            out.add(metal.raw());
            out.add(metal.rawBlock());
            if (metal.smelts()) {
                out.add(metal.dust());
                out.add(metal.ingot());
                out.add(metal.block());
            }
        }
        out.add(ROCK_SALT);
        out.add(SALT);
        out.add(SALT_BLOCK);
        return out;
    }

    /**
     * The blocks mirror the vanilla ore each was "found like": an ore is iron ore's block (3.0
     * to break, deepslate 4.5), a block of raw or of metal is the block of raw iron or of iron.
     */
    private static Metal metal(String name, String tag, String display, Pick pick, MapColor colour, boolean smelts) {
        DeferredBlock<Block> ore = ModBlocks.BLOCKS.registerBlock(
                name + "_ore",
                properties -> new DropExperienceBlock(ConstantInt.of(0), properties),
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.STONE)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .requiresCorrectToolForDrops()
                        .strength(3.0F, 3.0F));
        DeferredBlock<Block> deepslateOre = ModBlocks.BLOCKS.registerBlock(
                "deepslate_" + name + "_ore",
                properties -> new DropExperienceBlock(ConstantInt.of(0), properties),
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.DEEPSLATE)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .requiresCorrectToolForDrops()
                        .strength(4.5F, 3.0F)
                        .sound(SoundType.DEEPSLATE));
        DeferredBlock<Block> rawBlock = ModBlocks.BLOCKS.registerSimpleBlock(
                "raw_" + name + "_block",
                BlockBehaviour.Properties.of()
                        .mapColor(colour)
                        .instrument(NoteBlockInstrument.BASEDRUM)
                        .requiresCorrectToolForDrops()
                        .strength(5.0F, 6.0F));
        DeferredItem<Item> raw = ModItems.ITEMS.registerSimpleItem("raw_" + name);
        ModItems.ITEMS.registerSimpleBlockItem(ore);
        ModItems.ITEMS.registerSimpleBlockItem(deepslateOre);
        ModItems.ITEMS.registerSimpleBlockItem(rawBlock);

        DeferredItem<Item> dust = null;
        DeferredItem<Item> ingot = null;
        DeferredBlock<Block> block = null;
        if (smelts) {
            dust = ModItems.ITEMS.registerSimpleItem(name + "_dust");
            ingot = ModItems.ITEMS.registerSimpleItem(name + "_ingot");
            block = ModBlocks.BLOCKS.registerSimpleBlock(
                    name + "_block",
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .instrument(NoteBlockInstrument.IRON_XYLOPHONE)
                            .requiresCorrectToolForDrops()
                            .strength(5.0F, 6.0F)
                            .sound(SoundType.METAL));
            ModItems.ITEMS.registerSimpleBlockItem(block);
        }
        return new Metal(name, tag, display, pick, ore, deepslateOre, raw, rawBlock, dust, ingot, block);
    }
}
