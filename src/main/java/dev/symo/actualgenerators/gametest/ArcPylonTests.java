package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.FilterItem;
import dev.symo.actualgenerators.machine.Halt;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.UpgradeType;
import dev.symo.actualgenerators.menu.ArcPylonMenu;
import dev.symo.actualgenerators.menu.MachineMenu;
import dev.symo.actualgenerators.registry.ModBlocks;
import dev.symo.actualgenerators.registry.ModFluids;
import dev.symo.actualgenerators.registry.ModItems;
import dev.symo.actualgenerators.world.ArcPylonBlock;
import dev.symo.actualgenerators.world.ArcPylonBlockEntity;
import com.mojang.authlib.GameProfile;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** The Arc Pylon: whom it strikes and how hard, what of the dead it keeps, and that its two blocks are one machine. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class ArcPylonTests {
    private static final String ARENA = "arena";
    private static final BlockPos FLOOR = new BlockPos(4, 1, 4);
    private static final BlockPos FOOT = FLOOR.above();
    private static final BlockPos BALL = FOOT.above();
    /** One arc is charged and thrown, and the second is not. */
    private static final int ONE_ARC = 32;

    private ArcPylonTests() {
    }

    private static ArcPylonBlockEntity pylon(GameTestHelper helper) {
        return EnergyBalanceTests.at(helper, FOOT, ArcPylonBlockEntity.class);
    }

    private static ArcPylonBlockEntity stand(GameTestHelper helper, String mode) {
        WorldMachineRigs.raisePylon(helper, FOOT);
        WorldMachineRigs.power(pylon(helper));
        WorldMachineRigs.setMode(pylon(helper), mode);
        return pylon(helper);
    }

    private static FluidStack experience(int amount) {
        return new FluidStack(ModFluids.LIQUID_EXPERIENCE.source().get(), amount);
    }

    private static void assertHealth(GameTestHelper helper, Mob mob, double lost, String who) {
        double gone = mob.getMaxHealth() - mob.getHealth();
        helper.assertTrue(Math.abs(gone - lost) < 0.01, who + " lost " + gone + " health, and should have lost " + lost);
    }

    // ------------------------------------------------------------------ whom it strikes

    /** Hostile only: the creeper and nobody else. All: the grown cow as well, never one that is young, named or somebody's. */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void itStrikesOnlyWhomItsButtonSays(GameTestHelper helper) {
        List<Mob> spared = new ArrayList<>();
        Mob[] struck = new Mob[2];
        helper.startSequence()
                .thenExecute(() -> {
                    stand(helper, "hostile");
                    struck[0] = WorldMachineRigs.creeper(helper, FOOT.offset(-2, 0, -2), true);
                    struck[1] = WorldMachineRigs.still(helper, EntityType.COW, FOOT.offset(2, 0, -2), true);
                    Mob calf = WorldMachineRigs.still(helper, EntityType.COW, FOOT.offset(-2, 0, 2), true);
                    calf.setBaby(true);
                    Mob named = WorldMachineRigs.creeper(helper, FOOT.offset(2, 0, 2), true);
                    named.setCustomName(Component.literal("Boom"));
                    Wolf wolf = WorldMachineRigs.still(helper, EntityType.WOLF, FOOT.offset(0, 0, 2), true);
                    wolf.tame(LogicPadTests.testPlayer(helper));
                    wolf.setHealth(wolf.getMaxHealth());
                    Mob outside = WorldMachineRigs.creeper(helper, FOOT.offset(4, 0, 0), true);
                    spared.addAll(List.of(calf, named, wolf, outside));
                })
                .thenIdle(70)
                .thenExecute(() -> {
                    helper.assertTrue(struck[0].getHealth() < struck[0].getMaxHealth(), "the creeper was struck");
                    assertHealth(helper, struck[1], 0, "a cow beside a pylon that strikes hostile mobs");
                    spared.forEach(mob -> assertHealth(helper, mob, 0, mob.getType() + " that is spared"));
                    WorldMachineRigs.setMode(pylon(helper), "all");
                })
                .thenIdle(70)
                .thenExecute(() -> {
                    helper.assertTrue(struck[1].getHealth() < struck[1].getMaxHealth(), "the cow was struck");
                    spared.forEach(mob -> assertHealth(helper, mob, 0, mob.getType() + " that is spared"));
                    struck[0].discard();
                    struck[1].discard();
                })
                .thenIdle(30)
                .thenExecute(() -> WorldMachineRigs.assertHalt(helper, pylon(helper), Halt.NO_TARGET, "among mobs it spares"))
                .thenSucceed();
    }

    /**
     * Of all whom a pylon strikes in one tick only a few are heard: in the showroom's mob farm the client ran out of places for sounds.
     * What else makes a sound because one is struck is heard each time, here a stand-in for a Sculk Catalyst.
     */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void onlyAFewOfThoseStruckInATickAreHeard(GameTestHelper helper) {
        Map<Long, Integer> cries = new HashMap<>();
        Map<Long, Integer> harmed = new HashMap<>();
        int[] blooms = new int[1];
        BlockPos pos = helper.absolutePos(FOOT);
        Consumer<PlayLevelSoundEvent.AtPosition> heard = event -> {
            if (event.getLevel() == helper.getLevel() && pos.closerToCenterThan(event.getPosition(), 8)
                    && event.getSound() != null && event.getSound().value() == SoundEvents.CREEPER_HURT) {
                cries.merge(event.getLevel().getGameTime(), 1, Integer::sum);
            }
            if (event.getLevel() == helper.getLevel() && pos.closerToCenterThan(event.getPosition(), 1)
                    && event.getSound() != null && event.getSound().value() == SoundEvents.SCULK_CATALYST_BLOOM) {
                blooms[0]++;
            }
        };
        Consumer<LivingDamageEvent.Post> struck = event -> {
            if (event.getEntity().level() == helper.getLevel() && pos.closerToCenterThan(event.getEntity().position(), 8)) {
                harmed.merge(helper.getLevel().getGameTime(), 1, Integer::sum);
                helper.getLevel().playSound(null, pos, SoundEvents.SCULK_CATALYST_BLOOM, SoundSource.BLOCKS, 1, 1);
            }
        };
        helper.startSequence()
                .thenExecute(() -> {
                    stand(helper, "hostile");
                    EnergyBalanceTests.fit(pylon(helper), true);
                    for (BlockPos at : List.of(FOOT.offset(-2, 0, -2), FOOT.offset(0, 0, -2), FOOT.offset(2, 0, -2), FOOT.offset(-2, 0, 0),
                            FOOT.offset(2, 0, 0), FOOT.offset(-2, 0, 2), FOOT.offset(0, 0, 2), FOOT.offset(2, 0, 2))) {
                        WorldMachineRigs.creeper(helper, at, true).setSilent(false);
                    }
                    WorldMachineRigs.power(pylon(helper));
                    NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, PlayLevelSoundEvent.AtPosition.class, heard);
                    NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDamageEvent.Post.class, struck);
                })
                .thenExecuteFor(150, () -> WorldMachineRigs.power(pylon(helper)))
                .thenExecute(() -> {
                    NeoForge.EVENT_BUS.unregister(heard);
                    NeoForge.EVENT_BUS.unregister(struck);
                    int most = harmed.values().stream().mapToInt(Integer::intValue).max().orElse(0);
                    helper.assertTrue(most > 2 * ArcPylonBlockEntity.CRIES_A_TICK, "the rig: no more than " + most + " creepers are struck in a tick");
                    int loudest = cries.values().stream().mapToInt(Integer::intValue).max().orElse(0);
                    helper.assertTrue(loudest > 0, "a creeper that is struck is heard");
                    helper.assertTrue(loudest <= ArcPylonBlockEntity.CRIES_A_TICK, loudest + " creepers are heard in one tick, of " + most + " struck");
                    helper.assertValueEqual(blooms[0], harmed.values().stream().mapToInt(Integer::intValue).sum(),
                            "sounds of a block that were heard, one for every creeper struck");
                })
                .thenSucceed();
    }

    /**
     * Everything is everything: a pet, a named and a young mob and both players, the one who placed
     * the pylon like the other. Players only is them and no mob. The first two modes spare every
     * player, and none strikes one in creative. The Arc Suit, which lightning does nothing to, is no
     * shield from one. With PvP off no player is struck in any mode, and a pylon set to players says
     * why it stands still. PvP is the whole server's, so this runs in a batch of its own, as the next
     * one does.
     */
    @GameTest(template = ARENA, batch = "pylonModes", timeoutTicks = 600)
    public static void everythingStrikesWhateverLivesAndPlayersOnlyPlayers(GameTestHelper helper) {
        List<LivingEntity> mobs = new ArrayList<>();
        List<LivingEntity> players = new ArrayList<>();
        Player[] creative = new Player[1];
        MinecraftServer server = helper.getLevel().getServer();
        boolean pvp = server.isPvpAllowed();
        GameTestSequence sequence = helper.startSequence()
                .thenExecute(() -> {
                    server.setPvpAllowed(true);
                    ServerPlayer placer = LogicPadTests.testPlayer(helper, "pylon-modes");
                    WorldMachineRigs.placedBy(helper, placer, ModBlocks.ARC_PYLON.get(), FLOOR, ArcPylonBlockEntity.class);
                    Mob calf = WorldMachineRigs.still(helper, EntityType.COW, FOOT.offset(-2, 0, 2), true);
                    calf.setBaby(true);
                    Mob named = WorldMachineRigs.still(helper, EntityType.COW, FOOT.offset(2, 0, 2), true);
                    named.setCustomName(Component.literal("Berta"));
                    Wolf wolf = WorldMachineRigs.still(helper, EntityType.WOLF, FOOT.offset(0, 0, 2), true);
                    wolf.tame(placer);
                    mobs.addAll(List.of(calf, named, wolf));
                    Player whoPlacedIt = stands(helper, GameType.SURVIVAL, FOOT.offset(-2, 0, -2));
                    whoPlacedIt.setUUID(placer.getUUID());
                    Player suited = stands(helper, GameType.SURVIVAL, FOOT.offset(-2, 0, 0));
                    suited.setItemSlot(EquipmentSlot.FEET, ModItems.ARC_BOOTS.toStack());
                    players.addAll(List.of(whoPlacedIt, stands(helper, GameType.SURVIVAL, FOOT.offset(2, 0, -2)), suited));
                    players.forEach(helper.getLevel()::addFreshEntity);
                    creative[0] = stands(helper, GameType.CREATIVE, FOOT.offset(0, 0, -2));
                    helper.getLevel().addFreshEntity(creative[0]);
                });
        for (String mode : List.of("hostile", "all", "everything", "players")) {
            for (boolean allowed : new boolean[] {true, false}) {
                boolean strikesMobs = mode.equals("everything");
                boolean strikesPlayers = allowed && (strikesMobs || mode.equals("players"));
                String how = " in the mode " + mode + (allowed ? "" : ", PvP off");
                sequence.thenExecute(() -> {
                            server.setPvpAllowed(allowed);
                            heal(mobs);
                            heal(players);
                            WorldMachineRigs.power(pylon(helper));
                            WorldMachineRigs.setMode(pylon(helper), mode);
                        })
                        .thenIdle(ONE_ARC)
                        .thenExecute(() -> {
                            mobs.forEach(mob -> assertStruck(helper, mob, strikesMobs, mob.getType() + how));
                            assertStruck(helper, players.get(0), strikesPlayers, "the player who placed it" + how);
                            assertStruck(helper, players.get(1), strikesPlayers, "another player" + how);
                            assertStruck(helper, players.get(2), strikesPlayers, "a player in Arc Boots" + how);
                            assertStruck(helper, creative[0], false, "a player in creative" + how);
                            if (!strikesMobs && !strikesPlayers) {
                                WorldMachineRigs.assertHalt(helper, pylon(helper), mode.equals("players") ? Halt.PVP_OFF : Halt.NO_TARGET, how);
                            }
                        });
            }
        }
        sequence.thenExecute(() -> {
                    server.setPvpAllowed(pvp);
                    players.forEach(LivingEntity::discard);
                    creative[0].discard();
                })
                .thenSucceed();
    }

    /**
     * A player who stands there and is on no list of the server's: no chunk loads and nothing grows
     * for them. What they drop reaches the world, which is the part of a real one that a mock lacks.
     * They do not tick: a mod may take every player that ticks on a server for a ServerPlayer
     * (McJtyLib does, and the whole run ended with it).
     */
    static Player stands(GameTestHelper helper, GameType mode, BlockPos at) {
        Player player = new Player(helper.getLevel(), BlockPos.ZERO, 0, new GameProfile(UUID.randomUUID(), "pylon-prey")) {
            @Override
            public boolean isSpectator() {
                return mode == GameType.SPECTATOR;
            }

            @Override
            public boolean isCreative() {
                return mode.isCreative();
            }

            @Override
            public void tick() {
                invulnerableTime = Math.max(0, invulnerableTime - 1);
            }

            @Override
            public ItemEntity drop(ItemStack stack, boolean around, boolean named) {
                ItemEntity drop = super.drop(stack, around, named);
                if (drop != null) {
                    // It falls where they stood; the throw a real one gives it can carry it off the platform.
                    drop.setDeltaMovement(Vec3.ZERO);
                }
                if (drop != null && captureDrops() != null) {
                    captureDrops().add(drop);
                } else if (drop != null) {
                    level().addFreshEntity(drop);
                }
                return drop;
            }
        };
        player.setPos(helper.absoluteVec(at.getBottomCenter()));
        return player;
    }

    private static void heal(List<LivingEntity> all) {
        all.forEach(one -> one.setHealth(one.getMaxHealth()));
    }

    private static void assertStruck(GameTestHelper helper, LivingEntity one, boolean struck, String who) {
        helper.assertTrue(one.getHealth() < one.getMaxHealth() == struck, who + (struck ? " was not struck" : " was struck")
                + ": " + one.getHealth() + " of " + one.getMaxHealth());
    }

    /**
     * What a player leaves is not the pylon's: their diamond and their experience lie where they
     * died. So full slots, which make it spare every mob, are no reason to spare a player: set to
     * everything it strikes the player and not the cow, and its window says while it does that that
     * its slots are full. Players only puts nothing into them and says nothing of them. The death
     * message names the pylon.
     */
    @GameTest(template = ARENA, batch = "pylonPlayers", timeoutTicks = 400)
    public static void whatAPlayerLeavesLiesOnTheGround(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        boolean pvp = server.isPvpAllowed();
        int[] before = new int[1];
        Player[] prey = new Player[1];
        Mob[] cow = new Mob[1];
        List<String> said = new ArrayList<>();
        Consumer<LivingDeathEvent> listener = event -> {
            if (event.getEntity() == prey[0] && event.getSource().getLocalizedDeathMessage(prey[0]).getContents() instanceof TranslatableContents text) {
                said.add(text.getKey() + " " + (text.getArgs().length > 1 && text.getArgs()[1] instanceof Component killer
                        && killer.getContents() instanceof TranslatableContents name ? name.getKey() : "by nobody a language has a word for"));
            }
        };
        GameTestSequence sequence = helper.startSequence()
                .thenExecute(() -> {
                    helmeted(helper, FOOT.offset(1, 0, 0));
                    EnergyBalanceTests.fill(stand(helper, "hostile").outputHandler(), Items.DIRT);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(helper.getEntities(EntityType.CREEPER, FOOT, 6).size(), 0,
                        "the rig: the creepers left alive"))
                .thenIdle(5)
                .thenExecute(() -> {
                    WorldMachineRigs.assertHalt(helper, pylon(helper), Halt.NO_ROOM, "the rig: with full slots");
                    before[0] = pylon(helper).tank().getFluidAmount();
                    server.setPvpAllowed(true);
                    cow[0] = WorldMachineRigs.still(helper, EntityType.COW, FOOT.offset(2, 0, 2), true);
                    NeoForge.EVENT_BUS.addListener(LivingDeathEvent.class, listener);
                });
        List<String> modes = List.of("players", "everything");
        for (String mode : modes) {
            sequence.thenExecute(() -> {
                        prey[0] = stands(helper, GameType.SURVIVAL, FOOT.offset(-1, 0, 0));
                        prey[0].getInventory().add(new ItemStack(Items.DIAMOND));
                        prey[0].experienceLevel = 5;
                        prey[0].setHealth(1);
                        helper.getLevel().addFreshEntity(prey[0]);
                        WorldMachineRigs.power(pylon(helper));
                        WorldMachineRigs.setMode(pylon(helper), mode);
                    })
                    .thenIdle(ONE_ARC)
                    .thenExecute(() -> {
                        helper.assertTrue(!prey[0].isAlive(), "with full slots it spared a player in the mode " + mode);
                        helper.assertValueEqual(lying(helper, Items.DIAMOND), 1 + modes.indexOf(mode), "the diamonds that lie there");
                        helper.assertTrue(!Plot.all(helper, ExperienceOrb.class).isEmpty(), "the player's experience is nowhere");
                        helper.assertValueEqual(pylon(helper).tank().getFluidAmount(), before[0], "the experience in its tank");
                        // The game asks twice about a player's death.
                        helper.assertValueEqual(said.stream().distinct().toList(), List.of("death.attack.lightningBolt.player block.actualgenerators.arc_pylon"),
                                "what the chat says, in everybody's own language");
                        said.clear();
                        prey[0].discard();
                    });
        }
        for (String mode : List.of("players", "everything")) {
            sequence.thenExecute(() -> {
                        // One whom an arc does not kill, so that it is still at work when it is asked.
                        prey[0] = stands(helper, GameType.SURVIVAL, FOOT.offset(-1, 0, 0));
                        prey[0].getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
                        prey[0].setHealth(1000);
                        helper.getLevel().addFreshEntity(prey[0]);
                        WorldMachineRigs.power(pylon(helper));
                        WorldMachineRigs.setMode(pylon(helper), mode);
                    })
                    .thenIdle(ONE_ARC)
                    .thenExecute(() -> {
                        helper.assertTrue(pylon(helper).isWorking() && prey[0].getHealth() < 1000, "the rig: it is at work on a player");
                        WorldMachineRigs.assertHalt(helper, pylon(helper), mode.equals("everything") ? Halt.NO_ROOM : Halt.NONE,
                                "at work on a player with full slots, in the mode " + mode);
                        prey[0].discard();
                    });
        }
        sequence.thenIdle(ONE_ARC)
                .thenExecute(() -> {
                    server.setPvpAllowed(pvp);
                    NeoForge.EVENT_BUS.unregister(listener);
                    assertHealth(helper, cow[0], 0, "a cow beside a pylon with full slots, in the mode everything");
                    WorldMachineRigs.assertHalt(helper, pylon(helper), Halt.NO_ROOM, "with full slots and no player left, in the mode everything");
                })
                .thenSucceed();
    }

    /**
     * The game lets nothing hurt a player in their first three seconds in the world. The pylon has
     * nobody to strike there, where a refused arc is a claim's no and spares its player for a minute.
     */
    @GameTest(template = ARENA)
    public static void whoHasJustComeIntoTheWorldIsNotStruckYet(GameTestHelper helper) {
        ArcPylonBlockEntity pylon = stand(helper, "players");
        // Never in the level, where a real player makes the chunks tick at random.
        ServerPlayer back = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "pylon-back"), ClientInformation.createDefault()) {
            @Override
            public boolean isCreative() {
                return false;
            }
        };
        helper.assertTrue(!pylon.isPrey(back, true), "it strikes a player the game still guards");
        back.spawnInvulnerableTime = 0;
        helper.assertTrue(pylon.isPrey(back, true), "and spares them afterwards");
        helper.succeed();
    }

    /**
     * What an arc kills drops as after a player's hit, and is nobody's kill: a placer who is online
     * got "Monster Hunter" and the rest for every mob their pylon struck, for the stand-in has their
     * id and with it their advancements. The kills count as a player's, but not as the placer's.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aKillIsAPlayersAndNotItsPlacers(GameTestHelper helper) {
        ServerPlayer placer = LogicPadTests.testPlayer(helper, "pylon-credit");
        MinecraftServer server = helper.getLevel().getServer();
        // The server keeps advancements by a player's id, and a test player's under one id for all of them.
        ServerPlayer online = new ServerPlayer(server, helper.getLevel(), new GameProfile(placer.getUUID(), "pylon-credit"),
                ClientInformation.createDefault());
        AdvancementHolder hunter = server.getAdvancements().get(ResourceLocation.withDefaultNamespace("adventure/kill_a_mob"));
        helper.assertTrue(hunter != null, "the rig: the game has the advancement");
        Mob[] prey = new Mob[1];
        List<String> died = new ArrayList<>();
        Consumer<LivingDropsEvent> listener = event -> {
            if (event.getEntity() == prey[0]) {
                LivingEntity credit = prey[0].getKillCredit();
                died.add((event.isRecentlyHit() ? "a player's kill" : "no player's kill")
                        + (credit instanceof Player && !credit.getUUID().equals(placer.getUUID()) ? ", nobody's" : ", credited to " + credit));
            }
        };
        NeoForge.EVENT_BUS.addListener(LivingDropsEvent.class, listener);
        helper.startSequence()
                .thenExecute(() -> {
                    prey[0] = WorldMachineRigs.creeper(helper, FOOT.offset(1, 0, 0), false);
                    prey[0].setHealth(1);
                    WorldMachineRigs.placedBy(helper, placer, ModBlocks.ARC_PYLON.get(), FLOOR, ArcPylonBlockEntity.class);
                })
                .thenIdle(ONE_ARC)
                .thenExecute(() -> {
                    NeoForge.EVENT_BUS.unregister(listener);
                    helper.assertTrue(!prey[0].isAlive(), "the rig: the creeper died");
                    helper.assertTrue(!online.getAdvancements().getOrStartProgress(hunter).isDone(), "its placer got the advancement for the kill");
                    helper.assertValueEqual(died, List.of("a player's kill, nobody's"), "what the creeper died as");
                })
                .thenSucceed();
    }

    /** Of a drop there is room for a part of, only the rest lies there: what went into the slots is not on the ground too. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void ofADropWithLittleRoomOnlyTheRestLiesThere(GameTestHelper helper) {
        Mob[] prey = new Mob[1];
        Consumer<LivingDropsEvent> listener = event -> {
            if (event.getEntity() == prey[0]) {
                event.getDrops().clear();
                event.getDrops().add(new ItemEntity(helper.getLevel(), prey[0].getX(), prey[0].getY(), prey[0].getZ(), new ItemStack(Items.DIAMOND, 64)));
            }
        };
        NeoForge.EVENT_BUS.addListener(LivingDropsEvent.class, listener);
        helper.startSequence()
                .thenExecute(() -> {
                    prey[0] = WorldMachineRigs.creeper(helper, FOOT.offset(1, 0, 0), false);
                    prey[0].setHealth(1);
                    var slots = (net.neoforged.neoforge.items.IItemHandlerModifiable) stand(helper, "hostile").outputHandler();
                    slots.setStackInSlot(0, new ItemStack(Items.DIAMOND, slots.getSlotLimit(0) - 10));
                    for (int slot = 1; slot < slots.getSlots(); slot++) {
                        slots.setStackInSlot(slot, new ItemStack(Items.GUNPOWDER, slots.getSlotLimit(slot)));
                    }
                })
                .thenIdle(ONE_ARC)
                .thenExecute(() -> {
                    NeoForge.EVENT_BUS.unregister(listener);
                    var slots = pylon(helper).outputHandler();
                    helper.assertTrue(!prey[0].isAlive(), "the rig: the creeper died");
                    helper.assertValueEqual(slots.getStackInSlot(0).getCount(), slots.getSlotLimit(0), "the diamonds in the slot that had room for 10");
                    helper.assertValueEqual(lying(helper, Items.DIAMOND), 54, "the diamonds that lie there, of 64 of which 10 went in");
                })
                .thenSucceed();
    }

    /** One arc: ten to the nearest, and a fifth less with every jump, on to the nearest it has not struck. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void anArcJumpsFromMobToMobAndWeakens(GameTestHelper helper) {
        List<Mob> row = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    row.add(WorldMachineRigs.creeper(helper, FOOT.offset(1, 0, 0), true));
                    row.add(WorldMachineRigs.creeper(helper, FOOT.offset(2, 0, 0), true));
                    row.add(WorldMachineRigs.creeper(helper, FOOT.offset(2, 0, 2), true));
                    stand(helper, "hostile");
                })
                .thenIdle(ONE_ARC)
                .thenExecute(() -> {
                    assertHealth(helper, row.get(0), 10, "the nearest creeper");
                    assertHealth(helper, row.get(1), 8, "the second creeper");
                    assertHealth(helper, row.get(2), 6.4, "the third creeper");
                    helper.assertValueEqual(pylon(helper).energyStorage().capacity() - 2_000L >= pylon(helper).energyStorage().stored(), true,
                            "an arc takes 2,000 FE");
                })
                .thenSucceed();
    }

    /** A mob that walks in is struck within two seconds, by a pylon that stood idle. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void whoeverWalksInIsStruck(GameTestHelper helper) {
        Mob[] late = new Mob[1];
        helper.startSequence()
                .thenExecute(() -> stand(helper, "hostile"))
                .thenIdle(50)
                .thenExecute(() -> {
                    WorldMachineRigs.assertHalt(helper, pylon(helper), Halt.NO_TARGET, "with nobody there");
                    late[0] = WorldMachineRigs.creeper(helper, FOOT.offset(2, 0, 0), true);
                })
                .thenIdle(45)
                .thenExecute(() -> helper.assertTrue(late[0].getHealth() < late[0].getMaxHealth(), "the creeper that came was not struck"))
                .thenSucceed();
    }

    /**
     * A mob an arc did not kill has nobody to go for, and neither do those it calls. The arc was the
     * placer's stand-in's, who stood at the ball: whatever survived walked up to the pylon and brought
     * its kind along, and piglins held it against the placer. A pylon must not attract mobs.
     */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void nobodyItStrikesGoesForIt(GameTestHelper helper) {
        List<Mob> struck = new ArrayList<>();
        Mob[] called = new Mob[1];
        helper.startSequence()
                .thenExecute(() -> {
                    struck.add(awake(helper, EntityType.HUSK, FOOT.offset(-2, 0, -2)));
                    struck.add(awake(helper, EntityType.ZOMBIFIED_PIGLIN, FOOT.offset(2, 0, -2)));
                    Piglin piglin = awake(helper, EntityType.PIGLIN, FOOT.offset(-2, 0, 2));
                    piglin.setImmuneToZombification(true);
                    struck.add(piglin);
                    struck.add(awake(helper, EntityType.WARDEN, FOOT.offset(2, 0, 2)));
                    called[0] = awake(helper, EntityType.ZOMBIFIED_PIGLIN, FOOT.offset(4, 0, 0));
                    stand(helper, "all");
                })
                .thenIdle(ONE_ARC)
                .thenExecuteFor(40, () -> {
                    struck.forEach(mob -> assertGoesForNobody(helper, mob));
                    assertGoesForNobody(helper, called[0]);
                })
                .thenExecute(() -> struck.forEach(mob ->
                        helper.assertTrue(mob.getHealth() < mob.getMaxHealth(), mob.getType() + " was struck")))
                .thenSucceed();
    }

    /** A mob with its wits about it that cannot walk off. */
    private static <M extends Mob> M awake(GameTestHelper helper, EntityType<M> type, BlockPos at) {
        M mob = WorldMachineRigs.still(helper, type, at, true);
        mob.setNoAi(false);
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        return mob;
    }

    private static void assertGoesForNobody(GameTestHelper helper, Mob mob) {
        String who = mob.getType() + " that an arc struck, or that was called,";
        helper.assertTrue(!(mob.getTarget() instanceof FakePlayer), who + " goes for the pylon");
        helper.assertTrue(!(mob.getLastHurtByMob() instanceof FakePlayer), who + " holds it against the pylon");
        helper.assertTrue(mob.getBrain().getMemoryInternal(MemoryModuleType.ANGRY_AT) == null
                || mob.getBrain().getMemoryInternal(MemoryModuleType.ANGRY_AT).isEmpty(), who + " is angry with the placer");
    }

    // ------------------------------------------------------------------ what it keeps

    /** What the dead leave goes into its slots and its tank and none of it onto the ground: a creeper is five points, a hundred mB. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void whatTheDeadLeaveIsInItsSlotsAndItsTank(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    helmeted(helper, FOOT.offset(1, 0, 0));
                    stand(helper, "hostile");
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertValueEqual(helper.getEntities(EntityType.CREEPER, FOOT, 6).size(), 0, "the creepers left alive");
                    helper.assertValueEqual(WorldMachineRigs.count(pylon(helper).outputHandler(), Items.DIAMOND_HELMET), 1, "the helmets it got");
                    helper.assertTrue(FluidStack.matches(pylon(helper).tank().getFluid(), experience(100)),
                            "its tank holds " + pylon(helper).tank().getFluid());
                    WorldMachineRigs.assertNothingLies(helper, FOOT, 6, "a creeper struck down");
                    helper.assertValueEqual(Plot.all(helper, ExperienceOrb.class).size(), 0, "the orbs on the ground");
                })
                .thenSucceed();
    }

    /** A creeper in a helmet that it drops for certain, and that adds nothing to its experience. */
    private static Mob helmeted(GameTestHelper helper, BlockPos at) {
        Mob creeper = WorldMachineRigs.creeper(helper, at, false);
        creeper.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        creeper.setDropChance(EquipmentSlot.HEAD, 2.0F);
        return creeper;
    }

    /**
     * Full slots: what the first leaves lies on the ground and the next mob is let be, from the next
     * tick on, or a fitted pylon would cover the floor before it looked down; with room it picks that
     * up and goes on.
     */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void withFullSlotsItStrikesNobodyAndGoesOnOnceThereIsRoom(GameTestHelper helper) {
        Mob[] next = new Mob[1];
        helper.startSequence()
                .thenExecute(() -> {
                    // Next to it, not at the area's edge: what falls rolls most of a block.
                    helmeted(helper, FOOT.offset(1, 0, 0));
                    ArcPylonBlockEntity pylon = stand(helper, "hostile");
                    EnergyBalanceTests.fit(pylon, true);
                    WorldMachineRigs.power(pylon);
                    EnergyBalanceTests.fill(pylon.outputHandler(), Items.DIRT);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(helper.getEntities(EntityType.CREEPER, FOOT, 6).size(), 0,
                        "the rig: the creepers left alive"))
                .thenExecute(() -> {
                    helper.assertTrue(Plot.all(helper, ItemEntity.class).stream()
                            .anyMatch(lying -> lying.getItem().is(Items.DIAMOND_HELMET)), "its helmet lies on the ground");
                    next[0] = WorldMachineRigs.creeper(helper, FOOT.offset(-2, 0, 0), true);
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    assertHealth(helper, next[0], 0, "a creeper beside a pylon with full slots");
                    WorldMachineRigs.assertHalt(helper, pylon(helper), Halt.NO_ROOM, "with full slots");
                    helper.assertTrue(Plot.all(helper, ItemEntity.class).stream().anyMatch(lying ->
                            lying.getItem().is(Items.DIAMOND_HELMET) && pylon(helper).box().isInside(lying.blockPosition())),
                            "the rig: the helmet rolled out of the area");
                    WorldMachineRigs.power(pylon(helper));
                    EnergyBalanceTests.empty(pylon(helper).outputHandler());
                })
                .thenIdle(50)
                .thenExecute(() -> {
                    helper.assertValueEqual(WorldMachineRigs.count(pylon(helper).outputHandler(), Items.DIAMOND_HELMET), 1, "the helmets it got");
                    helper.assertTrue(next[0].getHealth() < next[0].getMaxHealth(), "with room again it strikes");
                })
                .thenSucceed();
    }

    /** A full tank is no reason to let a mob live: the experience is left as orbs. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void withAFullTankTheExperienceLiesThereAndItGoesOn(GameTestHelper helper) {
        Mob[] tough = new Mob[1];
        helper.startSequence()
                .thenExecute(() -> {
                    helmeted(helper, FOOT.offset(2, 0, 0));
                    tough[0] = WorldMachineRigs.creeper(helper, FOOT.offset(-2, 0, 0), true);
                    stand(helper, "hostile").tank().fill(experience(Integer.MAX_VALUE), IFluidHandler.FluidAction.EXECUTE);
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    helper.assertValueEqual(helper.getEntities(EntityType.CREEPER, FOOT, 6).size(), 1, "the creepers left alive");
                    helper.assertTrue(!Plot.all(helper, ExperienceOrb.class).isEmpty(), "the experience is nowhere");
                    helper.assertTrue(tough[0].getMaxHealth() - tough[0].getHealth() >= 30, "it went on striking: "
                            + (tough[0].getMaxHealth() - tough[0].getHealth()) + " health in five seconds");
                })
                .thenSucceed();
    }

    /** A click on the tank with an empty hand is a drink: fifty points out of a thousand mB, and none of it twice. */
    @GameTest(template = ARENA)
    public static void aClickOnItsTankGivesTheExperience(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        stand(helper, "hostile").tank().fill(experience(1_010), IFluidHandler.FluidAction.EXECUTE);
        LogicPadTests.rightClick(helper, player, BALL, false);
        if (!(player.containerMenu instanceof ArcPylonMenu window)) {
            helper.fail("a click on the ball opened " + player.containerMenu);
            return;
        }
        helper.assertTrue(window.clickMenuButton(player, MachineMenu.BUTTON_TANK), "the tank takes the click");
        helper.assertValueEqual(player.totalExperience, 50, "the points the player got");
        helper.assertValueEqual(pylon(helper).tank().getFluidAmount(), 10, "the mB left, less than a point");
        window.clickMenuButton(player, MachineMenu.BUTTON_TANK);
        helper.assertValueEqual(player.totalExperience, 50, "the points after another click on less than a point");
        helper.succeed();
    }

    /** The same click with a bucket on the cursor fills the bucket, as on every tank, and is no drink. */
    @GameTest(template = ARENA)
    public static void aClickOnItsTankWithABucketFillsTheBucket(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        stand(helper, "hostile").tank().fill(experience(1_010), IFluidHandler.FluidAction.EXECUTE);
        LogicPadTests.rightClick(helper, player, BALL, false);
        if (!(player.containerMenu instanceof ArcPylonMenu window)) {
            helper.fail("a click on the ball opened " + player.containerMenu);
            return;
        }
        window.setCarried(new ItemStack(Items.BUCKET));
        window.clickMenuButton(player, MachineMenu.BUTTON_TANK);
        helper.assertValueEqual(player.totalExperience, 0, "the points the player got with a bucket on the cursor");
        helper.assertTrue(!window.getCarried().isEmpty() && !window.getCarried().is(Items.BUCKET), "the bucket on the cursor is full, and it is "
                + window.getCarried());
        helper.assertValueEqual(pylon(helper).tank().getFluidAmount(), 10, "the mB left in the tank");
        helper.succeed();
    }

    // ------------------------------------------------------------------ whom it asks

    /** A mob its placer may not hit is not struck; the claim is asked once and not every second. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void itStrikesNobodyItsPlacerMayNotHit(GameTestHelper helper) {
        int[] asked = new int[1];
        Mob[] guarded = new Mob[1];
        List<Runnable> over = new ArrayList<>();
        helper.startSequence()
                .thenExecute(() -> {
                    ServerPlayer placer = LogicPadTests.testPlayer(helper, "pylon-claim");
                    guarded[0] = WorldMachineRigs.creeper(helper, FOOT.offset(2, 0, 0), true);
                    WorldMachineRigs.placedBy(helper, placer, ModBlocks.ARC_PYLON.get(), FLOOR, ArcPylonBlockEntity.class);
                    Consumer<AttackEntityEvent> listener = event -> {
                        if (event.getTarget() == guarded[0] && event.getEntity().getUUID().equals(placer.getUUID())) {
                            asked[0]++;
                            event.setCanceled(true);
                        }
                    };
                    NeoForge.EVENT_BUS.addListener(AttackEntityEvent.class, listener);
                    over.add(() -> NeoForge.EVENT_BUS.unregister(listener));
                })
                .thenIdle(80)
                .thenExecute(() -> {
                    over.forEach(Runnable::run);
                    assertHealth(helper, guarded[0], 0, "a creeper in somebody's claim");
                    helper.assertValueEqual(asked[0], 1, "how often the claim was asked");
                    WorldMachineRigs.assertHalt(helper, pylon(helper), Halt.CLAIMED, "with nobody it may strike");
                })
                .thenSucceed();
    }

    /**
     * Neither a player its placer may not hit, nor one who stands where no player may hurt another:
     * claims mods ask for the first as the blow is struck and for the second as the damage comes in,
     * by the player it names (FTB Chunks does, {@link FtbChunksClaimTests}). Each is asked for once.
     * One nobody guards is struck, and nothing of theirs is sent after a player who is not there.
     */
    @GameTest(template = ARENA, batch = "pylonClaims", timeoutTicks = 300)
    public static void aClaimGuardsAPlayerByTheBlowAndByTheDamage(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        boolean pvp = server.isPvpAllowed();
        ServerPlayer placer = LogicPadTests.testPlayer(helper, "pylon-guards");
        List<Player> guarded = List.of(stands(helper, GameType.SURVIVAL, FOOT.offset(2, 0, 0)), stands(helper, GameType.SURVIVAL, FOOT.offset(-2, 0, 0)));
        Player open = stands(helper, GameType.SURVIVAL, FOOT.offset(0, 0, 2));
        List<String> asked = new ArrayList<>();
        Consumer<AttackEntityEvent> blow = event -> {
            if (event.getTarget() == guarded.getFirst() && event.getEntity().getUUID().equals(placer.getUUID())) {
                asked.add("blow");
                event.setCanceled(true);
            }
        };
        Consumer<LivingIncomingDamageEvent> damage = event -> {
            if (event.getEntity() == guarded.getLast() && event.getSource().getEntity() instanceof Player by
                    && by.distanceToSqr(helper.absoluteVec(BALL.getCenter())) < 4) {
                asked.add("damage");
                event.setCanceled(true);
            }
        };
        helper.startSequence()
                .thenExecute(() -> {
                    server.setPvpAllowed(true);
                    NeoForge.EVENT_BUS.addListener(AttackEntityEvent.class, blow);
                    NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class, damage);
                    guarded.forEach(helper.getLevel()::addFreshEntity);
                    helper.getLevel().addFreshEntity(open);
                    WorldMachineRigs.placedBy(helper, placer, ModBlocks.ARC_PYLON.get(), FLOOR, ArcPylonBlockEntity.class);
                    WorldMachineRigs.setMode(pylon(helper), "players");
                })
                .thenIdle(ONE_ARC)
                .thenExecute(() -> {
                    assertStruck(helper, open, true, "a player nobody guards");
                    helper.assertTrue(open.getLastHurtByMob() == null, "their wolves go for " + open.getLastHurtByMob());
                    open.discard();
                    WorldMachineRigs.power(pylon(helper));
                })
                .thenIdle(2 * ONE_ARC)
                .thenExecute(() -> {
                    server.setPvpAllowed(pvp);
                    NeoForge.EVENT_BUS.unregister(blow);
                    NeoForge.EVENT_BUS.unregister(damage);
                    assertStruck(helper, guarded.getFirst(), false, "a player its placer may not hit");
                    assertStruck(helper, guarded.getLast(), false, "a player where no player may hurt another");
                    helper.assertValueEqual(asked.stream().sorted().toList(), List.of("blow", "damage"), "what the claims were asked");
                    WorldMachineRigs.assertHalt(helper, pylon(helper), Halt.CLAIMED, "with nobody left it may strike");
                    guarded.forEach(LivingEntity::discard);
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ two blocks, one machine

    /** The pylon is two blocks high: one click sets both halves, and under a block it sets none. */
    @GameTest(template = ARENA)
    public static void onePlacesBothHalvesOrNone(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, ModBlocks.ARC_PYLON.toStack());
        helper.setBlock(BALL, Blocks.STONE);
        LogicPadTests.rightClick(helper, player, FLOOR, false);
        helper.assertBlockPresent(Blocks.AIR, FOOT);
        helper.assertBlockPresent(Blocks.STONE, BALL);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "the pylons in the hand after a click that set none");
        helper.setBlock(BALL, Blocks.AIR);
        LogicPadTests.rightClick(helper, player, FLOOR, false);
        assertStands(helper);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 0, "the pylons in the hand after a click that set one");
        helper.succeed();
    }

    private static void assertStands(GameTestHelper helper) {
        for (BlockPos half : List.of(FOOT, BALL)) {
            helper.assertBlockPresent(ModBlocks.ARC_PYLON.get(), half);
            helper.assertBlockProperty(half, ArcPylonBlock.HALF, half.equals(FOOT) ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
        }
        helper.assertValueEqual(helper.getBlockState(BALL).getValue(MachineBlock.FACING),
                helper.getBlockState(FOOT).getValue(MachineBlock.FACING), "the way its upper half looks");
    }

    /** Broken at either half: both go, one item and what was in it lie there; in creative no item, and still what was in it. */
    @GameTest(template = ARENA)
    public static void brokenAtEitherHalfItIsGoneAndGivesOneItem(GameTestHelper helper) {
        for (BlockPos half : List.of(FOOT, BALL)) {
            for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
                String how = "broken at " + (half.equals(FOOT) ? "the foot" : "the ball") + " in " + mode.getName();
                ServerPlayer player = LogicPadTests.testPlayer(helper);
                player.setGameMode(mode);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
                stand(helper, "hostile");
                putInto(helper, new ItemStack(Items.GUNPOWDER, 5));
                player.gameMode.destroyBlock(helper.absolutePos(half));
                helper.assertBlockPresent(Blocks.AIR, FOOT);
                helper.assertBlockPresent(Blocks.AIR, BALL);
                helper.assertValueEqual(lying(helper, ModBlocks.ARC_PYLON.asItem()), mode == GameType.CREATIVE ? 0 : 1, "the pylons that lie there, " + how);
                helper.assertValueEqual(lying(helper, Items.GUNPOWDER), 5, "the gunpowder that lies there, " + how);
                helper.getEntities(EntityType.ITEM, FOOT, 4).forEach(ItemEntity::discard);
            }
        }
        helper.succeed();
    }

    /** The same with a bare hand, which gets no pylon: neither half stays, and what was in it lies there. */
    @GameTest(template = ARENA)
    public static void brokenByABareHandNeitherHalfStays(GameTestHelper helper) {
        for (BlockPos half : List.of(FOOT, BALL)) {
            String how = ", broken at " + (half.equals(FOOT) ? "the foot" : "the ball") + " by a bare hand";
            ServerPlayer player = LogicPadTests.testPlayer(helper);
            player.setGameMode(GameType.SURVIVAL);
            stand(helper, "hostile");
            putInto(helper, new ItemStack(Items.GUNPOWDER, 5));
            player.gameMode.destroyBlock(helper.absolutePos(half));
            helper.assertValueEqual(helper.getBlockState(FOOT).getBlock(), Blocks.AIR, "what stands at the foot" + how);
            helper.assertValueEqual(helper.getBlockState(BALL).getBlock(), Blocks.AIR, "what stands at the ball" + how);
            helper.assertValueEqual(lying(helper, ModBlocks.ARC_PYLON.asItem()), 0, "the pylons that lie there" + how);
            helper.assertValueEqual(lying(helper, Items.GUNPOWDER), 5, "the gunpowder that lies there" + how);
            helper.getEntities(EntityType.ITEM, FOOT, 4).forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    private static void putInto(GameTestHelper helper, ItemStack stack) {
        ((net.neoforged.neoforge.items.IItemHandlerModifiable) pylon(helper).outputHandler()).setStackInSlot(0, stack);
    }

    private static int lying(GameTestHelper helper, Item item) {
        return helper.getEntities(EntityType.ITEM, FOOT, 4).stream().map(ItemEntity::getItem)
                .filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    /** Every item of ours that is used on a machine, used on the ball: it reaches the machine in the foot. */
    @GameTest(template = ARENA)
    public static void everyToolReachesThePylonThroughItsBall(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        ArcPylonBlockEntity pylon = stand(helper, "all");
        use(helper, player, ModItems.SPEED_UPGRADE.toStack(), true);
        helper.assertValueEqual(pylon.upgradeInventory().getStackInSlot(UpgradeType.SPEED.ordinal()).getCount(), 1, "the speed upgrades in it");
        use(helper, player, ModItems.IRON_TIER_UPGRADE.toStack(), true);
        helper.assertTrue(pylon.tierSlot().getStackInSlot(0).is(ModItems.IRON_TIER_UPGRADE.get()), "a tier upgrade goes in");

        ItemStack card = ModItems.CONFIG_CARD.toStack();
        use(helper, player, card, true);
        WorldMachineRigs.setMode(pylon, "hostile");
        use(helper, player, card, false);
        MachineCardTests.setUpThisOne(helper, player);
        helper.assertValueEqual(pylon.mode(), ArcPylonBlockEntity.ALL, "the mode off the card that copied it");

        putInto(helper, new ItemStack(Items.GUNPOWDER, 5));
        use(helper, player, ModItems.FILTER.toStack(), true);
        helper.assertValueEqual(FilterItem.contents(player.getMainHandItem()).size(), 1, "the entries a Filter took from it");

        use(helper, player, ModItems.LIQUID_EXPERIENCE_BUCKET.toStack(), false);
        helper.assertTrue(player.getMainHandItem().is(Items.BUCKET) && pylon.tank().getFluidAmount() == 1_000,
                "a bucket emptied on it leaves " + pylon.tank().getFluid() + " and " + player.getMainHandItem());

        Direction front = helper.getBlockState(FOOT).getValue(MachineBlock.FACING);
        use(helper, player, ModItems.WRENCH.toStack(), false);
        assertStands(helper);
        helper.assertTrue(helper.getBlockState(FOOT).getValue(MachineBlock.FACING) != front, "a wrench turns it");

        use(helper, player, ItemStack.EMPTY, false);
        helper.assertTrue(player.containerMenu instanceof ArcPylonMenu, "an empty hand opened " + player.containerMenu);
        player.closeContainer();

        use(helper, player, ModItems.WRENCH.toStack(), true);
        helper.assertBlockPresent(Blocks.AIR, FOOT);
        helper.assertBlockPresent(Blocks.AIR, BALL);
        helper.assertTrue(player.getInventory().contains(stack -> stack.is(ModBlocks.ARC_PYLON.asItem())), "a wrench hands it over");
        helper.succeed();
    }

    private static void use(GameTestHelper helper, ServerPlayer player, ItemStack held, boolean crouching) {
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        LogicPadTests.rightClick(helper, player, BALL, crouching);
    }

    /** A tank that holds more than its size, an upgrade out of it, made hundreds of points out of every mob. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aTankOverItsSizeMakesNoExperience(GameTestHelper helper) {
        helper.startSequence()
                .thenExecute(() -> {
                    helmeted(helper, FOOT.offset(2, 0, 0));
                    var tank = stand(helper, "hostile").tank();
                    tank.setFluid(experience(2 * tank.getCapacity()));
                })
                .thenWaitUntil(() -> helper.assertValueEqual(helper.getEntities(EntityType.CREEPER, FOOT, 6).size(), 0, "the rig: the creepers left alive"))
                .thenExecute(() -> {
                    int points = Plot.all(helper, ExperienceOrb.class).stream().mapToInt(ExperienceOrb::getValue).sum();
                    helper.assertTrue(points > 0 && points <= 5, "a creeper is worth 5 points, and " + points + " lie on the ground");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ mobs as other mods make them (2026-12-26)

    /**
     * Dies for two seconds and drops what it has at the end of them, as the large mobs of other mods do;
     * and as it is struck dead a slime ball pops out of it that is among no drops.
     */
    private static final class SlowToDie extends Creeper {
        private SlowToDie(ServerLevel level) {
            super(EntityType.CREEPER, level);
        }

        @Override
        public void die(DamageSource cause) {
            spawnAtLocation(Items.SLIME_BALL);
        }

        @Override
        protected void tickDeath() {
            if (++deathTime == 40 && level() instanceof ServerLevel server) {
                dropAllDeathLoot(server, server.damageSources().generic());
                remove(RemovalReason.KILLED);
            }
        }
    }

    private static SlowToDie slowToDie(GameTestHelper helper, BlockPos at) {
        SlowToDie mob = new SlowToDie(helper.getLevel());
        mob.setNoAi(true);
        mob.moveTo(helper.absoluteVec(Vec3.atBottomCenterOf(at)));
        mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        mob.setDropChance(EquipmentSlot.HEAD, 2.0F);
        helper.getLevel().addFreshEntity(mob);
        return mob;
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void whatASlowDeathLeavesIsItsTooAndWhatPopsOutOfIt(GameTestHelper helper) {
        SlowToDie[] mob = new SlowToDie[1];
        helper.startSequence()
                .thenExecute(() -> {
                    mob[0] = slowToDie(helper, FOOT.offset(1, 0, 0));
                    stand(helper, "hostile");
                })
                .thenWaitUntil(() -> helper.assertTrue(!mob[0].isAlive(), "the rig: it lives"))
                .thenExecute(() -> {
                    helper.assertTrue(!mob[0].isRemoved(), "the rig: it is still falling over");
                    helper.assertValueEqual(WorldMachineRigs.count(pylon(helper).outputHandler(), Items.SLIME_BALL), 1, "the slime balls that popped out");
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertTrue(mob[0].isRemoved(), "the rig: it is gone");
                    helper.assertValueEqual(WorldMachineRigs.count(pylon(helper).outputHandler(), Items.DIAMOND_HELMET), 1, "the helmets it got");
                    helper.assertTrue(FluidStack.matches(pylon(helper).tank().getFluid(), experience(100)),
                            "its tank holds " + pylon(helper).tank().getFluid());
                    WorldMachineRigs.assertNothingLies(helper, FOOT, 6, "a slow death");
                })
                .thenSucceed();
    }

    /** One that a player struck while it was dying of an arc is the player's, and so is one that dies of something else. */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void aSlowDeathAPlayerHadAHandInIsThePlayers(GameTestHelper helper) {
        SlowToDie[] mob = new SlowToDie[1];
        helper.startSequence()
                .thenExecute(() -> {
                    mob[0] = slowToDie(helper, FOOT.offset(1, 0, 0));
                    stand(helper, "hostile");
                })
                .thenWaitUntil(() -> helper.assertTrue(!mob[0].isAlive(), "the rig: it lives"))
                .thenExecute(() -> {
                    mob[0].lastHurtByPlayer = LogicPadTests.testPlayer(helper, "pylon-helper");
                    mob[0].lastHurtByPlayerTime = 100;
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertTrue(mob[0].isRemoved(), "the rig: it is gone");
                    helper.assertValueEqual(WorldMachineRigs.count(pylon(helper).outputHandler(), Items.DIAMOND_HELMET), 0, "the helmets it got");
                    helper.assertValueEqual(lying(helper, Items.DIAMOND_HELMET), 1, "the helmets on the ground");
                })
                .thenSucceed();
    }

    /**
     * A mob behind its shield, which nothing hurts, stood nearest and was struck for ever and paid for
     * each time. Now the arcs go to the others, it costs nothing while nobody else is there, and it
     * is struck again once its shield is down.
     */
    @GameTest(template = ARENA, timeoutTicks = 500)
    public static void aMobThatNothingHurtsDoesNotKeepItBusy(GameTestHelper helper) {
        nothingHurts(helper, false);
    }

    /** One that takes the blow and loses nothing by it, as with Resistance V, answers that it was hurt. */
    @GameTest(template = ARENA, timeoutTicks = 500)
    public static void aMobThatResistsAllOfItDoesNotKeepItBusy(GameTestHelper helper) {
        nothingHurts(helper, true);
    }

    private static void nothingHurts(GameTestHelper helper, boolean resists) {
        Mob[] mobs = new Mob[2];
        int[] blows = new int[1];
        boolean[] shield = {true};
        long[] before = new long[1];
        Consumer<LivingIncomingDamageEvent> listener = event -> {
            if (event.getEntity() == mobs[0]) {
                blows[0]++;
                if (shield[0] && !resists) {
                    event.setCanceled(true);
                }
            }
        };
        Consumer<LivingDamageEvent.Pre> resisting = event -> {
            if (event.getEntity() == mobs[0] && shield[0] && resists) {
                event.setNewDamage(0);
            }
        };
        helper.startSequence()
                .thenExecute(() -> {
                    NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class, listener);
                    NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Pre.class, resisting);
                    mobs[0] = WorldMachineRigs.creeper(helper, FOOT.offset(1, 0, 0), true);
                    stand(helper, "hostile");
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertValueEqual(blows[0], 1, "blows at a mob that nothing hurts, in two seconds");
                    WorldMachineRigs.assertHalt(helper, pylon(helper), Halt.NO_TARGET, "beside a mob that nothing hurts");
                    before[0] = pylon(helper).energyStorage().stored();
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    helper.assertValueEqual(pylon(helper).energyStorage().stored(), before[0], "its energy, with nobody to strike");
                    mobs[1] = WorldMachineRigs.creeper(helper, FOOT.offset(-2, 0, 0), true);
                })
                // An idle pylon looks round once a second, and charges for another.
                .thenIdle(20 + ONE_ARC)
                .thenExecute(() -> {
                    helper.assertTrue(mobs[1].getHealth() < mobs[1].getMaxHealth(), "the other one is not struck");
                    shield[0] = false;
                })
                .thenIdle(120)
                .thenExecute(() -> {
                    NeoForge.EVENT_BUS.unregister(listener);
                    NeoForge.EVENT_BUS.unregister(resisting);
                    helper.assertTrue(mobs[0].getHealth() < mobs[0].getMaxHealth(), "with its shield down it is not struck");
                })
                .thenSucceed();
    }
}
