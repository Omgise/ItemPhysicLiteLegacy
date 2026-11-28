/*
 * ItemPhysic Lite Legacy
 * Copyright (C) 2026 Omgise
 * This program is free software: you can redistribute it and/or modify it under the terms of
 * the GNU General Public License as published by the Free Software Foundation, either version 3
 * of the License, or (at your option) any later version.
 */
package com.omgise.itemphysiclite.client;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.ForgeHooksClient;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.EXTFramebufferObject;
import org.lwjgl.opengl.GL11;

import com.omgise.itemphysiclite.Config;

/**
 * Finds the visual centre of a dropped item model by drawing it once into an off-screen buffer.
 *
 * <p>
 * Some models are not authored around their pivot: Thaumcraft's wand, for example, is modelled from one end, so once
 * it is laid flat the drop shadow - which is always drawn at the entity - sits at the wand's tip instead of under its
 * middle. Reading that offset out of the model's geometry is not possible: {@code ModelWand.render(ItemStack)}
 * contains five {@code glTranslatef}/{@code glRotatef} calls whose arguments are computed from the stack, so the
 * visible centre is a product of code, not of a static box. The only reliable way to get it is to render the model and
 * look at the pixels.
 *
 * <p>
 * This class does exactly that, once per {@code item + variant}, and caches the result:
 *
 * <ol>
 * <li>bind a small colour+depth framebuffer and clear it to transparent;</li>
 * <li>replace the projection with an orthographic box of {@link #HALF_EXTENT_BLOCKS} blocks in every direction and
 * reset the model-view matrix, so model coordinates map to blocks one to one;</li>
 * <li>call {@code ForgeHooksClient.renderEntityItem} - the same call the real render makes, so the renderer's own
 * scale, translations and rotations are all included - and read the alpha channel back;</li>
 * <li>take the alpha-weighted centroid, which is the point the drop shadow has to move to.</li>
 * </ol>
 *
 * <p>
 * Everything runs inside a {@code glPushAttrib(GL_ALL_ATTRIB_BITS)} / matrix push pair and the previous framebuffer,
 * viewport and texture binding are restored afterwards, so a failed or successful measurement can never leave the
 * world render in a different state.
 *
 * <p>
 * Failure is always silent from the caller's point of view: no framebuffer objects, a render that throws, an empty
 * buffer or a model that does not fit in the measuring frame all leave the key unmeasured, and
 * {@link ClientPhysic#applyFlatPose} falls back to {@code flatModelCentre} / its per-renderer default.
 */
public final class ItemSilhouette {

    private static final Logger LOG = LogManager.getLogger("ItemPhysicLite/Silhouette");

    /** Edge length of the measuring framebuffer, in pixels. */
    private static final int TEXTURE_SIZE = 128;

    /**
     * Half the width of the measuring frame, in blocks.
     *
     * <p>
     * Wand and staff models are well under a block and a half, so three blocks each way leaves room for anything a
     * flat model can be, while one pixel still maps to less than 0.05 blocks. A model that reaches the edge of the
     * frame is rejected instead of measured: its centroid would be biased towards the middle.
     */
    private static final float HALF_EXTENT_BLOCKS = 3.0F;

    /** {@code GL_DEPTH_COMPONENT24}; {@code GL11} of LWJGL 2 has no constant for it. */
    private static final int GL_DEPTH_COMPONENT24 = 33190;

    /** Fewer covered pixels than this are treated as "nothing was drawn", not as a tiny model. */
    private static final int MINIMUM_COVERAGE = 24;

    /** Measured centres in blocks, keyed by {@link #cacheKey(ItemStack)}. */
    private static final Map<String, float[]> CENTRES = new HashMap<String, float[]>();

    /** Keys whose measurement failed; they are not retried (a renderer that throws would throw every frame). */
    private static final Set<String> FAILED = new HashSet<String>();

    /** Reused read-back buffer; the measuring buffer is a fixed size. */
    private static ByteBuffer pixels;

    private static int framebuffer = -1;
    private static int colourTexture = -1;
    private static int depthBuffer = -1;
    private static boolean targetUnavailable;
    private static boolean unavailableLogged;

    /** Set while the measuring draw runs, so the forge hook does not apply the lite pose to it. */
    private static boolean measuring;

    private ItemSilhouette() {}

    /** Whether the current {@code renderEntityItem} call is the measuring one (see {@code MixinForgeHooksClient}). */
    public static boolean isMeasuring() {
        return measuring;
    }

