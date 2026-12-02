package jp.aquafactory.magitinkerer.item.staffbelt;

import jp.aquafactory.magitinkerer.MagiTinkerer;
import jp.aquafactory.magitinkerer.client.item.staffbelt.FloatingStaffRenderer;
import jp.aquafactory.magitinkerer.client.item.staffbelt.StaffBeltHeldCastEffects;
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
                StaffBeltHeldCast.cancel(player);
            }
        });
        registrar.playToClient(CastEffect.TYPE, CastEffect.CODEC, (effect, context) -> {
            var level = context.player().level();
            if (level.isClientSide && level.getEntity(effect.casterId()) instanceof Player caster
                    && !caster.isUsingItem() && StaffBeltItem.isStaff(effect.staff())) {
                FloatingStaffRenderer.onInstantCast(caster);
                StaffBeltPerformance.withStaff(caster, effect.staff(), () -> {
                    effect.spell().cast(level, caster, effect.staff(), null, false);
                    return true;
                });
            }
        });
        registrar.playToClient(HeldCastEffect.TYPE, HeldCastEffect.CODEC, (effect, context) -> {
            var level = context.player().level();
            if (level.isClientSide && level.getEntity(effect.casterId()) instanceof Player caster) {
                if (effect.hand().isEmpty()) {
                    FloatingStaffRenderer.onHeldCast(caster, effect.phase(), effect.spell().getConfig().hasCharge());
                }
                StaffBeltHeldCastEffects.play(caster, effect.phase(), effect.spell(), effect.staff(),
                        effect.hand().orElse(null));
            }
        });
        registrar.playToClient(HeldCastCancelEffect.TYPE, HeldCastCancelEffect.CODEC, (effect, context) -> {
            var level = context.player().level();
            if (level.isClientSide && level.getEntity(effect.casterId()) instanceof Player caster) {
                FloatingStaffRenderer.onHeldCastCancelled(caster);
                StaffBeltHeldCastEffects.stop(caster);
            }
        });
    }

    static void sendHeldCastEffect(ServerPlayer player, HeldCastPhase phase, ISpell spell, ItemStack staff,
                                 @Nullable InteractionHand hand) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                new HeldCastEffect(player.getId(), phase, spell, staff.copy(), Optional.ofNullable(hand)));
    }

    static void sendHeldCastCancel(ServerPlayer player) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new HeldCastCancelEffect(player.getId()));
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

    public enum HeldCastPhase {
        START,
        FINISH
    }

    private record HeldCastEffect(int casterId, HeldCastPhase phase, ISpell spell, ItemStack staff,
                                Optional<InteractionHand> hand) implements CustomPacketPayload {
        private static final Type<HeldCastEffect> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(MagiTinkerer.MOD_ID, "staff_belt_charge_effect"));
        private static final StreamCodec<RegistryFriendlyByteBuf, HeldCastPhase> PHASE_CODEC =
                StreamCodec.of(FriendlyByteBuf::writeEnum, buffer -> buffer.readEnum(HeldCastPhase.class));
        private static final StreamCodec<RegistryFriendlyByteBuf, InteractionHand> HAND_CODEC =
                StreamCodec.of(FriendlyByteBuf::writeEnum, buffer -> buffer.readEnum(InteractionHand.class));
        private static final StreamCodec<RegistryFriendlyByteBuf, HeldCastEffect> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, HeldCastEffect::casterId,
                PHASE_CODEC, HeldCastEffect::phase,
                ISpell.STREAM_CODEC, HeldCastEffect::spell,
                ItemStack.STREAM_CODEC, HeldCastEffect::staff,
                HAND_CODEC.apply(ByteBufCodecs::optional), HeldCastEffect::hand,
                HeldCastEffect::new);

        @Override
        public @NotNull Type<HeldCastEffect> type() {
            return TYPE;
        }
    }

    private record HeldCastCancelEffect(int casterId) implements CustomPacketPayload {
        private static final Type<HeldCastCancelEffect> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(MagiTinkerer.MOD_ID, "staff_belt_charge_cancel_effect"));
        private static final StreamCodec<RegistryFriendlyByteBuf, HeldCastCancelEffect> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, HeldCastCancelEffect::casterId, HeldCastCancelEffect::new);

        @Override
        public @NotNull Type<HeldCastCancelEffect> type() {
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
