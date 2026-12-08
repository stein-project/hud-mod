/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.hud;

import dev.xavier.stein.loader.api.Entities;
import dev.xavier.stein.loader.api.Game;
import dev.xavier.stein.loader.api.Hud;
import dev.xavier.stein.loader.api.Log;
import dev.xavier.stein.loader.api.ModContext;
import dev.xavier.stein.loader.api.Page;
import dev.xavier.stein.loader.api.Panel;
import dev.xavier.stein.loader.api.Screens;
import dev.xavier.stein.loader.api.SteinMod;
import dev.xavier.stein.loader.api.event.ClientTick;
import dev.xavier.stein.loader.api.event.Events;
import dev.xavier.stein.loader.api.event.GameStarted;
import dev.xavier.stein.loader.api.event.HudDraw;
import dev.xavier.stein.loader.api.event.HudElementDraw;
import dev.xavier.stein.loader.api.event.MouseInput;
import dev.xavier.stein.loader.api.event.PlayerListDraw;
import dev.xavier.stein.loader.api.event.ResourcesReloaded;
import dev.xavier.stein.loader.api.event.SlotChanged;
import dev.xavier.stein.loader.api.event.Subscription;
import dev.xavier.stein.loader.api.event.WindowItems;

import net.minecraft.client.gui.GuiPlayerTabOverlay;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.Scoreboard;

import java.io.File;

/**
 * A customizable HUD on the Stein Loader's HUD grid: armor, effects, compass, performance, CPS,
 * keystrokes and inventory, plus a custom crosshair and our own Tab list. Right Shift opens the
 * grid editor, which belongs to the Loader (the action bar, the boss bar and the scoreboard live
 * there too).
 *
 * <p>Everything listens to the Loader's typed events (registered here, owned by the mod: they stop
 * when it is turned off) and draws with the Render API.
 */
public final class SteinHud implements SteinMod {

    private final ModContext ctx = ModContext.of(this);
    private final Log log = ctx.log();
    HudConfig config = new HudConfig();
    private File configFile;

    /** Counted once here, whatever shows them (the CPS element, the keystrokes, the old line). */
    final Clicks clicks = new Clicks();

    private TabList tabList;
    private TabDiagnostics diagnostics;
    private final CrosshairDrawer crosshair = new CrosshairDrawer(this);

    /**
     * The listeners that leave the game's crosshair out and draw ours: only while the custom
     * crosshair is on, so with it off (the default) the game's HUD parts announce nothing to the
     * HUD and no drawing session is opened for it.
     */
    private Subscription crosshairListener;

    private Subscription crosshairDraw;

    /** The game was about to draw its crosshair this frame and ours goes in its place. */
    private boolean crosshairDue;

    /**
     * Counts the crosshair's changes, so the Panel can tell whether the look is still the one it
     * put.
     */
    int crosshairStamp;

    /** This frame's Tab list request: the screen width (-1 without a request). */
    private int pendingWidth = -1;

    /** This frame's Tab list request: the game's list, its scoreboard and objective. */
    private GuiPlayerTabOverlay pendingOverlay;

    private Scoreboard pendingScoreboard;
    private ScoreObjective pendingObjective;

    /**
     * Changes when the elements' cached texts may be stale: a resource reload (the language, whose
     * names they hold) and once a second (the HUD font can be switched in the Loader's menu, and
     * the widths come from it).
     */
    int textEpoch;

    /**
     * Changes when the inventory may have changed: every tick (the client itself uses up arrows,
     * blocks and food) and on every slot the server sends, which can land between two ticks.
     */
    int inventoryEpoch;

    private int ticks;

    /**
     * {@code -Dsteinhud.debugCrosshairEditorAtSec=N}: opens the crosshair editor N seconds after
     * the game started, once a world is in (a screenshot of the editor with no clicking).
     */
    private static final long DEBUG_EDITOR_AT =
            Long.getLong("steinhud.debugCrosshairEditorAtSec", -1L);

    private final long startNanos = System.nanoTime();
    private boolean debugEditorOpened;

    /**
     * {@code -Dsteinhud.debugCrosshairLooksEverySec=N}: puts the next ready-made crosshair look
     * every N seconds once a world is in (screenshots of every look in one run). While it is set
     * nothing is saved, so the looks it puts never reach the player's file.
     */
    private static final long DEBUG_LOOKS_EVERY =
            Long.getLong("steinhud.debugCrosshairLooksEverySec", -1L);

