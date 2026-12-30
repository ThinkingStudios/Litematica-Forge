package com.example.ppcompat.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import de.ellpeck.prettypipes.pipe.PipeBlockEntity;
import de.ellpeck.prettypipes.pipe.PipeRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PipeRenderer.class, remap = false)
public class MixinPipeBlockEntityRenderer {

    @Unique
    private int ppcompat$poseDepth = 0;

    @Inject(method = "render", at = @At("HEAD"))
    private void ppcompat$recordPoseDepth(
            PipeBlockEntity tile, float partialTicks, PoseStack matrixStack,
            MultiBufferSource buffer, int combinedLight, int combinedOverlay, CallbackInfo ci) {
        // Track stack depth before Pretty Pipes renders schematic ghost entities
        this.ppcompat$poseDepth = 0;
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void ppcompat$balancePoseStack(
            PipeBlockEntity tile, float partialTicks, PoseStack matrixStack,
            MultiBufferSource buffer, int combinedLight, int combinedOverlay, CallbackInfo ci) {
        // Prevent Litematica's schematic world renderer from crashing if an early return skipped popPose()
        while (!matrixStack.clear() && this.ppcompat$poseDepth > 0) {
            matrixStack.popPose();
            this.ppcompat$poseDepth--;
        }
    }
}
