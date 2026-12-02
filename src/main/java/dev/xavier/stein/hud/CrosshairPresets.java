/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.hud;

/**
 * Ready-made looks, a starting point to tweak from: each one starts from the default look and
 * changes a few options. When it shows and the profiles are left alone.
 */
final class CrosshairPresets {

    /** The looks' lang keys, in order. */
    static final String[] KEYS = {
        "crosshair.look.game",
        "crosshair.look.plus",
        "crosshair.look.dot",
        "crosshair.look.ring",
        "crosshair.look.brackets",
        "crosshair.look.x",
        "crosshair.look.bold"
    };

    private CrosshairPresets() {}

    /** Puts look {@code i} on {@code c}. */
    static void apply(int i, HudConfig.Crosshair c) {
        c.restoreLook(HudConfigFile.defaults().crosshair);
        switch (i) {
            case 1 -> {
                arms(c, CrosshairShape.CROSS, 4, 1, 2);
                outlined(c);
            }
            case 2 -> {
                c.shape = CrosshairShape.DOT;
                c.dotSize = 2;
                outlined(c);
            }
            case 3 -> {
                arms(c, CrosshairShape.CIRCLE, 2, 1, 3);
                c.dot = true;
                outlined(c);
            }
            case 4 -> {
                arms(c, CrosshairShape.BRACKETS, 3, 1, 2);
                c.dot = true;
                outlined(c);
            }
            case 5 -> arms(c, CrosshairShape.X_SHAPE, 3, 1, 1);
            case 6 -> {
                arms(c, CrosshairShape.CROSS, 5, 2, 3);
                c.dot = true;
                c.dotSize = 2;
                outlined(c);
            }
            default -> {} // the game's: the default look itself
        }
    }

    private static void arms(HudConfig.Crosshair c, int shape, int length, int thick, int gap) {
        c.shape = shape;
        c.armLengthX = length;
        c.armLengthY = length;
        c.thicknessX = thick;
        c.thicknessY = thick;
        c.gapX = gap;
        c.gapY = gap;
    }

    /** White with a thin black edge, which reads on any background without inverting. */
    private static void outlined(HudConfig.Crosshair c) {
        c.invert = false;
        c.outline = true;
        c.outlineColor = 0xFF000000;
        c.outlineWidth = 1;
    }
}
