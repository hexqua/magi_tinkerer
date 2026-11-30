package jp.aquafactory.magitinkerer;

import jp.aquafactory.magitinkerer.compat.bettercombat.client.ClientCombat;
import jp.aquafactory.magitinkerer.compat.bettercombat.network.CombatNetwork;
import jp.aquafactory.magitinkerer.compat.malum.MalumSoulhunter;
import jp.aquafactory.magitinkerer.compat.malum.network.SpellweavingNetwork;
import jp.aquafactory.magitinkerer.datagen.DataGenerators;
import jp.aquafactory.magitinkerer.machine.MenderContent;
import jp.aquafactory.magitinkerer.machine.client.ManaDurumMenderRenderer;
import jp.aquafactory.magitinkerer.magicitem.TravelItemContent;
import jp.aquafactory.magitinkerer.magicitem.client.TravelItemClient;
import jp.aquafactory.magitinkerer.material.MaterialContent;
import jp.aquafactory.magitinkerer.material.ToolMaterials;
import jp.aquafactory.magitinkerer.material.client.ConnectedGlassClientRegistration;
import jp.aquafactory.magitinkerer.material.client.ToolMaterialCreativeTabs;
import jp.aquafactory.magitinkerer.wrench.WrenchContent;
import jp.aquafactory.magitinkerer.wrench.client.WrenchOverlayConfig;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

@Mod(MagiTinkerer.MOD_ID)
public final class MagiTinkerer {
    public static final String MOD_ID = "magitinkerer";
    public static final String BETTER_COMBAT_MOD_ID = "bettercombat";
    public static final String MALUM_MOD_ID = "malum";

    public MagiTinkerer(IEventBus modBus, Dist dist, ModContainer container) {
        MaterialContent.register(modBus);
        ToolMaterials.register(modBus);
        MenderContent.register(modBus);
        TravelItemContent.register(modBus, container);
        WrenchContent.register(modBus);
        modBus.addListener(DataGenerators::gatherData);
        if (dist == Dist.CLIENT) {
            WrenchOverlayConfig.register(container);
            TravelItemClient.register(modBus);
            modBus.addListener(ManaDurumMenderRenderer::register);
            modBus.addListener(ConnectedGlassClientRegistration::modifyModels);
            if (!ModList.get().isLoaded(MALUM_MOD_ID)) {
                modBus.addListener(ToolMaterialCreativeTabs::hideSoulstainedSteel);
            }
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
