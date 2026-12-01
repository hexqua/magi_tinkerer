package jp.aquafactory.magitinkerer.mixin.wrench;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import jp.aquafactory.magitinkerer.item.wrench.BattleWrenchAttack;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
public abstract class PlayerAttackMixin {
    @WrapMethod(method = "attack")
    private void magitinkerer$withSwing(Entity target, Operation<Void> original) {
        BattleWrenchAttack.vanillaSwing((Player) (Object) this, () -> original.call(target));
    }

    @WrapOperation(method = "attack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean magitinkerer$directHit(Entity target, DamageSource source, float amount,
                                         Operation<Boolean> original) {
        return BattleWrenchAttack.physicalHit((Player) (Object) this, target, source,
                () -> original.call(target, source, amount));
    }
}
