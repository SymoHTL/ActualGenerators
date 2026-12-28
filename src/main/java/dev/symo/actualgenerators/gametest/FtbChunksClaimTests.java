package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.generator.AnnihilationFurnaceBlockEntity;
import dev.symo.actualgenerators.item.ConfigCardItem;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.PadAction;
import dev.symo.actualgenerators.logistics.Sharing;
import dev.symo.actualgenerators.logistics.Teams;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.RedstoneMode;
import dev.symo.actualgenerators.machine.multiblock.HatchBlockEntity;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlock;
import dev.symo.actualgenerators.menu.MultiblockControllerMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.world.ArcPylonBlockEntity;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR;
import static dev.symo.actualgenerators.gametest.LogicPadTests.NEAR_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE;
import static dev.symo.actualgenerators.gametest.LogicPadTests.SOURCE_PAD;
import static dev.symo.actualgenerators.gametest.LogicPadTests.items;

/**
 * What a claim made with FTB Chunks, the claim mod of the FTB packs, does to everything of ours
 * that changes the world for a player. The other suites stand a listener in for a claim mod;
 * here the claim is a real one, made by a player who logged in and claimed the test's chunks,
 * and every gesture is a real player's (a plain {@link ServerPlayer}: FTB counts any subclass of
 * it as a fake player and asks other questions of those).
 *
 * <p>Each test is its own batch. A claim covers whole chunks, the tests of one batch stand a few
 * blocks apart, and a claim made by one would refuse the next test's player everything. Every
 * batch ends by taking every claim back, whether its test passed or not.
 *
 * <p>Registered by {@link CompatTests#register} with the compat switch, as that class is.
 */
@PrefixGameTestTemplate(false)
public final class FtbChunksClaimTests {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String PLATFORM = "platform";

    private static final String CHUNKS_API = "dev.ftb.mods.ftbchunks.api.FTBChunksAPI";
    private static final String CHUNKS = "dev.ftb.mods.ftbchunks.api.FTBChunksAPI$API";
    private static final String MANAGER = "dev.ftb.mods.ftbchunks.api.ClaimedChunkManager";
    private static final String CLAIMED = "dev.ftb.mods.ftbchunks.api.ClaimedChunk";
    private static final String RESULT = "dev.ftb.mods.ftbchunks.api.ClaimResult";
    private static final String PROPERTIES = "dev.ftb.mods.ftbchunks.api.FTBChunksProperties";
    private static final String TEAMS = "dev.ftb.mods.ftbteams.data.TeamManagerImpl";
    private static final String TEAM = "dev.ftb.mods.ftbteams.api.Team";
    private static final String PRIVACY = "dev.ftb.mods.ftbteams.api.property.PrivacyMode";
    private static final String PARTY = "dev.ftb.mods.ftbteams.data.PartyTeam";
    private static final String CONFIG = "dev.ftb.mods.ftbchunks.FTBChunksWorldConfig";
    private static final String CONFIG_VALUE = "dev.ftb.mods.ftblibrary.snbt.config.EnumValue";
    private static final String PVP_MODE = "dev.ftb.mods.ftbchunks.data.PvPMode";

    private static final String CARD = "ftbchunks_card";
    private static final String STRANGERS_PHOTOVORE = "ftbchunks_strangers_photovore";
    private static final String OWNERS_PHOTOVORE = "ftbchunks_owners_photovore";
    private static final String BUILD = "ftbchunks_build";
    private static final String KICKED = "ftbchunks_kicked";
    private static final String WRENCH = "ftbchunks_wrench";
    private static final String FLOOR = "ftbchunks_floor";
    private static final String PYLON = "ftbchunks_pylon";
    private static final String NETWORK = "ftbteams_network";

    private FtbChunksClaimTests() {
    }

