/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.hud;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The HUD's settings, {@code config/steinhud.json} in the game folder (read and written by {@link
 * HudConfigFile}). The field names, here and in the nested classes, are the JSON keys players
 * already have: do not rename them.
 *
 * <p>The defaults: armor horizontal at the bottom centre (just above the game's armor bar); effects
 * at the middle left; direction at the top centre; performance at the top left, with the CPS and
 * the keystrokes under it; and the inventory, small, at the bottom right. The packaged defaults
 * ({@code assets/steinhud/defaults.json}) take precedence.
 */
public final class HudConfig {

    /** The editor's grid, in GUI pixels; 0 = no grid. */
    public int grid = 8;

    /** Snap to the grid, the edges and the screen centre when dragging. */
    public boolean snap = true;

    /** Hide the HUD with the F3 screen open. */
    public boolean hideWithDebug = true;

    public Armor armor = new Armor();
    public Effects effects = new Effects();
    public Compass direction = new Compass();
    public Inventory inventory = new Inventory();
    public Stats stats = new Stats();
    public Cps cps = new Cps();
    public Keystrokes keystrokes = new Keystrokes();
    public TabConfig tab = new TabConfig();
    public Crosshair crosshair = new Crosshair();
    public Logo logo = new Logo();

    /**
     * Place and common options of an element. Place, scale and enabled now belong to the Loader's
     * grid; these fields are the old version's, read once so the Loader keeps the place the player
     * already had.
     */
    public abstract static class Placement {
        public boolean enabled = true;

        /**
         * The screen edge the element follows: 0 = left/top, 1 = centre, 2 = right/bottom. Keeps
         * the element in place when the window or the GUI scale changes.
         */
        public int anchorX;

        public int anchorY;

        /** Offset from the box's matching edge (or centre) to the anchor, in GUI pixels. */
        public int x;

        public int y;
        public float scale = 1.0F;
        public boolean showInChat;

        /** The element's default place. */
        abstract void resetPosition();

        /** A new one with the defaults (the factory place, for the Loader's grid). */
        abstract Placement fresh();
    }

    /** Armor and the held item, with durability. */
    public static final class Armor extends Placement {
        public boolean horizontal = true;
        public boolean itemName = false;

        /** The inventory's durability bar over the icon. */
        public boolean damageOverlay = true;

        /** How many of the held item are in the inventory (arrows, for a bow). */
        public boolean itemCount = true;

        public boolean armorDamage = true;
        public boolean itemDamage = true;

        /** "left/max" when durability shows as a value. */
        public boolean maxDamage = false;

        public boolean equippedItem = true;

        /** Threshold and color code (0-9, a-f): the color applies when durability is <= it. */
        public String damageColors = "100,f; 80,7; 60,e; 40,6; 25,c; 10,4";

        /** value, percent or none. */
        public String damageDisplay = "value";

        /** The color list compares with the durability left (value) or the percentage (percent). */
        public String thresholdType = "value";

        public Armor() {
            resetPosition();
            showInChat = false;
        }

        @Override
        void resetPosition() {
            // Bottom centre, above the game's armor bar (49 px from the edge): at 41 px, with armor
            // on, the icons covered the bar.
            anchorX = 1;
            anchorY = 2;
            x = 0;
            y = -50;
            scale = 1.0F;
        }

        @Override
        Placement fresh() {
            return new Armor();
        }
    }

    /** Active effects, with icon, name and duration. */
    public static final class Effects extends Placement {
        /** Takes the effect list out of the inventory (and the screen's shift to the side). */
        public boolean hideInventoryList = true;

        public boolean effectName = true;
        public String nameColor = "f";
        public String durationColor = "f";

        /** The icon blinks at the end of the effect. */
        public boolean iconBlink = true;

        /** Seconds left at which the duration starts blinking; -1 turns it off. */
        public int blinkSeconds = 10;

        public Effects() {
            resetPosition();
            showInChat = true;
        }

        @Override
        void resetPosition() {
            anchorX = 0;
            anchorY = 1;
            x = 2;
            y = 0;
            scale = 1.0F;
        }

        @Override
        Placement fresh() {
            return new Effects();
        }
    }

    /** A compass with the direction the player faces. */
    public static final class Compass extends Placement {
        /** 0 strip, 1 strip without background, 2 text, 3 strip with degrees. */
        public int style = 1;

        public String markerColor = "c";

        public Compass() {
            resetPosition();
            showInChat = true;
        }

        @Override
        void resetPosition() {
            anchorX = 1;
            anchorY = 0;
            x = 0;
            y = 2;
            scale = 1.0F;
        }

        @Override
        Placement fresh() {
            return new Compass();
        }
    }

    /** The inventory with it closed: the 27 slots of the main inventory. */
    public static final class Inventory extends Placement {
        /** The hotbar too, below, like on the inventory screen. */
        public boolean hotbar = false;

        /** Marked slots (the background itself is the grid's, in the Loader). */
        public boolean background = true;

        /** Durability bar, like in the inventory. */
        public boolean durability = true;

        /** Stack counts. */
        public boolean count = true;

        /** Hidden with an empty inventory. */
        public boolean hideEmpty = true;

        public Inventory() {
            resetPosition();
            showInChat = false;
        }

        @Override
        void resetPosition() {
            // Small, at the bottom right: at scale 0.5 it stays clear of the hunger bar even in the
            // smallest window (854x480).
            anchorX = 2;
            anchorY = 2;
            x = -2;
            y = -2;
            scale = 0.5F;
        }

        @Override
        Placement fresh() {
            return new Inventory();
        }
    }

    /** Performance in a single block: FPS, 1% low, ping, CPU, GPU and RAM. */
    public static final class Stats extends Placement {
        /** 0 "FPS: 120", 1 "120 FPS". */
        public int style = 0;

        public boolean fps = true;
        public boolean low = false;

        /**
         * Worst frame of the last second, in ms; off by default (one more line resizes the block).
         */
        public boolean worst = false;

        public boolean ping = false;
        public boolean cpu = false;
        public boolean gpu = false;

        /**
         * The computer's RAM, in GB: 0 off, any other value on. It used to be a mode (1 to 4: the
         * game's or the system's, in % or in size); whoever had one on keeps the line, now only
         * with the computer's.
         */
        public int ram = 0;

        /**
         * The CPS line this block used to have: 0 none, 1 left button only, 2 both. The CPS is an
         * element of its own now ({@link Cps}); this stays only for whoever had the line on, who
         * keeps it here until that element is turned on in the grid (the Loader starts a new
         * element off, and the HUD cannot turn it on for them). Then it goes back to 0 for good.
         */
        public int cps = 0;

        /** Everything on a single line, instead of one line per measure. */
        public boolean horizontal = true;

        public boolean colorByValue = true;

        /** Color of the names (and of the numbers, without color by value). */
        public String color = "f";

        public Stats() {
            resetPosition();
            showInChat = true;
        }

        @Override
        void resetPosition() {
            anchorX = 0;
            anchorY = 0;
            x = 2;
            y = 2;
            scale = 1.0F;
        }

        @Override
        Placement fresh() {
            return new Stats();
        }
    }

    /** Clicks per second, an element of its own (it used to be a line of {@link Stats}). */
    public static final class Cps extends Placement {
        /** 1 left button only, 2 left and right ("12 | 9"). */
        public int buttons = 1;

        /** 0 "CPS: 12", 1 "12 CPS", 2 only the number. */
        public int style = 0;

        /** Color code of the text. */
        public String color = "f";

        public Cps() {
            resetPosition();
            showInChat = true;
        }

        @Override
        void resetPosition() {
            // Under the performance block, where the CPS line was.
            anchorX = 0;
            anchorY = 0;
            x = 2;
            y = 18;
            scale = 1.0F;
        }

        @Override
        Placement fresh() {
            return new Cps();
        }

        void repair() {
            buttons = buttons == 2 ? 2 : 1;
            style = Math.max(0, Math.min(2, style));
            color = colorCode(color, "f");
        }
    }

    /**
     * The movement keys, jump and the mouse buttons, lit while pressed. The keys follow the
     * player's bindings; colors are the game's color codes with an opacity of their own.
     */
    public static final class Keystrokes extends Placement {
        /** The keys look like the rest of the HUD: Stein's background, its hairline and its ink. */
        static final int STYLE_STEIN = 0;

        /** The keys take the colors chosen below. */
        static final int STYLE_CUSTOM = 1;

        static final int MAX_CORNER = 2;

        /** The forward, left, back and right keys (two rows). */
        public boolean movement = true;

        /** The jump key (a wide row). */
        public boolean jump = true;

        /** The attack and use buttons (a row of two). */
        public boolean mouse = true;

        /** The clicks per second inside the mouse buttons. */
        public boolean cps = true;

        /** {@link #STYLE_STEIN} or {@link #STYLE_CUSTOM}. */
        public int style = STYLE_STEIN;

        /** The space between keys, in GUI pixels. */
        public int gap = 2;

        /** The corners' radius, in GUI pixels, up to {@link #MAX_CORNER}; 0 = square. */
        public int corner = MAX_CORNER;

        public String idleColor = "0";
        public int idleOpacity = 20;
        public String pressedColor = "f";
        public int pressedOpacity = 80;
        public String textColor = "f";
        public String pressedTextColor = "0";

        /** A one-pixel edge around each key. */
        public boolean border = false;

        public String borderColor = "7";

        /** How long a key takes to light up and go dark, in ms; 0 = at once. */
        public int fade = 80;

        public Keystrokes() {
            resetPosition();
            showInChat = false;
            enabled = false;
        }

        @Override
        void resetPosition() {
            // Top left, under the performance block and the CPS: the chat holds the bottom left and
            // the effects list the middle left.
            anchorX = 0;
            anchorY = 0;
            x = 2;
            y = 34;
            scale = 1.0F;
        }

        @Override
        Placement fresh() {
            return new Keystrokes();
        }

        void repair() {
            style = style == STYLE_CUSTOM ? STYLE_CUSTOM : STYLE_STEIN;
            gap = Math.max(0, Math.min(8, gap));
            corner = Math.max(0, Math.min(MAX_CORNER, corner));
            idleOpacity = Math.max(0, Math.min(100, idleOpacity));
            pressedOpacity = Math.max(0, Math.min(100, pressedOpacity));
            fade = Math.max(0, Math.min(500, fade));
            idleColor = colorCode(idleColor, "0");
            pressedColor = colorCode(pressedColor, "f");
            textColor = colorCode(textColor, "f");
            pressedTextColor = colorCode(pressedTextColor, "0");
            borderColor = colorCode(borderColor, "7");
        }
    }

    /** A color code (one of 0-9, a-f), or {@code fallback} for anything else. */
    static String colorCode(String c, String fallback) {
        if (c == null || c.length() != 1 || "0123456789abcdef".indexOf(c.charAt(0)) < 0) {
            return fallback;
        }
        return c;
    }

    /** The Stein logo, an element of its own on the grid. Off by default (the Loader's rule). */
    public static final class Logo extends Placement {
        /** The logo's opacity, in percent. */
        public int opacity = 100;

        public Logo() {
            resetPosition();
            showInChat = true;
            enabled = false;
        }

        @Override
        void resetPosition() {
            anchorX = 2;
            anchorY = 0;
            x = -2;
            y = 2;
            scale = 1.0F;
        }

        @Override
        Placement fresh() {
            return new Logo();
        }
    }

    /**
     * The custom crosshair, drawn in place of the game's (see {@link CrosshairDrawer}). Off by
     * default; once on, every option starts at what the game does (white, inverting what is behind
     * it like the game's, the game's size and place, shown in third person and under screens).
     *
     * <p>The fields from {@link #shape} on came later: a file without them gets these defaults,
     * which keep the look it had (the drawing).
     */
    public static final class Crosshair {
        public boolean enabled = false;

        /** The painted cells, as {@link CrosshairPattern#encode} writes them. */
        public String pattern = CrosshairPattern.preset(CrosshairPattern.CROSS, 15).encode();

        /** ARGB; the alpha is the opacity. */
        public int color = 0xFFFFFFFF;

        /** An edge around the painted cells, {@link #outlineWidth} cells wide. */
        public boolean outline = false;

        public int outlineColor = 0xFF000000;

        /** Inverts what is behind, as the game's crosshair does. */
        public boolean invert = true;

        /** Screen pixels per cell; 0 follows the interface scale (one GUI pixel per cell). */
        public int scale = 0;

        public boolean hideThirdPerson = false;

        /** Hidden while any screen is open (the game keeps its crosshair under the screens). */
        public boolean hideInScreens = false;

        /** Saved patterns, in the same format as {@link #pattern}. */
        public List<String> favorites = new ArrayList<>();

        /** The editor's mirrors: what is painted on one side is painted on the other too. */
        public boolean mirrorX = true;

        public boolean mirrorY = true;

        /** One of the {@link CrosshairShape} kinds; the drawing ({@link #pattern}) by default. */
        public int shape = CrosshairShape.DRAWING;

        /** The length of the left and right arms, in cells. */
        public int armLengthX = 4;

        /** The length of the top and bottom arms, in cells. */
        public int armLengthY = 4;

        /** How thick the left and right arms are, in cells. */
        public int thicknessX = 1;

        /** How thick the top and bottom arms are, in cells. */
        public int thicknessY = 1;

        /** The empty cells between the middle and the left and right arms. */
        public int gapX = 0;

        /** The empty cells between the middle and the top and bottom arms. */
        public int gapY = 0;

        /** Degrees, clockwise. */
        public int rotation = 0;

        /** A dot in the middle, on top of the shape. */
        public boolean dot = false;

        /** The dot's side, in cells. */
        public int dotSize = 1;

        /** The dot's color code (0-9, a-f); empty = the crosshair's. */
        public String dotColor = "";

        /** The outline's width, in cells. */
        public int outlineWidth = 1;

        /** Everything's opacity, in percent, on top of each color's own. */
        public int opacity = 100;

        /** Another color while aiming at a player, an ally, a mob or a block. */
        public boolean colorByTarget = false;

        /** The color codes for each target; empty = the crosshair's. */
        public String colorPlayer = "c";

        public String colorAlly = "a";
        public String colorMob = "6";
        public String colorBlock = "";

        /** The arms open while moving, in the air and when swinging (only the drawing moves). */
        public boolean dynamic = false;

        /** How far the arms open at most, in cells. */
        public int spread = 3;

        /** Hidden while holding a bow. */
        public boolean hideWithBow = false;

        /** The player's named looks ({@link CrosshairProfiles}). */
        public List<Profile> profiles = new ArrayList<>();

        /** A saved look: a name and the look's fields as JSON. */
        public static final class Profile {
            public String name;
            public String look;
        }

        /** The look (what a profile keeps) back to {@code d}. */
        void restoreLook(Crosshair d) {
            pattern = d.pattern;
            color = d.color;
            invert = d.invert;
            scale = d.scale;
            mirrorX = d.mirrorX;
            mirrorY = d.mirrorY;
            shape = d.shape;
            opacity = d.opacity;
            restoreShape(d);
            restoreColors(d);
        }

        /** The arms, the rotation and the dot back to {@code d}. */
        void restoreShape(Crosshair d) {
            armLengthX = d.armLengthX;
            armLengthY = d.armLengthY;
            thicknessX = d.thicknessX;
            thicknessY = d.thicknessY;
            gapX = d.gapX;
            gapY = d.gapY;
            rotation = d.rotation;
            dot = d.dot;
            dotSize = d.dotSize;
            dotColor = d.dotColor;
        }

        /** The outline and the colors by target back to {@code d}. */
        void restoreColors(Crosshair d) {
            outline = d.outline;
            outlineColor = d.outlineColor;
            outlineWidth = d.outlineWidth;
            colorByTarget = d.colorByTarget;
            colorPlayer = d.colorPlayer;
            colorAlly = d.colorAlly;
            colorMob = d.colorMob;
            colorBlock = d.colorBlock;
        }

        /** When it shows and how it moves back to {@code d}. */
        void restoreBehaviour(Crosshair d) {
            hideThirdPerson = d.hideThirdPerson;
            hideInScreens = d.hideInScreens;
            hideWithBow = d.hideWithBow;
            dynamic = d.dynamic;
            spread = d.spread;
        }

        void repair() {
            pattern = CrosshairPattern.decode(pattern).encode();
            if (favorites == null) {
                favorites = new ArrayList<>();
            }
            favorites.removeIf(f -> f == null || !CrosshairPattern.valid(f));
            while (favorites.size() > CrosshairPattern.MAX_FAVORITES) {
                favorites.remove(favorites.size() - 1);
            }
            if (profiles == null) {
                profiles = new ArrayList<>();
            }
            // A hand-edited file: names kept as saving keeps them, one profile per name.
            Set<String> seen = new HashSet<>();
            profiles.removeIf(
                    p -> {
                        if (p == null || p.name == null || p.look == null) {
                            return true;
                        }
                        p.name = CrosshairProfiles.normalize(p.name);
                        return p.name.isEmpty() || !seen.add(p.name);
                    });
            while (profiles.size() > CrosshairProfiles.MAX) {
                profiles.remove(profiles.size() - 1);
            }
            scale = Math.max(0, Math.min(CrosshairPattern.MAX_SCALE, scale));
            shape = shape >= 0 && shape < CrosshairShape.COUNT ? shape : CrosshairShape.DRAWING;
            armLengthX = clamp(armLengthX, 0, CrosshairShape.MAX_LENGTH);
            armLengthY = clamp(armLengthY, 0, CrosshairShape.MAX_LENGTH);
            thicknessX = clamp(thicknessX, 1, CrosshairShape.MAX_THICKNESS);
            thicknessY = clamp(thicknessY, 1, CrosshairShape.MAX_THICKNESS);
            gapX = clamp(gapX, 0, CrosshairShape.MAX_GAP);
            gapY = clamp(gapY, 0, CrosshairShape.MAX_GAP);
            rotation = ((rotation % 360) + 360) % 360;
            dotSize = clamp(dotSize, 1, CrosshairShape.MAX_DOT);
            outlineWidth = clamp(outlineWidth, 1, CrosshairShape.MAX_OUTLINE);
            opacity = clamp(opacity, 0, 100);
            spread = clamp(spread, 1, CrosshairShape.MAX_SPREAD);
            dotColor = code(dotColor);
            colorPlayer = code(colorPlayer);
            colorAlly = code(colorAlly);
            colorMob = code(colorMob);
            colorBlock = code(colorBlock);
        }

        private static int clamp(int v, int min, int max) {
            return Math.max(min, Math.min(max, v));
        }

        /** A color code (one of 0-9, a-f), or empty for "the crosshair's". */
        private static String code(String c) {
            if (c == null || c.length() != 1 || "0123456789abcdef".indexOf(c.charAt(0)) < 0) {
                return "";
            }
            return c;
        }
    }

    /** A hand-edited file or one from an earlier version: missing fields go back to the default. */
    void repair() {
        if (armor == null) {
            armor = new Armor();
        }
        if (effects == null) {
            effects = new Effects();
        }
        if (direction == null) {
            direction = new Compass();
        }
        if (stats == null) {
            stats = new Stats();
        }
        if (stats.color == null) {
            stats.color = "f";
        }
        stats.cps = Math.max(0, Math.min(2, stats.cps));
        if (cps == null) {
            cps = new Cps();
        }
        cps.repair();
        if (keystrokes == null) {
            keystrokes = new Keystrokes();
        }
        keystrokes.repair();
        if (inventory == null) {
            inventory = new Inventory();
        }
        if (tab == null) {
            tab = new TabConfig();
        }
        tab.repair();
        if (crosshair == null) {
            crosshair = new Crosshair();
        }
        crosshair.repair();
        if (logo == null) {
            logo = new Logo();
        }
        logo.opacity = Math.max(0, Math.min(100, logo.opacity));
        for (Placement p :
                new Placement[] {
                    armor, effects, direction, inventory, stats, cps, keystrokes, logo
                }) {
            if (!(p.scale >= 0.25F && p.scale <= 4.0F)) {
                p.scale = 1.0F;
            }
            p.anchorX = Math.max(0, Math.min(2, p.anchorX));
            p.anchorY = Math.max(0, Math.min(2, p.anchorY));
        }
        if (armor.damageColors == null) {
            armor.damageColors = new Armor().damageColors;
        }
        grid = Math.max(0, Math.min(32, grid));
    }
}
