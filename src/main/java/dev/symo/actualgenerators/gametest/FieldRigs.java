package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.item.TierUpgradeItem;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.registries.DeferredItem;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * How the benchmarks over a field ({@link FieldRun}) lay each mover: its own item, by the click a player makes, and what
 * a player sets in its window. Other mods are reached by name, as everywhere in these suites.
 */
final class FieldRigs {
    private FieldRigs() {
    }

    /** Who lays it and where. {@code origin} is the corner the helpers of the other suites count from. */
    record Site(GameTestHelper helper, ServerLevel level, ServerPlayer player, BlockPos origin) {
        static Site of(GameTestHelper helper) {
            CompatTests.aProfileCacheAsOnARealServer(helper.getLevel().getServer());
            return new Site(helper, helper.getLevel(), CompatTests.aPlayerWhoCanBeToldThings(helper), helper.absolutePos(BlockPos.ZERO));
        }

        /** That place as those helpers count it. */
        BlockPos of(BlockPos place) {
            return place.subtract(origin);
        }

        /** A crouching click with that on one face of a block, which lays it against the block and opens no window. */
        void lay(ItemStack stack, BlockPos on, Direction face) {
            CompatTests.click(helper, player, stack, of(on), face, true);
        }
    }

    /** Ours. */
    static final class Pads {
        static final List<DeferredItem<TierUpgradeItem>> UPGRADES = List.of(ModItems.IRON_TIER_UPGRADE, ModItems.GOLD_TIER_UPGRADE,
                ModItems.DIAMOND_TIER_UPGRADE, ModItems.NETHERITE_TIER_UPGRADE, ModItems.ULTIMATE_TIER_UPGRADE);

        private Pads() {
        }

        /** A new pad on that face of a block, on no network yet. */
        static PadFace lay(Site site, BlockPos on, Direction face) {
            LogicPadTests.placePad(site.helper(), site.player(), site.of(on), face);
            return at(site, on.relative(face), face.getOpposite());
        }

        /** The pad in the block at {@code place} whose back is to its {@code side}. */
        static PadFace at(Site site, BlockPos place, Direction side) {
            PadFace face = site.level().getBlockEntity(place) instanceof LogicPadBlockEntity pads ? pads.face(side) : null;
            if (face == null) {
                throw new GameTestAssertException("the rig: no pad at " + place + " on what is in its " + side);
            }
            return face;
        }

        static void fit(PadFace pad, MachineTier tier) {
            pad.upgradeHandler().setStackInSlot(PadFace.SLOT_TIER,
                    tier == MachineTier.NONE ? ItemStack.EMPTY : UPGRADES.get(tier.ordinal() - 1).toStack());
        }

        /** An Energy Injector on the floor block under {@code place}, linked and full. */
        static EnergyInjectorBlockEntity injector(Site site, BlockPos place, UUID network, int rangeUpgrades) {
            site.lay(new ItemStack(ModBlocks.ENERGY_INJECTOR.get()), place.below(), Direction.UP);
            if (!(site.level().getBlockEntity(place) instanceof EnergyInjectorBlockEntity injector)) {
                throw new GameTestAssertException("the rig: no injector at " + place);
            }
            LogicPadTests.manager(site.helper()).joinInjector(injector, network, site.player());
            if (rangeUpgrades > 0 && !injector.linkUpgrades().insertItem(EnergyInjectorBlockEntity.SLOT_RANGE,
                    ModItems.LINK_RANGE_UPGRADE.toStack(rangeUpgrades), false).isEmpty()) {
                throw new GameTestAssertException("the rig: the injector does not take " + rangeUpgrades + " range upgrades");
            }
            injector.energyStorage().setEnergy(injector.energyStorage().capacity());
            return injector;
        }
    }

    /** Pipez: a side of a pipe is set to pull as the mod's wrench sets it, and an upgrade goes into that side. */
    static final class Pipes {
        private static final String PIPE = PipeBenchmark.Pipez.PIPE;

        private Pipes() {
        }

        static void lay(Site site, Block pipe, BlockPos on, Direction face) {
            site.lay(new ItemStack(pipe), on, face);
            BlockPos place = on.relative(face);
            if (!site.level().getBlockState(place).is(pipe)) {
                throw new GameTestAssertException("the rig: no pipe at " + place + ", there is " + site.level().getBlockState(place));
            }
        }

