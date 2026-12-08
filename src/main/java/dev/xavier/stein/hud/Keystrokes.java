/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.hud;

import dev.xavier.stein.loader.api.Keys;
import dev.xavier.stein.loader.api.Option;
import dev.xavier.stein.loader.api.Render;
import dev.xavier.stein.loader.api.helpers.Colors;

import net.minecraft.client.settings.GameSettings;

import java.util.List;

/**
 * The keys the player is pressing: forward, left, back and right, the mouse buttons (with the
 * clicks per second inside, if chosen) and jump, each one lighting up while held. The keys are the
 * player's bindings, not fixed letters: whoever walks with other keys sees their own.
 */
final class Keystrokes extends HudElement {

    private static final int FORWARD = 0;
    private static final int LEFT = 1;
    private static final int BACK = 2;
    private static final int RIGHT = 3;
    private static final int ATTACK = 4;
    private static final int USE = 5;
    private static final int JUMP = 6;
    private static final int COUNT = 7;

    private static final Keys.GameKey[] GAME_KEYS = {
        Keys.GameKey.FORWARD,
        Keys.GameKey.LEFT,
        Keys.GameKey.BACK,
        Keys.GameKey.RIGHT,
        Keys.GameKey.ATTACK,
        Keys.GameKey.USE,
        Keys.GameKey.JUMP
    };

    /**
     * A key's side, in GUI pixels: the element's scale (in the Loader's options) sets the size, so
     * the keys have no size of their own.
     */
    private static final int KEY = 20;

    /** Stein's background and ink, as the HUD's other elements have them (the design system's). */
    private static final int STEIN_FIELD = 0x0A0614;

    private static final int STEIN_INK = 0xE8E1F5;

    /** The hairline's opacity with the field at full, and how it follows a fainter field. */
    private static final float STEIN_RULE = 0x47 / 255.0F;

    private static final float STEIN_RULE_FOLLOW = 1.6F;

    /** The CPS line's scale inside a mouse button, so it fits under the button's name. */
    private static final float CPS_SCALE = 0.75F;

    /** The CPS texts already made ("12 CPS"), by count: the CPS changes every few frames. */
    private static final int CPS_CACHE = 64;

    private final HudConfig.Keystrokes c;
    private final Keys.Binding[] bindings = new Keys.Binding[COUNT];

    // Each key's box this frame (x, y, width, height), whether it shows, and how lit it is (0 to
    // 1).
    private final float[] kx = new float[COUNT];
    private final float[] ky = new float[COUNT];
    private final float[] kw = new float[COUNT];
    private final float[] kh = new float[COUNT];
    private final boolean[] shown = new boolean[COUNT];
    private final float[] lit = new float[COUNT];
    private long lastFrame;

    // Each key's name, made again only when the binding, the size or the language changes.
    private final String[] labels = new String[COUNT];
    private final int[] labelWidths = new int[COUNT];
    private final int[] labelCodes = new int[COUNT];
    private final int[] labelSizes = new int[COUNT];
    private int labelEpoch = -1;

    private final String[] cpsTexts = new String[CPS_CACHE];
    private final int[] cpsWidths = new int[CPS_CACHE];
    private int cpsEpoch = -1;

    // This frame's clicks per second, for the mouse buttons.
    private int cpsLeft;
    private int cpsRight;

    Keystrokes(HudConfig.Keystrokes c, SteinHud mod) {
        super("keystrokes", c, mod);
        this.c = c;
        for (int i = 0; i < COUNT; i++) {
            bindings[i] = Keys.game(GAME_KEYS[i]);
            labelCodes[i] = Integer.MIN_VALUE;
        }
    }

    @Override
    public boolean layout(boolean preview, float partialTicks) {
        if (!c.movement && !c.jump && !c.mouse) {
            return false;
        }
        int s = KEY;
        int g = c.gap;
        int width = 3 * s + 2 * g;
        float y = 0;
        for (int i = 0; i < COUNT; i++) {
            shown[i] = false;
        }
        if (c.movement) {
            place(FORWARD, s + g, y, s, s);
            y += s + g;
            place(LEFT, 0, y, s, s);
            place(BACK, s + g, y, s, s);
            place(RIGHT, 2 * (s + g), y, s, s);
            y += s + g;
        }
        if (c.mouse) {
            // Two lines (name and CPS) need a bit more than a small key.
            float mh = c.cps ? Math.max(s, 19) : s;
            float mw = (width - g) / 2.0F;
            place(ATTACK, 0, y, mw, mh);
            place(USE, mw + g, y, mw, mh);
            y += mh + g;
        }
        if (c.jump) {
            float jh = Math.max(8, Math.round(s * 0.5F));
            place(JUMP, 0, y, width, jh);
            y += jh + g;
        }
        w = width;
        h = Math.max(1, Math.round(y - g));
        long now = System.nanoTime();
        if (c.mouse && c.cps) {
            cpsLeft = clicks().left(now);
            cpsRight = clicks().right(now);
        }
        animate(now, preview);
        labels(s, g);
        return true;
    }

