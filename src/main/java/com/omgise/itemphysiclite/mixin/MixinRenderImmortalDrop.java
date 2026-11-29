/*
 * ItemPhysic Lite Legacy
 * Copyright (C) 2026 Omgise
 * This program is free software: you can redistribute it and/or modify it under the terms of
 * the GNU General Public License as published by the Free Software Foundation, either version 3
 * of the License, or (at your option) any later version.
 */
package com.omgise.itemphysiclite.mixin;

import net.minecraft.entity.item.EntityItem;

import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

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
 * plane at the card's centre instead.
 *
 * <p>
 * The replacement is drawn <b>inside</b> the redirect, i.e. in the same frame and at the same point of the mod's own
 * render, before the card is drawn. An earlier version drew it one frame later, from a head injection, because the
 * colour the mod resolves is only known once its {@code drawBurst} call is reached. That lag made the burst depend on
 * the previous frame's render of the same (or another) drop and it disappeared for stretches at a time; drawing here
 * has no state to carry over. The matrix is identical to the one at the head of the method - the mod does no OpenGL
 * work before this call - so this is purely about getting rid of the cross-frame flag.
 *
 * <p>
 * The target is addressed by name, so the mixin simply never applies when Avaritia Expanded is not installed.
 */
@Mixin(targets = "com.lkust.avaritiaexpanded.client.render.RenderImmortalDrop", remap = false)
public abstract class MixinRenderImmortalDrop {

    /**
     * Clearance between the burst and the plane the card rests on, in blocks.
     *
     * <p>
     * Enough to stay above the block top and above the drop shadow quad (1/64 block) at any depth precision, small
     * enough to be invisible.
     */
    private static final double BURST_LIFT = 0.02D;

    /** Dev switch: log every immortal-drop burst, to check that it is drawn every frame. */
    private static final boolean DEBUG = Boolean.getBoolean("itemphysiclite.debug.immortal");

    @Shadow(remap = false)
    private void drawBurst(EntityItem item, double x, double y, double z, float partialTicks, int color) {}

    @Redirect(
        method = "func_76986_a",
        at = @At(
            value = "INVOKE",
            target = "Lcom/lkust/avaritiaexpanded/client/render/RenderImmortalDrop;drawBurst(Lnet/minecraft/entity/item/EntityItem;DDDFI)V"),
        remap = false)
    private void itemphysiclite$takeOverBurst(RenderImmortalDrop self, EntityItem item, double x, double y, double z,
        float partialTicks, int color) {
        // Reaching here already means the mod's own glow switch is on and its colour resolved to a real colour.
        if (!Config.enabled || !Config.flatImmortalDrops) {
            // Our takeover is off: the mod keeps drawing its own star, exactly as it would without this mod.
            if (item != null) {
                this.drawBurst(item, x, y, z, partialTicks, color);
            }
            return;
        }
        if (item == null) {
            return;
        }

        // All three coordinates are relative to the camera (RenderManager subtracts its own position before calling the
        // renderer), so the y handed over here must not be replaced with the entity's absolute posY: that would put the
        // star a whole camera height below the world.
        //
        // The mod's y is the entity y plus its own hover (bob + 0.15). The card sits on the entity y instead - that is
        // what RenderItem.doRender uses once shouldBob() is off - so take the same 0.15 + bob back off.
        float age = (float) item.age + partialTicks;
        float hover = net.minecraft.util.MathHelper.sin(age / 10.0F + item.hoverStart) * 0.1F + 0.1F;

        GL11.glPushMatrix();
        // The item renderer drops the model onto the shadow plane (see ClientPhysic#applyFlatPose), so the burst has to
        // follow it down or it would hover half a bubble above the item it belongs to.
        //
        // Nothing is added along the card's normal: once the card lies flat that normal is horizontal, and the old
        // -CARD_OFFSET * cos(yaw) term moved the star up or down by up to 0.07 blocks depending on the item's yaw. For
        // half of all yaws that put the whole star below the block top - inside the ground and invisible - which reads
        // as "the glow sometimes does not show up". A small constant lift keeps it above the ground plane and above the
        // drop shadow quad for every yaw.
        GL11.glTranslated(
            x,
            y - hover - 0.15D - ClientPhysic.droppedModelDropBlocks() + BURST_LIFT + Config.immortalBurstHeight,
            z);
        GL11.glRotatef(item.rotationYaw, 0.0F, 1.0F, 0.0F);
        FlatBurst.render(item, color, partialTicks);
        GL11.glPopMatrix();

        if (DEBUG) {
            org.apache.logging.log4j.LogManager.getLogger("ItemPhysicLite/Immortal")
                .info(
                    "IMMORTAL burst id={} age={} color={} y={}",
                    item.getEntityId(),
                    item.age,
                    Integer.toHexString(color),
                    y - hover - 0.15D);
        }
    }
}
