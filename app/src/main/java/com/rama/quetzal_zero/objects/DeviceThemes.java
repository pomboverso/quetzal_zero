package com.rama.quetzal_zero.objects;

import java.util.ArrayList;
import java.util.List;

public final class DeviceThemes {
    public static final String DEFAULT_ID = "green_lcd";

    public static final int KEY_BORDER = 0xFF111115;

    public static final class Palette {
        public final String id;
        public final String label;
        public final int body;
        public final int screen;
        public final int ink;
        public final int dim;
        public final int alert;
        public final int keyBg;
        public final int keyText;

        Palette(String id, String label, int body, int screen, int ink, int dim, int alert, int keyBg, int keyText) {
            this.id = id;
            this.label = label;
            this.body = body;
            this.screen = screen;
            this.ink = ink;
            this.dim = dim;
            this.alert = alert;
            this.keyBg = keyBg;
            this.keyText = keyText;
        }
    }

    private DeviceThemes() {
    }

    public static final int KEY_BG = 0xFF1e1e25;
    public static final int DEVICE_BG = 0xFF13131a;

    private static final Palette[] ALL = {
            new Palette("green_lcd", "Green LCD", DEVICE_BG, 0xFFA2AF55, 0xFF000000, 0xFF5B6430, 0xFF8B1A1A, KEY_BG, 0xFFEEEEEE),
            new Palette("amber", "Amber Backlight", DEVICE_BG, 0xFFE8A317, 0xFF2A1500, 0xFF8A5A0C, 0xFF7A0000, KEY_BG, 0xFFFFE9C2),
            new Palette("blue", "Blue Backlight", DEVICE_BG, 0xFF63B3ED, 0xFF001B33, 0xFF2F6A99, 0xFF800020, KEY_BG, 0xFFE6F2FF),
            new Palette("gray_lcd", "Gray LCD", DEVICE_BG, 0xFFC4C7BC, 0xFF1A1A1A, 0xFF737568, 0xFF8B1A1A, KEY_BG, 0xFFEEEEEE),
            new Palette("red_led", "Red LED", DEVICE_BG, 0xFF120000, 0xFFFF3B30, 0xFF7A1B16, 0xFFFFD0C0, KEY_BG, 0xFFFF6B5E),
            new Palette("white", "White Backlight", DEVICE_BG, 0xFFF2F2F2, 0xFF000000, 0xFF8A8A8A, 0xFFB00020, KEY_BG, 0xFFF2F2F2),
    };

    public static List<Palette> all() {
        List<Palette> list = new ArrayList<>();
        for (Palette p : ALL) list.add(p);
        return list;
    }

    public static boolean isValid(String id) {
        for (Palette p : ALL) if (p.id.equals(id)) return true;
        return false;
    }

    public static Palette get(String id) {
        for (Palette p : ALL) if (p.id.equals(id)) return p;
        return ALL[0];
    }
}
