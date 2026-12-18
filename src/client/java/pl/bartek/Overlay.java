package pl.bartek;

import org.joml.Vector3f;
import pl.bartek.gui.Draw;

import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Camera;

/**
 * Rysuje na HUD-zie znacznik oznaczonego gracza: tracer, ramke w narozach,
 * name tag (nick + zdrowie + czas) i dystans. Wszystko 2D, lokalnie.
 */
public final class Overlay {
    private Overlay() {}

    private static float[] project(Vec3 p, Camera cam, int w, int h, double fovDeg) {
        Vec3 c = cam.getPosition();
        double dx = p.x - c.x, dy = p.y - c.y, dz = p.z - c.z;
        Vector3f look = cam.getLookVector();
        Vector3f up = cam.getUpVector();
        Vector3f left = cam.getLeftVector();
        double z = dx * look.x() + dy * look.y() + dz * look.z();
        if (z < 0.05) return null;
        double x = dx * left.x() + dy * left.y() + dz * left.z();
        double y = dx * up.x() + dy * up.y() + dz * up.z();
        double f = (h / 2.0) / Math.tan(Math.toRadians(fovDeg) / 2.0);
        return new float[]{(float) (w / 2.0 - x / z * f), (float) (h / 2.0 - y / z * f), (float) z};
    }

    public static void render(GuiGraphics g, float pt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui || Marks.ACTIVE.isEmpty()) return;
        Font font = mc.font;
        int sw = g.guiWidth(), sh = g.guiHeight();
        Camera cam = mc.gameRenderer.getMainCamera();
        double fov = mc.options.fov().get();
        int rgb = Config.tracerRgb();
        long now = System.currentTimeMillis();

        for (Marks.Mark m : List.copyOf(Marks.ACTIVE)) {
            Player p = mc.level.getPlayerByUUID(m.id());
            if (p == null || p == mc.player) continue;

            Vec3 pos = p.getPosition(pt);
            double hw = p.getBbWidth() / 2.0, bh = p.getBbHeight();

            float[] c = project(new Vec3(pos.x, pos.y + bh / 2.0, pos.z), cam, sw, sh, fov);
            if (c == null) continue; // za plecami

            float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
            boolean all = true;
            for (int i = 0; i < 8; i++) {
                double ex = pos.x + ((i & 1) == 0 ? -hw : hw);
                double ey = pos.y + ((i & 2) == 0 ? 0 : bh);
                double ez = pos.z + ((i & 4) == 0 ? -hw : hw);
                float[] s = project(new Vec3(ex, ey, ez), cam, sw, sh, fov);
                if (s == null) { all = false; break; }
                minX = Math.min(minX, s[0]); maxX = Math.max(maxX, s[0]);
                minY = Math.min(minY, s[1]); maxY = Math.max(maxY, s[1]);
            }
            if (!all) { minX = c[0] - 10; maxX = c[0] + 10; minY = c[1] - 20; maxY = c[1] + 20; }

            // tracer od dolu ekranu do gracza
            Draw.line(g, sw / 2f, sh, c[0], c[1], Draw.argb(rgb, 0.85f), 1);

            // dystans na koncu linii
            if (Config.distance) {
                String d = Math.round(mc.player.distanceTo(p)) + "m";
                Draw.text(g, font, d, c[0] + 5, c[1] - 3, 0xFFFFFFFF, 0.75f);
            }

            // ramka w narozach
            if (Config.box) {
                int x0 = Math.round(minX), y0 = Math.round(minY), x1 = Math.round(maxX), y1 = Math.round(maxY);
                int len = Math.max(2, Math.min(8, Math.min((x1 - x0) / 3, (y1 - y0) / 3)));
                int col = Draw.argb(rgb, 0.95f);
                g.fill(x0, y0, x0 + len, y0 + 1, col); g.fill(x0, y0, x0 + 1, y0 + len, col);
                g.fill(x1 - len, y0, x1, y0 + 1, col); g.fill(x1 - 1, y0, x1, y0 + len, col);
                g.fill(x0, y1 - 1, x0 + len, y1, col); g.fill(x0, y1 - len, x0 + 1, y1, col);
                g.fill(x1 - len, y1 - 1, x1, y1, col); g.fill(x1 - 1, y1 - len, x1, y1, col);
            }

            // pasek zdrowia (pionowy, po lewej od ramki)
            if (Config.healthBar) {
                float max = Math.max(1f, p.getMaxHealth());
                float ratio = Math.max(0f, Math.min(1f, p.getHealth() / max));
                int bx = Math.round(minX) - 5, top = Math.round(minY), bot = Math.round(maxY);
                int hgt = Math.max(4, bot - top);
                g.fill(bx - 1, top - 1, bx + 3, bot + 1, Draw.argb(0x000000, 0.65f));
                int fillH = Math.round(hgt * ratio);
                int col = 0xFF000000 | Draw.mix(0xFF3B3B, 0x3DDC6B, ratio);
                g.fill(bx, bot - fillH, bx + 2, bot, col);
            }

            // name tag nad glowa
            if (Config.nameTag) {
                String hp = " \u271A " + Math.round(p.getHealth());
                String l2 = "Bomba \u2022 " + Marks.fmtClock(m.end() - now);
                String name = m.name();
                int w1 = font.width(name) + font.width(hp);
                int tw = Math.max(w1, font.width(l2)) + 8;
                int th = 23;
                float s = 0.8f;
                float tx = (minX + maxX) / 2f - tw * s / 2f;
                float ty = minY - 5 - th * s;
                g.pose().pushPose();
                g.pose().translate(tx, ty, 0f);
                g.pose().scale(s, s, 1f);
                Draw.rrect(g, 0, 0, tw, th, 3, Draw.argb(0x0C0F14, 0.82f));
                Draw.rrectOutline(g, 0, 0, tw, th, 3, Draw.argb(rgb, 0.9f));
                g.drawString(font, name, 4, 3, 0xFFFFFFFF, false);
                g.drawString(font, hp, 4 + font.width(name), 3, 0xFF55FF55, false);
                g.drawString(font, l2, 4, 13, 0xFF000000 | rgb, false);
                g.pose().popPose();
            }
        }
    }
}
