package com.rama.quetzal_zero.objects;

import java.util.ArrayList;
import java.util.List;

public final class DeviceThemes {
    public static final String DEFAULT_ID = DeviceThemes.RANDOM_LIGHT;

    public static final class Palette {
        public final String id;
        public final String label;
        /**
         * Dark theme: near-black screen with light ink.
         */
        public final boolean dark;
        public final int body;
        public final int screen;
        public final int ink;
        public final int dim;
        public final int alert;
        public final int keyBg;
        public final int keyText;

        Palette(String id, String label, boolean dark, int body, int screen, int ink, int dim, int alert, int keyBg, int keyText) {
            this.id = id;
            this.label = label;
            this.dark = dark;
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

    public static final int KEY_BORDER = 0xFF101012;
    public static final int KEY_BG = 0xFF1e1e25;
    public static final int DEVICE_BG = 0xFF161620;

    /**
     * Theme ids that pick one of the light / dark palettes at random.
     */
    public static final String RANDOM_LIGHT = "random_light";
    public static final String RANDOM_DARK = "random_dark";

    // Light: a colour background with dark ink. Dark: a near-black screen with coloured ink.
    private static final Palette[] ALL = {
            new Palette("green_lcd", "Light Green", false, DEVICE_BG, 0xFFA2AF55, 0xFF000000, 0xFF5B6430, 0xFF8B1A1A, KEY_BG, 0xFFEEEEEE),
            new Palette("amber", "Light Amber", false, DEVICE_BG, 0xFFE8A317, 0xFF2A1500, 0xFF8A5A0C, 0xFF7A0000, KEY_BG, 0xFFFFE9C2),
            new Palette("blue", "Light Blue", false, DEVICE_BG, 0xFF63B3ED, 0xFF001B33, 0xFF2F6A99, 0xFF800020, KEY_BG, 0xFFE6F2FF),
            new Palette("gray_lcd", "Light Gray", false, DEVICE_BG, 0xFFC4C7BC, 0xFF1A1A1A, 0xFF737568, 0xFF8B1A1A, KEY_BG, 0xFFEEEEEE),
            new Palette("light_pink", "Light Pink", false, DEVICE_BG, 0xFFF4B8CF, 0xFF3A0A1E, 0xFF9A5A74, 0xFF8B1A1A, KEY_BG, 0xFFFFE3EE),
            new Palette("light_teal", "Light Teal", false, DEVICE_BG, 0xFF7FD6CC, 0xFF002724, 0xFF3C8A82, 0xFF8B1A1A, KEY_BG, 0xFFD9FAF6),
            new Palette("light_red", "Light Red", false, DEVICE_BG, 0xFFE8837A, 0xFF2A0402, 0xFF8F443E, 0xFF4A0000, KEY_BG, 0xFFFFE0DC),

            new Palette("dark_green", "Dark Green", true, DEVICE_BG, 0xFF061206, 0xFF9BE04A, 0xFF47661F, 0xFFFFD0C0, KEY_BG, 0xFFA8E85A),
            new Palette("dark_amber", "Dark Amber", true, DEVICE_BG, 0xFF150C00, 0xFFFFB000, 0xFF7A5400, 0xFFFFD0C0, KEY_BG, 0xFFFFC433),
            new Palette("dark_blue", "Dark Blue", true, DEVICE_BG, 0xFF00101C, 0xFF4DB8FF, 0xFF1F5C8A, 0xFFFFD0C0, KEY_BG, 0xFF7FCBFF),
            new Palette("dark_gray", "Dark Gray", true, DEVICE_BG, 0xFF121212, 0xFFC4C7BC, 0xFF6A6C63, 0xFFFFB0A0, KEY_BG, 0xFFD8DACF),
            new Palette("dark_pink", "Dark Pink", true, DEVICE_BG, 0xFF1A0510, 0xFFFF7FB5, 0xFF8A3B5E, 0xFFFFD0C0, KEY_BG, 0xFFFF9CC6),
            new Palette("dark_teal", "Dark Teal", true, DEVICE_BG, 0xFF001412, 0xFF3DEBD8, 0xFF1C7C72, 0xFFFFD0C0, KEY_BG, 0xFF6CF0E1),
            // The original dark red (id kept so saved settings still work).
            new Palette("red_led", "Dark Red", true, DEVICE_BG, 0xFF120000, 0xFFFF3B30, 0xFF7A1B16, 0xFFFFD0C0, KEY_BG, 0xFFFF6B5E),
    };

    private static final java.util.Random RANDOM = new java.util.Random();
    private static Palette rolledLight = pick(false, null);
    private static Palette rolledDark = pick(true, null);

    private static Palette pick(boolean dark, Palette not) {
        List<Palette> pool = new ArrayList<>();
        for (Palette p : ALL) if (p.dark == dark && p != not) pool.add(p);
        return pool.get(RANDOM.nextInt(pool.size()));
    }

    public static boolean isRandom(String id) {
        return RANDOM_LIGHT.equals(id) || RANDOM_DARK.equals(id);
    }

    /**
     * Picks a new palette for a random theme id (different from the current one). No-op for other ids.
     */
    public static void reroll(String id) {
        if (RANDOM_LIGHT.equals(id)) rolledLight = pick(false, rolledLight);
        else if (RANDOM_DARK.equals(id)) rolledDark = pick(true, rolledDark);
    }

    /**
     * The real palettes (not the random options).
     */
    public static List<Palette> all() {
        List<Palette> list = new ArrayList<>();
        for (Palette p : ALL) list.add(p);
        return list;
    }

    public static boolean isValid(String id) {
        if (isRandom(id)) return true;
        for (Palette p : ALL) if (p.id.equals(id)) return true;
        return false;
    }

    public static Palette get(String id) {
        if (RANDOM_LIGHT.equals(id)) return rolledLight;
        if (RANDOM_DARK.equals(id)) return rolledDark;
        for (Palette p : ALL) if (p.id.equals(id)) return p;
        return ALL[0];
    }
}
