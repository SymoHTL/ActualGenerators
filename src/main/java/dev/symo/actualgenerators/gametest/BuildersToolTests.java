package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.logistics.EnergyInjectorBlockEntity;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.machine.TransferKind;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import java.lang.reflect.Field;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import static dev.symo.actualgenerators.gametest.CompatTests.item;
import static dev.symo.actualgenerators.gametest.LogicPadTests.ITEMS;
import static dev.symo.actualgenerators.gametest.LogicPadTests.LOT;
import static dev.symo.actualgenerators.gametest.LogicPadTests.count;
import static dev.symo.actualgenerators.gametest.LogicPadTests.face;
import static dev.symo.actualgenerators.gametest.LogicPadTests.manager;
import static dev.symo.actualgenerators.gametest.LogicPadTests.placePad;
import static dev.symo.actualgenerators.gametest.LogicPadTests.rightClick;
import static dev.symo.actualgenerators.gametest.LogicPadTests.testPlayer;
import static dev.symo.actualgenerators.gametest.LogicPadTests.withAConnection;
import static dev.symo.actualgenerators.gametest.PadPlacementTests.clearTheFloor;
import static dev.symo.actualgenerators.gametest.PadPlacementTests.padState;
import static dev.symo.actualgenerators.gametest.PadPlacementTests.padsOnTheFloor;
import static dev.symo.actualgenerators.gametest.PadPlacementTests.pick;
import static dev.symo.actualgenerators.gametest.PadPlacementTests.picker;
import static dev.symo.actualgenerators.gametest.PadPlacementTests.shown;
import static dev.symo.actualgenerators.gametest.PadPlacementTests.summary;

/**
 * The pack's two builder's tools laying pads along a wall of machines: the stick of Construction
 * Sticks and the building gadget of Building Gadgets 2, each driven through the server half of
 * the gesture a player makes ({@code gameMode.useItemOn} for the stick, {@code gameMode.useItem}
 * with the player's eyes on the block for the gadget, which finds its block by a ray from them).
 * The ways a pad can arrive, with neither mod in the room, are {@code PadPlacementTests}; this
 * is the two mods themselves. Only with {@code -Pcompat}, registered by {@link CompatTests}.
 *
 * <p>The tools are named by registry id and nothing here compiles against them. The gadget's
 * mode and range are set as data components by id: a client sets them in the gadget's own
 * screen, and the server has no gesture for it.
 *
 * <p>Two things a test player lacks and each tool asks for. The stick lays nothing farther
 * than its {@code MaxRange} from where the player STANDS, so the player stands by the rig
 * ({@link #standBy}). The gadget only queues its build on the use and looks its player up in
 * the server's player list on every tick after; one it does not find ends the build with
 * nothing laid, so the player is put where that lookup finds it ({@link #knownToTheServer}).
 */
@PrefixGameTestTemplate(false)
public final class BuildersToolTests {
    private static final String PLATFORM = "platform";
    /** A row of machines one above the floor, so the pads in front of it go into air. */
    private static final List<BlockPos> ROW = List.of(new BlockPos(1, 2, 1), new BlockPos(2, 2, 1), new BlockPos(3, 2, 1));
    private static final BlockPos INJECTOR = new BlockPos(2, 2, 4);
    private static final String STICK = "constructionstick:iron_stick";
    private static final String GADGET = "buildinggadgets2:gadget_building";

    private BuildersToolTests() {
    }

