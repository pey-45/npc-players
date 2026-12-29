package com.pey.npcplayers.model;

import net.minecraft.util.Mth;

public record SavedPosition(double x, double y, double z, float yaw, float pitch, String dimension) {
	/** Giro dentro de -180..180: el jugador acumula vueltas y puede valer 1234,5. */
	public static float normalizeYaw(float yaw) {
		return Mth.wrapDegrees(yaw);
	}

	/** Inclinación dentro de -90..90. */
	public static float normalizePitch(float pitch) {
		return Math.clamp(pitch, -90.0F, 90.0F);
	}

	/** Posición actual de un jugador o comando: coordenadas truncadas a bloque entero y giro e inclinación saneados. */
	public static SavedPosition normalized(double x, double y, double z, float yaw, float pitch, String dimension) {
		return new SavedPosition(Math.floor(x), Math.floor(y), Math.floor(z), normalizeYaw(yaw), normalizePitch(pitch),
				dimension);
	}
}
