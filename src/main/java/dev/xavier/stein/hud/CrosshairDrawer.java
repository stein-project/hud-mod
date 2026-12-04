/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.hud;

import dev.xavier.stein.loader.api.Blend;
import dev.xavier.stein.loader.api.Game;
import dev.xavier.stein.loader.api.Mesh;
import dev.xavier.stein.loader.api.Render;
import dev.xavier.stein.loader.api.Screens;
import dev.xavier.stein.loader.api.helpers.Colors;

/**
 * Draws the custom crosshair in place of the game's, in the middle of the screen, from {@link
 * HudConfig.Crosshair}. The shape's parts ({@link CrosshairShape}) become meshes: the outline once
 * per opening in use, the fills once per color in use (the crosshair's own and one per kind of
 * target), built again only when the settings change ({@link #invalidate}). A frame only moves and
 * draws them: a handful of calls and no allocation.
 *
 * <p>It follows the game's own rules for when a crosshair shows (not with F3, and in spectator only
 * over an entity: the game announces its crosshair only then); the player's options only take it
 * away (third person, screens, a bow in hand), never show it where the game would not.
 */
final class CrosshairDrawer {

    private final SteinHud mod;
    private final CrosshairState state = new CrosshairState();

    private CrosshairShape shape;
    private boolean stale = true;

    /** The outline per opening (0 closed, up to the widest spread), built when first needed. */
    private final Mesh[] edges = new Mesh[CrosshairShape.MAX_SPREAD + 1];

    private final boolean[] edgeBuilt = new boolean[CrosshairShape.MAX_SPREAD + 1];
    private final Mesh[][] fills = new Mesh[CrosshairState.COUNT][CrosshairShape.MAX_PARTS];

    /** Per color in use and part: the fill inverts what is behind it. */
    private final boolean[][] inverted =
            new boolean[CrosshairState.COUNT][CrosshairShape.MAX_PARTS];

    private final boolean[] built = new boolean[CrosshairState.COUNT];

    /** Per color in use: some fill inverts, so the inverting pass is needed. */
    private final boolean[] anyInverted = new boolean[CrosshairState.COUNT];

    // What drawFills draws, inside Render.blend.
    private int drawState;
    private int drawOpen;
    private boolean drawInverted;
    private final Runnable drawFills = this::drawFills;

    CrosshairDrawer(SteinHud mod) {
        this.mod = mod;
    }

    /** The settings changed: the meshes are built again before the next drawing. */
    void invalidate() {
        stale = true;
    }

    /**
     * In place of the game's crosshair (already left out): ours in the middle of the screen, or
     * nothing. Even when the options hide ours, the game's stays out: the player chose a crosshair
     * of their own, and the game's coming back in third person would undo that choice.
     */
    void frame() {
        HudConfig.Crosshair c = mod.config.crosshair;
        if ((c.hideThirdPerson && Game.perspective() != 0)
                || (c.hideInScreens && Screens.isOpen())
                || (c.hideWithBow && CrosshairState.holdingBow())
                // The editor shows its own preview; the real one would sit in the middle of it.
                || Screens.current() instanceof CrosshairEditor) {
            return;
        }
        int gui = Math.max(1, Render.guiScale());
        int cellPx = cellPx();
        // Whole screen pixels, the middle cell on the window's middle: the game's crosshair sits
        // on the middle GUI pixel, half a GUI pixel right of and below the true centre on an even
        // window, which a small dot makes visible. Only the drawing moves; the aim is the centre.
        float cx = ((Render.displayWidth() - cellPx) / 2 + cellPx / 2.0F) / gui;
        float cy = ((Render.displayHeight() - cellPx) / 2 + cellPx / 2.0F) / gui;
        int target = c.colorByTarget ? state.target() : CrosshairState.NOTHING;
        int open = c.dynamic ? state.open(c.spread) : 0;
        drawAt(cx, cy, (float) cellPx / gui, target, open);
    }

