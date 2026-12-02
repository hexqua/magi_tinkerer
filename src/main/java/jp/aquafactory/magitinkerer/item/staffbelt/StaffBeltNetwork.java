package jp.aquafactory.magitinkerer.item.staffbelt;

import jp.aquafactory.magitinkerer.MagiTinkerer;
import jp.aquafactory.magitinkerer.client.item.staffbelt.StaffBeltChargeEffects;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.stln.magitech.feature.magic.spell.ISpell;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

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
        registrar.playToServer(CancelRequest.TYPE, CancelRequest.CODEC, (request, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                StaffBeltCharge.cancel(player);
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
        registrar.playToClient(ChargeEffect.TYPE, ChargeEffect.CODEC, (effect, context) -> {
            var level = context.player().level();
            if (level.isClientSide && level.getEntity(effect.casterId()) instanceof Player caster) {
                StaffBeltChargeEffects.play(caster, effect.phase(), effect.spell(), effect.staff(),
                        effect.hand().orElse(null));
            }
        });
        registrar.playToClient(ChargeCancelEffect.TYPE, ChargeCancelEffect.CODEC, (effect, context) -> {
            var level = context.player().level();
            if (level.isClientSide && level.getEntity(effect.casterId()) instanceof Player caster) {
                StaffBeltChargeEffects.stop(caster);
            }
        });
    }

    static void sendChargeEffect(ServerPlayer player, ChargePhase phase, ISpell spell, ItemStack staff,
                                 @Nullable InteractionHand hand) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                new ChargeEffect(player.getId(), phase, spell, staff.copy(), Optional.ofNullable(hand)));
    }

    static void sendChargeCancel(ServerPlayer player) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new ChargeCancelEffect(player.getId()));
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

    public record CancelRequest() implements CustomPacketPayload {
        public static final CancelRequest INSTANCE = new CancelRequest();
        private static final Type<CancelRequest> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(MagiTinkerer.MOD_ID, "staff_belt_cancel"));
        private static final StreamCodec<RegistryFriendlyByteBuf, CancelRequest> CODEC = StreamCodec.unit(INSTANCE);

        @Override
        public @NotNull Type<CancelRequest> type() {
            return TYPE;
        }
    }

    public enum ChargePhase {
        START,
        FINISH
    }

    private record ChargeEffect(int casterId, ChargePhase phase, ISpell spell, ItemStack staff,
                                Optional<InteractionHand> hand) implements CustomPacketPayload {
        private static final Type<ChargeEffect> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(MagiTinkerer.MOD_ID, "staff_belt_charge_effect"));
        private static final StreamCodec<RegistryFriendlyByteBuf, ChargePhase> PHASE_CODEC =
                StreamCodec.of(FriendlyByteBuf::writeEnum, buffer -> buffer.readEnum(ChargePhase.class));
        private static final StreamCodec<RegistryFriendlyByteBuf, InteractionHand> HAND_CODEC =
                StreamCodec.of(FriendlyByteBuf::writeEnum, buffer -> buffer.readEnum(InteractionHand.class));
        private static final StreamCodec<RegistryFriendlyByteBuf, ChargeEffect> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, ChargeEffect::casterId,
                PHASE_CODEC, ChargeEffect::phase,
                ISpell.STREAM_CODEC, ChargeEffect::spell,
                ItemStack.STREAM_CODEC, ChargeEffect::staff,
                HAND_CODEC.apply(ByteBufCodecs::optional), ChargeEffect::hand,
                ChargeEffect::new);

        @Override
        public @NotNull Type<ChargeEffect> type() {
            return TYPE;
        }
    }

    private record ChargeCancelEffect(int casterId) implements CustomPacketPayload {
        private static final Type<ChargeCancelEffect> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(MagiTinkerer.MOD_ID, "staff_belt_charge_cancel_effect"));
        private static final StreamCodec<RegistryFriendlyByteBuf, ChargeCancelEffect> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, ChargeCancelEffect::casterId, ChargeCancelEffect::new);

        @Override
        public @NotNull Type<ChargeCancelEffect> type() {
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
