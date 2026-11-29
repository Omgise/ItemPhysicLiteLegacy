/*
 * ItemPhysic Lite Legacy
 * Copyright (C) 2026 Omgise
 * This program is free software: you can redistribute it and/or modify it under the terms of
 * the GNU General Public License as published by the Free Software Foundation, either version 3
 * of the License, or (at your option) any later version.
 */
package com.omgise.itemphysiclite.client;

import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.item.EntityItem;

import org.lwjgl.opengl.GL11;

/**
 * Flat "burst" drawn under a dropped item, used for Avaritia Expanded's immortal drops.
 *
 * <p>
 * The mod's own burst is authored flat in world space and anchored with its own bobbing / height, which cannot be made
 * to follow the lite card. This draws a small, flat star instead: a set of rays plus a soft ring, lying in the card's
 * plane at the card's centre, so it always travels with the item.
 *
 * <p>
 * The colours copy the mod's own star: every ray is a gradient from an almost white, opaque centre to the resolved
 * colour (the rainbow the mod cycles through) with zero alpha at the tip, so the edges fade out instead of ending in a
 * hard line. The rays are long enough to clear a full 16x16 card, since a square sprite would otherwise hide the whole
 * star.
 */
public final class FlatBurst {

    /** Number of rays in the star. Avaritia Expanded's own star is denser; ten reads better at card size. */
    private static final int RAYS = 10;

    /** Alpha of the ray root. The mod draws its centre fully opaque; a little less keeps the item readable. */
    private static final float CENTRE_ALPHA = 1.0F;

    /**
     * Alpha at the tip of a ray. The mod fades its own tips to zero; a little colour left there keeps the star solid.
     */
    private static final float TIP_ALPHA = 0.4F;

    private FlatBurst() {}

    /** Draws one frame of the burst in the current matrix (already at the card centre, card plane). */
    public static void render(EntityItem item, int color, float partialTicks) {
        float time = (float) item.age + partialTicks;
        float grow = Math.min(time / 10.0F, 1.0F);
        float spin = time * 0.06F;
        // The mod's star keeps its brightness; it only grows and spins. A very slow fade after the first seconds keeps
        // old drops from glowing as hard as a fresh one.
        float alpha = CENTRE_ALPHA * (1.0F - 0.25F * Math.min(time / 200.0F, 1.0F));

        float red = ((color >> 16) & 0xFF) / 255.0F;
        float green = ((color >> 8) & 0xFF) / 255.0F;
        float blue = (color & 0xFF) / 255.0F;

        // Own the whole state instead of inheriting it. Another renderer can leave anything behind - a block entity
        // renderer (BiblioCraft's display cases and sword pedestals are the ones reported) is free to leave blending,
        // culling, alpha test or a colour behind, and an inherited state turns the burst invisible for that frame,
        // which reads as "the beam sometimes does not show up". glPushAttrib/glPopAttrib hands everything back.
        GL11.glPushMatrix();
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(false);
        GL11.glShadeModel(GL11.GL_SMOOTH);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);

        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();

        for (int i = 0; i < RAYS; ++i) {
            double angle = spin + i * (Math.PI * 2.0D / RAYS);
            double width = 0.026D + 0.016D * Math.abs(Math.sin(time * 0.2D + i));
            // Long enough that the tip clears a 16x16 card, whose half width is 0.25 blocks.
            double length = (0.55D + 0.25D * Math.abs(Math.cos(time * 0.15D + i * 1.7D))) * grow;
            double inner = 0.06D;

            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            // A thin quad from the centre outwards, lying flat in the XZ plane. White at the root, the resolved colour
            // fading to transparent at the tip - the same gradient the mod's own star uses.
            tessellator.setColorRGBA_F(1.0F, 1.0F, 1.0F, alpha);
            tessellator.addVertex(cos * inner - sin * width * 0.3D, 0.0D, sin * inner + cos * width * 0.3D);
            tessellator.setColorRGBA_F(red, green, blue, alpha * TIP_ALPHA);
            tessellator.addVertex(cos * length - sin * width, 0.0D, sin * length + cos * width);
            tessellator.addVertex(cos * length + sin * width, 0.0D, sin * length - cos * width);
            tessellator.setColorRGBA_F(1.0F, 1.0F, 1.0F, alpha);
            tessellator.addVertex(cos * inner + sin * width * 0.3D, 0.0D, sin * inner - cos * width * 0.3D);
        }

        // Soft ring at the base, fading outwards the same way.
        int ringSegments = 40;
        double ringRadius = 0.20D * grow + 0.02D;
        for (int i = 0; i < ringSegments; ++i) {
            double a0 = i * (Math.PI * 2.0D / ringSegments);
            double a1 = (i + 1) * (Math.PI * 2.0D / ringSegments);
            double r0 = ringRadius;
            double r1 = ringRadius + 0.02D;
            tessellator.setColorRGBA_F(1.0F, 1.0F, 1.0F, alpha * 0.7F);
            tessellator.addVertex(Math.cos(a0) * r0, 0.0D, Math.sin(a0) * r0);
            tessellator.setColorRGBA_F(red, green, blue, alpha * 0.2F);
            tessellator.addVertex(Math.cos(a0) * r1, 0.0D, Math.sin(a0) * r1);
            tessellator.addVertex(Math.cos(a1) * r1, 0.0D, Math.sin(a1) * r1);
            tessellator.setColorRGBA_F(1.0F, 1.0F, 1.0F, alpha * 0.7F);
            tessellator.addVertex(Math.cos(a1) * r0, 0.0D, Math.sin(a1) * r0);
        }

        tessellator.draw();

        GL11.glPopAttrib();
        GL11.glPopMatrix();
    }
}