    /**
     * Pads in the off hand, the stick used on the front of one barrel of a row: a pad on every
     * barrel of the row, each one the player's, each paid for out of the off hand.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 100)
    public static void aConstructionStickLaysAPadOnEveryMachineOfARow(GameTestHelper helper) {
        ROW.forEach(barrel -> helper.setBlock(barrel, Blocks.BARREL));
        ServerPlayer player = withAConnection(helper, testPlayer(helper, "row_by_stick"));
        standBy(helper, player);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item(STICK)));
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.LOGIC_PAD.get(), 8));
        clearTheFloor(helper);

        useOn(helper, player, ROW.get(1), Direction.SOUTH);

        List<String> wrong = new ArrayList<>();
        for (BlockPos barrel : ROW) {
            PadFace pad = thePadAt(helper, barrel.south(), "the stick", wrong);
            if (pad != null && !player.getUUID().equals(pad.placer())) {
                wrong.add("the pad the stick laid at " + barrel.south() + " has the placer " + pad.placer() + ", not the player");
            }
        }
        int left = player.getInventory().countItem(ModItems.LOGIC_PAD.get());
        if (left != 8 - ROW.size()) {
            wrong.add("the player has " + left + " pads left of 8 after " + ROW.size() + " were laid");
        }
        if (padsOnTheFloor(helper) != 0) {
            wrong.add(padsOnTheFloor(helper) + " pads lie on the floor");
        }
        helper.assertTrue(wrong.isEmpty(), summary(wrong));
        helper.succeed();
    }

    /**
     * A row of pads on barrels, another machine above each barrel, a Config Card holding one
     * pad's settings in the off hand: the stick used on the top EDGE of one pad lays a pad on
     * every machine of the course above, out of the inventory, each on the card's network.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 100)
    public static void aConstructionStickOnAPadsEdgeLaysTheNextCourseSetUpByTheCard(GameTestHelper helper) {
        ROW.forEach(barrel -> {
            helper.setBlock(barrel, Blocks.BARREL);
            helper.setBlock(barrel.above(), Blocks.DROPPER);
        });
        ServerPlayer player = withAConnection(helper, testPlayer(helper, "course_by_stick"));
        standBy(helper, player);
        ROW.forEach(barrel -> placePad(helper, player, barrel, Direction.SOUTH));
        BlockPos middle = ROW.get(1).south();
        PadFace first = face(helper, middle);
        LinkNetworkManager manager = manager(helper);
        UUID network = manager.create("Course by stick", helper.getLevel().dimension(), player);
        manager.join(first, network);
        first.setLabel("course");
        ItemStack card = ModItems.CONFIG_CARD.toStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, card);
        rightClick(helper, player, middle, true);
        helper.assertTrue(card.has(ModDataComponents.PAD_CONFIG.get()), "the rig: the card holds the middle pad");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item(STICK)));
        player.setItemInHand(InteractionHand.OFF_HAND, card);
        player.getInventory().add(new ItemStack(ModItems.LOGIC_PAD.get(), 8));
        clearTheFloor(helper);

        useOn(helper, player, middle, Direction.UP);

        List<String> wrong = new ArrayList<>();
        for (BlockPos barrel : ROW) {
            BlockPos spot = barrel.above().south();
            PadFace pad = thePadAt(helper, spot, "the stick", wrong);
            if (pad == null) {
                continue;
            }
            if (!player.getUUID().equals(pad.placer())) {
                wrong.add("the pad the stick laid at " + spot + " has the placer " + pad.placer() + ", not the player");
            }
            if (!network.equals(pad.networkId()) || !"course".equals(pad.label())) {
                wrong.add("the pad the stick laid at " + spot + " is on the network " + pad.networkId() + " with the label '"
                        + pad.label() + "', not on the card's");
            }
        }
        int left = player.getInventory().countItem(ModItems.LOGIC_PAD.get());
        if (left != 8 - ROW.size()) {
            wrong.add("the player has " + left + " pads left of 8 after " + ROW.size() + " were laid");
        }
        if (padsOnTheFloor(helper) != 0) {
            wrong.add(padsOnTheFloor(helper) + " pads lie on the floor");
        }
        helper.assertTrue(wrong.isEmpty(), summary(wrong));
        helper.succeed();
    }

    /**
     * A wall of six barrels with one pad on it by hand. The gadget, crouch-used with the eyes
     * on that pad, takes its state; used in its surface mode with the eyes on a bare barrel it
     * lays that state in front of the other five. Each is a pad, paid for with one pad out of
     * the inventory, nobody's until it is linked, the linking player's after, and it carries.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, timeoutTicks = 900)
    public static void aBuildingGadgetLaysThePadItCopiedOnEveryMachineOfAWall(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<BlockPos> wall = new ArrayList<>();
        for (BlockPos barrel : ROW) {
            wall.add(barrel);
            wall.add(barrel.above());
        }
        wall.forEach(barrel -> helper.setBlock(barrel, Blocks.BARREL));
        BlockPos byHand = ROW.get(1);
        BlockPos sender = byHand.south();
        BlockPos receiver = ROW.get(0).south();
        BlockPos linkedFirst = ROW.get(2).south();
        List<BlockPos> bare = wall.stream().filter(barrel -> !barrel.equals(byHand)).toList();
        ServerPlayer player = withAConnection(helper, testPlayer(helper, "wall_by_gadget"));
        knownToTheServer(helper, player);
        placePad(helper, player, byHand, Direction.SOUTH);
        ItemStack pads = player.getMainHandItem().copy();
        helper.assertValueEqual(pads.getCount(), 7, "the rig: the pads left of 8 after one by hand");

        ItemStack gadget = new ItemStack(item(GADGET));
        IEnergyStorage battery = gadget.getCapability(Capabilities.EnergyStorage.ITEM);
        if (battery == null) {
            throw new GameTestAssertException("the rig: the gadget offers no energy store");
        }
        battery.receiveEnergy(battery.getMaxEnergyStored(), false);
        int charged = battery.getEnergyStored();
        helper.assertTrue(charged > 0, "the rig: the gadget took no charge");
        gadget.set(BuildersToolTests.<String>component("buildinggadgets2:gadget_mode"), "buildinggadgets2:surface");
        gadget.set(BuildersToolTests.<Integer>component("buildinggadgets2:gadget_range"), 5);
        player.setItemInHand(InteractionHand.MAIN_HAND, gadget);
        player.getInventory().add(pads);
        clearTheFloor(helper);

        look(helper, player, sender);
        player.setShiftKeyDown(true);
        player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
        BlockState picked = player.getMainHandItem().get(BuildersToolTests.<BlockState>component("buildinggadgets2:gadget_blockstate"));
        helper.assertValueEqual(picked, padState(Direction.NORTH), "the rig: the state the gadget took off the pad it was crouch-used on");

        look(helper, player, ROW.get(0));
        player.setShiftKeyDown(false);
        player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);

        UUID[] network = new UUID[1];
        helper.startSequence()
                .thenWaitUntil(() -> bare.forEach(barrel -> helper.assertBlockPresent(ModBlocks.LOGIC_PAD.get(), barrel.south())))
                .thenExecute(() -> {
                    List<String> wrong = new ArrayList<>();
                    for (BlockPos barrel : bare) {
                        PadFace pad = thePadAt(helper, barrel.south(), "the gadget", wrong);
                        if (pad != null && pad.placer() != null) {
                            wrong.add("the pad the gadget laid at " + barrel.south() + " has the placer " + pad.placer()
                                    + ": the gadget tells no block who placed it");
                        }
                    }
                    int left = player.getInventory().countItem(ModItems.LOGIC_PAD.get());
                    if (left != 7 - bare.size()) {
                        wrong.add("the player has " + left + " pads left of 7 after the gadget laid " + bare.size());
                    }
                    if (padsOnTheFloor(helper) != 0) {
                        wrong.add(padsOnTheFloor(helper) + " pads lie on the floor");
                    }
                    IEnergyStorage now = player.getMainHandItem().getCapability(Capabilities.EnergyStorage.ITEM);
                    if (now == null || now.getEnergyStored() >= charged) {
                        wrong.add("the gadget holds " + (now == null ? "no store" : now.getEnergyStored() + " FE") + " of " + charged
                                + " after the build: it was not the survival path that ran");
                    }
                    helper.assertTrue(wrong.isEmpty(), summary(wrong));

                    // The first player to link a pad nobody placed owns it; then the wall carries.
                    player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.LINKING_TOOL.toStack());
                    rightClick(helper, player, linkedFirst, false);
                    picker(player).create(player, "Wall by gadget");
                    network[0] = face(helper, linkedFirst).networkId();
                    helper.assertTrue(network[0] != null, "the picker put a pad the gadget laid on a new network");
                    helper.assertTrue(player.getUUID().equals(face(helper, linkedFirst).placer()),
                            "a pad the gadget laid has the placer " + face(helper, linkedFirst).placer()
                                    + " after the player linked it, not the player");
                    rightClick(helper, player, receiver, false);
                    pick(player, "Wall by gadget");
                    rightClick(helper, player, sender, false);
                    pick(player, "Wall by gadget");
                    helper.assertValueEqual(face(helper, receiver).networkId(), network[0], "the network of a second pad the gadget laid");
                    helper.assertValueEqual(face(helper, sender).networkId(), network[0], "the network of the pad laid by hand");

                    LinkNetworkManager manager = manager(helper);
                    helper.setBlock(INJECTOR, ModBlocks.ENERGY_INJECTOR.get());
                    if (!(level.getBlockEntity(helper.absolutePos(INJECTOR)) instanceof EnergyInjectorBlockEntity injector)) {
                        throw new GameTestAssertException("the rig: no injector at " + INJECTOR);
                    }
                    injector.energyStorage().setEnergy(injector.energyStorage().capacity());
                    manager.joinInjector(injector, network[0]);
                    manager.setChannelKind(network[0], ITEMS, TransferKind.ITEM, true);
                    if (!(level.getBlockEntity(helper.absolutePos(byHand)) instanceof Container stock)) {
                        throw new GameTestAssertException("the rig: no barrel at " + byHand);
                    }
                    stock.setItem(0, new ItemStack(Items.COBBLESTONE, LOT));
                    face(helper, receiver).link(ITEMS, TransferKind.ITEM).setRole(true, false);
                    face(helper, sender).link(ITEMS, TransferKind.ITEM).setRole(false, true);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(count(helper, ROW.get(0), Items.COBBLESTONE), LOT,
                        "the cobblestone that reached the barrel behind a pad the gadget laid"))
                .thenSucceed();
    }

    // ------------------------------------------------------------------ helpers

    /** A crouched use of the main hand's item on that face of the block, as a player aims a stick at a container. */
    private static void useOn(GameTestHelper helper, ServerPlayer player, BlockPos block, Direction face) {
        BlockPos at = helper.absolutePos(block);
        player.setShiftKeyDown(true);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(at.getCenter().relative(face, 0.5), face, at, false));
    }

    /**
     * Stands the player on the floor two blocks south of the row, clear of every spot a pad
     * goes: the stick measures its range from the player's feet and lays nothing where an
     * entity stands.
     */
    private static void standBy(GameTestHelper helper, ServerPlayer player) {
        Vec3 at = helper.absoluteVec(new Vec3(2.5, 2.0, 3.5));
        player.moveTo(at.x, at.y, at.z, 180.0F, 0.0F);
    }

    /**
     * Puts the player where {@code PlayerList.getPlayer(uuid)} finds it, and takes it out again
     * when the test ends, passed or failed. No join is run: that greets every mod in the room
     * through a connection that is not there, and makes the player creative, who pays nothing.
     */
    @SuppressWarnings("unchecked")
    private static void knownToTheServer(GameTestHelper helper, ServerPlayer player) {
        Map<UUID, ServerPlayer> known;
        try {
            Field field = PlayerList.class.getDeclaredField("playersByUUID");
            field.setAccessible(true);
            known = (Map<UUID, ServerPlayer>) field.get(helper.getLevel().getServer().getPlayerList());
        } catch (ReflectiveOperationException | RuntimeException e) {
            throw new GameTestAssertException("the rig: the server's players by id cannot be reached: " + e);
        }
        known.put(player.getUUID(), player);
        helper.testInfo.addListener(new GameTestListener() {
            @Override
            public void testStructureLoaded(GameTestInfo info) {
            }

            @Override
            public void testPassed(GameTestInfo info, GameTestRunner runner) {
                known.remove(player.getUUID());
            }

            @Override
            public void testFailed(GameTestInfo info, GameTestRunner runner) {
                known.remove(player.getUUID());
            }

            @Override
            public void testAddedForRerun(GameTestInfo old, GameTestInfo again, GameTestRunner runner) {
            }
        });
    }

    /**
     * Stands the player south of the rig, eyes level with the middle of the block and turned
     * north onto it. The gadget casts its ray with a partial tick of nought, which reads where
     * the player was and looked a tick ago, so both the now and the before are set.
     */
    private static void look(GameTestHelper helper, ServerPlayer player, BlockPos block) {
        BlockPos at = helper.absolutePos(block);
        BlockPos from = helper.absolutePos(new BlockPos(block.getX(), block.getY(), 4));
        player.moveTo(at.getX() + 0.5, at.getY() + 0.5 - player.getEyeHeight(), from.getZ() + 0.5, 180.0F, 0.0F);
        player.setYHeadRot(180.0F);
        player.yHeadRotO = 180.0F;
    }

    /**
     * The pad on the north face of the pad block at the spot, which shows that plate and no
     * other; null, with what is there instead written down, where a tool did not lay that.
     */
    private static @Nullable PadFace thePadAt(GameTestHelper helper, BlockPos spot, String tool, List<String> wrong) {
        BlockState state = helper.getBlockState(spot);
        if (!state.is(ModBlocks.LOGIC_PAD.get())) {
            wrong.add(tool + " laid no pad at " + spot + ": " + BuiltInRegistries.BLOCK.getKey(state.getBlock()) + " is there");
            return null;
        }
        if (!Objects.equals(shown(state), EnumSet.of(Direction.NORTH))) {
            wrong.add("the pad block " + tool + " laid at " + spot + " shows " + shown(state) + ", not its north plate alone");
        }
        PadFace pad = helper.getLevel().getBlockEntity(helper.absolutePos(spot)) instanceof LogicPadBlockEntity padBlock
                ? padBlock.face(Direction.NORTH)
                : null;
        if (pad == null) {
            wrong.add("the pad block " + tool + " laid at " + spot + " shows a plate and holds no pad for it");
        }
        return pad;
    }

    @SuppressWarnings("unchecked")
    private static <T> DataComponentType<T> component(String id) {
        return (DataComponentType<T>) BuiltInRegistries.DATA_COMPONENT_TYPE.getOptional(ResourceLocation.parse(id))
                .orElseThrow(() -> new GameTestAssertException("no data component " + id));
    }
}