    private void place(int key, float x, float y, float width, float height) {
        kx[key] = x;
        ky[key] = y;
        kw[key] = width;
        kh[key] = height;
        shown[key] = true;
    }

    /**
     * Moves each key's light toward pressed or not, over {@link HudConfig.Keystrokes#fade} ms: by
     * the time since the last frame, so the fade lasts the same at any frame rate.
     */
    private void animate(long now, boolean preview) {
        float dt = lastFrame == 0 ? 0 : Math.min(0.25F, (now - lastFrame) / 1_000_000_000.0F);
        lastFrame = now;
        float step = c.fade <= 0 ? 1.0F : dt * 1000.0F / c.fade;
        for (int i = 0; i < COUNT; i++) {
            // In the editor the game's keys are released: the sample lights forward and attack, so
            // the pressed colors can be seen while choosing them.
            boolean down = preview ? i == FORWARD || i == ATTACK : bindings[i].isDown();
            float target = down ? 1.0F : 0.0F;
            float v = lit[i];
            if (v < target) {
                v = Math.min(target, v + step);
            } else if (v > target) {
                v = Math.max(target, v - step);
            }
            lit[i] = v;
        }
    }

    /**
     * The keys' names, made again only when a binding, the size (key size and gap, which set the
     * room for a name) or the language changed.
     */
    private void labels(int s, int g) {
        int size = s * 16 + g;
        int epoch = textEpoch();
        boolean all = epoch != labelEpoch;
        labelEpoch = epoch;
        for (int i = 0; i < COUNT; i++) {
            int code = bindings[i].key();
            if (all || code != labelCodes[i] || size != labelSizes[i]) {
                labelCodes[i] = code;
                labelSizes[i] = size;
                String name = keyName(i, code);
                // Long names (LCONTROL, NUMPAD8) are cut to the key.
                int room = Math.max(4, keyWidth(i, s, g) - 4);
                if (Render.textWidth(name) > room) {
                    name = Render.trim(name, room);
                }
                labels[i] = name;
                labelWidths[i] = Render.textWidth(name);
            }
        }
    }

    /**
     * A key's width from the size and the gap alone, as {@link #layout} places it: a row that is
     * off now keeps names cut for the right width when it comes back.
     */
    private static int keyWidth(int key, int s, int g) {
        if (key == JUMP) {
            return 3 * s + 2 * g;
        }
        if (key == ATTACK || key == USE) {
            return (3 * s + g) / 2;
        }
        return s;
    }

    /**
     * The name shown on a key: the mouse buttons by their short names, jump on the space bar as a
     * bar (no text), the rest as the game names the key on the Controls screen.
     */
    private static String keyName(int key, int code) {
        if (code == Keys.KEY_NONE) {
            return "";
        }
        if (key == JUMP && code == Keys.KEY_SPACE) {
            return "";
        }
        if (code == -100) {
            return T.tr("keystrokes.lmb");
        }
        if (code == -99) {
            return T.tr("keystrokes.rmb");
        }
        if (code == -98) {
            return T.tr("keystrokes.mmb");
        }
        String name = GameSettings.getKeyDisplayString(code);
        return name == null ? "?" : name;
    }

