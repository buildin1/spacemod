package dev.stellarindustries.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.stellarindustries.client.anim.DeathScene;
import dev.stellarindustries.client.flight.ShipCamera;
import dev.stellarindustries.client.render.SpaceSky;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ties the camera to the ship as it is drawn, not to the player's entity, which changes worlds on the way. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private boolean detached;
    @Shadow
    private Entity entity;
    @Shadow
    private float xRot;
    @Shadow
    private float yRot;

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Shadow
    protected abstract void move(float forwards, float up, float right);

    @Shadow
    private float getMaxZoom(float distance) {
        throw new AssertionError();
    }

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void stellar_industries$ship(float partial, CallbackInfo ci) {
        ShipCamera.View view = ShipCamera.view(entity, partial, detached);
        if (view != null) {
            setRotation(yRot + view.yaw(), xRot + view.pitch());
            setPosition(view.at());
            if (detached) {
                move(-(view.blocked() ? getMaxZoom(ShipCamera.DISTANCE) : ShipCamera.DISTANCE), 0, 0);
            }
            return;
        }
        DeathScene.View scene = entity == Minecraft.getInstance().player ? DeathScene.view(partial) : null;
        if (scene != null) {
            setRotation(scene.yaw(), scene.pitch());
            setPosition(scene.middle());
            move(-getMaxZoom(scene.distance()), 0, 0);
        }
    }

    @ModifyExpressionValue(method = "update", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F"))
    private float stellar_industries$far(float far) {
        return SpaceSky.farPlane(far);
    }
}