    private int debugLook = -1;
    private long debugLookAt;

    /**
     * {@code -Dsteinhud.debugPanel=Page@N}: opens the Panel on that page N seconds after the game
     * started, once a world is in (screenshots of the pages with no clicking).
     */
    private static final String DEBUG_PANEL = System.getProperty("steinhud.debugPanel", "");

    private static final int DEBUG_PANEL_AT = DEBUG_PANEL.lastIndexOf('@');

    /** The seconds of {@link #DEBUG_PANEL}, or -1 when it is unset or not a number. */
    private static final long DEBUG_PANEL_SEC = debugPanelSeconds();

    private boolean debugPanelOpened;

    public SteinHud() {
        Events.on(GameStarted.class, e -> start());
        // A new resource pack: the language, whose names the texts hold, may have changed.
        Events.on(ResourcesReloaded.class, e -> textEpoch++);
        Events.on(ClientTick.End.class, e -> tick());
        Events.on(SlotChanged.class, e -> inventoryEpoch++);
        Events.on(WindowItems.class, e -> inventoryEpoch++);
        // Every click the game handled in the world counts for the CPS.
        Events.on(
                MouseInput.Post.class,
                e -> {
                    if (e.down()) {
                        clicks.add(e.button());
                    }
                });
        Events.on(PlayerListDraw.class, this::playerList);
        Events.on(HudDraw.Top.class, e -> drawTabList());
    }

    Log log() {
        return log;
    }

    private void tick() {
        inventoryEpoch++;
        if (++ticks % 20 == 0) {
            textEpoch++;
        }
        finishCpsMove();
        if (DEBUG_EDITOR_AT >= 0
                && !debugEditorOpened
                && Entities.self() != null
                && System.nanoTime() - startNanos >= DEBUG_EDITOR_AT * 1_000_000_000L) {
            debugEditorOpened = true;
            Screens.open(new CrosshairEditor(this, null));
        }
        if (DEBUG_PANEL_SEC >= 0
                && !debugPanelOpened
                && Entities.self() != null
                && System.nanoTime() - startNanos >= DEBUG_PANEL_SEC * 1_000_000_000L) {
            debugPanelOpened = true;
            Panel.open(null, DEBUG_PANEL.substring(0, DEBUG_PANEL_AT));
        }
        if (DEBUG_LOOKS_EVERY > 0 && Entities.self() != null) {
            long now = System.nanoTime();
            if (now >= debugLookAt) {
                debugLookAt = now + DEBUG_LOOKS_EVERY * 1_000_000_000L;
                debugLook = (debugLook + 1) % CrosshairPresets.KEYS.length;
                CrosshairPresets.apply(debugLook, config.crosshair);
                crosshair.invalidate();
                log.info("crosshair look " + CrosshairPresets.KEYS[debugLook]);
            }
        }
    }

    /**
     * The old CPS line of the performance block leaves for good once the CPS element is on: the
     * Loader starts a new element off, so whoever had the line keeps it until they turn the element
     * on in the grid, and from then on only the element shows it.
     */
    private void finishCpsMove() {
        if (configFile != null && config.stats.cps != 0 && Hud.isEnabled(CpsDisplay.ID)) {
            config.stats.cps = 0;
            save();
        }
    }