    /**
     * Draws the crosshair with its middle cell centred on (cx, cy), {@code cell} GUI units per
     * cell: the game's crosshair and the editor's preview.
     *
     * @param target one of the {@link CrosshairState} targets (its color)
     * @param open how many cells the parts move apart
     */
    void drawAt(float cx, float cy, float cell, int target, int open) {
        build();
        if (!built[target]) {
            buildFills(target);
        }
        HudConfig.Crosshair c = mod.config.crosshair;
        int o = Math.max(0, Math.min(CrosshairShape.MAX_SPREAD, open));
        if (c.outline && !edgeBuilt[o]) {
            edges[o] = cells(shape.outline(o, c.outlineWidth), opacity(c.outlineColor, c));
            edgeBuilt[o] = true;
        }
        Render.push();
        Render.translate(cx, cy);
        Render.scale(cell);
        if (c.rotation != 0) {
            // Around the shape's own middle, which is half a cell off (0, 0) on an axis with an
            // even band: turning around (0, 0) would carry the shape off the aim.
            Render.translate(shape.pivotX, shape.pivotY);
            Render.rotate(c.rotation);
            Render.translate(-shape.pivotX, -shape.pivotY);
        }
        drawOpen = o;
        if (c.outline && edges[o] != null) {
            Render.mesh(edges[o]);
        }
        drawState = target;
        drawInverted = false;
        drawFills();
        if (anyInverted[target]) {
            drawInverted = true;
            Render.blend(Blend.INVERT, drawFills);
        }
        Render.pop();
    }

    /** GUI units per cell at the chosen scale (1 follows the interface). */
    float cellSize() {
        return (float) cellPx() / Math.max(1, Render.guiScale());
    }

    /** Screen pixels per cell at the chosen scale. */
    int cellPx() {
        int scale = mod.config.crosshair.scale;
        return scale > 0 ? scale : Math.max(1, Render.guiScale());
    }

    /**
     * {@code v} (GUI units) moved to where a cell centred on it starts on a whole screen pixel, as
     * the in-game crosshair is: the editor's preview, so its cells look the same.
     */
    float snap(float v) {
        int gui = Math.max(1, Render.guiScale());
        int px = cellPx();
        return ((float) Math.floor(v * gui - px / 2.0F) + px / 2.0F) / gui;
    }

    private void drawFills() {
        Mesh[] m = fills[drawState];
        boolean[] inv = inverted[drawState];
        for (int i = 0; i < shape.parts; i++) {
            if (m[i] != null && inv[i] == drawInverted) {
                part(i, m[i]);
            }
        }
    }

    /** One part's mesh, moved apart by {@link #drawOpen} cells along its direction. */
    private void part(int i, Mesh m) {
        float dx = CrosshairShape.offset(shape.dirX[i], drawOpen);
        float dy = CrosshairShape.offset(shape.dirY[i], drawOpen);
        if (dx == 0 && dy == 0) {
            Render.mesh(m);
            return;
        }
        Render.push();
        Render.translate(dx, dy);
        Render.mesh(m);
        Render.pop();
    }

    private void build() {
        if (!stale) {
            return;
        }
        release();
        stale = false;
        HudConfig.Crosshair c = mod.config.crosshair;
        shape = CrosshairShape.of(c);
    }

    /** The fills in one target's colors. */
    private void buildFills(int target) {
        HudConfig.Crosshair c = mod.config.crosshair;
        String code = target == CrosshairState.NOTHING ? "" : targetCode(c, target);
        anyInverted[target] = false;
        for (int i = 0; i < shape.parts; i++) {
            String own = i == shape.dotPart && !c.dotColor.isEmpty() ? c.dotColor : code;
            boolean invert = c.invert && own.isEmpty();
            int argb = own.isEmpty() ? c.color : (c.color & 0xFF000000) | Colors.rgb(own);
            argb = opacity(argb, c);
            fills[target][i] = cells(shape.fill[i], invert ? inverseColor(argb) : argb);
            inverted[target][i] = invert;
            anyInverted[target] |= invert && fills[target][i] != null;
        }
        built[target] = true;
    }

    private static String targetCode(HudConfig.Crosshair c, int target) {
        return switch (target) {
            case CrosshairState.PLAYER -> c.colorPlayer;
            case CrosshairState.ALLY -> c.colorAlly;
            case CrosshairState.MOB -> c.colorMob;
            default -> c.colorBlock;
        };
    }

