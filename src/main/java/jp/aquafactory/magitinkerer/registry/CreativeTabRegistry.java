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
                .icon(BlockRegistry.MENDER::toStack)
                .displayItems(CreativeTabRegistry::displayItems)
                .build());
    }

    private static void displayItems(CreativeModeTab.ItemDisplayParameters parameters, CreativeModeTab.Output output) {
        addNormalBlocks(output);
        addDevices(output);
        addMaterialItems(output);
        addTools(output);
        addCurios(output);
    }

    private static void addNormalBlocks(CreativeModeTab.Output output) {
        output.accept(BlockRegistry.MANEUVERING_COATED_GLASS.get());
        output.accept(BlockRegistry.MANEUVERING_COATED_GLASS_PANE.get());
        output.accept(BlockRegistry.RESTRAINT_COATED_GLASS.get());
        output.accept(BlockRegistry.RESTRAINT_COATED_GLASS_PANE.get());
    }

    private static void addDevices(CreativeModeTab.Output output) {
        output.accept(BlockRegistry.MENDER.get());
    }

    private static void addMaterialItems(CreativeModeTab.Output output) {
        output.accept(ItemRegistry.DURUSIUM_INGOT.get());
    }

    private static void addTools(CreativeModeTab.Output output) {
        output.accept(ItemRegistry.WRENCH.get());
        output.accept(ItemRegistry.BATTLE_WRENCH.get());
        output.accept(ItemRegistry.SIGNUM_THREAD.get());
        output.accept(ItemRegistry.SPATIAL_MIRROR.get());
        output.accept(ItemRegistry.DIMENSIONAL_MIRROR.get());
    }

    private static void addCurios(CreativeModeTab.Output output) {
        output.accept(ItemRegistry.ISOLATED_STAFF_CAST_BELT.get());
    }

    private CreativeTabRegistry() {
    }

    public static void register(IEventBus bus) {
        CREATIVE_TABS.register(bus);
    }
}
