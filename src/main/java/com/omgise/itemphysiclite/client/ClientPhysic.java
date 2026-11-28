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

    /**
     * Vanilla's per-card stacking step, in card units - {@code renderDroppedItem}'s {@code f9 + f10}.
     *
     * <p>
     * This is <em>not</em> the thickness of a card: {@code ItemRenderer.renderItemIn2D} is handed {@code f9} (0.0625)
     * as the thickness, while the stacking step also contains the 0.021875 gap. That mismatch matters below - it means
     * a card is not centred on the card frame, its lowest face sits {@code CARD_STEP_UNITS / 2} deeper.
     */
    private static final float CARD_STEP_UNITS = 0.0625F + 0.021875F;

    /** Thickness of a single card in card units, i.e. the {@code f9} vanilla hands to {@code renderItemIn2D}. */
    private static final float CARD_SHEET_UNITS = 0.0625F;

    private ClientPhysic() {}

    /**
     * Squared speed under which a dropped item counts as resting, in blocks per tick (0.01 blocks/tick).
     *
     * <p>
     * Used instead of "did {@code posY} change since the last tick", because that test lies in two situations that
     * both leave the item spinning forever: entities whose {@code prevPosY} is never maintained (client-side spawned
     * drops, some modded items) always look like they moved, and modded drops that float keep changing {@code posY}
     * while standing still on screen. Reading the entity's own motion is stable in both cases.
     */
    private static final double REST_SPEED_SQUARED = 1.0E-4;

    /** Whether the item is still travelling, and therefore should be tumbling. */
    public static boolean isMoving(EntityItem item) {
        double speedSquared = item.motionX * item.motionX + item.motionY * item.motionY + item.motionZ * item.motionZ;
        return speedSquared > REST_SPEED_SQUARED;
    }

    public static void applyRotations(EntityItem item) {
        if (item.worldObj == null || !Config.enabled) {
            return;
        }
        if (item.onGround || !isMoving(item)) {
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
     * How far the card has to be pushed down, in card units, for the front card to rest on the ground.
     *
     * <p>
     * Emit this <em>before</em> the flat rotations, where the local +Y axis still points at the sky.
     *
     * <p>
     * The target is not "the card's centre on the shadow plane": a card is not symmetric about the card frame (see
     * {@link #CARD_STEP_UNITS}), and dropping it until its centre hits the plane leaves the visible face only ~0.005
     * blocks above the shadow quad, so the shadow - which {@code RenderManager} draws <em>after</em> the item -
     * z-fights
     * all over the card. Resting the lowest face on the block top instead puts the shadow quad strictly inside the
     * card's thickness, where the card's upper face always occludes it.
     */
    public static float shadowDropCardUnits() {
        float blocks = SHADOW_DROP_BLOCKS - BLOCKS_PER_CARD_UNIT * CARD_STEP_UNITS / 2.0F + Config.flatCardSink;
        return blocks / BLOCKS_PER_CARD_UNIT;
    }

    /**
     * Same drop for the fast-graphics path, which draws one zero-thickness quad.
     *
     * <p>
     * A flat quad has no thickness to hide the shadow inside, so keep it a whole card above the block top: that is
     * still under a block, well clear of the shadow quad, and it cannot z-fight with the ground it lies on.
     */
    public static float shadowDropCardUnitsFlatQuad() {
        float blocks = SHADOW_DROP_BLOCKS - BLOCKS_PER_CARD_UNIT * CARD_SHEET_UNITS + Config.flatCardSink;
        return blocks / BLOCKS_PER_CARD_UNIT;
    }

    /**
     * How far a mod-drawn 3D dropped model has to be pushed down to sit where the drop shadow is.
     *
     * <p>
     * Unlike the 2D card, a model is authored around the entity origin and has no known thickness, so there is no
     * "lowest face" to rest on the ground: dropping the model by {@link #SHADOW_DROP_BLOCKS} puts its centre on the
     * shadow plane, which is the same invariant the card path keeps horizontally. Thin tool models end up looking like
     * they lie on the ground.
     *
     * <p>
     * Emit this <em>before</em> the flat rotations, where the local +Y axis still points at the sky.
     */
    public static float droppedModelDropBlocks() {
        return SHADOW_DROP_BLOCKS + Config.flatCardSink;
    }

    /**
     * Applies the lite pose (lay flat, entity yaw, tumble) to the current matrix.
     *
     * <p>
     * Used by the custom-renderer path, where the vanilla age-based rotation has already been zeroed by the mixin, so
     * only the flat pose has to be prepended. Mirrors the 2D branch of {@code MixinRenderItem}, except that a mod's own
     * dropped-item renderer centres its model itself: vanilla's hover lift does not apply, and the shadow drop is the
     * only vertical correction.
     */
    public static void applyFlatPose(EntityItem item) {
        GL11.glTranslatef(0.0F, -droppedModelDropBlocks(), 0.0F);
        GL11.glRotatef(90.0F, 1.0F, 0.0F, 0.0F);
        GL11.glRotatef(item.rotationYaw, 0.0F, 0.0F, 1.0F);
        applyRotations(item);
        GL11.glRotatef(item.rotationPitch, 1.0F, 0.0F, 0.0F);
    }
}
