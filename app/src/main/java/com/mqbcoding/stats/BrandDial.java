package com.mqbcoding.stats;

import androidx.annotation.Nullable;

/**
 * The looks of dials in the manner of other makes: colours and shapes only, with no badges or names on them.
 * {@link GaugeFace} draws them. Each has one set of colours for the dark and one for the light.
 */
final class BrandDial {
    /** What moves with the value. */
    enum Pointer {NEEDLE, SEGMENTS, ARC}

    /** The part in the middle with the number. */
    enum Hub {ROUND, HEXAGON, NONE}

    static final class Colours {
        final int middle, edge, ink, tick, red, pointer, hub, hubText, hubQuiet, ring;

        /** From the middle of the face to its edge, then what is on it, then the hub and the ring round it. */
        Colours(int middle, int edge, int ink, int tick, int red, int pointer, int hub, int hubText, int hubQuiet, int ring) {
            this.middle = middle;
            this.edge = edge;
            this.ink = ink;
            this.tick = tick;
            this.red = red;
            this.pointer = pointer;
            this.hub = hub;
            this.hubText = hubText;
            this.hubQuiet = hubQuiet;
            this.ring = ring;
        }
    }

    final Pointer pointer;
    final Hub hub;
    /** Width of the rim, and whether it shines like chrome. */
    final float rim;
    final boolean chrome;
    final boolean italic;
    final boolean bold;
    final Colours night;
    final Colours day;

    private BrandDial(Pointer pointer, Hub hub, float rim, boolean chrome, boolean italic, boolean bold, Colours night, Colours day) {
        this.pointer = pointer;
        this.hub = hub;
        this.rim = rim;
        this.chrome = chrome;
        this.italic = italic;
        this.bold = bold;
        this.night = night;
        this.day = day;
    }

