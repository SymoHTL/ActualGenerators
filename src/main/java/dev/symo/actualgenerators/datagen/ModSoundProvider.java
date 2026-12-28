package dev.symo.actualgenerators.datagen;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.registry.ModSounds;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.common.data.SoundDefinitionsProvider;
import net.neoforged.neoforge.registries.DeferredHolder;

/** {@code sounds.json}: every sound of ours with its one clip and its subtitle. */
public final class ModSoundProvider extends SoundDefinitionsProvider {
    public ModSoundProvider(PackOutput output, ExistingFileHelper existingFileHelper) {
        super(output, ActualGenerators.MODID, existingFileHelper);
    }

    @Override
    public void registerSounds() {
        for (DeferredHolder<SoundEvent, ? extends SoundEvent> sound : ModSounds.SOUND_EVENTS.getEntries()) {
            ResourceLocation id = sound.getId();
            add(id, definition().subtitle(ModSounds.subtitle(id))
                    .with(sound(id.withPath(ModSounds.file(id))).attenuationDistance(ModSounds.reach(sound.get()))));
        }
    }
}
