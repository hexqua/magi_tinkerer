package jp.aquafactory.magitinkerer.item.staffbelt;

import jp.aquafactory.magitinkerer.MagiTinkerer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.stln.magitech.feature.magic.spell.ISpell;
import org.jetbrains.annotations.NotNull;

public final class StaffBeltNetwork {
    private StaffBeltNetwork() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(CastRequest.TYPE, CastRequest.CODEC, (request, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                StaffBeltCast.tryCast(player);
            }
        });
        registrar.playToClient(CastEffect.TYPE, CastEffect.CODEC, (effect, context) -> {
            var level = context.player().level();
            if (level.isClientSide && level.getEntity(effect.casterId()) instanceof Player caster
                    && !caster.isUsingItem() && StaffBeltItem.isStaff(effect.staff())) {
                StaffBeltPerformance.withStaff(caster, effect.staff(), () -> {
                    effect.spell().cast(level, caster, effect.staff(), null, false);
                    return true;
                });
            }
        });
    }

    public record CastRequest() implements CustomPacketPayload {
        public static final CastRequest INSTANCE = new CastRequest();
        private static final Type<CastRequest> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(MagiTinkerer.MOD_ID, "staff_belt_cast"));
        private static final StreamCodec<RegistryFriendlyByteBuf, CastRequest> CODEC = StreamCodec.unit(INSTANCE);

        @Override
        public @NotNull Type<CastRequest> type() {
            return TYPE;
        }
    }

    record CastEffect(int casterId, ISpell spell, ItemStack staff) implements CustomPacketPayload {
        private static final Type<CastEffect> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(MagiTinkerer.MOD_ID, "staff_belt_effect"));
        private static final StreamCodec<RegistryFriendlyByteBuf, CastEffect> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, CastEffect::casterId,
                ISpell.STREAM_CODEC, CastEffect::spell,
                ItemStack.STREAM_CODEC, CastEffect::staff,
                CastEffect::new);

        @Override
        public @NotNull Type<CastEffect> type() {
            return TYPE;
        }
    }
}
