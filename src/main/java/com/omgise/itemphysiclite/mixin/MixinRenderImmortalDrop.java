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
import com.omgise.itemphysiclite.client.ClientPhysic;

/**
 * Lays Avaritia Expanded's "immortal drop" burst flat together with the item.
 *
 * <p>
 * {@code RenderImmortalDrop} draws a world-space burst around the item and only then calls
 * {@code super.doRender}. This mixin wraps that burst in our flat pose (rotated around the burst's own centre, dropped
 * to the item's position) and pops the matrix again before the item itself is drawn, so the item goes through the
 * normal lite pose while the burst lies in the same plane.
 *
 * <p>
 * The target is addressed by name, so the mixin simply never applies when Avaritia Expanded is not installed.
 */
@Mixin(targets = "com.lkust.avaritiaexpanded.client.render.RenderImmortalDrop", remap = false)
public abstract class MixinRenderImmortalDrop {

    private static final String AVARITIA_EXPANDED_ENTITY = "com.lkust.avaritiaexpanded.entity.EntityImmortalDrop";

    @Unique
    private boolean itemphysiclite$burstPushed;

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
        double burstY = y + bob + 0.15D;

        // The burst translates to (x, burstY, z) itself; undo that, rotate around it, then move the result to the
        // entity's position so the flat burst sits where the flat item is.
        GL11.glPushMatrix();
        GL11.glTranslated(-x, -burstY, -z);
        ClientPhysic.applyFlatPoseStatic(item);
        GL11.glTranslated(x, y, z);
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
            GL11.glPopMatrix();
            this.itemphysiclite$burstPushed = false;
        }
    }
}
