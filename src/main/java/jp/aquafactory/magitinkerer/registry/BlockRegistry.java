package jp.aquafactory.magitinkerer.registry;

import jp.aquafactory.magitinkerer.MagiTinkerer;
import jp.aquafactory.magitinkerer.block.mender.ManaDurumMenderBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.stln.magitech.content.block.BlockInit;

public final class BlockRegistry {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MagiTinkerer.MOD_ID);

    public static final DeferredBlock<TransparentBlock> MANEUVERING_COATED_GLASS = glass("maneuvering_coated_glass");
    public static final DeferredBlock<IronBarsBlock> MANEUVERING_COATED_GLASS_PANE = pane("maneuvering_coated_glass_pane");
    public static final DeferredBlock<TransparentBlock> RESTRAINT_COATED_GLASS = glass("restraint_coated_glass");
    public static final DeferredBlock<IronBarsBlock> RESTRAINT_COATED_GLASS_PANE = pane("restraint_coated_glass_pane");
    public static final DeferredBlock<ManaDurumMenderBlock> MENDER = BLOCKS.registerBlock("mana_durum_mender", ManaDurumMenderBlock::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE).sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(state -> 5).noOcclusion());

    private BlockRegistry() {
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
    }

    private static DeferredBlock<TransparentBlock> glass(String name) {
        return BLOCKS.register(name, () -> new TransparentBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS)
                .sound(BlockInit.CRYSTAL_SOUND)));
    }

    private static DeferredBlock<IronBarsBlock> pane(String name) {
        return BLOCKS.register(name, () -> new IronBarsBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS_PANE)
                .sound(BlockInit.CRYSTAL_SOUND)));
    }
}
