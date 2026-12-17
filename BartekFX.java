package pl.bartek;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

/**
 * BombaMod v1.2.0 - czysto kosmetyczny panel + znacznik gracza rysowany lokalnie.
 * Nic tu nie wysyla zadnych danych ani pakietow.
 */
public class BartekFX implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Config.load();
        Marks.init();
        BombaKeybind.register();
        FindCommand.register();
        ClientTickEvents.END_CLIENT_TICK.register(Marks::tick);
        HudRenderCallback.EVENT.register((g, delta) ->
                Overlay.render(g, delta.getGameTimeDeltaPartialTick(true)));
    }
}
