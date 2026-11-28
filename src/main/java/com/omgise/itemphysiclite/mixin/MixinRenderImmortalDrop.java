/*
 * ItemPhysic Lite Legacy
 * Copyright (C) 2026 Omgise
 * This program is free software: you can redistribute it and/or modify it under the terms of
 * the GNU General Public License as published by the Free Software Foundation, either version 3 of
 * the License, or (at your option) any later version.
 */
package com.omgise.itemphysiclite.mixin;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.util.MathHelper;

import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.lkust.avaritiaexpanded.client.render.RenderImmortalDrop;
import com.omgise.itemphysiclite.Config;

/**
 * Binds Avaritia Expanded's "immortal drop" burst to the item's card, including its tumble.
 *
 * <p>
 * The mod calls {@code drawBurst(item, x, y + bob + 0.15, z, ...)} before drawing the item itself. The redirect below
 * recovers the entity position from that call, moves to the centre of the lite card (entity + the card's thickness
 * along its rotated normal) and rotates the burst by the item's tumble angle so it stays in the card's plane while the
 * item is still spinning. Only the X rotation is applied - rotating by the yaw as well made the large star sweep across
 * the screen.
 *
 * <p>
 * The target is addressed by name, so the mixin simply never applies when Avaritia Expanded is not installed.
 */
@Mixin(targets = "com.lkust.avaritiaexpanded.client.render.RenderImmortalDrop", remap = false)
public abstract class MixinRenderImmortalDrop {

    /** Vanilla's 2D card is drawn {@code 0.0625 + 0.021875} along its local normal. */
    private static final double CARD_OFFSET = 0.0625D + 0.021875D;

    /** The height the mod adds on top of its bobbing when it calls {@code drawBurst}. */
    private static final double MOD_HEIGHT = 0.15D;

    @Shadow(remap = false)
    private void drawBurst(EntityItem item, double x, double y, double z, float partialTicks, int color) {}

    @Redirect(
        method = "func_76986_a",
        at = @At(
            value = "INVOKE",
            target = "Lcom/lkust/avaritiaexpanded/client/render/RenderImmortalDrop;drawBurst(Lnet/minecraft/entity/item/EntityItem;DDDFI)V"),
        remap = false)
    private void itemphysiclite$burstAtItem(RenderImmortalDrop self, EntityItem item, double x, double y, double z,
        float partialTicks, int color) {
        if (!Config.enabled || !Config.flatImmortalDrops) {
            this.drawBurst(item, x, y, z, partialTicks, color);
            return;
        }

        // `y` already contains the mod's own bobbing and its 0.15 lift - recover the entity's render Y from it.
        float bob = MathHelper.sin(((float) item.age + partialTicks) / 10.0F + item.hoverStart) * 0.1F + 0.1F;
        double entityY = y - bob - MOD_HEIGHT;

        double yaw = Math.toRadians(item.rotationYaw);
        double pitch = Math.toRadians(item.rotationPitch);
        double dx = CARD_OFFSET * Math.sin(yaw);
        double dy = -CARD_OFFSET * Math.cos(yaw) * Math.cos(pitch);
        double dz = -CARD_OFFSET * Math.cos(yaw) * Math.sin(pitch);

        GL11.glPushMatrix();
        GL11.glTranslated(x + dx, entityY + dy + Config.immortalBurstHeight, z + dz);
        // Keep the burst in the card's plane while the item is tumbling (the tumble is an X rotation, see the pose).
        GL11.glRotatef(item.rotationPitch, 1.0F, 0.0F, 0.0F);
        this.drawBurst(item, 0.0D, 0.0D, 0.0D, partialTicks, color);
        GL11.glPopMatrix();
    }
}
