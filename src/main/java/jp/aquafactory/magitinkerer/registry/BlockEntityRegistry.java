package jp.aquafactory.magitinkerer.registry;

import jp.aquafactory.magitinkerer.MagiTinkerer;
import jp.aquafactory.magitinkerer.block.mender.ManaDurumMenderBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class BlockEntityRegistry {
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MagiTinkerer.MOD_ID);

    @SuppressWarnings("DataFlowIssue") // この BlockEntity に DataFixer の型は不要。
    public static final Supplier<BlockEntityType<ManaDurumMenderBlockEntity>> MENDER_ENTITY =
            BLOCK_ENTITIES.register(BlockRegistry.MENDER.getId().getPath(),
                    () -> BlockEntityType.Builder.of(ManaDurumMenderBlockEntity::new, BlockRegistry.MENDER.get())
                            .build(null));

    private BlockEntityRegistry() {
    }

    public static void register(IEventBus bus) {
        BLOCK_ENTITIES.register(bus);
    }
}