    private static long debugPanelSeconds() {
        if (DEBUG_PANEL_AT <= 0) {
            return -1;
        }
        try {
            return Long.parseLong(DEBUG_PANEL.substring(DEBUG_PANEL_AT + 1));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void start() {
        configFile = ctx.configFile();
        config = HudConfigFile.load(configFile, log);
        // Each element's place goes to the Loader's grid; what steinhud.json had counts the first
        // time.
        Hud.register(new ArmorStatus(config.armor, this));
        Hud.register(new StatusEffects(config.effects, this));
        Hud.register(new Direction(config.direction, this));
        Hud.register(new StatsBlock(config.stats, this));
        Hud.register(new CpsDisplay(config.cps, this));
        Hud.register(new Keystrokes(config.keystrokes, this));
        Hud.register(new InventoryView(config.inventory, this));
        Hud.register(new SteinLogo(config.logo, this));
        tabList = new TabList(config.tab, log);
        diagnostics = new TabDiagnostics(this);
        applyInventoryEffects();
        syncCrosshairListener();
        log.info("started (" + configFile + ")");
    }

    /** What the HUD set on the game: the Loader takes its elements out, but not this. */
    @Override
    public void onSuspend() {
        Game.setInventoryEffectsHidden(false);
        crosshairDue = false;
        // The game's crosshair comes back by itself: the mod's listeners stop with it.
        crosshair.release();
    }

    @Override
    public void onResume() {
        applyInventoryEffects();
    }

    /** The inventory's effect list goes away when the effects element asks for it. */
    void applyInventoryEffects() {
        Game.setInventoryEffectsHidden(
                Hud.isEnabled("steinhud.effects") && config.effects.hideInventoryList);
    }

    /** The crosshair's settings changed: saved, and its drawing built again. */
    void crosshairChanged() {
        crosshairStamp++;
        crosshair.invalidate();
        syncCrosshairListener();
        save();
    }

    /** Listens to the game's crosshair only while the custom one is on; off, its meshes go. */
    private void syncCrosshairListener() {
        boolean on = config.crosshair.enabled;
        if (on && crosshairListener == null) {
            crosshairListener = Events.on(HudElementDraw.Pre.class, this::crosshair);
            crosshairDraw = Events.on(HudDraw.UnderGrid.class, e -> drawCrosshair());
        } else if (!on && crosshairListener != null) {
            crosshairListener.remove();
            crosshairDraw.remove();
            crosshairListener = null;
            crosshairDraw = null;
            crosshairDue = false;
            crosshair.release();
        }
    }

    CrosshairDrawer crosshair() {
        return crosshair;
    }

    /**
     * The game is about to draw its crosshair: it stays out, and ours is drawn after the game's HUD
     * ({@link #drawCrosshair}), where it always was, over the game's parts and in a drawing session
     * of its own. The game only announces its crosshair where it would show one (not with F3, in
     * spectator only over an entity), so ours follows the same rules.
     */
    private void crosshair(HudElementDraw.Pre e) {
        if (e.element() == HudElementDraw.Element.CROSSHAIR) {
            e.cancel();
            crosshairDue = true;
        }
    }

    /** The custom crosshair in the middle of the screen, when the game left its own out. */
    private void drawCrosshair() {
        if (crosshairDue) {
            crosshairDue = false;
            crosshair.frame();
        }
    }

    void save() {
        if (configFile != null && DEBUG_LOOKS_EVERY <= 0) {
            HudConfigFile.save(config, configFile, log);
        }
        applyInventoryEffects();
    }

    /**
     * The Tab list. <b>Nothing is drawn here</b>: the game draws the list in the middle of the HUD,
     * before the grid's elements, and it ended up beneath them, while the list is what you read
     * while holding Tab and nothing may cover it. So the request is kept and drawn in {@link
     * #drawTabList}, after everything; both ours and the game's are drawn from there (the game's
     * then by us, in the same place, only on top).
     */
    private void playerList(PlayerListDraw e) {
        if (tabList == null) {
            return; // without ours built, the game draws its own as always
        }
        diagnostics.tick(tabList);
        pendingWidth = e.width();
        pendingOverlay = e.overlay();
        pendingScoreboard = e.scoreboard();
        pendingObjective = e.objective();
        e.cancel();
    }

    private void drawTabList() {
        int width = pendingWidth;
        pendingWidth = -1;
        GuiPlayerTabOverlay overlay = pendingOverlay;
        Scoreboard scoreboard = pendingScoreboard;
        ScoreObjective objective = pendingObjective;
        // Only for this frame: the world's scoreboard is not kept after it.
        pendingOverlay = null;
        pendingScoreboard = null;
        pendingObjective = null;
        if (width < 0) {
            return;
        }
        if (config.tab.own && tabList.draw(width, objective != null)) {
            return;
        }
        // "Server", or ours gave up (no connection): the game's, now on top of the grid, with
        // what the game would have drawn it with.
        overlay.renderPlayerlist(width, scoreboard, objective);
    }

    /**
     * The HUD page on the Panel: the crosshair and the Tab list (the rest is per element, on the
     * Screen page).
     */
    @Override
    public void onPage(Page page) {
        page.icon("list");
        new CrosshairPage(this).build(page);
        new TabPage(config.tab, this::save).build(page);
    }

    /** Configure, on the Stein Loader menu: the grid editor, returning to the menu. */
    @Override
    public Object configScreen(Object parent) {
        return Hud.editorScreen(parent);
    }
}
