package dev.symo.actualgenerators.gametest;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.logistics.FilterContents;
import dev.symo.actualgenerators.logistics.FilterContents.Entry;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.machine.OversizedStacks;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.network.FromClient;
import dev.symo.actualgenerators.registry.ModItems;
import io.netty.buffer.Unpooled;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.barrel;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.pad;
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;

/**
 * A Filter that names something the game does not know any more, because the mod it came from is out of the pack. The entry stays,
 * lets nothing through and is itself again when the mod is back; the rest of the list goes on. A list that lost an Allow
 * entry, or all of its entries, is an open Filter: a chest of diamonds went into the bin it was kept from.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class LostFilterTests {
    private static final String PLATFORM = "platform";
    private static final ResourceLocation GAS = ForeignInventories.GAS;

    private LostFilterTests() {
    }

    /**
     * One entry and what a mod's leaving does to it: {@code from} stands for the thing in the saved text and {@code to} for the one
     * that is gone.
     *
     * @param passes whether the entry still lets its thing through
     * @param comesBack whether the entry is the old one again once the mod is
     */
    private record Case(String what, TransferKind cargo, Entry entry, String from, String to, boolean passes, boolean comesBack) {
    }

    private static List<Case> cases() {
        ItemStack named = new ItemStack(Items.IRON_SWORD);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("one of a kind"));
        return List.of(
                new Case("an item", TransferKind.ITEM, Entry.ofItem(new ItemStack(Items.GOLD_INGOT)), "minecraft:gold_ingot", "ag_gone:thing", false, true),
                new Case("an item somebody blocks", TransferKind.ITEM, Entry.ofItem(new ItemStack(Items.GOLD_INGOT)).withBlacklist(true),
                        "minecraft:gold_ingot", "ag_gone:thing", true, true),
                new Case("an item's data that counts", TransferKind.ITEM, Entry.ofItem(named).withMatchComponents(true),
                        "minecraft:custom_name", "ag_gone:part", false, true),
                new Case("an item's data that does not count", TransferKind.ITEM, Entry.ofItem(named), "minecraft:custom_name", "ag_gone:part", true, false),
                new Case("the picture of a tag", TransferKind.ITEM, Entry.ofItem(new ItemStack(Items.GOLD_INGOT))
                        .withTag(ResourceLocation.fromNamespaceAndPath("c", "ingots")), "minecraft:gold_ingot", "ag_gone:thing", true, true),
                new Case("the picture of damaged items", TransferKind.ITEM, Entry.ofItem(new ItemStack(Items.GOLD_INGOT))
                        .withKind(FilterContents.Kind.DAMAGED, null), "minecraft:gold_ingot", "ag_gone:thing", false, true),
                new Case("a fluid", TransferKind.FLUID, Entry.ofFluid(new FluidStack(Fluids.LAVA, 1)), "minecraft:lava", "ag_gone:thing", false, true),
                new Case("a chemical", TransferKind.CHEMICAL, Entry.ofChemical(GAS), GAS.toString(), "ag_gone:gas", false, true));
    }

    /** Every way a Filter's list is read, and what is read of a list whose first entry is gone. */
    private static Map<String, FilterContents> read(GameTestHelper helper, ServerPlayer player, Case each, FilterContents whole) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        int slot = PadFace.filterSlot(ITEMS, each.cargo);
        ItemStack filter = new ItemStack(ModItems.FILTER.get());
        FilterItem.setContents(filter, whole);

        PadFace from = face(helper, SOURCE_PAD);
        PadFace onto = face(helper, NEAR_PAD);
        from.filterHandler().setStackInSlot(slot, filter.copy());
        PadSnapshot settings = new PadSnapshot(gone(each, PadSnapshot.of(from).tag()));

        Map<String, FilterContents> read = new LinkedHashMap<>();
        ItemStack loaded = OversizedStacks.read(gone(each, OversizedStacks.write(filter, registries)), registries);
        read.put("the Filter itself", FilterItem.contents(loaded));
        RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        ItemStack.STREAM_CODEC.encode(wire, loaded);
        read.put("the Filter a client was sent", FilterItem.contents(ItemStack.STREAM_CODEC.decode(wire)));
        wire.release();
        read.put("a label", put(onto, slot, () -> settings.applyAsLabel(onto, player)));
        read.put("a Config Card", put(onto, slot, () -> settings.applyTo(onto, player, false)));
        read.put("an Import", put(onto, slot, () -> settings.asSentByAClient(registries).applyTo(onto, player, false)));
        return read;
    }

    private static FilterContents put(PadFace onto, int slot, Runnable settings) {
        onto.filterHandler().setStackInSlot(slot, new ItemStack(ModItems.FILTER.get()));
        settings.run();
        return FilterItem.contents(onto.filterHandler().getStackInSlot(slot));
    }

    private static CompoundTag gone(Case each, CompoundTag saved) {
        return renamed(saved, each.from, each.to);
    }

    private static CompoundTag renamed(CompoundTag saved, String from, String to) {
        String text = saved.toString();
        if (!text.contains('"' + from + '"')) {
            throw new GameTestAssertException("the rig: no " + from + " in " + text);
        }
        try {
            return FromClient.read(text.replace('"' + from + '"', '"' + to + '"'));
        } catch (CommandSyntaxException e) {
            throw new GameTestAssertException("the rig: " + e.getMessage());
        }
    }

    private static boolean passes(FilterContents contents, TransferKind cargo, boolean itsOwn) {
        return switch (cargo) {
            case ITEM -> contents.allowsItem(own(itsOwn), PadAction.OUT);
            case FLUID -> contents.allowsFluid(new FluidStack(itsOwn ? Fluids.LAVA : Fluids.WATER, 1), PadAction.OUT);
            default -> contents.allowsChemical(itsOwn ? GAS : ForeignInventories.ACID, PadAction.OUT);
        };
    }

    private static ItemStack own(boolean itsOwn) {
        return new ItemStack(itsOwn ? Items.GOLD_INGOT : Items.DIRT);
    }

    @GameTest(template = PLATFORM)
    public static void anEntryOfAModThatIsGoneStaysAndOpensNothing(GameTestHelper helper) {
        ServerPlayer player = testPlayer(helper);
        barrel(helper, SOURCE);
        barrel(helper, NEAR);
        pad(helper, SOURCE_PAD, net.minecraft.core.Direction.NORTH);
        pad(helper, NEAR_PAD, net.minecraft.core.Direction.NORTH);
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        List<String> wrong = new ArrayList<>();
        for (Case each : cases()) {
            for (boolean alone : List.of(true, false)) {
                FilterContents whole = new FilterContents(alone ? List.of(each.entry)
                        : List.of(each.entry, Entry.ofItem(new ItemStack(Items.DIAMOND))));
                read(helper, player, each, whole).forEach((way, contents) -> {
                    String where = each.what + (alone ? "" : " with another entry") + ", " + way + ": ";
                    if (contents.size() != whole.size()) {
                        wrong.add(where + contents.size() + " of " + whole.size() + " entries");
                        return;
                    }
                    boolean sword = each.from.equals("minecraft:custom_name");
                    boolean itsOwn = sword ? contents.allowsItem(new ItemStack(Items.IRON_SWORD), PadAction.OUT) : passes(contents, each.cargo, true);
                    boolean blocks = each.entry.blacklist();
                    if (itsOwn != (each.passes && (!blocks || alone))) {
                        wrong.add(where + (itsOwn ? "lets its thing through" : "stops its thing"));
                    }
                    if (passes(contents, each.cargo, false) != (blocks && alone)) {
                        wrong.add(where + "is open to anything");
                    }
                    if (!alone && !contents.allowsItem(new ItemStack(Items.DIAMOND), PadAction.OUT)) {
                        wrong.add(where + "the other entry stops its thing");
                    }
                    if (each.comesBack) {
                        CompoundTag saved = (CompoundTag) FilterContents.CODEC.encodeStart(ops, contents).getOrThrow();
                        if (!saved.toString().contains('"' + each.to + '"')) {
                            wrong.add(where + "it forgot what it was: " + saved);
                            return;
                        }
                        FilterContents back = FilterContents.CODEC.parse(ops, renamed(saved, each.to, each.from)).getOrThrow();
                        if (!back.equals(whole)) {
                            wrong.add(where + "with the mod back it is " + back.entries());
                        }
                    }
                });
            }
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + wrong.stream().limit(9).toList());
        helper.succeed();
    }
}
