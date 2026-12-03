/*
 * ItemPhysic Lite Legacy
 * Copyright (C) 2026 Omgise
 * This program is free software: you can redistribute it and/or modify it under the terms of
 * the GNU General Public License as published by the Free Software Foundation, either version 3
 * of the License, or (at your option) any later version.
 */
package com.omgise.itemphysiclite.mixin;

import net.minecraft.entity.item.EntityItem;

import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.lkust.avaritiaexpanded.client.render.RenderImmortalDrop;
import com.omgise.itemphysiclite.Config;
import com.omgise.itemphysiclite.client.ClientPhysic;
import com.omgise.itemphysiclite.client.FlatBurst;

/**
 * Replaces Avaritia Expanded's "immortal drop" burst with a flat one that follows the item.
 *
 * <p>
 * The mod draws a star that is authored flat in world space but anchored at its own {@code bob + 0.15}, so it never
 * matches the lite card. Its {@code drawBurst} is swallowed and {@link FlatBurst} draws a flat star on the card's
 * plane at the card's centre instead.
 *
 * <p>
 * The replacement is drawn <b>inside</b> the redirect, i.e. in the same frame and at the same point of the mod's own
 * render, before the card is drawn. An earlier version drew it one frame later, from a head injection, because the
 * colour the mod resolves is only known once its {@code drawBurst} call is reached. That lag made the burst depend on
 * the previous frame's render of the same (or another) drop and it disappeared for stretches at a time; drawing here
 * has no state to carry over. The matrix is identical to the one at the head of the method - the mod does no OpenGL
 * work before this call - so this is purely about getting rid of the cross-frame flag.
 *
 * <p>
 * The target is addressed by name, so the mixin simply never applies when Avaritia Expanded is not installed.
 */
@Mixin(targets = "com.lkust.avaritiaexpanded.client.render.RenderImmortalDrop", remap = false)
public abstract class MixinRenderImmortalDrop {

    /**
     * Clearance between the burst and the plane the card rests on, in blocks.
     *
     * <p>
     * Enough to stay above the block top and above the drop shadow quad (1/64 block) at any depth precision, small
     * enough to be invisible.
     */
    private static final double BURST_LIFT = 0.02D;

    /**
     * 
     * /** Dev switch: log every immortal-drop burst, to check that it is drawn every frame.
     */
    private static final boolean DEBUG = Boolean.getBoolean("itemphysiclite.debug.immortal");

    /**
     * How long after the mod last asked for its own burst we keep drawing ours, in milliseconds.
     *
     * <p>
     * Long enough to bridge the frames in which Avaritia Expanded decides not to call {@code drawBurst} (its
     * {@code instanceof EntityImmortalDrop} test fails while Avaritia flips the entity class), short enough that
     * turning the mod's glow off still hides the burst almost immediately.
     */
    private static final long CALL_MEMORY_MILLIS = 120L;

    /** Colour the mod resolved on the last frame it drew its own burst. */
    @Unique
    private int itemphysiclite$lastColour = 0xFFFFFF;

    /** Wall clock of that frame. */
    @Unique
    private long itemphysiclite$lastCallMillis;

    @Shadow(remap = false)
    private void drawBurst(EntityItem item, double x, double y, double z, float partialTicks, int color) {}

    /**
     * Draws the flat burst every frame the immortal renderer is used.
     *
     * <p>
     * Drawing from the redirect alone (the previous approach) made the burst vanish for stretches: the mod only calls
     * {@code drawBurst} while its own {@code instanceof EntityImmortalDrop} test passes, and Avaritia converts drops
     * between {@code EntityItem} and its immortal subclass, so that test fails for whole seconds. The redirect is still
     * where the resolved colour and the mod's own glow switch are observed, but the drawing happens here, and only the
     * mod's recent intent gates it.
     */
    @Inject(method = "func_76986_a", at = @At("HEAD"), remap = false)
    private void itemphysiclite$drawBurstEveryFrame(EntityItem item, double x, double y, double z, float yaw,
        float partialTicks, CallbackInfo ci) {
        if (!Config.enabled || !Config.flatImmortalDrops || item == null) {
            return;
        }
        if (System.currentTimeMillis() - this.itemphysiclite$lastCallMillis > CALL_MEMORY_MILLIS) {
            return;
        }

        // At the head of the render the y is the plain, camera-relative entity y: the mod's own hover (bob + 0.18) is
        // only added to the argument of its drawBurst call, which happens later in the same method. Nothing has to be
        // taken back off here - subtracting it again pushes the star well below the ground.
        GL11.glPushMatrix();
        // Nothing is added along the card's normal: once the card lies flat that normal is horizontal, and a term along
        // it moved the star up or down by up to 0.07 blocks depending on the item's yaw. A small constant lift keeps it
        // above the ground plane and above the drop shadow quad for every yaw.
        GL11.glTranslated(x, y - ClientPhysic.droppedModelDropBlocks() + BURST_LIFT + Config.immortalBurstHeight, z);
        GL11.glRotatef(item.rotationYaw, 0.0F, 1.0F, 0.0F);
        FlatBurst.render(item, this.itemphysiclite$lastColour, partialTicks);
        GL11.glPopMatrix();

        if (DEBUG) {
            org.apache.logging.log4j.LogManager.getLogger("ItemPhysicLite/Immortal")
                .info(
                    "IMMORTAL id={} age={} colour={}",
                    item.getEntityId(),
                    item.age,
                    Integer.toHexString(this.itemphysiclite$lastColour));
        }
    }

    @Redirect(
        method = "func_76986_a",
        at = @At(
            value = "INVOKE",
            target = "Lcom/lkust/avaritiaexpanded/client/render/RenderImmortalDrop;drawBurst(Lnet/minecraft/entity/item/EntityItem;DDDFI)V"),
        remap = false)
    private void itemphysiclite$takeOverBurst(RenderImmortalDrop self, EntityItem item, double x, double y, double z,
        float partialTicks, int color) {
        // Reaching here means the mod's own glow switch is on and its colour resolved to a real colour.
        this.itemphysiclite$lastColour = color;
        this.itemphysiclite$lastCallMillis = System.currentTimeMillis();
        if (!Config.enabled || !Config.flatImmortalDrops) {
            // Our takeover is off: the mod keeps drawing its own star, exactly as it would without this mod.
            if (item != null) {
                this.drawBurst(item, x, y, z, partialTicks, color);
            }
        }
    }
}
