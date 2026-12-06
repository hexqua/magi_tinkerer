package jp.aquafactory.magitinkerer.item.staffbelt;

import jp.aquafactory.magitinkerer.MagiTinkerer;
import jp.aquafactory.magitinkerer.registry.ItemRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.stln.magitech.content.entity.status.AttributeInit;
import net.stln.magitech.core.api.mana.ManaCapabilities;
import net.stln.magitech.data.DataAttachmentInit;
import net.stln.magitech.effect.sound.SoundHelper;
import net.stln.magitech.feature.magic.MagicPerformanceHelper;
import net.stln.magitech.feature.magic.charge.ChargeData;
import net.stln.magitech.feature.magic.cooldown.CooldownHelper;
import net.stln.magitech.feature.magic.spell.Spell;
import net.stln.magitech.helper.ComponentHelper;
import net.stln.magitech.helper.CuriosHelper;
import org.jetbrains.annotations.Nullable;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

@EventBusSubscriber(modid = MagiTinkerer.MOD_ID)
public final class StaffBeltHeldCast {
    private static final int FINISH_REMAINING_TICKS = 2;
    private static final Map<ServerPlayer, Casting> ACTIVE = new IdentityHashMap<>();

    private StaffBeltHeldCast() {
    }

    static boolean isActive(ServerPlayer player) {
        return ACTIVE.containsKey(player);
    }

    static boolean isUsingStoredStaff(ServerPlayer player, ItemStack belt) {
        Casting cast = ACTIVE.get(player);
        return cast != null && cast.source().belt == belt && cast.source().hand == null;
    }

    public static boolean ownsCharge(ServerPlayer player) {
        return ACTIVE.get(player) instanceof Charge charge
                && player.getData(DataAttachmentInit.SPELL_CHARGE) == charge.data;
    }

    static boolean start(ServerPlayer player, ItemStack belt, @Nullable InteractionHand hand, ItemStack staff,
                         ItemStack threadbound, int selected, Spell spell) {
        int beltSlot = findBeltSlot(player, belt);
        if (beltSlot < 0) {
            return false;
        }
        var source = new Source(player.serverLevel(), belt, beltSlot, hand, staff,
                belt.get(ItemRegistry.STORED_STAFF), threadbound, selected, spell);
        return withStaff(player, hand, staff, () -> {
            ServerLevel level = source.level;
            if (!spell.canCast(level, player, staff)) {
                return false;
            }
            if (spell.getConfig().continuous()) {
                ACTIVE.put(player, new Continuous(source));
                return true;
            }
            int duration = Math.max(1, (int) MagicPerformanceHelper.getEffectiveChargeTime(player, staff, spell));
            float chargeSpeed = MagicPerformanceHelper.getEffectiveSpellProperty(
                    player, staff, 0, 1, AttributeInit.CHARGE_SPEED);
            int baseDuration = spell.getConfig().chargeTime().orElseThrow();
            // 遅い杖では Magitech と同じく、溜め音をチャージ完了に合わせて遅らせる。
            int soundDelay = Math.clamp(Math.round((double) baseDuration / chargeSpeed) - baseDuration,
                    0, Math.max(0, duration - FINISH_REMAINING_TICKS));
            var data = ChargeData.of(spell, duration);
            ACTIVE.put(player, new Charge(source, data, soundDelay));
            player.setData(DataAttachmentInit.SPELL_CHARGE, data);
            SoundHelper.broadcastSound(level, player, spell.getConfig().castSound());
            if (soundDelay == 0) {
                spell.getConfig().chargeSound().ifPresent(sound -> SoundHelper.broadcastSound(
                        level, player.position(), sound.get(), SoundHelper.getSoundSource(player), 1.0F, chargeSpeed));
            }
            spell.castSpell(level, player, staff, hand);
            StaffBeltNetwork.sendHeldCastEffect(player, StaffBeltNetwork.HeldCastPhase.START, spell, staff, hand);
            return true;
        });
    }

    private static int findBeltSlot(ServerPlayer player, ItemStack belt) {
        var belts = StaffBeltCast.equippedBelts(player);
        if (belts != null) {
            for (int slot = 0; slot < belts.getSlots(); slot++) {
                if (belts.getStackInSlot(slot) == belt) {
                    return slot;
                }
            }
        }
        return -1;
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Casting cast = ACTIVE.get(player);
        if (cast == null) {
            return;
        }
        if (!cast.source().isValid(player)) {
            cancel(player);
        } else if (cast instanceof Charge charge) {
            tickCharge(player, charge);
        } else if (cast instanceof Continuous continuous) {
            tickContinuous(player, continuous);
        }
    }