        static void pull(ServerLevel level, Block pipe, BlockPos place, Direction side) {
            CompatTests.call(PIPE, pipe, "setExtracting", level, place, side, true);
            if (!Boolean.TRUE.equals(CompatTests.call(PIPE, pipe, "isExtracting", level, place, side))) {
                throw new GameTestAssertException("the rig: the pipe at " + place + " does not pull out of its " + side);
            }
        }

        static boolean joins(ServerLevel level, Block pipe, BlockPos place, Direction side) {
            return Boolean.TRUE.equals(CompatTests.call(PIPE, pipe, "isConnected", level, place, side));
        }

        /** What a click of the wrench on a pipe's arm does: that side is let go. */
        static void letGo(ServerLevel level, Block pipe, BlockPos place, Direction side) {
            CompatTests.call(PIPE, pipe, "setDisconnected", level, place, side, true);
            if (joins(level, pipe, place, side)) {
                throw new GameTestAssertException("the rig: the pipe at " + place + " still holds on to its " + side);
            }
        }

        static void fit(ServerLevel level, BlockPos place, Direction side, @Nullable String upgrade) {
            CompatTests.call(PipeBenchmark.Pipez.UPGRADES, level.getBlockEntity(place), "setUpgradeItem", side,
                    upgrade == null ? ItemStack.EMPTY : new ItemStack(CompatTests.item(upgrade)));
        }

        /** {@code getRate} or {@code getSpeed} of a side that pulls items. */
        static int read(ServerLevel level, BlockPos place, Direction side, String what) {
            return (Integer) CompatTests.call(PipeBenchmark.Pipez.ITEM_TYPE, PipeBenchmark.Pipez.itemType(), what, level.getBlockEntity(place), side);
        }
    }

    /**
     * EnderIO: conduits, up to one of each kind in one block. An item conduit as placed takes out of every block it touches
     * and only on a redstone signal set to never, so it moves nothing before a player opens the window of each side.
     */
    static final class Conduits {
        static final String BUNDLE = "com.enderio.enderio.content.conduits.bundle.ConduitBundleBlockEntity";
        static final String ITEM_CONFIG = "com.enderio.enderio.content.conduits.type.item.ItemConduitConnectionConfig";
        private static final String BLOCK_ITEM = "com.enderio.enderio.content.conduits.ConduitBlockItem";
        private static final String ITEM_CONDUIT = "com.enderio.enderio.content.conduits.type.item.ItemConduit";
        private static final String REDSTONE = "com.enderio.enderio.api.io.RedstoneControl";

        private Conduits() {
        }

        /** One of the mod's conduits by its name, "item" or "enhanced_energy". */
        static Holder<?> of(ServerLevel level, String name) {
            ResourceKey<Registry<Object>> registry = ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath("enderio", "conduit"));
            return level.registryAccess().registryOrThrow(registry)
                    .getHolder(ResourceKey.create(registry, ResourceLocation.fromNamespaceAndPath("enderio", name)))
                    .orElseThrow(() -> new GameTestAssertException("no conduit " + name + ": another version of the mod?"));
        }

        static Object constant(String type, String field) {
            try {
                return CompatTests.foreign(type).getField(field).get(null);
            } catch (ReflectiveOperationException thrown) {
                throw new GameTestAssertException("no " + type + "." + field + ": another version of the mod?");
            }
        }

        static ItemStack stack(Holder<?> conduit) {
            return (ItemStack) CompatTests.call(BLOCK_ITEM, null, "getStackFor", conduit, 1);
        }

        static boolean lies(@Nullable BlockEntity bundle, Holder<?> conduit) {
            return bundle != null && CompatTests.foreign(BUNDLE).isInstance(bundle)
                    && Boolean.TRUE.equals(CompatTests.call(BUNDLE, bundle, "hasConduitStrict", conduit));
        }

        /** That conduit against that face of a block. */
        static BlockEntity lay(Site site, Holder<?> conduit, BlockPos on, Direction face) {
            site.lay(stack(conduit), on, face);
            return laid(site, conduit, on.relative(face));
        }

        /** One more in a block that has conduits already, or a better one for the one that is there. */
        static BlockEntity add(Site site, Holder<?> conduit, BlockPos place) {
            if (!lies(site.level().getBlockEntity(place), conduit)) {
                CompatTests.click(site.helper(), site.player(), stack(conduit), site.of(place), Direction.UP, false);
            }
            return laid(site, conduit, place);
        }

