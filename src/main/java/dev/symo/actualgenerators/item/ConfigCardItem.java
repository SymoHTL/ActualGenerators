package dev.symo.actualgenerators.item;

import dev.symo.actualgenerators.Counted;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.client.ClientHooks;
import dev.symo.actualgenerators.logistics.CardLink;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.LinkedSystems;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.MachineRun;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.logistics.PadRun;
import dev.symo.actualgenerators.logistics.PadSnapshot;
import dev.symo.actualgenerators.logistics.PadSupply;
import dev.symo.actualgenerators.machine.MachineBlock;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineConfigSnapshot;
import dev.symo.actualgenerators.menu.CostText;
import dev.symo.actualgenerators.menu.MachineCardMenu;
import dev.symo.actualgenerators.menu.MachineCardWindowText;
import dev.symo.actualgenerators.menu.PadAreaMenu;
import dev.symo.actualgenerators.menu.PadAreaWindowText;
import dev.symo.actualgenerators.network.Costly;
import dev.symo.actualgenerators.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The cheap early-game tool that copies a whole configuration and pastes it somewhere else. Sneak
 * and use to copy; use to paste; use in the air to blank the card.
 *
 * <p>Two kinds of thing fit on it, one at a time. A machine's configuration is stored relative to the
 * machine's facing, so a pasted machine keeps the same layout regardless of which way it was placed. It opens a
 * window on the next machine ({@link MachineCardMenu}), for that one or for all that touch it, and a machine placed
 * with its card in the OFF hand is set up as it stands ({@link MachineRun#placed}). A
 * pad's ({@link PadSnapshot}) is everything the pad is: links, kinds, filters, upgrades, label and network.
 * Used on a pad, the card asks ({@link dev.symo.actualgenerators.client.PadApplyScreen}) whether it means
 * this pad or this pad and every neighbour with a pad on the same face, neighbour to neighbour and never
 * diagonally; {@link #applyPad} is the answer. A card holding a pad in the OFF hand while a pad is placed
 * is applied to the new pad at once ({@link #applyOnPlacing}), filters and upgrades out of the inventory as
 * with every apply.
 *
 * <p>A card that holds a pad is also used on the first and on the last of many machines: those are the two
 * corners of a box ({@link PadArea}), and the second opens the window that puts the pad on every machine of a
 * kind in it ({@link PadAreaMenu}).
 */
public class ConfigCardItem extends Item {
    /** How many pads one paste may walk out to: a wall of them, not a whole base. The empty places beside them do not count. */
    private static final int FLOOD_LIMIT = 256;
    private static final Component SEPARATOR = Component.literal(" · ");
    /** How many facts one line over the hotbar has room for on the narrowest screen. */
    private static final int OVER_THE_HOTBAR = 2;

    public ConfigCardItem(Properties properties) {
        super(properties);
    }

    /**
     * Runs <em>before</em> the block's own right-click, which is the only way a tool click ever
     * reaches a tool: vanilla asks the block first, and a machine's or a pad's answer is "open my window".
     */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = MachineBlock.clicked(context);
        Player player = context.getPlayer();
        if (level.getBlockEntity(pos) instanceof LogicPadBlockEntity padBlock) {
            PadFace face = padBlock.faceFor(context.getClickedFace());
            return face == null ? InteractionResult.PASS : usePad(stack, level, pos, face, player);
        }
        CardLink link = player == null || !player.isSecondaryUseActive() || context.getHand() != InteractionHand.MAIN_HAND ? null
                : LinkedSystems.at(level, context.getClickedPos());
        if (link != null) {
            if (!level.isClientSide) {
                stack.set(ModDataComponents.CARD_LINK.get(), link);
                player.displayClientMessage(CostText.linked(link), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        PadSnapshot pad = stack.get(ModDataComponents.PAD_CONFIG.get());
        if (pad != null && player != null && !player.isSecondaryUseActive()) {
            // In the off hand the card waits for a pad to be placed, and the block's own click comes first.
            return context.getHand() != InteractionHand.MAIN_HAND ? InteractionResult.PASS
                    : corner(stack, pad, player, context.getClickedPos(), context.getClickedFace());
        }
        if (!(level.getBlockEntity(pos) instanceof MachineBlockEntity machine)) {
            return InteractionResult.PASS;
        }
        if (player != null && context.getHand() != InteractionHand.MAIN_HAND
                && (!player.getMainHandItem().isEmpty() || !player.isSecondaryUseActive())) {
            // In the off hand it waits for a machine to be placed. A block that found no room there is no click of the card's.
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        // To copy it too: what somebody set up on their network is not everybody's to read.
        if (player != null && !machine.letsIn(player)) {
            return InteractionResult.CONSUME;
        }
        if (player != null && player.isSecondaryUseActive()) {
            copy(stack, machine, player);
            return InteractionResult.CONSUME;
        }
        MachineConfigSnapshot stored = stack.get(ModDataComponents.MACHINE_CONFIG.get());
        if (stored == null) {
            feedback(player, "item.actualgenerators.config_card.empty");
        } else if (player instanceof ServerPlayer serverPlayer && !serverPlayer.isFakePlayer()) {
            if (Costly.allows(serverPlayer) && !MachineCardMenu.open(serverPlayer, stored, LinkedSystems.linkOf(stack), machine, context.getClickedFace())) {
                player.displayClientMessage(MachineCardWindowText.notHere(), true);
            }
        } else if (player != null) {
            // A machine that holds the card has no window to press Set Up in.
            MachineRun.now(player, stored, machine);
        } else {
            stored.applyTo(machine);
        }
        return InteractionResult.CONSUME;
    }

    /** Everything the machine is set to and fitted with, and the network of a pad on it, whose storage system may pay for the next ones. */
    private static void copy(ItemStack card, MachineBlockEntity machine, Player player) {
        MachineConfigSnapshot copy = MachineConfigSnapshot.copyOf(machine).paidBy(MachineRun.networkOfAPadOn(machine, player));
        if (!copy.fitsOnACard(player.level().registryAccess())) {
            player.displayClientMessage(Component.translatable(PadSnapshot.TOO_BIG_MESSAGE).withStyle(ChatFormatting.RED), true);
            return;
        }
        clear(card);
        card.set(ModDataComponents.MACHINE_CONFIG.get(), copy);
        player.displayClientMessage(MachineCardWindowText.copied(copy, copy.partsFor(machine)), true);
    }

    /**
     * A card that holds a pad, used on any block that is no pad: the first corner of a box, then the last one,
     * and with that the window over it; used inside a finished box it opens the window again, anywhere else it
     * starts a new one.
     */
    private static InteractionResult corner(ItemStack card, PadSnapshot pad, Player player, BlockPos pos, Direction side) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.SUCCESS;
        }
        if (!pad.mayBeUsedBy(player, LinkNetworkManager.get(serverPlayer.server))) {
            player.displayClientMessage(Component.translatable(PadSnapshot.LOCKED_MESSAGE).withStyle(ChatFormatting.RED), true);
            return InteractionResult.CONSUME;
        }
        ResourceKey<Level> here = player.level().dimension();
        PadArea area = card.get(ModDataComponents.PAD_AREA.get());
        boolean again = area != null && area.holds(here, pos);
        if (!again && (area == null || area.second().isPresent() || !area.dimension().equals(here))) {
            card.set(ModDataComponents.PAD_AREA.get(), new PadArea(here, pos.immutable(), Optional.empty()));
            feedback(player, "item.actualgenerators.config_card.corner");
            return InteractionResult.CONSUME;
        }
        BlockPos last = again ? area.second().orElse(pos) : pos.immutable();
        // Asked of a finished box too: the limit may be lower by now than when the card got it.
        if (area.blocksTo(last) > PadArea.mostBlocks()) {
            card.set(ModDataComponents.PAD_AREA.get(), new PadArea(here, area.first(), Optional.empty()));
            player.displayClientMessage(Component.translatable("item.actualgenerators.config_card.corner.too_big",
                    Numbers.sent(area.blocksTo(last)), Numbers.sent(PadArea.mostBlocks())).withStyle(ChatFormatting.RED), true);
            return InteractionResult.CONSUME;
        }
        if (!Costly.allows(serverPlayer)) {
            return InteractionResult.CONSUME;
        }
        PadArea whole = new PadArea(here, area.first(), Optional.of(last));
        card.set(ModDataComponents.PAD_AREA.get(), whole);
        PadAreaMenu.open(serverPlayer, whole, pad, LinkedSystems.linkOf(card), pos, side);
        return InteractionResult.CONSUME;
    }

    /** What the action bar says of a run over many machines when it is over. */
    public static List<Component> told(PadRun.Tally tally) {
        return PadAreaWindowText.told(tally).stream().map(PadAreaWindowText.Fact::text).toList();
    }

    /** Says these over the hotbar, the first two where there are more: then the chat has them all, since it breaks a line. */
    public static void say(ServerPlayer player, List<Component> facts) {
        player.displayClientMessage(overTheHotbar(facts), true);
        if (facts.size() > OVER_THE_HOTBAR) {
            player.displayClientMessage(joined(facts), false);
        }
    }

    public static Component overTheHotbar(List<Component> facts) {
        return joined(facts.subList(0, Math.min(facts.size(), OVER_THE_HOTBAR)));
    }

    private static Component joined(List<Component> facts) {
        return ComponentUtils.formatList(facts, SEPARATOR, fact -> fact);
    }

    /** Crouch copies the pad; a plain use with a pad on the card asks the question, and the answer comes back as a payload. */
    private InteractionResult usePad(ItemStack card, Level level, BlockPos pos, PadFace face, @Nullable Player player) {
        boolean copying = player != null && player.isSecondaryUseActive();
        if (level.isClientSide) {
            if (!copying && card.has(ModDataComponents.PAD_CONFIG.get())) {
                ClientHooks.openPadApply(pos, face.direction());
            }
            return InteractionResult.SUCCESS;
        }
        if (copying) {
            if (player instanceof ServerPlayer serverPlayer && !LinkNetworkManager.admits(serverPlayer, face)) {
                return InteractionResult.CONSUME;
            }
            PadSnapshot copy = PadSnapshot.of(face);
            if (!copy.fitsOnACard()) {
                player.displayClientMessage(Component.translatable(PadSnapshot.TOO_BIG_MESSAGE).withStyle(ChatFormatting.RED), true);
                return InteractionResult.CONSUME;
            }
            clear(card);
            card.set(ModDataComponents.PAD_CONFIG.get(), copy);
            feedback(player, "item.actualgenerators.config_card.pad.copied");
        } else if (!card.has(ModDataComponents.PAD_CONFIG.get())) {
            feedback(player, card.has(ModDataComponents.MACHINE_CONFIG.get())
                    ? "item.actualgenerators.config_card.pad.machine"
                    : "item.actualgenerators.config_card.empty");
        }
        return InteractionResult.CONSUME;
    }

    /** Ticks after a click into the air in which the card hears no other: a button held down is a click every four. */
    public static final int REST_TICKS = 10;

    /**
     * Used at nothing, a card gives up its corners, and one without any is blank again; used so while sneaking, a card that is
     * linked to a storage system is not any more, and keeps the rest. Anything else it is pointed at is a paste or a corner. In
     * the off hand it waits for a pad or a machine to be placed, and comes along on every click into the air that the other hand
     * has no use for.
     */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack card = player.getItemInHand(hand);
        boolean unlinks = player.isSecondaryUseActive() && card.has(ModDataComponents.CARD_LINK.get());
        if (hand != InteractionHand.MAIN_HAND
                || getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE).getType() != HitResult.Type.MISS
                || (!unlinks && !card.has(ModDataComponents.MACHINE_CONFIG.get()) && !card.has(ModDataComponents.PAD_CONFIG.get()))) {
            return InteractionResultHolder.pass(card);
        }
        if (!level.isClientSide) {
            if (unlinks) {
                card.remove(ModDataComponents.CARD_LINK.get());
                feedback(player, "item.actualgenerators.config_card.unlinked");
            } else if (card.remove(ModDataComponents.PAD_AREA.get()) != null) {
                feedback(player, "item.actualgenerators.config_card.corners.cleared");
            } else {
                clear(card);
                feedback(player, "item.actualgenerators.config_card.cleared");
            }
        }
        player.getCooldowns().addCooldown(this, REST_TICKS);
        return InteractionResultHolder.sidedSuccess(card, level.isClientSide);
    }

    /** Blank again; what it is linked to it stays linked to. */
    public static void clear(ItemStack card) {
        card.remove(ModDataComponents.MACHINE_CONFIG.get());
        card.remove(ModDataComponents.PAD_CONFIG.get());
        card.remove(ModDataComponents.PAD_AREA.get());
    }

    /**
     * The card's question answered, on the server: the pad on {@code face} of the block at
     * {@code pos}, and with {@code flood} every pad block reachable from it face to face that has
     * a pad on the same side. A block with no pad on that side ends the walk there; a pad on a
     * network the player may not use is skipped and counted, one where the player may not
     * right-click is skipped and counted apart; and the card has to be in a hand.
     */
    public static void applyPad(ServerPlayer player, BlockPos pos, Direction face, boolean flood) {
        InteractionHand hand = InteractionHand.MAIN_HAND;
        PadSnapshot snapshot = player.getMainHandItem().get(ModDataComponents.PAD_CONFIG.get());
        if (snapshot == null) {
            hand = InteractionHand.OFF_HAND;
            snapshot = player.getOffhandItem().get(ModDataComponents.PAD_CONFIG.get());
        }
        if (snapshot == null || !player.canInteractWithBlock(pos, 4.0) || !Costly.allows(player)) {
            return;
        }
        LinkNetworkManager manager = LinkNetworkManager.get(player.server);
        PadSnapshot config = snapshot;
        InteractionHand holding = hand;
        // The network hears of them all at once: told of each, it told every pad on it every time.
        manager.quietly(() -> paste(player, holding, config, pos, face, flood));
        config.network().ifPresent(manager::settle);
    }

    private static void paste(ServerPlayer player, InteractionHand hand, PadSnapshot snapshot, BlockPos pos, Direction face,
                              boolean flood) {
        Level level = player.level();
        LinkNetworkManager manager = LinkNetworkManager.get(player.server);
        PadSnapshot.Applied applied = PadSnapshot.Applied.NONE;
        int foreign = 0;
        int refused = 0;
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(pos);
        queue.add(pos);
        int pads = 0;
        PadSnapshot.Parts parts = snapshot.parts(level.registryAccess());
        PadSupply supply = PadSupply.ofACard(player, player.getItemInHand(hand));
        while (!queue.isEmpty() && pads < FLOOD_LIMIT) {
            BlockPos at = queue.poll();
            PadFace pad = PadFace.at(level, at, face);
            if (pad == null) {
                continue;
            }
            pads++;
            if (!manager.lets(pad, player)) {
                foreign++;
            } else if (!mayTouch(player, hand, at, face)) {
                refused++;
            } else {
                manager.forgetTheLost(pad, player);
                applied = applied.plus(snapshot.applyTo(pad, supply, true, parts));
                if (applied.locked()) {
                    break;
                }
            }
            if (!flood) {
                break;
            }
            for (Direction side : Direction.values()) {
                BlockPos next = at.relative(side);
                if (seen.add(next)) {
                    queue.add(next);
                }
            }
        }
        boolean more = flood && queue.stream().anyMatch(at -> PadFace.at(level, at, face) != null);
        say(player, pasted(applied, foreign, refused, more));
    }

    /**
     * Whether the player may use the pad at {@code at} the way a right-click on it would: spawn
     * protection and the world border ({@code mayInteract}), and whatever a claim mod answers to
     * a right-click there (FTB Chunks and Open Parties and Claims both cancel
     * {@code RightClickBlock}). Asked of every pad, the clicked one too: the flood reaches pads
     * the player never clicked, and the payload names a position its client chose.
     */
    public static boolean mayTouch(ServerPlayer player, BlockPos at, Direction face) {
        return mayTouch(player, InteractionHand.MAIN_HAND, at, face);
    }

    private static boolean mayTouch(ServerPlayer player, InteractionHand hand, BlockPos at, Direction face) {
        if (!player.mayInteract(player.level(), at)) {
            return false;
        }
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), face, at, false);
        return !CommonHooks.onRightClickBlock(player, hand, at, hit).isCanceled();
    }

    /**
     * A pad was just placed by {@code player}: a card holding a pad in their off hand is applied to
     * it, network included, and the action bar says so as a paste does. A card off a network
     * they may not use puts nothing on it ({@link PadSnapshot#mayBeUsedBy}).
     */
    public static void applyOnPlacing(ServerPlayer player, PadFace face) {
        ItemStack card = player.getOffhandItem();
        PadSnapshot snapshot = card.getItem() instanceof ConfigCardItem ? card.get(ModDataComponents.PAD_CONFIG.get()) : null;
        if (snapshot == null) {
            return;
        }
        say(player, pasted(snapshot.applyTo(face, PadSupply.ofACard(player, card), true, snapshot.parts(player.registryAccess())), 0, 0));
    }

    public static List<Component> pasted(PadSnapshot.Applied applied, int foreign, int refused) {
        return pasted(applied, foreign, refused, false);
    }

    /**
     * What a paste came to, the most telling first.
     *
     * @param more whether the wall goes on behind the last pad one paste reaches
     */
    public static List<Component> pasted(PadSnapshot.Applied applied, int foreign, int refused, boolean more) {
        if (applied.locked()) {
            return List.of(Component.translatable(PadSnapshot.LOCKED_MESSAGE).withStyle(ChatFormatting.RED));
        }
        List<Component> facts = new ArrayList<>();
        facts.add(Component.translatable(Counted.key("item.actualgenerators.config_card.pad.pasted", applied.pads()), Numbers.sent(applied.pads())));
        if (more) {
            facts.add(Component.translatable("item.actualgenerators.config_card.pad.more", Numbers.sent(FLOOD_LIMIT)));
        }
        if (applied.lacksAnything()) {
            facts.add(Component.translatable("item.actualgenerators.config_card.pad.missing",
                    Numbers.sent(Math.max(applied.missingFilters(), applied.missingUpgrades()))));
        }
        if (foreign > 0) {
            facts.add(Component.translatable(PadAreaWindowText.FOREIGN, Numbers.sent(foreign)));
        }
        if (refused > 0) {
            facts.add(Component.translatable(PadAreaWindowText.REFUSED, Numbers.sent(refused)));
        }
        return facts;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        PadSnapshot pad = stack.get(ModDataComponents.PAD_CONFIG.get());
        PadArea area = stack.get(ModDataComponents.PAD_AREA.get());
        MachineConfigSnapshot setup = stack.get(ModDataComponents.MACHINE_CONFIG.get());
        boolean machine = setup != null;
        if (pad != null) {
            tooltip.add((pad.label().isEmpty()
                    ? Component.translatable(Counted.key("item.actualgenerators.config_card.tooltip.pad", pad.linkCount()),
                            Numbers.sent(pad.linkCount()))
                    : Component.translatable("item.actualgenerators.config_card.tooltip.pad.label", pad.label()))
                    .withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(Component.translatable(machine
                    ? "item.actualgenerators.config_card.tooltip.stored"
                    : "item.actualgenerators.config_card.tooltip.empty").withStyle(ChatFormatting.GRAY));
        }
        Block copied = setup == null ? null : setup.block();
        if (copied != null) {
            tooltip.add((setup.upgrades() == 0 ? copied.getName()
                    : Component.translatable(Counted.key("item.actualgenerators.config_card.tooltip.upgrades", setup.upgrades()), copied.getName(),
                            Numbers.sent(setup.upgrades()))).withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.translatable("item.actualgenerators.config_card.tooltip.off_hand").withStyle(ChatFormatting.GRAY));
        }
        if (area != null) {
            BlockPos first = area.first();
            tooltip.add(area.box()
                    .map(box -> PadAreaWindowText.titleOf(box.getXSpan(), box.getYSpan(), box.getZSpan()).copy())
                    .orElseGet(() -> Component.translatable("item.actualgenerators.config_card.tooltip.corner",
                            Numbers.place(first.getX(), first.getY(), first.getZ())))
                    .withStyle(ChatFormatting.AQUA));
        }
        if (pad != null) {
            tooltip.add(Component.translatable("item.actualgenerators.config_card.tooltip.many").withStyle(ChatFormatting.GRAY));
        }
        CardLink link = LinkedSystems.linkOf(stack);
        if (link != null) {
            tooltip.add(CostText.linkedAt(link).copy().withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.translatable("item.actualgenerators.config_card.tooltip.unlink").withStyle(ChatFormatting.GRAY));
        }
        if (pad != null || machine) {
            tooltip.add(Component.translatable(area != null
                    ? "item.actualgenerators.config_card.tooltip.corners.clear"
                    : "item.actualgenerators.config_card.tooltip.clear").withStyle(ChatFormatting.GRAY));
        }
    }

    private static void feedback(@Nullable Player player, String translationKey) {
        if (player != null) {
            player.displayClientMessage(Component.translatable(translationKey), true);
        }
    }
}
