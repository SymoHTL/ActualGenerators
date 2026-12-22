package dev.symo.actualgenerators.datagen;

import net.minecraft.world.item.Items;
import net.minecraft.tags.ItemTags;
import dev.symo.actualgenerators.ActualGenerators;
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
        tag(ModTags.Items.BLAST_FUEL).addTag(ItemTags.COALS).add(Items.COAL_BLOCK);
        tag(Tags.Items.TOOLS_WRENCH).add(ModItems.WRENCH.get());
        ores();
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
        dust(ModOres.SALT_DUSTS, ModOres.SALT.get());
    }

    /** A dust belongs to its own metal's tag and to the general one. */
    private void dust(TagKey<Item> tag, Item item) {
        tag(tag).add(item);
        tag(Tags.Items.DUSTS).addTag(tag);
    }
}
