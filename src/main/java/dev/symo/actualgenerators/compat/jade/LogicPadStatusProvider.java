package dev.symo.actualgenerators.compat.jade;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadSummary;
import dev.symo.actualgenerators.machine.TransferKind;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import java.util.Locale;

/** Each pad on a pad block: which network it is on, and what it does with each kind on each channel it is on. */
public class LogicPadStatusProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    public static final LogicPadStatusProvider INSTANCE = new LogicPadStatusProvider();

    private static final ResourceLocation UID =
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "logic_pad");

    private static final String KEY_PADS = "Pads";
    private static final String KEY_FACE = "Face";
    private static final String KEY_NETWORK = "Network";
    private static final String KEY_FOREIGN = "Foreign";
    private static final String KEY_CHANNELS = "Channels";
    private static final String KEY_CHANNEL = "Channel";
    private static final String KEY_KIND = "Kind";
    private static final String KEY_INSERT = "Insert";
    private static final String KEY_EXTRACT = "Extract";
    private static final String KEY_SIGNAL = "Signal";
    private static final String KEY_PAUSED = "Paused";
    private static final String KEY_MORE = "More";

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        if (!(accessor.getBlockEntity() instanceof LogicPadBlockEntity padBlock) || !(accessor.getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        PadSummary summary = PadSummary.of(padBlock, player);
        ListTag pads = new ListTag();
        for (PadSummary.Pad face : summary.pads()) {
            CompoundTag pad = new CompoundTag();
            pad.putByte(KEY_FACE, (byte) face.face().get3DDataValue());
            if (face.foreign()) {
                pad.putBoolean(KEY_FOREIGN, true);
            }
            if (face.network() != null) {
                pad.putString(KEY_NETWORK, face.network());
            }
            if (face.signal() > 0) {
                pad.putByte(KEY_SIGNAL, (byte) face.signal());
            }
            if (face.paused()) {
                pad.putBoolean(KEY_PAUSED, true);
            }
            ListTag channels = new ListTag();
            for (PadSummary.Line line : face.lines()) {
                CompoundTag tag = new CompoundTag();
                tag.putByte(KEY_CHANNEL, (byte) line.channel());
                tag.putByte(KEY_KIND, (byte) line.kind().ordinal());
                tag.putBoolean(KEY_INSERT, line.receives());
                tag.putBoolean(KEY_EXTRACT, line.sends());
                channels.add(tag);
            }
            pad.put(KEY_CHANNELS, channels);
            pads.add(pad);
        }
        data.put(KEY_PADS, pads);
        if (summary.more() > 0) {
            data.putInt(KEY_MORE, summary.more());
        }
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        for (Tag entry : accessor.getServerData().getList(KEY_PADS, Tag.TAG_COMPOUND)) {
            CompoundTag pad = (CompoundTag) entry;
            Component facing = Component.translatable("gui.actualgenerators.facing."
                    + Direction.from3DDataValue(pad.getByte(KEY_FACE)).getName());
            tooltip.add(pad.getBoolean(KEY_FOREIGN)
                    ? Component.translatable("jade.actualgenerators.link.pad.foreign", facing).withStyle(ChatFormatting.GRAY)
                    : pad.contains(KEY_NETWORK)
                    ? Component.translatable("jade.actualgenerators.link.pad", facing, pad.getString(KEY_NETWORK))
                    : Component.translatable("jade.actualgenerators.link.pad.unlinked", facing).withStyle(ChatFormatting.GRAY));
            if (pad.getBoolean(KEY_PAUSED)) {
                tooltip.add(Component.translatable("jade.actualgenerators.link.paused").withStyle(ChatFormatting.RED));
            }
            if (pad.contains(KEY_SIGNAL)) {
                tooltip.add(Component.translatable("jade.actualgenerators.link.signal", Numbers.grouped(pad.getByte(KEY_SIGNAL)))
                        .withStyle(ChatFormatting.RED));
            }
            for (Tag channelEntry : pad.getList(KEY_CHANNELS, Tag.TAG_COMPOUND)) {
                CompoundTag tag = (CompoundTag) channelEntry;
                tooltip.add(Component.translatable("jade.actualgenerators.link.channel",
                        Component.translatable("color.minecraft." + DyeColor.byId(tag.getByte(KEY_CHANNEL)).getName()),
                        Component.translatable("gui.actualgenerators.link.role." + roleKey(tag)),
                        Component.translatable("gui.actualgenerators.link.kind."
                                + TransferKind.byOrdinal(tag.getByte(KEY_KIND)).name().toLowerCase(Locale.ROOT)))
                        .withStyle(ChatFormatting.GRAY));
            }
        }
        int more = accessor.getServerData().getInt(KEY_MORE);
        if (more > 0) {
            tooltip.add(Component.translatable("jade.actualgenerators.link.more", Numbers.grouped(more)).withStyle(ChatFormatting.GRAY));
        }
    }

    private static String roleKey(CompoundTag tag) {
        boolean insert = tag.getBoolean(KEY_INSERT);
        boolean extract = tag.getBoolean(KEY_EXTRACT);
        if (insert && extract) {
            return "both";
        }
        return extract ? "sends" : "receives";
    }
}
