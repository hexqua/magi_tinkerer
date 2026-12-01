package jp.aquafactory.magitinkerer.client.item.wrench;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import jp.aquafactory.magitinkerer.MagiTinkerer;
import jp.aquafactory.magitinkerer.config.ClientConfig;
import jp.aquafactory.magitinkerer.item.wrench.WrenchInteraction;
import jp.aquafactory.magitinkerer.item.wrench.WrenchLink;
import jp.aquafactory.magitinkerer.item.wrench.WrenchLinkCandidates;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@EventBusSubscriber(modid = MagiTinkerer.MOD_ID, value = Dist.CLIENT)
public final class WrenchOverlay {
    private static final int FADE_TICKS = 5;
    private static final int DASH_CYCLE_TICKS = 8;

    private static @Nullable ClientLevel currentLevel;
    private static @Nullable BlockPos lastTarget;
    private static int ticksUntilSearch;
    private static int linger;
    private static int dashTick;
    private static Set<WrenchLink> syncedLinks = Set.of();
    private static List<Prediction> candidates = List.of();
    private static final List<WrenchLink> visibleLinks = new ArrayList<>();
    private static final List<Prediction> visibleCandidates = new ArrayList<>();
    private static final Map<WrenchLink, Fade> solidFades = new HashMap<>();
    private static final Map<Prediction, Fade> candidateFades = new HashMap<>();

    private WrenchOverlay() {
    }

    public static void receive(ResourceLocation dimension, List<WrenchLink> links) {
        var level = observeHeldWrench(Minecraft.getInstance());
        if (level == null || !dimension.equals(level.dimension().location())) {
            return;
        }
        syncedLinks = new LinkedHashSet<>(links);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        var level = observeHeldWrench(minecraft);
        if (currentLevel == null || minecraft.isPaused()) {
            return;
        }
        visibleLinks.clear();
        visibleCandidates.clear();
        var player = minecraft.player;
        if (level != null && player != null) {
            selectVisibleLinks(player.blockPosition());
            updateCandidates(minecraft, level);
            for (Prediction candidate : candidates) {
                if (!syncedLinks.contains(candidate.link())) {
                    visibleCandidates.add(candidate);
                }
            }
        }
        advanceFades(solidFades, visibleLinks);
        advanceFades(candidateFades, visibleCandidates);
        dashTick = (dashTick + 1) % DASH_CYCLE_TICKS;
    }

    private static void selectVisibleLinks(BlockPos center) {
        int radius = ClientConfig.SOLID_RADIUS.get();
        int limit = ClientConfig.MAX_SOLID_LINKS.get();
        if (radius == 0 || limit == 0) {
            return;
        }
        int radiusSquared = radius * radius;
        for (WrenchLink link : syncedLinks) {
            if (center.distSqr(link.first()) <= radiusSquared && center.distSqr(link.second()) <= radiusSquared) {
                visibleLinks.add(link);
                if (visibleLinks.size() == limit) {
                    break;
                }
            }
        }
    }

    private static void updateCandidates(Minecraft minecraft, ClientLevel level) {
        int limit = ClientConfig.MAX_CANDIDATES.get();
        if (limit == 0) {
            clearPrediction();
            return;
        }
        BlockPos target = aimedBlock(minecraft);
        if (target != null && WrenchLinkCandidates.waypoint(level, target) != null) {
            if (!target.equals(lastTarget) || --ticksUntilSearch <= 0) {
                candidates = WrenchLinkCandidates.find(level, target, limit,
                                pos -> !syncedLinks.contains(new WrenchLink(target, pos))).stream()
                        .map(candidate -> new Prediction(new WrenchLink(target, candidate.destination()), target,
                                candidate.unstable()))
                        .toList();
                lastTarget = target;
                ticksUntilSearch = ClientConfig.SEARCH_INTERVAL.get();
            }
            linger = ClientConfig.LINGER_TICKS.get();
        } else {
            lastTarget = null;
            if (linger <= 0 || --linger == 0) {
                candidates = List.of();
            }
        }
    }

    private static <T> void advanceFades(Map<T, Fade> fades, Collection<T> visible) {
        for (T link : visible) {
            fades.computeIfAbsent(link, key -> new Fade()).visible = true;
        }
        fades.values().removeIf(Fade::advance);
    }

