/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.hud;

import dev.xavier.stein.loader.api.Entities;
import dev.xavier.stein.loader.api.Targeting;
import dev.xavier.stein.loader.api.helpers.Relation;
import dev.xavier.stein.loader.api.helpers.Relations;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition;

/**
 * What the crosshair reacts to, read once per frame from what the game already knows: what it
 * points at (for the color by target) and how much the player moves (for the opening). Both only
 * change the drawing: nothing here changes aim or play.
 */
final class CrosshairState {

    static final int NOTHING = 0;
    static final int PLAYER = 1;
    static final int ALLY = 2;
    static final int MOB = 3;
    static final int BLOCK = 4;
    static final int COUNT = 5;

    /** The fastest the opening follows the movement, per second. */
    private static final float FOLLOW = 12.0F;

    /** Walking speed that opens halfway, in blocks per tick (sprinting is about 0.28). */
    private static final double WALK = 0.22;

    /** How open the crosshair is, from 0 (closed) to 1. */
    private float amount;

    private long last;

    /** What the crosshair points at now. */
    int target() {
        Object e = Targeting.pointedEntity();
        if (e != null) {
            if (!Entities.isPlayer(e)) {
                return MOB;
            }
            // Your group (team or clan, as the Loader reads it) counts as an ally, as on every
            // other "on your side" check. How the group is told from the name tags is the
            // Loader's rule: a tag that is not a clan (a rank) is the Loader's to leave out.
            Relation r = Relations.of(e);
            return r == Relation.ALLY || r == Relation.GROUP ? ALLY : PLAYER;
        }
        MovingObjectPosition hit = Minecraft.getMinecraft().objectMouseOver;
        return hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK
                ? BLOCK
                : NOTHING;
    }

    /**
     * How many cells the parts move apart now, up to {@code max}: half while walking, all in the
     * air, and a bit while swinging; it eases in and out instead of jumping.
     */
    int open(int max) {
        float want = 0;
        EntityPlayerSP p = Minecraft.getMinecraft().thePlayer;
        if (p != null) {
            double dx = p.posX - p.prevPosX;
            double dz = p.posZ - p.prevPosZ;
            double speed = Math.sqrt(dx * dx + dz * dz);
            want = (float) Math.min(1.0, speed / WALK * 0.5);
            if (!p.onGround && !p.capabilities.isFlying) {
                want = 1.0F;
            }
            if (p.isSwingInProgress) {
                want = Math.max(want, 0.6F);
            }
        }
        long now = System.nanoTime();
        float dt = last == 0 ? 0 : Math.min(0.1F, (now - last) / 1e9F);
        last = now;
        amount += (want - amount) * Math.min(1.0F, dt * FOLLOW);
        return Math.round(amount * max);
    }

    /** The player holds a bow. */
    static boolean holdingBow() {
        EntityPlayerSP p = Minecraft.getMinecraft().thePlayer;
        ItemStack held = p == null ? null : p.getHeldItem();
        return held != null && held.getItem() instanceof ItemBow;
    }
}
