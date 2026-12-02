package jp.aquafactory.magitinkerer.client.item.staffbelt;

import com.mojang.blaze3d.platform.InputConstants;
import jp.aquafactory.magitinkerer.item.staffbelt.StaffBeltCast;
import jp.aquafactory.magitinkerer.item.staffbelt.StaffBeltItem;
import jp.aquafactory.magitinkerer.item.staffbelt.StaffBeltNetwork;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

public final class StaffBeltKeys {
    private static final KeyMapping CAST = new KeyMapping(StaffBeltItem.CAST_KEY, KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, KeyMapping.CATEGORY_GAMEPLAY);

    private StaffBeltKeys() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(StaffBeltKeys::registerMapping);
        NeoForge.EVENT_BUS.addListener(StaffBeltKeys::onKey);
        NeoForge.EVENT_BUS.addListener(StaffBeltKeys::onMouseButton);
    }

    private static void registerMapping(RegisterKeyMappingsEvent event) {
        event.register(CAST);
    }

    private static void onKey(InputEvent.Key event) {
        onInput(InputConstants.getKey(event.getKey(), event.getScanCode()), event.getAction());
    }

    private static void onMouseButton(InputEvent.MouseButton.Post event) {
        onInput(InputConstants.Type.MOUSE.getOrCreate(event.getButton()), event.getAction());
    }

    private static void onInput(InputConstants.Key key, int action) {
        boolean clicked = CAST.consumeClick();
        while (CAST.consumeClick()) {
            // キーリピートや画面遷移前の入力を次の押下へ持ち越さない。
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (clicked && action == GLFW.GLFW_PRESS && CAST.isActiveAndMatches(key)
                && minecraft.screen == null && minecraft.isWindowActive()
                && minecraft.player != null && !minecraft.player.isUsingItem()
                && !StaffBeltCast.findEquippedBelt(minecraft.player).isEmpty()) {
            PacketDistributor.sendToServer(StaffBeltNetwork.CastRequest.INSTANCE);
        }
    }
}
