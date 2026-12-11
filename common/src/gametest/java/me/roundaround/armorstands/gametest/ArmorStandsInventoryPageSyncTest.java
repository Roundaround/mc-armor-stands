package me.roundaround.armorstands.gametest;

import me.roundaround.allay.api.gametest.ClientGameTest;
import me.roundaround.armorstands.client.gui.screen.AbstractArmorStandScreen;
import me.roundaround.armorstands.client.gui.screen.ArmorStandInventoryScreen;
import me.roundaround.armorstands.client.gui.screen.ArmorStandMoveScreen;
import me.roundaround.armorstands.client.network.ClientNetworking;
import me.roundaround.armorstands.network.ScreenType;
import me.roundaround.armorstands.screen.ArmorStandScreenHandler;
import me.roundaround.trove.event.ClientLifecycle;
import me.roundaround.trove.event.Subscription;
import me.roundaround.trove.gametest.ClientTest;
import me.roundaround.trove.gametest.ClientTestContext;
import me.roundaround.trove.gametest.ClientWorld;
import me.roundaround.trove.gametest.GameTestAssertionException;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static me.roundaround.armorstands.gametest.ArmorStandsServerTestSupport.check;

/**
 * An item that reaches the player's inventory while the editor is on a page without slots shows up
 * once the player switches to the inventory page.
 */
@ClientGameTest
public class ArmorStandsInventoryPageSyncTest implements ClientTest {
  private static final int INVENTORY_SLOT = 9;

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
      context.runOnClient((mc) -> ClientNetworking.sendRequestScreenPacket(stand, ScreenType.MOVE));
      context.waitForScreen(ArmorStandMoveScreen.class);
      world.settle();

      world.runOnServer((server) -> server.getPlayerList()
          .getPlayers()
          .getFirst()
          .getInventory()
          .setItem(INVENTORY_SLOT, new ItemStack(Items.DIAMOND, 5)));
      world.settle();

      switchToInventoryPageWithinOneFrame(context, stand);
      context.waitForScreen(ArmorStandInventoryScreen.class);
      world.settle();

      ItemStack shown = context.computeOnClient((mc) -> {
        ArmorStandInventoryScreen screen = (ArmorStandInventoryScreen) mc.gui.screen();
        for (Slot slot : screen.getMenu().slots) {
          if (slot.container == mc.player.getInventory() && slot.getContainerSlot() == INVENTORY_SLOT) {
            return slot.getItem().copy();
          }
        }
        return ItemStack.EMPTY;
      });
      check(
          shown.is(Items.DIAMOND) && shown.getCount() == 5,
          "inventory page shows the diamonds given on the move page (was " + shown + ")"
      );
    }
  }

  /**
   * Holds one client tick until the server has switched pages, so the client handles the open-screen
   * payload and the new menu's contents in the same frame, as it does outside a test.
   */
  private static void switchToInventoryPageWithinOneFrame(ClientTestContext context, ArmorStand stand) {
    MinecraftServer server = context.computeOnClient(Minecraft::getSingleplayerServer);
    CompletableFuture<Void> switched = new CompletableFuture<>();
    AtomicBoolean fired = new AtomicBoolean();
    Subscription subscription = ClientLifecycle.onTick(() -> {
      if (!fired.compareAndSet(false, true)) {
        return;
      }
      try {
        ClientNetworking.sendRequestScreenPacket(stand, ScreenType.INVENTORY);
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (!server.submit(() -> isOnInventoryPage(server)).get(10, TimeUnit.SECONDS)) {
          if (System.nanoTime() > deadline) {
            throw new GameTestAssertionException("server never switched to the inventory page");
          }
          Thread.sleep(10);
        }
        // let both packets reach the client before it handles either
        Thread.sleep(250);
        switched.complete(null);
      } catch (Throwable t) {
        switched.completeExceptionally(t);
      }
    });
    try {
      switched.get(30, TimeUnit.SECONDS);
    } catch (Exception e) {
      throw new GameTestAssertionException("switching to the inventory page failed: " + e, e);
    } finally {
      subscription.close();
    }
  }

  private static boolean isOnInventoryPage(MinecraftServer server) {
    return server.getPlayerList().getPlayers().getFirst().containerMenu instanceof ArmorStandScreenHandler handler &&
        handler.getScreenType() == ScreenType.INVENTORY;
  }
}
