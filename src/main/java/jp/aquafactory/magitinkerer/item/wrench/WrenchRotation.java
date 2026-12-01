package jp.aquafactory.magitinkerer.item.wrench;

import jp.aquafactory.magitinkerer.registry.SoundRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.stln.magitech.content.block.AbstractManaVesselBlock;
import net.stln.magitech.content.block.ChillerBlock;
import net.stln.magitech.content.block.DetanglerBlock;
import net.stln.magitech.content.block.EntanglerBlock;
import net.stln.magitech.content.block.HeatBurnerBlock;
import net.stln.magitech.content.block.ItemCollectorBlock;
import net.stln.magitech.content.block.ManaCollectorBlock;
import net.stln.magitech.content.block.ManaContainerBlock;
import net.stln.magitech.content.block.ManaPumpBlock;
import net.stln.magitech.content.block.ManaReceiverBlock;
import net.stln.magitech.content.block.ManaStranderBlock;
import net.stln.magitech.content.block.ThermalManaFurnaceBlock;
import net.stln.magitech.content.block.ZardiusCrucibleBlock;

import java.util.ArrayList;
import java.util.List;

final class WrenchRotation {
    private static final int SILENT_UPDATE = Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private WrenchRotation() {
    }

    static boolean supports(BlockState state) {
        return rotationKind(state) != null;
    }

    static boolean rotate(ServerLevel level, ServerPlayer player, List<WrenchStructure> parts, Direction face) {
        var kind = rotationKind(parts.getFirst().state());
        if (kind == null || level.captureBlockSnapshots) {
            return false;
        }

        List<BlockState> rotated = new ArrayList<>(parts.size());
        List<BlockSnapshot> snapshots = new ArrayList<>(parts.size());
        for (WrenchStructure part : parts) {
            BlockPos pos = part.pos();
            BlockState candidate = kind.apply(part.state(), face);
            if (parts.size() == 1 && candidate != part.state()) {
                candidate = Block.updateFromNeighbourShapes(candidate, level, pos);
            }
            if (candidate == part.state() || !level.mayInteract(player, pos)
                    || !candidate.is(part.state().getBlock())
                    || (parts.size() == 1 && !candidate.canSurvive(level, pos))
                    || !level.isUnobstructed(candidate, pos, CollisionContext.empty())) {
                return false;
            }
            rotated.add(candidate);
            snapshots.add(BlockSnapshot.create(level.dimension(), level, pos, SILENT_UPDATE));
        }

        // 隣接更新は全段の向きが揃ってから行う。
        int written = 0;
        try {
            for (int i = 0; i < parts.size(); i++) {
                if (!setSilently(level, parts.get(i).pos(), rotated.get(i))) {
                    return false;
                }
                written++;
            }
            boolean canceled = snapshots.size() == 1
                    ? EventHooks.onBlockPlace(player, snapshots.getFirst(), face)
                    : EventHooks.onMultiBlockPlace(player, snapshots, face);
            if (canceled) {
                return false;
            }
            written = 0;
        } finally {
            for (int i = written - 1; i >= 0; i--) {
                WrenchStructure part = parts.get(i);
                setSilently(level, part.pos(), part.state());
                refreshCapabilities(level, part);
            }
        }

        for (int i = 0; i < parts.size(); i++) {
            WrenchStructure part = parts.get(i);
            BlockPos pos = part.pos();
            level.markAndNotifyBlock(pos, level.getChunkAt(pos), part.state(), rotated.get(i), Block.UPDATE_ALL, 512);
            refreshCapabilities(level, part);
        }
        showRotation(level, parts, face, kind);
        return true;
    }

