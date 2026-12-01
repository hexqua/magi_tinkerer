package jp.aquafactory.magitinkerer.client.item.wrench;

import jp.aquafactory.magitinkerer.MagiTinkerer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.stln.magitech.effect.visual.TrailRenderHelper;
import net.stln.magitech.effect.visual.preset.PresetHelper;
import net.stln.magitech.effect.visual.spawner.SquareParticles;
import net.stln.magitech.effect.visual.trail.TrailData;
import net.stln.magitech.effect.visual.trail.TrailRenderer;
import net.stln.magitech.feature.element.Element;
import team.lodestar.lodestone.systems.rendering.trail.TrailPointBuilder;

import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(modid = MagiTinkerer.MOD_ID, value = Dist.CLIENT)
public final class WrenchRotationEffects {
    private static final int SWEEP_TICKS = 8;
    private static final int POINT_LIFETIME = 9;
    private static final int POINTS_PER_TICK = 4;
    private static final double RADIUS = 0.92;
    private static final List<Arc> ARCS = new ArrayList<>();

    private WrenchRotationEffects() {
    }

    public static void show(ResourceLocation dimension, Vec3 center, int height,
                            Direction start, Direction quarter, boolean halfTurn) {
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level == null || !dimension.equals(level.dimension().location())) {
            return;
        }
        Vec3 radial = Vec3.atLowerCornerOf(start.getNormal());
        Vec3 normal = radial.cross(Vec3.atLowerCornerOf(quarter.getNormal()));
        Vec3 toCamera = minecraft.gameRenderer.getMainCamera().getPosition().subtract(center);
        double depth = toCamera.dot(normal);
        Vec3 near = toCamera.subtract(normal.scale(depth)).normalize();
        if (near.equals(Vec3.ZERO)) {
            near = radial;
        }

        // 回転面を保ち、弧の中央を手前に置く。軸に沿って見るときは手前の表面まで回転面を寄せる。
        double viewAlongAxis = Mth.clamp(2.5 * depth / Math.max(1, toCamera.length()), -1, 1);
        double halfExtent = normal.y == 0 ? 0.5 : height * 0.5;
        Vec3 visibleCenter = center.add(normal.scale((halfExtent + 0.12) * viewAlongAxis));
        double angle = halfTurn ? Math.PI : Math.PI / 2;
        Vec3 arcStart = near.scale(Math.cos(angle / 2)).subtract(normal.cross(near).scale(Math.sin(angle / 2)));
        var arc = new Arc(level, visibleCenter, arcStart.scale(RADIUS), normal.cross(arcStart).scale(RADIUS), angle);
        arc.advance();
        ARCS.add(arc);
        TrailRenderer.add(new TrailData(level, TrailRenderHelper.defaultBuilderFunc(), arc.trail,
                Element.MANA.getPrimary(), Element.MANA.getSecondary(), 0.22F, 0.95F));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        if (!minecraft.isPaused()) {
            ARCS.removeIf(arc -> arc.level != minecraft.level || arc.advance());
        }
    }

    private static final class Arc {
        private final ClientLevel level;
        private final Vec3 center;
        private final Vec3 start;
        private final Vec3 quarter;
        private final double angle;
        private final TrailPointBuilder trail = TrailPointBuilder.create(POINT_LIFETIME);
        private int step;

        private Arc(ClientLevel level, Vec3 center, Vec3 start, Vec3 quarter, double angle) {
            this.level = level;
            this.center = center;
            this.start = start;
            this.quarter = quarter;
            this.angle = angle;
            trail.addTrailPoint(center.add(start));
        }

        private boolean advance() {
            step++;
            Vec3 point = center;
            for (int i = 1; i <= POINTS_PER_TICK; i++) {
                double radians = angle * (step - 1 + (double) i / POINTS_PER_TICK) / SWEEP_TICKS;
                point = center.add(start.scale(Math.cos(radians))).add(quarter.scale(Math.sin(radians)));
                trail.addTrailPoint(point);
            }
            if (step % 2 == 0) {
                var particle = SquareParticles.squareShrinkParticle(level, point, Element.MANA);
                PresetHelper.modify(particle, builder -> builder.setLifetime(POINT_LIFETIME)).spawnParticles();
            }
            return step == SWEEP_TICKS;
        }
    }
}