    private static final BrandDial FERRARI = new BrandDial(Pointer.NEEDLE, Hub.ROUND, 6, false, false, true,
            new Colours(0xFFF7C600, 0xFFD69C00, 0xFF111111, 0xFF111111, 0xFFC4000A, 0xFFD0000A, 0xFF111214, 0xFFFFFFFF, 0xFFB9C0C6, 0xFF2A2B2E),
            new Colours(0xFFFFDD55, 0xFFFFC900, 0xFF111111, 0xFF111111, 0xFFC4000A, 0xFFC4000A, 0xFFFFFFFF, 0xFF14181B, 0xFF465057, 0xFF1D1E20));
    private static final BrandDial PORSCHE = new BrandDial(Pointer.NEEDLE, Hub.NONE, 2.5f, true, false, false,
            new Colours(0xFF17181A, 0xFF08090A, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFF4A36, 0xFFFF4A2B, 0xFF121315, 0xFFFFFFFF, 0xFFB9C0C6, 0xFF9AA1A7),
            new Colours(0xFFFFFFFF, 0xFFEFF0EE, 0xFF14181B, 0xFF14181B, 0xFFC0261A, 0xFFD0021B, 0xFFFFFFFF, 0xFF14181B, 0xFF465057, 0xFF8A9298));
    private static final BrandDial LAMBORGHINI = new BrandDial(Pointer.SEGMENTS, Hub.HEXAGON, 3, false, true, true,
            new Colours(0xFF1B1D1A, 0xFF0B0C0B, 0xFFE6EADB, 0xFF343831, 0xFFFF5A48, 0xFFC5E000, 0xFF0D0E0D, 0xFFFFFFFF, 0xFFB9C0C6, 0xFFC5E000),
            new Colours(0xFFFFFFFF, 0xFFEEF1E6, 0xFF1B1E14, 0xFFCDD2C2, 0xFFC92A1A, 0xFF6A8400, 0xFFFFFFFF, 0xFF14181B, 0xFF465057, 0xFF6A8400));
    private static final BrandDial AMG = new BrandDial(Pointer.NEEDLE, Hub.ROUND, 7, true, false, true,
            new Colours(0xFF2B2D30, 0xFF141517, 0xFFFFFFFF, 0xFFC9CED2, 0xFFFF5A48, 0xFFFFC400, 0xFF0E0F10, 0xFFFFFFFF, 0xFFB9C0C6, 0xFFFFC400),
            new Colours(0xFFF2F4F5, 0xFFC4C9CD, 0xFF14181B, 0xFF32383C, 0xFFB01020, 0xFFB01020, 0xFFFFFFFF, 0xFF14181B, 0xFF465057, 0xFF32383C));
    private static final BrandDial BENTLEY = new BrandDial(Pointer.NEEDLE, Hub.ROUND, 9, true, false, false,
            new Colours(0xFF14503A, 0xFF062419, 0xFFF3E9D2, 0xFFD8CBAA, 0xFFFF7A66, 0xFFF3E9D2, 0xFF08281C, 0xFFF9F2E0, 0xFFCFC4A8, 0xFFB7BCBF),
            new Colours(0xFFFCF7EA, 0xFFEFE4CA, 0xFF2A2118, 0xFF5B4E3D, 0xFFA32118, 0xFF7A1F1F, 0xFFFFFBF1, 0xFF2A2118, 0xFF5B4E3D, 0xFF9AA1A5));
    private static final BrandDial ALFA = new BrandDial(Pointer.NEEDLE, Hub.ROUND, 5, false, true, true,
            new Colours(0xFF4A070D, 0xFF0B0506, 0xFFFFFFFF, 0xFFE9C9CB, 0xFFFF5A48, 0xFFFFFFFF, 0xFF0B0809, 0xFFFFFFFF, 0xFFC9BDBE, 0xFFD5202C),
            new Colours(0xFFFFFFFF, 0xFFF3E4E4, 0xFF2A0A0D, 0xFF6E4246, 0xFFC0141F, 0xFFA8101B, 0xFFFFFFFF, 0xFF14181B, 0xFF465057, 0xFFA8101B));
    private static final BrandDial MCLAREN = new BrandDial(Pointer.ARC, Hub.NONE, 2, false, false, false,
            new Colours(0xFF15181C, 0xFF0B0D10, 0xFFE9EDEF, 0xFF343A40, 0xFFFF5A48, 0xFFFF8000, 0xFF111417, 0xFFFFFFFF, 0xFFB9C0C6, 0xFFFF8000),
            new Colours(0xFFFFFFFF, 0xFFF1F3F4, 0xFF20262A, 0xFFCCD3D8, 0xFFC92A1A, 0xFFD45F00, 0xFFFFFFFF, 0xFF14181B, 0xFF465057, 0xFFD45F00));
    private static final BrandDial TYPE_R = new BrandDial(Pointer.NEEDLE, Hub.ROUND, 4, false, true, true,
            new Colours(0xFF202022, 0xFF101011, 0xFFFF5A52, 0xFFE8EBED, 0xFFFF5A52, 0xFFFFFFFF, 0xFF0C0C0D, 0xFFFFFFFF, 0xFFB9C0C6, 0xFFD3202C),
            new Colours(0xFFFFFFFF, 0xFFF4F4F4, 0xFFC1121F, 0xFF2A2D30, 0xFFC1121F, 0xFFC1121F, 0xFFFFFFFF, 0xFF14181B, 0xFF465057, 0xFFC1121F));

    /** Null for the other styles. */
    @Nullable
    static BrandDial of(String style) {
        switch (style) {
            case "ferrari":
                return FERRARI;
            case "porsche":
                return PORSCHE;
            case "lamborghini":
                return LAMBORGHINI;
            case "amg":
                return AMG;
            case "bentley":
                return BENTLEY;
            case "alfa":
                return ALFA;
            case "mclaren":
                return MCLAREN;
            case "typer":
                return TYPE_R;
            default:
                return null;
        }
    }
}
