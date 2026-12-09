package com.pey.npcplayers.model;

public final class NpcNames {
	public static final int MIN = 3;
	public static final int MAX = 16;

	private NpcNames() {
	}

	public static boolean isValidFormat(String name) {
		return name != null && name.matches("[A-Za-z0-9_]{3,16}");
	}
}
