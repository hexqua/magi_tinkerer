package jp.aquafactory.magitinkerer.datagen;

import jp.aquafactory.magitinkerer.MagiTinkerer;
import jp.aquafactory.magitinkerer.registry.SoundRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.common.data.SoundDefinition.SoundType;
import net.neoforged.neoforge.common.data.SoundDefinitionsProvider;
import net.stln.magitech.content.sound.SoundInit;

final class MagiTinkererSoundDefinitions extends SoundDefinitionsProvider {
    MagiTinkererSoundDefinitions(PackOutput output, ExistingFileHelper existingFiles) {
        super(output, MagiTinkerer.MOD_ID, existingFiles);
    }

    @Override
    public void registerSounds() {
        add(SoundRegistry.WRENCH_ROTATE, definition()
                .subtitle("subtitles.magitinkerer.wrench_rotate")
                .with(sound(BuiltInRegistries.SOUND_EVENT.getKey(SoundInit.CRYSTAL_HIT.get()), SoundType.EVENT)));
    }
}
