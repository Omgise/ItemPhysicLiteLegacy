/*
 * ItemPhysic Lite Legacy
 * Copyright (C) 2026 Omgise
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 */
package com.omgise.itemphysiclite.client;

import net.minecraft.entity.item.EntityItem;

import org.lwjgl.opengl.GL11;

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

    /**
     * Blocks between the centre of an {@code EntityItem} and the plane its drop shadow is drawn on.
     *
     * <p>
     * {@code EntityItem} sets {@code yOffset} to half of its height, so {@code posY} is the centre of the item and the
     * block top under it - the plane {@code Render#renderShadow} draws on - is 0.125 blocks lower. Anything that is
     * supposed to look like it rests on the ground has to go down by this much, not by zero.
     */
    public static final float SHADOW_DROP_BLOCKS = 0.125F;

    /**
     * Blocks per unit of the card frame.
     *
     * <p>
     * {@code RenderItem.doRender} wraps the 2D card in {@code glScalef(0.5, 0.5, 0.5)} before calling
     * {@code renderDroppedItem}, so every length that method hands to OpenGL is half a block; vanilla's own
     * {@code -0.5} centring offset is 0.25 blocks for exactly that reason.
     */
    public static final float BLOCKS_PER_CARD_UNIT = 0.5F;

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
     * Cancels the lift vanilla gives a dropped 2D card.
     *
     * <p>
     * {@code RenderItem.renderDroppedItem} draws a 0..1 card and then translates by {@code (-0.5, -0.25, ...)}:
     * {@code -0.5} centres the card along its width, while {@code -0.25} only leaves the 0.25 card units (0.125
     * blocks) of "hover" a dropped item has in vanilla. That translate is applied <em>inside</em> the matrix our flat
     * pose has already rotated, so once the card lies down the remaining 0.25 is no longer "up" - it pushes the card
     * sideways, in a direction that follows the item's yaw. The drop shadow stays on the entity, so the shadow ends up
     * under a corner of the card instead of its centre.
     *
     * <p>
     * Taking the same 0.25 away in the same (card) frame cancels it exactly: vanilla's translate and ours are both
     * plain translations there, so they simply add up. This has to be done <em>inside</em> the rotation - solving for
     * the offset outside it and pushing it back in world space cannot work, because the offset would have to be
     * re-rotated every frame and the card centre would only line up for one yaw.
     */
    public static void applyCardCentreOffset() {
        GL11.glTranslatef(0.0F, -0.25F, 0.0F);
    }

    /**
     * How far the card has to be pushed down, in card units, to put its centre on the shadow plane.
     *
     * <p>
     * Emit this <em>before</em> the flat rotations, where the local +Y axis still points at the sky.
     */
    public static float shadowDropCardUnits() {
        return (SHADOW_DROP_BLOCKS + Config.flatCardSink) / BLOCKS_PER_CARD_UNIT;
    }

    /**
     * Same drop, but lifted by 1/64 block - the offset vanilla itself gives the shadow quad - because the
     * fast-graphics card is a single zero-thickness quad and would z-fight with the block top it lies on.
     */
    public static float shadowDropCardUnitsFlatQuad() {
        return (SHADOW_DROP_BLOCKS - 0.015625F + Config.flatCardSink) / BLOCKS_PER_CARD_UNIT;
    }

    /**
     * Applies the lite pose (lay flat, entity yaw, tumble) to the current matrix.
     *
     * <p>
     * Used by the custom-renderer path, where the vanilla age-based rotation has already been zeroed by the mixin, so
     * only the flat pose has to be prepended. Mirrors the 2D branch of {@code MixinRenderItem}, except that a mod's own
     * dropped-item renderer centres its model itself, so neither vanilla's hover lift nor the shadow drop applies.
     */
    public static void applyFlatPose(EntityItem item) {
        GL11.glRotatef(90.0F, 1.0F, 0.0F, 0.0F);
        GL11.glRotatef(item.rotationYaw, 0.0F, 0.0F, 1.0F);
        applyRotations(item);
        GL11.glRotatef(item.rotationPitch, 1.0F, 0.0F, 0.0F);
    }
}