    private static void tickCharge(ServerPlayer player, Charge charge) {
        Source source = charge.source;
        if (!ownsCharge(player)) {
            cancel(player);
        } else if (charge.data.charge().remaining() <= FINISH_REMAINING_TICKS) {
            finish(player, source);
        } else {
            charge.data = charge.data.tick();
            player.setData(DataAttachmentInit.SPELL_CHARGE, charge.data);
            if (charge.data.charge().progress() == charge.soundDelay) {
                SoundHelper.broadcastSound(source.level, player, source.spell.getConfig().chargeSound());
            }
        }
    }

    private static void tickContinuous(ServerPlayer player, Continuous cast) {
        if (player.getData(DataAttachmentInit.SPELL_CHARGE).charge().remaining() > 0
                || !withStaff(player, cast.source.hand, cast.source.staff, () -> applyContinuousTick(player, cast))) {
            cancel(player);
        }
    }

    private static boolean applyContinuousTick(ServerPlayer player, Continuous cast) {
        Source source = cast.source;
        Spell spell = source.spell;
        boolean first = cast.ticks == 0;
        if (CooldownHelper.isCooldown(player, spell)) {
            return false;
        }

        float initial = first ? MagicPerformanceHelper.getEffectiveCost(player, source.staff, spell) : 0;
        float perTick = MagicPerformanceHelper.getEffectiveContinuousCost(player, source.staff, spell);
        if (!Float.isFinite(initial) || !Float.isFinite(perTick) || initial < 0 || perTick < 0) {
            return false;
        }
        long initialMana = (long) (initial * 1000L);
        long tickMana = (long) (perTick * 1000L);
        var mana = player.getCapability(ManaCapabilities.MANA_CAPABLE_ENTITY);
        long available = mana == null ? 0 : mana.getMana();
        // 実際に引き落とす整数の単位で判定し、端数で支払える tick を途中終了させない。
        if (!player.isCreative() && (initialMana > available || tickMana > available - initialMana)) {
            player.displayClientMessage(Component.translatable("spell.magitech.hint.not_enough_mana")
                    .withColor(StaffBeltItem.BROKEN_COLOR), true);
            return false;
        }
        if (mana != null) {
            mana.addMana(-initialMana);
            mana.addMana(-tickMana);
        }

        int tick = cast.ticks++;
        var config = spell.getConfig();
        if (first) {
            cast.cooldown = MagicPerformanceHelper.getEffectiveCooldown(player, source.staff, spell);
            SoundHelper.broadcastSound(source.level, player, config.castSound());
            spell.castSpell(source.level, player, source.staff, source.hand);
            StaffBeltCast.applyCastTraits(player, source.staff);
            StaffBeltCast.awardCastStat(player, source.staff);
            StaffBeltNetwork.sendHeldCastEffect(player, StaffBeltNetwork.HeldCastPhase.START, spell, source.staff,
                    source.hand);
        }
        if (config.tickSoundDelay() == 0 || tick % config.tickSoundDelay() == 0) {
            SoundHelper.broadcastSound(source.level, player, config.tickSound());
        }
        spell.tickSpell(source.level, player, source.staff, source.hand, tick, false);
        return true;
    }

    private static void finish(ServerPlayer player, Source source) {
        boolean released = withStaff(player, source.hand, source.staff, () -> {
            if (!source.spell.canCast(source.level, player, source.staff)) {
                return false;
            }
            clear(player);
            StaffBeltNetwork.sendHeldCastEffect(player, StaffBeltNetwork.HeldCastPhase.FINISH,
                    source.spell, source.staff, source.hand);
            source.spell.end(source.level, player, source.staff, source.hand, false);
            StaffBeltCast.finishUse(player, source.belt, source.hand, source.staff);
            return true;
        });
        if (!released) {
            cancel(player);
        }
    }

    public static void cancel(ServerPlayer player) {
        end(player, true);
    }

    public static void beforeDropSelected(ServerPlayer player) {
        if (ACTIVE.get(player) instanceof Continuous cast && cast.source.hand != null
                && player.getMainHandItem() == cast.source.staff) {
            cancel(player);
        }
    }

