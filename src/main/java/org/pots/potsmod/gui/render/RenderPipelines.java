package org.pots.potsmod.gui.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import lombok.Generated;
import net.minecraft.resources.Identifier;

public final class RenderPipelines {
   private static final String NAMESPACE = "potsmod";
   public static final RenderPipeline GUI_ROUNDED_RECT = RenderPipeline.builder(new Snippet[0])
      .withLocation(Identifier.fromNamespaceAndPath("potsmod", "pipeline/gui_rounded_rect"))
      .withVertexShader(Identifier.fromNamespaceAndPath("potsmod", "core/gui_shape"))
      .withFragmentShader(Identifier.fromNamespaceAndPath("potsmod", "core/gui_rounded_rect"))
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(DefaultVertexFormat.NEW_ENTITY, Mode.QUADS)
      .build();
   public static final RenderPipeline GUI_ROUTE = RenderPipeline.builder(new Snippet[0])
      .withLocation(Identifier.fromNamespaceAndPath("potsmod", "pipeline/gui_route"))
      .withVertexShader(Identifier.fromNamespaceAndPath("potsmod", "core/gui_route"))
      .withFragmentShader(Identifier.fromNamespaceAndPath("potsmod", "core/gui_route"))
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(DefaultVertexFormat.NEW_ENTITY, Mode.QUADS)
      .build();
   public static final RenderPipeline GUI_PORTAL_OVERLAY = RenderPipeline.builder(new Snippet[0])
      .withLocation(Identifier.fromNamespaceAndPath("potsmod", "pipeline/gui_portal_overlay"))
      .withVertexShader(Identifier.fromNamespaceAndPath("potsmod", "core/gui_shape"))
      .withFragmentShader(Identifier.fromNamespaceAndPath("potsmod", "core/gui_portal_overlay"))
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(DefaultVertexFormat.NEW_ENTITY, Mode.QUADS)
      .build();
   public static final RenderPipeline GUI_PORTAL_CAPTURE = RenderPipeline.builder(new Snippet[0])
      .withLocation(Identifier.fromNamespaceAndPath("potsmod", "pipeline/gui_portal_capture"))
      .withVertexShader(Identifier.fromNamespaceAndPath("potsmod", "core/gui_portal"))
      .withFragmentShader(Identifier.fromNamespaceAndPath("potsmod", "core/gui_portal_capture"))
      .withSampler("Sampler0")
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(DefaultVertexFormat.NEW_ENTITY, Mode.QUADS)
      .build();
   public static final RenderPipeline GUI_INCINERATE_CAPTURE = RenderPipeline.builder(new Snippet[0])
      .withLocation(Identifier.fromNamespaceAndPath("potsmod", "pipeline/gui_incinerate_capture"))
      .withVertexShader(Identifier.fromNamespaceAndPath("potsmod", "core/gui_portal"))
      .withFragmentShader(Identifier.fromNamespaceAndPath("potsmod", "core/gui_incinerate_capture"))
      .withSampler("Sampler0")
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(DefaultVertexFormat.NEW_ENTITY, Mode.QUADS)
      .build();
   public static final RenderPipeline GUI_MUSHROOM_CAPTURE = RenderPipeline.builder(new Snippet[0])
      .withLocation(Identifier.fromNamespaceAndPath("potsmod", "pipeline/gui_mushroom_capture"))
      .withVertexShader(Identifier.fromNamespaceAndPath("potsmod", "core/gui_portal"))
      .withFragmentShader(Identifier.fromNamespaceAndPath("potsmod", "core/gui_mushroom_capture"))
      .withSampler("Sampler0")
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(DefaultVertexFormat.NEW_ENTITY, Mode.QUADS)
      .build();
   public static final RenderPipeline GUI_PORTAL_SNAPSHOT_BLIT = RenderPipeline.builder(new Snippet[0])
      .withLocation(Identifier.fromNamespaceAndPath("potsmod", "pipeline/gui_portal_snapshot_blit"))
      .withVertexShader("core/screenquad")
      .withFragmentShader(Identifier.fromNamespaceAndPath("potsmod", "post/gui_portal_snapshot_blit"))
      .withSampler("InSampler")
      .withBlend(BlendFunction.TRANSLUCENT)
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(DefaultVertexFormat.EMPTY, Mode.TRIANGLES)
      .build();

   @Generated
   private RenderPipelines() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
