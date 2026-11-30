package jp.aquafactory.magitinkerer.wrench;

import jp.aquafactory.magitinkerer.MagiTinkerer;
import jp.aquafactory.magitinkerer.wrench.client.WrenchOverlay;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jetbrains.annotations.NotNull;

import java.util.List;

final class WrenchNetwork {
    // TODO: 表示本数を実機の負荷計測後に調整する。
    static final int MAX_SOLID_LINKS = 64;

    private WrenchNetwork() {
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(Links.TYPE, Links.CODEC,
                (payload, context) -> WrenchOverlay.receive(payload.dimension(), payload.links()));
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
