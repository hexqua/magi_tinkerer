package jp.aquafactory.magitinkerer.item.wrench;

import jp.aquafactory.magitinkerer.MagiTinkerer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.stln.magitech.core.api.mana.flow.network.connectable.IManaWirelessWaypoint;

import java.util.IdentityHashMap;
import java.util.Map;

@EventBusSubscriber(modid = MagiTinkerer.MOD_ID)
final class WrenchLinkSync {
    private static final int SYNC_INTERVAL = 10;
    private static final Map<ServerLevel, WrenchLinkIndex> INDEXES = new IdentityHashMap<>();

    private WrenchLinkSync() {
    }

    @SubscribeEvent
    public static void sync(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % SYNC_INTERVAL != 0) {
            return;
        }
        var holders = level.players().stream().filter(WrenchInteraction::isHeld).toList();
        if (holders.isEmpty()) {
            INDEXES.remove(level);
            return;
        }
        WrenchLinkIndex index = INDEXES.computeIfAbsent(level, key -> new WrenchLinkIndex());
        index.updateFrom(level);
        for (var player : holders) {
            var links = index.near(player.blockPosition(), pos -> player.getChunkTrackingView()
                    .contains(new ChunkPos(pos)) && !player.connection.chunkSender.isPending(ChunkPos.asLong(pos))
                    && isWirelessWaypoint(level, pos));
            PacketDistributor.sendToPlayer(player, new WrenchNetwork.Links(level.dimension().location(), links));
        }
    }

    private static boolean isWirelessWaypoint(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockState(pos).getBlock() instanceof IManaWirelessWaypoint;
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            INDEXES.remove(level);
        }
    }
}
