package jp.aquafactory.magitinkerer.datagen;

import jp.aquafactory.magitinkerer.MagiTinkerer;
import jp.aquafactory.magitinkerer.registry.BlockRegistry;
import jp.aquafactory.magitinkerer.registry.ItemRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.IronBarsBlock;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

final class MaterialModelProvider extends BlockStateProvider {
    MaterialModelProvider(PackOutput output, ExistingFileHelper existingFiles) {
        super(output, MagiTinkerer.MOD_ID, existingFiles);
    }

    @Override
    protected void registerStatesAndModels() {
        glass(BlockRegistry.MANEUVERING_COATED_GLASS.get(), BlockRegistry.MANEUVERING_COATED_GLASS_PANE.get());
        glass(BlockRegistry.RESTRAINT_COATED_GLASS.get(), BlockRegistry.RESTRAINT_COATED_GLASS_PANE.get());
        itemModels().basicItem(ItemRegistry.DURUSIUM_INGOT.get());
        itemModels().basicItem(ItemRegistry.SIGNUM_THREAD.get());
        itemModels().basicItem(ItemRegistry.SPATIAL_MIRROR.get());
        itemModels().basicItem(ItemRegistry.DIMENSIONAL_MIRROR.get());
        itemModels().basicItem(ItemRegistry.ISOLATED_STAFF_CAST_BELT.get());
        var wrenchId = ItemRegistry.WRENCH.getId();
        itemModels().withExistingParent(wrenchId.getPath(), mcLoc("item/handheld"))
                .texture("layer0", wrenchId.withPrefix("item/"));
        simpleBlockWithItem(BlockRegistry.MENDER.get(),
                models().getExistingFile(modLoc("block/mana_durum_mender")));
    }

    private void glass(Block block, IronBarsBlock pane) {
        var texture = blockTexture(block);
        simpleBlockWithItem(block, models().cubeAll(BuiltInRegistries.BLOCK.getKey(block).getPath(), texture)
                .renderType("translucent"));
        paneBlockWithRenderType(pane, texture, texture.withSuffix("_pane_top"), "translucent");
        itemModels().getBuilder(BuiltInRegistries.BLOCK.getKey(pane).getPath())
                .parent(itemModels().getExistingFile(mcLoc("item/generated")))
                .texture("layer0", texture);
    }
}
