package dev.stellarindustries.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.stellarindustries.client.anim.DeathScene;
import dev.stellarindustries.client.anim.FirstStep;
import dev.stellarindustries.client.flight.ShipCamera;
import dev.stellarindustries.client.render.SpaceSky;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ties the camera to the ship as it is drawn, not to the player's entity, which changes worlds on the way. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private Entity entity;
    @Shadow
    private boolean isPanoramicMode;
    @Shadow
    private int matrixPropertiesDirty;
    @Shadow
    @Final
    private Quaternionf rotation;
    @Shadow
    @Final
    private Vector3f forwards;
    @Shadow
    @Final
    private Vector3f up;
    @Shadow
    @Final
    private Vector3f left;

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

    /** The game asks for the angle of view before anything else. */
    @ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
    private float stellar_industries$fov(float fov, float partial) {
        if (isPanoramicMode) {
            return fov;
        }
        ShipCamera.prepare(entity, partial, fov);
        return ShipCamera.shot() == null ? fov : (float) ShipCamera.shot().fov();
    }

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void stellar_industries$ship(float partial, CallbackInfo ci) {
        ShipCamera.Shot shot = ShipCamera.shot();
        if (shot != null) {
            setRotation(shot.yaw(), shot.pitch());
            rotation.set(shot.turn());
            rotation.transform(forwards.set(0, 0, -1));
            rotation.transform(up.set(0, 1, 0));
            rotation.transform(left.set(-1, 0, 0));
            matrixPropertiesDirty |= 3;
            setPosition(shot.at());
            return;
        }
        DeathScene.View scene = entity == Minecraft.getInstance().player ? DeathScene.view(partial) : null;
        if (scene == null && entity == Minecraft.getInstance().player) {
            scene = FirstStep.view(partial);
        }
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
