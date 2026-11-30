package jp.aquafactory.magitinkerer.wrench.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import jp.aquafactory.magitinkerer.MagiTinkerer;
import jp.aquafactory.magitinkerer.wrench.WrenchContent;
import jp.aquafactory.magitinkerer.wrench.WrenchLink;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.stln.magitech.core.api.mana.flow.network.ConnectionMode;
import net.stln.magitech.core.api.mana.flow.network.connectable.IManaWirelessWaypoint;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

@EventBusSubscriber(modid = MagiTinkerer.MOD_ID, value = Dist.CLIENT)
public final class WrenchOverlay {
    // TODO: 候補探索と描画の負荷を実機で計測して調整する。
    private static final int SEARCH_INTERVAL = 5;
    private static final int MAX_CANDIDATES = 16;
    private static final int LINGER_TICKS = 40;
    private static final double DASH_INTERVAL = 0.32;
    private static final int SOLID_COLOR = 0xFF53EED6;
    private static final int CANDIDATE_COLOR = 0xFFB7C9F5;

    private static @Nullable ClientLevel currentLevel;
    private static @Nullable BlockPos lastTarget;
    private static int ticksUntilSearch;
    private static int linger;
    private static Set<WrenchLink> established = Set.of();
    private static List<WrenchLink> candidates = List.of();

    private WrenchOverlay() {
    }

    public static void receive(ResourceLocation dimension, List<WrenchLink> links) {
        var level = observeHeldWrench(Minecraft.getInstance());
        if (level == null || !dimension.equals(level.dimension().location())) {
            return;
        }
        established = Set.copyOf(links);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        var level = observeHeldWrench(minecraft);
        if (level == null) {
            return;
        }
        BlockPos target = aimedBlock(minecraft);
        if (target != null && waypoint(level, target) != null) {
            if (!target.equals(lastTarget) || --ticksUntilSearch <= 0) {
                candidates = findCandidates(level, target);
                lastTarget = target;
                ticksUntilSearch = SEARCH_INTERVAL;
            }
            linger = LINGER_TICKS;
        } else {
            lastTarget = null;
            if (linger > 0 && --linger == 0) {
                candidates = List.of();
            }
        }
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

    private static @Nullable IManaWirelessWaypoint waypoint(ClientLevel level, BlockPos pos) {
        if (level.isLoaded(pos)) {
            var state = level.getBlockState(pos);
            if (state.getBlock() instanceof IManaWirelessWaypoint waypoint
                    && waypoint.getConnectableModes(state).contains(ConnectionMode.WIRELESS)) {
                return waypoint;
            }
        }
        return null;
    }

    private static List<WrenchLink> findCandidates(ClientLevel level, BlockPos origin) {
        var source = waypoint(level, origin);
        if (source == null) {
            return List.of();
        }
        int range = source.getRange();
        List<BlockPos> destinations = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-range, -range, -range),
                origin.offset(range, range, range))) {
            if (pos.equals(origin)) {
                continue;
            }
            var target = waypoint(level, pos);
            if (target != null && insideRange(origin, pos, target.getRange())) {
                destinations.add(pos.immutable());
            }
        }
        return destinations.stream()
                .sorted(Comparator.comparingDouble((BlockPos pos) -> origin.distSqr(pos)).thenComparingLong(BlockPos::asLong))
                .filter(pos -> clearPath(level, origin, pos))
                .limit(MAX_CANDIDATES).map(pos -> new WrenchLink(origin, pos)).toList();
    }

    private static boolean insideRange(BlockPos origin, BlockPos destination, int range) {
        return Math.abs(origin.getX() - destination.getX()) <= range
                && Math.abs(origin.getY() - destination.getY()) <= range
                && Math.abs(origin.getZ() - destination.getZ()) <= range;
    }

    private static boolean clearPath(ClientLevel level, BlockPos origin, BlockPos destination) {
        Vec3 start = Vec3.atCenterOf(origin);
        Vec3 end = Vec3.atCenterOf(destination);
        Vec3 inset = end.subtract(start).normalize().scale(0.5);
        return level.clip(new ClipContext(start.add(inset), end.subtract(inset),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()))
                .getType() == HitResult.Type.MISS;
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS) {
            return;
        }
        var minecraft = Minecraft.getInstance();
        if (observeHeldWrench(minecraft) == null || (established.isEmpty() && candidates.isEmpty())) {
            return;
        }
        var buffers = minecraft.renderBuffers().bufferSource();
        var lineType = RenderType.lines();
        var vertices = buffers.getBuffer(lineType);
        Vec3 camera = event.getCamera().getPosition();
        PoseStack poses = event.getPoseStack();
        for (WrenchLink link : established) {
            draw(vertices, poses.last(), camera, link, false);
        }
        for (WrenchLink link : candidates) {
            if (!established.contains(link)) {
                draw(vertices, poses.last(), camera, link, true);
            }
        }
        buffers.endBatch(lineType);
    }

    private static void draw(VertexConsumer vertices, PoseStack.Pose pose, Vec3 camera, WrenchLink link, boolean dotted) {
        Vec3 start = Vec3.atCenterOf(link.first()).subtract(camera);
        Vec3 end = Vec3.atCenterOf(link.second()).subtract(camera);
        Vec3 delta = end.subtract(start);
        double length = delta.length();
        if (length == 0.0) {
            return;
        }
        Vec3 direction = delta.scale(1.0 / length);
        if (!dotted) {
            segment(vertices, pose, start, end, direction, SOLID_COLOR);
            return;
        }
        for (double distance = 0; distance < length; distance += DASH_INTERVAL) {
            segment(vertices, pose, start.add(direction.scale(distance)),
                    start.add(direction.scale(Math.min(distance + DASH_INTERVAL * 0.5, length))),
                    direction, CANDIDATE_COLOR);
        }
    }

    private static void segment(VertexConsumer vertices, PoseStack.Pose pose, Vec3 start, Vec3 end, Vec3 direction, int color) {
        vertex(vertices, pose, start, direction, color);
        vertex(vertices, pose, end, direction, color);
    }

    private static void vertex(VertexConsumer vertices, PoseStack.Pose pose, Vec3 pos, Vec3 direction, int color) {
        vertices.addVertex(pose, (float) pos.x, (float) pos.y, (float) pos.z).setColor(color)
                .setNormal(pose, (float) direction.x, (float) direction.y, (float) direction.z);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        reset();
    }

    private static @Nullable ClientLevel observeHeldWrench(Minecraft minecraft) {
        var level = minecraft.level;
        if (level == null || minecraft.player == null || !WrenchContent.isHeld(minecraft.player)) {
            reset();
            return null;
        }
        if (currentLevel != level) {
            reset();
            currentLevel = level;
        }
        return level;
    }

    private static @Nullable BlockPos aimedBlock(Minecraft minecraft) {
        return minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                ? hit.getBlockPos() : null;
    }

    private static void reset() {
        currentLevel = null;
        lastTarget = null;
        ticksUntilSearch = 0;
        linger = 0;
        established = Set.of();
        candidates = List.of();
    }
}
