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
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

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

    /** Vanilla's 2D card is drawn {@code 0.0625 + 0.021875} along its local normal. */
    private static final double CARD_OFFSET = 0.0625D + 0.021875D;

    /** Dev switch: log every immortal-drop burst, to check that it is drawn every frame. */
    private static final boolean DEBUG = Boolean.getBoolean("itemphysiclite.debug.immortal");

    @Shadow(remap = false)
    private void drawBurst(EntityItem item, double x, double y, double z, float partialTicks, int color) {}

    @Redirect(
        method = "func_76986_a",
        at = @At(
            value = "INVOKE",
            target = "Lcom/lkust/avaritiaexpanded/client/render/RenderImmortalDrop;drawBurst(Lnet/minecraft/entity/item/EntityItem;DDDFI)V"),
        remap = false)
    private void itemphysiclite$takeOverBurst(RenderImmortalDrop self, EntityItem item, double x, double y, double z,
        float partialTicks, int color) {
        // Reaching here already means the mod's own glow switch is on and its colour resolved to a real colour.
        if (!Config.enabled || !Config.flatImmortalDrops) {
            // Our takeover is off: the mod keeps drawing its own star, exactly as it would without this mod.
            if (item != null) {
                this.drawBurst(item, x, y, z, partialTicks, color);
            }
            return;
        }
        if (item == null) {
            return;
        }

        // The mod's y already contains its own hover (bob + 0.15); the card sits on the entity position instead, so
        // take that from the entity the same way RenderManager interpolates it.
        double entityY = item.lastTickPosY + (item.posY - item.lastTickPosY) * partialTicks;
        double yawRad = Math.toRadians(item.rotationYaw);
        double pitchRad = Math.toRadians(item.rotationPitch);
        double dx = CARD_OFFSET * Math.sin(yawRad);
        double dy = -CARD_OFFSET * Math.cos(yawRad) * Math.cos(pitchRad);
        double dz = -CARD_OFFSET * Math.cos(yawRad) * Math.sin(pitchRad);

        GL11.glPushMatrix();
        // The item renderer drops the model onto the shadow plane (see ClientPhysic#applyFlatPose), so the burst has to
        // follow it down or it would hover half a bubble above the item it belongs to.
        GL11.glTranslated(
            x + dx,
            entityY - ClientPhysic.droppedModelDropBlocks() + dy + Config.immortalBurstHeight,
            z + dz);
        GL11.glRotatef(item.rotationYaw, 0.0F, 1.0F, 0.0F);
        FlatBurst.render(item, color, partialTicks);
        GL11.glPopMatrix();

        if (DEBUG) {
            org.apache.logging.log4j.LogManager.getLogger("ItemPhysicLite/Immortal")
                .info(
                    "IMMORTAL burst id={} age={} color={} y={}",
                    item.getEntityId(),
                    item.age,
                    Integer.toHexString(color),
                    entityY);
        }
    }
}
