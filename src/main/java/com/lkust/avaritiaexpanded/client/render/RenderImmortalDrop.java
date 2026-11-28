/*
 * Compile-time stub for Avaritia Expanded's RenderImmortalDrop.
 * The mixin needs the target type on the compile classpath (the Mixin annotation processor validates it), but we do
 * not want to redistribute that mod's jar, so this stub is compiled against and excluded from the produced jar (see
 * build.gradle.kts). At runtime the real class from the Avaritia Expanded jar is the one that gets mixed into - and
 * only when that mod is installed, because the mixin is a late mixin gated by the mod list.
 */
package com.lkust.avaritiaexpanded.client.render;

import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.entity.item.EntityItem;

public class RenderImmortalDrop extends RenderItem {

    /** SRG name of {@code RenderItem#doRender} in a production (obfuscated) environment. */
    public void func_76986_a(EntityItem item, double x, double y, double z, float yaw, float partialTicks) {}

    /** Private helper the mixin redirects; only here so the annotation processor can resolve it. */
    private void drawBurst(EntityItem item, double x, double y, double z, float partialTicks, int color) {}
}
