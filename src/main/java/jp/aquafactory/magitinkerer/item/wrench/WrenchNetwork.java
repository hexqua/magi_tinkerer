package jp.aquafactory.magitinkerer.item.wrench;

import jp.aquafactory.magitinkerer.MagiTinkerer;
import jp.aquafactory.magitinkerer.client.item.wrench.BattleWrenchEffects;
import jp.aquafactory.magitinkerer.client.item.wrench.WrenchOverlay;
import jp.aquafactory.magitinkerer.client.item.wrench.WrenchRotationEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public final class WrenchNetwork {
    public static final int LINK_SYNC_RADIUS = 32;
    public static final int MAX_SYNCED_LINKS = 64;


    private WrenchNetwork() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(Links.TYPE, Links.CODEC,
                (payload, context) -> WrenchOverlay.receive(payload.dimension(), payload.links()));
        registrar.playToClient(RotationEffect.TYPE, RotationEffect.CODEC, (payload, context) ->
                WrenchRotationEffects.show(payload.dimension(), payload.center(), payload.height(),
                        payload.start(), payload.quarter(), payload.halfTurn()));
        registrar.playToClient(BurstEffect.TYPE, BurstEffect.CODEC,
                (payload, context) -> BattleWrenchEffects.show(payload.dimension(), payload.center()));
    }

    static void sendRotation(ServerLevel level, RotationEffect effect) {
        Vec3 center = effect.center();
        PacketDistributor.sendToPlayersNear(level, null, center.x, center.y, center.z, 24, effect);
    }

    static void sendBurst(ServerLevel level, Vec3 center) {
        PacketDistributor.sendToPlayersNear(level, null, center.x, center.y, center.z, 32,
                new BurstEffect(level.dimension().location(), center));
    }

    private record BurstEffect(ResourceLocation dimension, Vec3 center) implements CustomPacketPayload {
        private static final Type<BurstEffect> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
                MagiTinkerer.MOD_ID, "battle_wrench_burst"));
        private static final StreamCodec<RegistryFriendlyByteBuf, BurstEffect> CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, BurstEffect::dimension,
                ByteBufCodecs.DOUBLE, effect -> effect.center.x,
                ByteBufCodecs.DOUBLE, effect -> effect.center.y,
                ByteBufCodecs.DOUBLE, effect -> effect.center.z,
                (dimension, x, y, z) -> new BurstEffect(dimension, new Vec3(x, y, z)));

        @Override
        public @NotNull Type<BurstEffect> type() {
            return TYPE;
        }
    }

    record RotationEffect(ResourceLocation dimension, BlockPos root, int height, Direction start, Direction quarter,
                          boolean halfTurn) implements CustomPacketPayload {
        static final Type<RotationEffect> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
                MagiTinkerer.MOD_ID, "wrench_rotation"));
        static final StreamCodec<RegistryFriendlyByteBuf, RotationEffect> CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, RotationEffect::dimension,
                BlockPos.STREAM_CODEC, RotationEffect::root,
                ByteBufCodecs.VAR_INT, RotationEffect::height,
                Direction.STREAM_CODEC, RotationEffect::start,
                Direction.STREAM_CODEC, RotationEffect::quarter,
                ByteBufCodecs.BOOL, RotationEffect::halfTurn,
                RotationEffect::new);

        Vec3 center() {
            return Vec3.atCenterOf(root).add(0, (height - 1) * 0.5, 0);
        }

        @Override
        public @NotNull Type<RotationEffect> type() {
            return TYPE;
        }
    }

    record Links(ResourceLocation dimension, List<WrenchLink> links) implements CustomPacketPayload {
        static final Type<Links> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
                MagiTinkerer.MOD_ID, "wrench_links"));
        static final StreamCodec<RegistryFriendlyByteBuf, Links> CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Links::dimension,
                WrenchLink.CODEC.apply(ByteBufCodecs.list(MAX_SYNCED_LINKS)), Links::links,
                Links::new);

        @Override
        public @NotNull Type<Links> type() {
            return TYPE;
        }
    }
}
