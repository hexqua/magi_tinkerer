package jp.aquafactory.magitinkerer.item.wrench;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.stln.magitech.core.api.mana.flow.network.ConnectionMode;
import net.stln.magitech.core.api.mana.flow.network.NetworkSnapshot;
import net.stln.magitech.core.api.mana.flow.network.manager.ManaNetworkManager;

import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

public final class WrenchLinkIndex {
    private Set<NetworkSnapshot> indexed = Set.of();
    private final Map<Long, Set<WrenchLink>> links = new HashMap<>();

    public void updateFrom(ServerLevel level) {
        update(MagitechNetworkView.snapshots(ManaNetworkManager.get(level)));
    }

    public void update(List<NetworkSnapshot> snapshots) {
        Set<NetworkSnapshot> current = Collections.newSetFromMap(new IdentityHashMap<>());
        current.addAll(snapshots);
        if (indexed.equals(current)) {
            return;
        }
        indexed = current;
        links.clear();
        for (NetworkSnapshot snapshot : snapshots) {
            for (var edge : snapshot.networkTree().getEdges()) {
                if (edge.mode() == ConnectionMode.WIRELESS && !edge.parent().equals(edge.child())
                        && snapshot.waypoints().contains(edge.parent()) && snapshot.waypoints().contains(edge.child())) {
                    WrenchLink link = new WrenchLink(edge.parent(), edge.child());
                    add(link.first(), link);
                    add(link.second(), link);
                }
            }
        }
    }

    private void add(BlockPos pos, WrenchLink link) {
        links.computeIfAbsent(ChunkPos.asLong(pos), key -> new HashSet<>()).add(link);
    }

    public List<WrenchLink> near(BlockPos center, Predicate<BlockPos> visibleWaypoint) {
        int radius = WrenchNetwork.LINK_SYNC_RADIUS;
        Set<WrenchLink> nearby = new HashSet<>();
        for (int x = (center.getX() - radius) >> 4; x <= (center.getX() + radius) >> 4; x++) {
            for (int z = (center.getZ() - radius) >> 4; z <= (center.getZ() + radius) >> 4; z++) {
                nearby.addAll(links.getOrDefault(ChunkPos.asLong(x, z), Set.of()));
            }
        }
        return nearby.stream().filter(link -> center.distSqr(link.first()) <= radius * radius
                        && center.distSqr(link.second()) <= radius * radius)
                .sorted(Comparator.comparingDouble((WrenchLink link) ->
                                Math.min(center.distSqr(link.first()), center.distSqr(link.second())))
                        .thenComparingLong(link -> link.first().asLong())
                        .thenComparingLong(link -> link.second().asLong()))
                .filter(link -> visibleWaypoint.test(link.first()) && visibleWaypoint.test(link.second()))
                .limit(WrenchNetwork.MAX_SYNCED_LINKS).toList();
    }
}