    @Override
    void draw(boolean alignRight) {
        boolean stein = c.style == HudConfig.Keystrokes.STYLE_STEIN;
        int idle;
        int pressed;
        int textIdle;
        int textPressed;
        int border;
        boolean edge;
        if (stein) {
            // The HUD's background on each key, lit with the ink when pressed (the text swaps).
            float o = c.idleOpacity / 100.0F;
            idle = Colors.alpha(0xFF000000 | STEIN_FIELD, o);
            pressed = Colors.alpha(0xFF000000 | STEIN_INK, c.pressedOpacity / 100.0F);
            textIdle = 0xFF000000 | STEIN_INK;
            textPressed = 0xFF000000 | STEIN_FIELD;
            border =
                    Colors.alpha(
                            0xFF000000 | STEIN_INK,
                            STEIN_RULE * Math.min(1.0F, o * STEIN_RULE_FOLLOW));
            edge = true;
        } else {
            idle = argb(c.idleColor, c.idleOpacity);
            pressed = argb(c.pressedColor, c.pressedOpacity);
            textIdle = 0xFF000000 | Colors.rgb(c.textColor);
            textPressed = 0xFF000000 | Colors.rgb(c.pressedTextColor);
            border = 0xFF000000 | Colors.rgb(c.borderColor);
            edge = c.border;
        }
        for (int i = 0; i < COUNT; i++) {
            if (!shown[i]) {
                continue;
            }
            float t = lit[i];
            box(kx[i], ky[i], kw[i], kh[i], Colors.mix(idle, pressed, t), edge, border);
            int ink = Colors.mix(textIdle, textPressed, t);
            // The shadow helps light text on a dark key and smears dark text on a lit one.
            boolean shadow = t < 0.5F;
            if (i == JUMP && labels[i].isEmpty() && labelCodes[i] == Keys.KEY_SPACE) {
                spaceBar(i, ink);
            } else if ((i == ATTACK || i == USE) && c.cps) {
                mouseKey(i, ink, shadow);
            } else {
                Render.text(
                        labels[i],
                        kx[i] + (kw[i] - labelWidths[i]) / 2.0F,
                        ky[i] + (kh[i] - 8) / 2.0F,
                        ink,
                        shadow);
            }
        }
    }

    /** A key's background, rounded or square, with the edge if chosen. */
    private void box(
            float x, float y, float width, float height, int fill, boolean edge, int border) {
        int corner = Math.min(c.corner, HudConfig.Keystrokes.MAX_CORNER);
        float r = Math.min(corner, Math.min(width, height) / 2.0F);
        if (r > 0) {
            Render.roundRect(x, y, width, height, r, fill);
        } else {
            Render.rect(x, y, width, height, fill);
        }
        if (!edge) {
            return;
        }
        if (r <= 0) {
            Render.rectOutline(x, y, width, height, 1, border);
            return;
        }
        // A rounded edge: the four straight sides between the corners, and a quarter ring at each.
        Render.rect(x + r, y, width - 2 * r, 1, border);
        Render.rect(x + r, y + height - 1, width - 2 * r, 1, border);
        Render.rect(x, y + r, 1, height - 2 * r, border);
        Render.rect(x + width - 1, y + r, 1, height - 2 * r, border);
        Render.arc(x + r, y + r, r, 1, 180, 90, border);
        Render.arc(x + width - r, y + r, r, 1, 270, 90, border);
        Render.arc(x + width - r, y + height - r, r, 1, 0, 90, border);
        Render.arc(x + r, y + height - r, r, 1, 90, 90, border);
    }

    /** Jump on the space bar: a short bar in the middle, like the key itself. */
    private void spaceBar(int i, int ink) {
        float bw = Math.max(6, kw[i] * 0.3F);
        Render.rect(kx[i] + (kw[i] - bw) / 2.0F, ky[i] + kh[i] / 2.0F - 0.5F, bw, 1, ink);
    }

    /** A mouse button with the clicks per second under its name. */
    private void mouseKey(int i, int ink, boolean shadow) {
        int count = i == ATTACK ? cpsLeft : cpsRight;
        String cps = cpsText(count);
        float cpsWidth = cpsWidth(count, cps) * CPS_SCALE;
        float top = ky[i] + (kh[i] - (8 + 1 + 8 * CPS_SCALE)) / 2.0F;
        Render.text(labels[i], kx[i] + (kw[i] - labelWidths[i]) / 2.0F, top, ink, shadow);
        Render.push();
        Render.translate(kx[i] + (kw[i] - cpsWidth) / 2.0F, top + 9);
        Render.scale(CPS_SCALE);
        Render.text(cps, 0, 0, ink, shadow);
        Render.pop();
    }

