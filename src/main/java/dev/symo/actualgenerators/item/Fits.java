package dev.symo.actualgenerators.item;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.item.gear.Gear;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.item.gear.GearModuleItem;
import dev.symo.actualgenerators.item.gear.GearWords;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.EntityBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * What an upgrade or a module goes into, said on the thing itself: one line with the names, always there, and with
 * Shift held every one of them by its picture.
 *
 * <p>Nothing is written down here: a machine is asked, the way its slots ask it. One of each block of ours is made for that,
 * in no world, the first time somebody looks, and the answer kept.
 */
public final class Fits {
    /** So many names stand in the line; of a longer list one fewer, and how many more there are. */
    private static final int MOST_NAMES = 4;

    private static final Map<UpgradeType, List<Item>> BY_UPGRADE = new EnumMap<>(UpgradeType.class);
    private static List<Item> takeATier = List.of();

    private Fits() {
    }

    /** Every machine that takes this upgrade, and the Flux Coupler, which takes the one that makes it charge faster. */
    public static synchronized List<Item> of(UpgradeType upgrade) {
        return BY_UPGRADE.computeIfAbsent(upgrade, type -> {
            List<Item> all = new ArrayList<>(machines(machine -> machine.acceptsUpgrade(type)));
            if (FluxCouplerItem.takes(type)) {
                all.add(ModItems.FLUX_COUPLER.get());
            }
            return List.copyOf(all);
        });
    }

    /**
     * What goes into the upgrade slots of this machine: for a tier the cheapest stands for all of them, and the injector's own
     * two cards come last. Empty for what takes none.
     */
    public static List<Item> upgradesOf(Item machine) {
        List<Item> all = new ArrayList<>();
        for (UpgradeType type : UpgradeType.values()) {
            if (of(type).contains(machine)) {
                all.add(ModItems.upgradeItem(type).get());
            }
        }
        if (ofTiers().contains(machine)) {
            all.add(ModItems.IRON_TIER_UPGRADE.get());
        }
        if (ofReach().contains(machine)) {
            all.add(ModItems.LINK_RANGE_UPGRADE.get());
            all.add(ModItems.UNBOUND_LINK_CARD.get());
        }
        return all;
    }

    /** What takes a tier: some of the machines, and every pad. */
    public static synchronized List<Item> ofTiers() {
        if (takeATier.isEmpty()) {
            List<Item> all = new ArrayList<>(List.of(ModItems.LOGIC_PAD.get()));
            all.addAll(machines(MachineBlockEntity::acceptsTier));
            takeATier = List.copyOf(all);
        }
        return takeATier;
    }

    /** The injector alone: a network's reach is made there ({@link LinkUpgradeItem}). */
    public static List<Item> ofReach() {
        return List.of(ModItems.ENERGY_INJECTOR.get());
    }

    /**
     * What the recipe viewer says of each module, of each tool and piece of the suit, and of each upgrade: the words of their
     * tooltips, and every name of a list the tooltip cuts.
     */
    public static Map<Item, List<Component>> pages() {
        Map<Item, List<Component>> pages = new LinkedHashMap<>();
        for (GearModule module : GearModule.values()) {
            GearModuleItem item = ModItems.gearModule(module).get();
            pages.put(item, item.says());
        }
        for (DeferredItem<? extends Item> gear : ModItems.gear()) {
            List<Component> page = new ArrayList<>(List.of(Component.translatable("gui.actualgenerators.gear.takes")));
            GearWords.rows((Gear) gear.get(), ((Gear) gear.get()).modules()).forEach(row -> page.add(
                    Component.translatable("gui.actualgenerators.gear.module.in", row.name(), row.says())));
            pages.put(gear.get(), page);
        }
        for (UpgradeType type : UpgradeType.values()) {
            pages.put(ModItems.upgradeItem(type).get(), everyName(of(type)));
        }
        ModItems.ITEMS.getEntries().stream().map(DeferredHolder::get).filter(TierUpgradeItem.class::isInstance)
                .forEach(tier -> pages.put(tier, everyName(ofTiers())));
        return pages;
    }

    private static List<Component> everyName(List<Item> into) {
        return List.of(Component.translatable("item.actualgenerators.fits", names(into, into.size())));
    }

    private static List<Item> machines(Predicate<MachineBlockEntity> takes) {
        return BuiltInRegistries.BLOCK.stream()
                .filter(block -> block instanceof EntityBlock && BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(ActualGenerators.MODID))
                .filter(block -> ((EntityBlock) block).newBlockEntity(BlockPos.ZERO, block.defaultBlockState()) instanceof MachineBlockEntity machine
                        && takes.test(machine))
                .map(block -> block.asItem()).distinct().toList();
    }

    /** That there is more to see: every one of them by its picture. */
    static Component hint() {
        return PictureRows.hint(Component.translatable("item.actualgenerators.fits.all"));
    }

    /** "Fits: Tuning Drill, Arc Caster". */
    public static Component line(List<? extends Item> into) {
        return Component.translatable("item.actualgenerators.fits", names(into));
    }

    /** "Tuning Drill, Arc Caster"; of a long list the first few. */
    public static Component names(List<? extends Item> into) {
        return names(into, into.size() > MOST_NAMES ? MOST_NAMES - 1 : into.size());
    }

    private static Component names(List<? extends Item> into, int named) {
        MutableComponent names = Component.empty();
        for (int place = 0; place < named; place++) {
            names.append(place == 0 ? "" : ", ").append(into.get(place).getDescription());
        }
        if (named < into.size()) {
            names.append(", ").append(Component.translatable("gui.actualgenerators.inventory.more", Numbers.sent(into.size() - named)));
        }
        return names;
    }
}
