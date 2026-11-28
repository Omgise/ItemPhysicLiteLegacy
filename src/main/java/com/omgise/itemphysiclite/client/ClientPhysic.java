/*
 * ItemPhysic Lite Legacy
 * Copyright (C) 2026 Omgise
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 */
package com.omgise.itemphysiclite.client;

import net.minecraft.entity.item.EntityItem;

import com.omgise.itemphysiclite.Config;

/**
 * Client-side rotation state for dropped items.
 *
 * <p>
 * The item's own {@code rotationPitch} is used as the tumble angle (it is unused by {@code EntityItem} in 1.7.10),
 * exactly like the original ItemPhysic does, so no per-entity bookkeeping is needed.
 */
public final class ClientPhysic {

    /** Nanotime of the previous frame, refreshed at the end of every render tick. */
    public static long tick;

    /** Per-frame rotation step in degrees, derived from the time the last frame took. */
    public static double rotation;

    private ClientPhysic() {}

    public static void applyRotations(EntityItem item) {
        if (item.worldObj == null || !Config.enabled) {
            return;
        }
        if (item.onGround || item.prevPosY == item.posY) {
            item.rotationPitch = 0.0F;
            return;
        }

        double step = rotation * 2.0D;
        if (item.isInWater()) {
            step *= 0.3D;
        }
        item.rotationPitch += (float) step;
    }

    /**
     * Applies the lite pose (lay flat, entity yaw, tumble) to the current matrix.
     *
     * <p>
     * Used by the custom-renderer path, where the vanilla age-based rotation has already been zeroed by the mixin, so
     * only the flat pose has to be prepended. Mirrors the 2D branch of {@code MixinRenderItem}.
     */
    public static void applyFlatPose(EntityItem item) {
        org.lwjgl.opengl.GL11.glRotatef(90.0F, 1.0F, 0.0F, 0.0F);
        org.lwjgl.opengl.GL11.glRotatef(item.rotationYaw, 0.0F, 0.0F, 1.0F);
        applyRotations(item);
        org.lwjgl.opengl.GL11.glRotatef(item.rotationPitch, 1.0F, 0.0F, 0.0F);
    }
}
