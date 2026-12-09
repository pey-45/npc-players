package com.pey.npcplayers;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SmokeTest {
	@Test
	void identifierWorks() {
		assertEquals("npcplayers:move", Identifier.fromNamespaceAndPath("npcplayers", "move").toString());
	}
}
