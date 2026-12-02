package jp.aquafactory.magitinkerer.mixin.staffbelt;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.stln.magitech.feature.magic.spell.Spell;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = Spell.class, remap = false)
public interface SpellEffectsAccessor {
    @Invoker("castVFX")
    void magitinkerer$castVfx(Level level, LivingEntity caster);

    @Invoker("tickVFX")
    void magitinkerer$tickVfx(Level level, LivingEntity caster, int ticks, boolean charging);

    @Invoker("endVFX")
    void magitinkerer$endVfx(Level level, LivingEntity caster);
}
