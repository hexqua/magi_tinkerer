package jp.aquafactory.magitinkerer.compat.bettercombat.network;

import jp.aquafactory.magitinkerer.MagiTinkerer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

public record AttackComboSync(long sequence, int nextCombo, boolean rejected) implements CustomPacketPayload {
    public static final Type<AttackComboSync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            MagiTinkerer.MOD_ID, "attack_combo_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AttackComboSync> CODEC = StreamCodec.of(
            (buffer, sync) -> {
                buffer.writeVarLong(sync.sequence);
                buffer.writeVarInt(sync.nextCombo);
                buffer.writeBoolean(sync.rejected);
            }, buffer -> new AttackComboSync(buffer.readVarLong(), buffer.readVarInt(), buffer.readBoolean()));

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
