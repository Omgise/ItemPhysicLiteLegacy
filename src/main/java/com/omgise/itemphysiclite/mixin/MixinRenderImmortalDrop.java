/*
 * ItemPhysic Lite Legacy
 * Copyright (C) 2026 Omgise
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 */
package com.omgise.itemphysiclite.mixin;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.util.MathHelper;

import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.omgise.itemphysiclite.Config;

/**
 * Keeps Avaritia Expanded's "immortal drop" burst still while the item itself lies flat.
 *
 * <p>
 * {@code RenderImmortalDrop} already draws the burst flat on the ground; the only thing that does not match our pose
 * is the vanilla bobbing it adds to the burst's height, so this mixin cancels exactly that offset around the burst and
 * restores it again before {@code super.doRender} draws the item.
 *
 * <p>
 * The target is addressed by name, so the mixin simply never applies when Avaritia Expanded is not installed.
 */
@Mixin(targets = "com.lkust.avaritiaexpanded.client.render.RenderImmortalDrop", remap = false)
public abstract class MixinRenderImmortalDrop {

    private static final String AVARITIA_EXPANDED_ENTITY = "com.lkust.avaritiaexpanded.entity.EntityImmortalDrop";

    @Unique
    private boolean itemphysiclite$burstPushed;

    @Unique
    private float itemphysiclite$burstBob;

    @Inject(method = "func_76986_a", at = @At("HEAD"), remap = false)
    private void itemphysiclite$pushBurstPose(EntityItem item, double x, double y, double z, float yaw,
        float partialTicks, CallbackInfo ci) {
        this.itemphysiclite$burstPushed = false;
        if (!Config.enabled || !Config.flatImmortalDrops || item == null) {
            return;
        }
        if (!AVARITIA_EXPANDED_ENTITY.equals(
            ((Object) item).getClass()
                .getName())) {
            return;
        }

        float bob = MathHelper.sin(((float) item.age + partialTicks) / 10.0F + item.hoverStart) * 0.1F + 0.1F;

        // Avaritia Expanded draws the burst flat but centred at "y + bob + 0.15" (it assumes an upright, bobbing item).
        // Cancel the bob and the height is configurable, so the star can be aligned with whatever the item model's
        // visual centre is; undo the offset before the item is drawn so nothing else is shifted.
        // Star world Y = y + bob + 0.15 - offset, so this offset puts it at y + immortalBurstHeight.
        float offset = bob + 0.15F - Config.immortalBurstHeight;
        this.itemphysiclite$burstBob = offset;
        GL11.glTranslatef(0.0F, -offset, 0.0F);
        this.itemphysiclite$burstPushed = true;
    }

    @Inject(
        method = "func_76986_a",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/RenderItem;func_76986_a(Lnet/minecraft/entity/item/EntityItem;DDDFF)V",
            shift = At.Shift.BEFORE),
        remap = false)
    private void itemphysiclite$popBurstPose(EntityItem item, double x, double y, double z, float yaw,
        float partialTicks, CallbackInfo ci) {
        if (this.itemphysiclite$burstPushed) {
            GL11.glTranslatef(0.0F, this.itemphysiclite$burstBob, 0.0F);
            this.itemphysiclite$burstPushed = false;
        }
    }
}
