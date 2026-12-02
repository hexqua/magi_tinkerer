package jp.aquafactory.magitinkerer.mixin.staffbelt;

import jp.aquafactory.magitinkerer.item.staffbelt.StaffBeltHeldCast;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.stln.magitech.feature.magic.charge.EntityChargeTickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = EntityChargeTickEvent.class, remap = false)
abstract class EntityChargeTickMixin {
    @Inject(method = "chargeTick", at = @At("HEAD"), cancellable = true)
    private static void magitinkerer$skipBeltChargeTick(EntityTickEvent.Pre event, CallbackInfo callback) {
        if (event.getEntity() instanceof ServerPlayer player && StaffBeltHeldCast.ownsCharge(player)) {
            callback.cancel();
        }
    }
}
