package jp.aquafactory.magitinkerer.client.item.staffbelt;

import com.mojang.blaze3d.platform.InputConstants;
import jp.aquafactory.magitinkerer.item.staffbelt.StaffBeltCast;
import jp.aquafactory.magitinkerer.item.staffbelt.StaffBeltItem;
import jp.aquafactory.magitinkerer.item.staffbelt.StaffBeltNetwork;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyMappingLookup;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import net.stln.magitech.content.event.KeyMappingEvent;
import net.stln.magitech.helper.CuriosHelper;
import org.lwjgl.glfw.GLFW;

public final class StaffBeltKeys {
    private static final KeyMapping CAST = new KeyMapping(StaffBeltItem.CAST_KEY, KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, "key.categories.magitinkerer");
    // NeoForge の共有テーブルを参照し、修飾キーの優先を含めて実際の押下の配送先を判定する。
    private static final KeyMappingLookup KEY_MAPPINGS = new KeyMappingLookup();
    private static HeldInput held;

    private StaffBeltKeys() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(StaffBeltKeys::registerMapping);
        NeoForge.EVENT_BUS.addListener(StaffBeltKeys::onKey);
        NeoForge.EVENT_BUS.addListener(StaffBeltKeys::onMouseButton);
        NeoForge.EVENT_BUS.addListener(StaffBeltKeys::onClientTick);
        NeoForge.EVENT_BUS.addListener(StaffBeltKeys::onScreenOpening);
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
        //noinspection StatementWithEmptyBody
        while (CAST.consumeClick()) {
            // キーリピートや画面遷移前の入力を次の押下へ持ち越さない.
            // do nothing.
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (action == GLFW.GLFW_RELEASE && held != null && held.key().equals(key)) {
            cancel(minecraft);
        }
        if (held == null && clicked && action == GLFW.GLFW_PRESS && CAST.isActiveAndMatches(key)
                && minecraft.screen == null && minecraft.isWindowActive()
                && minecraft.player != null && !minecraft.player.isUsingItem()
                && !StaffBeltCast.findEquippedBelt(minecraft.player).isEmpty()
                && !toolBeltTakesInput(minecraft.player, key)) {
            held = new HeldInput(key, minecraft.player);
            PacketDistributor.sendToServer(StaffBeltNetwork.CastRequest.INSTANCE);
        }
    }

    private static boolean toolBeltTakesInput(LocalPlayer player, InputConstants.Key key) {
        return CuriosHelper.getToolBeltStack(player).isPresent()
                && KEY_MAPPINGS.getAll(key).contains(KeyMappingEvent.TOOL_BELT.get());
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (held != null && (minecraft.player != held.player() || minecraft.screen != null
                || !minecraft.isWindowActive() || !CAST.getKey().equals(held.key()) || !CAST.isDown())) {
            cancel(minecraft);
        }
    }

    private static void onScreenOpening(ScreenEvent.Opening event) {
        if (event.getNewScreen() != null) {
            cancel(Minecraft.getInstance());
        }
    }

    private static void cancel(Minecraft minecraft) {
        HeldInput input = held;
        held = null;
        if (input != null && minecraft.player == input.player() && minecraft.getConnection() != null) {
            PacketDistributor.sendToServer(StaffBeltNetwork.CancelRequest.INSTANCE);
        }
    }

    private record HeldInput(InputConstants.Key key, LocalPlayer player) {
    }
}
