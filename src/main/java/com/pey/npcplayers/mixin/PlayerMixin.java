package com.pey.npcplayers.mixin;

import com.pey.npcplayers.npc.NpcPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Player.class)
public abstract class PlayerMixin {
	/** Un golpe normal también empuja a un NPC, aunque el servidor sea su autoridad. */
	@Redirect(
			method = "causeExtraKnockback",
			at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/Entity;syncVelocity:Z", ordinal = 0)
	)
	private boolean npcplayers$keepKnockback(Entity target) {
		return target.syncVelocity && !(target instanceof NpcPlayer);
	}
}