    /**
     * A stranger's card, pasted into the owner's claim, sets up no pad there: neither the one the
     * payload names nor the one its flood reaches. The owner's card does both. A paste is a payload
     * the client sends ({@code ApplyPadConfigPayload}), never a click FTB could cancel, so the card
     * asks the claim for every pad itself; one that asked only the networks set up pads in any
     * claim within reach.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, batch = CARD, timeoutTicks = 100)
    public static void aStrangersCardSetsUpNoPadInTheOwnersClaim(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "ftb_owner");
        ServerPlayer stranger = player(helper, "ftb_stranger");
        LogicPadTests.barrel(helper, SOURCE);
        LogicPadTests.barrel(helper, NEAR);
        claimTheTest(helper, owner);
        try {
            items(helper, SOURCE_PAD).setRole(false, true);
            items(helper, SOURCE_PAD).setRedstoneMode(PadAction.OUT, RedstoneMode.ALWAYS);
            items(helper, SOURCE_PAD).setKeep(5);
            Vec3 beside = helper.absoluteVec(new Vec3(2.5, 2.0, 2.5));
            owner.setPos(beside);
            ItemStack card = ModItems.CONFIG_CARD.toStack();
            owner.setItemInHand(InteractionHand.MAIN_HAND, card);
            LogicPadTests.rightClick(helper, owner, SOURCE_PAD, true);
            helper.assertTrue(card.has(ModDataComponents.PAD_CONFIG.get()),
                    "the rig: the owner's card copied a pad in the owner's own claim");
            items(helper, SOURCE_PAD).setKeep(0);

            stranger.setPos(beside);
            stranger.setItemInHand(InteractionHand.MAIN_HAND, card.copy());
            ConfigCardItem.applyPad(stranger, helper.absolutePos(SOURCE_PAD), Direction.NORTH, true);
            helper.assertValueEqual(items(helper, SOURCE_PAD).keep(PadAction.IN), 0,
                    "the stranger's card set nothing on the pad it named in the owner's claim");
            helper.assertTrue(!items(helper, NEAR_PAD).extractEnabled() && items(helper, NEAR_PAD).keep(PadAction.IN) == 0,
                    "nor on the pad its flood reached there");

            ConfigCardItem.applyPad(owner, helper.absolutePos(SOURCE_PAD), Direction.NORTH, true);
            helper.assertValueEqual(items(helper, SOURCE_PAD).keep(PadAction.IN), 5, "the owner's own card sets up the pad it names");
            helper.assertTrue(items(helper, NEAR_PAD).extractEnabled() && items(helper, NEAR_PAD).keep(PadAction.IN) == 5,
                    "and the one its flood reaches");
        } finally {
            unclaimEverything(helper.getLevel().getServer());
        }
        helper.succeed();
    }

    /**
     * A stranger's Wrench neither turns nor takes down a machine in the owner's claim, not even
     * where the claim lets everyone use its blocks: turning one is an edit, as breaking it is. The
     * owner's Wrench does both. A hatch's toggle is a use, the switch in its window: a stranger
     * flips it with the Wrench where the claim lets everyone use its blocks and nowhere else.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, batch = WRENCH, timeoutTicks = 100)
    public static void aStrangersWrenchLeavesAMachineInTheOwnersClaimAlone(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "ftb_owner");
        ServerPlayer stranger = player(helper, "ftb_stranger");
        Vec3 beside = helper.absoluteVec(new Vec3(2.5, 2.0, 2.5));
        BlockState bank = ModBlocks.SURGE_BANK.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH);
        helper.setBlock(SOURCE, bank);
        helper.setBlock(NEAR, ModBlocks.ITEM_INPUT_HATCH.get());
        claimTheTest(helper, owner);
        try {
            for (ServerPlayer player : List.of(owner, stranger)) {
                player.setPos(beside);
                player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.WRENCH.toStack());
            }
            for (boolean open : new boolean[]{false, true}) {
                if (open) {
                    everyoneMayUseTheBlocksOf(owner);
                }
                for (boolean crouching : new boolean[]{false, true}) {
                    LogicPadTests.rightClick(helper, stranger, SOURCE, crouching);
                    stranger.closeContainer();
                    helper.assertTrue(helper.getBlockState(SOURCE) == bank, "a stranger's " + (crouching ? "crouched " : "")
                            + "click of the Wrench in the owner's claim" + (open ? ", open to everyone's use," : "")
                            + " leaves the machine as it was: " + helper.getBlockState(SOURCE));
                    helper.assertValueEqual(stranger.getInventory().countItem(ModBlocks.SURGE_BANK.get().asItem()), 0,
                            "the machines the stranger carries");
                }
                LogicPadTests.rightClick(helper, stranger, NEAR, false);
                boolean mayUse = stranger.containerMenu != stranger.inventoryMenu;
                stranger.closeContainer();
                LogicPadTests.rightClick(helper, stranger, NEAR, true);
                stranger.closeContainer();
                HatchBlockEntity hatch = helper.getBlockEntity(NEAR);
                helper.assertValueEqual(mayUse, open, "a stranger opens the window of a hatch in the owner's claim, open to everyone: " + open);
                helper.assertValueEqual(hatch.auto(), open, "a stranger flips the toggle of a hatch in the owner's claim, open to everyone: " + open);
            }
            LogicPadTests.rightClick(helper, owner, SOURCE, false);
            helper.assertValueEqual(helper.getBlockState(SOURCE).getValue(MachineBlock.FACING), Direction.EAST,
                    "the front after the owner's click");
            LogicPadTests.rightClick(helper, owner, SOURCE, true);
            helper.assertBlockPresent(Blocks.AIR, SOURCE);
            helper.assertValueEqual(owner.getInventory().countItem(ModBlocks.SURGE_BANK.get().asItem()), 1,
                    "the machines the owner carries after a crouched click");
        } finally {
            unclaimEverything(helper.getLevel().getServer());
        }
        helper.succeed();
    }

    /**
     * A Photovore placed by a stranger eats no light in the owner's claim, and eats the same light
     * once the claim is gone. Its meal is a break asked AS its placer (a fake player with the
     * placer's id, which FTB checks by id by default), and FTB refuses the stranger.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PhotovoreTests.TOWER, batch = STRANGERS_PHOTOVORE,
            timeoutTicks = 2400)
    public static void aStrangersPhotovoreEatsNoLightInTheOwnersClaim(GameTestHelper helper) {
        BlockPos placed = PhotovoreTests.PHOTOVORE.above();
        BlockPos light = placed.above();
        ServerPlayer owner = player(helper, "ftb_owner");
        ServerPlayer stranger = player(helper, "ftb_stranger");
        helper.startSequence()
                .thenExecute(() -> {
                    stranger.setItemInHand(InteractionHand.MAIN_HAND, ModBlocks.PHOTOVORE.toStack());
                    LogicPadTests.rightClick(helper, stranger, PhotovoreTests.PHOTOVORE, false);
                    helper.assertTrue(helper.getBlockState(placed).is(ModBlocks.PHOTOVORE.get()),
                            "the rig: the stranger placed a Photovore before the land was claimed");
                    claimTheTest(helper, owner);
                    helper.setBlock(light, Blocks.GLOWSTONE);
                })
                // A scan and a whole graze. The refused light is asked about again after
                // refusedAgainTicks (1200), and the look after that comes at the scan interval (200).
                .thenIdle(300)
                .thenExecute(() -> {
                    helper.assertTrue(helper.getBlockState(light).is(Blocks.GLOWSTONE),
                            "the stranger's Photovore ate a light in the owner's claim");
                    unclaimEverything(helper.getLevel().getServer());
                })
                .thenWaitUntil(() -> helper.assertTrue(helper.getBlockState(light).isAir(),
                        "the claim gone, the same light is still not eaten"))
                .thenSucceed();
    }

    /**
     * The owner's own Photovore eats in the owner's claim: the stand-in it eats as carries the
     * owner's id, and FTB lets a fake player with a member's id do what the member may. A stand-in
     * with any other id (the game's one fake player) is a stranger to every claim.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PhotovoreTests.TOWER, batch = OWNERS_PHOTOVORE,
            timeoutTicks = 600)
    public static void theOwnersPhotovoreEatsInTheOwnersClaim(GameTestHelper helper) {
        BlockPos placed = PhotovoreTests.PHOTOVORE.above();
        BlockPos light = placed.above();
        ServerPlayer owner = player(helper, "ftb_owner");
        helper.startSequence()
                .thenExecute(() -> {
                    claimTheTest(helper, owner);
                    owner.setItemInHand(InteractionHand.MAIN_HAND, ModBlocks.PHOTOVORE.toStack());
                    LogicPadTests.rightClick(helper, owner, PhotovoreTests.PHOTOVORE, false);
                    helper.assertTrue(helper.getBlockState(placed).is(ModBlocks.PHOTOVORE.get()),
                            "the rig: the owner placed a Photovore in the owner's claim");
                    helper.setBlock(light, Blocks.GLOWSTONE);
                })
                .thenWaitUntil(() -> helper.assertTrue(helper.getBlockState(light).isAir(),
                        "the owner's Photovore did not eat a light in the owner's own claim"))
                .thenExecute(() -> unclaimEverything(helper.getLevel().getServer()))
                .thenSucceed();
    }

    /**
     * A stranger allowed to open the owner's blocks (the team's block interaction set to public,
     * as a shared base sets it) presses Build on a controller in the owner's claim: nothing is
     * laid, the casing stays in the stranger's inventory and the window counts the refusals. The
     * owner's press lays the box. Every block of a build is placed as its presser placing it.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = AnnihilationFurnaceTests.ARENA, batch = BUILD,
            timeoutTicks = 300)
    public static void aStrangersBuildLaysNothingInTheOwnersClaim(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "ftb_owner");
        ServerPlayer stranger = player(helper, "ftb_stranger");
        BlockPos controller = MultiblockRigs.controllerPos(AnnihilationFurnaceTests.CORNER, AnnihilationFurnaceTests.WIDTH);
        helper.startSequence()
                .thenExecute(() -> {
                    AnnihilationFurnaceTests.clearBox(helper);
                    helper.setBlock(controller, ModBlocks.ANNIHILATION_FURNACE.get().defaultBlockState()
                            .setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
                    claimTheTest(helper, owner);
                    everyoneMayUseTheBlocksOf(owner);
                    for (ServerPlayer player : List.of(owner, stranger)) {
                        player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                        // Past the hotbar, so the hand that opens the window is empty.
                        player.getInventory().setItem(9, new ItemStack(ModItems.EXTREME_TEMPERATURE_CASING.get(), 64));
                    }
                    pressBuild(helper, stranger, controller);
                })
                .thenExecuteAfter(20, () -> {
                    AnnihilationFurnaceBlockEntity furnace = AnnihilationFurnaceTests.furnace(helper, controller);
                    helper.assertValueEqual(casingInTheBox(helper), 0, "blocks the stranger's build laid in the owner's claim");
                    helper.assertValueEqual(stranger.getInventory().countItem(ModItems.EXTREME_TEMPERATURE_CASING.get()), 64,
                            "casing left in the stranger's inventory");
                    helper.assertTrue(furnace.buildRefused() > 0, "the window says the stranger's build was refused");
                    helper.assertTrue(!furnace.isFormed(), "so nothing stands");
                    pressBuild(helper, owner, controller);
                })
                .thenExecuteAfter(20, () -> {
                    helper.assertTrue(AnnihilationFurnaceTests.furnace(helper, controller).isFormed(),
                            "the owner's own build did not stand in the owner's claim");
                    unclaimEverything(helper.getLevel().getServer());
                })
                .thenSucceed();
    }

    /**
     * A network set to Team with FTB Teams itself ({@code compat/ftbteams}): its owner's party is
     * let on, a stranger is not, and a member who is kicked out is off it at once, with the pad
     * they had put on it. {@link PadNetworkTests} has the rest, with a stand-in.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = PLATFORM, batch = NETWORK, timeoutTicks = 100)
    public static void aTeamsNetworkIsForItsOwnersFtbParty(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "ftb_owner");
        ServerPlayer member = player(helper, "ftb_member");
        ServerPlayer stranger = player(helper, "ftb_stranger");
        LinkNetworkManager manager = LogicPadTests.manager(helper);
        LogicPadTests.barrel(helper, SOURCE);
        LogicPadTests.barrel(helper, NEAR);
        helper.startSequence()
                .thenExecute(() -> {
                    helper.assertTrue(Teams.exist() && !Teams.unknown(), "FTB Teams answers for who is in whose team");
                    Object party = CompatTests.call(TEAMS, staticField(TEAMS, "INSTANCE"), "createParty", owner, "network");
                    CompatTests.call(PARTY, party, "invite", owner, List.of(member.getGameProfile()));
                    CompatTests.call(PARTY, party, "join", member);
                    helper.assertTrue(teamOf(member) == teamOf(owner), "the rig: the member is in the owner's party");
                    UUID network = manager.create("Party " + UUID.randomUUID().toString().substring(0, 8), helper.getLevel().dimension(), owner);
                    helper.assertTrue(!manager.canAccess(network, member), "a private network is not the party's");
                    helper.assertTrue(manager.share(network, owner, Sharing.TEAM), "the owner opens it to their team");
                    helper.assertTrue(manager.canAccess(network, member), "a member of the party may use it");
                    helper.assertTrue(!manager.canAccess(network, stranger), "a stranger may not");
                    manager.join(LogicPadTests.face(helper, SOURCE_PAD), network, owner);
                    manager.join(LogicPadTests.face(helper, NEAR_PAD), network, member);
                    CompatTests.call(PARTY, teamOf(owner), "kick", owner.createCommandSourceStack(), List.of(member.getGameProfile()));
                    helper.assertTrue(!manager.canAccess(network, member), "a member who was kicked is off it at once");
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(!LogicPadTests.face(helper, NEAR_PAD).isLinked(), "and the pad they had put on it came off");
                    helper.assertTrue(LogicPadTests.face(helper, SOURCE_PAD).isLinked(), "the owner's stays");
                })
                .thenSucceed();
    }

    /**
     * A member of the owner's party presses Build in the party's claim and is kicked out of the
     * party while it lays: from the kick on nothing more is laid, what was laid stands, the rest
     * of the casing is still the kicked player's, the window counts the refusals, and the owner's
     * press finishes the box.
     * The party is made, joined and left through FTB Teams' own calls, the ones its commands make.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = AnnihilationFurnaceTests.ARENA, batch = KICKED,
            timeoutTicks = 300)
    public static void aBuilderKickedFromTheTeamLaysNothingMoreAndTheOwnerFinishesIt(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "ftb_owner");
        ServerPlayer member = player(helper, "ftb_member");
        BlockPos controller = MultiblockRigs.controllerPos(AnnihilationFurnaceTests.CORNER, AnnihilationFurnaceTests.WIDTH);
        int[] laid = new int[1];
        helper.startSequence()
                .thenExecute(() -> {
                    AnnihilationFurnaceTests.clearBox(helper);
                    helper.setBlock(controller, ModBlocks.ANNIHILATION_FURNACE.get().defaultBlockState()
                            .setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
                    Object party = CompatTests.call(TEAMS, staticField(TEAMS, "INSTANCE"), "createParty", owner, "builders");
                    CompatTests.call(PARTY, party, "invite", owner, List.of(member.getGameProfile()));
                    CompatTests.call(PARTY, party, "join", member);
                    helper.assertTrue(teamOf(member) == teamOf(owner), "the rig: the member is in the owner's party");
                    claimTheTest(helper, owner);
                    for (ServerPlayer player : List.of(owner, member)) {
                        player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller)));
                        // Past the hotbar, so the hand that opens the window is empty.
                        player.getInventory().setItem(9, new ItemStack(ModItems.EXTREME_TEMPERATURE_CASING.get(), 64));
                    }
                    pressBuild(helper, member, controller);
                })
                .thenExecuteAfter(1, () -> {
                    AnnihilationFurnaceBlockEntity furnace = AnnihilationFurnaceTests.furnace(helper, controller);
                    laid[0] = casingInTheBox(helper);
                    helper.assertTrue(laid[0] > 0 && furnace.isBuilding(),
                            "the rig: a member's build lays in the party's claim and is mid-way one tick in (" + laid[0] + " laid)");
                    CompatTests.call(PARTY, teamOf(owner), "kick", owner.createCommandSourceStack(),
                            List.of(member.getGameProfile()));
                    helper.assertTrue(teamOf(member) != teamOf(owner), "the rig: the kick took the member out of the party");
                })
                .thenExecuteAfter(3, () -> {
                    AnnihilationFurnaceBlockEntity furnace = AnnihilationFurnaceTests.furnace(helper, controller);
                    helper.assertValueEqual(casingInTheBox(helper), laid[0],
                            "casings standing after the builder was kicked from the team (nothing more is laid)");
                    helper.assertValueEqual(member.getInventory().countItem(ModItems.EXTREME_TEMPERATURE_CASING.get()),
                            64 - laid[0], "casing left with the kicked builder");
                    helper.assertTrue(furnace.buildRefused() > 0, "the window says the rest of the build was refused");
                    helper.assertTrue(!furnace.isBuilding(), "and the build is over");
                    pressBuild(helper, owner, controller);
                })
                .thenExecuteAfter(20, () -> {
                    helper.assertTrue(AnnihilationFurnaceTests.furnace(helper, controller).isFormed(),
                            "the owner's press did not finish the box the kicked builder began");
                    unclaimEverything(helper.getLevel().getServer());
                })
                .thenSucceed();
    }

    @AfterBatch(batch = KICKED)
    public static void takeBackTheKickedBuildersClaims(ServerLevel level) {
        takeBackEveryClaim(level, KICKED);
    }

    /**
     * A stranger's bucket neither pours on nor takes from the floor of a furnace in the owner's
     * claim, not even where the claim lets everyone use its blocks (so the click reaches the
     * controller): the floor is the world. The owner's does both.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = AnnihilationFurnaceTests.ARENA, batch = FLOOR,
            timeoutTicks = 100)
    public static void aStrangersBucketLeavesTheFloorOfAFurnaceInTheOwnersClaimAlone(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "ftb_owner");
        ServerPlayer stranger = player(helper, "ftb_stranger");
        BlockPos controller = MultiblockRigs.controllerPos(AnnihilationFurnaceTests.CORNER, AnnihilationFurnaceTests.WIDTH);
        BlockPos floor = AnnihilationFurnaceTests.CORNER.offset(1, 1, 1);
        helper.startSequence()
                .thenExecute(() -> MultiblockRigs.buildBox(helper, AnnihilationFurnaceTests.CORNER,
                        ModBlocks.ANNIHILATION_FURNACE.get(), AnnihilationFurnaceTests.WIDTH, AnnihilationFurnaceTests.HEIGHT,
                        AnnihilationFurnaceTests.DEPTH, pos -> true))
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(AnnihilationFurnaceTests.furnace(helper, controller).isFormed(), "the rig: the box stands");
                    claimTheTest(helper, owner);
                    try {
                        everyoneMayUseTheBlocksOf(owner);
                        for (ServerPlayer player : List.of(owner, stranger)) {
                            player.setPos(helper.absoluteVec(Vec3.atCenterOf(controller.north(2))));
                        }
                        click(helper, stranger, controller, Items.LAVA_BUCKET);
                        helper.assertBlock(floor, block -> block == Blocks.AIR, "a stranger's lava is not on the floor in the owner's claim");
                        helper.assertTrue(stranger.getMainHandItem().is(Items.LAVA_BUCKET), "and still in the stranger's bucket");
                        click(helper, owner, controller, Items.LAVA_BUCKET);
                        helper.assertBlock(floor, block -> block == Blocks.LAVA, "the owner's lava is on the floor of the owner's furnace");
                        click(helper, stranger, controller, Items.BUCKET);
                        helper.assertBlock(floor, block -> block == Blocks.LAVA, "a stranger's bucket leaves the owner's lava on the floor");
                        helper.assertTrue(stranger.getMainHandItem().is(Items.BUCKET), "and stays empty");
                        click(helper, owner, controller, Items.BUCKET);
                        helper.assertBlock(floor, block -> block == Blocks.AIR, "the owner's bucket takes the lava back");
                        helper.assertTrue(owner.getMainHandItem().is(Items.LAVA_BUCKET), "and holds it");
                    } finally {
                        unclaimEverything(helper.getLevel().getServer());
                    }
                })
                .thenSucceed();
    }

    /**
     * An Arc Pylon set to players, in a claim. Where the server lets players fight in claims, which
     * is how FTB Chunks starts, it strikes one there; where it does not, it strikes nobody and says
     * so. FTB judges the damage and not the blow, by the player the damage names and where both stand.
     */
    @GameTest(templateNamespace = ActualGenerators.MODID, template = AnnihilationFurnaceTests.ARENA, batch = PYLON,
            timeoutTicks = 400)
    public static void aPylonStrikesNoPlayerInAClaimWithoutPvp(GameTestHelper helper) {
        BlockPos floor = new BlockPos(4, 1, 4);
        MinecraftServer server = helper.getLevel().getServer();
        boolean pvp = server.isPvpAllowed();
        ServerPlayer owner = player(helper, "ftb_owner");
        Player visitor = ArcPylonTests.stands(helper, GameType.SURVIVAL, floor.offset(2, 1, 0));
        helper.startSequence()
                .thenExecute(() -> {
                    claimTheTest(helper, owner);
                    pvpInClaims("ALWAYS");
                    server.setPvpAllowed(true);
                    helper.getLevel().addFreshEntity(visitor);
                    WorldMachineRigs.placedBy(helper, owner, ModBlocks.ARC_PYLON.get(), floor, ArcPylonBlockEntity.class);
                    WorldMachineRigs.setMode(EnergyBalanceTests.at(helper, floor.above(), ArcPylonBlockEntity.class), "players");
                })
                .thenWaitUntil(() -> helper.assertTrue(visitor.getHealth() < visitor.getMaxHealth(),
                        "the pylon struck nobody in a claim where players may fight"))
                .thenExecute(() -> {
                    pvpInClaims("NEVER");
                    visitor.setHealth(visitor.getMaxHealth());
                    WorldMachineRigs.power(EnergyBalanceTests.at(helper, floor.above(), ArcPylonBlockEntity.class));
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    server.setPvpAllowed(pvp);
                    helper.assertValueEqual(visitor.getHealth(), visitor.getMaxHealth(), "the health of a player in a claim without PvP");
                    WorldMachineRigs.assertHalt(helper, EnergyBalanceTests.at(helper, floor.above(), ArcPylonBlockEntity.class), Halt.CLAIMED,
                            "with a player in a claim without PvP");
                    visitor.discard();
                })
                .thenSucceed();
    }

