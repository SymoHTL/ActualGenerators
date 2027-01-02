package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.gear.ArcSuit;
import dev.symo.actualgenerators.item.gear.ArcSuitItem;
import dev.symo.actualgenerators.item.gear.Gait;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.item.gear.GearModules;
import dev.symo.actualgenerators.item.gear.GearPower;
import dev.symo.actualgenerators.menu.GearMenu;
import dev.symo.actualgenerators.network.Costly;
import dev.symo.actualgenerators.network.OpenGearPayload;
import dev.symo.actualgenerators.registry.ModDataComponents;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.WitherSkull;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.handling.ServerPayloadContext;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

import static dev.symo.actualgenerators.gametest.GearRigs.DARMSTADTIUM;
import static dev.symo.actualgenerators.gametest.GearRigs.LEAD;
import static dev.symo.actualgenerators.gametest.GearRigs.crystal;
import static dev.symo.actualgenerators.gametest.GearRigs.fitted;
import static dev.symo.actualgenerators.gametest.GearRigs.full;
import static dev.symo.actualgenerators.gametest.GearRigs.module;

/** The Arc Suit: what it gives with which crystal, what it is paid for, and what each module does. */
@GameTestHolder(ActualGenerators.MODID)
@PrefixGameTestTemplate(false)
public final class ArcSuitTests {
    private static final String EMPTY = "empty";
    private static final String ARENA = "arena";
    /** The suit's pass runs once a second. */
    private static final int A_PASS = 21;
    private static final int FOR_A_DAMAGE = 5_000;

    private ArcSuitTests() {
    }

