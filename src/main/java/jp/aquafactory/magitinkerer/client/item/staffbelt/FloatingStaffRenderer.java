package jp.aquafactory.magitinkerer.client.item.staffbelt;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import jp.aquafactory.magitinkerer.MagiTinkerer;
import jp.aquafactory.magitinkerer.item.staffbelt.StaffBeltCast;
import jp.aquafactory.magitinkerer.item.staffbelt.StaffBeltItem;
import jp.aquafactory.magitinkerer.item.staffbelt.StaffBeltNetwork.HeldCastPhase;
import jp.aquafactory.magitinkerer.registry.ItemRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.stln.magitech.helper.ComponentHelper;

import java.util.HashMap;
import java.util.Map;

@EventBusSubscriber(modid = MagiTinkerer.MOD_ID, value = Dist.CLIENT)
public final class FloatingStaffRenderer {
    // 右・上下・前の順。右は Minecraft の前方 (+Z) に対して -X。
    private static final Vec3 IDLE_OFFSET = new Vec3(-0.76, -0.29, -0.43);
    private static final Vec3 FIRST_PERSON_CAST_OFFSET = new Vec3(-0.72, -0.44, 0.76);
    private static final Vec3 THIRD_PERSON_CAST_OFFSET = new Vec3(-0.75, -0.30, 0.60);
    private static final double IDLE_BOB_HEIGHT = 0.05;
    private static final double IDLE_BOB_SPEED = 0.13;
    private static final double CAST_ARC_HEIGHT = 0.13;
    private static final double IDLE_FOLLOW_FACTOR = 0.34;
    private static final double CAST_FOLLOW_FACTOR = 0.72;
    private static final int EXTEND_DURATION_TICKS = 2;
    private static final int RETRACT_DURATION_TICKS = 10;
    private static final int INSTANT_CAST_DISPLAY_TICKS = 15;
    private static final int CHARGE_RELEASE_DISPLAY_TICKS = 15;
    private static final double SNAP_DISTANCE_SQUARED = 16.0;
    private static final float ITEM_SCALE = 1.1F;
    private static final float FIRST_PERSON_ITEM_SCALE = 0.62F;
    private static final float UPRIGHT_ROTATION = 45.0F;
    private static final double SMOKE_HEIGHT = 0.38;
    private static final int SMOKE_INTERVAL = 12;
    private static final int BROKEN_OVERLAY = OverlayTexture.pack(0.0F, true);
    private static final Map<Player, FloatingStaff> STAFFS = new HashMap<>();
    private static final MultiBufferSource.BufferSource FIRST_PERSON_BUFFER =
            MultiBufferSource.immediate(new ByteBufferBuilder(2048));

    private FloatingStaffRenderer() {
    }

    public static void onInstantCast(Player player) {
        STAFFS.computeIfAbsent(player, ignored -> new FloatingStaff()).burstTicks = INSTANT_CAST_DISPLAY_TICKS;
    }

    public static void onHeldCast(Player player, HeldCastPhase phase, boolean chargedSpell) {
        if (phase == HeldCastPhase.START) {
            STAFFS.computeIfAbsent(player, ignored -> new FloatingStaff()).heldCast = true;
        } else {
            var floating = STAFFS.get(player);
            if (floating != null && floating.heldCast) {
                floating.heldCast = false;
                if (chargedSpell) {
                    floating.burstTicks = CHARGE_RELEASE_DISPLAY_TICKS;
                }
            }
        }
    }

