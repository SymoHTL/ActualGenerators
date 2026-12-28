package dev.symo.actualgenerators.menu;

import dev.symo.actualgenerators.machine.BeamSpeed;
import dev.symo.actualgenerators.processing.ParticleColliderBlockEntity;
import dev.symo.actualgenerators.registry.ModMenus;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;

/**
 * The Particle Collider's window: a plant's, with a gauge of the particle's speed where the others have their
 * progress. The gauge ends at the speed of light and has a mark where the batch lets its particle in; the speed
 * stands beside it, and the third line says the speed of the insertion until the particle has it.
 */
public class ParticleColliderMenu extends ChemicalPlantMenu {
    private static final int DATA_SPEED = ChemicalPlantMenu.DATA_SIZE;
    private static final int DATA_INSERTION = ChemicalPlantMenu.DATA_SIZE + 1;
    private static final int DATA_INSERTED = ChemicalPlantMenu.DATA_SIZE + 2;
    private static final int COLLIDER_DATA_SIZE = ChemicalPlantMenu.DATA_SIZE + 3;
    private static final int TICKS_A_SECOND = 20;

    /** Server side: reads live values straight off the machine. */
    public ParticleColliderMenu(int containerId, Inventory playerInventory, ParticleColliderBlockEntity machine) {
        this(containerId, playerInventory, machine, new ColliderData(machine));
    }

    /** Client side: values arrive through the container data sync. */
    public ParticleColliderMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        this(containerId, playerInventory, WindowBlock.read(playerInventory, extraData, ParticleColliderBlockEntity.class),
                new SimpleContainerData(COLLIDER_DATA_SIZE));
    }

    private ParticleColliderMenu(int containerId, Inventory playerInventory, ParticleColliderBlockEntity machine, ContainerData data) {
        super(ModMenus.PARTICLE_COLLIDER.get(), containerId, playerInventory, machine, data);
    }

    /** What the gauge shows. */
    public BeamSpeed particle() {
        return new BeamSpeed(data.get(DATA_SPEED), data.get(DATA_INSERTION), data.get(DATA_INSERTED) != 0);
    }

    @Override
    protected Component besideTheBar() {
        return BeamSpeed.text(particle().now());
    }

    /** What the gauge says when it is pointed at. */
    public List<Component> gaugeLines() {
        int top = BeamSpeed.thousandths(BeamSpeed.ofLight(((ParticleColliderBlockEntity) machine).top()));
        List<Component> lines = new ArrayList<>(particle().explained(Math.ceilDiv(ticksLeft(), TICKS_A_SECOND), top));
        lines.add(Component.translatable("gui.actualgenerators.collider.unit").withStyle(ChatFormatting.GRAY));
        return lines;
    }

    private static final class ColliderData extends PlantData<ParticleColliderBlockEntity> {
        private ColliderData(ParticleColliderBlockEntity machine) {
            super(machine, COLLIDER_DATA_SIZE);
        }

        @Override
        protected int own(int index) {
            return switch (index) {
                case DATA_SPEED -> machine.particle().now();
                case DATA_INSERTION -> machine.particle().insertion();
                case DATA_INSERTED -> machine.particle().inserted() ? 1 : 0;
                default -> super.own(index);
            };
        }
    }
}
