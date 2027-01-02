package dev.symo.actualgenerators.datagen;

import net.minecraft.world.level.block.LiquidBlock;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.registry.ModTags;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import java.util.concurrent.CompletableFuture;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModOres;
import net.neoforged.neoforge.common.Tags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

public class ModBlockTagsProvider extends BlockTagsProvider {

    public ModBlockTagsProvider(PackOutput output,
                                CompletableFuture<HolderLookup.Provider> registries,
                                ExistingFileHelper existingFileHelper) {
        super(output, registries, ActualGenerators.MODID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider registries) {
        // Placed light sources a Photovore may eat. Deliberately conservative: no fire (it would
        // regrow off netherrack for free), no lava, no beacons or portals, nothing a player would
        // be upset to come back to. Packs can add or remove entries.
        tag(ModTags.Blocks.PHOTOVORE_FOOD).add(
                Blocks.TORCH, Blocks.WALL_TORCH,
                Blocks.SOUL_TORCH, Blocks.SOUL_WALL_TORCH,
                Blocks.REDSTONE_TORCH, Blocks.REDSTONE_WALL_TORCH,
                Blocks.LANTERN, Blocks.SOUL_LANTERN,
                Blocks.GLOWSTONE, Blocks.SEA_LANTERN,
                Blocks.SHROOMLIGHT, Blocks.JACK_O_LANTERN,
                Blocks.END_ROD,
                Blocks.OCHRE_FROGLIGHT, Blocks.VERDANT_FROGLIGHT, Blocks.PEARLESCENT_FROGLIGHT);

        tag(ModTags.Blocks.HEATING_COILS).add(ModBlocks.COPPER_HEATING_COIL.get(), ModBlocks.CONSTANTAN_HEATING_COIL.get());

        tag(ModTags.Blocks.TESLA_CORE).add(
                Blocks.COPPER_BLOCK, Blocks.EXPOSED_COPPER, Blocks.WEATHERED_COPPER, Blocks.OXIDIZED_COPPER,
                Blocks.WAXED_COPPER_BLOCK, Blocks.WAXED_EXPOSED_COPPER, Blocks.WAXED_WEATHERED_COPPER,
                Blocks.WAXED_OXIDIZED_COPPER);

        // What each of those is worth. A torch is a stick and a lump of coal; a froglight is a frog,
        // a magma cube and a lot of patience, and the Photovore pays the difference.
        tag(ModTags.Blocks.PHOTOVORE_FOOD_RICH).add(
                Blocks.GLOWSTONE, Blocks.SEA_LANTERN, Blocks.SHROOMLIGHT, Blocks.END_ROD);
        tag(ModTags.Blocks.PHOTOVORE_FOOD_PRECIOUS).add(
                Blocks.OCHRE_FROGLIGHT, Blocks.VERDANT_FROGLIGHT, Blocks.PEARLESCENT_FROGLIGHT);

        // What a Block Shifter leaves alone. What holds something of its own it leaves alone by
        // itself; this is for blocks another part of which does, and what other mods say must
        // not be moved. Packs add their own.
        tag(ModTags.Blocks.BLOCK_SHIFTER_REFUSED).addTag(Tags.Blocks.RELOCATION_NOT_SUPPORTED).add(ModBlocks.ARC_PYLON.get());

        // What a black hole does not eat and no Containment Cell closes over, beside what nobody can break: a wither's list is where
        // mods put their reinforced blocks, graves and dungeon walls. The two others say the same of their own blocks in tags of
        // their own. Packs add their own.
        tag(ModTags.Blocks.BLACK_HOLE_IMMUNE).addTag(BlockTags.WITHER_IMMUNE)
                .addOptionalTag(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("lootr", "containers"))
                .addOptionalTag(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("minecolonies", "indestructible"));

        // What a Harvester cuts beside crops, bushes, vines, melons and trees, which it knows by
        // what they are. Packs add their own.
        tag(ModTags.Blocks.HARVESTED_AT_FULL_AGE).add(Blocks.NETHER_WART, Blocks.COCOA);
        tag(ModTags.Blocks.HARVESTED_AS_COLUMN).add(Blocks.SUGAR_CANE, Blocks.CACTUS, Blocks.BAMBOO);

        // What another mod stands where a block was while it moves it: a pad on one waits for
        // what it turns into. Optional, so the tag loads without that mod. Packs add their own.
        tag(ModTags.Blocks.PAD_HOST_STAND_INS).addOptional(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("buildinggadgets2", "render_block"));

        // Every block of ours needs a correct tool to drop, and a pickaxe is only correct for
        // blocks in this tag: without it nothing we add would ever drop in survival.
        for (var holder : ModBlocks.BLOCKS.getEntries()) {
            if (!(holder.value() instanceof LiquidBlock)) {
                tag(BlockTags.MINEABLE_WITH_PICKAXE).add((Block) holder.value());
            }
        }
        ores();
    }

    /**
     * The ores under the common tags, so another mod's lead is lead and a pack's ore processing
     * takes ours, and under the pickaxe each asks for. A block of nine asks for its ore's.
     */
    private void ores() {
        for (ModOres.Metal metal : ModOres.METALS) {
            Block ore = metal.ore().get();
            Block deepslateOre = metal.deepslateOre().get();
            tag(metal.oreBlocks()).add(ore, deepslateOre);
            tag(Tags.Blocks.ORES).addTag(metal.oreBlocks());
            tag(Tags.Blocks.ORES_IN_GROUND_STONE).add(ore);
            tag(Tags.Blocks.ORES_IN_GROUND_DEEPSLATE).add(deepslateOre);
            tag(Tags.Blocks.ORE_RATES_SINGULAR).add(ore, deepslateOre);
            tag(metal.rawStorageBlocks()).add(metal.rawBlock().get());
            tag(Tags.Blocks.STORAGE_BLOCKS).addTag(metal.rawStorageBlocks());
            pick(metal.pick(), ore, deepslateOre, metal.rawBlock().get());
            tag(metal.storageBlocks()).add(metal.block().get());
            tag(Tags.Blocks.STORAGE_BLOCKS).addTag(metal.storageBlocks());
            pick(metal.pick(), metal.block().get());
        }
        tag(ModOres.SALT_ORE_BLOCKS).add(ModOres.ROCK_SALT.get());
        tag(Tags.Blocks.ORES).addTag(ModOres.SALT_ORE_BLOCKS);
        tag(Tags.Blocks.ORES_IN_GROUND_STONE).add(ModOres.ROCK_SALT.get());
        tag(Tags.Blocks.ORE_RATES_SINGULAR).add(ModOres.ROCK_SALT.get());
        tag(ModOres.SALT_STORAGE_BLOCKS).add(ModOres.SALT_BLOCK.get());
        tag(Tags.Blocks.STORAGE_BLOCKS).addTag(ModOres.SALT_STORAGE_BLOCKS);
        packedMaterials();
    }

    /** Nine of a material in a block, each under a name of its own and under the pickaxe a block of diamond asks for. */
    private void packedMaterials() {
        for (var block : ModBlocks.packedMaterials()) {
            TagKey<Block> own = ModTags.Blocks.common("storage_blocks/" + block.getId().getPath().replace("_block", ""));
            tag(own).add(block.get());
            tag(Tags.Blocks.STORAGE_BLOCKS).addTag(own);
            tag(BlockTags.NEEDS_IRON_TOOL).add(block.get());
        }
        tag(BlockTags.BEACON_BASE_BLOCKS).add(ModBlocks.DARMSTADTIUM_BLOCK.get(), ModBlocks.LONSDALEITE_BLOCK.get());
    }

    private void pick(ModOres.Pick pick, Block... blocks) {
        if (pick == ModOres.Pick.STONE) {
            tag(BlockTags.NEEDS_STONE_TOOL).add(blocks);
        } else if (pick == ModOres.Pick.IRON) {
            tag(BlockTags.NEEDS_IRON_TOOL).add(blocks);
        }
    }
}
