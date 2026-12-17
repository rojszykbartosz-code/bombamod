package pl.bartek.gui;

import org.lwjgl.glfw.GLFW;
import pl.bartek.BombaKeybind;
import pl.bartek.Compat;
import pl.bartek.Config;
import pl.bartek.FakeIp;
import pl.bartek.Marks;
import pl.bartek.Theme;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.gui.components.PlayerFaceRenderer;

/**
 * Panel BombaMod. Czysto kosmetyczny - "bomba" to tylko lokalny znacznik
 * (tracer + name tag) rysowany na Twoim ekranie. Nic nie jest wysylane na serwer.
 */
public class BombaScreen extends Screen {
    // uklad (wspolrzedne lokalne panelu)
    private static final int W = 470, H = 300, SB = 92;
    private static final int CL = 101, CR = 458;
    private static final int LIST_TOP = 34, LIST_BOTTOM = H - 8, ROW_H = 24, ROW_GAP = 3;
    private static final int HUE_W = 211, OPA_W = 160;

    private static final int[] SWATCHES = {
            0xE8203B, 0xFF8F1F, 0xFFD740, 0x6DF0A8, 0x22F0B0,
            0x3EC8FF, 0x4A80F0, 0xA878FF, 0xF03A8C, 0xFFFFFF
    };

    private enum Tab {
        GRACZE("Gracze", new String[]{"..XXX..", "..XXX..", "..XXX..", ".......", ".XXXXX.", "XXXXXXX", "......."}),
        ATAK("Atak", new String[]{"X.....X", ".X...X.", "..X.X..", "...X...", "..X.X..", ".X...X.", "X.....X"}),
        HISTORIA("Historia", new String[]{".XXXXX.", "X..X..X", "X..X..X", "X..XXXX", "X.....X", "X.....X", ".XXXXX."}),
        USTAWIENIA("Ustawienia", new String[]{"...X...", ".X.X.X.", "..XXX..", "XXX.XXX", "..XXX..", ".X.X.X.", "...X..."}),
        MOTYWY("Motywy", new String[]{"..XXX..", ".X...X.", "X..X..X", "X.XXX.X", "X..X..X", ".X...X.", "..XXX.."}),
        PROFIL("Profil", new String[]{"..XXX..", ".X...X.", ".X...X.", "..XXX..", ".XXXXX.", "X.....X", "X.....X"});

        final String label;
        final String[] icon;

        Tab(String label, String[] icon) { this.label = label; this.icon = icon; }
    }

    private record Entry(UUID id, String name, long seen) {}

    private Tab tab = Tab.GRACZE;
    private String search = "";
    private float scroll = 0f;
    private UUID popupId;
    private String popupName;
    private boolean licenseFull = false;
    private int drag = 0; // 1 = suwak odcienia, 2 = suwak przezroczystosci

    private float ui = 1f, ox, oy;
    private double mx, my;

    private long openAt = System.currentTimeMillis();
    private long lastFrame = System.nanoTime();
    private float uiCur = -1f, animA = 1f;
    private float scrollT = 0f;
    private boolean listening = false;
    private FakeIp.Leak leak;
    private String toastText = "";
    private long toastUntil = 0L;
    private static final int SETTINGS_H = 446;

    private void toast(String s) {
        toastText = s;
        toastUntil = System.currentTimeMillis() + 1500L;
        Compat.ding();
    }

    private float currentMax() {
        int pitch = ROW_H + ROW_GAP;
        return switch (tab) {
            case GRACZE -> maxScroll(entries().size(), pitch);
            case ATAK -> maxScroll(Marks.ACTIVE.size(), pitch);
            case HISTORIA -> maxScroll(Marks.HISTORY.size(), pitch);
            case USTAWIENIA -> maxScroll(SETTINGS_H, 1);
            default -> 0f;
        };
    }

