package jp.aquafactory.magitinkerer.client.item.wrench;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.stln.magitech.effect.visual.preset.PointVFX;
import net.stln.magitech.effect.visual.spawner.ElementParticles;
import net.stln.magitech.effect.visual.spawner.SquareParticles;
import net.stln.magitech.feature.element.Element;

public final class BattleWrenchEffects {
    private BattleWrenchEffects() {}

    public static void show(ResourceLocation dimension, Vec3 center) {
        var level = Minecraft.getInstance().level;
        if (level == null || !level.dimension().location().equals(dimension)) {
            return;
        }
        PointVFX.burst(level, center, Element.HOLLOW, SquareParticles::squareParticle, 10, 0.2F);
        PointVFX.burst(level, center, Element.HOLLOW, ElementParticles::riftParticle, 10, 0.1F);
    }
}
