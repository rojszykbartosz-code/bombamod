package pl.bartek;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import pl.bartek.gui.BombaScreen;

public class BombaKeybind {
    private static KeyMapping OPEN;

    /** Zmiana klawisza z poziomu panelu. */
    public static void rebind(int key, int scan) {
        OPEN.setKey(InputConstants.getKey(key, scan));
        KeyMapping.resetMapping();
        Minecraft.getInstance().options.save();
    }

    /** Czytelna nazwa klawisza, np. "B" albo "RIGHT SHIFT". */
    public static String keyName() {
        String k = OPEN.saveString();
        int i = k.lastIndexOf('.');
        String n = i >= 0 ? k.substring(i + 1) : k;
        return n.replace('_', ' ').toUpperCase();
    }

    public static void register() {
        OPEN = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.bartekfx.bomba", InputConstants.Type.KEYSYM,
                InputConstants.KEY_B, "category.bartekfx"));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (OPEN.consumeClick()) {
                if (mc.screen == null) mc.setScreen(new BombaScreen());
            }
        });
    }
}
