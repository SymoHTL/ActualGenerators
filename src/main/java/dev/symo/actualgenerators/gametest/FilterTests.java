package dev.symo.actualgenerators.gametest;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.FilterTerms;
import dev.symo.actualgenerators.logistics.LostPicture;
import dev.symo.actualgenerators.logistics.NamePattern;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.menu.FilterMenu;
import dev.symo.actualgenerators.network.FromClient;
import dev.symo.actualgenerators.recipe.FilterCopyRecipe;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.CriterionProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CollectionTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.lang.reflect.Constructor;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The Filter item on its own: one list, each entry on the lists it is switched onto and letting
 * its match through or stopping it, what a click adds, what "match NBT" means, what a trait entry
 * reads, what the window's buttons do, and what crafting does to it.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class FilterTests {
    private static final String EMPTY = "empty";
    private static final String PLATFORM = "platform";

    private FilterTests() {
    }

    @GameTest(template = EMPTY)
    public static void anEmptyListMeansAnythingAndAWhitelistMeansExactly(GameTestHelper helper) {
        ItemStack cobble = new ItemStack(Items.COBBLESTONE);
        ItemStack dirt = new ItemStack(Items.DIRT);

        FilterContents blank = FilterContents.EMPTY;
        helper.assertTrue(blank.allowsItem(cobble, PadAction.IN) && blank.allowsItem(dirt, PadAction.OUT),
                "a blank filter passes anything, either way");

        FilterContents both = blank.add(FilterContents.Entry.ofItem(cobble));
        helper.assertTrue(both.allowsItem(cobble, PadAction.IN) && both.allowsItem(cobble, PadAction.OUT), "a fresh entry counts both ways");
        helper.assertTrue(!both.allowsItem(dirt, PadAction.IN) && !both.allowsItem(dirt, PadAction.OUT), "and stops what is not on it, both ways");

        FilterContents only = blank.add(FilterContents.Entry.ofItem(cobble).withDirections(true, false, false));
        helper.assertTrue(only.allowsItem(cobble, PadAction.IN) && !only.allowsItem(dirt, PadAction.IN),
                "switched to receiving only, it is the receiving whitelist");
        helper.assertTrue(only.allowsItem(dirt, PadAction.OUT), "while the sending list, with nothing on it, passes anything");

        FilterContents sending = blank.add(FilterContents.Entry.ofItem(dirt).withDirections(false, true, true));
        helper.assertTrue(sending.allowsItem(dirt, PadAction.OUT) && !sending.allowsItem(cobble, PadAction.OUT), "and the other way round");
        helper.assertTrue(sending.allowsItem(cobble, PadAction.IN), "says nothing about receiving");

        FilterContents off = blank.add(FilterContents.Entry.ofItem(cobble).withDirections(false, false, false));
        helper.assertTrue(off.allowsItem(dirt, PadAction.IN) && off.allowsItem(dirt, PadAction.OUT), "an entry switched off both ways is no list");
        helper.assertValueEqual(off.count(PadAction.IN) + off.count(PadAction.OUT), 0, "and counts for neither");
        helper.assertValueEqual(both.count(PadAction.IN) + both.count(PadAction.OUT), 2, "where a fresh one counts for both");

        helper.succeed();
    }

    /**
     * A filter is sent to its owner again only when it no longer equals what was sent, so an entry that differs in any one
     * part is another entry. Push was left out of that until 2026-12-25: its button was pressed and the window kept the old
     * mark. Every part of the record is asked, a new one included.
     */
    @GameTest(template = EMPTY)
    public static void everyPartOfAnEntryTellsTwoApart(GameTestHelper helper) throws ReflectiveOperationException {
        FilterContents.Entry entry = FilterContents.Entry.ofItem(new ItemStack(Items.COBBLESTONE));
        Map<String, Object> others = Map.ofEntries(
                Map.entry("item", new ItemStack(Items.DIRT)),
                Map.entry("fluid", new FluidStack(Fluids.WATER, 1)),
                Map.entry("chemical", Optional.of(ResourceLocation.withDefaultNamespace("some_gas"))),
                Map.entry("lost", Optional.of(new LostPicture(false, new CompoundTag()))),
                Map.entry("kind", FilterContents.Kind.MOD),
                Map.entry("key", Optional.of(ResourceLocation.withDefaultNamespace("some_key"))),
                Map.entry("matchComponents", !entry.matchComponents()),
                Map.entry("receive", !entry.receive()),
                Map.entry("send", !entry.send()),
                Map.entry("push", !entry.push()),
                Map.entry("blacklist", !entry.blacklist()),
                Map.entry("terms", new FilterTerms("", NamePattern.NONE, true, entry.terms().enchanted(), 0, 100, 0, 0, entry.terms().slots())));

        RecordComponent[] parts = FilterContents.Entry.class.getRecordComponents();
        Class<?>[] types = new Class<?>[parts.length];
        Object[] values = new Object[parts.length];
        for (int part = 0; part < parts.length; part++) {
            types[part] = parts[part].getType();
            values[part] = parts[part].getAccessor().invoke(entry);
        }
        Constructor<FilterContents.Entry> made = FilterContents.Entry.class.getDeclaredConstructor(types);
        helper.assertTrue(made.newInstance(values).equals(entry), "the same parts are the same entry");
        List<String> missed = new ArrayList<>();
        for (int part = 0; part < parts.length; part++) {
            String name = parts[part].getName();
            helper.assertTrue(others.containsKey(name), "the entry has a part this test has no second value for: " + name);
            Object[] changed = values.clone();
            changed[part] = others.get(name);
            if (made.newInstance(changed).equals(entry)) missed.add(name);
        }
        helper.assertTrue(missed.isEmpty(), "two entries that differ in these count as the same: " + missed);
        helper.succeed();
    }

    /**
     * Push is the third thing an entry can count for, and an entry from before it had a switch goes on as it did: a push
     * asked the list for sending then. What is saved now carries the switch, out of a save and off the wire.
     */
    @GameTest(template = EMPTY)
    public static void pushIsAnActionOfItsOwnAndAnOldEntrysFollowsItsOut(GameTestHelper helper) {
        ItemStack cobble = new ItemStack(Items.COBBLESTONE);
        ItemStack dirt = new ItemStack(Items.DIRT);
        FilterContents.Entry entry = FilterContents.Entry.ofItem(cobble);
        helper.assertTrue(entry.on(PadAction.PUSH), "a fresh entry counts for a push too");
        FilterContents only = FilterContents.EMPTY.add(entry.withDirections(false, false, true));
        helper.assertTrue(only.allowsItem(cobble, PadAction.PUSH) && !only.allowsItem(dirt, PadAction.PUSH), "on Push alone it is the list for pushes");
        helper.assertTrue(only.allowsItem(dirt, PadAction.IN) && only.allowsItem(dirt, PadAction.OUT) && !only.namesItemsForOut(),
                "and says nothing about In or Out");

        RegistryOps<Tag> ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        for (PadAction action : PadAction.values()) {
            FilterContents.Entry off = entry.switched(action);
            helper.assertTrue(!off.on(action) && off.switched(action).equals(entry), action + " off and on again");
            Tag saved = FilterContents.Entry.CODEC.encodeStart(ops, off).getOrThrow();
            helper.assertValueEqual(FilterContents.Entry.CODEC.parse(ops, saved).getOrThrow(), off, "without " + action + ", out of a save");
            RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
            FilterContents.Entry.STREAM_CODEC.encode(wire, off);
            helper.assertValueEqual(FilterContents.Entry.STREAM_CODEC.decode(wire), off, "without " + action + ", off the wire");
            helper.assertValueEqual(off.asSentByAClient(helper.getLevel().registryAccess()), off, "without " + action + ", as a client sends it");

            CompoundTag old = (CompoundTag) saved.copy();
            old.remove("push");
            FilterContents.Entry before = FilterContents.Entry.CODEC.parse(ops, old).getOrThrow();
            helper.assertValueEqual(before.push(), off.send(), "Push of an entry saved before 2026-12-25 without " + action);
        }
        helper.succeed();
    }

    /** Whitelist or blacklist is the entry's own, and a blacklist entry wins. */
    @GameTest(template = EMPTY)
    public static void aBlacklistEntryStopsItsMatchAndWinsOverAWhitelistOne(GameTestHelper helper) {
        ItemStack cobble = new ItemStack(Items.COBBLESTONE);
        ItemStack dirt = new ItemStack(Items.DIRT);
        ItemStack sand = new ItemStack(Items.SAND);

        FilterContents allBut = FilterContents.EMPTY.add(FilterContents.Entry.ofItem(dirt).withBlacklist(true));
        helper.assertTrue(allBut.allowsItem(cobble, PadAction.IN) && allBut.allowsItem(sand, PadAction.OUT),
                "a blacklist entry alone passes everything else");
        helper.assertTrue(!allBut.allowsItem(dirt, PadAction.IN) && !allBut.allowsItem(dirt, PadAction.OUT), "and stops its match, both ways");

        FilterContents mixed = allBut.add(FilterContents.Entry.ofItem(cobble));
        helper.assertTrue(mixed.allowsItem(cobble, PadAction.IN), "with a whitelist entry beside it, the whitelisted thing passes");
        helper.assertTrue(!mixed.allowsItem(sand, PadAction.IN), "what is on neither list is stopped, since there is now a whitelist");
        helper.assertTrue(!mixed.allowsItem(dirt, PadAction.IN), "and the blacklisted thing is still stopped");

        FilterContents logs = FilterContents.EMPTY
                .add(FilterContents.Entry.ofItem(new ItemStack(Items.OAK_LOG)).withTag(ResourceLocation.parse("minecraft:logs")))
                .add(FilterContents.Entry.ofItem(new ItemStack(Items.BIRCH_LOG)).withBlacklist(true));
        helper.assertTrue(logs.allowsItem(new ItemStack(Items.OAK_LOG), PadAction.IN), "every log is allowed by the tag");
        helper.assertTrue(!logs.allowsItem(new ItemStack(Items.BIRCH_LOG), PadAction.IN), "except the one a blacklist entry names");

        FilterContents oneWay = FilterContents.EMPTY.add(FilterContents.Entry.ofItem(dirt).withBlacklist(true).withDirections(true, false, false));
        helper.assertTrue(!oneWay.allowsItem(dirt, PadAction.IN) && oneWay.allowsItem(dirt, PadAction.OUT), "a blacklist entry has directions too");

        helper.assertTrue(!FilterContents.Entry.ofItem(dirt).withBlacklist(true).equals(FilterContents.Entry.ofItem(dirt)),
                "and the mode is part of the entry, so the filters differ");

        helper.succeed();
    }

    /** Pipez's two modes: ignore the data (the default), or insist on every component the entry has. */
    @GameTest(template = EMPTY)
    public static void matchingComponentsMeansTheStackMustCarryWhatTheEntryCarries(GameTestHelper helper) {
        ItemStack plain = new ItemStack(Items.COBBLESTONE);
        ItemStack named = plain.copy();
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Rock"));
        ItemStack namedAndMore = named.copy();
        namedAndMore.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("A fine rock"))));
        ItemStack otherName = plain.copy();
        otherName.set(DataComponents.CUSTOM_NAME, Component.literal("Stone"));

        FilterContents.Entry ignoring = FilterContents.Entry.ofItem(named);
        helper.assertTrue(!ignoring.matchComponents(), "an entry ignores data unless told otherwise");
        helper.assertTrue(ignoring.matches(plain) && ignoring.matches(named) && ignoring.matches(otherName),
                "ignoring: the item is the item, whatever it is called");

        FilterContents.Entry matching = ignoring.withMatchComponents(true);
        helper.assertTrue(!matching.matches(plain), "matching: a plain one has no name, so no");
        helper.assertTrue(matching.matches(named), "the same name passes");
        helper.assertTrue(matching.matches(namedAndMore), "so does one with more on it, which is Pipez's rule");
        helper.assertTrue(!matching.matches(otherName), "a different name does not");
        helper.assertTrue(!matching.equals(ignoring), "and the flag is part of the entry, so the filters differ");

        helper.succeed();
    }

    /** A fluid entry answers fluid questions only, an item entry item questions only. */
    @GameTest(template = EMPTY)
    public static void aFluidEntryFiltersFluidsAndLeavesItemsAlone(GameTestHelper helper) {
        FluidStack water = new FluidStack(Fluids.WATER, 1000);
        FluidStack lava = new FluidStack(Fluids.LAVA, 1000);

        FilterContents filter = FilterContents.EMPTY.add(FilterContents.Entry.ofFluid(water));
        helper.assertTrue(filter.allowsFluid(water, PadAction.IN), "a water entry passes water");
        helper.assertTrue(!filter.allowsFluid(lava, PadAction.IN), "and stops lava");
        helper.assertTrue(filter.allowsItem(new ItemStack(Items.COBBLESTONE), PadAction.IN),
                "while items, which it says nothing about, all pass");

        helper.succeed();
    }

    /** Any damaged item, any enchanted item, from older saves: the picture is only a picture, the stack is what is read. */
    @GameTest(template = EMPTY)
    public static void damagedAndEnchantedEntriesReadTheStackNotThePicture(GameTestHelper helper) {
        ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        ItemStack worn = sword.copy();
        worn.setDamageValue(10);
        Holder<Enchantment> sharpness = helper.getLevel().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
        ItemStack sharp = sword.copy();
        sharp.enchant(sharpness, 1);
        ItemStack book = EnchantedBookItem.createForEnchantment(new EnchantmentInstance(sharpness, 1));

        FilterContents.Entry damaged = FilterContents.Entry.ofItem(pickaxe).withKind(FilterContents.Kind.DAMAGED, null);
        helper.assertTrue(damaged.matches(worn), "a damaged entry passes a worn sword, whatever the picture shows");
        helper.assertTrue(!damaged.matches(sword) && !damaged.matches(pickaxe), "and not a fresh one, not even the pictured item");

        FilterContents.Entry enchanted = FilterContents.Entry.ofItem(pickaxe).withKind(FilterContents.Kind.ENCHANTED, null);
        helper.assertTrue(enchanted.matches(sharp), "an enchanted entry passes an enchanted sword");
        helper.assertTrue(enchanted.matches(book), "and an enchanted book, whose enchantment is stored, not worn");
        helper.assertTrue(!enchanted.matches(sword) && !enchanted.matches(new ItemStack(Items.BOOK)), "and stops plain ones");

        helper.assertTrue(!damaged.withMatchComponents(true).matchComponents(), "a trait entry reads no NBT");
        helper.assertValueEqual(damaged.itself(), FilterContents.Entry.ofItem(pickaxe), "and itself again is the pictured pickaxe");
        helper.assertTrue(!FilterContents.Entry.ofFluid(new FluidStack(Fluids.WATER, 1000))
                .withKind(FilterContents.Kind.DAMAGED, null).matches(new FluidStack(Fluids.WATER, 1000)), "a fluid is never damaged");

        helper.succeed();
    }

    /** Left click writes the item, right click the fluid inside it, an empty hand nothing. */
    @GameTest(template = EMPTY)
    public static void aClickPutsTheItemInAndARightClickItsFluid(GameTestHelper helper) {
        ItemStack bucket = new ItemStack(Items.WATER_BUCKET);

        FilterContents.Entry left = FilterMenu.entryFor(bucket, false);
        helper.assertTrue(!left.isFluid() && left.item().is(Items.WATER_BUCKET), "left: the bucket");

        FilterContents.Entry right = FilterMenu.entryFor(bucket, true);
        helper.assertTrue(right.isFluid() && right.fluid().is(Fluids.WATER), "right: the water in it");

        FilterContents.Entry cobble = FilterMenu.entryFor(new ItemStack(Items.COBBLESTONE), true);
        helper.assertTrue(!cobble.isFluid() && cobble.item().is(Items.COBBLESTONE),
                "right on something with no fluid in it: the item, since there is nothing else to write");
        helper.assertTrue(FilterMenu.entryFor(ItemStack.EMPTY, false).isEmpty(), "an empty hand writes nothing");
        helper.assertTrue(FilterContents.EMPTY.add(FilterMenu.entryFor(ItemStack.EMPTY, false)).isBlank(),
                "and adding nothing adds nothing");

        FilterContents.Entry sendingBlock = FilterContents.Entry.ofItem(bucket).withDirections(false, true, true).withBlacklist(true);
        FilterContents.Entry repictured = sendingBlock.repictured(FilterContents.Entry.ofItem(new ItemStack(Items.DIRT)));
        helper.assertTrue(repictured.item().is(Items.DIRT) && !repictured.receive() && repictured.send() && repictured.blacklist(),
                "a new picture on an entry keeps the entry's switches");

        helper.succeed();
    }

    /**
     * The Reset tab in the list page's bay takes every entry off at once, pressed through the menu
     * as the window presses it, and leaves the filter as the crafting table makes it, so the two
     * stack again. An empty filter has nothing to reset.
     */
    @GameTest(template = EMPTY)
    public static void theResetTabTakesEveryEntryOffAndLeavesTheFilterAsCrafted(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        ItemStack filter = ModItems.FILTER.toStack();
        FilterItem.setContents(filter, FilterContents.EMPTY
                .add(FilterContents.Entry.ofItem(new ItemStack(Items.COBBLESTONE)))
                .add(FilterContents.Entry.ofFluid(new FluidStack(Fluids.WATER, 1000)))
                .add(FilterContents.Entry.ofItem(new ItemStack(Items.DIRT)).withBlacklist(true)));
        player.getInventory().setItem(0, filter);
        FilterMenu menu = new FilterMenu(1, player.getInventory(), 0);

        helper.assertTrue(menu.clickMenuButton(player, FilterMenu.BUTTON_RESET), "Reset is a button");
        helper.assertValueEqual(menu.contents().size(), 0, "every entry is off");
        helper.assertTrue(ItemStack.isSameItemSameComponents(menu.filter(), ModItems.FILTER.toStack()),
                "and the filter is the one the crafting table makes, so the two stack");
        helper.assertTrue(!menu.clickMenuButton(player, FilterMenu.BUTTON_RESET), "an empty filter has nothing to reset");
        helper.succeed();
    }

    /**
     * What an entry's Data page shows is what Apply reads: the same text, not touched, is the same data again. The game's
     * print for a debugger wrote a list as {@code list<TAG_String>[1] [} and an array without its numbers, so an item with
     * lore, a full Shulker Box or a player's head was refused as it stood (found by reading, 2026-12-30).
     */
    @GameTest(template = EMPTY)
    public static void theDataPageReadsBackWhatItShows(GameTestHelper helper) {
        ItemStack lore = new ItemStack(Items.STICK);
        lore.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("it's \"one\" line \\ {of, two}"), Component.literal("\u00e4 \u00a7cred\nnew"))));
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(lore, ItemStack.EMPTY, new ItemStack(Items.DIRT, 5))));
        ItemStack head = new ItemStack(Items.PLAYER_HEAD);
        head.set(DataComponents.PROFILE, new ResolvableProfile(new GameProfile(new UUID(-3, 7), "Somebody")));
        ItemStack blade = new ItemStack(Items.DIAMOND_SWORD);
        blade.setDamageValue(12);
        blade.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY.withModifierAdded(Attributes.ATTACK_DAMAGE,
                new AttributeModifier(ResourceLocation.withDefaultNamespace("test"), -2.5, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND));
        ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
        rocket.set(DataComponents.FIREWORKS, new Fireworks(1, List.of(
                new FireworkExplosion(FireworkExplosion.Shape.STAR, IntList.of(0xFF0000, -1), IntList.of(2), true, false))));
        CompoundTag every = new CompoundTag();
        every.putByteArray("bytes", new byte[] {1, -2});
        every.putIntArray("ints", new int[] {3, -4});
        every.putLongArray("longs", new long[] {5, Long.MIN_VALUE});
        every.putIntArray("none", new int[0]);
        every.putByte("a key: with, signs", (byte) 6);
        every.putShort("short", (short) 7);
        every.putLong("long", 8);
        every.putFloat("float", 0.1F);
        every.putDouble("double", 1.0E-9);
        every.put("empty", new ListTag());
        every.put("compound", new CompoundTag());
        ItemStack numbers = new ItemStack(Items.PAPER);
        numbers.set(DataComponents.CUSTOM_DATA, CustomData.of(every));

        RegistryOps<Tag> ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        List<String> wrong = new ArrayList<>();
        for (ItemStack stack : List.of(lore, box, head, blade, rocket, numbers)) {
            Tag shown = DataComponentPatch.CODEC.encodeStart(ops, stack.getComponentsPatch()).getOrThrow();
            try {
                Tag read = FromClient.read(FromClient.write(shown));
                if (!read.equals(shown) || !DataComponentPatch.CODEC.parse(ops, read).getOrThrow().equals(stack.getComponentsPatch())) {
                    wrong.add(stack + " comes back as " + read);
                }
            } catch (CommandSyntaxException e) {
                wrong.add(stack + " is refused: " + e.getMessage());
            }
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " of 6 on the Data page: " + String.join("; ", wrong));
        helper.succeed();
    }

    /**
     * An entry a client sends is one the save can write. The window's own entries are one of an
     * item; a modified client sent an item of 100, it went into a pad, and every time that chunk
     * was sent to a player the save threw and the server stopped. Through the menu, as the
     * payload hands it over: the count comes down to one, a fluid to a bucket, and an entry no
     * save could write (a component past its codec's range) is refused without taking the place
     * of the entry it was sent for.
     */
    @GameTest(template = EMPTY)
    public static void anEntryAClientSendsIsOneTheSaveCanWrite(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.getInventory().setItem(0, ModItems.FILTER.toStack());
        FilterMenu menu = new FilterMenu(1, player.getInventory(), 0);
        ItemStack unsaveable = new ItemStack(Items.DIRT);
        unsaveable.set(DataComponents.MAX_STACK_SIZE, 500);

        menu.setEntry(0, sent(new ItemStack(Items.COBBLESTONE, 100), FluidStack.EMPTY));
        menu.setEntry(1, sent(ItemStack.EMPTY, new FluidStack(Fluids.WATER, 1_000_000)));
        menu.setEntry(0, sent(unsaveable, FluidStack.EMPTY));
        menu.setEntry(2, sent(unsaveable, FluidStack.EMPTY));

        RegistryOps<Tag> ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        var saved = ItemStack.OPTIONAL_CODEC.encodeStart(ops, menu.filter());
        helper.assertTrue(saved.result().isPresent(), "the filter saves: " + saved.error().map(Object::toString).orElse(""));
        List<FilterContents.Entry> entries = menu.contents().entries();
        helper.assertValueEqual(entries.size(), 2, "the cobblestone and the water are on it, the dirt no save could write is not");
        helper.assertValueEqual(entries.get(0).item().getCount(), 1, "one cobblestone, not the hundred sent");
        helper.assertValueEqual(entries.get(1).fluid().getAmount(), 1000, "a bucket of water, not the thousand sent");
        helper.succeed();
    }

    private static FilterContents.Entry sent(ItemStack item, FluidStack fluid) {
        return new FilterContents.Entry(item, fluid, FilterContents.Kind.EXACT, java.util.Optional.empty(), false, true, true, true, false);
    }

    /** The six buttons of an entry, by absolute index, through the menu as the window presses them. */
    @GameTest(template = EMPTY)
    public static void theWindowsButtonsFlipAnEntrysSwitchesAndRemoveIt(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        ItemStack filter = ModItems.FILTER.toStack();
        FilterItem.setContents(filter, FilterContents.EMPTY
                .add(FilterContents.Entry.ofItem(new ItemStack(Items.COBBLESTONE)))
                .add(FilterContents.Entry.ofItem(new ItemStack(Items.DIRT))));
        player.getInventory().setItem(0, filter);
        FilterMenu menu = new FilterMenu(1, player.getInventory(), 0);

        helper.assertTrue(menu.clickMenuButton(player, FilterMenu.entryButton(1, FilterMenu.ENTRY_RECEIVE)), "IN is a button");
        helper.assertTrue(!menu.entry(1).receive() && menu.entry(1).send(), "that switches receiving off for that entry");
        helper.assertTrue(menu.entry(0).receive(), "and no other");
        menu.clickMenuButton(player, FilterMenu.entryButton(1, FilterMenu.ENTRY_SEND));
        helper.assertTrue(!menu.entry(1).send(), "EX likewise");
        helper.assertTrue(menu.entry(1).push(), "and neither says anything about Push");
        menu.clickMenuButton(player, FilterMenu.entryButton(1, FilterMenu.ENTRY_PUSH));
        helper.assertTrue(!menu.entry(1).push() && menu.entry(0).push(), "which has a button of its own");
        menu.clickMenuButton(player, FilterMenu.entryButton(1, FilterMenu.ENTRY_PUSH));
        helper.assertTrue(menu.entry(1).push(), "that switches it on again too");
        menu.clickMenuButton(player, FilterMenu.entryButton(1, FilterMenu.ENTRY_MODE));
        helper.assertTrue(menu.entry(1).blacklist(), "the mode button makes it a blacklist entry");
        menu.clickMenuButton(player, FilterMenu.entryButton(1, FilterMenu.ENTRY_MATCH));
        helper.assertTrue(menu.entry(1).matchComponents(), "the match button makes its data count");
        helper.assertTrue(!menu.clickMenuButton(player, FilterMenu.entryButton(5, FilterMenu.ENTRY_MODE)),
                "a button for a row that is not there does nothing");

        menu.setEntry(-1, FilterContents.Entry.ofFluid(new FluidStack(Fluids.WATER, 1000)));
        helper.assertValueEqual(menu.contents().size(), 3, "an entry set past the end is added, the way a click on the page's slot adds");
        menu.setEntry(0, FilterContents.Entry.ofItem(new ItemStack(Items.SAND)));
        helper.assertTrue(menu.entry(0).item().is(Items.SAND), "and one set at an index replaces");

        menu.clickMenuButton(player, FilterMenu.entryButton(0, FilterMenu.ENTRY_REMOVE));
        helper.assertValueEqual(menu.contents().size(), 2, "remove takes the row out");
        helper.assertTrue(menu.entry(0).item().is(Items.DIRT) && menu.entry(0).blacklist(), "and the rest move up, switches and all");

        helper.succeed();
    }

    /** The list is a list: entries go on the end, come off by index, and there are at most 270. */
    @GameTest(template = EMPTY)
    public static void theListAddsAtTheEndRemovesByIndexAndStopsWhenFull(GameTestHelper helper) {
        FilterContents list = FilterContents.EMPTY
                .add(FilterContents.Entry.ofItem(new ItemStack(Items.COBBLESTONE)))
                .add(FilterContents.Entry.ofItem(new ItemStack(Items.DIRT)))
                .add(FilterContents.Entry.ofItem(new ItemStack(Items.SAND)));
        helper.assertValueEqual(list.size(), 3, "three added");
        helper.assertTrue(list.entry(1).item().is(Items.DIRT), "in the order they went in");

        FilterContents shorter = list.remove(0);
        helper.assertValueEqual(shorter.size(), 2, "one removed");
        helper.assertTrue(shorter.entry(0).item().is(Items.DIRT), "and the rest moved up");
        helper.assertTrue(list.set(1, FilterContents.Entry.EMPTY).entry(1).item().is(Items.SAND), "setting an entry to nothing removes it");
        helper.assertTrue(list.set(99, FilterContents.Entry.ofItem(new ItemStack(Items.GRAVEL))).entry(3).item().is(Items.GRAVEL),
                "setting past the end adds");
        helper.assertTrue(list.entry(99).isEmpty() && list.remove(99).equals(list), "past the end is nothing, and removing it changes nothing");

        FilterContents full = FilterContents.EMPTY;
        for (int index = 0; index < FilterContents.MAX_ENTRIES + 10; index++) {
            full = full.add(FilterContents.Entry.ofItem(new ItemStack(Items.STONE)));
        }
        helper.assertValueEqual(full.size(), FilterContents.MAX_ENTRIES, "the list stops at its cap");

        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void craftingCopiesAFilterOntoABlankAndClearsOneAlone(GameTestHelper helper) {
        ItemStack set = ModItems.FILTER.toStack();
        FilterItem.setContents(set, FilterContents.EMPTY.add(FilterContents.Entry.ofItem(new ItemStack(Items.COBBLESTONE))));
        ItemStack blank = ModItems.FILTER.toStack();

        ItemStack copied = FilterCopyRecipe.result(CraftingInput.of(2, 1, List.of(set, blank)));
        helper.assertTrue(copied != null, "a set filter and a blank one is a recipe");
        helper.assertValueEqual(copied.getCount(), 2, "that gives two");
        helper.assertTrue(FilterItem.contents(copied).equals(FilterItem.contents(set)), "both set up like the first");

        ItemStack cleared = FilterCopyRecipe.result(CraftingInput.of(1, 1, List.of(set)));
        helper.assertTrue(cleared != null, "a set filter alone is a recipe too");
        helper.assertTrue(!FilterItem.isConfigured(cleared), "that hands back a blank one");

        helper.assertTrue(FilterCopyRecipe.result(CraftingInput.of(2, 1, List.of(blank, blank.copy()))) == null,
                "two blanks are not a recipe: there is nothing to copy");
        helper.assertTrue(FilterCopyRecipe.result(CraftingInput.of(1, 1, List.of(blank))) == null,
                "and a blank alone is not either: there is nothing to clear");

        helper.succeed();
    }

    /**
     * A filter saved as two grids (the first sixteen slots receiving, the rest sending, empties
     * kept, a tag or a mod as its own field, a blacklist mode per direction) reads as the list it
     * meant, the direction's mode becoming each entry's own; one saved with the modes per direction
     * over a list too; and one saved before the grids had a direction, a bare list, still reads.
     * Worlds have all three.
     */
    @GameTest(template = EMPTY)
    public static void aFilterSavedTheOldWaysStillLoads(GameTestHelper helper) {
        ListTag grids = new ListTag();
        for (int slot = 0; slot < 32; slot++) {
            grids.add(new CompoundTag());
        }
        grids.set(0, entryTag("minecraft:raw_iron", null));
        grids.set(16, entryTag("minecraft:cobblestone", "c:cobblestones"));
        CompoundTag old = new CompoundTag();
        old.put("entries", grids);
        old.putBoolean("send_blacklist", true);

        RegistryOps<Tag> ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        FilterContents loaded = FilterContents.CODEC.parse(ops, old).getOrThrow();
        helper.assertValueEqual(loaded.size(), 2, "the empties are gone");
        FilterContents.Entry iron = loaded.entry(0);
        helper.assertTrue(iron.item().is(Items.RAW_IRON) && iron.receive() && !iron.send() && !iron.blacklist(),
                "the top grid was the receiving list, a whitelist");
        FilterContents.Entry cobble = loaded.entry(1);
        helper.assertTrue(cobble.item().is(Items.COBBLESTONE) && !cobble.receive() && cobble.send() && cobble.blacklist(),
                "the bottom grid the sending one, which was a blacklist, so its entry is one");
        helper.assertTrue(cobble.kind() == FilterContents.Kind.TAG
                        && cobble.tag().equals(java.util.Optional.of(ResourceLocation.parse("c:cobblestones"))),
                "and a tag written the old way is still a tag entry");

        Tag saved = FilterContents.CODEC.encodeStart(ops, loaded).getOrThrow();
        helper.assertTrue(saved instanceof CompoundTag compound && compound.getInt("version") == 3, "and it saves in the new shape");
        helper.assertTrue(FilterContents.CODEC.parse(ops, saved).getOrThrow().equals(loaded), "which reads back the same");

        // Version 2: a list with the modes per direction. An entry on both directions with the
        // modes disagreeing is two entries now.
        ListTag list = new ListTag();
        CompoundTag both = entryTag("minecraft:dirt", null);
        list.add(both);
        CompoundTag two = new CompoundTag();
        two.put("entries", list);
        two.putBoolean("receive_blacklist", true);
        two.putInt("version", 2);
        FilterContents fromTwo = FilterContents.CODEC.parse(ops, two).getOrThrow();
        helper.assertValueEqual(fromTwo.size(), 2, "one entry on a blacklisted and a whitelisted direction is split in two");
        helper.assertTrue(fromTwo.entry(0).receive() && !fromTwo.entry(0).send() && fromTwo.entry(0).blacklist(),
                "the receiving half a blacklist entry");
        helper.assertTrue(!fromTwo.entry(1).receive() && fromTwo.entry(1).send() && !fromTwo.entry(1).blacklist(),
                "the sending half a whitelist one");

        ListTag bare = new ListTag();
        bare.add(entryTag("minecraft:raw_iron", null));
        FilterContents fromBare = FilterContents.CODEC.parse(ops, bare).getOrThrow();
        helper.assertTrue(fromBare.size() == 1 && fromBare.entry(0).item().is(Items.RAW_IRON) && fromBare.entry(0).receive()
                && !fromBare.entry(0).send() && !fromBare.entry(0).blacklist(), "a bare list reads as the receiving grid it was");

        helper.succeed();
    }

    /**
     * An entry of every kind there is, about every kind of thing, letting through and blocking: what a check of the
     * filter window walks, so that no page of it is left out.
     */
    static List<FilterContents.Entry> oneOfEveryKind() {
        FilterTerms named = FilterTerms.NONE.withName(NamePattern.of("raw *"));
        List<FilterContents.Entry> entries = new ArrayList<>();
        for (FilterContents.Entry entry : List.of(
                FilterContents.Entry.ofItem(new ItemStack(Items.IRON_INGOT)),
                FilterContents.Entry.ofItem(new ItemStack(Items.IRON_SWORD)),
                FilterContents.Entry.ofFluid(new FluidStack(Fluids.WATER, 1000)),
                FilterContents.Entry.ofChemical(ForeignInventories.GAS),
                FilterContents.Entry.ofTag(Tags.Items.INGOTS.location()).withTerms(named),
                FilterContents.Entry.ofTag(Tags.Fluids.WATER.location()),
                FilterContents.Entry.ofMod("minecraft").withTerms(named),
                FilterContents.Entry.ofName(NamePattern.of("raw *")))) {
            entries.add(entry);
            entries.add(entry.withBlacklist(true));
        }
        return entries;
    }

    private static CompoundTag entryTag(String id, String tag) {
        CompoundTag item = new CompoundTag();
        item.putString("id", id);
        item.putInt("count", 1);
        CompoundTag entry = new CompoundTag();
        entry.put("item", item);
        if (tag != null) {
            entry.putString("tag", tag);
        }
        return entry;
    }

    /**
     * A tag entry typed by name rather than picked off an item: pictured by the first item under
     * the tag when it has one, by nothing when it has none, and an entry either way, one that
     * stands for the tag, that a list keeps, and that comes back from a save as it went.
     */
    @GameTest(template = EMPTY)
    public static void aTagTypedByNameNeedsNoPicture(GameTestHelper helper) {
        FilterContents.Entry ingots = FilterContents.Entry.ofTag(ResourceLocation.parse("c:ingots"));
        helper.assertTrue(!ingots.isEmpty(), "a typed tag is an entry");
        helper.assertTrue(!ingots.item().isEmpty(), "pictured by something under the tag");
        helper.assertTrue(ingots.matches(new ItemStack(Items.IRON_INGOT)), "and it stands for the tag");
        helper.assertTrue(!ingots.matches(new ItemStack(Items.COBBLESTONE)), "not for anything else");

        FilterContents.Entry nothing = FilterContents.Entry.ofTag(ResourceLocation.parse("actualgenerators:nothing_is_under_this"));
        helper.assertTrue(!nothing.isEmpty() && nothing.item().isEmpty(), "a tag with nothing under it is an entry with no picture");
        helper.assertTrue(!nothing.matches(new ItemStack(Items.IRON_INGOT)), "that matches nothing");
        FilterContents list = FilterContents.EMPTY.add(nothing);
        helper.assertValueEqual(list.size(), 1, "and a list keeps it");
        helper.assertTrue(!list.allowsItem(new ItemStack(Items.IRON_INGOT), PadAction.IN), "as a whitelist line nothing gets past");

        RegistryOps<Tag> ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        FilterContents back = FilterContents.CODEC.parse(ops, FilterContents.CODEC.encodeStart(ops, list).getOrThrow()).getOrThrow();
        helper.assertTrue(!back.entry(0).isEmpty() && back.entry(0).tag().equals(nothing.tag()), "and it comes back from a save as it went");
        helper.succeed();
    }

    /**
     * Crouch and use a filter on a chest or a machine: every item in it goes on the list as an
     * exact entry on both lists, after what was there, each once and none an exact entry already
     * lets through, until the filter is full. Through the gesture, the filter in the hand.
     *
     * <p>Seen red (2026-12-11) before the filter had a crouch-use (the list stayed as it was), and with
     * each of: no check for an entry already there, no stop at the cap, and the clicked face's
     * capability read instead of the whole block's (the furnace gave its input only).
     */
    @GameTest(template = PLATFORM)
    public static void aFilterUsedOnAChestOrAMachineTakesEveryItemInIt(GameTestHelper helper) {
        BlockPos chestPos = new BlockPos(1, 1, 1);
        helper.setBlock(chestPos, Blocks.BARREL);
        Container chest = (Container) helper.getBlockEntity(chestPos);
        chest.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        chest.setItem(5, new ItemStack(Items.COBBLESTONE, 3));
        chest.setItem(9, new ItemStack(Items.IRON_INGOT));
        chest.setItem(20, new ItemStack(Items.DIRT));
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        ItemStack filter = ModItems.FILTER.toStack();
        FilterItem.setContents(filter, FilterContents.EMPTY.add(FilterContents.Entry.ofItem(new ItemStack(Items.DIRT))));
        player.setItemInHand(InteractionHand.MAIN_HAND, filter);

        LogicPadTests.rightClick(helper, player, chestPos, true);
        FilterContents taken = FilterItem.contents(player.getMainHandItem());
        helper.assertValueEqual(taken.entries().stream().map(entry -> entry.item().getItem()).toList(),
                List.of(Items.DIRT, Items.COBBLESTONE, Items.IRON_INGOT),
                "every item in the chest is on the list once, after what was there");
        helper.assertTrue(taken.entries().stream().allMatch(entry -> entry.kind() == FilterContents.Kind.EXACT
                        && entry.receive() && entry.send() && !entry.blacklist()),
                "each an exact entry on both lists, letting it through");
        LogicPadTests.rightClick(helper, player, chestPos, true);
        helper.assertTrue(FilterItem.contents(player.getMainHandItem()).equals(taken), "used again, nothing new goes on");

        FilterContents nearlyFull = FilterContents.EMPTY;
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack other = new ItemStack(item);
            if (nearlyFull.size() == FilterContents.MAX_ENTRIES - 1) {
                break;
            }
            if (!other.isEmpty() && !other.is(Items.COBBLESTONE) && !other.is(Items.IRON_INGOT) && !other.is(Items.DIRT)) {
                nearlyFull = nearlyFull.add(FilterContents.Entry.ofItem(other));
            }
        }
        FilterItem.setContents(player.getMainHandItem(), nearlyFull);
        LogicPadTests.rightClick(helper, player, chestPos, true);
        helper.assertValueEqual(FilterItem.contents(player.getMainHandItem()).size(), FilterContents.MAX_ENTRIES,
                "a list one short of full takes one more and stops");

        BlockPos crusherPos = new BlockPos(3, 1, 1);
        helper.setBlock(crusherPos, ModBlocks.RESONANCE_CRUSHER.get());
        IItemHandler machine = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(crusherPos), null);
        helper.assertTrue(machine != null && ItemHandlerHelper.insertItem(machine, new ItemStack(Items.CALCITE, 5), false).isEmpty(),
                "the rig: calcite goes into the crusher");
        FilterItem.setContents(player.getMainHandItem(), FilterContents.EMPTY);
        LogicPadTests.rightClick(helper, player, crusherPos, true);
        helper.assertValueEqual(FilterItem.contents(player.getMainHandItem()).entries().stream()
                .map(entry -> entry.item().getItem()).toList(), List.of(Items.CALCITE), "a machine's items go on the same way");

        // A furnace shows its top face only the input slot; the filter reads the whole of it.
        BlockPos furnacePos = new BlockPos(1, 1, 3);
        helper.setBlock(furnacePos, Blocks.FURNACE);
        Container furnace = (Container) helper.getBlockEntity(furnacePos);
        furnace.setItem(0, new ItemStack(Items.RAW_IRON, 4));
        furnace.setItem(1, new ItemStack(Items.COAL, 2));
        FilterItem.setContents(player.getMainHandItem(), FilterContents.EMPTY);
        LogicPadTests.rightClick(helper, player, furnacePos, true);
        helper.assertValueEqual(FilterItem.contents(player.getMainHandItem()).entries().stream()
                .map(entry -> entry.item().getItem()).toList(), List.of(Items.RAW_IRON, Items.COAL),
                "every slot of the block, not only those of the face clicked");
        helper.succeed();
    }

    /**
     * A Filter is a sample too, with every sample it holds. One taken into the next out of a chest, over and over, went deeper than
     * the game reads a save, and what held it was gone with the next load.
     */
    @GameTest(template = PLATFORM)
    public static void aFilterTakesNoSampleTooDeepForASave(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 1, 1);
        helper.setBlock(at, Blocks.BARREL);
        Container chest = (Container) helper.getBlockEntity(at);
        chest.setItem(0, new ItemStack(Items.COBBLESTONE));
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        int deepest = 0;
        for (int round = 1; round <= 40; round++) {
            player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.FILTER.toStack());
            LogicPadTests.rightClick(helper, player, at, true);
            ItemStack filter = player.getMainHandItem();
            helper.assertValueEqual(FilterItem.contents(filter).size(), 1, "samples in the Filter of round " + round);
            helper.assertTrue(FilterItem.contents(filter).entries().getFirst().item().is(chest.getItem(0).getItem()), "round " + round + " took another item");
            deepest = Math.max(deepest, levels(ItemStack.CODEC.encodeStart(ops, filter).getOrThrow()));
            chest.setItem(0, filter.copy());
        }
        helper.assertTrue(deepest > FromClient.DEEPEST / 2, "the rig: Filters in Filters go only " + deepest + " levels deep");
        // The item's own levels come on top of its deepest sample's.
        helper.assertTrue(deepest <= FromClient.DEEPEST + 8, "a Filter that takes Filters in is " + deepest + " levels deep in a save");
        helper.succeed();
    }

    private static int levels(Tag tag) {
        int inside = 0;
        if (tag instanceof CompoundTag compound) {
            for (String key : compound.getAllKeys()) {
                inside = Math.max(inside, levels(compound.get(key)));
            }
        } else if (tag instanceof CollectionTag<?> list) {
            for (Tag each : list) {
                inside = Math.max(inside, levels(each));
            }
        }
        return inside + 1;
    }

    /**
     * Crouch and use a filter on a tank: every fluid in it goes on the list as an exact fluid
     * entry after what was there. On a pad, the pad's filter goes on the end of the held one,
     * never over it: the one under the view the pad's window last showed, else its first set one,
     * and only for a player who may use the pad. A stack of filters gives one
     * off and keeps the rest as they were.
     */
    @GameTest(template = PLATFORM)
    public static void aFilterUsedOnATankOrAPadTakesItsFluidsOrThePadsFilter(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper, "filter_on_a_pad");
        BlockPos cauldronPos = new BlockPos(3, 1, 3);
        helper.setBlock(cauldronPos, Blocks.LAVA_CAULDRON);
        helper.assertTrue(helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(cauldronPos), null) != null,
                "the rig: a cauldron is a tank");
        ItemStack filter = ModItems.FILTER.toStack();
        FilterItem.setContents(filter, FilterContents.EMPTY.add(FilterContents.Entry.ofItem(new ItemStack(Items.DIRT))));
        player.setItemInHand(InteractionHand.MAIN_HAND, filter);
        LogicPadTests.rightClick(helper, player, cauldronPos, true);
        FilterContents fromTank = FilterItem.contents(player.getMainHandItem());
        helper.assertTrue(fromTank.size() == 2 && fromTank.entry(1).isFluid() && fromTank.entry(1).fluid().is(Fluids.LAVA)
                        && fromTank.entry(1).kind() == FilterContents.Kind.EXACT,
                "a tank's fluid goes on after what was there, as an exact fluid entry");
        LogicPadTests.rightClick(helper, player, cauldronPos, true);
        helper.assertTrue(FilterItem.contents(player.getMainHandItem()).equals(fromTank), "used again, nothing new goes on");

        // The barrel at SOURCE wears a pad on its south side (LogicPadTests.barrel).
        LogicPadTests.barrel(helper, LogicPadTests.SOURCE);
        PadFace pad = LogicPadTests.face(helper, LogicPadTests.SOURCE_PAD);
        ItemStack itemFilter = ModItems.FILTER.toStack();
        FilterItem.setContents(itemFilter, FilterContents.EMPTY.add(FilterContents.Entry.ofItem(new ItemStack(Items.COBBLESTONE)))
                .add(FilterContents.Entry.ofItem(new ItemStack(Items.IRON_INGOT))));
        pad.filterHandler().setStackInSlot(PadFace.filterSlot(0, TransferKind.ITEM), itemFilter);
        ItemStack fluidFilter = ModItems.FILTER.toStack();
        FilterItem.setContents(fluidFilter, FilterContents.EMPTY.add(FilterContents.Entry.ofFluid(new FluidStack(Fluids.WATER, 1000))));
        pad.filterHandler().setStackInSlot(PadFace.filterSlot(2, TransferKind.FLUID), fluidFilter);

        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.FILTER.toStack());
        LogicPadTests.rightClick(helper, player, LogicPadTests.SOURCE_PAD, true);
        helper.assertTrue(FilterItem.contents(player.getMainHandItem()).equals(FilterItem.contents(itemFilter)),
                "a blank one used on a pad becomes a copy of its first filter");
        pad.rememberView(2, TransferKind.FLUID);
        FilterItem.setContents(player.getMainHandItem(), FilterContents.EMPTY.add(FilterContents.Entry.ofItem(new ItemStack(Items.DIRT))));
        LogicPadTests.rightClick(helper, player, LogicPadTests.SOURCE_PAD, true);
        FilterContents appended = FilterItem.contents(player.getMainHandItem());
        helper.assertTrue(appended.size() == 2 && appended.entry(0).item().is(Items.DIRT) && appended.entry(1).fluid().is(Fluids.WATER),
                "a set one keeps its list and takes the filter under the view the pad's window last showed on the end");

        ServerPlayer owner = LogicPadTests.testPlayer(helper, "filter_pad_owner");
        UUID theirs = LogicPadTests.manager(helper).create("Filter pad owner's", helper.getLevel().dimension(), owner);
        LogicPadTests.manager(helper).join(pad, theirs);
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.FILTER.toStack());
        LogicPadTests.rightClick(helper, player, LogicPadTests.SOURCE_PAD, true);
        helper.assertTrue(!FilterItem.isConfigured(player.getMainHandItem()), "a pad on a network the player may not use gives nothing");

        ItemStack three = ModItems.FILTER.toStack();
        three.setCount(3);
        player.setItemInHand(InteractionHand.MAIN_HAND, three);
        LogicPadTests.rightClick(helper, player, cauldronPos, true);
        helper.assertTrue(player.getMainHandItem().getCount() == 2 && !FilterItem.isConfigured(player.getMainHandItem()),
                "a stack of blanks gives one off and stays blank");
        helper.assertTrue(player.getInventory().items.stream().anyMatch(stack -> stack.getCount() == 1
                        && FilterItem.contents(stack).entry(0).fluid().is(Fluids.LAVA)),
                "and the one given off carries the list, in the inventory");
        helper.succeed();
    }

    /**
     * A Filter used on a chest of loot nobody has opened yet makes the loot, as a look into it does: for the player who used it,
     * with the advancement they get for opening it, and in both halves of a large one, whichever is clicked.
     */
    @GameTest(template = PLATFORM)
    public static void aLootChestIsOpenedByWhoeverUsesAFilterOnIt(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 2, 2);
        BlockPos beside = at.east();
        BlockState half = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
        // Two advancements the game has for making loot, so that each half has one of its own.
        Map<ResourceKey<LootTable>, String> given = Map.of(BuiltInLootTables.BASTION_OTHER, "nether/loot_bastion loot_bastion_other",
                BuiltInLootTables.DESERT_PYRAMID_ARCHAEOLOGY, "adventure/salvage_sherd desert_pyramid");
        List<String> wrong = new ArrayList<>();
        for (String what : List.of("a barrel", "a chest", "the left half of a large chest", "the right half of a large chest")) {
            ServerPlayer player = LogicPadTests.testPlayer(helper);
            Map<BlockPos, ResourceKey<LootTable>> loot = new LinkedHashMap<>();
            loot.put(at, BuiltInLootTables.BASTION_OTHER);
            if (what.contains("half")) {
                loot.put(beside, BuiltInLootTables.DESERT_PYRAMID_ARCHAEOLOGY);
                helper.setBlock(at, half.setValue(ChestBlock.TYPE, ChestType.LEFT));
                helper.setBlock(beside, half.setValue(ChestBlock.TYPE, ChestType.RIGHT));
            } else {
                helper.setBlock(at, what.equals("a barrel") ? Blocks.BARREL.defaultBlockState() : half);
            }
            loot.forEach((pos, table) -> {
                ((RandomizableContainer) helper.getBlockEntity(pos)).setLootTable(table, 1L);
                forget(player, given.get(table));
            });
            player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.FILTER.toStack());
            LogicPadTests.rightClick(helper, player, what.contains("right") ? beside : at, true);
            helper.assertTrue(FilterItem.contents(player.getMainHandItem()).size() > 0, "the rig: the loot of " + what + " is on the Filter");
            loot.forEach((pos, table) -> {
                if (((RandomizableContainer) helper.getBlockEntity(pos)).getLootTable() != null) {
                    wrong.add("the loot of " + table.location() + " is not made by a Filter on " + what);
                } else if (!has(player, given.get(table))) {
                    wrong.add("no advancement for the loot of " + table.location() + " made by a Filter on " + what);
                }
                forget(player, given.get(table));
                ((Container) helper.getBlockEntity(pos)).clearContent();
                helper.setBlock(pos, Blocks.AIR);
            });
        }
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    /** An advancement and the part of it that is asked for: "nether/loot_bastion loot_bastion_other". */
    private static boolean has(ServerPlayer player, String part) {
        CriterionProgress progress = player.getAdvancements().getOrStartProgress(advancement(player, part)).getCriterion(part.split(" ")[1]);
        return progress != null && progress.isDone();
    }

    /** Test players share their advancements. */
    private static void forget(ServerPlayer player, String part) {
        player.getAdvancements().revoke(advancement(player, part), part.split(" ")[1]);
    }

    private static AdvancementHolder advancement(ServerPlayer player, String part) {
        AdvancementHolder advancement = player.server.getAdvancements().get(ResourceLocation.withDefaultNamespace(part.split(" ")[0]));
        if (advancement == null) {
            throw new GameTestAssertException("the rig: the game has no advancement " + part);
        }
        return advancement;
    }

    /** A cleared filter loses its component entirely, so cleared and fresh ones share a stack. */
    @GameTest(template = EMPTY)
    public static void blankFiltersStackBecauseABlankCarriesNoComponent(GameTestHelper helper) {
        ItemStack filter = ModItems.FILTER.toStack();
        FilterItem.setContents(filter, FilterContents.EMPTY.add(FilterContents.Entry.ofItem(new ItemStack(Items.DIRT))));
        helper.assertTrue(filter.has(ModDataComponents.FILTER.get()), "a set filter carries its list");

        FilterItem.setContents(filter, FilterContents.EMPTY);
        helper.assertTrue(!filter.has(ModDataComponents.FILTER.get()), "a blank one carries nothing");
        helper.assertTrue(ItemStack.isSameItemSameComponents(filter, ModItems.FILTER.toStack()),
                "so it stacks with one straight out of the crafting table");

        helper.succeed();
    }
}