    private static void showRotation(ServerLevel level, List<WrenchStructure> parts, Direction face, Kind kind) {
        WrenchStructure root = parts.getFirst();
        Direction start = switch (kind) {
            case HORIZONTAL -> root.state().getValue(BlockStateProperties.HORIZONTAL_FACING);
            case DIRECTIONAL -> root.state().getValue(BlockStateProperties.FACING);
            case AXIS -> Direction.fromAxisAndDirection(root.state().getValue(BlockStateProperties.AXIS),
                    Direction.AxisDirection.POSITIVE);
        };
        boolean halfTurn = kind == Kind.DIRECTIONAL && start.getAxis() == face.getAxis();
        Direction axis = face;
        if (kind == Kind.HORIZONTAL) {
            axis = face == Direction.DOWN ? Direction.DOWN : Direction.UP;
        } else if (halfTurn) {
            // 反転には回転軸が一意に決まらないため、演出には向きと直交する軸を使う。
            axis = face.getAxis().isVertical() ? Direction.EAST : Direction.UP;
        }
        Direction quarter = Kind.rotateAroundFace(start, axis);
        var effect = new WrenchNetwork.RotationEffect(level.dimension().location(), root.pos(), parts.size(),
                start, quarter, halfTurn);
        Vec3 center = effect.center();
        level.playSound(null, center.x, center.y, center.z, SoundRegistry.WRENCH_ROTATE.get(),
                SoundSource.BLOCKS, 0.6F, 1.0F);
        WrenchNetwork.sendRotation(level, effect);
    }

    private static boolean setSilently(ServerLevel level, BlockPos pos, BlockState state) {
        int firstSnapshot = level.capturedBlockSnapshots.size();
        level.captureBlockSnapshots = true;
        try {
            return level.setBlock(pos, state, SILENT_UPDATE);
        } finally {
            level.captureBlockSnapshots = false;
            level.capturedBlockSnapshots.subList(firstSnapshot, level.capturedBlockSnapshots.size()).clear();
        }
    }

    private static void refreshCapabilities(ServerLevel level, WrenchStructure part) {
        level.invalidateCapabilities(part.pos());
        if (part.state().getBlock() instanceof ManaContainerBlock) {
            ManaContainerBlock.requestRebuildNetwork(level, part.pos(), false);
        }
    }

    private static Kind rotationKind(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof ZardiusCrucibleBlock || block instanceof HeatBurnerBlock
                || block instanceof ChillerBlock || block instanceof ThermalManaFurnaceBlock) {
            return Kind.HORIZONTAL;
        }
        if (block instanceof ManaPumpBlock || block instanceof ManaCollectorBlock || block instanceof ItemCollectorBlock
                || block instanceof ManaStranderBlock || block instanceof ManaReceiverBlock
                || block instanceof EntanglerBlock || block instanceof DetanglerBlock) {
            return Kind.DIRECTIONAL;
        }
        if (block instanceof AbstractManaVesselBlock) {
            return Kind.AXIS;
        }
        if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals("minecraft")) {
            return null;
        }
        if (block instanceof StairBlock || block instanceof AbstractFurnaceBlock) {
            return Kind.HORIZONTAL;
        }
        if (block instanceof DispenserBlock || block instanceof ObserverBlock) {
            return Kind.DIRECTIONAL;
        }
        return state.is(BlockTags.LOGS) && state.hasProperty(BlockStateProperties.AXIS) ? Kind.AXIS : null;
    }

    private enum Kind {
        HORIZONTAL, DIRECTIONAL, AXIS;

        BlockState apply(BlockState state, Direction face) {
            return switch (this) {
                case HORIZONTAL -> {
                    Rotation rotation = face == Direction.DOWN ? Rotation.COUNTERCLOCKWISE_90 : Rotation.CLOCKWISE_90;
                    var facing = BlockStateProperties.HORIZONTAL_FACING;
                    yield state.setValue(facing, rotation.rotate(state.getValue(facing)));
                }
                case DIRECTIONAL -> {
                    var facing = BlockStateProperties.FACING;
                    Direction old = state.getValue(facing);
                    Direction next = old.getAxis() == face.getAxis() ? old.getOpposite() : rotateAroundFace(old, face);
                    yield state.setValue(facing, next);
                }
                case AXIS -> {
                    var axis = BlockStateProperties.AXIS;
                    Direction.Axis old = state.getValue(axis);
                    if (old == face.getAxis()) {
                        yield state;
                    }
                    Direction positive = Direction.fromAxisAndDirection(old, Direction.AxisDirection.POSITIVE);
                    yield state.setValue(axis, rotateAroundFace(positive, face).getAxis());
                }
            };
        }

        private static Direction rotateAroundFace(Direction direction, Direction face) {
            return face.getAxisDirection() == Direction.AxisDirection.POSITIVE
                    ? direction.getClockWise(face.getAxis()) : direction.getCounterClockWise(face.getAxis());
        }
    }
}
