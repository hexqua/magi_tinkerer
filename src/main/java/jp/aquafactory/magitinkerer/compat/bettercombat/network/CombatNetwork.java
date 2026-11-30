package jp.aquafactory.magitinkerer.compat.bettercombat.network;

import jp.aquafactory.magitinkerer.compat.bettercombat.client.ClientCombat;
import jp.aquafactory.magitinkerer.compat.bettercombat.combat.CombatServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class CombatNetwork {
    private CombatNetwork() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("3");
        registrar.playToServer(AttackRequest.TYPE, AttackRequest.CODEC, (request, context) ->
                context.enqueueWork(() -> {
                    ServerPlayer player = (ServerPlayer) context.player();
                    CombatServer.attack(player, request).ifPresentOrElse(result -> {
                                PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, result.effects());
                                if (result.combo() != request.combo()) {
                                    PacketDistributor.sendToPlayer(player,
                                            new AttackComboSync(request.sequence(), result.combo() + 1, false));
                                }
                            },
                            () -> PacketDistributor.sendToPlayer(player,
                                    new AttackComboSync(request.sequence(), CombatServer.nextCombo(player), true)));
                }));
        registrar.playToClient(AttackEffects.TYPE, AttackEffects.CODEC, (effects, context) ->
                context.enqueueWork(() -> ClientCombat.show(effects)));
        registrar.playToClient(AttackComboSync.TYPE, AttackComboSync.CODEC, (sync, context) ->
                context.enqueueWork(() -> ClientCombat.syncCombo(sync)));
    }
}
