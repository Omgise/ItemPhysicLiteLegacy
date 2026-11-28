/*
 * ItemPhysic Lite Legacy
 * Copyright (C) 2026 Omgise
 * This program is free software: you can redistribute it and/or modify it under the terms of
 * the GNU General Public License as published by the Free Software Foundation, either version 3 of
 * the License, or (at your option) any later version.
 */
package com.omgise.itemphysiclite.mixin;

import net.minecraft.entity.item.EntityItem;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.lkust.avaritiaexpanded.client.render.RenderImmortalDrop;
import com.omgise.itemphysiclite.Config;

/**
 * Binds Avaritia Expanded's "immortal drop" burst to the position where the lite pose draws the item.
 *
 * <p>
 * {@code RenderImmortalDrop} draws the burst at {@code y + bob + 0.15} (it assumes an upright, bobbing item) and only
 * then calls {@code super.doRender} for the item itself. The redirect below replaces that position with the centre of
 * the item's own card: the entity origin plus the card's thickness offset, rotated by the same flat pose the card gets
 * ({@code rotationYaw} / {@code rotationPitch}). No constants, no bobbing - the star follows the card.
 *
 * <p>
 * The target is addressed by name, so the mixin simply never applies when Avaritia Expanded is not installed.
 */
@Mixin(targets = "com.lkust.avaritiaexpanded.client.render.RenderImmortalDrop", remap = false)
public abstract class MixinRenderImmortalDrop {

    /** Vanilla's 2D card is drawn {@code 0.0625 + 0.021875} along its local normal. */
    private static final double CARD_OFFSET = 0.0625D + 0.021875D;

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

        // The card is drawn in the item's flat pose: rotate (90, X) * (yaw, Z) * (pitch, X) applied to the card's
        // local normal, then move the star by that offset so its centre is the card's centre.
        double yaw = Math.toRadians(item.rotationYaw);
        double pitch = Math.toRadians(item.rotationPitch);
        double dx = CARD_OFFSET * Math.sin(yaw);
        double dy = -CARD_OFFSET * Math.cos(yaw) * Math.cos(pitch);
        double dz = -CARD_OFFSET * Math.cos(yaw) * Math.sin(pitch);

        this.drawBurst(item, x + dx, y + dy + Config.immortalBurstHeight, z + dz, partialTicks, color);
    }
}
