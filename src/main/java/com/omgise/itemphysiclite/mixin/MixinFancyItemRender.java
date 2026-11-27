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
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.omgise.itemphysiclite.Config;
import com.omgise.itemphysiclite.client.ClientPhysic;

/**
 * Tinkers' Construct compatibility, dropped-tool side.
 *
 * <p>
 * Tools are dropped as {@code tconstruct.tools.entity.FancyEntityItem} and drawn by Tinkers' own copy of
 * {@code RenderItem}, so {@link MixinRenderItem} never sees them. Disabling the bob makes the tool model rest on the
 * ground instead of hovering, and the rotation clock is kept up to date for the flat pose.
 *
 * <p>
 * The mixin is only applied when Tinkers' Construct is present; see {@code ItemPhysicMixinPlugin}.
 */
@Mixin(targets = "tconstruct.tools.model.FancyItemRender", remap = false)
public abstract class MixinFancyItemRender {

    @Inject(method = "shouldBob", at = @At("HEAD"), cancellable = true, remap = false)
    private void itemphysiclite$noBob(CallbackInfoReturnable<Boolean> cir) {
        if (Config.enabled) {
            cir.setReturnValue(Boolean.FALSE);
        }
    }

    @Inject(method = "doRenderItem(Lnet/minecraft/entity/item/EntityItem;DDDFF)V", at = @At("HEAD"), remap = false)
    private void itemphysiclite$clock(EntityItem item, double x, double y, double z, float yaw, float partialTicks,
        CallbackInfo ci) {
        ClientPhysic.rotation = (System.nanoTime() - ClientPhysic.tick) / 2_500_000.0D * Config.rotationSpeed;
    }
}
