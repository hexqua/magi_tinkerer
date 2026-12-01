package jp.aquafactory.magitinkerer.item.wrench;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.stln.magitech.core.api.mana.flow.network.ConnectionMode;
import net.stln.magitech.core.api.mana.flow.network.connectable.IManaWirelessWaypoint;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

public final class WrenchLinkCandidates {
    private WrenchLinkCandidates() {
    }

    public static @Nullable IManaWirelessWaypoint waypoint(Level level, BlockPos pos) {
        if (!level.isInWorldBounds(pos) || !level.isLoaded(pos)) {
            return null;
        }
        var state = level.getBlockState(pos);
        return state.getBlock() instanceof IManaWirelessWaypoint waypoint
                && waypoint.getConnectableModes(state).contains(ConnectionMode.WIRELESS) ? waypoint : null;
    }

    public static List<Candidate> find(Level level, BlockPos origin, int limit, Predicate<BlockPos> eligible) {
        var source = waypoint(level, origin);
        if (source == null || limit == 0) {
            return List.of();
        }
        int range = source.getRange();
        List<BlockPos> destinations = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-range, -range, -range),
                origin.offset(range, range, range))) {
            if (pos.equals(origin)) {
                continue;
            }
            var target = waypoint(level, pos);
            if (target != null && insideRange(origin, pos, target.getRange()) && eligible.test(pos)) {
                destinations.add(pos.immutable());
            }
        }
        destinations.sort(Comparator.comparingDouble((BlockPos pos) -> origin.distSqr(pos))
                .thenComparingLong(BlockPos::asLong));
        List<Candidate> candidates = new ArrayList<>();
        for (BlockPos pos : destinations) {
            if (!hasLoadedChunksBetween(level, origin, pos)) {
                continue;
            }
            boolean outward = clearPath(level, origin, pos);
            boolean inward = clearPath(level, pos, origin);
            if (outward || inward) {
                candidates.add(new Candidate(pos, outward != inward));
                if (candidates.size() == limit) {
                    break;
                }
            }
        }
        return candidates;
    }

    private static boolean insideRange(BlockPos origin, BlockPos destination, int range) {
        return Math.abs(origin.getX() - destination.getX()) <= range
                && Math.abs(origin.getY() - destination.getY()) <= range
                && Math.abs(origin.getZ() - destination.getZ()) <= range;
    }

    private static boolean hasLoadedChunksBetween(Level level, BlockPos origin, BlockPos destination) {
        var start = new ChunkPos(origin);
        var end = new ChunkPos(destination);
        var chunks = level.getChunkSource();
        for (int x = Math.min(start.x, end.x); x <= Math.max(start.x, end.x); x++) {
            for (int z = Math.min(start.z, end.z); z <= Math.max(start.z, end.z); z++) {
                if (!chunks.hasChunk(x, z)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean clearPath(Level level, BlockPos origin, BlockPos destination) {
        Vec3 start = Vec3.atCenterOf(origin);
        Vec3 end = Vec3.atCenterOf(destination);
        Vec3 inset = end.subtract(start).normalize().scale(0.5);
        return level.clip(new ClipContext(start.add(inset), end.subtract(inset),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()))
                .getType() == HitResult.Type.MISS;
    }

    public record Candidate(BlockPos destination, boolean unstable) {
    }
}
