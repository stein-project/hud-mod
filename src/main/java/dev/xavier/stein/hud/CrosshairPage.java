/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.hud;

import dev.xavier.stein.loader.api.Option;
import dev.xavier.stein.loader.api.Page;
import dev.xavier.stein.loader.api.helpers.Colors;

import net.minecraft.client.gui.GuiScreen;

import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * The crosshair's sections on the HUD page of the Panel. The first one has the switch in its title
 * and the main look (shape, ready-made looks, the drawing editor, size, opacity, color); then the
 * shape's measures, the outline and the colors by target, when it shows and how it moves, and the
 * player's profiles. With the crosshair off only the first title shows: the other sections have
 * nothing visible and the Panel leaves them out.
 */
final class CrosshairPage {

    private final SteinHud mod;

    /** The name typed for the next profile save, and the profile loaded last. */
    private static String profileName = "";

    private static String loadedProfile;

    /** The ready-made look applied last, or -1. */
    private static int lastLook = -1;

    CrosshairPage(SteinHud mod) {
        this.mod = mod;
    }

    private HudConfig.Crosshair c() {
        return mod.config.crosshair;
    }

    private static HudConfig.Crosshair d() {
        return HudConfigFile.defaults().crosshair;
    }

    void build(Page page) {
        main(page);
        shape(page);
        colors(page);
        behaviour(page);
        profiles(page);
    }

    private void main(Page page) {
        BooleanSupplier on = () -> c().enabled;
        page.section(
                T.tr("crosshair.enabled"),
                on,
                v -> {
                    c().enabled = v;
                    mod.crosshairChanged();
                });
        page.option(
                Option.cycle(
                                T.tr("crosshair.shape"),
                                T.all(CrosshairShape.KEYS),
                                () -> c().shape,
                                i -> {
                                    c().shape = i;
                                    mod.crosshairChanged();
                                })
                        .visibleWhen(on));
        page.option(
                Option.action(
                                T.tr("crosshair.look"),
                                () ->
                                        lastLook < 0
                                                ? T.tr("crosshair.look.pick")
                                                : T.tr(CrosshairPresets.KEYS[lastLook]),
                                () -> {
                                    lastLook = (lastLook + 1) % CrosshairPresets.KEYS.length;
                                    CrosshairPresets.apply(lastLook, c());
                                    mod.crosshairChanged();
                                })
                        .describe(T.tr("crosshair.look.desc"))
                        .visibleWhen(on));
        page.option(
                Option.screen(
                                T.tr("crosshair.edit"),
                                parent -> new CrosshairEditor(mod, (GuiScreen) parent))
                        .visibleWhen(
                                () -> on.getAsBoolean() && c().shape == CrosshairShape.DRAWING));
        page.option(
                Option.slider(
                                T.tr("crosshair.scale"),
                                0,
                                CrosshairPattern.MAX_SCALE,
                                1,
                                () -> c().scale,
                                v -> {
                                    c().scale = (int) Math.round(v);
                                    mod.crosshairChanged();
                                },
                                v ->
                                        v < 0.5
                                                ? T.tr("crosshair.scale.gui")
                                                : T.tr("crosshair.scale.px", Math.round(v)))
                        .visibleWhen(on));
        page.option(
                percent(T.tr("crosshair.opacity"), () -> c().opacity, v -> c().opacity = v)
                        .visibleWhen(on));
        page.option(
                argb(T.tr("crosshair.color"), () -> c().color, v -> c().color = v).visibleWhen(on));
        page.option(
                toggle("crosshair.invert", () -> c().invert, v -> c().invert = v)
                        .describe(T.tr("crosshair.invert.desc"))
                        .visibleWhen(on));
        page.option(
                Option.restore(
                                () -> {
                                    // Every option; the switch, the favorites and the profiles
                                    // stay.
                                    c().restoreLook(d());
                                    c().restoreBehaviour(d());
                                    lastLook = -1;
                                    mod.crosshairChanged();
                                })
                        .visibleWhen(on));
    }

