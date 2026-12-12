package com.pey.npcplayers.run;

import com.pey.npcplayers.npc.NpcPlayer;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Entradas de un NPC (movimiento, salto, agacharse, correr y rotación) que se aplican antes de su física.
 * También guarda el minado en curso para poder abortarlo al soltar todas las teclas.
 */
public final class NpcInput {
	private final NpcPlayer npc;

	private float forward;
	private float strafe;
	private boolean jumping;
	private boolean sneaking;
	private boolean sprinting;

	private @Nullable BlockPos miningPos;
	private float miningProgress;

	public NpcInput(NpcPlayer npc) {
		this.npc = npc;
	}

	/** Se llama desde NpcPlayer.tick() antes de super.tick(). */
	public void apply() {
		float speed = this.sneaking ? 0.3F : 1.0F;
		this.npc.zza = this.forward * speed;
		this.npc.xxa = this.strafe * speed;
		this.npc.setJumping(this.jumping);
		this.npc.setShiftKeyDown(this.sneaking);
		this.npc.setSprinting(this.sprinting);
	}

	public void look(float yaw, float pitch) {
		this.npc.setYRot(yaw % 360.0F);
		this.npc.setXRot(Mth.clamp(pitch, -90.0F, 90.0F));
	}

	public void lookAt(Vec3 position) {
		this.npc.lookAt(EntityAnchorArgument.Anchor.EYES, position);
	}

	public void setMovement(float forward, float strafe) {
		this.forward = Mth.clamp(forward, -1.0F, 1.0F);
		this.strafe = Mth.clamp(strafe, -1.0F, 1.0F);
	}

	public void setJumping(boolean jumping) {
		this.jumping = jumping;
	}

	public void setSneaking(boolean sneaking) {
		this.sneaking = sneaking;
	}

	public void setSprinting(boolean sprinting) {
		this.sprinting = sprinting;
	}

	/** Suelta todo y aborta un minado en curso. */
	public void releaseAll() {
		this.forward = 0.0F;
		this.strafe = 0.0F;
		this.jumping = false;
		this.sneaking = false;
		this.sprinting = false;
		this.abortMining();
	}

	public @Nullable BlockPos miningPos() {
		return this.miningPos;
	}

	public float miningProgress() {
		return this.miningProgress;
	}

	public void setMiningProgress(float progress) {
		this.miningProgress = progress;
	}

	public void startMining(BlockPos pos) {
		this.miningPos = pos.immutable();
		this.miningProgress = 0.0F;
	}

	public void clearMining() {
		this.miningPos = null;
		this.miningProgress = 0.0F;
	}

	/** Cancela el minado sin tocar el resto de entradas. */
	public void abortMining() {
		if (this.miningPos == null) {
			this.miningProgress = 0.0F;
			return;
		}
		BlockPos pos = this.miningPos;
		this.miningPos = null;
		this.miningProgress = 0.0F;
		this.npc.level().destroyBlockProgress(-1, pos, -1);
		this.npc.gameMode.handleBlockBreakAction(
				pos,
				ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK,
				Direction.DOWN,
				this.npc.level().getMaxY(),
				-1
		);
	}
}
