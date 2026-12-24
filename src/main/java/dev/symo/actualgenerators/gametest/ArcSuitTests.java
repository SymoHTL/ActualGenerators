package dev.symo.actualgenerators.gametest;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.item.gear.ArcSuit;
import dev.symo.actualgenerators.item.gear.ArcSuitItem;
import dev.symo.actualgenerators.item.gear.GearModule;
import dev.symo.actualgenerators.item.gear.GearPower;
import dev.symo.actualgenerators.menu.GearMenu;
import dev.symo.actualgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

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
    private static ServerPlayer wearing(GameTestHelper helper, ItemStack crystal, GearModule... modules) {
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

    private static ItemStack chest(ServerPlayer player) {
        return player.getItemBySlot(EquipmentSlot.CHEST);
    }

    private static double value(ServerPlayer player, Holder<Attribute> attribute) {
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
        // Fifteen armour and no toughness against ten: 15 - 10 / 2 = 10 twenty-fifths of it, four.
        player.hurt(player.damageSources().cactus(), 10);
        helper.assertValueEqual(player.getHealth(), 14.0F, "health after ten damage, four of them the suit's");
        helper.assertValueEqual(before - GearPower.energy(chest(player)), 4L * FOR_A_DAMAGE, "FE for the four");

        // With less than that left it still takes this one, and is leather for the next.
        player = wearing(helper, crystal(LEAD, FOR_A_DAMAGE));
        player.hurt(player.damageSources().cactus(), 10);
        helper.assertValueEqual(player.getHealth(), 14.0F, "health after ten damage with the last of the charge");
        helper.assertValueEqual(GearPower.energy(chest(player)), 0L, "FE left");
        helper.assertTrue(LogicPadTests.heard(player).contains("message.actualgenerators.gear.empty"), "the player is told: " + LogicPadTests.heard(player));
        player.doTick();
        helper.assertValueEqual(value(player, Attributes.ARMOR), 7.0, "armour of an empty suit");
        helper.succeed();
    }

    /** Night vision while it is worn, switched on and fed, and a potion's is left alone. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void sightIsNightVisionAndOnlyItsOwn(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, full(LEAD), GearModule.SIGHT);
        long before = GearPower.energy(chest(player));
        ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
        int place = ModItems.ARC_HELMET.get().modules().indexOf(GearModule.SIGHT);
        helper.startSequence()
                .thenExecuteFor(A_PASS, player::doTick)
                .thenExecute(() -> {
                    helper.assertTrue(player.hasEffect(MobEffects.NIGHT_VISION), "sees in the dark after a second");
                    long paid = before - GearPower.energy(chest(player));
                    helper.assertTrue(paid == 400 || paid == 800, "FE for a second or two at 20 a tick: " + paid);
                    ArcSuitItem.flip(helmet, place);
                })
                .thenExecuteFor(A_PASS, player::doTick)
                .thenExecute(() -> {
                    helper.assertTrue(!player.hasEffect(MobEffects.NIGHT_VISION), "switched off it is dark within a second");
                    player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 2_000));
                    ArcSuitItem.flip(helmet, place);
                })
                .thenExecuteFor(A_PASS, player::doTick)
                .thenExecute(() -> {
                    player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                    player.doTick();
                    MobEffectInstance potion = player.getEffect(MobEffects.NIGHT_VISION);
                    helper.assertTrue(potion != null && potion.getDuration() > 1_000, "the potion's own lasts on without the helmet: " + potion);
                })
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

        ArcSuitItem.flip(chest(player), 0);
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
        ServerPlayer player = wearing(helper, crystal(LEAD, 25_000), GearModule.FLIGHT);
        ServerPlayer without = wearing(helper, full(LEAD));
        helper.assertTrue(player.mayFly(), "with the module and a crystal it may fly");
        helper.assertTrue(!without.mayFly(), "without the module it may not");
        helper.startSequence()
                .thenExecuteFor(A_PASS, player::doTick)
                .thenExecute(() -> {
                    helper.assertValueEqual(GearPower.energy(chest(player)), 25_000L, "the charge after a second on the ground");
                    player.getAbilities().flying = true;
                })
                .thenExecuteFor(A_PASS, player::doTick)
                .thenExecute(() -> {
                    long left = GearPower.energy(chest(player));
                    helper.assertTrue(left == 15_000 || left == 5_000, "the charge after a second or two in the air at 500 a tick: " + left);
                })
                .thenExecuteFor(3 * A_PASS, player::doTick)
                .thenExecute(() -> {
                    helper.assertValueEqual(GearPower.energy(chest(player)), 0L, "the charge at the end");
                    helper.assertTrue(!player.mayFly(), "and with nothing left it may not fly");
                })
                .thenSucceed();
    }

    /** A fifth faster and a step of one block, off again with the leggings. */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void theServoWalksFasterAndStepsHigher(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, full(LEAD), GearModule.SERVO);
        long before = GearPower.energy(chest(player));
        helper.assertValueEqual(value(player, Attributes.STEP_HEIGHT), 1.1, "how high it steps");
        helper.assertValueEqual(value(player, Attributes.MOVEMENT_SPEED), 0.12, "how fast it walks");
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
        helper.assertValueEqual(player.getHealth(), 15.0F, "health after a fall of ten blocks with charge for two of the seven that hurt");
        helper.assertValueEqual(GearPower.energy(chest(player)), 500L, "FE left");

        player = wearing(helper, full(LEAD));
        player.causeFallDamage(10, 1, player.damageSources().fall());
        helper.assertValueEqual(player.getHealth(), 13.0F, "health after the same fall without the module");
        helper.succeed();
    }

    /** A right click with an empty cursor on a piece that is worn opens its window, and the suit goes on while it is open. */
    @GameTest(template = EMPTY)
    public static void aWornPieceOpensItsWindowWhereItIsWorn(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, full(LEAD), GearModule.FLIGHT);
        int worn = 6;
        helper.assertTrue(player.inventoryMenu.slots.get(worn).getItem() == chest(player), "the rig: slot " + worn + " is the chestplate's");
        player.inventoryMenu.clicked(worn, 1, ClickType.PICKUP, player);
        helper.startSequence().thenExecuteAfter(2, () -> {
            helper.assertTrue(player.containerMenu instanceof GearMenu, "its window is open, not " + player.containerMenu);
            helper.assertTrue(player.inventoryMenu.getCarried().isEmpty() && !chest(player).isEmpty(), "and the piece is still worn");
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
}
