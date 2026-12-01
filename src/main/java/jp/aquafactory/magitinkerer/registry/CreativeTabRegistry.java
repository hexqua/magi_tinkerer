package jp.aquafactory.magitinkerer.registry;

import jp.aquafactory.magitinkerer.MagiTinkerer;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class CreativeTabRegistry {
    private static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MagiTinkerer.MOD_ID);

    static {
        CREATIVE_TABS.register("materials", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.magitinkerer.materials"))
                .icon(ItemRegistry.DURUSIUM_INGOT::toStack)
                .displayItems((parameters, output) -> {
                    output.accept(ItemRegistry.DURUSIUM_INGOT.get());
                    output.accept(ItemRegistry.MANEUVERING_COATED_GLASS.get());
                    output.accept(ItemRegistry.MANEUVERING_COATED_GLASS_PANE.get());
                    output.accept(ItemRegistry.RESTRAINT_COATED_GLASS.get());
                    output.accept(ItemRegistry.RESTRAINT_COATED_GLASS_PANE.get());
                    output.accept(ItemRegistry.MENDER_ITEM.get());
                    output.accept(ItemRegistry.SIGNUM_THREAD.get());
                    output.accept(ItemRegistry.SPATIAL_MIRROR.get());
                    output.accept(ItemRegistry.DIMENSIONAL_MIRROR.get());
                    output.accept(ItemRegistry.WRENCH.get());
                    output.accept(ItemRegistry.BATTLE_WRENCH.get());
                })
                .build());
    }

    private CreativeTabRegistry() {
    }

    public static void register(IEventBus bus) {
        CREATIVE_TABS.register(bus);
    }
}