    public static void onHeldCastCancelled(Player player) {
        var floating = STAFFS.get(player);
        if (floating != null) {
            floating.heldCast = false;
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        var viewer = minecraft.player;
        if (level == null || viewer == null) {
            STAFFS.clear();
            return;
        }
        if (minecraft.isPaused()) {
            return;
        }

        STAFFS.keySet().removeIf(player -> player.isRemoved() || player.level() != level);
        for (var player : level.players()) {
            if (!canSeeStaff(player, viewer)) {
                STAFFS.remove(player);
                continue;
            }
            var belt = StaffBeltCast.findEquippedBelt(player);
            var contents = belt.getOrDefault(ItemRegistry.STORED_STAFF, ItemContainerContents.EMPTY);
            if (contents == ItemContainerContents.EMPTY) {
                STAFFS.remove(player);
                continue;
            }

            var floating = STAFFS.computeIfAbsent(player, ignored -> new FloatingStaff());
            floating.updateContents(contents);
            if (floating.staff.isEmpty()) {
                continue;
            }
            boolean firstPerson = player == viewer && isFirstPersonCamera(minecraft, player);
            floating.follow(player, firstPerson);
            if (floating.broken && (!firstPerson || floating.reach > 0)
                    && (player.tickCount + player.getId()) % SMOKE_INTERVAL == 0) {
                Vec3 position = floating.renderPosition(1.0F);
                level.addParticle(ParticleTypes.SMOKE, position.x, position.y + SMOKE_HEIGHT, position.z,
                        0, 0.025, 0);
            }
        }
    }

    @SubscribeEvent
    public static void onRenderPlayer(RenderPlayerEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        Player player = event.getEntity();
        if (minecraft.player == null || !canSeeStaff(player, minecraft.player)
                || isFirstPersonCamera(minecraft, player)) {
            return;
        }
        var floating = STAFFS.get(player);
        if (floating != null && !floating.staff.isEmpty() && !floating.firstPerson) {
            float partialTick = event.getPartialTick();
            Vec3 offset = floating.renderPosition(partialTick).subtract(player.getPosition(partialTick));
            float yaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
            render(player, floating, offset, yaw, partialTick, event.getPackedLight(), event.getPoseStack(),
                    event.getMultiBufferSource());
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null || !isFirstPersonCamera(minecraft, player) || !canSeeStaff(player, player)) {
            return;
        }
        var floating = STAFFS.get(player);
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        if (floating != null && !floating.staff.isEmpty() && floating.firstPerson && floating.renderReach(partialTick) > 0) {
            Vec3 offset = floating.renderPosition(partialTick).subtract(event.getCamera().getPosition());
            int light = minecraft.getEntityRenderDispatcher().getPackedLightCoords(player, partialTick);
            render(player, floating, offset, player.getViewYRot(partialTick), partialTick, light, event.getPoseStack(),
                    FIRST_PERSON_BUFFER);
            FIRST_PERSON_BUFFER.endBatch();
        }
    }

    private static boolean isFirstPersonCamera(Minecraft minecraft, Player player) {
        return minecraft.options.getCameraType().isFirstPerson() && minecraft.getCameraEntity() == player;
    }

    private static boolean canSeeStaff(Player player, Player viewer) {
        return player.isAlive() && !player.isSpectator() && !player.isInvisibleTo(viewer);
    }

    private static void render(Player player, FloatingStaff floating, Vec3 offset, float idleYaw, float partialTick, int light,
                               PoseStack pose, MultiBufferSource buffers) {
        pose.pushPose();
        try {
            pose.translate(offset.x, offset.y, offset.z);
            var rotation = Axis.YP.rotationDegrees(-idleYaw);
            float reach = floating.renderReach(partialTick);
            if (reach > 0) {
                // カタリスト方向 (+Y) を水平の前方 (+Z) に倒し、視線のピッチとヨーを加える。
                var aim = Axis.YP.rotationDegrees(-player.getViewYRot(partialTick))
                        .mul(Axis.XP.rotationDegrees(90.0F + player.getViewXRot(partialTick)))
                        .mul(Axis.YP.rotationDegrees(90.0F));
                rotation.slerp(aim, reach);
            }
            pose.mulPose(rotation);
            pose.mulPose(Axis.ZP.rotationDegrees(UPRIGHT_ROTATION));
            float scale = floating.firstPerson ? FIRST_PERSON_ITEM_SCALE : ITEM_SCALE;
            pose.scale(scale, scale, scale);
            int overlay = floating.broken ? BROKEN_OVERLAY : OverlayTexture.NO_OVERLAY;
            Minecraft.getInstance().getItemRenderer().renderStatic(player, floating.staff, ItemDisplayContext.NONE,
                    false, pose, buffers, player.level(), light, overlay, player.getId());
        } finally {
            pose.popPose();
        }
    }

    private static final class FloatingStaff {
        private ItemContainerContents contents = ItemContainerContents.EMPTY;
        private ItemStack staff = ItemStack.EMPTY;
        private boolean broken;
        private boolean firstPerson;
        private boolean heldCast;
        private int burstTicks;
        private boolean extending;
        private int motionTicks;
        private float startReach;
        private float previousReach;
        private float reach;
        private Vec3 playerPosition = Vec3.ZERO;
        private FollowTargets previousTargets = new FollowTargets(Vec3.ZERO, Vec3.ZERO);
        private FollowTargets targets = previousTargets;
        private boolean following;

        private void updateContents(ItemContainerContents contents) {
            if (this.contents == contents) {
                return;
            }
            this.contents = contents;
            ItemStack candidate = contents.copyOne();
            if (!staff.isEmpty() && (candidate.getItem() != staff.getItem()
                    || !ComponentHelper.getPartMaterials(candidate).equals(ComponentHelper.getPartMaterials(staff)))) {
                heldCast = false;
                burstTicks = 0;
            }
            staff = StaffBeltItem.isAssembledStaff(candidate) ? candidate : ItemStack.EMPTY;
            broken = ComponentHelper.isBroken(staff);
            if (staff.isEmpty()) {
                following = false;
            }
        }

        private void follow(Player player, boolean firstPerson) {
            boolean extend = heldCast || burstTicks > 0;
            if (burstTicks > 0 && reach == 1.0F) {
                burstTicks--;
            }
            updateReach(extend);
            float yaw = firstPerson ? player.getYRot() : player.yBodyRot;
            Vec3 castOffset = firstPerson ? FIRST_PERSON_CAST_OFFSET : THIRD_PERSON_CAST_OFFSET;
            double bob = Math.sin((player.tickCount + player.getId()) * IDLE_BOB_SPEED) * IDLE_BOB_HEIGHT;
            float angle = -yaw * Mth.DEG_TO_RAD;
            Vec3 eye = player.getEyePosition();
            var nextTargets = new FollowTargets(eye.add(IDLE_OFFSET.yRot(angle)).add(0.0, bob, 0.0),
                    eye.add(castOffset.yRot(angle)));
            Vec3 currentPlayerPosition = player.position();
            if (!following || this.firstPerson != firstPerson
                    || playerPosition.distanceToSqr(currentPlayerPosition) > SNAP_DISTANCE_SQUARED) {
                previousTargets = nextTargets;
                targets = nextTargets;
            } else {
                previousTargets = targets;
                targets = new FollowTargets(targets.idle().lerp(nextTargets.idle(), IDLE_FOLLOW_FACTOR),
                        targets.cast().lerp(nextTargets.cast(), CAST_FOLLOW_FACTOR));
            }
            following = true;
            this.firstPerson = firstPerson;
            playerPosition = currentPlayerPosition;
        }

        private void updateReach(boolean extend) {
            previousReach = reach;
            float goal = extend ? 1.0F : 0.0F;
            if (extending != extend) {
                extending = extend;
                startReach = reach;
                motionTicks = 0;
            }
            if (reach == goal) {
                return;
            }
            int duration = extend ? EXTEND_DURATION_TICKS : RETRACT_DURATION_TICKS;
            if (++motionTicks >= duration) {
                reach = goal;
                return;
            }
            float progress = (float) motionTicks / duration;
            float remaining = 1.0F - progress;
            float eased = extend ? 1.0F - remaining * remaining * remaining
                    : progress * progress * (3.0F - 2.0F * progress);
            reach = Mth.lerp(eased, startReach, goal);
        }

        private float renderReach(float partialTick) {
            return Mth.lerp(partialTick, previousReach, reach);
        }

        private Vec3 renderPosition(float partialTick) {
            // プレイヤーへの追従と、待機位置から詠唱位置への移動を別々に補間する。
            double progress = renderReach(partialTick);
            Vec3 idle = previousTargets.idle().lerp(targets.idle(), partialTick);
            Vec3 cast = previousTargets.cast().lerp(targets.cast(), partialTick);
            double arc = Math.sin(progress * Math.PI) * CAST_ARC_HEIGHT;
            return idle.lerp(cast, progress).add(0.0, arc, 0.0);
        }
    }

    private record FollowTargets(Vec3 idle, Vec3 cast) {
    }
}
