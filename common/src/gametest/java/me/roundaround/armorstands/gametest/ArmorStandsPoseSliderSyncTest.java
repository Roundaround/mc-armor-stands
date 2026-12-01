package me.roundaround.armorstands.gametest;

import java.util.List;
import me.roundaround.allay.api.gametest.ClientGameTest;
import me.roundaround.armorstands.client.gui.screen.AbstractArmorStandScreen;
import me.roundaround.armorstands.client.gui.screen.ArmorStandPoseScreen;
import me.roundaround.armorstands.client.gui.widget.AdjustPoseSliderWidget;
import me.roundaround.armorstands.client.network.ClientNetworking;
import me.roundaround.armorstands.network.ScreenType;
import me.roundaround.trove.gametest.ClientTest;
import me.roundaround.trove.gametest.ClientTestContext;
import me.roundaround.trove.gametest.ClientWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Rotations;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ArmorStand;

import static me.roundaround.armorstands.gametest.ArmorStandsServerTestSupport.check;

/**
 * The pose screen's sliders follow pose changes that arrive from the server (another player, an
 * undo, a command) rather than only the ones the sliders themselves make.
 */
@ClientGameTest
public class ArmorStandsPoseSliderSyncTest implements ClientTest {
  @Override
  public void runTest(ClientTestContext context) {
    try (ClientWorld world = context.worldBuilder().creative().stopTime(true).create()) {
      world.fill(new BlockPos(0, 64, 0), new BlockPos(3, 64, 3), "minecraft:smooth_stone");
      world.teleport(0.5, 65.0, 0.5);
      context.waitTicks(2);

      ArmorStand stand = world.summon(EntityTypes.ARMOR_STAND, new BlockPos(2, 65, 0));
      context.waitTicks(2);

      world.lookAt(stand);
      world.useItemOn(stand);
      context.waitForScreen(AbstractArmorStandScreen.class);
      context.runOnClient((mc) -> ClientNetworking.sendRequestScreenPacket(stand, ScreenType.POSE));
      context.waitForScreen(ArmorStandPoseScreen.class);
      context.waitTicks(2);

      world.runOnServer((server) -> {
        ArmorStand serverStand = (ArmorStand) server.overworld().getEntity(stand.getUUID());
        serverStand.setHeadPose(new Rotations(10.0F, 20.0F, 30.0F));
      });
      world.settle();

      // The screen opens on the head, with the pitch, yaw, and roll sliders in that order.
      List<AdjustPoseSliderWidget> sliders = context.widgets(AdjustPoseSliderWidget.class);
      check(sliders.size() == 3, "pose screen has pitch, yaw, and roll sliders");
      String[] expected = {format(10.0F), format(20.0F), format(30.0F)};
      for (int i = 0; i < expected.length; i++) {
        AdjustPoseSliderWidget slider = sliders.get(i);
        String actual = context.computeOnClient((mc) -> slider.getMessage().getString());
        check(actual.contains(expected[i]),
            "slider " + i + " shows the server-set angle " + expected[i] + " (was " + actual + ")");
      }
    }
  }

  private static String format(float angle) {
    return String.format("%.2f", angle);
  }
}
