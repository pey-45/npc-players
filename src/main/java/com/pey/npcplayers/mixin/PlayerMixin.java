package com.pey.npcplayers.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.pey.npcplayers.npc.NpcPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
public abstract class PlayerMixin {
	/**
	 * El empuje que aplica un jugador (p. ej. una estocada) no se anula en un NPC aunque haya velocidad pendiente
	 * de enviar: el servidor es su autoridad y no hay cliente que la reciba.
	 * WrapOperation (no Redirect) para convivir con el Redirect equivalente de Carpet.
	 */
	@WrapOperation(
			method = "causeExtraKnockback",
			at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/Entity;syncVelocity:Z", ordinal = 0)
	)
	private boolean npcplayers$keepKnockback(Entity target, Operation<Boolean> original) {
		return original.call(target) && !(target instanceof NpcPlayer);
	}
}