    private static void end(ServerPlayer player, boolean notifyClients) {
        Casting cast = clear(player);
        if (cast instanceof Continuous continuous) {
            if (continuous.ticks > 0) {
                settleContinuous(player, continuous, notifyClients);
            }
        } else if (cast instanceof Charge && notifyClients) {
            StaffBeltNetwork.sendHeldCastCancel(player);
        }
    }

    private static void settleContinuous(ServerPlayer player, Continuous cast, boolean notifyClients) {
        Source source = cast.source;
        CooldownHelper.updateCooldown(player, source.spell,
                Math.max(cast.cooldown, CooldownHelper.getCooldownTime(player, source.spell)));
        if (notifyClients) {
            StaffBeltNetwork.sendHeldCastEffect(player, StaffBeltNetwork.HeldCastPhase.FINISH,
                    source.spell, source.staff, source.hand);
            SoundHelper.broadcastSound(player.level(), player, source.spell.getConfig().endSound());
        }
        if (source.canSettleStaff(player)) {
            StaffBeltCast.wearStaff(player, source.belt, source.hand, source.staff);
        }
    }

    private static @Nullable Casting clear(ServerPlayer player) {
        boolean owned = ownsCharge(player);
        Casting cast = ACTIVE.remove(player);
        if (owned) {
            player.setData(DataAttachmentInit.SPELL_CHARGE, ChargeData.empty());
        }
        return cast;
    }

    private static boolean withStaff(ServerPlayer player, @Nullable InteractionHand hand, ItemStack staff,
                                     BooleanSupplier action) {
        return hand == null ? StaffBeltPerformance.withStaff(player, staff, action::getAsBoolean)
                : action.getAsBoolean();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            cancel(player);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            cancel(player);
        }
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            cancel(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            end(player, false);
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        for (ServerPlayer player : List.copyOf(ACTIVE.keySet())) {
            if (player.serverLevel().getServer() == event.getServer()) {
                end(player, false);
            }
        }
    }

    private record Source(ServerLevel level, ItemStack belt, int beltSlot, @Nullable InteractionHand hand,
                          ItemStack staff, @Nullable ItemContainerContents storedStaff,
                          ItemStack threadbound, int selected, Spell spell) {
        boolean isValid(ServerPlayer player) {
            if (player.serverLevel() != level || !StaffBeltCast.canUseBelt(player)
                    || StaffBeltCast.findEquippedBelt(player) != belt || StaffBeltCast.castingHand(player) != hand
                    || ComponentHelper.isBroken(staff) || staff.isEmpty()) {
                return false;
            }
            if (hand == null ? belt.get(ItemRegistry.STORED_STAFF) != storedStaff : player.getItemInHand(hand) != staff) {
                return false;
            }
            var spells = ComponentHelper.getSpells(threadbound);
            return CuriosHelper.getThreadBoundStack(player).orElse(ItemStack.EMPTY) == threadbound
                    && spells.selected() == selected && selected < spells.spells().size()
                    && spells.getSelectedSpell() == spell;
        }

        boolean canSettleStaff(ServerPlayer player) {
            // 持ち替え・手交換・ブロック選択で移動した杖は同一参照で探す。投棄は直前に精算する。
            // 置換やコピーで元の杖が確認範囲から消えれば、精算漏れは耐久・熟練度の1回分に限る。
            // 追加の追跡や永続化のコストを避けるため、クールダウンだけを反映する。
            if (staff.isEmpty()) {
                return false;
            }
            if (hand != null) {
                return player.getOffhandItem() == staff
                        || player.getInventory().items.stream().anyMatch(stack -> stack == staff);
            }
            var belts = StaffBeltCast.equippedBelts(player);
            return belts != null && beltSlot < belts.getSlots() && belts.getStackInSlot(beltSlot) == belt
                    && belt.get(ItemRegistry.STORED_STAFF) == storedStaff;
        }
    }

    private sealed interface Casting permits Charge, Continuous {
        Source source();
    }

    private static final class Charge implements Casting {
        private final Source source;
        private final int soundDelay;
        private ChargeData data;

        private Charge(Source source, ChargeData data, int soundDelay) {
            this.source = source;
            this.data = data;
            this.soundDelay = soundDelay;
        }

        @Override
        public Source source() {
            return source;
        }
    }

    private static final class Continuous implements Casting {
        private final Source source;
        private int ticks;
        private int cooldown;

        private Continuous(Source source) {
            this.source = source;
        }

        @Override
        public Source source() {
            return source;
        }
    }
}