        private static BlockEntity laid(Site site, Holder<?> conduit, BlockPos place) {
            BlockEntity bundle = site.level().getBlockEntity(place);
            if (!lies(bundle, conduit)) {
                throw new GameTestAssertException("the rig: no " + name(conduit) + " conduit at " + place + ", there is "
                        + site.level().getBlockState(place));
            }
            return bundle;
        }

        static void touches(BlockEntity bundle, Holder<?> conduit, Direction side) {
            String met = String.valueOf(CompatTests.call(BUNDLE, bundle, "getConnectionStatus", conduit, side));
            if (!met.equals("CONNECTED_BLOCK")) {
                throw new GameTestAssertException("the rig: the " + name(conduit) + " conduit at " + bundle.getBlockPos() + " is " + met + " in its " + side);
            }
        }

        /** The window of one side of an item conduit, with each thing a player sets in it one after the other: a name and a value. */
        static void set(BlockEntity bundle, Holder<?> conduit, Direction side, Object... settings) {
            touches(bundle, conduit, side);
            Object config = CompatTests.call(BUNDLE, bundle, "getConnectionConfig", conduit, side);
            for (int setting = 0; setting < settings.length; setting += 2) {
                config = CompatTests.call(ITEM_CONFIG, config, (String) settings[setting], settings[setting + 1]);
            }
            CompatTests.call(BUNDLE, bundle, "setConnectionConfig", conduit, side, config);
        }

        /** What makes a side that takes out do so whatever the redstone says. */
        static Object always() {
            return constant(REDSTONE, "ALWAYS_ACTIVE");
        }

        static IItemHandlerModifiable slots(BlockEntity bundle, Holder<?> conduit, Direction side) {
            return (IItemHandlerModifiable) CompatTests.call(BUNDLE, bundle, "getConnectionInventory", conduit, side);
        }

        /** Of an item conduit: {@code transferRatePerCycle} or {@code networkTickRate}. */
        static int read(Holder<?> conduit, String what) {
            return (Integer) CompatTests.call(ITEM_CONDUIT, conduit.value(), what);
        }

        static String name(Holder<?> conduit) {
            return conduit.unwrapKey().map(key -> key.location().toString()).orElse("?");
        }

        static String rate(Holder<?> conduit) {
            return read(conduit, "transferRatePerCycle") + " a cycle, a cycle every " + read(conduit, "networkTickRate") + " ticks, " + name(conduit);
        }
    }

    /** Logistics Network: a node on a block. It is on no network as it is placed and all its nine channels are off. */
    static final class Nodes {
        static final int CHANNELS = 9;

        private Nodes() {
        }

        static Entity lay(Site site, BlockPos on, Direction face) {
            return PipeBenchmark.LogisticsNetwork.node(site.helper(), site.player(), site.of(on), face);
        }

        static Object channel(Entity node, int index) {
            return CompatTests.call(PipeBenchmark.LogisticsNetwork.NODE, node, "getChannel", index);
        }

        static @Nullable Object call(Object channel, String name, Object... arguments) {
            return CompatTests.call(PipeBenchmark.LogisticsNetwork.CHANNEL, channel, name, arguments);
        }

        /** A channel switched on: what it carries ("ITEM", "ENERGY"), and whether it takes out of its block or puts into it. */
        static Object open(Entity node, int index, String type, boolean gives) {
            Object channel = channel(node, index);
            call(channel, "setType", PipeBenchmark.LogisticsNetwork.constant("data.ChannelType", type));
            call(channel, "setMode", PipeBenchmark.LogisticsNetwork.constant("data.ChannelMode", gives ? "EXPORT" : "IMPORT"));
            call(channel, "setEnabled", true);
            return channel;
        }

        static void fit(Entity node, String upgrade) {
            CompatTests.call(PipeBenchmark.LogisticsNetwork.NODE, node, "setUpgradeItem", 0, new ItemStack(CompatTests.item(upgrade)));
        }

        /** The most a send of that node carries by its upgrade: {@code getItemOperationCap} or {@code getEnergyOperationCap}. */
        static int most(Entity node, String what) {
            return (Integer) CompatTests.call(PipeBenchmark.LogisticsNetwork.UPGRADES, null, what, node);
        }

        static String rate(Object channel) {
            return call(channel, "getBatchSize") + " a send, a send every " + call(channel, "getTickDelay") + " ticks";
        }

        static double perTick(Object channel) {
            return (Integer) call(channel, "getBatchSize") / (double) (Integer) call(channel, "getTickDelay");
        }
    }
}
