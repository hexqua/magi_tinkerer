package jp.aquafactory.magitinkerer.compat.bettercombat.combat;

import jp.aquafactory.magitinkerer.compat.bettercombat.network.AttackEffects;
import jp.aquafactory.magitinkerer.compat.bettercombat.network.AttackRequest;
import net.bettercombat.BetterCombatMod;
import net.bettercombat.api.AttackHand;
import net.bettercombat.api.CombatFlags;
import net.bettercombat.logic.PlayerAttackHelper;
import net.bettercombat.utils.SoundHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.Item;
import net.stln.magitech.content.item.tool.toolitem.SynthesisedToolItem;
import net.stln.magitech.feature.tool.property.ToolPropertyInit;

import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

@SuppressWarnings("resource")
public final class CombatServer {
    private static final Map<ServerPlayer, State> STATES = new WeakHashMap<>();

    private static final class State {
        long sequence;
        long tick = Long.MIN_VALUE;
        int combo = -1;
        Item main;
        float cooldown;
        int upswingTicks;
    }

    private CombatServer() {}

    public record AttackResult(AttackEffects effects, int combo) {}

    public static int nextCombo(ServerPlayer player) {
        State state = STATES.get(player);
        if (state == null) return 0;
        int next = state.combo + 1;
        return next < 0 || changedMainHand(player, state, next) || comboExpired(player, state, 0) ? 0 : next;
    }

    private static boolean comboExpired(ServerPlayer player, State state, int currentUpswingTicks) {
        // コンボ期限は前回と今回の予備動作の開始時点を比べる。
        return state.tick == Long.MIN_VALUE
                || player.serverLevel().getGameTime() - state.tick + state.upswingTicks
                - currentUpswingTicks > Math.round(state.cooldown * BetterCombatMod.config.combo_reset_rate);
    }

    private static boolean changedMainHand(ServerPlayer player, State state, int requestedCombo) {
        return state.main != player.getMainHandItem().getItem()
                && !PlayerAttackHelper.shouldAttackWithOffHand(player, requestedCombo);
    }

    private static int resolveCombo(ServerPlayer player, State state, int requestedCombo, AttackHand hand) {
        // 二刀流では 0 がメインハンド、1 がオフハンドの初段に当たる。
        int firstCombo = hand.isOffHand() ? 1 : 0;
        if (requestedCombo == firstCombo || requestedCombo != state.combo + 1
                || requestedCombo == Integer.MAX_VALUE || changedMainHand(player, state, requestedCombo)) {
            return firstCombo;
        }
        if (!comboExpired(player, state, 0)) return requestedCombo;

        int upswing = HandScope.call(player, hand.isOffHand(), requestedCombo,
                () -> upswingTicks(PlayerAttackHelper.getAttackCooldownTicksCapped(player), hand));
        return comboExpired(player, state, upswing) ? firstCombo : requestedCombo;
    }

    private static int upswingTicks(float cooldown, AttackHand hand) {
        return Math.max(1, Math.round(cooldown * (float) hand.upswingRate()));
    }

    public static Optional<AttackResult> attack(ServerPlayer player, AttackRequest request) {
        if (request.sequence() <= 0 || request.combo() < 0
                || request.slot() != player.getInventory().selected
                || !player.isAlive() || player.isSpectator() || player.isUsingItem()
                || CombatFlags.isAttackDisabled(player)) return Optional.empty();
        AttackHand requestedHand = PlayerAttackHelper.getCurrentAttack(player, request.combo());
        if (requestedHand == null || SupportedWeapons.invalid(requestedHand.itemStack())) return Optional.empty();
        State state = STATES.computeIfAbsent(player, ignored -> new State());
        if (request.sequence() <= state.sequence) return Optional.empty();
        long now = player.serverLevel().getGameTime();
        int combo = resolveCombo(player, state, request.combo(), requestedHand);
        AttackHand hand = combo == request.combo() ? requestedHand : PlayerAttackHelper.getCurrentAttack(player, combo);
        if (hand == null || SupportedWeapons.invalid(hand.itemStack())) return Optional.empty();

        Item originalMain = player.getMainHandItem().getItem();
        return HandScope.call(player, hand.isOffHand(), combo, () -> {
            float cooldown = PlayerAttackHelper.getAttackCooldownTicksCapped(player);
            // 通信の tick 境界だけを許容し、最小攻撃間隔は短縮しない。
            int interval = Math.max(BetterCombatMod.config.attack_interval_cap,
                    (int) Math.ceil(cooldown) - 1);
            if (!Float.isFinite(cooldown) || cooldown <= 0
                    || state.tick != Long.MIN_VALUE && now - state.tick < interval) return Optional.empty();
            if (state.tick == Long.MIN_VALUE
                    && player.getAttackStrengthScale(0) < 1 - hand.upswingRate()) return Optional.empty();
            double multiplier = Math.max(0, hand.attack().damageMultiplier()
                    + PlayerAttackHelper.getDualWieldingAttackDamageMultiplier(player, hand) - 1);
            if (!Double.isFinite(multiplier)) return Optional.empty();

            // 特性からの再入や同じ packet の再送でも二回実行しない。
            state.sequence = request.sequence();
            state.tick = now;
            state.combo = combo;
            state.main = originalMain;
            state.cooldown = cooldown;
            state.upswingTicks = upswingTicks(cooldown, hand);
            InteractionHand usedHand = hand.isOffHand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            var item = (SynthesisedToolItem) hand.itemStack().getItem();
            var properties = item.getAppliedProperties(player, player.level(), hand.itemStack());
            var elemental = ToolPropertyInit.ELEMENTAL_DAMAGE.get();
            var element = elemental.getElement(properties.get(elemental));
            var rolls = SlashVisual.resolveRolls(hand.attack(), hand.isOffHand(),
                    player.getMainArm() == HumanoidArm.LEFT, player.getRandom());
            AttackContext context = new AttackContext(player, usedHand, hand.itemStack(), multiplier);
            AttackContext.run(context, () -> ((SynthesisedToolItem) hand.itemStack().getItem())
                    .sweepAttack(player.level(), InteractionHand.MAIN_HAND, player));
            SoundHelper.playSound(player.serverLevel(), player, hand.attack().swingSound());
            var effects = new AttackEffects(player.getId(),
                    hand.isOffHand(), hand.itemStack().copy(),
                    context.targets.stream().mapToInt(Integer::intValue).toArray(),
                    context.geometry == null ? Optional.empty() : Optional.of(SlashVisual.from(context.geometry,
                            rolls, element.getPrimary().getRGB(), element.getSecondary().getRGB())));
            return Optional.of(new AttackResult(effects, combo));
        });
    }

    public static void observeOrdinaryAttack(ServerPlayer player, int combo, AttackHand hand) {
        if (combo < 0 || hand == null) return;
        State state = STATES.computeIfAbsent(player, ignored -> new State());
        state.tick = player.serverLevel().getGameTime();
        state.combo = combo;
        state.main = player.getMainHandItem().getItem();
        state.cooldown = HandScope.call(player, hand.isOffHand(), combo,
                () -> PlayerAttackHelper.getAttackCooldownTicksCapped(player));
        state.upswingTicks = upswingTicks(state.cooldown, hand);
    }
}
