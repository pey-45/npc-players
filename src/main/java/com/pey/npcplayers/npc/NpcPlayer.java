package com.pey.npcplayers.npc;

import com.mojang.authlib.GameProfile;
import com.pey.npcplayers.run.NpcInput;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;

/** Jugador simulado por el servidor: inmortal y sin hambre. */
public class NpcPlayer extends ServerPlayer {
	/** Se ejecuta en placeNewPlayer para fijar la posición antes de usar el nivel. */
	public Runnable fixStartingPosition = () -> {
	};
	private final NpcInput input;

	/** Solo NpcManager crea instancias (mismo paquete). */
	NpcPlayer(MinecraftServer server, ServerLevel level, GameProfile profile, ClientInformation information) {
		super(server, level, profile, information);
		this.input = new NpcInput(this);
		// Todas las capas del modelo visibles.
		this.entityData.set(DATA_PLAYER_MODE_CUSTOMISATION, (byte) 0x7f);
	}

	public NpcInput input() {
		return this.input;
	}

	public void revive() {
		this.unsetRemoved();
	}

	/** Posición inicial antes de que exista la conexión (snapTo de ServerPlayer la necesita). */
	public void applyStartingPosition(double x, double y, double z, float yaw, float pitch) {
		this.setPosRaw(x, y, z);
		this.setYRot(yaw);
		this.setXRot(pitch);
		this.setOldPosAndRot();
		this.reapplyPosition();
	}

	@Override
	public void tick() {
		if (this.level().getServer().getTickCount() % 10 == 0) {
			this.connection.resetPosition();
			this.level().getChunkSource().move(this);
		}
		this.input.apply();
		double startX = this.getX();
		double startY = this.getY();
		double startZ = this.getZ();
		try {
			super.tick();
			this.doTick();
			// Sin paquetes de cliente nadie cuenta la distancia recorrida; se hace aquí (R2).
			// Un salto de más de 10 bloques en un tick es un teletransporte, no movimiento.
			double dx = this.getX() - startX;
			double dy = this.getY() - startY;
			double dz = this.getZ() - startZ;
			if (!this.isPassenger() && dx * dx + dy * dy + dz * dz < 100.0) {
				this.checkMovementStatistics(dx, dy, dz);
			}
		} catch (NullPointerException ignored) {
			// Igual que Carpet: algunos ports lanzan NPE transitorios al tickear jugadores falsos.
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}

	@Override
	public void causeFoodExhaustion(float amount) {
	}

	@Override
	public String getIpAddress() {
		return "127.0.0.1";
	}
}
