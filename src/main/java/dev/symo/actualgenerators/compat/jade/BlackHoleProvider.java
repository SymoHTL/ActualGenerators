package dev.symo.actualgenerators.compat.jade;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.hole.BlackHoleEntity;
import dev.symo.actualgenerators.menu.ContainmentCellMenu;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** A black hole that nothing holds: how large it is, which every client knows. Where a pebble splits no client does. */
public class BlackHoleProvider implements IEntityComponentProvider {
    public static final BlackHoleProvider INSTANCE = new BlackHoleProvider();

    private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "black_hole");

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    @Override
    public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
        if (accessor.getEntity() instanceof BlackHoleEntity hole) {
            tooltip.add(ContainmentCellMenu.sizeLine((int) Math.round(hole.mass().size() * 10)));
        }
    }
}
