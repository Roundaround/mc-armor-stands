package me.roundaround.armorstands.mixin;

import me.roundaround.armorstands.client.gui.screen.ArmorStandPoseScreen;
import me.roundaround.armorstands.network.PosePart;
import me.roundaround.allay.api.MixinEnv;
import net.minecraft.client.Minecraft;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.decoration.ArmorStand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ArmorStand.class)
@MixinEnv(MixinEnv.Env.CLIENT)
public class ArmorStandClientMixin {
  @Inject(method = "onSyncedDataUpdated(Lnet/minecraft/network/syncher/EntityDataAccessor;)V", at = @At("TAIL"))
  private void notifyPoseScreen(EntityDataAccessor<?> accessor, CallbackInfo info) {
    ArmorStand self = (ArmorStand) (Object) this;
    if (!self.level().isClientSide()) {
      return;
    }

    PosePart part = armorstands$posePart(accessor);
    if (part != null && Minecraft.getInstance().gui.screen() instanceof ArmorStandPoseScreen screen) {
      screen.onArmorStandPoseChanged(self, part);
    }
  }

  @Unique
  private static PosePart armorstands$posePart(EntityDataAccessor<?> accessor) {
    if (accessor.equals(ArmorStand.DATA_HEAD_POSE)) {
      return PosePart.HEAD;
    }
    if (accessor.equals(ArmorStand.DATA_BODY_POSE)) {
      return PosePart.BODY;
    }
    if (accessor.equals(ArmorStand.DATA_LEFT_ARM_POSE)) {
      return PosePart.LEFT_ARM;
    }
    if (accessor.equals(ArmorStand.DATA_RIGHT_ARM_POSE)) {
      return PosePart.RIGHT_ARM;
    }
    if (accessor.equals(ArmorStand.DATA_LEFT_LEG_POSE)) {
      return PosePart.LEFT_LEG;
    }
    if (accessor.equals(ArmorStand.DATA_RIGHT_LEG_POSE)) {
      return PosePart.RIGHT_LEG;
    }
    return null;
  }
}