    private void shape(Page page) {
        BooleanSupplier arms = () -> c().enabled && hasArms(c().shape);
        // The X uses one length, gap and thickness; the circle one thickness.
        BooleanSupplier twoAxes = () -> arms.getAsBoolean() && c().shape != CrosshairShape.X_SHAPE;
        BooleanSupplier twoThick =
                () -> twoAxes.getAsBoolean() && c().shape != CrosshairShape.CIRCLE;
        BooleanSupplier dotShape = () -> c().shape == CrosshairShape.DOT;
        BooleanSupplier dotOn = () -> c().enabled && (c().dot || dotShape.getAsBoolean());
        page.section(T.tr("crosshair.section.shape"));
        page.option(
                cells(
                                "crosshair.lengthX",
                                0,
                                CrosshairShape.MAX_LENGTH,
                                () -> c().armLengthX,
                                v -> c().armLengthX = v)
                        .describe(T.tr("crosshair.length.desc"))
                        .visibleWhen(arms));
        page.option(
                cells(
                                "crosshair.lengthY",
                                0,
                                CrosshairShape.MAX_LENGTH,
                                () -> c().armLengthY,
                                v -> c().armLengthY = v)
                        .visibleWhen(twoAxes));
        page.option(
                cells(
                                "crosshair.thicknessX",
                                1,
                                CrosshairShape.MAX_THICKNESS,
                                () -> c().thicknessX,
                                v -> c().thicknessX = v)
                        .visibleWhen(arms));
        page.option(
                cells(
                                "crosshair.thicknessY",
                                1,
                                CrosshairShape.MAX_THICKNESS,
                                () -> c().thicknessY,
                                v -> c().thicknessY = v)
                        .visibleWhen(twoThick));
        page.option(
                cells(
                                "crosshair.gapX",
                                0,
                                CrosshairShape.MAX_GAP,
                                () -> c().gapX,
                                v -> c().gapX = v)
                        .visibleWhen(arms));
        page.option(
                cells(
                                "crosshair.gapY",
                                0,
                                CrosshairShape.MAX_GAP,
                                () -> c().gapY,
                                v -> c().gapY = v)
                        .visibleWhen(twoAxes));
        page.option(
                Option.slider(
                                T.tr("crosshair.rotation"),
                                0,
                                355,
                                5,
                                () -> c().rotation,
                                v -> {
                                    c().rotation = (int) Math.round(v);
                                    mod.crosshairChanged();
                                },
                                v -> Math.round(v) + "°")
                        .visibleWhen(() -> c().enabled));
        page.option(
                toggle("crosshair.dot", () -> c().dot, v -> c().dot = v)
                        .visibleWhen(() -> c().enabled && !dotShape.getAsBoolean()));
        page.option(
                cells(
                                "crosshair.dotSize",
                                1,
                                CrosshairShape.MAX_DOT,
                                () -> c().dotSize,
                                v -> c().dotSize = v)
                        .visibleWhen(dotOn));
        page.option(
                code(T.tr("crosshair.dotColor"), () -> c().dotColor, v -> c().dotColor = v)
                        .visibleWhen(dotOn));
        page.option(
                Option.restore(
                                () -> {
                                    c().restoreShape(d());
                                    mod.crosshairChanged();
                                })
                        .visibleWhen(() -> c().enabled));
    }

