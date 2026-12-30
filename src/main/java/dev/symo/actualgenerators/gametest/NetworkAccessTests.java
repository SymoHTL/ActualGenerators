package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Nobody gets at a block that is on a network they are not part of. Every click a player can make on a linked pad and
 * a linked Energy Injector, by somebody the network does not let in, and by its owner to see that the click does
 * something. Taking one down is breaking it, and that is a claim's to forbid: the network does not stop it.
 */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class NetworkAccessTests {
    private static final String PLATFORM = "platform";

    private NetworkAccessTests() {
    }

    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aStrangersClicksDoNothingToAPad(GameTestHelper helper) {
        LogicPadTests.barrel(helper, LogicPadTests.SOURCE);
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        ServerPlayer owner = LogicPadTests.testPlayer(helper, "access_owner");
        LogicPadTests.pad(helper, LogicPadTests.SOURCE_PAD, net.minecraft.core.Direction.NORTH);
        manager.join(LogicPadTests.face(helper, LogicPadTests.SOURCE_PAD), manager.create("Mine alone", helper.getLevel().dimension(), owner));
        // The Wrench takes a pad off, crouched or not, and a second pad goes on another face of the same spot.
        clicked(helper, owner, LogicPadTests.SOURCE_PAD, Set.of(ModItems.WRENCH.get()), Set.of(ModItems.WRENCH.get()), 6);
    }

    @GameTest(template = PLATFORM, timeoutTicks = 200)
    public static void aStrangersClicksDoNothingToAnInjector(GameTestHelper helper) {
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        ServerPlayer owner = LogicPadTests.testPlayer(helper, "access_owner");
        helper.setBlock(LogicPadTests.INJECTOR, ModBlocks.ENERGY_INJECTOR.get());
        manager.joinInjector(LogicPadTests.injector(helper), manager.create("Mine alone", helper.getLevel().dimension(), owner));
        clicked(helper, owner, LogicPadTests.INJECTOR, Set.of(), Set.of(ModItems.WRENCH.get()), 6);
    }

    /** Every item of ours and the game's that is no block, fluid or egg, and the bare hand; crouched and not. */
    private static void clicked(GameTestHelper helper, ServerPlayer owner, BlockPos at, Set<Item> takesDown, Set<Item> takesDownCrouched, int least) {
        ServerPlayer stranger = LogicPadTests.testPlayer(helper, "access_stranger");
        List<ItemStack> items = new ArrayList<>();
        items.add(ItemStack.EMPTY);
        for (Item item : BuiltInRegistries.ITEM) {
            String from = BuiltInRegistries.ITEM.getKey(item).getNamespace();
            boolean ours = from.equals(ActualGenerators.MODID);
            if (ours && item != ModItems.LOGIC_PAD.get()
                    || from.equals("minecraft") && !(item instanceof BlockItem || item instanceof BucketItem || item instanceof SpawnEggItem)) {
                items.add(new ItemStack(item));
            }
        }
        // What somebody it lets in copied here, and a tool that goes on where the stranger's own network is.
        ItemStack card = new ItemStack(ModItems.CONFIG_CARD.get());
        owner.setItemInHand(InteractionHand.MAIN_HAND, card);
        LogicPadTests.rightClick(helper, owner, at, true);
        helper.assertTrue(!card.isComponentsPatchEmpty(), "the rig: its owner copies it");
        items.add(card.copy());
        ItemStack tool = new ItemStack(ModItems.LINKING_TOOL.get());
        tool.set(ModDataComponents.LAST_NETWORK.get(), LogicPadTests.manager(helper).create("Another", helper.getLevel().dimension(), stranger));
        items.add(tool);
        List<String> wrong = new ArrayList<>();
        List<String> owners = new ArrayList<>();
        for (ItemStack item : items) {
            for (boolean crouched : new boolean[]{false, true}) {
                if ((crouched ? takesDownCrouched : takesDown).contains(item.getItem())) {
                    continue;
                }
                String what = BuiltInRegistries.ITEM.getKey(item.getItem()).getPath() + (item.isComponentsPatchEmpty() ? "" : " with something on it")
                        + (crouched ? ", crouched" : "");
                String done = click(helper, stranger, at, item, crouched);
                if (done != null) {
                    wrong.add(what + " " + done);
                }
                if (click(helper, owner, at, item, crouched) != null) {
                    owners.add(what);
                }
            }
        }
        helper.assertTrue(wrong.isEmpty(), "somebody the network does not let in, with " + String.join("; ", wrong.subList(0, Math.min(8, wrong.size()))));
        helper.assertTrue(owners.size() >= least, "the rig: the clicks that do something for its owner: " + owners);
        helper.succeed();
    }

    /** What a click did: null for nothing. Whatever it did to the block is undone. */
    private static String click(GameTestHelper helper, ServerPlayer player, BlockPos at, ItemStack item, boolean crouched) {
        BlockState stood = helper.getBlockState(at);
        CompoundTag before = saved(helper, at);
        player.setItemInHand(InteractionHand.MAIN_HAND, item.copy());
        LogicPadTests.rightClick(helper, player, at, crouched);
        boolean opened = player.containerMenu != player.inventoryMenu;
        player.closeContainer();
        // What one of ours read off the block; a Flint and Steel only wears, and a block of ours was laid beside it.
        ItemStack held = player.getMainHandItem();
        boolean read = held.is(item.getItem()) && !ItemStack.isSameItemSameComponents(held, item)
                && BuiltInRegistries.ITEM.getKey(held.getItem()).getNamespace().equals(ActualGenerators.MODID);
        boolean turned = helper.getBlockState(at) != stood;
        boolean changed = turned || !before.equals(saved(helper, at));
        if (changed) {
            helper.getLevel().setBlock(helper.absolutePos(at), stood, 2);
            helper.getBlockEntity(at).loadWithComponents(before, helper.getLevel().registryAccess());
        }
        helper.setBlock(at.above(), Blocks.AIR);
        return turned ? "turned it into " + helper.getBlockState(at) : changed ? "changed what it keeps" : opened ? "opened a window" : read ? "has it on the item now" : null;
    }

    private static CompoundTag saved(GameTestHelper helper, BlockPos at) {
        return helper.getBlockEntity(at).saveWithoutMetadata(helper.getLevel().registryAccess());
    }
}
