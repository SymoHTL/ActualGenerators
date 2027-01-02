package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.FilterThings;
import dev.symo.actualgenerators.logistics.NamePattern;
import dev.symo.actualgenerators.logistics.WorldThing;
import dev.symo.actualgenerators.menu.FilterMenu;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.world.AreaMachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

/**
 * Mobs on a Filter: the list they are picked from in its window, and that whichever is on it is the only one an Arc Pylon goes for. Every mob
 * the game has is walked, those of other mods too where there are some.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class MobFilterTests {
    private static final String ARENA = "arena";
    private static final String EMPTY = "empty";
    private static final BlockPos MACHINE = new BlockPos(4, 2, 4);
    /** An arc, and the rest of a machine whose Filter is another. */
    private static final int ONE_ARC = 70;

    private MobFilterTests() {
    }

    /** One of a kind, not in the world; null where its mod makes none here. */
    private static @Nullable Entity one(GameTestHelper helper, EntityType<?> kind) {
        try {
            return kind.create(helper.getLevel());
        } catch (RuntimeException | LinkageError notHere) {
            ActualGenerators.LOGGER.info("[mobs] {} is not made here: {}", EntityType.getKey(kind), notHere.toString());
            return null;
        }
    }

    /**
     * Whatever lives is on the list once, by its name, with its egg where it has one; an item on the ground, an arrow, a boat, a player and an
     * armor stand are not. Mutations: what has no egg is left out; every kind of entity is on it; the armor stand is.
     */
    @GameTest(template = EMPTY)
    public static void everyMobIsOnTheListAndNothingElse(GameTestHelper helper) {
        FilterThings things = new FilterThings();
        List<FilterThings.Mob> all = things.mobs("");
        Set<EntityType<?>> listed = new java.util.HashSet<>(all.stream().map(FilterThings.Mob::kind).toList());
        List<String> wrong = new ArrayList<>();
        int asked = 0;
        for (EntityType<?> kind : BuiltInRegistries.ENTITY_TYPE) {
            Entity one = kind == EntityType.PLAYER ? null : one(helper, kind);
            if (one == null && kind != EntityType.PLAYER) {
                continue;
            }
            asked++;
            boolean lives = one instanceof LivingEntity && !(one instanceof ArmorStand);
            if (listed.contains(kind) != lives) {
                wrong.add(EntityType.getKey(kind) + (lives ? " is not on the list" : " is on the list"));
            }
            if (one != null) {
                one.discard();
            }
        }
        for (FilterThings.Mob mob : all) {
            SpawnEggItem egg = SpawnEggItem.byId(mob.kind());
            if (!(egg == null ? mob.egg().isEmpty() : mob.egg().is(egg)) || mob.name().isBlank()) {
                wrong.add(mob.id() + " is shown as \"" + mob.name() + "\" with " + mob.egg());
            }
        }
        helper.assertTrue(asked > 120 && listed.size() == all.size() && all.size() > 75, "the rig: " + asked + " kinds of entity, " + all.size() + " mobs listed");
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + String.join("; ", wrong));
        helper.assertValueEqual(all, all.stream().sorted(Comparator.comparing(FilterThings.Mob::name, String.CASE_INSENSITIVE_ORDER)).toList(), "the list, by name");
        helper.succeed();
    }

    /** By the name and by the id, whole or a part, the closest first. Mutations: the id is not asked; the ranks are turned round. */
    @GameTest(template = EMPTY)
    public static void aMobIsFoundByItsNameAndItsId(GameTestHelper helper) {
        FilterThings things = new FilterThings();
        Map<String, EntityType<?>> first = new LinkedHashMap<>();
        first.put("Wither", EntityType.WITHER);
        first.put("wither s", EntityType.WITHER_SKELETON);
        // "Cave Spider" has it too, and comes before it by name.
        first.put("spid", EntityType.SPIDER);
        first.put("minecraft:ender_dragon", EntityType.ENDER_DRAGON);
        first.put("ender dragon", EntityType.ENDER_DRAGON);
        first.put("r_drag", EntityType.ENDER_DRAGON);
        first.put("illus", EntityType.ILLUSIONER);
        first.put(" GIANT ", EntityType.GIANT);
        first.forEach((typed, kind) -> {
            List<FilterThings.Mob> found = things.mobs(typed);
            helper.assertTrue(!found.isEmpty() && found.getFirst().kind() == kind, "the first for \"" + typed + "\" is "
                    + (found.isEmpty() ? "nothing" : found.getFirst().id().toString()));
        });
        helper.assertTrue(things.mobs("nobody is called this").isEmpty(), "a name nobody has finds " + things.mobs("nobody is called this"));
        helper.assertTrue(things.tags("bosses").contains(Tags.EntityTypes.BOSSES.location()), "the tags with \"bosses\" in them are " + things.tags("bosses"));
        helper.succeed();
    }

    /**
     * An entry for a mob without an egg is called by the mob's name in the window, and no entry that a mob or a block alone fits is said to match
     * nothing. Mutations: {@code nothingFits} asks for the items and fluids alone; {@code mobOf} knows nobody.
     */
    @GameTest(template = EMPTY)
    public static void anEntryForAMobIsSaidToMatchOne(GameTestHelper helper) {
        FilterThings things = new FilterThings();
        int without = 0;
        for (FilterThings.Mob mob : things.mobs("")) {
            FilterContents.Entry entry = mob.entry();
            helper.assertFalse(things.nothingFits(entry), "the entry for " + mob.id() + " is said to match nothing");
            helper.assertTrue(mob.egg().isEmpty() ? mob.equals(things.mobOf(entry)) : things.mobOf(entry) == null, "the entry for " + mob.id() + " stands for "
                    + things.mobOf(entry));
            without += mob.egg().isEmpty() ? 1 : 0;
        }
        helper.assertTrue(without >= 2, "the rig: " + without + " mobs without an egg");
        helper.assertFalse(things.nothingFits(FilterContents.Entry.ofTag(Tags.EntityTypes.BOSSES.location())), "a tag of mobs is said to match nothing");
        helper.assertFalse(things.nothingFits(FilterContents.Entry.ofTag(ResourceLocation.withDefaultNamespace("mineable/pickaxe"))), "a tag of blocks is said to match nothing");
        helper.assertTrue(things.nothingFits(FilterContents.Entry.ofTag(ResourceLocation.withDefaultNamespace("of_nothing_at_all")))
                && things.nothingFits(FilterContents.Entry.ofName(NamePattern.of("nobody is called this"))), "what matches nothing is not said to");
        helper.succeed();
    }

    // ------------------------------------------------------------------ whom a pylon goes for

    /** Whom a pylon in this plot aims at from now on, by kind; run what comes back to stop listening. */
    private static Runnable aimedAt(GameTestHelper helper, Set<String> kinds, boolean spareOthers) {
        Consumer<AttackEntityEvent> listener = event -> {
            if (event.getTarget().level() == helper.getLevel() && helper.absolutePos(MACHINE).closerToCenterThan(event.getTarget().position(), 12)) {
                kinds.add(EntityType.getKey(event.getTarget().getType()).toString());
                if (spareOthers && !EntityType.getKey(event.getTarget().getType()).getNamespace().equals("minecraft")) {
                    // What another mod does with a blow is no matter here.
                    event.setCanceled(true);
                }
            }
        };
        NeoForge.EVENT_BUS.addListener(AttackEntityEvent.class, listener);
        return () -> NeoForge.EVENT_BUS.unregister(listener);
    }

    private static void pylon(GameTestHelper helper, ItemStack filter) {
        WorldMachineRigs.raisePylon(helper, MACHINE);
        AreaMachineBlockEntity pylon = EnergyBalanceTests.at(helper, MACHINE, AreaMachineBlockEntity.class);
        WorldMachineRigs.power(pylon);
        WorldMachineRigs.setMode(pylon, "everything");
        ((IItemHandlerModifiable) pylon.filterSlot()).setStackInSlot(0, filter);
    }

    /** Set down where it stands still; null where it is no mob to the game, or its mod does not let it stand here. */
    @SuppressWarnings("unchecked")
    private static @Nullable Mob stands(GameTestHelper helper, EntityType<?> kind, BlockPos at) {
        Entity one = one(helper, kind);
        if (!(one instanceof Mob)) {
            return null;
        }
        one.discard();
        try {
            return WorldMachineRigs.still(helper, (EntityType<? extends Mob>) kind, at, true);
        } catch (RuntimeException | LinkageError notHere) {
            ActualGenerators.LOGGER.info("[mobs] {} does not stand here: {}", EntityType.getKey(kind), notHere.toString());
            return null;
        }
    }

    /**
     * Every mob without an egg, the Illusioner and the Giant among them, and the two bosses, whose eggs only Creative Mode has: picked from the
     * list it is the entry a Filter writes that is used on it, and then an Arc Pylon aims at it alone, with a cow and a creeper beside it. One
     * of another mod that nothing can hurt is left alone with a Filter as it is without one, and one that takes itself away is nobody's target.
     * Mutations: {@code entryOf} gives a mob without an egg the entry of its egg all the same; {@code onMob} takes only what has an egg;
     * {@code ofMob} has no name of its own.
     */
    @GameTest(template = ARENA, batch = "pylonAndEveryMob", timeoutTicks = 30_000)
    public static void aMobFromTheListIsThePylonsOnlyTarget(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setPos(Vec3.atCenterOf(helper.absolutePos(MACHINE)));
        List<String> wrong = new ArrayList<>();
        Set<String> walked = new TreeSet<>();
        Set<String> spared = new TreeSet<>();
        List<FilterThings.Mob> without = new FilterThings().mobs("").stream()
                .filter(mob -> mob.egg().isEmpty() || mob.kind() == EntityType.WITHER || mob.kind() == EntityType.ENDER_DRAGON).toList();
        GameTestSequence steps = helper.startSequence();
        for (FilterThings.Mob mob : without) {
            Set<String> aimed = new TreeSet<>();
            Set<String> withoutOne = new TreeSet<>();
            Runnable[] over = new Runnable[1];
            Mob[] stands = new Mob[1];
            steps.thenExecute(() -> {
                WorldFilterTests.clear(helper);
                stands[0] = stands(helper, mob.kind(), MACHINE.west(2));
                if (stands[0] == null) {
                    return;
                }
                WorldMachineRigs.still(helper, EntityType.COW, MACHINE.east(2), true);
                WorldMachineRigs.creeper(helper, MACHINE.south(2), true);

                player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.FILTER.toStack());
                FilterMenu window = new FilterMenu(1, player.getInventory(), player.getInventory().selected);
                boolean picked = window.setEntry(-1, mob.entry());
                FilterContents byList = FilterItem.contents(player.getMainHandItem());
                player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.FILTER.toStack());
                player.setShiftKeyDown(true);
                player.interactOn(stands[0], InteractionHand.MAIN_HAND);
                FilterContents byHand = FilterItem.contents(player.getMainHandItem());
                if (!picked || byList.size() != 1 || !byList.equals(byHand)) {
                    wrong.add(mob.id() + " is " + byList.entries() + " from the list and " + byHand.entries() + " by a click on it");
                }
                over[0] = aimedAt(helper, aimed, true);
                pylon(helper, player.getMainHandItem().copy());
            }).thenExecuteAfter(1, () -> {
            }).thenIdle(ONE_ARC).thenExecute(() -> {
                if (stands[0] == null) {
                    return;
                }
                over[0].run();
                ActualGenerators.LOGGER.info("[mobs] {} lost {} health", mob.id(), stands[0].getMaxHealth() - stands[0].getHealth());
                if (aimed.isEmpty() && !stands[0].isRemoved()) {
                    over[0] = aimedAt(helper, withoutOne, true);
                    pylon(helper, ItemStack.EMPTY);
                }
            }).thenIdle(ONE_ARC).thenExecute(() -> {
                if (stands[0] == null) {
                    return;
                }
                over[0].run();
                if (aimed.isEmpty() && (stands[0].isRemoved() || !withoutOne.isEmpty() && !withoutOne.contains(mob.id().toString()))) {
                    spared.add(mob.id() + (stands[0].isRemoved() ? " does not stay" : " is not aimed at without a Filter either"));
                    return;
                }
                walked.add(mob.id().toString());
                if (!aimed.equals(Set.of(mob.id().toString()))) {
                    wrong.add("with " + mob.id() + " on its Filter the pylon aims at " + aimed + ", and without one at " + withoutOne);
                }
            });
        }
        steps.thenExecute(() -> {
            WorldFilterTests.clear(helper);
            player.setShiftKeyDown(false);
            ActualGenerators.LOGGER.info("[mobs] {} were aimed at, of {} listed: {}; the others: {}", walked.size(), without.size(), walked, spared);
            helper.assertTrue(walked.containsAll(Set.of("minecraft:wither", "minecraft:ender_dragon", "minecraft:illusioner", "minecraft:giant")),
                    "the rig: walked " + walked);
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + String.join("; ", wrong));
        }).thenSucceed();
    }

    /** The rig itself: what stands beside a test is not swept with it, however far it reaches over. Mutation: {@code Plot.all} asks for no place. */
    @GameTest(template = ARENA)
    public static void theDragonOfTheNextTestIsNotSweptWithThisOne(GameTestHelper helper) {
        Mob dragon = Objects.requireNonNull(EntityType.ENDER_DRAGON.create(helper.getLevel()));
        AABB own = Plot.of(helper);
        dragon.setNoAi(true);
        dragon.setPos(own.maxX + 2, own.minY + 4, own.getCenter().z);
        helper.getLevel().addFreshEntity(dragon);
        boolean reachesOver = own.intersects(dragon.getBoundingBox());
        boolean swept = Plot.all(helper, Mob.class).contains(dragon);
        dragon.setPos(own.getCenter().x, own.minY + 4, own.getCenter().z);
        boolean found = Plot.all(helper, Mob.class).contains(dragon);
        dragon.discard();
        helper.assertTrue(reachesOver, "the rig: it reaches into this test");
        helper.assertFalse(swept, "the dragon of the next test is taken for one of this test");
        helper.assertTrue(found, "a dragon in this test is not found");
        helper.succeed();
    }

    /**
     * A name as it is read and a tag of mobs reach those without an egg too. Mutation: {@code ofMob} has no tags.
     *
     * <p>In a batch of its own, as is every test a dragon stands in for a while: it is 16 blocks wide, and the game takes away whatever reaches into
     * a test that has just passed.
     */
    @GameTest(template = ARENA, batch = "pylonAndABoss", timeoutTicks = 1_500)
    public static void aNameAndATagReachABoss(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        Map<FilterContents.Entry, Set<String>> means = new LinkedHashMap<>();
        means.put(FilterContents.Entry.ofName(NamePattern.of("Wither")), Set.of("minecraft:wither"));
        means.put(FilterContents.Entry.ofName(NamePattern.of("ender dragon")), Set.of("minecraft:ender_dragon"));
        means.put(FilterContents.Entry.ofTag(Tags.EntityTypes.BOSSES.location()), Set.of("minecraft:wither", "minecraft:ender_dragon"));
        means.put(WorldThing.entryOf(EntityType.COW), Set.of("minecraft:cow"));
        GameTestSequence steps = helper.startSequence();
        means.forEach((entry, kinds) -> {
            Set<String> aimed = new TreeSet<>();
            Runnable[] over = new Runnable[1];
            steps.thenExecute(() -> {
                WorldFilterTests.clear(helper);
                stands(helper, EntityType.WITHER, MACHINE.west(2));
                stands(helper, EntityType.ENDER_DRAGON, MACHINE.north(2));
                stands(helper, EntityType.COW, MACHINE.east(2));
                over[0] = aimedAt(helper, aimed, false);
                pylon(helper, WorldFilterTests.filter(entry));
            }).thenIdle(ONE_ARC).thenExecute(() -> {
                over[0].run();
                if (!aimed.equals(kinds)) {
                    wrong.add(entry.kind() + " " + entry.tag().map(ResourceLocation::toString).orElse(entry.terms().name().text()) + " aims at " + aimed + ", not " + kinds);
                }
            });
        });
        steps.thenExecute(() -> {
            WorldFilterTests.clear(helper);
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + String.join("; ", wrong));
        }).thenSucceed();
    }
}
