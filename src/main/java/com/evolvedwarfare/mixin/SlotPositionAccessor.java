package com.evolvedwarfare.mixin;

import net.minecraft.screen.slot.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Para mover un hueco ya creado (los de la barra van a un sitio u otro según la opción "Inventario completo"). */
@Mixin(Slot.class)
public interface SlotPositionAccessor {
	@Mutable
	@Accessor("x")
	void evolvedwarfare$setX(int x);

	@Mutable
	@Accessor("y")
	void evolvedwarfare$setY(int y);
}