    /** {@code argb} with the crosshair's opacity on top of its own alpha. */
    private static int opacity(int argb, HudConfig.Crosshair c) {
        int a = Math.round((argb >>> 24) * c.opacity / 100.0F);
        return a << 24 | (argb & 0xFFFFFF);
    }

    /**
     * The colour an inverting fill is drawn with. Inverting ignores the alpha (the game's blend
     * uses only the colour), so the opacity goes into the colour itself: a half-transparent white
     * inverts halfway.
     */
    private static int inverseColor(int argb) {
        float a = (argb >>> 24) / 255.0F;
        int r = Math.round((argb >> 16 & 255) * a);
        int g = Math.round((argb >> 8 & 255) * a);
        int b = Math.round((argb & 255) * a);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** One quad per horizontal run of cells, the middle cell from -0.5 to 0.5. */
    private static Mesh cells(CrosshairShape.Cells g, int argb) {
        if ((argb >>> 24) == 0) {
            return null;
        }
        Mesh.Builder b = Mesh.builder(Mesh.Primitive.QUADS, Mesh.Format.COLOR);
        int r = g.r;
        int quads = 0;
        for (int y = -r; y <= r; y++) {
            int start = Integer.MIN_VALUE;
            for (int x = -r; x <= r + 1; x++) {
                boolean on = g.get(x, y);
                if (on && start == Integer.MIN_VALUE) {
                    start = x;
                } else if (!on && start != Integer.MIN_VALUE) {
                    b.vertex(start - 0.5F, y - 0.5F, 0).color(argb);
                    b.vertex(start - 0.5F, y + 0.5F, 0).color(argb);
                    b.vertex(x - 0.5F, y + 0.5F, 0).color(argb);
                    b.vertex(x - 0.5F, y - 0.5F, 0).color(argb);
                    quads++;
                    start = Integer.MIN_VALUE;
                }
            }
        }
        return quads == 0 ? null : b.build();
    }

    /**
     * One quad per horizontal run of a pattern's cells: the painted ones, or with {@code edge} the
     * empty ones that touch a painted one (the eight around it), one cell beyond the grid included.
     * The editor's grid and favorites, with the pattern's top-left cell at (0, 0).
     */
    static Mesh cells(CrosshairPattern p, boolean edge, int argb) {
        if ((argb >>> 24) == 0) {
            return null;
        }
        Mesh.Builder b = Mesh.builder(Mesh.Primitive.QUADS, Mesh.Format.COLOR);
        int n = p.size();
        int quads = 0;
        for (int y = -1; y <= n; y++) {
            int start = Integer.MIN_VALUE;
            for (int x = -1; x <= n + 1; x++) {
                boolean on = x <= n && (edge ? touches(p, x, y) : p.get(x, y));
                if (on && start == Integer.MIN_VALUE) {
                    start = x;
                } else if (!on && start != Integer.MIN_VALUE) {
                    b.vertex(start, y, 0).color(argb);
                    b.vertex(start, y + 1, 0).color(argb);
                    b.vertex(x, y + 1, 0).color(argb);
                    b.vertex(x, y, 0).color(argb);
                    quads++;
                    start = Integer.MIN_VALUE;
                }
            }
        }
        return quads == 0 ? null : b.build();
    }

    private static boolean touches(CrosshairPattern p, int x, int y) {
        if (p.get(x, y)) {
            return false;
        }
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (p.get(x + dx, y + dy)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Frees the meshes (the mod is suspended, the crosshair was turned off, or they are about to be
     * built again).
     */
    void release() {
        for (int o = 0; o < edges.length; o++) {
            if (edges[o] != null) {
                edges[o].release();
                edges[o] = null;
            }
            edgeBuilt[o] = false;
        }
        for (int i = 0; i < CrosshairShape.MAX_PARTS; i++) {
            for (int t = 0; t < CrosshairState.COUNT; t++) {
                if (fills[t][i] != null) {
                    fills[t][i].release();
                    fills[t][i] = null;
                }
            }
        }
        for (int t = 0; t < CrosshairState.COUNT; t++) {
            built[t] = false;
        }
        stale = true;
    }
}
