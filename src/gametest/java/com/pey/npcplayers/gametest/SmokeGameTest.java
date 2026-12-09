package com.pey.npcplayers.gametest;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public class SmokeGameTest {
	@GameTest
	public void serverRuns(GameTestHelper helper) {
		helper.assertTrue(helper.getLevel().getServer() != null, "El servidor debe existir");
		helper.succeed();
	}
}
