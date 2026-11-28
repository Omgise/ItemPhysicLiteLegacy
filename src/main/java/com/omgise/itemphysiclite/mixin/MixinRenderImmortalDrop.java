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
 * The mod calls {@code drawBurst(item, x, y + bob + 0.15, z, ...)} and only then draws the item itself at the entity
 * position. The redirect below recovers the entity position from that call (subtracting the same bob the mod added),
 * moves the burst to the centre of the item's flat card (vanilla's card thickness rotated by the item's yaw/pitch) and
 * passes the configured extra height. No guessed constants and no dependence on the mod's own bobbing.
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

        // Same frame the card is drawn in: the card's local normal rotated by the item's yaw and tumble.
        double yaw = Math.toRadians(item.rotationYaw);
        double pitch = Math.toRadians(item.rotationPitch);
        double dx = CARD_OFFSET * Math.sin(yaw);
        double dy = -CARD_OFFSET * Math.cos(yaw) * Math.cos(pitch);
        double dz = -CARD_OFFSET * Math.cos(yaw) * Math.sin(pitch);

        this.drawBurst(item, x + dx, entityY + dy + Config.immortalBurstHeight, z + dz, partialTicks, color);
    }
}
