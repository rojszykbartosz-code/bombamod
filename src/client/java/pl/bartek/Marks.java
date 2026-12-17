package pl.bartek;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;

import java.util.*;

/**
 * Lokalny stan "bomby": kogo oznaczylismy i na jak dlugo.
 * Nic stad nie jest nigdzie wysylane - to tylko znacznik rysowany na Twoim ekranie.
 */
public final class Marks {
    private Marks() {}

    public static final long DURATION_MS = 60_000L;

    public record Mark(UUID id, String name, long start, long end) {}

    public static final List<Mark> ACTIVE = new ArrayList<>();
    public static final List<Mark> HISTORY = new ArrayList<>();
    public static final Map<UUID, Long> FIRST_SEEN = new HashMap<>();
    public static int attacksThisSession = 0;
    public static long sessionStart = System.currentTimeMillis();

    public static void init() { sessionStart = System.currentTimeMillis(); }

    public static void mark(UUID id, String name) {
        cancel(id);
        long now = System.currentTimeMillis();
        ACTIVE.add(new Mark(id, name, now, now + DURATION_MS));
        attacksThisSession++;
    }

    public static void cancel(UUID id) {
        Iterator<Mark> it = ACTIVE.iterator();
        while (it.hasNext()) {
            Mark m = it.next();
            if (m.id().equals(id)) { it.remove(); archive(m); }
        }
    }

    private static void archive(Mark m) {
        HISTORY.add(0, m);
        while (HISTORY.size() > 50) HISTORY.remove(HISTORY.size() - 1);
    }

    public static void tick(Minecraft mc) {
        long now = System.currentTimeMillis();
        ClientPacketListener conn = mc.getConnection();
        if (mc.level == null || conn == null) {
            ACTIVE.clear();
            FIRST_SEEN.clear();
            return;
        }
        Iterator<Mark> it = ACTIVE.iterator();
        while (it.hasNext()) {
            Mark m = it.next();
            if (m.end() <= now) { it.remove(); archive(m); }
        }
        Set<UUID> online = new HashSet<>();
        for (PlayerInfo info : conn.getOnlinePlayers()) {
            UUID id = info.getProfile().getId();
            online.add(id);
            FIRST_SEEN.putIfAbsent(id, now);
        }
        FIRST_SEEN.keySet().retainAll(online);
    }

    public static String fmtClock(long ms) {
        long s = Math.max(0, (ms + 999) / 1000);
        return (s / 60) + ":" + String.format("%02d", s % 60);
    }

    public static String fmtAge(long ms) {
        long m = ms / 60_000L;
        if (m < 1) return "<1m";
        if (m < 60) return m + "m";
        return (m / 60) + "h " + (m % 60) + "m";
    }
}
