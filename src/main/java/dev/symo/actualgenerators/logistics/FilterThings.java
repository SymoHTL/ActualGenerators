package dev.symo.actualgenerators.logistics;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Everything the game has, to look a filter entry up in: what stands under a tag, a mod or a name, which mods
 * have anything a pad could carry, which tags there are, and which mobs.
 *
 * <p>Only the filter's window asks it, and holds one while it is open: the list of all things is made on the
 * first question (a big pack has thirty thousand), an answer is kept until the question changes, and all of
 * it goes with the window. A pad at work never comes here; it asks {@link FilterLookup}.
 */
public final class FilterThings {
    private static final int ANSWERS_KEPT = 64;

    private record Thing(FilterContents.Entry picture, ThingNames names) {
    }

    /**
     * One kind of mob, as it is listed.
     *
     * @param egg the picture of it; nothing where it has none
     */
    public record Mob(EntityType<?> kind, String name, ResourceLocation id, ItemStack egg) {
        /** The entry that lists it: the one a Filter writes that is used on it. */
        public FilterContents.Entry entry() {
            return WorldThing.entryOf(kind);
        }
    }

    /** What of the world an entry fits that no pad carries: the mobs, and whether there is a block. */
    private record InTheWorld(List<Mob> mobs, boolean blocks) {
        private static final InTheWorld NOTHING = new InTheWorld(List.of(), false);
    }

