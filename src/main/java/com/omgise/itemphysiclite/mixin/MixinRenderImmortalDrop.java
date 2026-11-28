/*
 * ItemPhysic Lite Legacy
 * Copyright (C) 2026 Omgise
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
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
 * Binds Avaritia Expanded's "immortal drop" burst to the item's own position.
 *
 * <p>
 * {@code RenderImmortalDrop} draws the burst at {@code y + bob + 0.15} (it assumes an upright, bobbing item) and only
 * then calls {@code super.doRender} for the item itself. With the lite pose the item lies flat at the entity position,
 * so the burst is redirected to draw at exactly {@code entityY + immortalBurstHeight} instead - no bobbing, no implicit
 * 0.15 - which keeps it on the item.
 *
 * <p>
 * The target is addressed by name, so the mixin simply never applies when Avaritia Expanded is not installed.
 */
@Mixin(targets = "com.lkust.avaritiaexpanded.client.render.RenderImmortalDrop", remap = false)
public abstract class MixinRenderImmortalDrop {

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
        this.drawBurst(item, x, y + Config.immortalBurstHeight, z, partialTicks, color);
    }
}
