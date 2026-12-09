package com.pey.npcplayers.mixin;

import com.pey.npcplayers.npc.NpcPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityMixin {
	/** El servidor simula la física de los NPC (como los jugadores falsos de Carpet). */
	@Inject(method = "isLocalInstanceAuthoritative", at = @At("HEAD"), cancellable = true)
	private void npcplayers$isAuthoritative(CallbackInfoReturnable<Boolean> cir) {
		if ((Object) this instanceof NpcPlayer) {
			cir.setReturnValue(!((Entity) (Object) this).level().isClientSide());
		}
	}
}