    private final Map<FilterContents.Entry, List<FilterContents.Entry>> answers = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<FilterContents.Entry, List<FilterContents.Entry>> eldest) {
            return size() > ANSWERS_KEPT;
        }
    };
    private final Map<FilterContents.Entry, InTheWorld> worldAnswers = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<FilterContents.Entry, InTheWorld> eldest) {
            return size() > ANSWERS_KEPT;
        }
    };
    private @Nullable List<Thing> things;
    private @Nullable List<Mob> mobs;
    /** Those without an egg, by the name their entry asks for. */
    private final Map<String, Mob> byTheirEntry = new LinkedHashMap<>();
    private @Nullable String mobsAsked;
    private List<Mob> mobsFound = List.of();
    private @Nullable List<String> mods;
    private @Nullable List<ResourceLocation> tags;
    /** The last text looked for in each, and what it found: a window asks the same question every frame. */
    private @Nullable String modsAsked;
    private List<String> modsFound = List.of();
    private @Nullable String tagsAsked;
    private List<ResourceLocation> tagsFound = List.of();
    private int builtAt;
    private @Nullable Language builtIn;

    /**
     * Everything an entry could match, each as a picture of itself, by what it is and what it is called; what is
     * on one item and not on the next (enchantments, wear, a name off an anvil) is left aside. Nothing for an
     * entry of one single thing, which is its own picture.
     */
    public List<FilterContents.Entry> under(FilterContents.Entry entry) {
        if (entry.isEmpty() || !entry.isGroup()) {
            return List.of();
        }
        List<Thing> all = things();
        return answers.computeIfAbsent(entry.asked(), asked -> all.stream()
                .filter(thing -> asked.couldMatch(thing.picture(), thing.names())).map(Thing::picture).toList());
    }

    /** The mods with anything of the text in their name or id, by name, the closest first; all of them for no text. */
    public List<String> mods(String typed) {
        things();
        String wanted = typed.strip().toLowerCase(Locale.ROOT);
        if (!wanted.equals(modsAsked)) {
            modsAsked = wanted;
            modsFound = mods.stream().filter(mod -> distance(mod, modName(mod), wanted) < FAR)
                    .sorted(Comparator.comparingInt(mod -> distance(mod, modName(mod), wanted))).toList();
        }
        return modsFound;
    }

    /**
     * Every kind of mob with anything of the text in its name or id, by name, the closest first; all of them for no text. A mob is what has
     * health and the like of its own, so no item on the ground, no arrow and no boat; a player and an armor stand are none.
     */
    public List<Mob> mobs(String typed) {
        List<Mob> all = mobs();
        String wanted = typed.strip().toLowerCase(Locale.ROOT);
        if (!wanted.equals(mobsAsked)) {
            mobsAsked = wanted;
            mobsFound = all.stream().filter(mob -> distance(mob, wanted) < FAR)
                    .sorted(Comparator.comparingInt(mob -> distance(mob, wanted))).toList();
        }
        return mobsFound;
    }

    private static int distance(Mob mob, String wanted) {
        return Math.min(distance(mob.id().toString(), mob.name(), wanted), distance(mob.id().getPath(), mob.id().getPath().replace('_', ' '), wanted));
    }

    private List<Mob> mobs() {
        things();
        if (mobs == null) {
            List<Mob> all = new ArrayList<>();
            byTheirEntry.clear();
            for (EntityType<?> kind : BuiltInRegistries.ENTITY_TYPE) {
                if (kind == EntityType.PLAYER || kind == EntityType.ARMOR_STAND || !DefaultAttributes.hasSupplier(kind)) {
                    continue;
                }
                ResourceLocation id = EntityType.getKey(kind);
                Mob mob = new Mob(kind, nameOf(kind, id), id, WorldThing.eggOf(kind));
                all.add(mob);
                FilterContents.Entry entry = mob.entry();
                if (entry.kind() == FilterContents.Kind.NAME) {
                    byTheirEntry.put(entry.terms().name().text(), mob);
                }
            }
            all.sort(Comparator.comparing(Mob::name, String.CASE_INSENSITIVE_ORDER).thenComparing(mob -> mob.id().toString()));
            mobs = List.copyOf(all);
        }
        return mobs;
    }

    private static String nameOf(EntityType<?> kind, ResourceLocation id) {
        try {
            return kind.getDescription().getString();
        } catch (RuntimeException | LinkageError unnamed) {
            // Another mod's mob that cannot be named here: it goes by its id.
            return id.toString();
        }
    }

    /** The mob without an egg that an entry lists, whose id stands in its name; null for every other entry. */
    public @Nullable Mob mobOf(FilterContents.Entry entry) {
        if (entry.kind() != FilterContents.Kind.NAME) {
            return null;
        }
        mobs();
        return byTheirEntry.get(entry.terms().name().text());
    }

    /** The mobs a tag, a mod or a name fits, which an Arc Pylon would go by; asked where nothing a pad carries does. */
    public List<Mob> mobsUnder(FilterContents.Entry entry) {
        return inTheWorld(entry).mobs();
    }

    /** Whether nothing in the game fits a tag, a mod or a name: nothing a pad carries, no block and no mob. */
    public boolean nothingFits(FilterContents.Entry entry) {
        return entry.isGroup() && under(entry).isEmpty() && inTheWorld(entry).mobs().isEmpty() && !inTheWorld(entry).blocks();
    }

    private InTheWorld inTheWorld(FilterContents.Entry entry) {
        if (entry.isEmpty() || !entry.isGroup()) {
            return InTheWorld.NOTHING;
        }
        List<Mob> all = mobs();
        return worldAnswers.computeIfAbsent(entry.asked(), asked -> new InTheWorld(
                all.stream().filter(mob -> WorldThing.ofMob(mob.kind()).fits(asked)).toList(),
                BuiltInRegistries.BLOCK.stream().anyMatch(block -> WorldThing.ofBlock(block, ItemStack.EMPTY).fits(asked))));
    }

    private static final int FAR = 3;

    private static int distance(String id, String called, String wanted) {
        String name = called.toLowerCase(Locale.ROOT);
        if (id.equals(wanted) || name.equals(wanted)) {
            return 0;
        }
        return name.startsWith(wanted) || id.startsWith(wanted) ? 1 : name.contains(wanted) || id.contains(wanted) ? 2 : FAR;
    }

    /** The tags of items, fluids, chemicals and mobs with the text in them, with or without its '#'. */
    public List<ResourceLocation> tags(String typed) {
        things();
        String wanted = withoutSign(typed);
        if (!wanted.equals(tagsAsked)) {
            tagsAsked = wanted;
            tagsFound = tags.stream().filter(tag -> tag.toString().contains(wanted)).toList();
        }
        return tagsFound;
    }

    /**
     * The tag a player means: the one typed out, there or not; for a word without its mod the tag of that word,
     * whichever mod has it, else the first with the word in it. Null for a text that can be no tag.
     */
    public @Nullable ResourceLocation tag(String typed) {
        String wanted = withoutSign(typed);
        ResourceLocation written = wanted.isEmpty() ? null : ResourceLocation.tryParse(wanted);
        List<ResourceLocation> found = tags(typed);
        if (written == null || wanted.indexOf(':') >= 0 || found.isEmpty() || found.contains(written)) {
            return written;
        }
        return found.stream().filter(tag -> tag.getPath().equals(wanted)).findFirst().orElse(found.getFirst());
    }

    private static String withoutSign(String typed) {
        String text = typed.strip().toLowerCase(Locale.ROOT);
        return text.startsWith("#") ? text.substring(1) : text;
    }

    /** What a mod calls itself, for a registry namespace; the namespace when no mod owns it. */
    public static String modName(String namespace) {
        return ModList.get().getModContainerById(namespace)
                .map(container -> container.getModInfo().getDisplayName())
                .orElse(namespace);
    }

    private List<Thing> things() {
        if (things == null || builtAt != FilterLookup.tagsRead() || builtIn != Language.getInstance()) {
            builtAt = FilterLookup.tagsRead();
            builtIn = Language.getInstance();
            answers.clear();
            worldAnswers.clear();
            mobs = null;
            mobsAsked = null;
            modsAsked = null;
            tagsAsked = null;
            List<Thing> all = new ArrayList<>(BuiltInRegistries.ITEM.size());
            BuiltInRegistries.ITEM.forEach(item -> {
                ItemStack stack = new ItemStack(item);
                add(all, FilterContents.Entry.ofItem(stack), ThingNames.of(stack));
            });
            BuiltInRegistries.FLUID.forEach(fluid -> {
                if (fluid.isSource(fluid.defaultFluidState())) {
                    FluidStack stack = new FluidStack(fluid, 1000);
                    add(all, FilterContents.Entry.ofFluid(stack), ThingNames.of(stack));
                }
            });
            List<ResourceLocation> chemicals = Chemicals.all();
            chemicals.forEach(chemical -> add(all, FilterContents.Entry.ofChemical(chemical), ThingNames.of(chemical)));
            things = List.copyOf(all);
            mods = all.stream().map(thing -> thing.names().id().getNamespace()).distinct()
                    .sorted(Comparator.comparing(FilterThings::modName, String.CASE_INSENSITIVE_ORDER)).toList();
            tags = Stream.of(BuiltInRegistries.ITEM.getTagNames().map(TagKey::location),
                            BuiltInRegistries.FLUID.getTagNames().map(TagKey::location),
                            BuiltInRegistries.ENTITY_TYPE.getTagNames().map(TagKey::location),
                            chemicals.stream().flatMap(chemical -> Chemicals.tags(chemical).stream()))
                    .flatMap(each -> each).distinct().sorted(Comparator.comparing(ResourceLocation::toString)).toList();
        }
        return things;
    }

    private static void add(List<Thing> all, FilterContents.Entry picture, ThingNames names) {
        if (!picture.isEmpty()) {
            all.add(new Thing(picture, names));
        }
    }
}
