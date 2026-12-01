package jp.aquafactory.magitinkerer.item.wrench;

import com.mojang.logging.LogUtils;
import net.stln.magitech.core.api.mana.flow.network.NetworkSnapshot;
import net.stln.magitech.core.api.mana.flow.network.manager.ManaNetworkInstance;
import net.stln.magitech.core.api.mana.flow.network.manager.ManaNetworkManager;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;

final class MagitechNetworkView {
    private static final Logger LOGGER = LogUtils.getLogger();
    // Magitech 2.4.7 に接続辺を列挙する公開 API がないため、読み取りをここに限定する。
    private static Field networks = findNetworksField();

    private MagitechNetworkView() {
    }

    static List<NetworkSnapshot> snapshots(ManaNetworkManager manager) {
        if (networks == null) {
            return List.of();
        }
        try {
            if (!(networks.get(manager) instanceof Map<?, ?> map)) {
                return List.of();
            }
            Collection<?> values = map.values();
            return values.stream().filter(ManaNetworkInstance.class::isInstance)
                    .map(ManaNetworkInstance.class::cast).map(ManaNetworkInstance::getSnapshot)
                    .filter(Objects::nonNull).toList();
        } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
            LOGGER.warn("Could not read Magitech networks for the wrench overlay", exception);
            networks = null;
            return List.of();
        }
    }

    private static Field findNetworksField() {
        try {
            Field field = ManaNetworkManager.class.getDeclaredField("networks");
            if (Map.class.isAssignableFrom(field.getType()) && field.trySetAccessible()) {
                return field;
            }
            LOGGER.warn("The Magitech network map is unavailable to the wrench overlay");
        } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
            LOGGER.warn("The Magitech network map is unavailable to the wrench overlay", exception);
        }
        return null;
    }
}