    /** "12 CPS" in the player's language, made once per count (and per language). */
    private String cpsText(int count) {
        int epoch = textEpoch();
        if (epoch != cpsEpoch) {
            cpsEpoch = epoch;
            for (int i = 0; i < CPS_CACHE; i++) {
                cpsTexts[i] = null;
            }
        }
        if (count < 0 || count >= CPS_CACHE) {
            return T.tr("keystrokes.cps", count);
        }
        String s = cpsTexts[count];
        if (s == null) {
            s = T.tr("keystrokes.cps", count);
            cpsTexts[count] = s;
            cpsWidths[count] = Render.textWidth(s);
        }
        return s;
    }

    private int cpsWidth(int count, String text) {
        return count >= 0 && count < CPS_CACHE ? cpsWidths[count] : Render.textWidth(text);
    }

    /** A color code at an opacity in percent, as ARGB. */
    private static int argb(String code, int opacity) {
        return Colors.alpha(0xFF000000 | Colors.rgb(code), opacity / 100.0F);
    }

    @Override
    public boolean hasBackground() {
        // Each key has its own background; one more behind them all would only muddy the gaps.
        return false;
    }

    @Override
    void addOptions(List<Option> out) {
        out.add(Option.toggle(T.tr("keystrokes.movement"), () -> c.movement, v -> c.movement = v));
        out.add(Option.toggle(T.tr("keystrokes.mouse"), () -> c.mouse, v -> c.mouse = v));
        out.add(Option.toggle(T.tr("keystrokes.cpsInside"), () -> c.cps, v -> c.cps = v));
        out.add(Option.toggle(T.tr("keystrokes.jump"), () -> c.jump, v -> c.jump = v));
        out.add(
                Option.slider(
                        T.tr("keystrokes.gap"),
                        0,
                        8,
                        1,
                        () -> c.gap,
                        v -> c.gap = (int) Math.round(v),
                        v -> Math.round(v) + " px"));
        out.add(
                Option.slider(
                        T.tr("keystrokes.corner"),
                        0,
                        HudConfig.Keystrokes.MAX_CORNER,
                        1,
                        () -> c.corner,
                        v -> c.corner = (int) Math.round(v),
                        v -> Math.round(v) + " px"));
        out.add(
                Option.cycle(
                        T.tr("keystrokes.style"),
                        new String[] {
                            T.tr("keystrokes.style.stein"), T.tr("keystrokes.style.custom")
                        },
                        () -> c.style,
                        v -> c.style = v));
        // The colors are the custom style's: the Stein one takes the HUD's own.
        out.add(
                Option.color(T.tr("keystrokes.idle"), () -> c.idleColor, v -> c.idleColor = v)
                        .visibleWhen(this::custom));
        out.add(percent(T.tr("keystrokes.idleOpacity"), true));
        out.add(
                Option.color(
                                T.tr("keystrokes.pressed"),
                                () -> c.pressedColor,
                                v -> c.pressedColor = v)
                        .visibleWhen(this::custom));
        out.add(percent(T.tr("keystrokes.pressedOpacity"), false));
        out.add(
                Option.color(T.tr("keystrokes.text"), () -> c.textColor, v -> c.textColor = v)
                        .visibleWhen(this::custom));
        out.add(
                Option.color(
                                T.tr("keystrokes.pressedText"),
                                () -> c.pressedTextColor,
                                v -> c.pressedTextColor = v)
                        .visibleWhen(this::custom));
        out.add(
                Option.toggle(T.tr("keystrokes.border"), () -> c.border, v -> c.border = v)
                        .visibleWhen(this::custom));
        out.add(
                Option.color(
                                T.tr("keystrokes.borderColor"),
                                () -> c.borderColor,
                                v -> c.borderColor = v)
                        .visibleWhen(() -> custom() && c.border));
        out.add(
                Option.slider(
                        T.tr("keystrokes.fade"),
                        0,
                        300,
                        10,
                        () -> c.fade,
                        v -> c.fade = (int) Math.round(v),
                        v -> Math.round(v) <= 0 ? T.tr("off") : Math.round(v) + " ms"));
    }

    private boolean custom() {
        return c.style == HudConfig.Keystrokes.STYLE_CUSTOM;
    }

    /** An opacity slider, for the keys at rest or pressed. */
    private Option percent(String label, boolean idle) {
        return Option.slider(
                label,
                0,
                100,
                5,
                () -> idle ? c.idleOpacity : c.pressedOpacity,
                v -> {
                    if (idle) {
                        c.idleOpacity = (int) Math.round(v);
                    } else {
                        c.pressedOpacity = (int) Math.round(v);
                    }
                },
                v -> Math.round(v) + "%");
    }
}
