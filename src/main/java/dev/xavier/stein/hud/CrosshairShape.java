/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.hud;

/**
 * Turns the crosshair's settings into cells: square cells around the middle one, cell (0, 0), split
 * into parts that move apart on their own when the crosshair opens (an arm, a side, a corner, the
 * middle). Every cell belongs to one part only, so nothing is painted twice (twice inverted would
 * cancel out), and each part's outline is the ring of empty cells around it.
 *
 * <p>Only runs when the settings change; the frame draws the meshes built from it.
 */
final class CrosshairShape {

    /** The pixel drawing of the editor ({@link CrosshairPattern}). */
    static final int DRAWING = 0;

    static final int CROSS = 1;
    static final int T_SHAPE = 2;
    static final int X_SHAPE = 3;
    static final int CIRCLE = 4;
    static final int SQUARE = 5;
    static final int BRACKETS = 6;
    static final int DOT = 7;
    static final int COUNT = 8;

    /** The shapes' lang keys, in kind order. */
    static final String[] KEYS = {
        "crosshair.shape.drawing",
        "crosshair.shape.cross",
        "crosshair.shape.t",
        "crosshair.shape.x",
        "crosshair.shape.circle",
        "crosshair.shape.square",
        "crosshair.shape.brackets",
        "crosshair.shape.dot"
    };

    static final int MAX_LENGTH = 20;
    static final int MAX_THICKNESS = 7;
    static final int MAX_GAP = 12;
    static final int MAX_DOT = 7;
    static final int MAX_OUTLINE = 3;
    static final int MAX_SPREAD = 10;

    /** The most parts a shape has: four arms or sides or corners, the middle and the dot. */
    static final int MAX_PARTS = 6;

    /** The part that is the dot (its own color), when there is one. */
    int dotPart = -1;

    /** How many parts were made. */
    int parts;

    /** Each part's cells, and the ring around them (the outline; null without outline). */
    final Cells[] fill = new Cells[MAX_PARTS];

    final Cells[] edge = new Cells[MAX_PARTS];

    /** The direction each part moves in when the crosshair opens (unit length, or 0 for none). */
    final float[] dirX = new float[MAX_PARTS];

    final float[] dirY = new float[MAX_PARTS];

    /** The cells some part already painted, and those some outline already has. */
    private Cells claimed;

    private Cells edged;

    /** The parts of {@code c}'s shape. */
    static CrosshairShape of(HudConfig.Crosshair c) {
        CrosshairShape s = new CrosshairShape();
        s.build(c);
        return s;
    }

    private void build(HudConfig.Crosshair c) {
        int reach =
                c.shape == DRAWING
                        ? CrosshairPattern.MAX_SIZE / 2
                        : Math.max(c.gapX + c.armLengthX, c.gapY + c.armLengthY)
                                + MAX_THICKNESS
                                + MAX_DOT;
        int r = reach + MAX_OUTLINE + 1;
        claimed = new Cells(r);
        boolean dotShape = c.shape == DOT;
        if (c.dot || dotShape) {
            // First, so the shape never paints over it: the dot keeps its own color.
            Cells d = part(0, 0);
            int lo = -(c.dotSize - 1) / 2;
            for (int y = lo; y < lo + c.dotSize; y++) {
                for (int x = lo; x < lo + c.dotSize; x++) {
                    claim(d, x, y);
                }
            }
            dotPart = parts - 1;
        }
        switch (c.shape) {
            case DRAWING -> drawing(c);
            case CROSS -> arms(c, false);
            case T_SHAPE -> arms(c, true);
            case X_SHAPE -> diagonals(c);
            case CIRCLE -> ring(c);
            case SQUARE -> square(c, false);
            case BRACKETS -> square(c, true);
            default -> {}
        }
        if (c.outline) {
            edged = new Cells(r);
            for (int i = 0; i < parts; i++) {
                edge[i] = ring(fill[i], c.outlineWidth, r);
            }
        }
        claimed = null;
        edged = null;
    }

