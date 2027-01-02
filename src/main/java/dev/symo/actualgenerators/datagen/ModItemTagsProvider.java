package dev.symo.actualgenerators.datagen;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.tags.ItemTags;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.WornCurios;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.registry.ModOres;
import dev.symo.actualgenerators.registry.ModTags;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * The common tags the mod's own materials belong to.
 *
 * <p>Dusts go under {@code c:dusts/<metal>} rather than being referenced by item, so a pack that
 * already has another mod's iron dust smelts either one, and another mod's furnace recipe takes
 * ours.
 */
public class ModItemTagsProvider extends ItemTagsProvider {

    public ModItemTagsProvider(PackOutput output,
                               CompletableFuture<HolderLookup.Provider> registries,
                               CompletableFuture<TagsProvider.TagLookup<Block>> blockTags,
                               ExistingFileHelper existingFileHelper) {
        super(output, registries, blockTags, ActualGenerators.MODID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider registries) {
        dust(ModTags.Items.DUSTS_IRON, ModItems.IRON_DUST.get());
        dust(ModTags.Items.DUSTS_COPPER, ModItems.COPPER_DUST.get());
        dust(ModTags.Items.DUSTS_GOLD, ModItems.GOLD_DUST.get());
        dust(ModTags.Items.DUSTS_COAL, ModItems.COAL_DUST.get());
        dust(ModTags.Items.DUSTS_CALCITE, ModItems.CALCITE_DUST.get());
        tag(ModTags.Items.INGOTS_STEEL).add(ModItems.STEEL_INGOT.get());
        tag(Tags.Items.INGOTS).addTag(ModTags.Items.INGOTS_STEEL);
        tag(ModTags.Items.SILICON).add(ModItems.SILICON.get());
        tag(ModTags.Items.INGOTS_CONSTANTAN).add(ModItems.CONSTANTAN_INGOT.get());
        tag(Tags.Items.INGOTS).addTag(ModTags.Items.INGOTS_CONSTANTAN);
        tag(ModTags.Items.INGOTS_DARMSTADTIUM).add(ModItems.DARMSTADTIUM_INGOT.get());
        tag(Tags.Items.INGOTS).addTag(ModTags.Items.INGOTS_DARMSTADTIUM);
        tag(ModTags.Items.NUGGETS_DARMSTADTIUM).add(ModItems.DARMSTADTIUM_NUGGET.get());
        tag(ModTags.Items.NUGGETS_LONSDALEITE).add(ModItems.LONSDALEITE_NUGGET.get());
        tag(Tags.Items.NUGGETS).addTag(ModTags.Items.NUGGETS_DARMSTADTIUM).addTag(ModTags.Items.NUGGETS_LONSDALEITE);
        tag(ModTags.Items.GEMS_LONSDALEITE).add(ModItems.LONSDALEITE.get());
        tag(Tags.Items.GEMS).addTag(ModTags.Items.GEMS_LONSDALEITE);
        compressedDiamonds();
        tag(ModTags.Items.BLAST_FUEL).addTag(ItemTags.COALS).add(Items.COAL_BLOCK);
        tag(Tags.Items.TOOLS_WRENCH).add(ModItems.WRENCH.get());
        tag(WornCurios.FITS_COUPLER_SLOT).add(ModItems.FLUX_COUPLER.get());
        gear();
        ores();
    }

    /**
     * Our three steps of packed diamond and the same step of the mods that pack any block in nines: one of
     * theirs is worth exactly one of ours. None of those mods has to be there.
     */
    private void compressedDiamonds() {
        List<TagKey<Item>> steps = List.of(ModTags.Items.COMPRESSED_DIAMOND, ModTags.Items.DOUBLE_COMPRESSED_DIAMOND, ModTags.Items.TRIPLE_COMPRESSED_DIAMOND);
        List<Item> ours = List.of(ModItems.COMPRESSED_DIAMOND.get(), ModItems.DOUBLE_COMPRESSED_DIAMOND.get(), ModItems.TRIPLE_COMPRESSED_DIAMOND.get());
        for (int step = 0; step < steps.size(); step++) {
            tag(steps.get(step)).add(ours.get(step))
                    .addOptional(ResourceLocation.fromNamespaceAndPath("allthecompressed", "diamond_block_" + (step + 1) + "x"))
                    .addOptional(ResourceLocation.fromNamespaceAndPath("compressedblocks", "c" + step + "_diamond_block"))
                    .addOptional(ResourceLocation.fromNamespaceAndPath("compressium", "diamond_" + (step + 1)));
        }
    }

    /**
     * What the game and other mods ask a tool's tag for: which enchantments go on it, whether a
     * tree or a sheep takes it, whether a mob wears it.
     */
    private void gear() {
        tag(ItemTags.PICKAXES).add(ModItems.TUNING_DRILL.get());
        tag(ItemTags.SHOVELS).add(ModItems.TUNING_DRILL.get());
        // The game lists its own pickaxes one by one here: only these get the whole of an amethyst cluster.
        tag(ItemTags.CLUSTER_MAX_HARVESTABLES).add(ModItems.TUNING_DRILL.get());
        tag(Tags.Items.MINING_TOOL_TOOLS).add(ModItems.TUNING_DRILL.get());
        tag(ItemTags.AXES).add(ModItems.ARC_CUTTER.get());
        tag(Tags.Items.TOOLS_SHEAR).add(ModItems.ARC_CUTTER.get());
        tag(Tags.Items.MELEE_WEAPON_TOOLS).add(ModItems.ARC_CUTTER.get());
        tag(Tags.Items.RANGED_WEAPON_TOOLS).add(ModItems.ARC_CASTER.get());
        tag(ItemTags.HEAD_ARMOR).add(ModItems.ARC_HELMET.get());
        tag(ItemTags.CHEST_ARMOR).add(ModItems.ARC_CHESTPLATE.get());
        tag(ItemTags.LEG_ARMOR).add(ModItems.ARC_LEGGINGS.get());
        tag(ItemTags.FOOT_ARMOR).add(ModItems.ARC_BOOTS.get());
        // A trim is cut for the game's own armour and lies on none of the suit's boxes: a smithing table would take the template
        // and nothing would be seen of it.
        ModItems.arcSuit().forEach(piece -> tag(ItemTags.TRIMMABLE_ARMOR).remove(piece.get()));
    }

    /** The ores' items: the blocks' tags copied over, then the lump, the dust and the ingot. */
    private void ores() {
        copy(Tags.Blocks.ORES, Tags.Items.ORES);
        copy(Tags.Blocks.ORES_IN_GROUND_STONE, Tags.Items.ORES_IN_GROUND_STONE);
        copy(Tags.Blocks.ORES_IN_GROUND_DEEPSLATE, Tags.Items.ORES_IN_GROUND_DEEPSLATE);
        copy(Tags.Blocks.ORE_RATES_SINGULAR, Tags.Items.ORE_RATES_SINGULAR);
        copy(Tags.Blocks.STORAGE_BLOCKS, Tags.Items.STORAGE_BLOCKS);
        for (ModOres.Metal metal : ModOres.METALS) {
            copy(metal.oreBlocks(), metal.ores());
            copy(metal.rawStorageBlocks(), metal.rawStorage());
            tag(metal.raws()).add(metal.raw().get());
            tag(Tags.Items.RAW_MATERIALS).addTag(metal.raws());
            copy(metal.storageBlocks(), metal.storage());
            dust(metal.dusts(), metal.dust().get());
            tag(metal.ingots()).add(metal.ingot().get());
            tag(Tags.Items.INGOTS).addTag(metal.ingots());
        }
        copy(ModOres.SALT_ORE_BLOCKS, ModOres.SALT_ORES);
        copy(ModOres.SALT_STORAGE_BLOCKS, ModOres.SALT_STORAGE);
        for (var block : ModBlocks.packedMaterials()) {
            String own = "storage_blocks/" + block.getId().getPath().replace("_block", "");
            copy(ModTags.Blocks.common(own), ModTags.Items.common(own));
        }
        dust(ModOres.SALT_DUSTS, ModOres.SALT.get());
    }

    /** A dust belongs to its own metal's tag and to the general one. */
    private void dust(TagKey<Item> tag, Item item) {
        tag(tag).add(item);
        tag(Tags.Items.DUSTS).addTag(tag);
    }
}
