/*
 * ItemPhysic Lite Legacy
 * Copyright (C) 2026 Omgise
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 */
package com.omgise.itemphysiclite.client;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.util.MathHelper;

import com.omgise.itemphysiclite.Config;

/**
 * Per-entity animation state for the lite renderer.
 *
 * <p>
 * Only the client knows about this; the item entity itself is never modified, which is why the mod works on servers
 * that do not have it installed. {@link EntityItem} has no usable per-item spin field in 1.7.10, so the state lives in
 * a weak map keyed by the entity (entries disappear together with the entity).
 */
public final class ItemAnimation {

    private static final Map<EntityItem, ItemAnimation> ANIMATIONS = new WeakHashMap<EntityItem, ItemAnimation>();

    private float spin;
    private float spinSpeed;
    private float tilt;
    private float tiltSpeed;
    private long lastUpdateNanos;

    private ItemAnimation(EntityItem item) {
        // hoverStart is a random 0..2pi value every item already carries, use it as the initial resting angle.
        // The self test can pin the angle so screenshots are comparable between runs.
        this.spin = Boolean.getBoolean("itemphysiclite.selftest.spin0") ? 0.0F
            : wrap((float) (item.hoverStart * 180.0F / Math.PI));
        this.tilt = 0.0F;
        this.lastUpdateNanos = System.nanoTime();
    }

    public static ItemAnimation get(EntityItem item) {
        ItemAnimation animation = ANIMATIONS.get(item);
        if (animation == null) {
            animation = new ItemAnimation(item);
            ANIMATIONS.put(item, animation);
        }
        return animation;
    }

    public void update(EntityItem item) {
        long now = System.nanoTime();
        float delta = (now - this.lastUpdateNanos) / 1_000_000_000.0F;
        this.lastUpdateNanos = now;

        if (delta <= 0.0F) {
            return;
        }
        if (delta > 0.2F) {
            // A frame hitch (or a paused game) should not make items snap around.
            delta = 0.2F;
        }
        if (Minecraft.getMinecraft()
            .isGamePaused()) {
            return;
        }

        float scale = Config.rotationSpeed;
        if (scale <= 0.0F) {
            this.spinSpeed = 0.0F;
            this.tiltSpeed = 0.0F;
            return;
        }

        double speed = Math
            .sqrt(item.motionX * item.motionX + item.motionY * item.motionY + item.motionZ * item.motionZ);
        float targetSpin;
        float targetTilt;

        if (item.onGround || speed < 0.01D) {
            targetSpin = 0.0F;
            targetTilt = 0.0F;
        } else {
            float energy = (float) Math.min(1.0D, 0.2D + speed * 2.0D);
            targetSpin = (60.0F + 180.0F * energy) * scale;
            targetTilt = (200.0F + 400.0F * energy) * scale;

            if (item.isInWater()) {
                targetSpin *= 0.3F;
                targetTilt *= 0.3F;
            }
            if (isInsideWeb(item)) {
                targetSpin *= 0.1F;
                targetTilt *= 0.1F;
            }
        }

        float blend = Math.min(1.0F, delta * 5.0F);
        this.spinSpeed += (targetSpin - this.spinSpeed) * blend;
        this.tiltSpeed += (targetTilt - this.tiltSpeed) * blend;

        this.spin = wrap(this.spin + this.spinSpeed * delta);
        this.tilt = wrap(this.tilt + this.tiltSpeed * delta);

        if (item.onGround) {
            // Rotate the card back onto the floor instead of snapping, otherwise landings look like a glitch.
            float settle = Math.min(1.0F, delta * 12.0F);
            float deltaToFlat = flatDelta(this.tilt);
            this.tilt = wrap(this.tilt + deltaToFlat * settle);
            if (Math.abs(deltaToFlat) < 0.05F) {
                this.tilt = 0.0F;
            }
        }
    }

    public float getSpin() {
        return this.spin;
    }

    public float getTilt() {
        return this.tilt;
    }

    /** {@code Entity.isInWeb} is protected in 1.7.10, so look at the block the item is sitting in instead. */
    private static boolean isInsideWeb(EntityItem item) {
        if (item.worldObj == null) {
            return false;
        }
        return item.worldObj
            .getBlock(
                MathHelper.floor_double(item.posX),
                MathHelper.floor_double(item.posY),
                MathHelper.floor_double(item.posZ))
            .getMaterial() == Material.web;
    }

    private static float wrap(float angle) {
        float wrapped = angle % 360.0F;
        if (wrapped < 0.0F) {
            wrapped += 360.0F;
        }
        return wrapped;
    }

    /** Signed angle that brings {@code angle} back to the nearest upright (flat) orientation. */
    private static float flatDelta(float angle) {
        float wrapped = wrap(angle);
        if (wrapped > 180.0F) {
            wrapped -= 360.0F;
        }
        return -wrapped;
    }
}
