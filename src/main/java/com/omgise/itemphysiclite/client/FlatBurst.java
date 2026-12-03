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
 * to follow the lite card. This draws a small, flat star instead: a set of rays, a soft ring and a faint core, lying in
 * the card's plane at the card's centre, so it always travels with the item.
 *
 * <p>
 * The colours copy the mod's own star: every ray is a gradient from an almost white, opaque centre to the resolved
 * colour (the rainbow the mod cycles through) with low alpha at the tip, so the edges fade out instead of ending in a
 * hard line. The rays are long enough to clear a full 16x16 card, since a square sprite would otherwise hide the whole
 * star.
 *
 * <p>
 * Each ray gets its own length, width, brightness and a small angular jitter from a hash of its index, so the star does
 * not read as a regular wheel of identical spokes. The hash is deterministic - the same ray keeps its proportions from
 * frame to frame, only breathing slowly - because a per-frame random would shimmer.
 *
 * <p>
 * The colour is normalised to a minimum brightness. The mod's rainbow passes through dark hues, and an additive burst
 * in
 * a dark blue or a near-grey hue disappears against a grey floor, which reads as "the beams blink on and off".
 */
public final class FlatBurst {

    /** Number of rays in the star. */
    private static final int RAYS = 12;

    /** Lowest brightness the resolved colour is lifted to, as the largest of its three channels. */
    private static final float MIN_COLOUR_PEAK = 0.62F;

    /** How far the resolved colour is pulled towards white, so no hue can vanish into the background. */
    private static final float WHITE_MIX = 0.25F;

    /** Alpha of the ray root. The mod draws its centre fully opaque; a little less keeps the item readable. */
    private static final float CENTRE_ALPHA = 1.0F;

    /** Alpha at the tip of a ray. */
    private static final float TIP_ALPHA = 0.35F;

    private FlatBurst() {}

    /** Deterministic 0..1 hash of a ray index, used so each spoke keeps its own proportions. */
    private static float hash(int index, float salt) {
        double value = Math.sin((index + 1) * 12.9898D + salt * 78.233D) * 43758.5453D;
        return (float) (value - Math.floor(value));
    }

    /** Draws one frame of the burst in the current matrix (already at the card centre, card plane). */
    public static void render(EntityItem item, int color, float partialTicks) {
        float time = (float) item.age + partialTicks;
        float grow = Math.min(time / 10.0F, 1.0F);
        float spin = time * 0.045F;
        float fade = 1.0F - 0.25F * Math.min(time / 200.0F, 1.0F);

        float red = ((color >> 16) & 0xFF) / 255.0F;
        float green = ((color >> 8) & 0xFF) / 255.0F;
        float blue = (color & 0xFF) / 255.0F;
        // Lift the peak, then pull a quarter of the way towards white. The rainbow passes through dark blues and
        // greys, and against a grey floor or green grass those hues make an additive star fade into the background -
        // which is what "the beams blink on and off" looks like. Keeping brightness and a little white in the mix
        // guarantees the star stays readable at every point of the cycle.
        float peak = Math.max(red, Math.max(green, blue));
        if (peak > 0.001F && peak < MIN_COLOUR_PEAK) {
            float lift = MIN_COLOUR_PEAK / peak;
            red = Math.min(red * lift, 1.0F);
            green = Math.min(green * lift, 1.0F);
            blue = Math.min(blue * lift, 1.0F);
        }
        red += (1.0F - red) * WHITE_MIX;
        green += (1.0F - green) * WHITE_MIX;
        blue += (1.0F - blue) * WHITE_MIX;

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
            // Uneven spacing, so the star is not a clock face.
            double angle = spin + i * (Math.PI * 2.0D / RAYS)
                + (hash(i, 1.0F) - 0.5D) * 0.45D
                + Math.sin(time * 0.03D + hash(i, 2.0F) * 6.2832D) * 0.06D;
            // A few wide spokes, many thin ones.
            double width = 0.012D + 0.040D * Math.pow(hash(i, 4.0F), 1.6D);
            // Long enough that the tip clears a 16x16 card, whose half width is 0.25 blocks, but spread over a wide
            // range so neighbouring spokes differ visibly.
            double base = 0.38D + 0.55D * hash(i, 3.0F);
            double length = base * (0.88D + 0.12D * Math.sin(time * 0.09D + hash(i, 5.0F) * 6.2832D)) * grow;
            double inner = 0.05D;
            float rayAlpha = CENTRE_ALPHA * fade * (0.72F + 0.28F * hash(i, 6.0F));

            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            // A thin quad from the centre outwards, lying flat in the XZ plane. White at the root, the resolved colour
            // fading towards the tip - the same gradient the mod's own star uses.
            tessellator.setColorRGBA_F(1.0F, 1.0F, 1.0F, rayAlpha);
            tessellator.addVertex(cos * inner - sin * width * 0.25D, 0.0D, sin * inner + cos * width * 0.25D);
            tessellator.setColorRGBA_F(red, green, blue, rayAlpha * TIP_ALPHA);
            tessellator.addVertex(cos * length - sin * width, 0.0D, sin * length + cos * width);
            tessellator.addVertex(cos * length + sin * width, 0.0D, sin * length - cos * width);
            tessellator.setColorRGBA_F(1.0F, 1.0F, 1.0F, rayAlpha);
            tessellator.addVertex(cos * inner + sin * width * 0.25D, 0.0D, sin * inner - cos * width * 0.25D);
        }

