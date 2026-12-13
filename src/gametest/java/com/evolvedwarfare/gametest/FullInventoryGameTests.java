package com.evolvedwarfare.gametest;

import com.evolvedwarfare.backpack.Backpacks;
import com.evolvedwarfare.inventory.StackLimit;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.test.GameTest;
import net.minecraft.test.GameTestException;
import net.minecraft.test.TestContext;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * La opción "Inventario completo" (fase 127): con ella un jugador en supervivencia tiene los 36 huecos; al quitarla, lo de
 * los huecos cerrados va a la mochila o al suelo, sin perderse. En su propio lote, porque la opción vale para todos.
 */
public class FullInventoryGameTests implements FabricGameTest {
	private static final Logger LOG = LoggerFactory.getLogger("ew-gametest");

	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new GameTestException(message);
		}
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "fullInventory")
	public void fullInventoryOption(TestContext ctx) {
		int limit = StackLimit.get();
		boolean before = StackLimit.fullInventory();
		try {
			ServerPlayerEntity player = (ServerPlayerEntity) ctx.createMockCreativeServerPlayerInWorld();
			player.changeGameMode(GameMode.SURVIVAL);
			player.getInventory().clear();
			Backpacks.setWorn(player, ItemStack.EMPTY);
			Vec3d at = ctx.getAbsolute(new Vec3d(1.5, 2, 1.5));
			player.refreshPositionAndAngles(at.x, at.y, at.z, 0, 0);

			StackLimit.setFromServer(limit, false);
			boolean limitedOff = Backpacks.limited(player);
			StackLimit.setFromServer(limit, true);
			boolean limitedOn = Backpacks.limited(player);
			int took = 0;
			for (int i = 0; i < 12; i++) {
				took += player.getInventory().insertStack(new ItemStack(i % 2 == 0 ? Items.DIRT : Items.STONE, 64)) ? 1 : 0;
			}
			player.getInventory().setStack(20, new ItemStack(Items.APPLE, 5));
			// la barra de la pantalla del inventario: abajo, como en vanilla, y sin siluetas de armas y herramientas
			var handler = player.playerScreenHandler;
			com.evolvedwarfare.backpack.BackpackSlots.placeHotbar(handler, Backpacks.limited(player));
			var first = handler.slots.get(36);
			boolean vanillaSpot = first.x == 8 && first.y == 142 && handler.slots.get(41).x == 98;
			boolean noIcon = ((com.evolvedwarfare.backpack.BackpackSlots.Role) first).getBackgroundSprite() == null;
			// con la opción, el servidor no reparte nada (solo lo hace con los limitados)
			boolean keptOn = !player.getInventory().getStack(20).isEmpty();
			StackLimit.setFromServer(limit, false);
			int movedOff = Backpacks.tidy(player);
			com.evolvedwarfare.backpack.BackpackSlots.placeHotbar(handler, Backpacks.limited(player));
			boolean limitedSpot = first.x == 35 && first.y == Backpacks.HOTBAR_Y;
			boolean apple20 = player.getInventory().getStack(20).isEmpty();
			LOG.info("[EW-GAMETEST] inventario completo: limitado sin opción {}, con opción {}; cogió {} montones, manzana en el hueco 20 {}, al quitarla salen {}; barra abajo {} sin siluetas {}, y vuelve {}",
					limitedOff, limitedOn, took, keptOn, movedOff, vanillaSpot, noIcon, limitedSpot);
			check(vanillaSpot && noIcon && limitedSpot, "La barra no se coloca bien según la opción");
			check(limitedOff && !limitedOn, "La opción no cambia el inventario");
			check(took == 12 && keptOn, "Con el inventario completo no caben 12 montones");
			check(movedOff > 0 && apple20, "Al quitar la opción no se vacían los huecos cerrados");
		} finally {
			StackLimit.setFromServer(limit, before);
		}
		ctx.complete();
	}
}