    /** All four pieces with every module in them, and this crystal, or none, in the chestplate. */
    static ServerPlayer wearing(GameTestHelper helper, ItemStack crystal, GearModule... modules) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setPos(helper.absoluteVec(new Vec3(1.5, 2, 1.5)));
        for (var piece : ModItems.arcSuit()) {
            ItemStack stack = piece.toStack();
            for (GearModule module : modules) {
                if (piece.get().modules().contains(module)) {
                    fitted(stack, module(module));
                }
            }
            if (piece.get().takesCrystal() && !crystal.isEmpty()) {
                fitted(stack, crystal);
            }
            player.setItemSlot(piece.get().getEquipmentSlot(), stack);
        }
        // A player who has just come into the world takes no damage for three seconds.
        for (int tick = 0; tick < 61; tick++) {
            player.tick();
        }
        player.doTick();
        return player;
    }

    static ItemStack chest(ServerPlayer player) {
        return player.getItemBySlot(EquipmentSlot.CHEST);
    }

    static double value(ServerPlayer player, Holder<Attribute> attribute) {
        return Math.round(player.getAttributeValue(attribute) * 1_000) / 1_000.0;
    }

    /** By the crystal in the worn chestplate, and leather when there is none or it is spent (design section 11). */
    @GameTest(template = EMPTY)
    public static void theSuitIsAsGoodAsTheCrystalInItsChestplate(GameTestHelper helper) {
        double[] armour = {15, 20, 20, 20, 24};
        double[] toughness = {0, 8, 10, 12, 16};
        double[] standsFirm = {0, 0, 0.2, 0.4, 0.6};
        for (int grade = 0; grade < armour.length; grade++) {
            ServerPlayer player = wearing(helper, full(grade));
            helper.assertValueEqual(value(player, Attributes.ARMOR), armour[grade], "armour at grade " + grade);
            helper.assertValueEqual(value(player, Attributes.ARMOR_TOUGHNESS), toughness[grade], "toughness at grade " + grade);
            helper.assertValueEqual(value(player, Attributes.KNOCKBACK_RESISTANCE), standsFirm[grade], "how firm it stands at grade " + grade);
        }
        for (ItemStack nothing : new ItemStack[] {ItemStack.EMPTY, crystal(DARMSTADTIUM, 0)}) {
            ServerPlayer player = wearing(helper, nothing);
            helper.assertValueEqual(value(player, Attributes.ARMOR), 7.0, "armour with " + nothing + " in it, as leather has");
            helper.assertValueEqual(value(player, Attributes.ARMOR_TOUGHNESS), 0.0, "toughness with " + nothing + " in it");
        }

        // Half of it on is half of it, and off is off.
        ServerPlayer player = wearing(helper, full(DARMSTADTIUM));
        ItemStack boots = player.getItemBySlot(EquipmentSlot.FEET);
        player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        player.doTick();
        helper.assertValueEqual(value(player, Attributes.ARMOR), 20.4, "armour without the boots");
        helper.assertValueEqual(value(player, Attributes.ARMOR_TOUGHNESS), 12.0, "toughness without the boots");
        ItemStack chestplate = chest(player);
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        player.setItemSlot(EquipmentSlot.FEET, boots);
        player.doTick();
        helper.assertValueEqual(value(player, Attributes.ARMOR), 4.0, "armour of helmet, leggings and boots with no chestplate to feed them");
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
        player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        player.doTick();
        helper.assertValueEqual(value(player, Attributes.ARMOR), 0.0, "armour with nothing on");
        helper.assertValueEqual(value(player, Attributes.ARMOR_TOUGHNESS), 0.0, "toughness with nothing on");
        player.getInventory().setItem(3, chestplate);
        player.doTick();
        helper.assertValueEqual(value(player, Attributes.ARMOR), 0.0, "armour with the chestplate in the bag");
        helper.succeed();
    }

    /** A hit is paid for by what the suit took off it, and one that finds it empty finds leather. */
    @GameTest(template = EMPTY)
    public static void aHitIsPaidForByWhatTheSuitTookOffIt(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, full(LEAD));
        long before = GearPower.energy(chest(player));
        // Fifteen armour and no toughness against ten: 15 - 10 / 2 = 10 twenty-fifths of it, four. Of the six left, two fifths.
        player.hurt(player.damageSources().cactus(), 10);
        helper.assertValueEqual(player.getHealth(), 16.4F, "health after ten damage, 6.4 of them the suit's");
        helper.assertValueEqual(before - GearPower.energy(chest(player)), 32_000L, "FE for the 6.4");

        // With less than that left it still takes this one, and is leather for the next.
        player = wearing(helper, crystal(LEAD, FOR_A_DAMAGE));
        player.hurt(player.damageSources().cactus(), 10);
        helper.assertValueEqual(player.getHealth(), 14.0F, "health after ten damage with charge for one of the four its armour takes");
        helper.assertValueEqual(GearPower.energy(chest(player)), 0L, "FE left");
        helper.assertTrue(LogicPadTests.heard(player).contains("message.actualgenerators.gear.empty"), "the player is told: " + LogicPadTests.heard(player));
        player.doTick();
        helper.assertValueEqual(value(player, Attributes.ARMOR), 7.0, "armour of an empty suit");

        // Magic asks no armour, and the suit takes as much of it as there is charge for.
        player = wearing(helper, crystal(LEAD, FOR_A_DAMAGE));
        player.hurt(player.damageSources().magic(), 10);
        helper.assertValueEqual(player.getHealth(), 11.0F, "health after ten magic damage with charge for one of the suit's four");
        helper.assertValueEqual(GearPower.energy(chest(player)), 0L, "FE left");

        // The void and /kill are not damage it knows.
        player = wearing(helper, full(DARMSTADTIUM));
        player.hurt(player.damageSources().genericKill(), 10);
        helper.assertValueEqual(player.getHealth(), 10.0F, "health after ten of what /kill does");
        player.invulnerableTime = 0;
        player.hurt(player.damageSources().fellOutOfWorld(), 4);
        helper.assertValueEqual(player.getHealth(), 6.0F, "health after four of the void's");

        // A piece takes its part of it: a chestplate alone 40 of 100.
        player = wearing(helper, full(DARMSTADTIUM));
        for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
            player.setItemSlot(slot, ItemStack.EMPTY);
        }
        player.doTick();
        player.hurt(player.damageSources().magic(), 10);
        helper.assertValueEqual(player.getHealth(), 13.8F, "health after ten magic damage in the chestplate alone, 40 of the 95 %");
        helper.succeed();
    }

    /** Some mods deal endless damage to be sure. The suit has no share to take of that: the blow kills, and the server goes on. */
    @GameTest(template = EMPTY)
    public static void anEndlessBlowKills(GameTestHelper helper) {
        for (float amount : new float[] {Float.POSITIVE_INFINITY, Float.MAX_VALUE}) {
            for (boolean magic : new boolean[] {false, true}) {
                String blow = amount + (magic ? " of magic" : " of a cactus");
                ServerPlayer player = wearing(helper, full(DARMSTADTIUM));
                try {
                    player.hurt(magic ? player.damageSources().magic() : player.damageSources().cactus(), amount);
                } catch (IllegalArgumentException stopped) {
                    throw new GameTestAssertException("a blow of " + blow + " throws in the server's tick: " + stopped.getMessage());
                }
                helper.assertTrue(player.isDeadOrDying(), "a blow of " + blow + " leaves its wearer at " + player.getHealth() + " health");
            }
        }
        helper.succeed();
    }

    /** With nothing left in the chestplate's crystal the other pieces are fed by nothing, and their windows say so. */
    @GameTest(template = EMPTY)
    public static void aSpentCrystalFeedsNoPiece(GameTestHelper helper) {
        for (boolean charged : new boolean[] {true, false}) {
            ServerPlayer player = wearing(helper, crystal(LEAD, charged ? 100_000 : 0), GearModule.SERVO);
            GearMenu.open(player, 37);
            if (!(player.containerMenu instanceof GearMenu menu) || !GearMenu.hasServo(menu.gear())) {
                throw new GameTestAssertException("the rig: the window of the leggings is not open");
            }
            String said = menu.lines().stream().map(line -> line.forms().getFirst().apply(Component.empty()).toString()).toList().toString();
            helper.assertTrue(said.contains(charged ? "gear.fed" : "gear.not_fed") && !said.contains(charged ? "gear.not_fed" : "gear.fed"),
                    "with a crystal that is " + (charged ? "charged" : "spent") + " the leggings say: " + said);
        }
        helper.succeed();
    }

    /** What hurts, as the game deals it: the source and how much of it. */
    private record Blow(String name, Function<ServerPlayer, DamageSource> source, ToDoubleFunction<ServerPlayer> amount) {
    }

    /**
     * How much the Arc Chestplate blocks: what the same blow takes from a player with nothing on, in
     * netherite and in the suit with each crystal. The table is in the log as [gear].
     */
    @GameTest(template = ARENA)
    public static void theSuitBlocksMoreOfAnyDamageTheBetterItsCrystal(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 feet = helper.absoluteVec(new Vec3(4.5, 2, 4.5));
        Zombie zombie = new Zombie(level);
        Skeleton skeleton = new Skeleton(EntityType.SKELETON, level);
        Creeper creeper = new Creeper(EntityType.CREEPER, level);
        WitherBoss wither = new WitherBoss(EntityType.WITHER, level);
        Arrow arrow = new Arrow(EntityType.ARROW, level);
        arrow.setOwner(skeleton);
        WitherSkull skull = new WitherSkull(EntityType.WITHER_SKULL, level);
        Explosion explosion = new Explosion(level, creeper, feet.x + 2, feet.y, feet.z, 3, false, Explosion.BlockInteraction.KEEP);
        List<Blow> blows = List.of(
                new Blow("a zombie", wearer -> wearer.damageSources().mobAttack(zombie), wearer -> zombie.getAttributeValue(Attributes.ATTACK_DAMAGE)),
                new Blow("a skeleton's arrow", wearer -> wearer.damageSources().arrow(arrow, skeleton), wearer -> 4),
                new Blow("a creeper at two blocks", wearer -> wearer.damageSources().explosion(explosion),
                        wearer -> new ExplosionDamageCalculator().getEntityDamageAmount(explosion, wearer)),
                new Blow("a fall of 23 blocks", wearer -> wearer.damageSources().fall(), wearer -> 20),
                new Blow("a touch of lava", wearer -> wearer.damageSources().lava(), wearer -> 4),
                new Blow("a Wither's skull", wearer -> wearer.damageSources().witherSkull(skull, wither), wearer -> 8),
                new Blow("a moment of the Wither effect", wearer -> wearer.damageSources().wither(), wearer -> 1),
                new Blow("a potion of Harming II", wearer -> wearer.damageSources().indirectMagic(skeleton, skeleton), wearer -> 12));
        List<ServerPlayer> wearers = new ArrayList<>();
        List<String> names = new ArrayList<>(List.of("nothing on", "netherite"));
        wearers.add(LogicPadTests.testPlayer(helper));
        ServerPlayer netherite = LogicPadTests.testPlayer(helper);
        netherite.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
        netherite.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
        netherite.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
        netherite.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
        wearers.add(netherite);
        for (ServerPlayer plain : wearers) {
            for (int tick = 0; tick < 61; tick++) {
                plain.tick();
            }
            plain.doTick();
        }
        for (int grade = 0; grade < ModItems.fluxCrystals().size(); grade++) {
            wearers.add(wearing(helper, full(grade)));
            names.add(GearPower.metal(grade));
        }
        for (ServerPlayer wearer : wearers) {
            wearer.setPos(feet);
            // So that no blow is cut off by the health there is.
            Objects.requireNonNull(wearer.getAttribute(Attributes.MAX_HEALTH)).setBaseValue(1_000);
        }
        for (Blow blow : blows) {
            double[] took = new double[wearers.size()];
            StringBuilder row = new StringBuilder();
            for (int each = 0; each < took.length; each++) {
                ServerPlayer wearer = wearers.get(each);
                wearer.setHealth(1_000);
                wearer.invulnerableTime = 0;
                wearer.hurt(blow.source().apply(wearer), (float) blow.amount().applyAsDouble(wearer));
                took[each] = Math.round((1_000 - wearer.getHealth()) * 100) / 100.0;
                row.append(' ').append(names.get(each)).append(' ').append(took[each]).append(',');
            }
            ActualGenerators.LOGGER.info("[gear] {}:{}", blow.name(), row);
            helper.assertTrue(took[0] > 0, "the rig: " + blow.name() + " hurts a player with nothing on");
            for (int each = 2; each < took.length; each++) {
                double best = each == 2 ? took[0] * 0.6001 : took[each - 1];
                helper.assertTrue(took[each] <= best, blow.name() + " takes " + took[each] + " from the suit with " + names.get(each)
                        + ", more than the " + best + " it may:" + row);
            }
            helper.assertTrue(took[took.length - 1] < took[1] / 4, blow.name() + ": the best suit is not far above netherite:" + row);
        }
        helper.succeed();
    }

    // ---- lightning

    /** Dressed in this and nothing else, and out of the seconds in which one who has just come takes no harm. */
    private static ServerPlayer dressed(GameTestHelper helper, ItemStack... pieces) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setPos(helper.absoluteVec(new Vec3(4.5, 2, 4.5)));
        for (ItemStack piece : pieces) {
            player.setItemSlot(player.getEquipmentSlotForItem(piece), piece);
        }
        for (int tick = 0; tick < 61; tick++) {
            player.tick();
        }
        player.doTick();
        return player;
    }

    /**
     * What a bolt of the game's own does in the tick it comes down at a player's feet, where fire spreads: it lays its fires and strikes
     * who is near. A test player is on none of the lists it looks at, so they are struck here as the bolt strikes.
     *
     * @return the fires that are left
     */
    private static long lightning(GameTestHelper helper, ServerPlayer player) {
        ServerLevel level = helper.getLevel();
        LightningBolt bolt = new LightningBolt(EntityType.LIGHTNING_BOLT, level);
        bolt.setPos(player.position());
        GameRules.BooleanValue spreads = level.getGameRules().getRule(GameRules.RULE_DOFIRETICK);
        boolean was = spreads.get();
        spreads.set(true, level.getServer());
        try {
            bolt.tick();
            if (!EventHooks.onEntityStruckByLightning(player, bolt)) {
                player.thunderHit(level, bolt);
            }
        } finally {
            spreads.set(was, level.getServer());
        }
        BlockPos at = bolt.blockPosition();
        List<BlockPos> fires = BlockPos.betweenClosedStream(at.offset(-2, -2, -2), at.offset(2, 2, 2)).map(BlockPos::immutable)
                .filter(pos -> level.getBlockState(pos).is(BlockTags.FIRE)).toList();
        fires.forEach(pos -> level.removeBlock(pos, false));
        return fires.size();
    }

    /**
     * Lightning does nothing to whoever wears a piece of the suit, any one of the four: no damage, no fire on them and none round them. It
     * charges what is worn and holds a crystal to the full, whichever crystal that is. Whoever wears none of it is hurt and stands in fire.
     */
    @GameTest(template = ARENA)
    public static void lightningHurtsNoWearerAndChargesTheSuit(GameTestHelper helper) {
        Map<String, ServerPlayer> struck = new LinkedHashMap<>();
        struck.put("nothing on", dressed(helper));
        struck.put("a netherite chestplate", dressed(helper, new ItemStack(Items.NETHERITE_CHESTPLATE)));
        for (var piece : ModItems.arcSuit()) {
            struck.put(piece.getId().getPath(), dressed(helper, piece.toStack()));
        }
        for (int grade = 0; grade < ModItems.fluxCrystals().size(); grade++) {
            struck.put("the suit with an empty " + GearPower.metal(grade) + " crystal", wearing(helper, crystal(grade, 0)));
        }
        List<String> wrong = new ArrayList<>();
        struck.forEach((who, player) -> {
            player.setPos(helper.absoluteVec(new Vec3(4.5, 2, 4.5)));
            boolean wearsNone = player.getInventory().armor.stream().noneMatch(piece -> piece.getItem() instanceof ArcSuitItem);
            long fires = lightning(helper, player);
            if (wearsNone) {
                helper.assertTrue(player.getHealth() < 20 && fires > 0, "the rig: lightning hurts one with " + who + " and lays fire: health "
                        + player.getHealth() + ", " + fires + " fires");
                return;
            }
            if (player.getHealth() != 20 || player.isOnFire() || fires > 0) {
                wrong.add(who + ": health " + player.getHealth() + " of 20" + (player.isOnFire() ? ", burning" : "") + ", " + fires + " fires round it");
            }
            long charge = GearPower.energy(chest(player));
            if (charge != GearPower.capacity(chest(player))) {
                wrong.add(who + ": " + charge + " of " + GearPower.capacity(chest(player)) + " FE");
            }
        });
        helper.assertTrue(wrong.isEmpty(), "struck by lightning with the Arc Suit on: " + wrong);
        helper.succeed();
    }

    /** Every piece says that lightning does nothing to its wearer, and the one with a crystal in it that it is charged by it. */
    @GameTest(template = EMPTY)
    public static void everyPieceSaysWhatLightningDoes(GameTestHelper helper) {
        for (var piece : ModItems.arcSuit()) {
            List<Component> lines = new ArrayList<>();
            piece.get().appendHoverText(piece.toStack(), Item.TooltipContext.of(helper.getLevel()), lines, TooltipFlag.NORMAL);
            List<String> told = lines.stream().map(Component::getString).filter(line -> line.startsWith("Prevents lightning damage")).toList();
            helper.assertValueEqual(told, List.of(piece.get().takesCrystal() ? "Prevents lightning damage. A strike fully charges it"
                    : "Prevents lightning damage"), "what the tooltip of " + piece.getId().getPath() + " says of lightning");
        }
        helper.succeed();
    }

    /** What is lightning to the game without being a bolt hurts no wearer either, whoever it comes from, and brings no charge. */
    @GameTest(template = ARENA)
    public static void noOtherLightningHurtsAWearer(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, crystal(LEAD, 0));
        Zombie caster = new Zombie(helper.getLevel());
        for (DamageSource source : List.of(player.damageSources().lightningBolt(),
                new DamageSource(player.damageSources().lightningBolt().typeHolder(), caster))) {
            player.invulnerableTime = 0;
            player.hurt(source, 5);
            helper.assertValueEqual(player.getHealth(), 20.0F, "health of a wearer after lightning damage from " + source.getEntity());
        }
        helper.assertValueEqual(GearPower.energy(chest(player)), 0L, "FE out of lightning that is no bolt");
        helper.succeed();
    }

    /** The arcs of our own Arc Caster hurt a wearer as they hurt anybody; those of the Arc Pylon are asked in its modes' test. */
    @GameTest(template = ARENA)
    public static void anArcCasterHurtsAWearer(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        boolean pvp = server.isPvpAllowed();
        Player target = ArcPylonTests.stands(helper, GameType.SURVIVAL, new BlockPos(7, 2, 4));
        target.setItemSlot(EquipmentSlot.FEET, ModItems.ARC_BOOTS.toStack());
        server.setPvpAllowed(true);
        try {
            helper.getLevel().addFreshEntity(target);
            GearTests.shoot(helper, fitted(ModItems.ARC_CASTER.toStack(), full(LEAD)), new Vec3(2.5, 2, 4.5), target);
            helper.assertTrue(target.getHealth() < 20, "an Arc Caster does not hurt a player in Arc Boots");
        } finally {
            server.setPvpAllowed(pvp);
            target.discard();
        }
        helper.succeed();
    }

    /** Night vision while it is worn, switched on and fed, and a potion's is left alone. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void sightIsNightVisionAndOnlyItsOwn(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, full(LEAD), GearModule.SIGHT);
        long before = GearPower.energy(chest(player));
        ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
        helper.startSequence()
                .thenExecuteFor(A_PASS, player::doTick)
                .thenExecute(() -> {
                    helper.assertTrue(player.hasEffect(MobEffects.NIGHT_VISION), "sees in the dark after a second");
                    long paid = before - GearPower.energy(chest(player));
                    helper.assertTrue(paid == 400 || paid == 800, "FE for a second or two at 20 a tick: " + paid);
                    GearModules.flip(helmet, GearModule.SIGHT);
                })
                .thenExecuteFor(A_PASS, player::doTick)
                .thenExecute(() -> {
                    helper.assertTrue(!player.hasEffect(MobEffects.NIGHT_VISION), "switched off it is dark within a second");
                    player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 2_000));
                    GearModules.flip(helmet, GearModule.SIGHT);
                })
                .thenExecuteFor(A_PASS, player::doTick)
                .thenExecute(() -> {
                    player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                    player.doTick();
                    MobEffectInstance potion = player.getEffect(MobEffects.NIGHT_VISION);
                    helper.assertTrue(potion != null && potion.getDuration() > 1_000, "the potion's own lasts on without the helmet: " + potion);
                    // As a command or another mod gives it for good, quietly.
                    player.removeEffect(MobEffects.NIGHT_VISION);
                    player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, MobEffectInstance.INFINITE_DURATION, 0, true, false, false));
                })
                .thenExecuteFor(A_PASS, player::doTick)
                .thenExecute(() -> helper.assertTrue(player.hasEffect(MobEffects.NIGHT_VISION), "one that never ends is not Sight's own either"))
                .thenSucceed();
    }

    /** Under water the air stays whole with the Breather in the helmet, and goes without. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void theBreatherKeepsTheAirUnderWater(GameTestHelper helper) {
        GearRigs.box(helper, new BlockPos(1, 2, 1), new BlockPos(3, 5, 3), Blocks.GLASS);
        GearRigs.box(helper, new BlockPos(2, 2, 2), new BlockPos(2, 5, 2), Blocks.WATER);
        ServerPlayer with = wearing(helper, full(LEAD), GearModule.BREATHER);
        ServerPlayer without = wearing(helper, full(LEAD));
        ServerPlayer dry = wearing(helper, full(LEAD), GearModule.BREATHER);
        with.setPos(helper.absoluteVec(new Vec3(2.5, 2, 2.5)));
        without.setPos(with.position());
        dry.setPos(helper.absoluteVec(new Vec3(7.5, 2, 7.5)));
        long before = GearPower.energy(chest(with));
        helper.startSequence()
                .thenExecuteFor(2 * A_PASS, () -> {
                    with.doTick();
                    without.doTick();
                    dry.doTick();
                })
                .thenExecute(() -> {
                    helper.assertValueEqual(with.getAirSupply(), with.getMaxAirSupply(), "air left with the Breather");
                    helper.assertTrue(without.getAirSupply() < without.getMaxAirSupply() - A_PASS, "the rig: without it the air goes, " + without.getAirSupply());
                    helper.assertTrue(GearPower.energy(chest(with)) < before, "breathing is paid for");
                    helper.assertValueEqual(GearPower.energy(chest(dry)), before, "the charge of a suit that has air around it");
                })
                .thenSucceed();
    }

    /**
     * Whoever may fly takes no harm from a fall and the game asks nobody about it, so with both modules
     * the Damper is paid only once the Flight Module is switched off.
     */
    @GameTest(template = EMPTY)
    public static void aFallHurtsNobodyWhileFlightWorks(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, full(LEAD), GearModule.FLIGHT, GearModule.DAMPER);
        long before = GearPower.energy(chest(player));
        player.causeFallDamage(23, 1, player.damageSources().fall());
        helper.assertValueEqual(player.getHealth(), 20.0F, "health after a fall with the Flight Module on");
        helper.assertValueEqual(GearPower.energy(chest(player)), before, "the charge, the Damper not asked");

        GearModules.flip(chest(player), GearModule.FLIGHT);
        ArcSuit.refresh(player);
        player.causeFallDamage(23, 1, player.damageSources().fall());
        helper.assertValueEqual(player.getHealth(), 20.0F, "health after a fall with it switched off");
        helper.assertValueEqual(before - GearPower.energy(chest(player)), 20_000L, "FE the Damper took");

        player = wearing(helper, crystal(LEAD, 0), GearModule.FLIGHT, GearModule.DAMPER);
        player.causeFallDamage(10, 1, player.damageSources().fall());
        helper.assertValueEqual(player.getHealth(), 13.0F, "health after a fall with an empty crystal");
        helper.succeed();
    }

    /** It flies while there is charge, pays only in the air, and lets go of the sky when it is spent or taken off. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void flightIsPaidForInTheAirOnly(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, crystal(LEAD, 4_000), GearModule.FLIGHT);
        ServerPlayer without = wearing(helper, full(LEAD));
        helper.assertTrue(player.mayFly(), "with the module and a crystal it may fly");
        helper.assertTrue(!without.mayFly(), "without the module it may not");
        helper.startSequence()
                .thenExecuteFor(A_PASS, player::doTick)
                .thenExecute(() -> {
                    helper.assertValueEqual(GearPower.energy(chest(player)), 4_000L, "the charge after a second on the ground");
                    player.getAbilities().flying = true;
                })
                .thenExecuteFor(A_PASS, player::doTick)
                .thenExecute(() -> {
                    long left = GearPower.energy(chest(player));
                    helper.assertTrue(left == 2_400 || left == 800, "the charge after a second or two in the air at 80 a tick: " + left);
                })
                .thenExecuteFor(3 * A_PASS, player::doTick)
                .thenExecute(() -> {
                    helper.assertValueEqual(GearPower.energy(chest(player)), 0L, "the charge at the end");
                    helper.assertTrue(!player.mayFly(), "and with nothing left it may not fly");
                })
                .thenSucceed();
    }

    /**
     * The speed upgrade and its slider: twice the walk with the best crystal, as much of it as the
     * slider says, for as much of the FE. At nothing it still steps.
     */
    @GameTest(template = EMPTY)
    public static void theServosSliderSetsItsSpeedAndItsPrice(GameTestHelper helper) {
        double[] top = {0.16, 0.17, 0.18, 0.19, 0.2};
        for (int grade = 0; grade < top.length; grade++) {
            helper.assertValueEqual(value(wearing(helper, full(grade), GearModule.SERVO), Attributes.MOVEMENT_SPEED), top[grade],
                    "how fast it walks at grade " + grade + " with the slider at the top");
        }
        ServerPlayer player = wearing(helper, full(DARMSTADTIUM), GearModule.SERVO);
        GearMenu menu = leggings(player);
        long whole = 0;
        for (int step = GearMenu.SERVO_STEPS; step >= 0; step--) {
            helper.assertTrue(menu.clickMenuButton(player, GearMenu.Slider.of(Gait.WALK).button(step)), "the window takes step " + step);
            ArcSuit.refresh(player);
            helper.assertValueEqual(value(player, Attributes.MOVEMENT_SPEED), Math.round(100 + 10 * step) / 1_000.0, "how fast it walks at step " + step);
            helper.assertValueEqual(value(player, Attributes.STEP_HEIGHT), 1.1, "how high it steps at step " + step);
            player.setKnownMovement(new Vec3(0.2, 0, 0));
            long before = GearPower.energy(chest(player));
            ArcSuit.pass(player, chest(player));
            long paid = before - GearPower.energy(chest(player));
            whole = step == GearMenu.SERVO_STEPS ? paid : whole;
            helper.assertTrue(whole > 0, "the rig: walking costs something");
            helper.assertValueEqual(paid, whole * step / GearMenu.SERVO_STEPS, "FE for a second of walking at step " + step);
        }
        helper.assertTrue(!menu.clickMenuButton(player, GearMenu.Slider.of(Gait.WALK).button(GearMenu.SERVO_STEPS + 1)), "there is no step past the top");
        ItemStack kept = player.getItemBySlot(EquipmentSlot.LEGS).copy();
        helper.assertValueEqual(ArcSuitItem.servoLevel(kept, Gait.WALK), 0, "the setting is the piece's own, so what it says");
        helper.succeed();
    }

    /**
     * Who rides moves with what they ride, and the suit has no part in it; and a spectator wears a suit that does nothing for them. The
     * dead lie there for a second, and where a death takes nothing out of the inventory their suit is still on.
     */
    @GameTest(template = EMPTY)
    public static void aPassengerASpectatorAndTheDeadPayNothing(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, full(DARMSTADTIUM), GearModule.SERVO, GearModule.SIGHT, GearModule.FEEDER);
        ArmorStand seat = new ArmorStand(helper.getLevel(), player.getX(), player.getY(), player.getZ());
        helper.getLevel().addFreshEntity(seat);
        long walks = second(player);
        helper.assertTrue(player.startRiding(seat, true), "the rig: it rides");
        seat.setDeltaMovement(0.2, 0, 0);
        long rides = second(player);
        player.stopRiding();
        helper.assertValueEqual(second(player), walks, "FE for a second on foot again");
        player.setGameMode(GameType.SPECTATOR);
        long watches = second(player);
        player.setGameMode(GameType.SURVIVAL);
        seat.discard();
        helper.assertTrue(rides > 0 && rides < walks, "FE for a second of riding: " + rides + ", of walking: " + walks + ", and Night Vision takes some in both");
        helper.assertValueEqual(watches, 0L, "FE for a second as a spectator");
        player.getInventory().add(new ItemStack(Items.BREAD));
        player.getFoodData().setFoodLevel(5);
        player.setHealth(0);
        long lies = second(player);
        int eaten = player.getFoodData().getFoodLevel() - 5;
        player.setHealth(20);
        helper.assertTrue(lies == 0 && eaten == 0, "the suit of a dead player drew " + lies + " FE and fed them " + eaten);
        ArcSuit.pass(player, chest(player));
        helper.assertTrue(player.getFoodData().getFoodLevel() > 5, "the rig: the living are fed");
        helper.succeed();
    }

    /** What a second costs somebody who moves. */
    private static long second(ServerPlayer player) {
        player.setKnownMovement(new Vec3(0.2, 0, 0));
        long before = GearPower.energy(chest(player));
        ArcSuit.pass(player, chest(player));
        return before - GearPower.energy(chest(player));
    }

    /** The leggings of a player who wears the whole suit, and the window on them. */
    private static GearMenu leggings(ServerPlayer player) {
        GearMenu.open(player, 37);
        if (player.containerMenu instanceof GearMenu menu && GearMenu.hasServo(menu.gear())) {
            return menu;
        }
        throw new GameTestAssertException("the rig: the window of the leggings is not open");
    }

    /**
     * The Servo has separate values for sprinting and walking: each slider sets its own and leaves
     * the other, in whichever order they are set, and the leggings write down no more than they have to.
     */
    @GameTest(template = EMPTY)
    public static void theServoKeepsASpeedForEachGait(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, full(DARMSTADTIUM), GearModule.SERVO);
        GearMenu menu = leggings(player);
        for (int walk = 0; walk <= 100; walk += 10) {
            for (int sprint = 0; sprint <= 100; sprint += 10) {
                boolean walkFirst = (walk + sprint) % 20 == 0;
                for (Gait gait : walkFirst ? new Gait[] {Gait.WALK, Gait.SPRINT} : new Gait[] {Gait.SPRINT, Gait.WALK}) {
                    int step = (gait == Gait.WALK ? walk : sprint) * GearMenu.SERVO_STEPS / 100;
                    helper.assertTrue(menu.clickMenuButton(player, GearMenu.Slider.of(gait).button(step)), "the window takes step " + step + " for a " + gait.id());
                }
                ItemStack worn = player.getItemBySlot(EquipmentSlot.LEGS);
                String set = " with a walk at " + walk + " % and a sprint at " + sprint + " %";
                helper.assertValueEqual(ArcSuitItem.servoLevel(worn, Gait.WALK), walk, "the walk's setting" + set);
                helper.assertValueEqual(ArcSuitItem.servoLevel(worn, Gait.SPRINT), sprint, "the sprint's setting" + set);
                helper.assertValueEqual(worn.has(ModDataComponents.SERVO_LEVEL.get()), walk != 100, "whether the walk is written down" + set);
                helper.assertValueEqual(worn.has(ModDataComponents.SERVO_SPRINT.get()), sprint != walk, "whether the sprint is written down" + set);
            }
        }
        for (Gait gait : Gait.values()) {
            for (int step : new int[] {-1, GearMenu.SERVO_STEPS + 1}) {
                helper.assertTrue(!menu.clickMenuButton(player, GearMenu.Slider.of(gait).button(step)), "there is no step " + step + " for a " + gait.id());
            }
        }

        ItemStack old = ModItems.ARC_LEGGINGS.toStack();
        old.set(ModDataComponents.SERVO_LEVEL.get(), 40);
        helper.assertValueEqual(ArcSuitItem.servoLevel(old, Gait.SPRINT), 40, "how leggings sprint that were set when there was one slider");
        helper.succeed();
    }

    /** Who starts or stops sprinting has the other speed in the same tick and not with the next second, and pays for the one they go at. */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void theServoFollowsASprintAtOnce(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, full(DARMSTADTIUM), GearModule.SERVO);
        ArcSuitItem.setServoLevel(player.getItemBySlot(EquipmentSlot.LEGS), Gait.WALK, 20);
        ArcSuitItem.setServoLevel(player.getItemBySlot(EquipmentSlot.LEGS), Gait.SPRINT, 80);
        ArcSuit.refresh(player);
        long[] paid = new long[2];
        for (Gait gait : Gait.values()) {
            player.setSprinting(gait == Gait.SPRINT);
            player.setKnownMovement(new Vec3(0.2, 0, 0));
            long before = GearPower.energy(chest(player));
            ArcSuit.pass(player, chest(player));
            paid[gait.ordinal()] = before - GearPower.energy(chest(player));
        }
        helper.assertTrue(paid[0] > 0, "the rig: walking costs something");
        helper.assertValueEqual(paid[1], paid[0] * 4, "FE for a second at four times the Servo of a walk's " + paid[0]);

        int[] tick = {0};
        helper.startSequence()
                // Longer than a second, so most of these ticks are not the one the modules are paid in.
                .thenExecuteFor(A_PASS + 4, () -> {
                    boolean sprints = tick[0]++ % 2 == 0;
                    player.setSprinting(sprints);
                    player.doTick();
                    helper.assertValueEqual(value(player, Attributes.MOVEMENT_SPEED), sprints ? 0.234 : 0.12,
                            "how fast it goes in the tick it " + (sprints ? "starts to sprint" : "stops sprinting"));
                })
                .thenSucceed();
    }

    /** What the game makes of a player's speed for the field of view ({@code AbstractClientPlayer.getFieldOfViewModifier}). */
    private static double view(ServerPlayer player) {
        return (player.getAttributeValue(Attributes.MOVEMENT_SPEED) / player.getAbilities().getWalkingSpeed() + 1) / 2;
    }

    /**
     * The switch for the field of view: with it off the view is as wide as with no Servo at all, walking
     * and sprinting, with a potion and without; with it on, as it comes, nothing is taken off it.
     */
    @GameTest(template = EMPTY)
    public static void theServosSpeedStaysOutOfTheFieldOfView(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, full(DARMSTADTIUM), GearModule.SERVO);
        GearMenu menu = leggings(player);
        for (boolean potion : new boolean[] {false, true}) {
            if (potion) {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 1_000, 1));
            }
            for (Gait gait : Gait.values()) {
                player.setSprinting(gait == Gait.SPRINT);
                String when = " in a " + gait.id() + (potion ? " with a potion" : "");
                menu.clickMenuButton(player, GearMenu.Slider.of(gait).button(0));
                ArcSuit.refresh(player);
                double bare = view(player);
                menu.clickMenuButton(player, GearMenu.Slider.of(gait).button(GearMenu.SERVO_STEPS));
                ArcSuit.refresh(player);
                double wide = view(player);
                helper.assertTrue(wide > bare + 0.4, "the rig: the Servo widens the view" + when + ": " + bare + " to " + wide);
                helper.assertValueEqual(ArcSuit.steadiesTheView(player), 1F, "what is made of the view with the switch on" + when);
                helper.assertTrue(menu.clickMenuButton(player, GearMenu.BUTTON_VIEW), "the window has the switch");
                helper.assertValueEqual(Math.round(wide * ArcSuit.steadiesTheView(player) * 10_000), Math.round(bare * 10_000),
                        "ten thousandths of the view with the switch off" + when);
                for (ItemStack kept : List.of(player.getItemBySlot(EquipmentSlot.LEGS), player.getItemBySlot(EquipmentSlot.LEGS).copy())) {
                    helper.assertTrue(!GearModules.widensTheView(kept) && GearModules.stepsUp(kept), "the switch is the leggings' own, and not the step's");
                }
                menu.clickMenuButton(player, GearMenu.BUTTON_VIEW);
                helper.assertTrue(GearModules.widensTheView(player.getItemBySlot(EquipmentSlot.LEGS)), "a second press turns it on again");
            }
        }
        helper.succeed();
    }

    /** Three fifths faster with the smallest crystal and a step of one block, off again with the leggings. */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void theServoWalksFasterAndStepsHigher(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, full(LEAD), GearModule.SERVO);
        long before = GearPower.energy(chest(player));
        helper.assertValueEqual(value(player, Attributes.STEP_HEIGHT), 1.1, "how high it steps");
        helper.assertValueEqual(value(player, Attributes.MOVEMENT_SPEED), 0.16, "how fast it walks");
        helper.startSequence()
                .thenExecuteFor(A_PASS, player::doTick)
                .thenExecute(() -> helper.assertValueEqual(GearPower.energy(chest(player)), before, "the charge after a second of standing"))
                .thenExecuteFor(A_PASS, () -> {
                    player.setKnownMovement(new Vec3(0.2, 0, 0));
                    player.doTick();
                })
                .thenExecute(() -> {
                    helper.assertTrue(GearPower.energy(chest(player)) < before, "walking is paid for");
                    player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
                    player.doTick();
                    helper.assertValueEqual(value(player, Attributes.STEP_HEIGHT), 0.6, "how high it steps without the leggings");
                    helper.assertValueEqual(value(player, Attributes.MOVEMENT_SPEED), 0.1, "how fast it walks without them");
                })
                .thenSucceed();
    }

    /** Every block of a fall that would hurt is paid for, and what there is no charge for hurts. */
    @GameTest(template = EMPTY)
    public static void theDamperTakesAFallBlockByBlock(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, full(LEAD), GearModule.DAMPER);
        long before = GearPower.energy(chest(player));
        player.causeFallDamage(3, 1, player.damageSources().fall());
        helper.assertValueEqual(GearPower.energy(chest(player)), before, "the charge after a fall that hurts nobody");
        player.causeFallDamage(23, 1, player.damageSources().fall());
        helper.assertValueEqual(player.getHealth(), 20.0F, "health after a fall of 23 blocks");
        helper.assertValueEqual(before - GearPower.energy(chest(player)), 20_000L, "FE for the twenty blocks that hurt");

        player = wearing(helper, crystal(LEAD, 2_500), GearModule.DAMPER);
        player.causeFallDamage(10, 1, player.damageSources().fall());
        // The five that are left are damage like any other, and 500 FE take a tenth of a point off.
        helper.assertValueEqual(player.getHealth(), 15.1F, "health after a fall of ten blocks with charge for two of the seven that hurt");
        helper.assertValueEqual(GearPower.energy(chest(player)), 0L, "FE left");

        player = wearing(helper, full(LEAD));
        player.causeFallDamage(10, 1, player.damageSources().fall());
        helper.assertValueEqual(player.getHealth(), 15.8F, "health after the same fall without the module, two fifths of seven the suit's");
        helper.succeed();
    }

    /**
     * A key opens the window, on what is in the hand and else on the suit that is worn, with a tab for
     * each tool and piece at hand.
     */
    @GameTest(template = EMPTY)
    public static void theKeyOpensWhatIsAtHandWithATabForEachPiece(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, full(LEAD), GearModule.forTheSuit());
        player.inventoryMenu.clicked(6, 1, ClickType.PICKUP, player);
        helper.assertTrue(player.containerMenu == player.inventoryMenu && player.inventoryMenu.getCarried().is(ModItems.ARC_CHESTPLATE.get()),
                "a right click on a worn piece takes it off, as it does any other armour");
        player.inventoryMenu.clicked(6, 0, ClickType.PICKUP, player);
        helper.assertTrue(!chest(player).isEmpty(), "the rig: the chestplate is back on");

        press(player);
        helper.assertTrue(opened(player).gear() == chest(player), "the key opens the chestplate first");
        List<EquipmentSlot> worn = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
        helper.assertValueEqual(opened(player).tabs().stream().map(tab -> tab.stack().getItem()).toList(),
                worn.stream().map(slot -> player.getItemBySlot(slot).getItem()).toList(), "the tabs, from the head down");
        for (EquipmentSlot slot : worn.reversed()) {
            GearMenu before = opened(player);
            GearMenu.Tab tab = before.tabs().get(worn.indexOf(slot));
            boolean isAnother = !before.isOpen(tab);
            helper.assertValueEqual(before.clickMenuButton(player, tab.button()), isAnother, "a press on the tab of the " + slot.getName());
            helper.assertTrue(opened(player).gear() == player.getItemBySlot(slot), "the tab of the " + slot.getName() + " opens it");
        }

        // What is in the hand comes before what is worn, the other hand after the first.
        player.closeContainer();
        ItemStack drill = fitted(ModItems.TUNING_DRILL.toStack(), full(LEAD));
        player.setItemInHand(InteractionHand.OFF_HAND, drill);
        press(player);
        helper.assertTrue(opened(player).gear() == player.getOffhandItem(), "with a drill in the other hand it opens that");
        helper.assertValueEqual(opened(player).tabs().size(), 5, "tabs with a drill in the other hand");
        player.closeContainer();
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.ARC_CASTER.toStack());
        press(player);
        helper.assertTrue(opened(player).gear() == player.getMainHandItem(), "with a caster in the hand it opens that");
        player.closeContainer();

        // One tool alone has no tab, and nothing at hand says so.
        ServerPlayer bare = LogicPadTests.testPlayer(helper);
        press(bare);
        helper.assertTrue(bare.containerMenu == bare.inventoryMenu, "with nothing at hand no window opens");
        helper.assertValueEqual(LogicPadTests.heard(bare), List.of("message.actualgenerators.gear.nothing_at_hand"), "what the player is told");
        bare.setItemInHand(InteractionHand.MAIN_HAND, drill.copy());
        press(bare);
        helper.assertValueEqual(opened(bare).tabs().size(), 0, "tabs of a drill alone");
        helper.succeed();
    }

    /** A client that sends the key without end is answered as often as for anything else that costs something. */
    @GameTest(template = EMPTY)
    public static void theKeyOpensNoMoreWindowsATickThanAnybodyCanLookAt(GameTestHelper helper) {
        ServerPlayer player = LogicPadTests.testPlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, ModItems.TUNING_DRILL.toStack());
        Set<Integer> windows = new HashSet<>();
        for (int time = 0; time < 5 * Costly.A_TICK; time++) {
            press(player);
            windows.add(opened(player).containerId);
        }
        helper.assertValueEqual(windows.size(), Costly.A_TICK, "windows opened by " + 5 * Costly.A_TICK + " presses in one tick");
        helper.succeed();
    }

    private static void press(ServerPlayer player) {
        OpenGearPayload.handle(new OpenGearPayload(), new ServerPayloadContext(player.connection, OpenGearPayload.TYPE.id()));
    }

    private static GearMenu opened(ServerPlayer player) {
        if (player.containerMenu instanceof GearMenu menu) {
            return menu;
        }
        throw new GameTestAssertException("no window of a tool is open, but " + player.containerMenu);
    }

    /** The bar's tooltip says what all of the modules at work take of the crystal, and how long that lasts. */
    @GameTest(template = EMPTY)
    public static void theChargeBarSaysWhatTheModulesTakeOfTheCrystal(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, full(DARMSTADTIUM), GearModule.forTheSuit());
        press(player);
        // Sight, Breather, Servo and Fins ten millionths each, Flight forty: eight thousandths of a per cent, for 1,000,000 / 80 ticks.
        helper.assertTrue(opened(player).chargeTip().contains(Component.translatable("gui.actualgenerators.gear.modules_draw", "0.008", "10")),
                "with every module on it says " + opened(player).chargeTip());
        ArcSuitItem.setServoLevel(player.getItemBySlot(EquipmentSlot.LEGS), Gait.WALK, 0);
        ArcSuitItem.setServoLevel(player.getItemBySlot(EquipmentSlot.LEGS), Gait.SPRINT, 50);
        GearModules.flip(chest(player), GearModule.FLIGHT);
        helper.assertTrue(opened(player).chargeTip().contains(Component.translatable("gui.actualgenerators.gear.modules_draw", "0.0035", "24")),
                "with the Servo at half for a sprint, at nothing for a walk, and Flight switched off it says " + opened(player).chargeTip());
        helper.succeed();
    }

    /** The suit goes on while a window is open on a piece of it. */
    @GameTest(template = EMPTY)
    public static void aWornPieceGoesOnWhileItsWindowIsOpen(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, full(LEAD), GearModule.FLIGHT);
        press(player);
        helper.startSequence().thenExecuteAfter(2, () -> {
            helper.assertTrue(player.containerMenu instanceof GearMenu, "its window is open, not " + player.containerMenu);
            GearMenu menu = (GearMenu) player.containerMenu;
            helper.assertTrue(menu.gear() == chest(player), "on the piece that is worn");
            int flight = ModItems.ARC_CHESTPLATE.get().modules().indexOf(GearModule.FLIGHT);
            menu.clickMenuButton(player, GearMenu.BUTTON_MODULE + flight);
            player.doTick();
            helper.assertTrue(!player.mayFly(), "switched off in the window it does not fly");
            // The crystal taken out of the open window takes the suit down with it.
            menu.clicked(0, 0, ClickType.PICKUP, player);
            player.doTick();
            helper.assertValueEqual(value(player, Attributes.ARMOR), 7.0, "armour with the crystal on the cursor");
        }).thenSucceed();
    }

    /** Nor does one of a player whom falls do not hurt: an attribute of the game says so. */
    @GameTest(template = EMPTY)
    public static void aFallThatDoesNotHurtThisPlayerCostsNothing(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, full(LEAD), GearModule.DAMPER);
        long before = GearPower.energy(chest(player));
        player.getAttribute(Attributes.FALL_DAMAGE_MULTIPLIER).setBaseValue(0);
        player.causeFallDamage(23, 1, player.damageSources().fall());
        helper.assertValueEqual(before - GearPower.energy(chest(player)), 0L, "FE for a fall that does not hurt this player");
        helper.assertValueEqual(player.getHealth(), 20.0F, "health after it");
        helper.succeed();
    }

    /** The game tells of a fall before it asks whether falls hurt in this world: the module was paid for damage nobody would have taken. */
    @GameTest(template = EMPTY)
    public static void aFallThatHurtsNobodyInThisWorldCostsNothing(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, full(LEAD), GearModule.DAMPER);
        long before = GearPower.energy(chest(player));
        GameRules.BooleanValue rule = helper.getLevel().getGameRules().getRule(GameRules.RULE_FALL_DAMAGE);
        rule.set(false, helper.getLevel().getServer());
        try {
            player.causeFallDamage(23, 1, player.damageSources().fall());
        } finally {
            rule.set(true, helper.getLevel().getServer());
        }
        helper.assertValueEqual(before - GearPower.energy(chest(player)), 0L, "FE for a fall where falls hurt nobody");
        helper.assertValueEqual(player.getHealth(), 20.0F, "health after it");
        helper.succeed();
    }
}
