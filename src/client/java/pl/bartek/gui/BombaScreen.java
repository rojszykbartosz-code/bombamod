package pl.bartek.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Czysto kosmetyczny panel-zart. Nic tu nie wysyla zadnych danych
 * ani pakietow - to tylko lokalna animacja paska i tekstu na Twoim ekranie.
 */
public class BombaScreen extends Screen {
    private EditBox search;
    private String target = null;
    private long attackStart = -1;
    private static final long DURATION_MS = 6000;
    private String tab = "atak";

    public BombaScreen() { super(Component.literal("BombaMod")); }

    @Override
    protected void init() {
        int px = width / 2 - 220, py = height / 2 - 140;
        search = new EditBox(font, px + 150, py + 10, 220, 20, Component.literal("Szukaj gracza..."));
        addRenderableWidget(search);

        addRenderableWidget(Button.builder(Component.literal("Gracze"), b -> tab = "gracze")
                .bounds(px, py + 50, 140, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Atak"), b -> tab = "atak")
                .bounds(px, py + 75, 140, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Historia"), b -> tab = "historia")
                .bounds(px, py + 100, 140, 20).build());

        addRenderableWidget(Button.builder(Component.literal("§bATAK (zart)"), b -> {
            target = search.getValue().isBlank() ? "Nieznany_Gracz" : search.getValue();
            attackStart = System.currentTimeMillis();
        }).bounds(px + 150, py + 250, 150, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Anuluj"), b -> {
            attackStart = -1; target = null;
        }).bounds(px + 310, py + 250, 60, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        this.renderBackground(g, mouseX, mouseY, delta);
        int px = width / 2 - 220, py = height / 2 - 140;
        int w = 440, h = 300;

        g.fill(px, py, px + w, py + h, 0xE0121222);
        g.renderOutline(px, py, w, h, 0xFF00E6C8);
        g.fill(px, py, px + 150, py + h, 0xE01A1A2E);
        g.drawString(font, "§bBOMBAMOD", px + 12, py + 12, 0xFFFFFFFF, false);

        super.render(g, mouseX, mouseY, delta);

        g.drawString(font, "§e" + tab.toUpperCase(), px + 160, py + 40, 0xFFFFFFFF, false);

        if (target != null && attackStart > 0) {
            long elapsed = System.currentTimeMillis() - attackStart;
            float prog = Math.min(1f, elapsed / (float) DURATION_MS);
            int barX = px + 160, barY = py + 140, barW = 260, barH = 16;
            g.drawString(font, "§aBomba", barX, barY - 24, 0xFFFFFFFF, false);
            g.drawString(font, "§7cel: " + target, barX, barY - 12, 0xFFFFFFFF, false);
            g.fill(barX, barY, barX + barW, barY + barH, 0xFF222233);
            g.fill(barX, barY, barX + (int) (barW * prog), barY + barH, 0xFF17D9B4);

            if (prog >= 1f) {
                g.drawString(font, "§c§lTo tylko zart - nic nie zostalo wyslane :)",
                        barX, barY + 30, 0xFFFFFFFF, false);
            }
        } else {
            g.drawString(font, "§7Wpisz nick i kliknij ATAK zeby zobaczyc zart.",
                    px + 160, py + 140, 0xFFAAAAAA, false);
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
