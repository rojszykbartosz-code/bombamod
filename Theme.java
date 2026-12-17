package pl.bartek;

/** Motywy panelu: kolor akcentu + bazowy kolor tla panelu (RGB). */
public enum Theme {
    TURKUS("Turkus", 0x1ED9A5, 0x0D2A2E),
    FIOLET("Fiolet", 0xA66BFF, 0x1D1030),
    CZERWIEN("Czerwień", 0xF0324B, 0x2A0F1C),
    NIEBIESKI("Niebieski", 0x3B82F6, 0x0F1E3A),
    POMARANCZ("Pomarańcz", 0xFF9A1F, 0x2E1A0C),
    ROZOWY("Różowy", 0xF0409A, 0x2A1026),
    ZLOTY("Złoty", 0xFFD23F, 0x2A230C),
    LIMONKA("Limonka", 0x8BE04A, 0x16260F),
    LOD("Lód", 0x58E1E8, 0x0E2630);

    public final String label;
    public final int accent;
    public final int base;

    Theme(String label, int accent, int base) {
        this.label = label;
        this.accent = accent;
        this.base = base;
    }
}
