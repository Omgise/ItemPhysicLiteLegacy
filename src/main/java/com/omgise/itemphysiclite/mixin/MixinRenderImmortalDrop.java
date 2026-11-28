/*
 * ItemPhysic Lite Legacy
 * Copyright (C) 2026 Omgise
 * This program is free software: you can redistribute it and/or modify it under the terms of
 * the GNU General Public License as published by the Free Software Foundation, either version 3 of
 * the License, or (at your option) any later version.
 */
package com.omgise.itemphysiclite.mixin;

import net.minecraft.entity.item.EntityItem;

import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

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
 * plane at the card's centre instead. The custom star is emitted <b>before</b> the item is drawn, while the matrix is
 * still the clean entity frame - drawing it afterwards picks up the transforms the item renderer left behind.
 *
 * <p>
 * The target is addressed by name, so the mixin simply never applies when Avaritia Expanded is not installed.
 */
@Mixin(targets = "com.lkust.avaritiaexpanded.client.render.RenderImmortalDrop", remap = false)
public abstract class MixinRenderImmortalDrop {

    /** Vanilla's 2D card is drawn {@code 0.0625 + 0.021875} along its local normal. */
    private static final double CARD_OFFSET = 0.0625D + 0.021875D;

    /** Colour resolved by the mod on the previous frame (its own resolve runs after this point). */
    @Unique
    private int itemphysiclite$burstColor = 0xFFFFFF;

    /**
     * Whether the mod asked for its burst on the previous frame.
     *
     * <p>
     * The mod skips {@code drawBurst} entirely when its own {@code 02_immortalItemGlow} is off, or when
     * {@code 03_immortalItemGlowColor} resolves to a negative value ("off" instead of a colour). Following that call -
     * rather than only our own {@code flatImmortalDrops} switch - is what makes our replacement star obey the mod's
     * settings instead of glowing over a disabled glow. The redirect for the current frame runs after this injection,
     * so the state used here is one frame old, which is invisible.
     */
    @Unique
    private boolean itemphysiclite$modDrewBurst;

    @Shadow(remap = false)
    private void drawBurst(EntityItem item, double x, double y, double z, float partialTicks, int color) {}

    @Inject(method = "func_76986_a", at = @At("HEAD"), remap = false)
    private void itemphysiclite$flatBurst(EntityItem item, double x, double y, double z, float yaw, float partialTicks,
        CallbackInfo ci) {
        boolean modDrewLastFrame = this.itemphysiclite$modDrewBurst;
        this.itemphysiclite$modDrewBurst = false;
        if (!Config.enabled || !Config.flatImmortalDrops || item == null || !modDrewLastFrame) {
            return;
        }

        double yawRad = Math.toRadians(item.rotationYaw);
        double pitchRad = Math.toRadians(item.rotationPitch);
        double dx = CARD_OFFSET * Math.sin(yawRad);
        double dy = -CARD_OFFSET * Math.cos(yawRad) * Math.cos(pitchRad);
        double dz = -CARD_OFFSET * Math.cos(yawRad) * Math.sin(pitchRad);

        GL11.glPushMatrix();
        // The item renderer drops the model onto the shadow plane (see ClientPhysic#applyFlatPose), so the burst has to
        // follow it down or it would hover half a bubble above the item it belongs to.
        GL11.glTranslated(x + dx, y - ClientPhysic.droppedModelDropBlocks() + dy + Config.immortalBurstHeight, z + dz);
        GL11.glRotatef(item.rotationYaw, 0.0F, 1.0F, 0.0F);
        FlatBurst.render(item, this.itemphysiclite$burstColor, partialTicks);
        GL11.glPopMatrix();
    }

    @Redirect(
        method = "func_76986_a",
        at = @At(
            value = "INVOKE",
            target = "Lcom/lkust/avaritiaexpanded/client/render/RenderImmortalDrop;drawBurst(Lnet/minecraft/entity/item/EntityItem;DDDFI)V"),
        remap = false)
    private void itemphysiclite$takeOverBurst(RenderImmortalDrop self, EntityItem item, double x, double y, double z,
        float partialTicks, int color) {
        // Reaching here already means the mod's own glow switch is on and its colour resolved to a real colour.
        this.itemphysiclite$modDrewBurst = true;
        if (!Config.enabled || !Config.flatImmortalDrops) {
            this.drawBurst(item, x, y, z, partialTicks, color);
            return;
        }
        // Remember the colour the mod resolved for the next frame; its own star is not drawn.
        this.itemphysiclite$burstColor = color;
    }
}
