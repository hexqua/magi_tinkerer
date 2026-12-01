package jp.aquafactory.magitinkerer.registry;

import jp.aquafactory.magitinkerer.MagiTinkerer;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class SoundRegistry {
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, MagiTinkerer.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> WRENCH_ROTATE =
            SOUNDS.register("wrench_rotate", SoundEvent::createVariableRangeEvent);

    private SoundRegistry() {
    }

    public static void register(IEventBus bus) {
        SOUNDS.register(bus);
    }
}
