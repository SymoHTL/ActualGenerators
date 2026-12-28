package dev.symo.actualgenerators.processing;

import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.item.OreMapItem;
import dev.symo.actualgenerators.recipe.ChemicalRecipe;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * What lies under the bedrock of a chunk for a Drilling Rig: a few ores out of the drilling
 * recipes of the chunk's dimension, each with its share of what comes up, worked out from the
 * world's seed. The same chunk has the same ores for good and nothing is written down for it;
 * a data pack that changes the recipes changes what lies there.
 */
public final class ChunkOres {
    /** Apart from the heat pockets' roll, which starts from the same seed and chunk. */
    private static final long SALT = 0x5D1A7E02B3C94F61L;
    private static final List<Integer> SHARES = List.of(50, 25, 15, 10);

    /** One ore of a chunk and how much of what comes up is that one, against the shares of the others. */
    public record Ore(RecipeHolder<ChemicalRecipe> recipe, int share) {
    }

    private ChunkOres() {
    }

    /** The shipped shares, the most of one ore first: the server config's default list. */
    public static List<Integer> shippedShares() {
        return SHARES;
    }

    /** The largest share there is: the ores of a chunk are laid out in a list as long as all of them together. */
    private static final int LARGEST_SHARE = 1_000;
    private static final double HUNDREDTHS = 100;

    /** The shares the server's config gives the ores of a chunk now, each at least one. */
    static List<Integer> shares() {
        return scaled(ServerConfig.listOr(ServerConfig.RIG_ORE_SHARES, SHARES));
    }

    /** The same shares against each other, brought down together until none is over {@link #LARGEST_SHARE}. */
    public static List<Integer> scaled(List<Integer> shares) {
        int most = shares.stream().mapToInt(Integer::intValue).max().orElse(0);
        return shares.stream().map(share -> most <= LARGEST_SHARE ? Math.max(1, share)
                : Math.max(1, (int) ((long) share * LARGEST_SHARE / most))).toList();
    }

    /** The ores under a chunk, the most plentiful first; none in a dimension no drilling recipe names. */
    public static List<Ore> under(ServerLevel level, ChunkPos chunk) {
        return among(level.getRecipeManager().getAllRecipesFor(ChemicalRecipe.Kind.DRILLING.type()),
                level.dimension().location(), level.getSeed(), chunk);
    }

    /** {@link #under} for a dimension by its name and seed, out of these recipes. */
    public static List<Ore> among(List<RecipeHolder<ChemicalRecipe>> recipes, ResourceLocation dimension, long seed, ChunkPos chunk) {
        List<RecipeHolder<ChemicalRecipe>> there = new ArrayList<>();
        for (RecipeHolder<ChemicalRecipe> holder : recipes) {
            if (canBringUp(holder.value()) && holder.value().vein().dimensions().contains(dimension)) {
                there.add(holder);
            }
        }
        // In the order of their names: the recipe manager's own order is nobody's promise.
        there.sort(Comparator.comparing(holder -> holder.id().toString()));
        RandomSource random = RandomSource.create(seed ^ SALT ^ (chunk.toLong() * 0x9E3779B97F4A7C15L));
        List<Ore> ores = new ArrayList<>();
        for (int share : shares()) {
            if (there.isEmpty()) {
                break;
            }
            ores.add(new Ore(there.remove(pick(there, random)), share));
        }
        return ores;
    }

    /**
     * Whether a rig can bring this up: mud in, an item out, and nothing it has no door for. One
     * it can not is no ore of any chunk: its turn would never come to an end.
     */
    public static boolean canBringUp(ChemicalRecipe recipe) {
        return recipe.vein() != null && recipe.ingredients().isEmpty() && !recipe.fluidIngredients().isEmpty()
                && !recipe.results().isEmpty() && recipe.fluidResults().isEmpty();
    }

    /** Every item a rig of some chunk brings up, each once, in the order of their recipes' names: what there is an Ore Map for. */
    public static List<Item> all(RecipeManager recipes) {
        return recipes.getAllRecipesFor(ChemicalRecipe.Kind.DRILLING.type()).stream().filter(holder -> canBringUp(holder.value()))
                .sorted(Comparator.comparing(holder -> holder.id().toString()))
                .flatMap(holder -> holder.value().results().stream()).map(ItemStack::getItem).distinct().toList();
    }

