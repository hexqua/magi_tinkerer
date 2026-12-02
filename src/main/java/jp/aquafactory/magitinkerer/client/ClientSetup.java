package jp.aquafactory.magitinkerer.client;

import jp.aquafactory.magitinkerer.MagiTinkerer;
import jp.aquafactory.magitinkerer.client.block.mender.ManaDurumMenderRenderer;
import jp.aquafactory.magitinkerer.client.item.ToolMaterialCreativeTabs;
import jp.aquafactory.magitinkerer.client.item.staffbelt.StaffBeltKeys;
import jp.aquafactory.magitinkerer.client.item.staffbelt.StaffBeltTooltip;
import jp.aquafactory.magitinkerer.client.item.travel.TravelItemClient;
import jp.aquafactory.magitinkerer.client.model.ConnectedGlassClientRegistration;
import jp.aquafactory.magitinkerer.config.ClientConfig;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;

public final class ClientSetup {
    private ClientSetup() {
    }

    public static void register(IEventBus modBus, ModContainer container) {
        ClientConfig.register(container);
        TravelItemClient.register(modBus);
        StaffBeltKeys.register(modBus);
        modBus.addListener(StaffBeltTooltip::register);
        modBus.addListener(ManaDurumMenderRenderer::register);
        modBus.addListener(ConnectedGlassClientRegistration::modifyModels);
        if (!ModList.get().isLoaded(MagiTinkerer.MALUM_MOD_ID)) {
            modBus.addListener(ToolMaterialCreativeTabs::hideSoulstainedSteel);
        }
    }
}