    public BombaScreen() { super(Component.literal("BombaMod")); }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        // bez rozmycia - gra ma byc widoczna przez przezroczysty panel
    }

    @Override
    public void removed() {
        Config.save();
        super.removed();
    }

    // ------------------------------------------------------------------ pomocnicze

    private boolean in(double x, double y, double w, double h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void txt(GuiGraphics g, String s, float x, float y, int color, float sc) {
        Draw.text(g, font, s, x, y, color, sc);
    }

    private void sciss(GuiGraphics g, int x, int y, int w, int h) {
        // enableScissor w 1.21.4 sam uwzglednia aktualna macierz (translate + scale)
        g.enableScissor(x, y, x + w, y + h);
    }

    private int radius() { return Config.rounded ? 8 : 0; }

    private void head(GuiGraphics g, UUID id, int x, int y, int size) {
        ClientPacketListener conn = Minecraft.getInstance().getConnection();
        PlayerInfo info = conn == null ? null : conn.getPlayerInfo(id);
        if (info != null) PlayerFaceRenderer.draw(g, info.getSkin(), x, y, size);
        else PlayerFaceRenderer.draw(g, DefaultPlayerSkin.get(id), x, y, size);
    }

    private void button(GuiGraphics g, int x, int y, int w, int h, String label, boolean primary) {
        int acc = Config.accent();
        boolean hov = in(x, y, w, h);
        int r = Config.rounded ? 4 : 0;
        if (primary) {
            Draw.rrectV(g, x, y, w, h, r,
                    Draw.argb(Draw.mix(acc, 0xFFFFFF, hov ? 0.18f : 0.05f), 0.95f),
                    Draw.argb(Draw.mix(acc, 0x000000, hov ? 0.25f : 0.38f), 0.95f));
            Draw.rrectOutline(g, x, y, w, h, r, Draw.argb(Draw.mix(acc, 0xFFFFFF, 0.35f), 0.9f));
            Draw.centered(g, font, label, x + w / 2f, y + (h - 8) / 2f + 0.5f, 0xFFFFFFFF, 1f);
        } else {
            Draw.rrect(g, x, y, w, h, r, Draw.argb(0xFFFFFF, hov ? 0.14f : 0.07f));
            Draw.rrectOutline(g, x, y, w, h, r, Draw.argb(0xFFFFFF, 0.16f));
            Draw.centered(g, font, label, x + w / 2f, y + (h - 8) / 2f + 0.5f, 0xFFC8D0D8, 0.9f);
        }
    }

    private void toggle(GuiGraphics g, int x, int y, boolean on) {
        int acc = Config.accent();
        int w = 20, h = 10;
        Draw.rrect(g, x, y, w, h, 5, on ? Draw.argb(acc, 0.95f) : Draw.argb(0xFFFFFF, 0.18f));
        int kx = on ? x + w - 9 : x + 1;
        Draw.rrect(g, kx, y + 1, 8, 8, 4, on ? 0xFFFFFFFF : 0xFFB8C0C8);
    }

    private static String ageText(long since) {
        return Marks.fmtAge(System.currentTimeMillis() - since);
    }

    // ------------------------------------------------------------------ render

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        long nowN = System.nanoTime();
        float dt = Math.min(0.1f, (nowN - lastFrame) / 1_000_000_000f);
        lastFrame = nowN;
        float k = 1f - (float) Math.exp(-dt * 14f);

        // plynne skalowanie panelu
        float fit = Math.min((width - 8) / (float) W, (height - 8) / (float) H);
        float target = Math.max(0.3f, Math.min(fit, Config.panelScale));
        if (uiCur < 0f || !Config.smoothScale) uiCur = target;
        else uiCur += (target - uiCur) * k;

        // animacja otwarcia
        float t = Config.smoothAnim ? Math.min(1f, (System.currentTimeMillis() - openAt) / 200f) : 1f;
        animA = 1f - (1f - t) * (1f - t) * (1f - t);
        ui = uiCur * (0.9f + 0.1f * animA);

        // plynne przewijanie
        scrollT = Math.max(0f, Math.min(scrollT, currentMax()));
        if (Config.smoothAnim) scroll += (scrollT - scroll) * k; else scroll = scrollT;
        if (Math.abs(scrollT - scroll) < 0.3f) scroll = scrollT;

        ox = (width - W * ui) / 2f;
        oy = (height - H * ui) / 2f;
        mx = (mouseX - ox) / ui;
        my = (mouseY - oy) / ui;

        g.pose().pushPose();
        g.pose().translate(ox, oy, 0f);
        g.pose().scale(ui, ui, 1f);
        if (popupId != null) drawPopup(g);
        else drawPanel(g);
        g.pose().popPose();
    }

    private void drawPanel(GuiGraphics g) {
                int acc = Config.accent();
        float op = Config.opacity * animA;
        int r = radius();

        Draw.rrectV(g, 0, 0, W, H, r,
                Draw.argb(Draw.mix(Config.base(), acc, 0.12f), op),
                Draw.argb(Config.base(), op));
        Draw.rrectOutline(g, 0, 0, W, H, r, Draw.argb(acc, 0.6f));

        // pasek boczny
        int sbr = Config.rounded ? 6 : 0;
        Draw.rrect(g, 4, 4, SB - 4, H - 8, sbr, Draw.argb(Draw.mix(Config.base(), 0x000000, 0.4f), Math.min(1f, op * 0.9f)));
        Draw.rrectOutline(g, 4, 4, SB - 4, H - 8, sbr, Draw.argb(acc, 0.22f));

        // logo
        Draw.rrect(g, 10, 11, 14, 14, Config.rounded ? 4 : 0, Draw.argb(acc, 1f));
        Draw.centered(g, font, "§lB", 17, 14.5f, 0xFF0B1418, 1f);
        txt(g, "§lBOMBAMOD", 29, 11, 0xFFFFFFFF, 0.9f);
        txt(g, "v1.2.0", 29, 21, 0xFF7C8C94, 0.7f);

        // nawigacja
        Tab[] tabs = Tab.values();
        for (int i = 0; i < tabs.length; i++) {
            int ny = 41 + i * 22;
            boolean sel = tabs[i] == tab;
            boolean hov = in(6, ny, 80, 20);
            if (sel) {
                Draw.rrect(g, 6, ny, 80, 20, Config.rounded ? 5 : 0, Draw.argb(acc, 0.22f));
                Draw.rrectOutline(g, 6, ny, 80, 20, Config.rounded ? 5 : 0, Draw.argb(acc, 0.85f));
            } else if (hov) {
                Draw.rrect(g, 6, ny, 80, 20, Config.rounded ? 5 : 0, Draw.argb(0xFFFFFF, 0.06f));
            }
            drawIcon(g, tabs[i].icon, 12, ny + 6, sel ? (0xFF000000 | acc) : 0xFF7C8C94);
            txt(g, tabs[i].label, 24, ny + 6, sel ? 0xFFFFFFFF : 0xFFAAB4BA, 0.9f);
        }

        txt(g, "by _BartekMcYT", 10, H - 24, 0xFFB4C0C6, 0.8f);
        txt(g, "Licencja MIT", 10, H - 15, 0xFF6C7A82, 0.65f);

        // naglowek tresci
        txt(g, tab.label, CL, 10, 0xFFFFFFFF, 1f);
        g.fill(CL, 22, CL + 16, 23, 0xFF000000 | acc);
        drawSearch(g);

        switch (tab) {
            case GRACZE -> drawPlayers(g);
            case ATAK -> drawAttacks(g);
            case HISTORIA -> drawHistory(g);
            case USTAWIENIA -> drawSettings(g);
            case MOTYWY -> drawThemes(g);
            case PROFIL -> drawProfile(g);
        }
    }

    private void drawIcon(GuiGraphics g, String[] icon, int x, int y, int color) {
        for (int row = 0; row < icon.length; row++) {
            for (int col = 0; col < icon[row].length(); col++) {
                if (icon[row].charAt(col) == 'X') g.fill(x + col, y + row, x + col + 1, y + row + 1, color);
            }
        }
    }

    private void drawSearch(GuiGraphics g) {
        int x = 339, y = 8, w = 119, h = 14;
        Draw.rrect(g, x, y, w, h, 7, Draw.argb(0xFFFFFF, 0.08f));
        Draw.rrectOutline(g, x, y, w, h, 7, Draw.argb(0xFFFFFF, 0.16f));
        if (search.isEmpty()) {
            txt(g, "Wyszukaj gracza...", x + 6, y + 3.5f, 0xFF7C8C94, 0.85f);
        } else {
            boolean blink = (System.currentTimeMillis() / 500) % 2 == 0;
            txt(g, search + (blink ? "|" : ""), x + 6, y + 3.5f, 0xFFFFFFFF, 0.85f);
        }
    }

    private void sectionLabel(GuiGraphics g, String label, int y) {
        int acc = Config.accent();
        txt(g, label, CL, y, 0xFF000000 | acc, 0.7f);
        int lx = CL + Math.round(Draw.width(font, label, 0.7f)) + 5;
        g.fill(lx, y + 3, CR, y + 4, Draw.argb(acc, 0.28f));
    }

    // ------------------------------------------------------------------ gracze

    private List<Entry> entries() {
        Minecraft mc = Minecraft.getInstance();
        List<Entry> out = new ArrayList<>();
        ClientPacketListener conn = mc.getConnection();
        if (conn == null) return out;
        UUID self = mc.player == null ? null : mc.player.getUUID();
        String q = search.toLowerCase(Locale.ROOT);
        for (PlayerInfo info : conn.getOnlinePlayers()) {
            UUID id = info.getProfile().getId();
            if (id.equals(self)) continue;
            String name = info.getProfile().getName();
            if (!isRealPlayer(id, name)) continue;
            if (!q.isEmpty() && !name.toLowerCase(Locale.ROOT).contains(q)) continue;
            out.add(new Entry(id, name, Marks.FIRST_SEEN.getOrDefault(id, System.currentTimeMillis())));
        }
        out.sort(Comparator.comparingLong(Entry::seen).reversed());
        return out;
    }

    /** Odsiewa NPC-e i falszywe wpisy tab listy: poprawny nick + UUID v4 (premium) lub v3 (offline). */
    private static boolean isRealPlayer(UUID id, String name) {
        if (name == null || !name.matches("[A-Za-z0-9_]{3,16}")) return false;
        int v = id.version();
        return v == 4 || v == 3;
    }

    private float maxScroll(int rows, int rowPitch) {
        return Math.max(0, rows * rowPitch - (LIST_BOTTOM - LIST_TOP));
    }

    private void scrollbar(GuiGraphics g, int rows, int rowPitch) {
        float max = maxScroll(rows, rowPitch);
        if (max <= 0) return;
        int trackH = LIST_BOTTOM - LIST_TOP;
        int thumbH = Math.max(14, Math.round(trackH * trackH / (float) (rows * rowPitch)));
        int ty = LIST_TOP + Math.round((trackH - thumbH) * (scroll / max));
        g.fill(CR - 2, LIST_TOP, CR, LIST_BOTTOM, Draw.argb(0xFFFFFF, 0.08f));
        g.fill(CR - 2, ty, CR, ty + thumbH, 0xFF000000 | Config.accent());
    }

    private void drawPlayers(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        int acc = Config.accent();
        List<Entry> list = entries();
        int pitch = ROW_H + ROW_GAP;
        scroll = Math.max(0, Math.min(scroll, maxScroll(list.size(), pitch)));

        if (list.isEmpty()) {
            Draw.centered(g, font, search.isEmpty() ? "Brak graczy" : "Nie znaleziono gracza",
                    (CL + CR) / 2f, 140, 0xFF7C8C94, 0.9f);
            return;
        }

        sciss(g, CL, LIST_TOP, CR - CL, LIST_BOTTOM - LIST_TOP);
        for (int i = 0; i < list.size(); i++) {
            int y = LIST_TOP + i * pitch - Math.round(scroll);
            if (y + ROW_H < LIST_TOP || y > LIST_BOTTOM) continue;
            Entry e = list.get(i);
            int rw = CR - CL - 6;
            boolean hov = in(CL, y, rw, ROW_H) && my >= LIST_TOP && my < LIST_BOTTOM;
            int rr = Config.rounded ? 4 : 0;
            Draw.rrect(g, CL, y, rw, ROW_H, rr, Draw.argb(0xFFFFFF, hov ? 0.12f : 0.07f));
            Draw.rrectOutline(g, CL, y, rw, ROW_H, rr, hov ? Draw.argb(acc, 0.8f) : Draw.argb(0xFFFFFF, 0.1f));

            head(g, e.id(), CL + 5, y + 4, 16);

            txt(g, e.name(), CL + 26, y + 4, 0xFFFFFFFF, 0.85f);
            String age = ageText(e.seen());
            int nx = CL + 26 + Math.round(Draw.width(font, e.name(), 0.85f)) + 5;
            int cw = Math.round(Draw.width(font, age, 0.7f)) + 6;
            Draw.rrect(g, nx, y + 3, cw, 9, Config.rounded ? 3 : 0, Draw.argb(acc, 0.25f));
            txt(g, age, nx + 3, y + 4.5f, 0xFF000000 | Draw.mix(acc, 0xFFFFFF, 0.25f), 0.7f);

            // ekwipunek (maly podglad)
            Player pl = mc.level == null ? null : mc.level.getPlayerByUUID(e.id());
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            for (int s = 0; s < 5; s++) {
                int ix = CL + 26 + s * 10;
                int iy = y + 14;
                ItemStack st = ItemStack.EMPTY;
                if (pl != null) st = s < 4 ? pl.getItemBySlot(slots[s]) : pl.getMainHandItem();
                if (st.isEmpty()) {
                    Draw.rrect(g, ix, iy, 8, 8, 2, Draw.argb(0xFFFFFF, 0.07f));
                } else {
                    g.pose().pushPose();
                    g.pose().translate(ix, iy, 0f);
                    g.pose().scale(0.5f, 0.5f, 1f);
                    g.renderItem(st, 0, 0);
                    g.pose().popPose();
                }
            }
        }
        g.disableScissor();
        scrollbar(g, list.size(), pitch);
    }

    // ------------------------------------------------------------------ atak / historia

    private void drawAttacks(GuiGraphics g) {
        int acc = Config.accent();
        List<Marks.Mark> list = new ArrayList<>(Marks.ACTIVE);
        if (list.isEmpty()) {
            Draw.centered(g, font, "Brak aktywnych ataków", (CL + CR) / 2f, 140, 0xFF7C8C94, 0.9f);
            return;
        }
        int pitch = ROW_H + ROW_GAP;
        scroll = Math.max(0, Math.min(scroll, maxScroll(list.size(), pitch)));
        long now = System.currentTimeMillis();
        sciss(g, CL, LIST_TOP, CR - CL, LIST_BOTTOM - LIST_TOP);
        for (int i = 0; i < list.size(); i++) {
            int y = LIST_TOP + i * pitch - Math.round(scroll);
            if (y + ROW_H < LIST_TOP || y > LIST_BOTTOM) continue;
            Marks.Mark m = list.get(i);
            int rw = CR - CL - 6;
            int rr = Config.rounded ? 4 : 0;
            Draw.rrect(g, CL, y, rw, ROW_H, rr, Draw.argb(0xFFFFFF, 0.07f));
            Draw.rrectOutline(g, CL, y, rw, ROW_H, rr, Draw.argb(acc, 0.45f));
            head(g, m.id(), CL + 5, y + 4, 16);
            txt(g, m.name(), CL + 26, y + 4, 0xFFFFFFFF, 0.85f);
            long left = m.end() - now;
            txt(g, "Bomba \u2022 " + Marks.fmtClock(left), CL + 26, y + 14, 0xFF000000 | acc, 0.75f);
            float prog = 1f - Math.max(0f, Math.min(1f, left / (float) Marks.DURATION_MS));
            int barX = CL + 110, barW = rw - 110 - 62;
            Draw.rrect(g, barX, y + 10, barW, 4, 2, Draw.argb(0xFFFFFF, 0.12f));
            Draw.rrect(g, barX, y + 10, Math.max(2, Math.round(barW * prog)), 4, 2, 0xFF000000 | acc);
            button(g, CL + rw - 54, y + 6, 48, 12, "Anuluj", false);
        }
        g.disableScissor();
        scrollbar(g, list.size(), pitch);
    }

    private void drawHistory(GuiGraphics g) {
        List<Marks.Mark> list = new ArrayList<>(Marks.HISTORY);
        if (list.isEmpty()) {
            Draw.centered(g, font, "Brak historii", (CL + CR) / 2f, 140, 0xFF7C8C94, 0.9f);
            return;
        }
        int pitch = ROW_H + ROW_GAP;
        scroll = Math.max(0, Math.min(scroll, maxScroll(list.size(), pitch)));
        sciss(g, CL, LIST_TOP, CR - CL, LIST_BOTTOM - LIST_TOP);
        for (int i = 0; i < list.size(); i++) {
            int y = LIST_TOP + i * pitch - Math.round(scroll);
            if (y + ROW_H < LIST_TOP || y > LIST_BOTTOM) continue;
            Marks.Mark m = list.get(i);
            int rw = CR - CL - 6;
            int rr = Config.rounded ? 4 : 0;
            Draw.rrect(g, CL, y, rw, ROW_H, rr, Draw.argb(0xFFFFFF, 0.06f));
            Draw.rrectOutline(g, CL, y, rw, ROW_H, rr, Draw.argb(0xFFFFFF, 0.1f));
            head(g, m.id(), CL + 5, y + 4, 16);
            txt(g, m.name(), CL + 26, y + 4, 0xFFFFFFFF, 0.85f);
            txt(g, "Bomba \u2022 " + Marks.fmtAge(System.currentTimeMillis() - m.start()) + " temu",
                    CL + 26, y + 14, 0xFF8C9AA2, 0.75f);
        }
        g.disableScissor();
        scrollbar(g, list.size(), pitch);
    }

    // ------------------------------------------------------------------ ustawienia

    private void rowY(GuiGraphics g, int y, String title, String sub, boolean on) {
        boolean hov = in(CL, y, CR - CL, 18);
        int rr = Config.rounded ? 3 : 0;
        Draw.rrect(g, CL, y, CR - CL, 18, rr, Draw.argb(0xFFFFFF, hov ? 0.11f : 0.07f));
        Draw.rrectOutline(g, CL, y, CR - CL, 18, rr, Draw.argb(0xFFFFFF, 0.08f));
        txt(g, title, CL + 6, y + 3, 0xFFFFFFFF, 0.9f);
        txt(g, sub, CL + 6, y + 11.5f, 0xFF7C8C94, 0.6f);
        toggle(g, CR - 28 - 6, y + 4, on);
    }

    private void sliderRow(GuiGraphics g, int y, String label, float t) {
        int acc = Config.accent();
        txt(g, label, CL, y, 0xFFC8D0D8, 0.8f);
        Draw.rrect(g, CL, y + 11, OPA_W, 4, 2, Draw.argb(0xFFFFFF, 0.14f));
        Draw.rrect(g, CL, y + 11, Math.max(2, Math.round(OPA_W * t)), 4, 2, 0xFF000000 | acc);
        int kx = CL + Math.round(OPA_W * t);
        Draw.rrect(g, kx - 4, y + 9, 8, 8, 4, 0xFFFFFFFF);
    }

    private void hueBar(GuiGraphics g, int y, int cur) {
        for (int i = 0; i < HUE_W; i++) {
            int c = Color.HSBtoRGB(i / (float) HUE_W, 1f, 1f);
            g.fill(CL + i, y + 1, CL + i + 1, y + 7, c | 0xFF000000);
        }
        float[] hsb = Color.RGBtoHSB((cur >> 16) & 255, (cur >> 8) & 255, cur & 255, null);
        int kx = CL + Math.round(hsb[0] * (HUE_W - 1));
        Draw.rrect(g, kx - 4, y, 8, 8, 4, 0xFFFFFFFF);
        Draw.rrect(g, kx - 2, y + 2, 4, 4, 2, 0xFF000000 | cur);
    }

    private void drawSettings(GuiGraphics g) {
        int acc = Config.accent();
        sciss(g, CL - 2, LIST_TOP, CR - CL + 2, LIST_BOTTOM - LIST_TOP);
        g.pose().pushPose();
        g.pose().translate(0f, -scroll, 0f);
        double saveMy = my;
        my = my + scroll;

        sectionLabel(g, "TRACERY", 36);
        txt(g, "Kolor tracera", CL, 47, 0xFFC8D0D8, 0.8f);

        for (int i = 0; i < 11; i++) {
            int x = CL + i * 19, y = 59;
            boolean sel;
            int col;
            if (i < 10) {
                col = SWATCHES[i];
                sel = !Config.tracerFollowTheme && col == Config.tracerColor;
            } else {
                col = acc;
                sel = Config.tracerFollowTheme;
            }
            int rr = Config.rounded ? 3 : 0;
            Draw.rrect(g, x, y, 15, 15, rr, 0xFF000000 | col);
            if (i == 10) Draw.centered(g, font, "T", x + 7.5f, y + 4, 0xFF0B1418, 0.8f);
            if (sel) Draw.rrectOutline(g, x - 1, y - 1, 17, 17, rr, 0xFFFFFFFF);
            else if (in(x, y, 15, 15)) Draw.rrectOutline(g, x - 1, y - 1, 17, 17, rr, Draw.argb(0xFFFFFF, 0.5f));
        }

        txt(g, "Odcień", CL, 82, 0xFFC8D0D8, 0.8f);
        int cur = Config.tracerRgb();
        hueBar(g, 93, cur);

        Draw.rrect(g, 323, 87, 20, 18, Config.rounded ? 4 : 0, 0xFF000000 | cur);
        String hex = String.format("#%06X", cur);
        txt(g, hex, 349, 92, 0xFFFFFFFF, 0.85f);
        g.fill(349, 102, 349 + Math.round(Draw.width(font, hex, 0.85f)), 103, 0xFF000000 | cur);

        sectionLabel(g, "WYŚWIETLANIE", 120);
        rowY(g, 133, "Name tag nad głową", "Nick, atak + czas i zdrowie nad głową celu", Config.nameTag);
        rowY(g, 154, "Ramka wokół gracza", "Narożniki dookoła modelu gracza", Config.box);
        rowY(g, 175, "Dystans przy znaczniku", "Odległość w metrach na końcu linii", Config.distance);
        rowY(g, 196, "Pasek zdrowia", "Pionowy pasek HP po lewej stronie gracza", Config.healthBar);

        sectionLabel(g, "PANEL I ANIMACJE", 224);
        rowY(g, 237, "Płynne animacje", "Animacja otwarcia i płynne przewijanie", Config.smoothAnim);
        rowY(g, 258, "Płynne skalowanie", "Zmiana rozmiaru panelu bez skoków", Config.smoothScale);
        rowY(g, 279, "Własny kolor panelu", "Zamiast motywu użyj koloru z suwaka poniżej", Config.customPanel);
        sliderRow(g, 305, "Skalowanie panelu: " + Math.round(Config.panelScale * 100) + "%",
                (Config.panelScale - 0.6f) / 0.9f);
        txt(g, "Własny kolor", CL, 330, 0xFFC8D0D8, 0.8f);
        hueBar(g, 341, Config.customColor);
        Draw.rrect(g, 323, 335, 20, 18, Config.rounded ? 4 : 0, 0xFF000000 | Config.customColor);
        txt(g, String.format("#%06X", Config.customColor), 349, 340, 0xFFFFFFFF, 0.85f);

        sectionLabel(g, "DŹWIĘKI", 362);
        rowY(g, 375, "Dźwięki interfejsu", "Kliknięcia, kopiowanie i atak", Config.sounds);
        sliderRow(g, 398, "Głośność: " + Math.round(Config.volume * 100) + "%", Config.volume);

        sectionLabel(g, "KLAWISZE", 428);
        button(g, CL, 441, 150, 16,
                listening ? "Naciśnij klawisz..." : "Klawisz panelu: " + BombaKeybind.keyName(), listening);
        txt(g, "Kliknij i naciśnij nowy klawisz (Esc anuluje)", CL + 158, 446, 0xFF7C8C94, 0.65f);

        my = saveMy;
        g.pose().popPose();
        g.disableScissor();
        scrollbar(g, SETTINGS_H, 1);
    }

    private void clickSettings() {
        for (int i = 0; i < 11; i++) {
            if (in(CL + i * 19, 59, 15, 15)) {
                if (i < 10) {
                    Config.tracerColor = SWATCHES[i];
                    Config.tracerFollowTheme = false;
                } else {
                    Config.tracerFollowTheme = true;
                }
                Compat.click();
                return;
            }
        }
        if (in(CL, 91, HUE_W, 12)) { drag = 1; applyHue(mx); return; }
        for (int i = 0; i < 4; i++) {
            if (in(CL, 133 + i * 21, CR - CL, 18)) {
                if (i == 0) Config.nameTag = !Config.nameTag;
                else if (i == 1) Config.box = !Config.box;
                else if (i == 2) Config.distance = !Config.distance;
                else Config.healthBar = !Config.healthBar;
                Compat.click();
                return;
            }
        }
        for (int i = 0; i < 3; i++) {
            if (in(CL, 237 + i * 21, CR - CL, 18)) {
                if (i == 0) Config.smoothAnim = !Config.smoothAnim;
                else if (i == 1) Config.smoothScale = !Config.smoothScale;
                else Config.customPanel = !Config.customPanel;
                Compat.click();
                return;
            }
        }
        if (in(CL - 4, 314, OPA_W + 8, 14)) { drag = 3; applyScale(mx); return; }
        if (in(CL, 339, HUE_W, 12)) { drag = 4; applyCustomHue(mx); return; }
        if (in(CL, 375, CR - CL, 18)) {
            Config.sounds = !Config.sounds;
            Compat.click();
            return;
        }
        if (in(CL - 4, 407, OPA_W + 8, 14)) { drag = 5; applyVolume(mx); return; }
        if (in(CL, 441, 150, 16)) { listening = true; Compat.click(); }
    }

    // ------------------------------------------------------------------ motywy

    private void drawThemes(GuiGraphics g) {
        int acc = Config.accent();
        txt(g, "Motywy (akcent + kolor tła panelu)", CL, 34, 0xFF8C9AA2, 0.75f);
        Theme[] themes = Theme.values();
        for (int i = 0; i < themes.length; i++) {
            Theme t = themes[i];
            int x = CL + (i % 3) * 121, y = 44 + (i / 3) * 32;
            boolean sel = t == Config.theme;
            boolean hov = in(x, y, 115, 26);
            int rr = Config.rounded ? 4 : 0;
            Draw.rrect(g, x, y, 115, 26, rr, Draw.argb(Draw.mix(t.base, 0x000000, 0.2f), 0.85f));
            Draw.rrectOutline(g, x, y, 115, 26, rr,
                    sel ? (0xFF000000 | t.accent) : Draw.argb(hov ? t.accent : 0xFFFFFF, hov ? 0.7f : 0.14f));
            Draw.rrect(g, x + 6, y + 7, 12, 12, Config.rounded ? 3 : 0, 0xFF000000 | t.accent);
            txt(g, t.label, x + 24, y + 6, 0xFFFFFFFF, 0.85f);
            txt(g, sel ? "Aktywny" : "Kliknij, aby wybrać", x + 24, y + 16,
                    sel ? (0xFF000000 | t.accent) : 0xFF7C8C94, 0.6f);
        }

        int pct = Math.round(Config.opacity * 100);
        txt(g, "Przezroczystość panelu: " + pct + "%", CL, 146, 0xFFC8D0D8, 0.8f);
        float t = (Config.opacity - 0.3f) / 0.7f;
        Draw.rrect(g, CL, 158, OPA_W, 4, 2, Draw.argb(0xFFFFFF, 0.14f));
        Draw.rrect(g, CL, 158, Math.max(2, Math.round(OPA_W * t)), 4, 2, 0xFF000000 | acc);
        int kx = CL + Math.round(OPA_W * t);
        Draw.rrect(g, kx - 4, 156, 8, 8, 4, 0xFFFFFFFF);

        txt(g, "Zaokrąglone rogi", CL, 176, 0xFFC8D0D8, 0.85f);
        toggle(g, CL + 100, 174, Config.rounded);
    }

    // ------------------------------------------------------------------ profil

    private static final String MIT_TEXT =
            "Permission is hereby granted, free of charge, to any person obtaining a copy of this software and "
            + "associated documentation files (the \"Software\"), to deal in the Software without restriction, including "
            + "without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell "
            + "copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the "
            + "following conditions: The above copyright notice and this permission notice shall be included in all copies "
            + "or substantial portions of the Software. THE SOFTWARE IS PROVIDED \"AS IS\", WITHOUT WARRANTY OF ANY KIND, "
            + "EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A "
            + "PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR "
            + "ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, "
            + "OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.";

    private void chip(GuiGraphics g, int x, int y, String label, boolean filled) {
        int acc = Config.accent();
        int w = chipWidth(label);
        int rr = Config.rounded ? 3 : 0;
        if (filled) {
            Draw.rrect(g, x, y, w, 9, rr, 0xFF000000 | acc);
            txt(g, label, x + 4, y + 2.2f, 0xFF0B1418, 0.65f);
        } else {
            Draw.rrect(g, x, y, w, 9, rr, Draw.argb(acc, 0.18f));
            Draw.rrectOutline(g, x, y, w, 9, rr, Draw.argb(acc, 0.7f));
            txt(g, label, x + 4, y + 2.2f, 0xFF000000 | Draw.mix(acc, 0xFFFFFF, 0.3f), 0.65f);
        }
    }

    private int chipWidth(String label) { return Math.round(Draw.width(font, label, 0.65f)) + 8; }

    private void drawProfile(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        int acc = Config.accent();
        int rr = Config.rounded ? 5 : 0;

        // karta gracza
        int cy = 34, ch = 66;
        Draw.rrectV(g, CL, cy, CR - CL, ch, rr, Draw.argb(acc, 0.28f), Draw.argb(acc, 0.08f));
        Draw.rrectOutline(g, CL, cy, CR - CL, ch, rr, Draw.argb(acc, 0.6f));
        Draw.rrect(g, CL + 8, cy + 8, 34, 34, Config.rounded ? 4 : 0, Draw.argb(0x000000, 0.5f));
        Draw.rrectOutline(g, CL + 8, cy + 8, 34, 34, Config.rounded ? 4 : 0, Draw.argb(acc, 0.8f));
        if (mc.player != null) PlayerFaceRenderer.draw(g, mc.player.getSkin(), CL + 10, cy + 10, 30);
        Draw.rrect(g, CL + 38, cy + 38, 7, 7, 3, 0xFF0B1418);
        Draw.rrect(g, CL + 39, cy + 39, 5, 5, 2, 0xFF3DDC6B);

        String nick = mc.getUser().getName();
        txt(g, nick, CL + 52, cy + 9, 0xFFFFFFFF, 1.6f);
        int cx = CL + 52;
        chip(g, cx, cy + 28, "OWNER", true);
        cx += chipWidth("OWNER") + 4;
        chip(g, cx, cy + 28, "AUTOR", false);
        cx += chipWidth("AUTOR") + 4;
        chip(g, cx, cy + 28, "v1.2.0", false);
        txt(g, "Twórca i właściciel BombaMod", CL + 52, cy + 41, 0xFFC8D0D8, 0.75f);
        txt(g, "Minecraft 1.21.4 \u00B7 Fabric", CL + 52, cy + 51, 0xFF6C7A82, 0.65f);

        // statystyki
        String[] vals = {
                String.valueOf(Marks.attacksThisSession),
                String.valueOf(Marks.ACTIVE.size()),
                Marks.fmtClock(System.currentTimeMillis() - Marks.sessionStart - 999)
        };
        String[] labs = {"Ataki w sesji", "Aktywne ataki", "Czas sesji"};
        for (int i = 0; i < 3; i++) {
            int x = CL + i * 121, y = 106;
            Draw.rrect(g, x, y, 115, 26, Config.rounded ? 4 : 0, Draw.argb(0xFFFFFF, 0.06f));
            Draw.rrectOutline(g, x, y, 115, 26, Config.rounded ? 4 : 0, Draw.argb(acc, 0.4f));
            txt(g, vals[i], x + 6, y + 4, 0xFF000000 | Draw.mix(acc, 0xFFFFFF, 0.15f), 1.2f);
            txt(g, labs[i], x + 6, y + 17, 0xFF7C8C94, 0.65f);
        }

        // licencja
        int ly = 138, lh = H - 8 - ly;
        Draw.rrect(g, CL, ly, CR - CL, lh, rr, Draw.argb(0xFFFFFF, 0.05f));
        Draw.rrectOutline(g, CL, ly, CR - CL, lh, rr, Draw.argb(acc, 0.35f));
        txt(g, "Licencja", CL + 7, ly + 6, 0xFFFFFFFF, 0.9f);
        chip(g, CL + 7 + 46, ly + 5, "MIT", true);
        button(g, CR - 7 - 64, ly + 4, 64, 12, licenseFull ? "Skrót" : "Pełna treść", true);

        if (!licenseFull) {
            txt(g, "Copyright (c) 2026 _BartekMcYT", CL + 7, ly + 22, 0xFFE0E6EA, 0.75f);
            List<FormattedCharSequence> lines = font.split(Component.literal(
                    "Wolno swobodnie używać, kopiować, modyfikować i rozpowszechniać ten mod — pod warunkiem "
                            + "zachowania informacji o prawach autorskich i treści licencji."),
                    Math.round((CR - CL - 16) / 0.7f));
            int yy = ly + 32;
            for (FormattedCharSequence l : lines) {
                g.pose().pushPose();
                g.pose().translate(CL + 7, yy, 0f);
                g.pose().scale(0.7f, 0.7f, 1f);
                g.drawString(font, l, 0, 0, 0xFF9AA8B0, false);
                g.pose().popPose();
                yy += 8;
            }
            String[] chips = {"Użytek komercyjny", "Modyfikacja", "Dystrybucja", "Użytek prywatny"};
            int px = CL + 7, py = ly + 56;
            for (String c : chips) {
                txt(g, "\u2022 " + c, px, py, 0xFF000000 | acc, 0.65f);
                px += Math.round(Draw.width(font, "\u2022 " + c, 0.65f)) + 8;
            }
            txt(g, "Oprogramowanie dostarczane bez jakiejkolwiek gwarancji.", CL + 7, py + 12, 0xFF6C7A82, 0.65f);
            String lab = "Kontakt (Discord): ";
            txt(g, lab, CL + 7, py + 30, 0xFF8C9AA2, 0.75f);
            txt(g, "_bartekmcyt_", CL + 7 + Math.round(Draw.width(font, lab, 0.75f)), py + 30,
                    0xFF000000 | acc, 0.75f);
        } else {
            sciss(g, CL + 4, ly + 20, CR - CL - 8, lh - 24);
            List<FormattedCharSequence> lines = font.split(Component.literal(MIT_TEXT),
                    Math.round((CR - CL - 20) / 0.6f));
            int yy = ly + 22;
            for (FormattedCharSequence l : lines) {
                g.pose().pushPose();
                g.pose().translate(CL + 7, yy, 0f);
                g.pose().scale(0.6f, 0.6f, 1f);
                g.drawString(font, l, 0, 0, 0xFF9AA8B0, false);
                g.pose().popPose();
                yy += 6;
            }
            g.disableScissor();
        }
    }

    // ------------------------------------------------------------------ popup akcji

    private static final int PW = 340, PH = 210, PX = (W - PW) / 2, PY = (H - PH) / 2;

    private void drawPopup(GuiGraphics g) {
        int acc = Config.accent();
        int rr = Config.rounded ? 8 : 0;
        float a = 0.94f * animA;
        Draw.rrectV(g, PX, PY, PW, PH, rr,
                Draw.argb(Draw.mix(Config.base(), acc, 0.14f), a), Draw.argb(Config.base(), a));
        Draw.rrectOutline(g, PX, PY, PW, PH, rr, Draw.argb(acc, 0.65f));

        Draw.rrect(g, PX + 9, PY + 9, 18, 18, Config.rounded ? 3 : 0, Draw.argb(0x000000, 0.4f));
        head(g, popupId, PX + 10, PY + 10, 16);
        txt(g, popupName, PX + 33, PY + 11, 0xFFFFFFFF, 0.95f);
        txt(g, "Wybierz akcję", PX + 33, PY + 21, 0xFF8C9AA2, 0.7f);
        if (System.currentTimeMillis() < toastUntil) {
            float tw = Draw.width(font, toastText, 0.8f);
            txt(g, toastText, PX + PW - 12 - tw, PY + 14, 0xFF000000 | acc, 0.8f);
        }

        button(g, PX + 10, PY + 34, PW - 20, 16, "Bomba", true);
        Draw.centered(g, font, "Atak na " + (Marks.DURATION_MS / 1000) + " s", PX + PW / 2f, PY + 53, 0xFF7C8C94, 0.65f);

        // IP "z wyciekow" - LOSOWE, nieprawdziwe
        int by = PY + 64;
        int br = Config.rounded ? 4 : 0;
        Draw.rrect(g, PX + 10, by, PW - 20, 112, br, Draw.argb(0xFFFFFF, 0.05f));
        Draw.rrectOutline(g, PX + 10, by, PW - 20, 112, br, Draw.argb(acc, 0.35f));
        String lab = "IP Z WYCIEKÓW";
        txt(g, lab, PX + 16, by + 5, 0xFF000000 | acc, 0.7f);
        chip(g, PX + 16 + Math.round(Draw.width(font, lab, 0.7f)) + 5, by + 4, "losowe", false);
        if (leak == null) leak = FakeIp.forNick(popupName);
        txt(g, leak.ip(), PX + 16, by + 17, 0xFFFFFFFF, 1.2f);
        button(g, PX + PW - 16 - 62, by + 15, 62, 12, "Kopiuj IP", false);
        txt(g, "Serwery (" + leak.servers().size() + ")", PX + 16, by + 33, 0xFF8C9AA2, 0.7f);
        for (int i = 0; i < leak.servers().size(); i++) {
            int col = i / 8, row = i % 8;
            txt(g, "\u2022 " + leak.servers().get(i) + "  " + leak.ips().get(i),
                    PX + 16 + col * 150, by + 44 + row * 8, 0xFFE0E6EA, 0.65f);
        }

        button(g, PX + 10, PY + 190, 70, 12, "Kopiuj nick", false);
        button(g, PX + PW - 10 - 54, PY + 190, 54, 12, "Wstecz", false);
    }

    // ------------------------------------------------------------------ wejscie

    private void applyHue(double lx) {
        float t = (float) Math.max(0, Math.min(1, (lx - CL) / (HUE_W - 1)));
        Config.tracerColor = Color.HSBtoRGB(t, 0.75f, 1f) & 0xFFFFFF;
        Config.tracerFollowTheme = false;
    }

    private void applyScale(double lx) {
        float t = (float) Math.max(0, Math.min(1, (lx - CL) / OPA_W));
        Config.panelScale = Math.round((0.6f + 0.9f * t) * 20f) / 20f;
    }

    private void applyCustomHue(double lx) {
        float t = (float) Math.max(0, Math.min(1, (lx - CL) / (HUE_W - 1)));
        Config.customColor = Color.HSBtoRGB(t, 0.75f, 1f) & 0xFFFFFF;
        Config.customPanel = true;
    }

    private void applyVolume(double lx) {
        Config.volume = (float) Math.max(0, Math.min(1, (lx - CL) / OPA_W));
    }

    private void applyOpacity(double lx) {
        float t = (float) Math.max(0, Math.min(1, (lx - CL) / OPA_W));
        Config.opacity = 0.3f + 0.7f * t;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int btn) {
        if (btn != 0) return super.mouseClicked(mouseX, mouseY, btn);
        mx = (mouseX - ox) / ui;
        my = (mouseY - oy) / ui;

        if (popupId != null) {
            if (in(PX + 10, PY + 34, PW - 20, 16)) {
                Marks.mark(popupId, popupName);
                Compat.boom();
                popupId = null;
                onClose();
            } else if (in(PX + PW - 16 - 62, PY + 64 + 15, 62, 12)) {
                Compat.copy(leak.ip());
                toast("Skopiowano IP");
            } else if (in(PX + 10, PY + 190, 70, 12)) {
                Compat.copy(popupName);
                toast("Skopiowano nick");
            } else if (in(PX + PW - 10 - 54, PY + 190, 54, 12)) {
                popupId = null;
                Compat.click();
            }
            return true;
        }

        Tab[] tabs = Tab.values();
        for (int i = 0; i < tabs.length; i++) {
            if (in(6, 41 + i * 22, 80, 20)) {
                tab = tabs[i];
                scroll = 0;
                scrollT = 0;
                Compat.click();
                return true;
            }
        }

        switch (tab) {
            case GRACZE -> {
                if (my >= LIST_TOP && my < LIST_BOTTOM) {
                    List<Entry> list = entries();
                    int pitch = ROW_H + ROW_GAP;
                    for (int i = 0; i < list.size(); i++) {
                        int y = LIST_TOP + i * pitch - Math.round(scroll);
                        if (in(CL, y, CR - CL - 6, ROW_H)) {
                            popupId = list.get(i).id();
                            popupName = list.get(i).name();
                            leak = FakeIp.forNick(popupName);
                            Compat.click();
                            return true;
                        }
                    }
                }
            }
            case ATAK -> {
                List<Marks.Mark> list = new ArrayList<>(Marks.ACTIVE);
                int pitch = ROW_H + ROW_GAP;
                for (int i = 0; i < list.size(); i++) {
                    int y = LIST_TOP + i * pitch - Math.round(scroll);
                    int rw = CR - CL - 6;
                    if (in(CL + rw - 54, y + 6, 48, 12)) {
                        Marks.cancel(list.get(i).id());
                        return true;
                    }
                }
            }
            case USTAWIENIA -> {
                if (my >= LIST_TOP && my < LIST_BOTTOM) {
                    double sv = my;
                    my = my + scroll;
                    clickSettings();
                    my = sv;
                }
            }
            case MOTYWY -> {
                Theme[] themes = Theme.values();
                for (int i = 0; i < themes.length; i++) {
                    if (in(CL + (i % 3) * 121, 44 + (i / 3) * 32, 115, 26)) {
                        Config.theme = themes[i];
                        Config.customPanel = false;
                        Compat.click();
                        return true;
                    }
                }
                if (in(CL - 4, 152, OPA_W + 8, 16)) {
                    drag = 2;
                    applyOpacity(mx);
                    return true;
                }
                if (in(CL, 172, 124, 14)) {
                    Config.rounded = !Config.rounded;
                    return true;
                }
            }
            case PROFIL -> {
                int ly = 138;
                if (in(CR - 7 - 64, ly + 4, 64, 12)) {
                    licenseFull = !licenseFull;
                    return true;
                }
            }
            default -> { }
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int btn, double dx, double dy) {
        double lx = (mouseX - ox) / ui;
        if (drag == 1) { applyHue(lx); return true; }
        if (drag == 2) { applyOpacity(lx); return true; }
        if (drag == 3) { applyScale(lx); return true; }
        if (drag == 4) { applyCustomHue(lx); return true; }
        if (drag == 5) { applyVolume(lx); return true; }
        return super.mouseDragged(mouseX, mouseY, btn, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int btn) {
        if (drag == 5) Compat.click();
        drag = 0;
        return super.mouseReleased(mouseX, mouseY, btn);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (popupId == null) scrollT = Math.max(0, Math.min(currentMax(), scrollT - (float) scrollY * 18f));
        return true;
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (popupId == null && tab == Tab.GRACZE && c >= 32 && c != 127 && search.length() < 20) {
            search += c;
            scroll = 0;
            scrollT = 0;
            return true;
        }
        return super.charTyped(c, mods);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (listening) {
            listening = false;
            if (key != GLFW.GLFW_KEY_ESCAPE) {
                BombaKeybind.rebind(key, scan);
                Compat.ding();
            }
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && popupId != null) {
            popupId = null;
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE && popupId == null && tab == Tab.GRACZE && !search.isEmpty()) {
            search = search.substring(0, search.length() - 1);
            scroll = 0;
            scrollT = 0;
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }
}