    /** A new, empty part moving in (dx, dy). */
    private Cells part(float dx, float dy) {
        Cells p = new Cells(claimed.r);
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        fill[parts] = p;
        dirX[parts] = len == 0 ? 0 : dx / len;
        dirY[parts] = len == 0 ? 0 : dy / len;
        parts++;
        return p;
    }

    /** Paints (x, y) in {@code p} unless another part has it. */
    private void claim(Cells p, int x, int y) {
        if (claimed.inside(x, y) && !claimed.get(x, y)) {
            claimed.set(x, y);
            p.set(x, y);
        }
    }

    /** The cells of a band {@code t} thick around 0: one more on the positive side when even. */
    private static int bandStart(int t) {
        return -(t - 1) / 2;
    }

    private void drawing(HudConfig.Crosshair c) {
        CrosshairPattern p = CrosshairPattern.decode(c.pattern);
        Cells all = part(0, 0);
        int mid = p.middle();
        for (int y = 0; y < p.size(); y++) {
            for (int x = 0; x < p.size(); x++) {
                if (p.get(x, y)) {
                    claim(all, x - mid, y - mid);
                }
            }
        }
    }

    /**
     * The plus (or the T, without the top arm): arms {@code gap + 1} cells from the middle; with no
     * gap the middle is painted too, so the arms meet.
     */
    private void arms(HudConfig.Crosshair c, boolean noTop) {
        // The bands the arms run along: the left and right arms' rows, the top and bottom arms'
        // columns. Each arm starts past the other band, plus the gap, so an even thickness stays
        // symmetric around the band's middle.
        int by = bandStart(c.thicknessX);
        int ey = by + c.thicknessX - 1;
        int bx = bandStart(c.thicknessY);
        int ex = bx + c.thicknessY - 1;
        if (c.gapX == 0 || c.gapY == 0) {
            // Without a gap on one axis that line runs through the middle, where the bands cross.
            Cells mid = part(0, 0);
            for (int y = by; y <= ey; y++) {
                for (int x = bx; x <= ex; x++) {
                    claim(mid, x, y);
                }
            }
        }
        for (int side = -1; side <= 1; side += 2) {
            Cells arm = part(side, 0);
            int from = side > 0 ? ex + 1 + c.gapX : bx - 1 - c.gapX;
            for (int i = 0; i < c.armLengthX; i++) {
                for (int y = by; y <= ey; y++) {
                    claim(arm, from + side * i, y);
                }
            }
        }
        for (int side = -1; side <= 1; side += 2) {
            if (noTop && side < 0) {
                continue;
            }
            Cells arm = part(0, side);
            int from = side > 0 ? ey + 1 + c.gapY : by - 1 - c.gapY;
            for (int i = 0; i < c.armLengthY; i++) {
                for (int x = bx; x <= ex; x++) {
                    claim(arm, x, from + side * i);
                }
            }
        }
    }

    /** The X: four diagonal arms, one cell per step, as thick as the left and right arms. */
    private void diagonals(HudConfig.Crosshair c) {
        int b = bandStart(c.thicknessX);
        if (c.gapX == 0) {
            claim(part(0, 0), 0, 0);
        }
        for (int sy = -1; sy <= 1; sy += 2) {
            for (int sx = -1; sx <= 1; sx += 2) {
                Cells arm = part(sx, sy);
                for (int i = c.gapX + 1; i <= c.gapX + c.armLengthX; i++) {
                    for (int d = b; d < b + c.thicknessX; d++) {
                        claim(arm, sx * i + d, sy * i);
                    }
                }
            }
        }
    }

