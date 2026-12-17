package pl.bartek;

import java.util.*;

/**
 * Generator LOSOWYCH, nieprawdziwych "IP z wyciekow". To tylko zart / wizualizacja -
 * adresy sa losowane lokalnie i nie maja nic wspolnego z prawdziwym graczem.
 * Dla jednego nicku wynik jest stabilny w obrebie sesji (zeby /find i panel pokazywaly to samo).
 */
public final class FakeIp {
    private FakeIp() {}

    public static final String[] SERVERS = {
            "anarchia.gg", "rapy.pl", "minestar.gg", "craftcube.pl", "tabmc.pl", "randihub.pl",
            "sandmc.pl", "sigmazone.pl", "revex.pl", "diax.gg", "swordffa.pl", "mchub.pl",
            "mineglow.pl", "apexmc.pl", "pykmc.pl", "digmc.pl", "bracia.gg", "pvpstar.pl", "fartmc.pl"
    };

    /** ip = glowne IP, ips[i] = IP przy serwerze i (takie samo albo zmienione maks. o 2 znaki). */
    public record Leak(String ip, List<String> servers, List<String> ips) {}

    private static final Random RNG = new Random();
    private static final Map<String, Leak> CACHE = new HashMap<>();

    /** Losowy adres IPv4 wygladajacy na publiczny (bez zakresow prywatnych/zarezerwowanych). */
    public static String randomIp() {
        int a;
        do {
            a = 1 + RNG.nextInt(223);
        } while (a == 10 || a == 127 || a == 169 || a == 172 || a == 192 || a == 100 || a == 0);
        return a + "." + RNG.nextInt(256) + "." + RNG.nextInt(256) + "." + (1 + RNG.nextInt(254));
    }

    /** Nowy losowy wynik: 1-15 serwerow z listy, wszystkie z tym samym IP. */
    public static Leak roll() {
        int n = 1 + RNG.nextInt(15);
        List<String> all = new ArrayList<>(Arrays.asList(SERVERS));
        Collections.shuffle(all, RNG);
        String ip = randomIp();
        List<String> ips = new ArrayList<>();
        for (int i = 0; i < n; i++) ips.add(variant(ip));
        return new Leak(ip, List.copyOf(all.subList(0, n)), List.copyOf(ips));
    }

    /** Takie samo IP albo z 1-2 zmienionymi cyframi (nadal poprawny adres). */
    private static String variant(String ip) {
        int changes = RNG.nextInt(3); // 0, 1 lub 2
        String cur = ip;
        for (int c = 0; c < changes; c++) {
            for (int tries = 0; tries < 30; tries++) {
                int pos = RNG.nextInt(cur.length());
                char ch = cur.charAt(pos);
                if (ch == '.') continue;
                char nc = (char) ('0' + RNG.nextInt(10));
                if (nc == ch) continue;
                String cand = cur.substring(0, pos) + nc + cur.substring(pos + 1);
                if (valid(cand)) { cur = cand; break; }
            }
        }
        return cur;
    }

    private static boolean valid(String ip) {
        String[] p = ip.split("\\.");
        if (p.length != 4) return false;
        for (String o : p) {
            if (o.length() > 1 && o.charAt(0) == '0') return false;
            if (Integer.parseInt(o) > 255) return false;
        }
        return !p[0].equals("0");
    }

    public static Leak forNick(String nick) {
        return CACHE.computeIfAbsent(nick.toLowerCase(Locale.ROOT), k -> roll());
    }

    public static Leak reroll(String nick) {
        Leak l = roll();
        CACHE.put(nick.toLowerCase(Locale.ROOT), l);
        return l;
    }
}