    /** FTB Chunks' own switch for the whole server, {@code pvp_mode}. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void pvpInClaims(String mode) {
        CompatTests.call(CONFIG_VALUE, staticField(CONFIG, "PVP_MODE"), "set", Enum.valueOf((Class) CompatTests.foreign(PVP_MODE), mode));
    }

    private static void click(GameTestHelper helper, ServerPlayer player, BlockPos controller, Item held) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(held));
        AnnihilationFurnaceTests.clickFront(helper, player, controller);
    }

    @AfterBatch(batch = FLOOR)
    public static void takeBackTheFloorsClaims(ServerLevel level) {
        takeBackEveryClaim(level, FLOOR);
    }

    @AfterBatch(batch = WRENCH)
    public static void takeBackTheWrenchsClaims(ServerLevel level) {
        takeBackEveryClaim(level, WRENCH);
    }

    @AfterBatch(batch = CARD)
    public static void takeBackTheCardsClaims(ServerLevel level) {
        takeBackEveryClaim(level, CARD);
    }

    @AfterBatch(batch = STRANGERS_PHOTOVORE)
    public static void takeBackTheStrangersPhotovoresClaims(ServerLevel level) {
        takeBackEveryClaim(level, STRANGERS_PHOTOVORE);
    }

    @AfterBatch(batch = OWNERS_PHOTOVORE)
    public static void takeBackTheOwnersPhotovoresClaims(ServerLevel level) {
        takeBackEveryClaim(level, OWNERS_PHOTOVORE);
    }

    @AfterBatch(batch = BUILD)
    public static void takeBackTheBuildsClaims(ServerLevel level) {
        takeBackEveryClaim(level, BUILD);
    }

    @AfterBatch(batch = PYLON)
    public static void takeBackThePylonsClaims(ServerLevel level) {
        takeBackEveryClaim(level, PYLON);
        try {
            pvpInClaims("ALWAYS");
        } catch (RuntimeException thrown) {
            LOGGER.error("[rig] {}: PvP in claims could not be put back", PYLON, thrown);
        }
    }

    /** Never throws: a batch's end that dies takes the run down with it. */
    private static void takeBackEveryClaim(ServerLevel level, String batch) {
        try {
            int left = unclaimEverything(level.getServer());
            if (left > 0) {
                LOGGER.info("[rig] {}: {} claimed chunks taken back after the batch", batch, left);
            }
        } catch (RuntimeException thrown) {
            LOGGER.error("[rig] {}: the claims could not be taken back", batch, thrown);
        }
    }

