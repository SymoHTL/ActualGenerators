package dev.symo.actualgenerators.compat.jade;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.multiblock.MultiblockControllerBlockEntity;
import dev.symo.actualgenerators.storage.StoreAddOnBlockEntity;
import dev.symo.actualgenerators.storage.StoreBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** Which store an add-on works for, or why it does nothing: another one of its kind is in there, or no store stands round it. */
public class AddOnStatusProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    public static final AddOnStatusProvider INSTANCE = new AddOnStatusProvider();

    private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "add_on");
    private static final String KEY_SERVES = "Serves";
    private static final String KEY_SPARE = "Spare";

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        if (accessor.getBlockEntity() instanceof StoreAddOnBlockEntity addOn) {
            StoreBlockEntity store = addOn.store();
            if (store != null) {
                data.putString(KEY_SERVES, store.getBlockState().getBlock().getDescriptionId());
            }
            data.putBoolean(KEY_SPARE, store == null
                    && MultiblockControllerBlockEntity.standingAround(accessor.getLevel(), accessor.getPosition()) instanceof StoreBlockEntity other && other.has(addOn.kind()));
        }
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        if (data.contains(KEY_SERVES)) {
            tooltip.add(Component.translatable("jade.actualgenerators.hatch.serves", Component.translatable(data.getString(KEY_SERVES)))
                    .withStyle(ChatFormatting.GRAY));
        } else if (data.contains(KEY_SPARE)) {
            tooltip.add(Component.translatable(data.getBoolean(KEY_SPARE) ? "jade.actualgenerators.add_on.spare" : "jade.actualgenerators.hatch.unformed")
                    .withStyle(ChatFormatting.RED));
        }
    }
}