    /** Whether this ore is one the map is for: any of what its recipe brings up. */
    public static boolean isOn(ItemStack map, Ore ore) {
        Item wanted = OreMapItem.ore(map);
        return wanted != null && ore.recipe().value().results().stream().anyMatch(result -> result.is(wanted));
    }

    /**
     * A chunk's ores with Ore Maps in the rig: each map adds {@code bonus} times its ore's own share to it, so two of one ore
     * add twice that. A map of an ore that is not there changes nothing, nothing is conjured up. Without a map that does
     * something they are the same ores.
     */
    public static List<Ore> mapped(List<Ore> ores, List<ItemStack> maps, double bonus) {
        int[] shares = new int[ores.size()];
        int divisor = 0;
        boolean changed = false;
        for (int index = 0; index < shares.length; index++) {
            Ore ore = ores.get(index);
            long found = maps.stream().filter(map -> isOn(map, ore)).count();
            changed |= found > 0 && bonus > 0;
            // In hundredths, so that a bonus of a half is one; what divides them all goes out again.
            shares[index] = (int) Math.min(Integer.MAX_VALUE, Math.round(ore.share() * HUNDREDTHS * (1 + found * bonus)));
            divisor = gcd(divisor, shares[index]);
        }
        if (!changed) {
            return ores;
        }
        List<Integer> scaled = new ArrayList<>();
        for (int share : shares) {
            scaled.add(share / divisor);
        }
        scaled = scaled(scaled);
        List<Ore> mapped = new ArrayList<>();
        for (int index = 0; index < shares.length; index++) {
            mapped.add(new Ore(ores.get(index).recipe(), scaled.get(index)));
        }
        return mapped;
    }

    /** What part of all that comes up is the ore at this place, in thousandths. */
    public static int permille(List<Ore> ores, int place) {
        long whole = 0;
        for (Ore ore : ores) {
            whole += ore.share();
        }
        return (int) Math.round(1000.0 * ores.get(place).share() / whole);
    }

    /**
     * The most of this ore a chunk can have without a map, as a part of all that comes up there: where it is
     * the chunk's first ore, in the dimension with the fewest others beside it.
     */
    public static double bestShare(List<RecipeHolder<ChemicalRecipe>> recipes, ChemicalRecipe recipe) {
        if (!canBringUp(recipe)) {
            return 0;
        }
        List<Integer> shares = shares();
        double best = 0;
        for (ResourceLocation dimension : recipe.vein().dimensions()) {
            long there = recipes.stream().map(RecipeHolder::value)
                    .filter(other -> canBringUp(other) && other.vein().dimensions().contains(dimension)).count();
            int most = 0;
            int whole = 0;
            for (int index = 0; index < Math.min(shares.size(), there); index++) {
                int share = shares.get(index);
                most = Math.max(most, share);
                whole += share;
            }
            best = Math.max(best, whole == 0 ? 0 : (double) most / whole);
        }
        return best;
    }

    private static int pick(List<RecipeHolder<ChemicalRecipe>> from, RandomSource random) {
        int whole = from.stream().mapToInt(holder -> holder.value().vein().weight()).sum();
        int left = random.nextInt(whole);
        for (int index = 0; index < from.size(); index++) {
            left -= from.get(index).value().vein().weight();
            if (left < 0) {
                return index;
            }
        }
        return from.size() - 1;
    }

    /**
     * The order the ores come up in, as places in the list: as long as the shares add up to over
     * what divides them all, each ore in it exactly as often as its share and spread out evenly,
     * so twenty lots bring up what a hundred would.
     */
    public static int[] order(List<Ore> ores) {
        int divisor = 0;
        for (Ore ore : ores) {
            divisor = gcd(divisor, ore.share());
        }
        int whole = 0;
        for (Ore ore : ores) {
            whole += ore.share() / divisor;
        }
        int[] order = new int[whole];
        int[] owed = new int[ores.size()];
        for (int turn = 0; turn < whole; turn++) {
            int most = 0;
            for (int index = 0; index < owed.length; index++) {
                owed[index] += ores.get(index).share() / divisor;
                if (owed[index] > owed[most]) {
                    most = index;
                }
            }
            owed[most] -= whole;
            order[turn] = most;
        }
        return order;
    }

    private static int gcd(int a, int b) {
        return b == 0 ? a : gcd(b, a % b);
    }
}
