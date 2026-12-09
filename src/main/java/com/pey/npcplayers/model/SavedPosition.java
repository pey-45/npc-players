package com.pey.npcplayers.model;

import net.minecraft.resources.Identifier;
import com.google.gson.JsonObject;

public record SavedPosition(double x, double y, double z, float yaw, float pitch, String dimension) {
}