    /**
     * A ring (an ellipse when the two reaches differ): outer radius gap + length on each axis, as
     * thick as the left and right arms, in four quarters.
     */
    private void ring(HudConfig.Crosshair c) {
        double rx = Math.max(1, c.gapX + c.armLengthX) + 0.5;
        double ry = Math.max(1, c.gapY + c.armLengthY) + 0.5;
        double ix = Math.max(0, rx - c.thicknessX);
        double iy = Math.max(0, ry - c.thicknessX);
        int ex = (int) Math.ceil(rx);
        int ey = (int) Math.ceil(ry);
        for (int sy = -1; sy <= 1; sy += 2) {
            for (int sx = -1; sx <= 1; sx += 2) {
                Cells q = part(sx, sy);
                for (int y = -ey; y <= ey; y++) {
                    for (int x = -ex; x <= ex; x++) {
                        if ((x != 0 && Integer.signum(x) != sx)
                                || (y != 0 && Integer.signum(y) != sy)) {
                            continue;
                        }
                        double outer = sq(x / rx) + sq(y / ry);
                        boolean solid = ix == 0 || iy == 0;
                        if (outer <= 1 && (solid || sq(x / ix) + sq(y / iy) > 1)) {
                            claim(q, x, y);
                        }
                    }
                }
            }
        }
    }

    private static double sq(double v) {
        return v * v;
    }

    /**
     * A square frame reaching gap + length on each axis (sides as thick as the arms of the same
     * direction), or only its corners: the brackets leave the middle {@code gap} cells of each side
     * open.
     */
    private void square(HudConfig.Crosshair c, boolean corners) {
        int ax = Math.max(1, c.gapX + c.armLengthX);
        int ay = Math.max(1, c.gapY + c.armLengthY);
        int tx = Math.min(c.thicknessX, ay);
        int ty = Math.min(c.thicknessY, ax);
        if (corners) {
            for (int sy = -1; sy <= 1; sy += 2) {
                for (int sx = -1; sx <= 1; sx += 2) {
                    Cells k = part(sx, sy);
                    for (int y = -ay; y <= ay; y++) {
                        for (int x = -ax; x <= ax; x++) {
                            boolean top = Math.abs(y) > ay - tx && Math.abs(x) > c.gapX;
                            boolean side = Math.abs(x) > ax - ty && Math.abs(y) > c.gapY;
                            if ((top || side)
                                    && Integer.signum(x) == sx
                                    && Integer.signum(y) == sy) {
                                claim(k, x, y);
                            }
                        }
                    }
                }
            }
            return;
        }
        for (int s = -1; s <= 1; s += 2) {
            Cells h = part(0, s);
            for (int x = -ax; x <= ax; x++) {
                for (int y = ay - tx + 1; y <= ay; y++) {
                    claim(h, x, s * y);
                }
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            Cells v = part(s, 0);
            for (int y = -ay; y <= ay; y++) {
                for (int x = ax - ty + 1; x <= ax; x++) {
                    claim(v, s * x, y);
                }
            }
        }
    }

    /**
     * The empty cells within {@code w} of a painted one (the eight around, {@code w} times): cells
     * of any part's fill, and those an earlier part's outline has, are left out.
     */
    private Cells ring(Cells p, int w, int r) {
        Cells out = new Cells(r);
        for (int y = -r; y <= r; y++) {
            for (int x = -r; x <= r; x++) {
                if (!p.get(x, y)) {
                    continue;
                }
                for (int dy = -w; dy <= w; dy++) {
                    for (int dx = -w; dx <= w; dx++) {
                        int nx = x + dx;
                        int ny = y + dy;
                        if (out.inside(nx, ny) && !claimed.get(nx, ny) && !edged.get(nx, ny)) {
                            out.set(nx, ny);
                        }
                    }
                }
            }
        }
        for (int y = -r; y <= r; y++) {
            for (int x = -r; x <= r; x++) {
                if (out.get(x, y)) {
                    edged.set(x, y);
                }
            }
        }
        return out;
    }

    /** A square of cells from -r to r on each axis. */
    static final class Cells {
        final int r;
        private final int side;
        private final boolean[] on;

        Cells(int r) {
            this.r = r;
            this.side = 2 * r + 1;
            this.on = new boolean[side * side];
        }

        boolean inside(int x, int y) {
            return x >= -r && y >= -r && x <= r && y <= r;
        }

        boolean get(int x, int y) {
            return inside(x, y) && on[(y + r) * side + x + r];
        }

        void set(int x, int y) {
            on[(y + r) * side + x + r] = true;
        }
    }
}
