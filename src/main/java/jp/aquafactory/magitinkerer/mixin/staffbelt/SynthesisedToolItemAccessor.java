package jp.aquafactory.magitinkerer.mixin.staffbelt;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.stln.magitech.content.item.tool.toolitem.SynthesisedToolItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = SynthesisedToolItem.class, remap = false)
public interface SynthesisedToolItemAccessor {
    @Invoker("damage")
    void magitinkerer$damage(ItemStack stack, LivingEntity entity, Level level);
}
