package jp.aquafactory.magitinkerer.client.item.staffbelt;

import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import jp.aquafactory.magitinkerer.MagiTinkerer;
import jp.aquafactory.magitinkerer.item.staffbelt.StaffBeltNetwork.HeldCastPhase;
import jp.aquafactory.magitinkerer.item.staffbelt.StaffBeltPerformance;
import jp.aquafactory.magitinkerer.mixin.staffbelt.SpellEffectsAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.stln.magitech.Magitech;
import net.stln.magitech.data.DataAttachmentInit;
import net.stln.magitech.effect.animation.AnimationHelper;
import net.stln.magitech.feature.magic.mana.UsedHandData;
import net.stln.magitech.feature.magic.spell.ISpell;
import net.stln.magitech.feature.magic.spell.Spell;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = MagiTinkerer.MOD_ID, value = Dist.CLIENT)
public final class StaffBeltHeldCastEffects {
    private static final Map<Player, Playback> PLAYING = new WeakHashMap<>();

    private StaffBeltHeldCastEffects() {
    }

    public static void play(Player player, HeldCastPhase phase, ISpell effect, ItemStack staff,
                            @Nullable InteractionHand hand) {
        if (!(effect instanceof Spell spell) || !(player instanceof AbstractClientPlayer)) {
            return;
        }
        stop(player);
        UsedHandData.setUsedHand(player, (hand == InteractionHand.OFF_HAND) ^ (player.getMainArm() == HumanoidArm.LEFT));
        var visuals = (SpellEffectsAccessor) spell;
        if (phase == HeldCastPhase.START) {
            var playback = new Playback(spell, staff, hand);
            PLAYING.put(player, playback);
            spell.getConfig().castAnim().ifPresent(id -> animate(player, id, playback));
            withStaff(player, staff, hand, () -> {
                visuals.magitinkerer$castVfx(player.level(), player);
                spell.castSpell(player.level(), player, staff, hand);
            });
        } else {
            spell.getConfig().endAnim().ifPresent(id -> AnimationHelper.playAnim(player, id));
            withStaff(player, staff, hand, () -> {
                visuals.magitinkerer$endVfx(player.level(), player);
                spell.endSpell(player.level(), player, staff, hand);
            });
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        for (var player : List.copyOf(PLAYING.keySet())) {
            if (player.isRemoved() || !player.isAlive() || player.level() != Minecraft.getInstance().level) {
                stop(player);
                continue;
            }
            Playback playback = PLAYING.get(player);
            if (playback == null) {
                continue;
            }
            boolean continuous = playback.spell.getConfig().continuous();
            int ticks;
            if (continuous) {
                ticks = playback.lastTick + 1;
            } else {
                var charge = player.getData(DataAttachmentInit.SPELL_CHARGE);
                if (charge.spell().orElse(null) != playback.spell || charge.charge().remaining() <= 0) {
                    continue;
                }
                ticks = charge.charge().progress();
            }
            if (ticks > playback.lastTick) {
                playback.lastTick = ticks;
                playback.spell.getConfig().tickAnim().ifPresent(id -> animate(player, id, playback));
                withStaff(player, playback.staff, playback.hand, () -> {
                    ((SpellEffectsAccessor) playback.spell).magitinkerer$tickVfx(player.level(), player, ticks, !continuous);
                    playback.spell.tickSpell(player.level(), player, playback.staff, playback.hand, ticks, !continuous);
                });
            }
        }
    }

    public static void stop(Player player) {
        Playback playback = PLAYING.remove(player);
        KeyframeAnimationPlayer playing = playback == null ? null : playback.animation;
        if (playing != null && player instanceof AbstractClientPlayer clientPlayer
                && PlayerAnimationAccess.getPlayerAssociatedData(clientPlayer).get(Magitech.id("animation"))
                instanceof ModifierLayer<?> layer && layer.getAnimation() == playing) {
            playing.stop();
        }
    }

    private static void animate(Player player, ResourceLocation id, Playback playback) {
        if (PlayerAnimationRegistry.getAnimation(id) instanceof KeyframeAnimation animation) {
            var playing = new KeyframeAnimationPlayer(animation);
            AnimationHelper.playAnim(player, playing);
            playback.animation = playing;
        }
    }

    private static void withStaff(Player player, ItemStack staff, @Nullable InteractionHand hand, Runnable effect) {
        if (hand == null) {
            StaffBeltPerformance.withStaff(player, staff, () -> {
                effect.run();
                return true;
            });
        } else {
            effect.run();
        }
    }

    private static final class Playback {
        private final Spell spell;
        private final ItemStack staff;
        private final @Nullable InteractionHand hand;
        private @Nullable KeyframeAnimationPlayer animation;
        private int lastTick = -1;

        private Playback(Spell spell, ItemStack staff, @Nullable InteractionHand hand) {
            this.spell = spell;
            this.staff = staff;
            this.hand = hand;
        }
    }
}
