package jp.aquafactory.magitinkerer.item.wrench;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.stln.magitech.content.block.ChillerBlock;
import net.stln.magitech.content.block.HeatBurnerBlock;
import net.stln.magitech.content.block.ThermalManaFurnaceBlock;

import java.util.ArrayList;
import java.util.List;

record WrenchStructure(BlockPos pos, BlockState state) {
    static List<WrenchStructure> resolve(ServerLevel level, BlockPos clicked, BlockState state) {
        List<WrenchStructure> parts = new ArrayList<>();
        if (state.getBlock() instanceof ThermalManaFurnaceBlock) {
            var part = state.getValue(ThermalManaFurnaceBlock.PART);
            BlockPos lower = clicked.below(part.ordinal());
            for (var expected : ThermalManaFurnaceBlock.Part.values()) {
                BlockPos pos = lower.above(expected.ordinal());
                if (!level.isLoaded(pos)) {
                    return List.of();
                }
                BlockState candidate = level.getBlockState(pos);
                if (isMismatched(state, candidate) || candidate.getValue(ThermalManaFurnaceBlock.PART) != expected) {
                    return List.of();
                }
                parts.add(new WrenchStructure(pos, candidate));
            }
        } else if (state.getBlock() instanceof HeatBurnerBlock || state.getBlock() instanceof ChillerBlock) {
            var half = BlockStateProperties.DOUBLE_BLOCK_HALF;
            BlockPos lower = state.getValue(half) == DoubleBlockHalf.LOWER ? clicked : clicked.below();
            for (int height = 0; height < 2; height++) {
                BlockPos pos = lower.above(height);
                if (!level.isLoaded(pos)) {
                    return List.of();
                }
                BlockState candidate = level.getBlockState(pos);
                if (isMismatched(state, candidate)
                        || candidate.getValue(half) != (height == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER)) {
                    return List.of();
                }
                parts.add(new WrenchStructure(pos, candidate));
            }
        } else {
            parts.add(new WrenchStructure(clicked, state));
        }
        return parts;
    }

    private static boolean isMismatched(BlockState clicked, BlockState candidate) {
        return !candidate.is(clicked.getBlock())
                || clicked.getValue(BlockStateProperties.HORIZONTAL_FACING)
                != candidate.getValue(BlockStateProperties.HORIZONTAL_FACING);
    }
}
