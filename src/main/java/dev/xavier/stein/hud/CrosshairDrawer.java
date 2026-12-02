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
 * HudConfig.Crosshair}. The shape's parts ({@link CrosshairShape}) become meshes: the outlines
 * once, the fills once per color in use (the crosshair's own and one per kind of target), built
 * again only when the settings change ({@link #invalidate}). A frame only moves and draws them: a
 * handful of calls and no allocation.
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

    private final Mesh[] edges = new Mesh[CrosshairShape.MAX_PARTS];
    private final Mesh[][] fills = new Mesh[CrosshairState.COUNT][CrosshairShape.MAX_PARTS];

    /** Per color in use and part: the fill inverts what is behind it. */
    private final boolean[][] inverted =
            new boolean[CrosshairState.COUNT][CrosshairShape.MAX_PARTS];

    private final boolean[] built = new boolean[CrosshairState.COUNT];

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
        int cellPx = c.scale > 0 ? c.scale : gui;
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
        Render.push();
        Render.translate(cx, cy);
        Render.scale(cell);
        if (c.rotation != 0) {
            Render.rotate(c.rotation);
        }
        drawOpen = open;
        for (int i = 0; i < shape.parts; i++) {
            if (edges[i] != null) {
                part(i, edges[i]);
            }
        }
        drawState = target;
        drawInverted = false;
        drawFills();
        drawInverted = true;
        Render.blend(Blend.INVERT, drawFills);
        Render.pop();
    }

    /** GUI units per cell at the chosen scale (1 follows the interface). */
    float cellSize() {
        int scale = mod.config.crosshair.scale;
        return scale > 0 ? (float) scale / Math.max(1, Render.guiScale()) : 1.0F;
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
        float dx = Math.round(shape.dirX[i] * drawOpen);
        float dy = Math.round(shape.dirY[i] * drawOpen);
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
        int outline = opacity(c.outlineColor, c);
        for (int i = 0; i < shape.parts; i++) {
            edges[i] = shape.edge[i] == null ? null : cells(shape.edge[i], outline);
        }
    }

    /** The fills in one target's colors. */
    private void buildFills(int target) {
        HudConfig.Crosshair c = mod.config.crosshair;
        String code = target == CrosshairState.NOTHING ? "" : targetCode(c, target);
        for (int i = 0; i < shape.parts; i++) {
            String own = i == shape.dotPart && !c.dotColor.isEmpty() ? c.dotColor : code;
            boolean invert = c.invert && own.isEmpty();
            int argb = own.isEmpty() ? c.color : (c.color & 0xFF000000) | Colors.rgb(own);
            argb = opacity(argb, c);
            inverted[target][i] = invert;
            fills[target][i] = cells(shape.fill[i], invert ? inverseColor(argb) : argb);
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

    /** Frees the meshes (the mod is suspended, or they are about to be built again). */
    void release() {
        for (int i = 0; i < CrosshairShape.MAX_PARTS; i++) {
            if (edges[i] != null) {
                edges[i].release();
                edges[i] = null;
            }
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