    private void colors(Page page) {
        BooleanSupplier on = () -> c().enabled;
        BooleanSupplier outline = () -> c().enabled && c().outline;
        BooleanSupplier byTarget = () -> c().enabled && c().colorByTarget;
        page.section(T.tr("crosshair.section.colors"));
        page.option(
                toggle("crosshair.outline", () -> c().outline, v -> c().outline = v)
                        .visibleWhen(on));
        page.option(
                argb(
                                T.tr("crosshair.outlineColor"),
                                () -> c().outlineColor,
                                v -> c().outlineColor = v)
                        .visibleWhen(outline));
        page.option(
                cells(
                                "crosshair.outlineWidth",
                                1,
                                CrosshairShape.MAX_OUTLINE,
                                () -> c().outlineWidth,
                                v -> c().outlineWidth = v)
                        .visibleWhen(outline));
        page.option(
                toggle("crosshair.byTarget", () -> c().colorByTarget, v -> c().colorByTarget = v)
                        .describe(T.tr("crosshair.byTarget.desc"))
                        .visibleWhen(on));
        page.option(
                code(
                                T.tr("crosshair.target.player"),
                                () -> c().colorPlayer,
                                v -> c().colorPlayer = v)
                        .visibleWhen(byTarget));
        page.option(
                code(T.tr("crosshair.target.ally"), () -> c().colorAlly, v -> c().colorAlly = v)
                        .visibleWhen(byTarget));
        page.option(
                code(T.tr("crosshair.target.mob"), () -> c().colorMob, v -> c().colorMob = v)
                        .visibleWhen(byTarget));
        page.option(
                code(T.tr("crosshair.target.block"), () -> c().colorBlock, v -> c().colorBlock = v)
                        .visibleWhen(byTarget));
        page.option(
                Option.restore(
                                () -> {
                                    c().restoreColors(d());
                                    mod.crosshairChanged();
                                })
                        .visibleWhen(on));
    }

    private void behaviour(Page page) {
        BooleanSupplier on = () -> c().enabled;
        BooleanSupplier moves = () -> c().enabled && c().shape != CrosshairShape.DRAWING;
        page.section(T.tr("crosshair.section.behaviour"));
        page.option(
                toggle("crosshair.dynamic", () -> c().dynamic, v -> c().dynamic = v)
                        .describe(T.tr("crosshair.dynamic.desc"))
                        .visibleWhen(moves));
        page.option(
                cells(
                                "crosshair.spread",
                                1,
                                CrosshairShape.MAX_SPREAD,
                                () -> c().spread,
                                v -> c().spread = v)
                        .visibleWhen(() -> moves.getAsBoolean() && c().dynamic));
        page.option(
                toggle(
                                "crosshair.thirdPerson",
                                () -> c().hideThirdPerson,
                                v -> c().hideThirdPerson = v)
                        .visibleWhen(on));
        page.option(
                toggle("crosshair.screens", () -> c().hideInScreens, v -> c().hideInScreens = v)
                        .visibleWhen(on));
        page.option(
                toggle("crosshair.bow", () -> c().hideWithBow, v -> c().hideWithBow = v)
                        .visibleWhen(on));
        page.option(
                Option.restore(
                                () -> {
                                    c().restoreBehaviour(d());
                                    mod.crosshairChanged();
                                })
                        .visibleWhen(on));
    }

    private void profiles(Page page) {
        BooleanSupplier on = () -> c().enabled;
        page.section(T.tr("crosshair.section.profiles"));
        page.option(
                new Option.Text(
                                T.tr("crosshair.profile.name"),
                                T.tr("crosshair.profile.hint"),
                                () -> profileName,
                                v -> profileName = v == null ? "" : v)
                        .visibleWhen(on));
        page.option(
                Option.action(
                                T.tr("crosshair.profile.save"),
                                () -> profileName.trim(),
                                () -> {
                                    if (CrosshairProfiles.save(c(), profileName)) {
                                        loadedProfile = profileName.trim();
                                        mod.crosshairChanged();
                                    }
                                })
                        .describe(T.tr("crosshair.profile.save.desc"))
                        .visibleWhen(on));
        Supplier<List<String>> names =
                () -> c().enabled ? CrosshairProfiles.names(c()) : Collections.<String>emptyList();
        page.items(
                names,
                name -> {
                    if (CrosshairProfiles.load(c(), name)) {
                        loadedProfile = name;
                        profileName = name;
                        mod.crosshairChanged();
                    }
                },
                T.tr("crosshair.profile.empty"),
                false);
        page.option(
                Option.action(
                                T.tr("crosshair.profile.delete"),
                                () -> loadedProfile == null ? "" : loadedProfile,
                                () -> {
                                    if (loadedProfile != null) {
                                        CrosshairProfiles.remove(c(), loadedProfile);
                                        loadedProfile = null;
                                        mod.crosshairChanged();
                                    }
                                })
                        .visibleWhen(
                                () ->
                                        c().enabled
                                                && loadedProfile != null
                                                && CrosshairProfiles.names(c())
                                                        .contains(loadedProfile)));
    }

