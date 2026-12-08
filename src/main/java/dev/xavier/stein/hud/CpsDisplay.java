/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.hud;

import dev.xavier.stein.loader.api.Option;
import dev.xavier.stein.loader.api.Render;
import dev.xavier.stein.loader.api.helpers.Colors;

import java.util.List;

/**
 * Clicks per second in the world as an element of its own: the left button, or the left and the
 * right ("12 | 9"). It used to be a line of the performance block; the id is the one the CPS had as
 * an element before that, so a place the player kept from then comes back.
 */
final class CpsDisplay extends HudElement {

    /** The element's id on the grid ("steinhud." + the key). */
    static final String ID = "steinhud.cps";

    private static final String[] BUTTONS = {"stats.cps.left", "stats.cps.both"};
    private static final String[] STYLES = {"CPS: 12", "12 CPS", "12"};

    private final HudConfig.Cps c;

    // The text and what it was built from: it changes a few times a second at most, so it is not
    // formatted and measured every frame.
    private String text = "";
    private int textWidth;
    private int builtLeft = -1;
    private int builtRight = -1;
    private int builtStyle = -1;
    private int builtButtons = -1;
    private String builtColor;
    private int builtEpoch = -1;

    CpsDisplay(HudConfig.Cps c, SteinHud mod) {
        super("cps", c, mod);
        this.c = c;
    }

    @Override
    public boolean layout(boolean preview, float partialTicks) {
        long now = System.nanoTime();
        int left = clicks().left(now);
        int right = c.buttons == 2 ? clicks().right(now) : 0;
        int epoch = textEpoch();
        if (left != builtLeft
                || right != builtRight
                || c.style != builtStyle
                || c.buttons != builtButtons
                || c.color != builtColor
                || epoch != builtEpoch) {
            builtLeft = left;
            builtRight = right;
            builtStyle = c.style;
            builtButtons = c.buttons;
            builtColor = c.color;
            builtEpoch = epoch;
            String color = Colors.fmt(c.color);
            String value = c.buttons == 2 ? left + " | " + right : String.valueOf(left);
            if (c.style == 1) {
                text = color + value + " CPS";
            } else if (c.style == 2) {
                text = color + value;
            } else {
                text = color + "CPS: " + value;
            }
            textWidth = Render.textWidth(text);
        }
        w = textWidth + 6;
        h = 12;
        return true;
    }

    @Override
    void draw(boolean alignRight) {
        Render.text(text, 3, 2, 0xFFFFFF, true);
    }

    @Override
    public float defaultBackground() {
        // The same as the performance block it came from, in Stein's default layout.
        return 0.2F;
    }

    @Override
    void addOptions(List<Option> out) {
        out.add(
                Option.cycle(
                        T.tr("cps.buttons"),
                        T.all(BUTTONS),
                        () -> c.buttons == 2 ? 1 : 0,
                        i -> c.buttons = i + 1));
        out.add(
                Option.cycle(
                        T.tr("style"),
                        STYLES,
                        () -> Math.max(0, Math.min(2, c.style)),
                        i -> c.style = i));
        out.add(Option.color(T.tr("color"), () -> c.color, v -> c.color = v));
    }
}
