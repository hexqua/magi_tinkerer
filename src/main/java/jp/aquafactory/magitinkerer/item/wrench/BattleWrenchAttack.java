package jp.aquafactory.magitinkerer.item.wrench;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import net.stln.magitech.core.api.mana.ManaCapabilities;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BooleanSupplier;

public final class BattleWrenchAttack {
    private static final ThreadLocal<Swing> SWING = new ThreadLocal<>();
    private static final ThreadLocal<Hit> HIT = new ThreadLocal<>();
    private static final Comparator<Contact> AIM_ORDER = Comparator.comparingDouble(Contact::aimDepth)
            .thenComparingDouble(Contact::distanceSquared).thenComparingInt(contact -> contact.target().getId());

    private BattleWrenchAttack() {}

    public static void vanillaSwing(Player player, Runnable attack) {
        if (SWING.get() != null) {
            attack.run();
        } else {
            swing(player, player.getMainHandItem(), attack);
        }
    }

    @SuppressWarnings("resource") // Level のライフサイクルはサーバーが管理する。
    public static void swing(Player player, ItemStack weapon, Runnable attack) {
        if (!(player.level() instanceof ServerLevel level) || !(weapon.getItem() instanceof BattleWrenchItem)
                || SWING.get() != null) {
            attack.run();
            return;
        }
        Swing swing = new Swing(player);
        SWING.set(swing);
        try {
            attack.run();
        } finally {
            SWING.remove();
        }
        if (swing.paid && swing.origin != null) {
            BattleWrenchMagic.burst(level, player, swing.origin.center(), swing.performance);
        }
    }

    public static boolean physicalHit(Player attacker, Entity target, DamageSource source,
                                      BooleanSupplier damage) {
        Swing swing = SWING.get();
        Entity victim = target instanceof PartEntity<?> part ? part.getParent() : target;
        if (swing == null || swing.attacker != attacker || HIT.get() != null
                || !(attacker.getMainHandItem().getItem() instanceof BattleWrenchItem)
                || !(victim instanceof LivingEntity living) || BattleWrenchMagic.isExcludedTarget(living)) {
            return damage.getAsBoolean();
        }
        var hit = new Hit(living, source, swing, target.getBoundingBox());
        boolean damaged = withHit(hit, damage);
        if (damaged) {
            hit.accept();
        }
        return damaged;
    }

    public static void onShieldBlock(LivingEntity target, DamageSource source) {
        Hit hit = HIT.get();
        if (hit != null && hit.matches(target, source)) {
            hit.accept();
        }
    }

    private static boolean withHit(Hit hit, BooleanSupplier damage) {
        HIT.set(hit);
        try {
            return damage.getAsBoolean();
        } finally {
            HIT.remove();
        }
    }

    private record Hit(LivingEntity target, DamageSource source, Swing swing, AABB bounds) {
        boolean matches(LivingEntity entity, DamageSource damageSource) {
            return entity == target && damageSource == source;
        }

        void accept() {
            swing.accept(target, bounds);
        }
    }

    private record Contact(LivingEntity target, Vec3 center, double aimDepth, double distanceSquared) {}

    private static final class Swing {
        private final Player attacker;
        private final Vec3 eye;
        private final Vec3 forward;
        private final BattleWrenchMagic.Performance performance;
        private final Set<LivingEntity> contacts = new HashSet<>();
        private @Nullable Contact origin;
        private boolean paid;

        private Swing(Player attacker) {
            this.attacker = attacker;
            eye = attacker.getEyePosition();
            forward = attacker.getViewVector(1);
            performance = BattleWrenchMagic.performance(attacker);
        }

        private void accept(LivingEntity target, AABB bounds) {
            if (!performance.canFire() || !contacts.add(target)) {
                return;
            }
            if (!paid) {
                var mana = attacker.getCapability(ManaCapabilities.MANA_CAPABLE_ENTITY);
                long cost = performance.costJoules();
                if (mana == null || mana.getMana() < cost) {
                    return;
                }
                mana.addMana(-cost);
                paid = true;
            }
            Vec3 center = bounds.getCenter();
            double rayLength = eye.distanceTo(center) + bounds.getSize() * 2;
            double depth = bounds.contains(eye) ? 0 : bounds.clip(eye, eye.add(forward.scale(rayLength)))
                    .map(eye::distanceToSqr).orElse(Double.POSITIVE_INFINITY);
            var contact = new Contact(target, center, depth, bounds.distanceToSqr(eye));
            if (origin == null || AIM_ORDER.compare(contact, origin) < 0) {
                origin = contact;
            }
        }
    }
}