    /**
     * The measured centre of this stack's model, in blocks, in the item's own (card) frame - or {@code null} when it is
     * not known yet or cannot be measured.
     *
     * <p>
     * The first call for a given key performs the measurement; every later call is a map lookup.
     */
    public static float[] centreFor(ItemStack stack, EntityItem entity, RenderBlocks renderBlocks,
        TextureManager engine) {
        if (!Config.autoCentreFlatModels || stack == null
            || stack.getItem() == null
            || entity == null
            || renderBlocks == null
            || engine == null) {
            return null;
        }
        String name = Item.itemRegistry.getNameForObject(stack.getItem());
        if (name == null) {
            return null;
        }
        String key = cacheKey(name, stack);
        float[] centre = CENTRES.get(key);
        if (centre != null) {
            return centre;
        }
        if (FAILED.contains(key)) {
            return null;
        }
        centre = measure(key, stack, entity, renderBlocks, engine);
        if (centre == null) {
            FAILED.add(key);
            LOG.warn(
                "SILHOUETTE {} could not be measured, falling back to the configured centring (or the renderer's "
                    + "own offset)",
                key);
            return null;
        }
        CENTRES.put(key, centre);
        LOG.info("SILHOUETTE {} centre = ({} , {}) blocks", key, centre[0], centre[1]);
        return centre;
    }

    /**
     * Cache key: registry name, item damage and the NBT tag that changes the model's length.
     *
     * <p>
     * The variant part is Thaumcraft's {@code rod} tag: the wand and the staff share one item and one renderer, and
     * the model's length comes from the rod, so each rod has to be measured on its own. Items without that tag (or
     * with no tag at all) simply get one measuring pass.
     */
    private static String cacheKey(String name, ItemStack stack) {
        String variant = stack.hasTagCompound() ? stack.getTagCompound()
            .getString("rod") : "";
        return name + "|" + stack.getItemDamage() + "|" + variant;
    }

