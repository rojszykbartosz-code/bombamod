package pl.bartek;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/** Male pomocniki korzystajace z klas Minecrafta (dzwieki, schowek) - w jednym miejscu. */
public final class Compat {
    private Compat() {}

    public static void play(String id, float pitch) {
        if (!Config.sounds || Config.volume <= 0.01f) return;
        try {
            Minecraft mc = Minecraft.getInstance();
            SoundEvent ev = SoundEvent.createVariableRangeEvent(ResourceLocation.withDefaultNamespace(id));
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ev, pitch, Config.volume));
        } catch (Throwable ignored) {
        }
    }

    public static void click() { play("ui.button.click", 1.0f); }

    public static void ding() { play("block.note_block.pling", 1.6f); }

    public static void boom() { play("entity.tnt.primed", 1.0f); }

    public static void copy(String s) {
        try {
            Minecraft.getInstance().keyboardHandler.setClipboard(s);
        } catch (Throwable ignored) {
        }
    }
}
