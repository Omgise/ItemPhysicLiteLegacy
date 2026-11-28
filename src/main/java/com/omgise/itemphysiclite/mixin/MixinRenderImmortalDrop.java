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
 * Hides Avaritia Expanded's "immortal drop" burst while the lite pose is active.
 *
 * <p>
 * The mod anchors the star at its own {@code y + bob + 0.15} and draws it in a frame that does not follow the flat
 * card, so it can never be made to sit on the item from the outside. Rather than showing a star that is visibly
 * detached, the burst is suppressed; set {@code flatImmortalDrops=false} to get the mod's own burst back.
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
    private void itemphysiclite$hideBurst(RenderImmortalDrop self, EntityItem item, double x, double y, double z,
        float partialTicks, int color) {
        if (!Config.enabled || !Config.flatImmortalDrops) {
            this.drawBurst(item, x, y, z, partialTicks, color);
        }
    }
}
