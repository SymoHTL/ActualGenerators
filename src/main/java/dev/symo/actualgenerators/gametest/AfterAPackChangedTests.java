package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.config.ServerConfig;
import dev.symo.actualgenerators.item.gear.UndyingRest;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineTier;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.HatchDirection;
import dev.symo.actualgenerators.machine.multiblock.HatchKind;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.registry.ModAttachments;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.storage.CrateBlockEntity;
import dev.symo.actualgenerators.storage.ItemFamily;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** A world goes on with another pack than it was saved with: a mod is gone, an item stacks higher, a config was turned down or names what nobody knows. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class AfterAPackChangedTests {
    private static final String EMPTY = "empty";
    private static final String PLATFORM = "platform";
    private static final BlockPos SPOT = new BlockPos(2, 2, 2);

    private AfterAPackChangedTests() {
    }

    /** A save with some items taken out of the game. */
    private static CompoundTag without(CompoundTag saved, List<Item> gone) {
        for (String key : Set.copyOf(saved.getAllKeys())) {
            if (saved.get(key) instanceof CompoundTag inner) {
                without(inner, gone);
            } else if (saved.get(key) instanceof StringTag id && gone.stream().anyMatch(item -> BuiltInRegistries.ITEM.getKey(item).toString().equals(id.getAsString()))) {
                saved.putString(key, "a_mod_that_left:" + id.getAsString().replace(':', '_'));
            }
        }
        return saved;
    }

    /**
     * A chunk with a machine of ours that a later version no longer has: the game reads air there and drops what the machine was, and
     * the machines beside it are read with all that is in them.
     */
    @GameTest(template = PLATFORM)
    public static void aMachineThatIsGoneTakesNothingElseWithIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ChunkPos chunk = new ChunkPos(helper.absolutePos(SPOT));
        List<BlockPos> spots = BlockPos.betweenClosedStream(new BlockPos(0, 2, 0), new BlockPos(4, 2, 4)).map(BlockPos::immutable)
                .filter(spot -> new ChunkPos(helper.absolutePos(spot)).equals(chunk)).limit(3).toList();
        helper.assertValueEqual(spots.size(), 3, "the rig: spots of the platform in one chunk");
        BlockPos gone = helper.absolutePos(spots.get(0));
        helper.setBlock(spots.get(0), ModBlocks.RESONANCE_CRUSHER.get());
        CrateBlockEntity crate = StoreRigs.crate(helper, spots.get(1), new ItemStack(Items.IRON_INGOT), 20);
        helper.setBlock(spots.get(2), ModBlocks.CRYSTAL_CHARGER.get());
        EnergyBalanceTests.at(helper, spots.get(2), MachineBlockEntity.class).energyStorage().setEnergy(777);
        String id = BuiltInRegistries.BLOCK.getKey(ModBlocks.RESONANCE_CRUSHER.get()).toString();

        CompoundTag saved = ChunkSerializer.write(level, level.getChunk(chunk.x, chunk.z));
        int[] renamed = new int[1];
        rename(saved, id, ActualGenerators.MODID + ":a_machine_that_is_gone", renamed);
        helper.assertValueEqual(renamed[0], 2, "the rig: the crusher's block and its block entity, each named once in the chunk");
        // The light of the chunk that stands there is left alone.
        saved.putBoolean("isLightOn", false);
        if (!(ChunkSerializer.read(level, level.getPoiManager(), new RegionStorageInfo("rig", level.dimension(), "chunk"), chunk, saved) instanceof ImposterProtoChunk read)) {
            throw new GameTestAssertException("the rig: a whole chunk is read");
        }
        LevelChunk back = read.getWrapped();
        back.runPostLoad();
        helper.assertTrue(back.getBlockState(gone).isAir(), "air where the machine was that is gone, and there is " + back.getBlockState(gone));
        helper.assertTrue(back.getBlockEntities().get(gone) == null, "nothing of it is left: " + back.getBlockEntities().get(gone));
        helper.assertTrue(back.getBlockEntities().get(helper.absolutePos(spots.get(1))) instanceof CrateBlockEntity kept && nuggets(kept) == nuggets(crate) && nuggets(kept) == 180,
                "the Crate beside it has its 20 ingots");
        helper.assertTrue(back.getBlockEntities().get(helper.absolutePos(spots.get(2))) instanceof MachineBlockEntity kept && kept.energyStorage().stored() == 777,
                "the charger beside it has its 777 FE");
        helper.succeed();
    }

    private static void rename(Tag tag, String from, String to, int[] renamed) {
        if (tag instanceof CompoundTag compound) {
            for (String key : Set.copyOf(compound.getAllKeys())) {
                if (compound.get(key) instanceof StringTag text && text.getAsString().equals(from)) {
                    compound.putString(key, to);
                    renamed[0]++;
                } else {
                    rename(compound.get(key), from, to, renamed);
                }
            }
        } else if (tag instanceof ListTag list) {
            list.forEach(entry -> rename(entry, from, to, renamed));
        }
    }

    /** What is in a Crate, counted in nuggets: they and the ingots of the game are one family. */
    private static long nuggets(CrateBlockEntity crate) {
        ItemFamily family = crate.family();
        return family == null ? 0 : family.forms().getFirst().is(Items.IRON_NUGGET) ? crate.count() : -1;
    }

    /**
     * A Crate counts in nuggets and remembers the ingots it was given, and each may be the item of a mod that leaves the pack.
     * What is still in the game is still in the Crate, in one that stands and in one that is carried.
     */
    @GameTest(template = PLATFORM)
    public static void aCrateKeepsWhatIsStillInTheGame(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        List<String> wrong = new ArrayList<>();
        for (List<Item> gone : List.of(List.<Item>of(), List.of(Items.IRON_NUGGET), List.of(Items.IRON_INGOT), List.of(Items.IRON_NUGGET, Items.IRON_INGOT))) {
            long left = gone.size() == 2 ? 0 : 180;
            CrateBlockEntity crate = StoreRigs.crate(helper, SPOT, new ItemStack(Items.IRON_INGOT), 20);
            CompoundTag carried = (CompoundTag) MultiblockControllerBlockEntity.asItem(helper.getBlockState(SPOT), crate).save(registries);
            Saves.reload(helper, SPOT, saved -> without(saved, gone));
            long stands = nuggets(EnergyBalanceTests.at(helper, SPOT, CrateBlockEntity.class));
            if (stands != left) {
                wrong.add("one that stands has " + stands + " nuggets of " + left + " without " + gone);
            }
            helper.setBlock(SPOT, Blocks.AIR);
            ItemStack item = OversizedStacks.read(without(carried, gone), registries);
            helper.assertTrue(item.is(ModItems.CRATE.get()), "a carried Crate is there without " + gone);
            // The game takes what it could read of an item; a store of another mod may take a whole one only.
            if (left > 0 && ItemStack.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), without(carried, gone)).isError()) {
                wrong.add("one that is carried cannot be read whole without " + gone);
            }
            long shown = item.has(ModDataComponents.CRATE.get()) ? Objects.requireNonNull(item.get(ModDataComponents.CRATE.get())).shownCount() : 0;
            long says = left == 0 ? 0 : gone.contains(Items.IRON_INGOT) ? 180 : 20;
            if (shown != says) {
                wrong.add("one that is carried says " + shown + " and has " + says + " without " + gone);
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, item);
            LogicPadTests.rightClick(helper, player, SPOT.below(), false);
            long set = nuggets(EnergyBalanceTests.at(helper, SPOT, CrateBlockEntity.class));
            if (set != left) {
                wrong.add("one that was carried has " + set + " nuggets of " + left + " without " + gone);
            }
            helper.setBlock(SPOT, Blocks.AIR);
        }
        helper.assertTrue(wrong.isEmpty(), "a Crate of 20 ingots: " + String.join("; ", wrong));
        helper.succeed();
    }

    /** A Stratum Tank that came off before 2026-12-29 has its fluids in another component: it is as full as one of today, and burns as little. */
    @GameTest(template = PLATFORM)
    public static void aTankOfAnOlderVersionOutlastsLava(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack tank = new ItemStack(ModBlocks.STRATUM_TANK.get());
        tank.set(ModDataComponents.FLUIDS.get(), List.of(SimpleFluidContent.copyOf(new FluidStack(Fluids.WATER, 500))));
        ItemStack old = OversizedStacks.read((CompoundTag) tank.save(level.registryAccess()), level.registryAccess());
        Vec3 at = helper.absoluteVec(new Vec3(2.5, 2, 2.5));
        List<String> burnt = new ArrayList<>();
        for (var source : List.of(level.damageSources().lava(), level.damageSources().inFire(), level.damageSources().explosion(null, null))) {
            ItemEntity lying = new ItemEntity(level, at.x, at.y, at.z, old.copy());
            lying.hurt(source, 100);
            if (lying.isRemoved()) {
                burnt.add(source.getMsgId());
            }
        }
        helper.assertTrue(burnt.isEmpty(), "an older version's tank with water in it is destroyed by " + burnt);
        helper.succeed();
    }

    /** A mod may let an item stack to millions, and 1,024 stacks of it were more than an int: the machine that held some did not load. */
    @GameTest(template = PLATFORM)
    public static void aMachineLoadsWhatStacksToMillions(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        helper.setBlock(SPOT, ModBlocks.hatch(HatchKind.ITEM, HatchDirection.INPUT, MachineTier.NONE).get());
        HatchBlockEntity hatch = EnergyBalanceTests.at(helper, SPOT, HatchBlockEntity.class);
        hatch.items().setStackInSlot(0, new ItemStack(Items.DISC_FRAGMENT_5, 200));
        CompoundTag saved = hatch.saveWithFullMetadata(registries);
        DataComponentMap shipped = Items.DISC_FRAGMENT_5.components();
        List<String> wrong = new ArrayList<>();
        for (int stacksTo : new int[]{64, 1 << 20, 1 << 21, 1 << 22, 1 << 30, Integer.MAX_VALUE}) {
            try {
                ObfuscationReflectionHelper.setPrivateValue(Item.class, Items.DISC_FRAGMENT_5,
                        DataComponentMap.builder().addAll(shipped).set(DataComponents.MAX_STACK_SIZE, stacksTo).build(), "components");
                helper.assertValueEqual(new ItemStack(Items.DISC_FRAGMENT_5).getMaxStackSize(), stacksTo, "the rig: what it stacks to");
                BlockEntity back = BlockEntity.loadStatic(helper.absolutePos(SPOT), helper.getBlockState(SPOT), saved, registries);
                int left = back instanceof HatchBlockEntity loaded ? loaded.items().getStackInSlot(0).getCount() : 0;
                if (left != 200) {
                    wrong.add(left + " of 200 that stack to " + stacksTo + (back == null ? ", and the hatch is gone" : ""));
                }
            } finally {
                ObfuscationReflectionHelper.setPrivateValue(Item.class, Items.DISC_FRAGMENT_5, shipped, "components");
            }
        }
        helper.assertTrue(wrong.isEmpty(), "an Item Hatch comes back from its save with " + String.join("; with ", wrong));
        helper.succeed();
    }

    /** The rest of the Undying Module is no longer than it is set to now, however long a player's file says. */
    @GameTest(template = EMPTY)
    public static void aSavedRestIsNoLongerThanItIsNow(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        String key = ModAttachments.UNDYING_REST.getId().toString();
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        UndyingRest rests = new UndyingRest(player);
        rests.deserializeNBT(registries, IntTag.valueOf(600));
        player.setData(ModAttachments.UNDYING_REST, rests);
        CompoundTag saved = player.saveWithoutId(new CompoundTag());
        helper.assertValueEqual(saved.getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY).getInt(key), 600, "the rig: the rest in a player's file");
        int most = ServerConfig.valueOr(ServerConfig.GEAR_UNDYING_REST_TICKS, 1_200);
        List<String> wrong = new ArrayList<>();
        for (int says : new int[]{600, most, 72_000, Integer.MAX_VALUE, -1, Integer.MIN_VALUE}) {
            saved.getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY).putInt(key, says);
            ServerPlayer back = LogicPadTests.testPlayer(helper);
            back.load(saved);
            UndyingRest rest = back.getExistingDataOrNull(ModAttachments.UNDYING_REST);
            IntTag left = rest == null ? null : rest.serializeNBT(registries);
            int ticks = left == null ? 0 : left.getAsInt();
            if (ticks != Math.clamp(says, 0, most)) {
                wrong.add("a file that says " + says + " makes it " + ticks);
            }
        }
        helper.assertTrue(wrong.isEmpty(), "the Undying Module rests " + most + " ticks: " + String.join("; ", wrong));
        helper.succeed();
    }

    private static Set<Block> digs(ItemStack tool) {
        return BuiltInRegistries.BLOCK.stream().filter(block -> tool.isCorrectToolForDrops(block.defaultBlockState())).collect(Collectors.toSet());
    }

    private static void digsAs(List<String> materials) {
        ServerConfig.GEAR_DIGS_AS.set(materials);
        ServerConfig.invalidate();
    }

    /** A tool material nobody knows was one that no block is too hard for: a misspelt line made a Lead drill dig all there is. */
    @GameTest(template = EMPTY, batch = "digs_as_nobody_knows")
    public static void aToolMaterialNobodyKnowsDigsLikeTheShippedOne(GameTestHelper helper) {
        List<String> shipped = List.copyOf(ServerConfig.GEAR_DIGS_AS.get());
        List<String> wrong = new ArrayList<>();
        try {
            for (var tool : List.of(ModItems.TUNING_DRILL, ModItems.ARC_CUTTER)) {
                for (int grade = 0; grade < shipped.size(); grade++) {
                    ItemStack held = GearRigs.fitted(new ItemStack(tool.get()), GearRigs.full(grade));
                    digsAs(shipped);
                    Set<Block> before = digs(held);
                    // Twice each: what is asked for once must not be known from then on.
                    for (String typed : List.of("minecraft:iorn", "minecraft:iorn", "gone_mod:steel", "not a name", "", "iron_pickaxe")) {
                        digsAs(List.of(typed));
                        Set<Block> now = digs(held);
                        if (!now.equals(before)) {
                            wrong.add(tool.getId().getPath() + " " + grade + " as \"" + typed + "\" digs " + now.size() + " blocks and not " + before.size());
                        }
                    }
                    digsAs(List.of("minecraft:netherite"));
                    helper.assertValueEqual(held.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()), tool == ModItems.TUNING_DRILL,
                            "a pack's own word counts: whether " + tool.getId().getPath() + " " + grade + " digs obsidian as netherite does");
                }
            }
            digsAs(shipped);
            helper.assertTrue(!digs(GearRigs.fitted(ModItems.TUNING_DRILL.toStack(), GearRigs.full(GearRigs.LEAD))).contains(Blocks.OBSIDIAN),
                    "the rig: a Lead drill digs no obsidian");
        } finally {
            digsAs(shipped);
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " tools dig as a material nobody knows: " + wrong.stream().limit(4).toList());
        helper.succeed();
    }
}
