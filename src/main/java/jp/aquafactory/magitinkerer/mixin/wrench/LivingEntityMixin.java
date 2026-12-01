package jp.aquafactory.magitinkerer.mixin.wrench;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import jp.aquafactory.magitinkerer.item.wrench.BattleWrenchAttack;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @WrapOperation(method = "hurt", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/common/CommonHooks;onDamageBlock(Lnet/minecraft/world/entity/LivingEntity;Lnet/neoforged/neoforge/common/damagesource/DamageContainer;Z)Lnet/neoforged/neoforge/event/entity/living/LivingShieldBlockEvent;"))
    private LivingShieldBlockEvent magitinkerer$shieldContact(LivingEntity target, DamageContainer damage,
                                                            boolean blocked, Operation<LivingShieldBlockEvent> original) {
        var event = original.call(target, damage, blocked);
        if (event.getBlocked() && event.getBlockedDamage() > 0) {
            BattleWrenchAttack.onShieldBlock(target, damage.getSource());
        }
        return event;
    }
}
