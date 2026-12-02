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

import java.util.List;

/**
 * The Stein logo as an element of the grid: placed, scaled and turned on in the editor like any
 * other, with its own opacity. It draws the Loader's high-definition logo, reduced to the exact
 * screen pixels it covers, so it stays sharp at any scale.
 */
final class SteinLogo extends HudElement {

    /** The Loader's high-definition logo: white on transparent, 532 x 256. */
    private static final String TEXTURE = "steinloader:textures/gui/stein.png";

    /** The height at scale 1, in GUI pixels; the width follows the image. */
    private static final int HEIGHT = 20;

    private static final float ASPECT = 532.0F / 256.0F;

    private final HudConfig.Logo c;

    SteinLogo(HudConfig.Logo c, SteinHud mod) {
        super("logo", c, mod);
        this.c = c;
    }

    @Override
    public boolean layout(boolean preview, float partialTicks) {
        h = HEIGHT;
        w = Math.round(HEIGHT * ASPECT);
        return true;
    }

    @Override
    void draw(boolean alignRight) {
        Render.picture(TEXTURE, 0, 0, w, h, Math.max(0.1F, c.opacity / 100.0F));
    }

    @Override
    void addOptions(List<Option> out) {
        out.add(
                Option.slider(
                        T.tr("logo.opacity"),
                        10,
                        100,
                        5,
                        () -> c.opacity,
                        v -> c.opacity = (int) Math.round(v),
                        v -> Math.round(v) + "%"));
    }
}
