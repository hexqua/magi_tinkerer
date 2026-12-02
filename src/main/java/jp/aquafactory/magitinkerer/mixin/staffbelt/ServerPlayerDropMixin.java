package jp.aquafactory.magitinkerer.mixin.staffbelt;

import jp.aquafactory.magitinkerer.item.staffbelt.StaffBeltHeldCast;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerDropMixin {
    @Inject(method = "drop(Z)Z", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Inventory;removeFromSelected(Z)Lnet/minecraft/world/item/ItemStack;"))
    private void magitinkerer$settleBeforeDrop(boolean dropStack, CallbackInfoReturnable<Boolean> callback) {
        StaffBeltHeldCast.beforeDropSelected((ServerPlayer) (Object) this);
    }
}
