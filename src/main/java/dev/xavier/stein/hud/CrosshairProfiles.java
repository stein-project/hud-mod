/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.hud;

import com.google.gson.Gson;

import java.util.ArrayList;
import java.util.List;

/**
 * The player's named crosshair looks: saving keeps every look option under a name (the same name
 * again replaces it), loading puts them back. Kept in the HUD's file, with the crosshair.
 */
final class CrosshairProfiles {

    static final int MAX = 20;
    static final int MAX_NAME = 24;

    private static final Gson GSON = new Gson();

    private CrosshairProfiles() {}

    /** The names, in saving order. */
    static List<String> names(HudConfig.Crosshair c) {
        List<String> out = new ArrayList<>(c.profiles.size());
        for (HudConfig.Crosshair.Profile p : c.profiles) {
            out.add(p.name);
        }
        return out;
    }

    /** The name as it is kept: no spaces around it, at most {@link #MAX_NAME} characters. */
    static String normalize(String name) {
        String n = name == null ? "" : name.trim();
        return n.length() > MAX_NAME ? n.substring(0, MAX_NAME).trim() : n;
    }

    /** Saving {@code name} would need one more profile and there are {@link #MAX} already. */
    static boolean full(HudConfig.Crosshair c, String name) {
        if (c.profiles.size() < MAX) {
            return false;
        }
        String n = normalize(name);
        return !n.isEmpty() && find(c, n) == null;
    }

    /**
     * Saves the current look as {@code name}.
     *
     * @return the name it was kept under, or null when the name is empty or there is no room for
     *     one more
     */
    static String save(HudConfig.Crosshair c, String name) {
        String n = normalize(name);
        if (n.isEmpty()) {
            return null;
        }
        HudConfig.Crosshair look = new HudConfig.Crosshair();
        look.restoreLook(c);
        look.favorites = null;
        look.profiles = null;
        HudConfig.Crosshair.Profile p = find(c, n);
        if (p == null) {
            if (c.profiles.size() >= MAX) {
                return null;
            }
            p = new HudConfig.Crosshair.Profile();
            p.name = n;
            c.profiles.add(p);
        }
        p.look = GSON.toJson(look);
        return n;
    }

    /** Puts profile {@code name}'s look on the crosshair; false when it cannot be read. */
    static boolean load(HudConfig.Crosshair c, String name) {
        HudConfig.Crosshair.Profile p = find(c, name);
        if (p == null) {
            return false;
        }
        try {
            HudConfig.Crosshair look = GSON.fromJson(p.look, HudConfig.Crosshair.class);
            if (look == null) {
                return false;
            }
            look.repair();
            c.restoreLook(look);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    static void remove(HudConfig.Crosshair c, String name) {
        c.profiles.removeIf(p -> p.name.equals(name));
    }

    private static HudConfig.Crosshair.Profile find(HudConfig.Crosshair c, String name) {
        for (HudConfig.Crosshair.Profile p : c.profiles) {
            if (p.name.equals(name)) {
                return p;
            }
        }
        return null;
    }
}
