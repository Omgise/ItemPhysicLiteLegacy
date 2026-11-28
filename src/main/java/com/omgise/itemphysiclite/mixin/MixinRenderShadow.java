/*
 * ItemPhysic Lite Legacy
 * Copyright (C) 2026 Omgise
 * This program is free software: you can redistribute it and/or modify it under the terms of
 * the GNU General Public License as published by the Free Software Foundation, either version 3
 * of the License, or (at your option) any later version.
 */
package com.omgise.itemphysiclite.mixin;

import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.omgise.itemphysiclite.Config;

/**
 * Skips the drop shadow of items whose flat model cannot be centred on it.
 *
 * <p>
 * Vanilla always draws the shadow at the entity, but a model built around its own pivot (Thaumcraft's wand is modelled
 * from one end) hangs off to one side once it is laid flat, leaving the shadow stuck to the item's tip. Until the model
 * is centred with {@code flatModelCentre}, hiding the shadow looks better than that, and it is per item so every other
 * drop keeps its shadow.
 */
@Mixin(Render.class)
public abstract class MixinRenderShadow {

    @Inject(method = "renderShadow", at = @At("HEAD"), cancellable = true)
    private void itemphysiclite$hideOffsetShadow(Entity entity, double x, double y, double z, float opacity,
        float partialTicks, CallbackInfo ci) {
        if (!Config.enabled || !(entity instanceof EntityItem)) {
            return;
        }
        EntityItem item = (EntityItem) entity;
        if (Config.hidesDropShadow(item.getEntityItem())) {
            ci.cancel();
        }
    }
}