        // Faint core, so the spokes read as coming out of one glow instead of a pinwheel skeleton.
        int coreSegments = 24;
        double coreRadius = (0.10D + 0.05D * Math.sin(time * 0.07D)) * grow;
        for (int i = 0; i < coreSegments; ++i) {
            double a0 = i * (Math.PI * 2.0D / coreSegments);
            double a1 = (i + 1) * (Math.PI * 2.0D / coreSegments);
            tessellator.setColorRGBA_F(1.0F, 1.0F, 1.0F, 0.28F * fade);
            tessellator.addVertex(0.0D, 0.0D, 0.0D);
            tessellator.setColorRGBA_F(red, green, blue, 0.0F);
            tessellator.addVertex(Math.cos(a0) * coreRadius, 0.0D, Math.sin(a0) * coreRadius);
            tessellator.addVertex(Math.cos(a1) * coreRadius, 0.0D, Math.sin(a1) * coreRadius);
            tessellator.addVertex(0.0D, 0.0D, 0.0D);
        }

        // Soft ring at the base, fading outwards the same way.
        int ringSegments = 40;
        double ringRadius = 0.20D * grow + 0.02D;
        for (int i = 0; i < ringSegments; ++i) {
            double a0 = i * (Math.PI * 2.0D / ringSegments);
            double a1 = (i + 1) * (Math.PI * 2.0D / ringSegments);
            double r0 = ringRadius;
            double r1 = ringRadius + 0.02D;
            tessellator.setColorRGBA_F(1.0F, 1.0F, 1.0F, 0.7F * fade);
            tessellator.addVertex(Math.cos(a0) * r0, 0.0D, Math.sin(a0) * r0);
            tessellator.setColorRGBA_F(red, green, blue, 0.2F * fade);
            tessellator.addVertex(Math.cos(a0) * r1, 0.0D, Math.sin(a0) * r1);
            tessellator.addVertex(Math.cos(a1) * r1, 0.0D, Math.sin(a1) * r1);
            tessellator.setColorRGBA_F(1.0F, 1.0F, 1.0F, 0.7F * fade);
            tessellator.addVertex(Math.cos(a1) * r0, 0.0D, Math.sin(a1) * r0);
        }

        tessellator.draw();

        GL11.glPopAttrib();
        GL11.glPopMatrix();
    }
}