    /** Renders the model into the measuring buffer and returns its alpha centroid, or {@code null}. */
    private static float[] measure(String key, ItemStack stack, EntityItem entity, RenderBlocks renderBlocks,
        TextureManager engine) {
        if (!OpenGlHelper.framebufferSupported) {
            logUnavailable("this graphics driver does not support framebuffer objects");
            return null;
        }

        int previousFramebuffer = GL11.glGetInteger(EXTFramebufferObject.GL_FRAMEBUFFER_BINDING_EXT);
        int previousTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        IntBuffer previousViewport = BufferUtils.createIntBuffer(16);
        GL11.glGetInteger(GL11.GL_VIEWPORT, previousViewport);

        float[] centre = null;
        measuring = true;
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        try {
            if (!ensureTarget()) {
                return null;
            }
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glLoadIdentity();
            GL11.glOrtho(-HALF_EXTENT_BLOCKS, HALF_EXTENT_BLOCKS, -HALF_EXTENT_BLOCKS, HALF_EXTENT_BLOCKS, -4.0D, 4.0D);
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glLoadIdentity();

            OpenGlHelper.func_153171_g(EXTFramebufferObject.GL_FRAMEBUFFER_EXT, framebuffer);
            GL11.glViewport(0, 0, TEXTURE_SIZE, TEXTURE_SIZE);
            // A silhouette wants the union of everything the model covers, under the same rules the real draw uses:
            // depth test on (so the visible surface wins), blending off (so alpha is the texture's, not a sum) and
            // culling off (a single-sided model must not vanish when the camera faces its back).
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(true);
            GL11.glColorMask(true, true, true, true);
            GL11.glClearColor(0.0F, 0.0F, 0.0F, 0.0F);
            GL11.glClearDepth(1.0D);
            GL11.glClear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);

            // The same entry point the world render uses, so the renderer's own scale/translate/rotate chain is part
            // of the result. Zero rotation and zero bob: the pose is applied by the caller and must not tilt the
            // silhouette being measured.
            ForgeHooksClient.renderEntityItem(entity, stack, 0.0F, 0.0F, new Random(1L), engine, renderBlocks, 1);
            centre = readCentroid(key);
        } catch (Throwable t) {
            LOG.warn("SILHOUETTE {} threw while rendering: {}", key, t.toString());
            centre = null;
        } finally {
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            OpenGlHelper.func_153171_g(EXTFramebufferObject.GL_FRAMEBUFFER_EXT, previousFramebuffer);
            GL11.glViewport(
                previousViewport.get(0),
                previousViewport.get(1),
                previousViewport.get(2),
                previousViewport.get(3));
            GL11.glPopAttrib();
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, previousTexture);
            measuring = false;
        }
        return centre;
    }

    /** Reads the buffer back and returns the alpha-weighted centre in blocks. */
    private static float[] readCentroid(String key) {
        if (pixels == null) {
            pixels = BufferUtils.createByteBuffer(TEXTURE_SIZE * TEXTURE_SIZE * 4);
        }
        pixels.clear();
        GL11.glReadPixels(0, 0, TEXTURE_SIZE, TEXTURE_SIZE, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels);

        double weight = 0.0D;
        double weightedX = 0.0D;
        double weightedY = 0.0D;
        int covered = 0;
        boolean touchesEdge = false;
        for (int y = 0; y < TEXTURE_SIZE; ++y) {
            for (int x = 0; x < TEXTURE_SIZE; ++x) {
                int alpha = pixels.get((y * TEXTURE_SIZE + x) * 4 + 3) & 0xFF;
                if (alpha == 0) {
                    continue;
                }
                ++covered;
                if (x == 0 || y == 0 || x == TEXTURE_SIZE - 1 || y == TEXTURE_SIZE - 1) {
                    touchesEdge = true;
                }
                weight += alpha;
                // Pixel centres sit half a pixel inside their index; glReadPixels row 0 is the bottom of the frame.
                weightedX += alpha * (x + 0.5D);
                weightedY += alpha * (y + 0.5D);
            }
        }
        if (covered < MINIMUM_COVERAGE || weight <= 0.0D) {
            LOG.debug("SILHOUETTE {} drew nothing measurable ({} px)", key, covered);
            return null;
        }
        if (touchesEdge) {
            LOG.warn("SILHOUETTE {} reaches the edge of the measuring frame, refusing the measurement", key);
            return null;
        }
        double centreX = weightedX / weight;
        double centreY = weightedY / weight;
        return new float[] { (float) (HALF_EXTENT_BLOCKS * (2.0D * centreX / TEXTURE_SIZE - 1.0D)),
            (float) (HALF_EXTENT_BLOCKS * (2.0D * centreY / TEXTURE_SIZE - 1.0D)) };
    }

    /** Creates the colour+depth framebuffer once; leaves no binding of its own behind. */
    private static boolean ensureTarget() {
        if (framebuffer > 0) {
            return true;
        }
        if (targetUnavailable) {
            return false;
        }
        framebuffer = OpenGlHelper.func_153165_e();
        colourTexture = GL11.glGenTextures();
        depthBuffer = OpenGlHelper.func_153185_f();
        if (framebuffer <= 0 || colourTexture <= 0 || depthBuffer <= 0) {
            targetUnavailable = true;
            logUnavailable("the framebuffer object could not be created");
            return false;
        }

        GL11.glBindTexture(GL11.GL_TEXTURE_2D, colourTexture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_CLAMP);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_CLAMP);
        GL11.glTexImage2D(
            GL11.GL_TEXTURE_2D,
            0,
            GL11.GL_RGBA8,
            TEXTURE_SIZE,
            TEXTURE_SIZE,
            0,
            GL11.GL_RGBA,
            GL11.GL_UNSIGNED_BYTE,
            (ByteBuffer) null);

        OpenGlHelper.func_153171_g(EXTFramebufferObject.GL_FRAMEBUFFER_EXT, framebuffer);
        OpenGlHelper.func_153188_a(
            EXTFramebufferObject.GL_FRAMEBUFFER_EXT,
            EXTFramebufferObject.GL_COLOR_ATTACHMENT0_EXT,
            GL11.GL_TEXTURE_2D,
            colourTexture,
            0);
        OpenGlHelper.func_153176_h(EXTFramebufferObject.GL_RENDERBUFFER_EXT, depthBuffer);
        OpenGlHelper
            .func_153186_a(EXTFramebufferObject.GL_RENDERBUFFER_EXT, GL_DEPTH_COMPONENT24, TEXTURE_SIZE, TEXTURE_SIZE);
        OpenGlHelper.func_153190_b(
            EXTFramebufferObject.GL_FRAMEBUFFER_EXT,
            EXTFramebufferObject.GL_DEPTH_ATTACHMENT_EXT,
            EXTFramebufferObject.GL_RENDERBUFFER_EXT,
            depthBuffer);
        int status = OpenGlHelper.func_153167_i(EXTFramebufferObject.GL_FRAMEBUFFER_EXT);
        OpenGlHelper.func_153171_g(EXTFramebufferObject.GL_FRAMEBUFFER_EXT, 0);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);

        if (status != EXTFramebufferObject.GL_FRAMEBUFFER_COMPLETE_EXT) {
            targetUnavailable = true;
            logUnavailable("the measuring framebuffer is incomplete (status " + status + ")");
            return false;
        }
        return true;
    }

    private static void logUnavailable(String reason) {
        if (!unavailableLogged) {
            unavailableLogged = true;
            LOG.warn("SILHOUETTE off-screen measuring unavailable: {}", reason);
        }
    }
}
