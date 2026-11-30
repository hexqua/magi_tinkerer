package jp.aquafactory.magitinkerer.wrench;

import jp.aquafactory.magitinkerer.MagiTinkerer;
import jp.aquafactory.magitinkerer.wrench.client.WrenchOverlay;
import jp.aquafactory.magitinkerer.wrench.client.WrenchRotationEffects;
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

final class WrenchNetwork {
    // TODO: 表示本数を実機の負荷計測後に調整する。
    static final int MAX_SOLID_LINKS = 64;

    private WrenchNetwork() {
    }

    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(Links.TYPE, Links.CODEC,
                (payload, context) -> WrenchOverlay.receive(payload.dimension(), payload.links()));
        registrar.playToClient(RotationEffect.TYPE, RotationEffect.CODEC, (payload, context) ->
                WrenchRotationEffects.show(payload.dimension(), payload.center(), payload.height(),
                        payload.start(), payload.quarter(), payload.halfTurn()));
    }

    static void sendRotation(ServerLevel level, RotationEffect effect) {
        Vec3 center = effect.center();
        PacketDistributor.sendToPlayersNear(level, null, center.x, center.y, center.z, 24, effect);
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
                WrenchLink.CODEC.apply(ByteBufCodecs.list(MAX_SOLID_LINKS)), Links::links,
                Links::new);

        @Override
        public @NotNull Type<Links> type() {
            return TYPE;
        }
    }
}
