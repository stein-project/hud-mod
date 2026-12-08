/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.hud;

/**
 * The clicks per second of the left and right mouse buttons, counted once for the whole HUD: the
 * CPS element, the keystrokes and the old CPS line of the performance block all read the same
 * counters.
 */
final class Clicks {

    private final ClickCounter left = new ClickCounter();
    private final ClickCounter right = new ClickCounter();

    /** A button pressed in the world (0 left, 1 right), from the MouseInput.Post event. */
    void add(int button) {
        long now = System.nanoTime();
        if (button == 0) {
            left.add(now);
        } else if (button == 1) {
            right.add(now);
        }
    }

    /** The left button's clicks in the second before {@code now} (System.nanoTime). */
    int left(long now) {
        return left.count(now);
    }

    /** The right button's clicks in the second before {@code now} (System.nanoTime). */
    int right(long now) {
        return right.count(now);
    }
}
