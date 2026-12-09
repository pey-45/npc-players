package com.pey.npcplayers.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.pey.npcplayers.npc.NpcPlayer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
	/** Sin cliente no hay movimiento conocido: usa el movimiento real del NPC. */
	@ModifyExpressionValue(
			method = {"getKnownMovement", "getKnownSpeed"},
			at = @At(
					value = "FIELD",
					target = "Lnet/minecraft/server/level/ServerPlayer;lastKnownClientMovement:Lnet/minecraft/world/phys/Vec3;",
					opcode = Opcodes.GETFIELD
			),
			require = 2
	)
	private Vec3 npcplayers$useServerMovement(Vec3 original) {
		return (Object) this instanceof NpcPlayer npc ? npc.getDeltaMovement() : original;
	}
}
