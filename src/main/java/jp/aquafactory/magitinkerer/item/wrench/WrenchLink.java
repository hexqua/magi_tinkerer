package jp.aquafactory.magitinkerer.item.wrench;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

public record WrenchLink(BlockPos first, BlockPos second) {
    static final StreamCodec<RegistryFriendlyByteBuf, WrenchLink> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, WrenchLink::first,
            BlockPos.STREAM_CODEC, WrenchLink::second,
            WrenchLink::new);

    public WrenchLink {
        if (first.asLong() > second.asLong()) {
            BlockPos swap = first;
            first = second;
            second = swap;
        }
    }
}
