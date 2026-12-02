package jp.aquafactory.magitinkerer.mixin.staffbelt;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import jp.aquafactory.magitinkerer.item.staffbelt.StaffBeltCast;
import jp.aquafactory.magitinkerer.item.staffbelt.StaffBeltPerformance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.stln.magitech.content.gui.overlay.ManaGaugeOverlay;
import net.stln.magitech.content.item.tool.toolitem.SpellCasterItem;
import net.stln.magitech.feature.magic.spell.ISpell;
import net.stln.magitech.helper.ClientHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ManaGaugeOverlay.class)
abstract class ManaGaugeOverlayMixin {
    // HUD 表示条件のオフハンド判定。後続の手持ちスタック選択には介入しない。
    @Definition(id = "SpellCasterItem", type = SpellCasterItem.class)
    @Expression("? instanceof SpellCasterItem")
    @ModifyExpressionValue(method = "render", at = @At(value = "MIXINEXTRAS:EXPRESSION", ordinal = 1))
    private boolean magitinkerer$showWithStoredStaff(boolean original,
                                                   @Share("magitinkerer$storedStaff") LocalRef<ItemStack> storedStaff) {
        Player player = ClientHelper.getPlayer();
        if (original || player == null) {
            return original;
        }
        ItemStack staff = StaffBeltCast.findUsableStoredStaff(player);
        storedStaff.set(staff);
        return !staff.isEmpty();
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/stln/magitech/feature/magic/MagicPerformanceHelper;getEffectiveCost(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/stln/magitech/feature/magic/spell/ISpell;)F"))
    private float magitinkerer$storedStaffManaCost(LivingEntity caster, ItemStack wand, ISpell spell,
                                                 Operation<Float> original,
                                                 @Share("magitinkerer$storedStaff") LocalRef<ItemStack> storedStaff) {
        ItemStack staff = storedStaff.get();
        if (staff == null || staff.isEmpty() || wand.getItem() instanceof SpellCasterItem
                || !(caster instanceof Player player)) {
            return original.call(caster, wand, spell);
        }
        return StaffBeltPerformance.withStaff(player, staff, () -> original.call(caster, staff, spell));
    }
}