    /** The shapes with arms, sides or a ring: the measures apply. */
    private static boolean hasArms(int shape) {
        return shape != CrosshairShape.DRAWING && shape != CrosshairShape.DOT;
    }

    private Option toggle(String key, BooleanSupplier get, Consumer<Boolean> set) {
        return Option.toggle(
                T.tr(key),
                get,
                v -> {
                    set.accept(v);
                    mod.crosshairChanged();
                });
    }

    /** A whole number of cells, shown as pixels at the crosshair's size. */
    private Option cells(String key, int min, int max, IntSupplier get, IntConsumer set) {
        return Option.slider(
                T.tr(key),
                min,
                max,
                1,
                get::getAsInt,
                v -> {
                    set.accept((int) Math.round(v));
                    mod.crosshairChanged();
                },
                v -> T.tr("crosshair.scale.px", Math.round(v)));
    }

    private Option percent(String label, IntSupplier get, IntConsumer set) {
        return Option.slider(
                label,
                0,
                100,
                5,
                get::getAsInt,
                v -> {
                    set.accept((int) Math.round(v));
                    mod.crosshairChanged();
                },
                v -> Math.round(v) + "%");
    }

    /**
     * A color kept as ARGB: one of the 16 game colors (the alpha stays), or "Custom" for one mixed
     * in the editor.
     */
    private Option argb(String label, IntSupplier get, IntConsumer set) {
        String[] names = new String[17];
        for (int i = 0; i < 16; i++) {
            String code = String.valueOf(Colors.CODES.charAt(i));
            names[i] = Colors.fmt(code) + Colors.colorName(code);
        }
        names[16] = T.tr("crosshair.color.custom");
        return Option.cycle(
                label,
                names,
                () -> {
                    int rgb = get.getAsInt() & 0xFFFFFF;
                    for (int i = 0; i < 16; i++) {
                        if (Colors.rgb(i) == rgb) {
                            return i;
                        }
                    }
                    return 16;
                },
                i -> {
                    // "Custom" is never chosen, only shown: stepping onto it skips over it.
                    int was = get.getAsInt() & 0xFFFFFF;
                    int j = i < 16 ? i : (was == Colors.rgb(0) ? 15 : 0);
                    set.accept(get.getAsInt() & 0xFF000000 | Colors.rgb(j));
                    mod.crosshairChanged();
                });
    }

    /** A color code, or the first value: the crosshair's own color (empty). */
    private Option code(String label, Supplier<String> get, Consumer<String> set) {
        String[] names = new String[17];
        names[0] = T.tr("crosshair.color.same");
        for (int i = 0; i < 16; i++) {
            String code = String.valueOf(Colors.CODES.charAt(i));
            names[i + 1] = Colors.fmt(code) + Colors.colorName(code);
        }
        return Option.cycle(
                label,
                names,
                () -> {
                    String v = get.get();
                    return v == null || v.isEmpty() ? 0 : Colors.colorIndex(v) + 1;
                },
                i -> {
                    set.accept(i == 0 ? "" : String.valueOf(Colors.CODES.charAt(i - 1)));
                    mod.crosshairChanged();
                });
    }
}
