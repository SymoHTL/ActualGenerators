package dev.symo.actualgenerators.network;

import dev.symo.actualgenerators.ActualGenerators;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.jetbrains.annotations.Nullable;

/** The mod's packets: each is a window telling the server something a click cannot carry. */
@EventBusSubscriber(modid = ActualGenerators.MODID)
public final class ModNetwork {
    /**
     * A client with another one is turned away when it joins, instead of reading what we send as something else. Raised with every
     * change of what goes over the wire ({@code frozen-wire-forms.txt}, gate {@code WireFormTests}).
     */
    public static final String PROTOCOL = "19";

    private ModNetwork() {
    }

    /**
     * The window a payload from a client acts through: the one the player has open, with the id
     * the payload names, and only while it is still theirs. Vanilla asks {@code stillValid} before
     * it hands a button click to a window and refuses a spectator; a payload is not a click, and a
     * picker left open by a guest the owner had just taken off the network still took a new
     * network's name and moved the owner's pad onto it. Every payload a client sends finds its
     * window here (gate: {@code checkPayloadsFindTheirWindowThroughModNetwork} in the build).
     */
    @Nullable
    public static <T extends AbstractContainerMenu> T openWindow(Player player, int containerId, Class<T> type) {
        AbstractContainerMenu open = player.containerMenu;
        return type.isInstance(open) && open.containerId == containerId && !player.isSpectator()
                && open.stillValid(player) ? type.cast(open) : null;
    }

    /** The player behind a payload that names no window: nobody where they are dead or only look on, as with a window. */
    @Nullable
    public static ServerPlayer whoActs(IPayloadContext context) {
        return context.player() instanceof ServerPlayer player && player.isAlive() && !player.isSpectator() ? player : null;
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL);
        registrar.playToServer(SetFilterPayload.TYPE, SetFilterPayload.STREAM_CODEC, SetFilterPayload::handle);
        registrar.playToServer(CreateNetworkPayload.TYPE, CreateNetworkPayload.STREAM_CODEC, CreateNetworkPayload::handle);
        registrar.playToServer(InviteMemberPayload.TYPE, InviteMemberPayload.STREAM_CODEC, InviteMemberPayload::handle);
        registrar.playToServer(RenameNetworkPayload.TYPE, RenameNetworkPayload.STREAM_CODEC, RenameNetworkPayload::handle);
        registrar.playToClient(PadAreaPayload.TYPE, PadAreaPayload.STREAM_CODEC, PadAreaPayload::handle);
        registrar.playToClient(MachineCardPayload.TYPE, MachineCardPayload.STREAM_CODEC, MachineCardPayload::handle);
        registrar.playToClient(OverviewLivePayload.TYPE, OverviewLivePayload.STREAM_CODEC, OverviewLivePayload::handle);
        registrar.playToClient(OverviewPadsPayload.TYPE, OverviewPadsPayload.STREAM_CODEC, OverviewPadsPayload::handle);
        registrar.playToClient(OpenPadPayload.TYPE, OpenPadPayload.STREAM_CODEC, OpenPadPayload::handle);
        registrar.playToClient(PickerSnapshotPayload.TYPE, PickerSnapshotPayload.STREAM_CODEC, PickerSnapshotPayload::handle);
        registrar.playToServer(SetPadNumberPayload.TYPE, SetPadNumberPayload.STREAM_CODEC, SetPadNumberPayload::handle);
        registrar.playToServer(SetPadLabelPayload.TYPE, SetPadLabelPayload.STREAM_CODEC, SetPadLabelPayload::handle);
        registrar.playToServer(DeletePadLabelPayload.TYPE, DeletePadLabelPayload.STREAM_CODEC, DeletePadLabelPayload::handle);
        registrar.playToServer(ImportPadConfigPayload.TYPE, ImportPadConfigPayload.STREAM_CODEC, ImportPadConfigPayload::handle);
        registrar.playToServer(ApplyPadConfigPayload.TYPE, ApplyPadConfigPayload.STREAM_CODEC, ApplyPadConfigPayload::handle);
        registrar.playToServer(OpenGearPayload.TYPE, OpenGearPayload.STREAM_CODEC, OpenGearPayload::handle);
        registrar.playToClient(ClipboardPayload.TYPE, ClipboardPayload.STREAM_CODEC, ClipboardPayload::handle);
        registrar.playToServer(SetChannelNamePayload.TYPE, SetChannelNamePayload.STREAM_CODEC, SetChannelNamePayload::handle);
        registrar.playToClient(ChannelNamesPayload.TYPE, ChannelNamesPayload.STREAM_CODEC, ChannelNamesPayload::handle);
        registrar.playToClient(ArcPayload.TYPE, ArcPayload.STREAM_CODEC, ArcPayload::handle);
        registrar.playToClient(BeamPayload.TYPE, BeamPayload.STREAM_CODEC, BeamPayload::handle);
        registrar.playToClient(HoleEventPayload.TYPE, HoleEventPayload.STREAM_CODEC, HoleEventPayload::handle);
        registrar.playToClient(EatenBlocksPayload.TYPE, EatenBlocksPayload.STREAM_CODEC, EatenBlocksPayload::handle);
        registrar.playToClient(WorkLightPayload.TYPE, WorkLightPayload.STREAM_CODEC, WorkLightPayload::handle);
        registrar.playToClient(TankFluidsPayload.TYPE, TankFluidsPayload.STREAM_CODEC, TankFluidsPayload::handle);
        registrar.playToClient(DepotListPayload.TYPE, DepotListPayload.STREAM_CODEC, DepotListPayload::handle);
        registrar.playToClient(CraftingGridPayload.TYPE, CraftingGridPayload.STREAM_CODEC, CraftingGridPayload::handle);
        registrar.playToServer(CraftingRecipePayload.TYPE, CraftingRecipePayload.STREAM_CODEC, CraftingRecipePayload::handle);
        registrar.playToServer(SetKeepPayload.TYPE, SetKeepPayload.STREAM_CODEC, SetKeepPayload::handle);
        registrar.playToServer(WindowBackPayload.TYPE, WindowBackPayload.STREAM_CODEC, WindowBackPayload::handle);
        registrar.playToClient(WindowLeadsBackPayload.TYPE, WindowLeadsBackPayload.STREAM_CODEC, WindowLeadsBackPayload::handle);
        registrar.playToClient(InventoryNewsPayload.TYPE, InventoryNewsPayload.STREAM_CODEC, InventoryNewsPayload::handle);
        registrar.playToClient(StatisticsPayload.TYPE, StatisticsPayload.STREAM_CODEC, StatisticsPayload::handle);
    }
}
