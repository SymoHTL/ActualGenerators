package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FluxCouplerItem;
import dev.symo.actualgenerators.item.WornCurios;
import dev.symo.actualgenerators.menu.FluxCouplerMenu;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;

/**
 * The Flux Coupler's slot in the real Curios. Registered by {@link CompatTests}, only among the pack's mods; what a worn coupler does is in
 * {@link CouplerUplinkTests}, which wears it in these slots there too.
 */
@PrefixGameTestTemplate(false)
public final class CuriosSlotTests {
    private CuriosSlotTests() {
    }

    /**
     * Every player has one slot for the coupler and no other item of any mod. Two things of Curios itself are left out of that: an item in
     * its tag {@code curios:curio} goes into every slot there is (29 among the pack's mods), and its {@code curio} slots, which a pack may
     * hand out, take whatever goes into any slot, the coupler too (two there).
     */
    @GameTest(template = "arena", templateNamespace = ActualGenerators.MODID)
    public static void onePlaceTakesTheCouplerAndNothingElse(GameTestHelper helper) {
        helper.assertTrue(WornCurios.isThere(), "the rig: Curios is not there");
        IItemHandler places = ForeignInventories.wears(LogicPadTests.testPlayer(helper));
        TagKey<Item> everywhere = ItemTags.create(ResourceLocation.fromNamespaceAndPath(WornCurios.MOD, "curio"));
        List<String> take = new ArrayList<>();
        int own = 0;
        for (int place = 0; place < places.getSlots(); place++) {
            if (!places.isItemValid(place, ModItems.FLUX_COUPLER.toStack())) {
                continue;
            }
            int at = place;
            List<Item> others = BuiltInRegistries.ITEM.stream()
                    .filter(item -> item != ModItems.FLUX_COUPLER.get() && !new ItemStack(item).is(everywhere) && places.isItemValid(at, new ItemStack(item)))
                    .toList();
            own += others.isEmpty() ? 1 : 0;
            take.add("place " + place + " takes " + others.size() + " others: " + others.stream().limit(4).toList());
        }
        helper.assertValueEqual(own, 1, "places of " + places.getSlots() + " for the Flux Coupler alone; " + take);
        helper.succeed();
    }

    /** A player's right click on it in that mod's own window opens ours, and the inventory behind both goes on telling its client. */
    @GameTest(template = "arena", templateNamespace = ActualGenerators.MODID, timeoutTicks = 60)
    public static void aRightClickInCuriosOwnWindowOpensTheCouplers(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        int place = CouplerUplinkTests.wear(player, ModItems.FLUX_COUPLER.toStack());
        ItemStack worn = WornCurios.at(player, place);
        MenuType<?> type = BuiltInRegistries.MENU.get(ResourceLocation.fromNamespaceAndPath(WornCurios.MOD, "curios_container"));
        helper.assertTrue(type != null, "the rig: Curios has no window of its own");
        AbstractContainerMenu window = type.create(7, player.getInventory());
        player.containerMenu = window;
        int at = window.slots.stream().filter(slot -> slot.getItem() == worn).mapToInt((Slot slot) -> slot.index).findFirst().orElse(-1);
        helper.assertTrue(at >= 0, "the worn coupler is in none of the " + window.slots.size() + " slots of Curios' window");
        window.clicked(at, 1, ClickType.PICKUP, player);
        helper.assertTrue(window.getCarried().isEmpty() && WornCurios.at(player, place) == worn, "the click took the coupler off");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(player.containerMenu instanceof FluxCouplerMenu, "the click opened no window of the coupler"))
                .thenExecute(() -> helper.assertTrue(((FluxCouplerMenu) player.containerMenu).coupler() == worn && FluxCouplerItem.isActive(worn),
                        "the window is not the worn coupler's"))
                .thenSucceed();
    }
}
