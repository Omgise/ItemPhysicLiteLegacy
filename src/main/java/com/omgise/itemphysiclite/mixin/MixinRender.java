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
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.IItemRenderer;
import net.minecraftforge.client.MinecraftForgeClient;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.omgise.itemphysiclite.Config;
import com.omgise.itemphysiclite.client.TinkersCompat;

/**
 * Drops the drop shadow of items whose mod renderer cannot take part in depth testing.
 *
 * <p>
 * {@code RenderManager} draws the item first and the shadow afterwards, so a correctly placed item hides its own
 * shadow behind its upper face. That only works while the item's depth is in the buffer: Avaritia's
 * {@code CosmicItemRenderer} draws the dropped item through {@code renderItemIntoGUI} with
 * {@code glDisable(GL_DEPTH_TEST)} (its ENTITY branch contains no transform at all, just state changes), so the shadow
 * quad - drawn one 1/64 block above the block top - always passes the depth test and paints a dark blob across the
 * item. Nothing about the item's own pose can fix that, so the shadow is skipped for exactly those items.
 *
 * <p>
 * Tinkers' tools are deliberately <em>not</em> affected: their renderer keeps depth testing on, so they hide the
 * shadow themselves once the model sits slightly above the shadow quad.
 */
@Mixin(Render.class)
public abstract class MixinRender {

    @Inject(method = "renderShadow", at = @At("HEAD"), cancellable = true)
    private void itemphysiclite$noShadowUnderFlatModel(Entity entity, double x, double y, double z, float alpha,
        float partialTicks, CallbackInfo ci) {
        if (!Config.enabled || !(entity instanceof EntityItem)) {
            return;
        }
        EntityItem item = (EntityItem) entity;
        ItemStack stack = item.getEntityItem();
        if (stack == null || !Config.isFlatCustomRenderer(stack) || Config.isRenderedVanilla(stack)) {
            return;
        }
        // Same gate as the pose itself: display items keep everything vanilla, including the shadow.
        if (!(item.prevPosY != item.posY || item.onGround)) {
            return;
        }
        IItemRenderer renderer = MinecraftForgeClient.getItemRenderer(stack, IItemRenderer.ItemRenderType.ENTITY);
        if (renderer == null || TinkersCompat.isFlexibleToolRenderer(renderer)) {
            return;
        }
        ci.cancel();
    }
}
