package jp.aquafactory.magitinkerer.mixin.staffbelt;

import jp.aquafactory.magitinkerer.item.staffbelt.StaffBeltPerformance;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.item.ItemStack;
import net.stln.magitech.feature.magic.MagicPerformanceHelper;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = MagicPerformanceHelper.class, remap = false)
abstract class MagicPerformanceMixin {
    @Inject(method = "getSpellAttributeValue", at = @At("HEAD"), cancellable = true)
    private static void magitinkerer$staffBeltAttributes(LivingEntity caster, @Nullable ItemStack wand,
                                                        Holder<Attribute> attribute, CallbackInfoReturnable<Double> result) {
        Double value = StaffBeltPerformance.getAttributeValue(caster, wand, attribute);
        if (value != null) {
            result.setReturnValue(value);
        }
    }
}
