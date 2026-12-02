package jp.aquafactory.magitinkerer.mixin.staffbelt;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import jp.aquafactory.magitinkerer.item.staffbelt.StaffBeltCast;
import jp.aquafactory.magitinkerer.item.staffbelt.StaffBeltPerformance;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.stln.magitech.content.gui.overlay.RadialSpellMenuOverlay;
import net.stln.magitech.content.item.tool.toolitem.SpellCasterItem;
import net.stln.magitech.feature.magic.spell.ISpell;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(RadialSpellMenuOverlay.class)
abstract class RadialSpellMenuOverlayMixin {
    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/stln/magitech/feature/magic/spell/ISpell;getTooltip(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;)Ljava/util/List;"))
    private List<Component> magitinkerer$storedStaffTooltip(ISpell spell, Level level, LivingEntity caster,
                                                           ItemStack wand, Operation<List<Component>> original) {
        if (wand.getItem() instanceof SpellCasterItem || !(caster instanceof Player player)) {
            return original.call(spell, level, caster, wand);
        }
        ItemStack staff = StaffBeltCast.findUsableStoredStaff(player);
        return staff.isEmpty() ? original.call(spell, level, caster, wand)
                : StaffBeltPerformance.withStaff(player, staff, () -> original.call(spell, level, caster, staff));
    }
}
