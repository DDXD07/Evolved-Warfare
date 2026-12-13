package com.evolvedwarfare.gametest;

import com.evolvedwarfare.inventory.StackLimit;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.test.GameTest;
import net.minecraft.test.GameTestException;
import net.minecraft.test.TestContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.GameMode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Los cofres dobles (fase 125): se juntan, se abren de 54, se mueve lo de dentro sin perder ni duplicar, y se guardan. */
public class DoubleChestGameTests implements FabricGameTest {
	private static final Logger LOG = LoggerFactory.getLogger("ew-gametest");

	private static int total(Inventory inv, net.minecraft.item.Item item) {
		int n = 0;
		for (int i = 0; i < inv.size(); i++) {
			if (inv.getStack(i).isOf(item)) {
				n += inv.getStack(i).getCount();
			}
		}
		return n;
	}

	private static void run(TestContext ctx, int limit) {
		int before = StackLimit.get();
		StackLimit.changed(limit);
		try {
			BlockPos a = new BlockPos(1, 1, 1), b = new BlockPos(2, 1, 1);
			for (int x = 0; x < 4; x++) {
				for (int z = 0; z < 4; z++) {
					ctx.setBlockState(x, 0, z, Blocks.STONE);
				}
			}
			// como lo pone un jugador: con el cofre en la mano, clic en el suelo, uno al lado del otro (mirando al norte)
			ServerPlayerEntity placer = (ServerPlayerEntity) ctx.createMockCreativeServerPlayerInWorld();
			placer.changeGameMode(GameMode.SURVIVAL);
			for (BlockPos p : new BlockPos[] {a, b}) {
				BlockPos abs = ctx.getAbsolutePos(p);
				placer.refreshPositionAndAngles(abs.getX() + 0.5, abs.getY(), abs.getZ() + 2.5, 180.0F, 30.0F);
				placer.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, new ItemStack(Items.CHEST));
				net.minecraft.util.hit.BlockHitResult hit = new net.minecraft.util.hit.BlockHitResult(
						net.minecraft.util.math.Vec3d.ofCenter(abs.down()).add(0, 0.5, 0), Direction.UP, abs.down(), false);
				placer.interactionManager.interactBlock(placer, ctx.getWorld(), placer.getMainHandStack(), net.minecraft.util.Hand.MAIN_HAND, hit);
			}
			LOG.info("[EW-GAMETEST] cofres puestos: {} / {}", ctx.getBlockState(a), ctx.getBlockState(b));
			BlockPos absA = ctx.getAbsolutePos(a);
			Inventory inv = ChestBlock.getInventory((ChestBlock) Blocks.CHEST, ctx.getBlockState(a), ctx.getWorld(), absA, true);
			if (inv == null || inv.size() != 54) {
				throw new GameTestException("El cofre doble no se junta: " + (inv == null ? "nada" : inv.size()));
			}
			int big = Math.min(limit, inv.getMaxCountPerStack());
			inv.setStack(0, new ItemStack(Items.COBBLESTONE, Math.min(64, big)));
			inv.setStack(30, new ItemStack(Items.COBBLESTONE, Math.min(64, big)));
			inv.setStack(53, new ItemStack(Items.IRON_INGOT, 10));
			ServerPlayerEntity player = (ServerPlayerEntity) ctx.createMockCreativeServerPlayerInWorld();
			player.changeGameMode(GameMode.SURVIVAL);
			GenericContainerScreenHandler handler = GenericContainerScreenHandler.createGeneric9x6(1, player.getInventory(), inv);
			int start = total(inv, Items.COBBLESTONE) + total(player.getInventory(), Items.COBBLESTONE);
			// mayúsculas + clic en el cofre (al inventario) y otra vez de vuelta
			handler.quickMove(player, 0);
			handler.quickMove(player, 30);
			handler.quickMove(player, 53);
			int mid = total(inv, Items.COBBLESTONE) + total(player.getInventory(), Items.COBBLESTONE);
			for (int s = 54; s < handler.slots.size(); s++) {
				if (handler.slots.get(s).hasStack()) {
					handler.quickMove(player, s);
				}
			}
			int end = total(inv, Items.COBBLESTONE) + total(player.getInventory(), Items.COBBLESTONE);
			int iron = total(inv, Items.IRON_INGOT) + total(player.getInventory(), Items.IRON_INGOT);
			// guardar y cargar las dos mitades
			int saved = 0;
			for (BlockPos p : new BlockPos[] {a, b}) {
				ChestBlockEntity be = (ChestBlockEntity) ctx.getBlockEntity(p);
				NbtCompound nbt = be.createNbtWithIdentifyingData(ctx.getWorld().getRegistryManager());
				ChestBlockEntity copy = new ChestBlockEntity(be.getPos(), be.getCachedState());
				copy.read(nbt, ctx.getWorld().getRegistryManager());
				saved += total(copy, Items.COBBLESTONE);
			}
			LOG.info("[EW-GAMETEST] cofre doble (límite {}): {} huecos, máx {}, piedra {} -> {} -> {}, hierro {}, guardado {}", limit, inv.size(),
					inv.getMaxCountPerStack(), start, mid, end, iron, saved);
			if (inv.getMaxCountPerStack() != StackLimit.inventory(99)) {
				throw new GameTestException("En el cofre doble no cabe lo de la configuración: " + inv.getMaxCountPerStack());
			}
			if (start != mid || mid != end || iron != 10) {
				throw new GameTestException("En el cofre doble se pierde o se duplica: " + start + " -> " + mid + " -> " + end + ", hierro " + iron);
			}
			if (saved != total(inv, Items.COBBLESTONE)) {
				throw new GameTestException("El cofre doble no se guarda igual: " + saved + " de " + total(inv, Items.COBBLESTONE));
			}
		} finally {
			StackLimit.changed(before);
		}
	}

	/**
	 * Todos los cambios del mod a las clases de Minecraft se aplican bien (fase 125): obliga a cargar todas las clases que
	 * tocan. Un cambio que no se puede aplicar no falla al arrancar, sino la primera vez que se usa esa clase (como pasó
	 * con los cofres dobles: el juego se caía al abrir uno).
	 */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "mixin_audit")
	public void allMixinsApply(TestContext ctx) {
		try {
			org.spongepowered.asm.mixin.MixinEnvironment.getCurrentEnvironment().audit();
		} catch (Throwable t) {
			throw new GameTestException("Algún cambio del mod no se aplica: " + t);
		}
		LOG.info("[EW-GAMETEST] mixins: todos aplicados");
		ctx.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "double_chest")
	public void doubleChestWorks(TestContext ctx) {
		run(ctx, StackLimit.STANDARD);
		ctx.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "double_chest_big")
	public void doubleChestWorksWithBigStacks(TestContext ctx) {
		run(ctx, 500);
		ctx.complete();
	}
}