    @SubscribeEvent
    public static void beforeScroll(InputEvent.MouseScrollingEvent event) {
        // 次のホイール操作前に確認すれば、同じ tick 内の切り替えでも手放した状態を拾える。
        observeHeldWrench(Minecraft.getInstance());
    }

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        observeHeldWrench(Minecraft.getInstance());
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS) {
            return;
        }
        var minecraft = Minecraft.getInstance();
        observeLevel(minecraft);
        if (solidFades.isEmpty() && candidateFades.isEmpty()) {
            return;
        }
        var buffers = minecraft.renderBuffers().bufferSource();
        var lineType = RenderType.lines();
        var vertices = buffers.getBuffer(lineType);
        Vec3 camera = event.getCamera().getPosition();
        var pose = event.getPoseStack().last();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        double dashInterval = ClientConfig.DASH_INTERVAL.get();
        double dashOffset = ((dashTick + partialTick) / DASH_CYCLE_TICKS) * dashInterval;
        int candidateColor = ClientConfig.CANDIDATE_COLOR.get();
        int unstableCandidateColor = ClientConfig.UNSTABLE_CANDIDATE_COLOR.get();
        for (var entry : candidateFades.entrySet()) {
            var prediction = entry.getKey();
            int color = prediction.unstable() ? unstableCandidateColor : candidateColor;
            draw(vertices, pose, camera, prediction.origin(), prediction.destination(),
                    entry.getValue().color(color, partialTick), dashInterval, dashOffset);
        }
        int solidColor = ClientConfig.SOLID_COLOR.get();
        for (var entry : solidFades.entrySet()) {
            var link = entry.getKey();
            draw(vertices, pose, camera, link.first(), link.second(),
                    entry.getValue().color(solidColor, partialTick), 0.0, 0.0);
        }
        buffers.endBatch(lineType);
    }

    private static void draw(VertexConsumer vertices, PoseStack.Pose pose, Vec3 camera, BlockPos origin,
                             BlockPos destination, int color, double dashInterval, double dashOffset) {
        if ((color >>> 24) == 0) {
            return;
        }
        Vec3 start = Vec3.atCenterOf(origin).subtract(camera);
        Vec3 delta = Vec3.atLowerCornerOf(destination.subtract(origin));
        double length = delta.length();
        if (length == 0.0) {
            return;
        }
        Vec3 direction = delta.scale(1.0 / length);
        if (dashInterval == 0.0) {
            vertex(vertices, pose, start, direction, 0.0, color);
            vertex(vertices, pose, start, direction, length, color);
            return;
        }
        double dashLength = dashInterval * 0.5;
        for (double distance = dashOffset - dashInterval; distance < length; distance += dashInterval) {
            double end = Math.min(distance + dashLength, length);
            if (end > 0.0) {
                vertex(vertices, pose, start, direction, Math.max(0.0, distance), color);
                vertex(vertices, pose, start, direction, end, color);
            }
        }
    }

    private static void vertex(VertexConsumer vertices, PoseStack.Pose pose, Vec3 start, Vec3 direction,
                               double distance, int color) {
        vertices.addVertex(pose, (float) (start.x + direction.x * distance),
                        (float) (start.y + direction.y * distance), (float) (start.z + direction.z * distance))
                .setColor(color)
                .setNormal(pose, (float) direction.x, (float) direction.y, (float) direction.z);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        reset();
    }

    private static @Nullable ClientLevel observeHeldWrench(Minecraft minecraft) {
        observeLevel(minecraft);
        if (minecraft.player == null || !WrenchInteraction.isHeld(minecraft.player)) {
            syncedLinks = Set.of();
            clearPrediction();
            return null;
        }
        return currentLevel;
    }

    private static void observeLevel(Minecraft minecraft) {
        var level = minecraft.level;
        if (currentLevel != level) {
            reset();
            currentLevel = level;
        }
    }

    private static @Nullable BlockPos aimedBlock(Minecraft minecraft) {
        return minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                ? hit.getBlockPos() : null;
    }

    private static void reset() {
        currentLevel = null;
        dashTick = 0;
        syncedLinks = Set.of();
        clearPrediction();
        visibleLinks.clear();
        visibleCandidates.clear();
        solidFades.clear();
        candidateFades.clear();
    }

    private static void clearPrediction() {
        lastTarget = null;
        ticksUntilSearch = 0;
        linger = 0;
        candidates = List.of();
    }

    private record Prediction(WrenchLink link, BlockPos origin, boolean unstable) {
        BlockPos destination() {
            return origin.equals(link.first()) ? link.second() : link.first();
        }
    }

    private static final class Fade {
        private int previous;
        private int progress;
        private boolean visible;

        boolean advance() {
            previous = progress;
            progress = Mth.clamp(progress + (visible ? 1 : -1), 0, FADE_TICKS);
            visible = false;
            return previous == 0 && progress == 0;
        }

        int color(int rgb, float partialTick) {
            float t = Mth.lerp(partialTick, previous, progress) / FADE_TICKS;
            int alpha = Math.round(255 * t * t * (3 - 2 * t));
            return (alpha << 24) | rgb;
        }
    }
}
