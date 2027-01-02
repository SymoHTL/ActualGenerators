package dev.symo.actualgenerators.logistics;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * A block, a plant, a tree, a fluid or a mob of the world as the Filter in a machine sees it: what it is called itself, its own tags,
 * and the items that stand for it. Those are a block's item, a plant's seed and all it drops, a fluid's bucket, a mob's spawn egg.
 *
 * <p>An entry for one thing or a tag is held against all of them, one for a name against what each is called. One for a mod asks where
 * the thing itself is from: a plant of one mod may well drop something of another.
 */
public final class WorldThing {
    private final List<ThingNames> itself = new ArrayList<>();
    private final List<Predicate<ResourceLocation>> tagged = new ArrayList<>();
    private final List<ItemStack> items = new ArrayList<>();
    private final List<ThingNames> itemNames = new ArrayList<>();
    private @Nullable FluidStack fluid;

    private WorldThing() {
    }

    /** A block that stands somewhere, and the item it is got by ({@link #itemOf}). */
    public static WorldThing ofBlock(Block block, ItemStack item) {
        return new WorldThing().andBlock(block).andItem(item);
    }

    public static WorldThing ofFluid(Fluid fluid) {
        WorldThing thing = new WorldThing();
        thing.fluid = new FluidStack(fluid, 1000);
        thing.itself.add(ThingNames.of(thing.fluid));
        return thing.andItem(new ItemStack(fluid.getBucket()));
    }

    /** Whether an entry is about a fluid, whichever there are. */
    static Predicate<FilterContents.Entry> aboutAFluid() {
        List<WorldThing> all = BuiltInRegistries.FLUID.stream().filter(fluid -> fluid.isSource(fluid.defaultFluidState())).map(WorldThing::ofFluid).toList();
        return entry -> all.stream().anyMatch(fluid -> fluid.fits(entry));
    }

    public static WorldThing ofMob(EntityType<?> kind) {
        WorldThing thing = new WorldThing();
        thing.itself.add(ThingNames.of(EntityType.getKey(kind), kind::getDescription));
        thing.tagged.add(tag -> kind.is(TagKey.create(Registries.ENTITY_TYPE, tag)));
        return thing.andItem(eggOf(kind));
    }

    /** One more block that is part of it, such as the fruit at a stem's end; nothing for none. */
    public WorldThing andBlock(@Nullable Block block) {
        if (block != null) {
            itself.add(ThingNames.of(BuiltInRegistries.BLOCK.getKey(block), block::getName));
            BlockState state = block.defaultBlockState();
            tagged.add(tag -> state.is(TagKey.create(Registries.BLOCK, tag)));
            andItem(new ItemStack(block));
        }
        return this;
    }

    /** One more item that stands for it. */
    public WorldThing andItem(ItemStack stack) {
        if (!stack.isEmpty() && items.stream().noneMatch(known -> ItemStack.isSameItemSameComponents(known, stack))) {
            ItemStack one = stack.copyWithCount(1);
            items.add(one);
            itemNames.add(ThingNames.of(one));
        }
        return this;
    }

    public WorldThing andItems(List<ItemStack> stacks) {
        stacks.forEach(this::andItem);
        return this;
    }

    /** The egg a mob comes out of; nothing where it has none. */
    public static ItemStack eggOf(EntityType<?> kind) {
        SpawnEggItem egg = SpawnEggItem.byId(kind);
        return egg == null ? ItemStack.EMPTY : new ItemStack(egg);
    }

    /**
     * The item a block is got by: its own, and for one that has none (a potted plant) what a player picks it as. Some have neither.
     *
     * @param pos where a block of another mod may look round; it need not stand there
     */
    public static ItemStack itemOf(LevelReader level, BlockPos pos, BlockState state) {
        Item item = state.getBlock().asItem();
        if (item != Items.AIR) {
            return new ItemStack(item);
        }
        try {
            return state.getBlock().getCloneItemStack(level, pos, state);
        } catch (RuntimeException | LinkageError onlyWhereItStands) {
            // Another mod's block that reads more than its state: it goes by its name alone.
            return ItemStack.EMPTY;
        }
    }

    /** The entry that lists the block that stands there: the item it is got by, else its own id. */
    public static FilterContents.Entry entryOf(LevelReader level, BlockPos pos, BlockState state) {
        return entryOf(itemOf(level, pos, state), BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }

    /** The entry that lists a kind of mob: its spawn egg, else its own id. */
    public static FilterContents.Entry entryOf(EntityType<?> kind) {
        return entryOf(eggOf(kind), EntityType.getKey(kind));
    }

    private static FilterContents.Entry entryOf(ItemStack item, ResourceLocation id) {
        if (!item.isEmpty()) {
            return FilterContents.Entry.ofItem(item);
        }
        // With a star before it the whole id has to fit, and one that is longer than a name may be is told by its end.
        String whole = id.toString();
        return FilterContents.Entry.ofName(NamePattern.of("*" + whole.substring(Math.max(0, whole.length() + 1 - NamePattern.LONGEST))));
    }

    /** Whether the entry is about it, whichever way it counts. */
    boolean fits(FilterContents.Entry entry) {
        return switch (entry.kind()) {
            case EXACT -> standsInFor(entry);
            case TAG -> standsInFor(entry) || entry.tag().isPresent() && entry.terms().meets(itself.getFirst())
                    && tagged.stream().anyMatch(has -> has.test(entry.tag().get()));
            case MOD -> itself.stream().anyMatch(names -> names.id().getNamespace().equals(entry.mod().orElse("")) && entry.terms().meets(names));
            case NAME -> standsInFor(entry) || itself.stream().anyMatch(names -> entry.terms().meets(names));
            // What stands in the world is neither worn nor enchanted.
            case DAMAGED, ENCHANTED -> false;
        };
    }

    private boolean standsInFor(FilterContents.Entry entry) {
        for (int item = 0; item < items.size(); item++) {
            if (entry.matches(items.get(item), itemNames.get(item))) {
                return true;
            }
        }
        return fluid != null && entry.matches(fluid, itself.getFirst());
    }
}