    /**
     * A player as the server has one after a login: a plain {@link ServerPlayer} with a
     * connection that sends nowhere, logged in to FTB Teams, which gives every player a team of
     * their own on their first login. A claim is made by a team.
     */
    private static ServerPlayer player(GameTestHelper helper, String name) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = LogicPadTests.withAConnection(helper, new ServerPlayer(level.getServer(), level,
                new GameProfile(UUID.randomUUID(), name), ClientInformation.createDefault()));
        Object teams = staticField(TEAMS, "INSTANCE");
        CompatTests.call(TEAMS, teams, "playerLoggedIn", player, player.getUUID(), name);
        teamOf(player);
        return player;
    }

    private static Object teamOf(ServerPlayer player) {
        Object found = CompatTests.call(TEAMS, staticField(TEAMS, "INSTANCE"), "getTeamForPlayer", player);
        if (found instanceof Optional<?> team && team.isPresent()) {
            return team.get();
        }
        throw new GameTestAssertException("the rig: FTB Teams gave " + player.getGameProfile().getName() + " no team at login");
    }

    /** Every chunk the test's box touches, claimed by the owner as the claim screen claims one. */
    private static void claimTheTest(GameTestHelper helper, ServerPlayer owner) {
        Object api = chunks();
        AABB box = helper.getBounds();
        for (int x = (int) Math.floor(box.minX) >> 4; x <= (int) Math.floor(box.maxX) >> 4; x++) {
            for (int z = (int) Math.floor(box.minZ) >> 4; z <= (int) Math.floor(box.maxZ) >> 4; z++) {
                Object result = CompatTests.call(CHUNKS, api, "claimAsPlayer", owner, helper.getLevel().dimension(),
                        new ChunkPos(x, z), false);
                if (!Boolean.TRUE.equals(CompatTests.call(RESULT, result, "isSuccess"))) {
                    throw new GameTestAssertException("the rig: FTB Chunks refused " + owner.getGameProfile().getName()
                            + " the chunk " + x + ", " + z + ": " + CompatTests.call(RESULT, result, "getResultId"));
                }
            }
        }
    }

    /** The owner's team setting "block interaction: public", as its settings screen sets it. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void everyoneMayUseTheBlocksOf(ServerPlayer owner) {
        Object property = staticField(PROPERTIES, "BLOCK_INTERACT_MODE");
        Object everyone = Enum.valueOf((Class) CompatTests.foreign(PRIVACY), "PUBLIC");
        CompatTests.call(TEAM, teamOf(owner), "setProperty", property, everyone);
    }

    /** Every claim on the server given up; how many there were. */
    private static int unclaimEverything(MinecraftServer server) {
        Object api = CompatTests.call(CHUNKS_API, null, "api");
        if (!Boolean.TRUE.equals(CompatTests.call(CHUNKS, api, "isManagerLoaded"))) {
            return 0;
        }
        Object manager = CompatTests.call(CHUNKS, api, "getManager");
        List<Object> claimed = new ArrayList<>((Collection<?>) CompatTests.call(MANAGER, manager, "getAllClaimedChunks"));
        for (Object chunk : claimed) {
            CompatTests.call(CLAIMED, chunk, "unclaim", server.createCommandSourceStack(), false);
        }
        return claimed.size();
    }

    private static Object chunks() {
        Object api = CompatTests.call(CHUNKS_API, null, "api");
        if (!Boolean.TRUE.equals(CompatTests.call(CHUNKS, api, "isManagerLoaded"))) {
            throw new GameTestAssertException("the rig: FTB Chunks has no claim manager on this server");
        }
        return api;
    }

    /** An empty-handed click on the controller opens its window, and Build is pressed in it. */
    private static void pressBuild(GameTestHelper helper, ServerPlayer player, BlockPos controller) {
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        LogicPadTests.rightClick(helper, player, controller, false);
        if (!(player.containerMenu instanceof MultiblockControllerMenu<?> window)) {
            throw new GameTestAssertException("the rig: a click on the controller opened no window for "
                    + player.getGameProfile().getName() + ", but " + player.containerMenu.getClass().getSimpleName());
        }
        if (!window.clickMenuButton(player, MultiblockControllerMenu.BUTTON_BUILD)) {
            throw new GameTestAssertException("the window does not answer Build");
        }
    }

    private static int casingInTheBox(GameTestHelper helper) {
        int found = 0;
        for (int x = 0; x < AnnihilationFurnaceTests.WIDTH; x++) {
            for (int y = 0; y < AnnihilationFurnaceTests.HEIGHT; y++) {
                for (int z = 0; z < AnnihilationFurnaceTests.DEPTH; z++) {
                    if (helper.getBlockState(AnnihilationFurnaceTests.CORNER.offset(x, y, z)).is(ModBlocks.EXTREME_TEMPERATURE_CASING.get())) {
                        found++;
                    }
                }
            }
        }
        return found;
    }

    private static Object staticField(String type, String name) {
        try {
            return CompatTests.foreign(type).getField(name).get(null);
        } catch (ReflectiveOperationException thrown) {
            throw new GameTestAssertException("no " + type + "." + name + ": another version of the mod?");
        }
    }
}
