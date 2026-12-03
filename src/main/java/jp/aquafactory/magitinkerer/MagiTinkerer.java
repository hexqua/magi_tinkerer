package jp.aquafactory.magitinkerer;

import jp.aquafactory.magitinkerer.block.mender.ManaDurumMenderBlockEntity;
import jp.aquafactory.magitinkerer.client.ClientSetup;
import jp.aquafactory.magitinkerer.compat.bettercombat.client.ClientCombat;
import jp.aquafactory.magitinkerer.compat.bettercombat.network.CombatNetwork;
import jp.aquafactory.magitinkerer.compat.malum.MalumSoulhunter;
import jp.aquafactory.magitinkerer.compat.malum.network.SpellweavingNetwork;
import jp.aquafactory.magitinkerer.config.ServerConfig;
import jp.aquafactory.magitinkerer.datagen.DataGenerators;
import jp.aquafactory.magitinkerer.item.staffbelt.StaffBeltNetwork;
import jp.aquafactory.magitinkerer.item.travel.TravelEffects;
import jp.aquafactory.magitinkerer.item.wrench.BattleWrenchItem;
import jp.aquafactory.magitinkerer.item.wrench.WrenchNetwork;
import jp.aquafactory.magitinkerer.registry.BlockEntityRegistry;
import jp.aquafactory.magitinkerer.registry.BlockRegistry;
import jp.aquafactory.magitinkerer.registry.CreativeTabRegistry;
import jp.aquafactory.magitinkerer.registry.ItemRegistry;
import jp.aquafactory.magitinkerer.registry.SoundRegistry;
import jp.aquafactory.magitinkerer.registry.ToolMaterialRegistry;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

@Mod(MagiTinkerer.MOD_ID)
public final class MagiTinkerer {
    public static final String MOD_ID = "magitinkerer";
    public static final String BETTER_COMBAT_MOD_ID = "bettercombat";
    public static final String MALUM_MOD_ID = "malum";
    public static final String FARMERS_DELIGHT_MOD_ID = "farmersdelight";

    public MagiTinkerer(IEventBus modBus, Dist dist, ModContainer container) {
        BlockRegistry.register(modBus);
        BlockEntityRegistry.register(modBus);
        ItemRegistry.register(modBus);
        CreativeTabRegistry.register(modBus);
        SoundRegistry.register(modBus);
        ToolMaterialRegistry.register(modBus);

        modBus.addListener(ManaDurumMenderBlockEntity::registerCapabilities);
        ServerConfig.register(container);
        modBus.addListener(TravelEffects::register);
        modBus.addListener(StaffBeltNetwork::register);
        modBus.addListener(WrenchNetwork::register);
        NeoForge.EVENT_BUS.addListener(BattleWrenchItem::addTooltip);
        modBus.addListener(DataGenerators::gatherData);

        if (dist == Dist.CLIENT) {
            ClientSetup.register(modBus, container);
        }

        if (ModList.get().isLoaded(BETTER_COMBAT_MOD_ID)) {
            modBus.addListener(CombatNetwork::register);
            if (dist == Dist.CLIENT) {
                modBus.addListener(ClientCombat::setup);
            }
        }
        if (ModList.get().isLoaded(MALUM_MOD_ID)) {
            MalumSoulhunter.register();
            SpellweavingNetwork.register(modBus, dist);
        }
    }
}
