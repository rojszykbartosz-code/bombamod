package pl.bartek;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.InteractionResult;

public class BartekFX implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BombaKeybind.register();
        // wybuch czasteczek przy uderzeniu
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (level.isClientSide) {
                for (int i = 0; i < 25; i++) {
                    level.addParticle(i % 2 == 0 ? ParticleTypes.END_ROD : ParticleTypes.ENCHANTED_HIT,
                            entity.getRandomX(0.8), entity.getRandomY(), entity.getRandomZ(0.8),
                            (Math.random() - 0.5) * 0.3, Math.random() * 0.2, (Math.random() - 0.5) * 0.3);
                }
            }
            return InteractionResult.PASS;
        });

        // fioletowy slad podczas chodzenia
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            var p = mc.player;
            if (p == null || mc.level == null || mc.isPaused()) return;
            if (p.getDeltaMovement().horizontalDistanceSqr() > 0.005) {
                mc.level.addParticle(ParticleTypes.WITCH, p.getRandomX(0.6), p.getY() + 0.1, p.getRandomZ(0.6), 0, 0, 0);
            }
        });

        // teczowy HUD
        HudRenderCallback.EVENT.register((g, delta) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.options.hideGui) return;
            String[] lines = {
                "BartekFX",
                "FPS: " + mc.getFps(),
                "XYZ: " + mc.player.getBlockX() + " " + mc.player.getBlockY() + " " + mc.player.getBlockZ()
            };
            for (int i = 0; i < lines.length; i++) {
                float hue = ((System.currentTimeMillis() + i * 300L) % 4000L) / 4000f;
                int color = 0xFF000000 | java.awt.Color.HSBtoRGB(hue, 0.7f, 1f);
                g.drawString(mc.font, lines[i], 6, 6 + i * 11, color, true);
            }
        });
    }
}
