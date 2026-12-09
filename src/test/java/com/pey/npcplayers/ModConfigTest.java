package com.pey.npcplayers;

import com.pey.npcplayers.store.ModConfig;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModConfigTest {
	@TempDir
	Path dir;

	@Test
	void missingFileUsesDefaults() {
		assertEquals(ModConfig.defaults(), ModConfig.load(dir.resolve("npcplayers.json")));
		assertTrue(ModConfig.defaults().nonOpsAllowed());
		assertEquals("[NPC]", ModConfig.defaults().prefix());
		assertEquals("aqua", ModConfig.defaults().color());
	}

	@Test
	void savesAndLoads() throws Exception {
		Path file = dir.resolve("config").resolve("npcplayers.json");
		ModConfig config = new ModConfig(false, "[BOT]", "red");
		config.save(file);

		assertEquals(config, ModConfig.load(file));
		assertTrue(Files.exists(file));
	}

	@Test
	void corruptFileUsesDefaults() throws Exception {
		Path file = dir.resolve("npcplayers.json");
		Files.writeString(file, "{esto no es json");
		assertEquals(ModConfig.defaults(), ModConfig.load(file));
	}

	@Test
	void invalidValuesFallBackToDefaults() throws Exception {
		Path file = dir.resolve("npcplayers.json");
		Files.writeString(file, "{\"nonOpsAllowed\":false,\"prefix\":\"12345678901234567\",\"color\":\"bold\"}");

		ModConfig config = ModConfig.load(file);
		assertFalse(config.nonOpsAllowed());
		assertEquals("[NPC]", config.prefix());
		assertEquals("aqua", config.color());
	}

	@Test
	void validatesPrefixesAndColors() {
		assertTrue(ModConfig.isValidPrefix("[NPC]"));
		assertTrue(ModConfig.isValidPrefix("a".repeat(16)));
		assertFalse(ModConfig.isValidPrefix("a".repeat(17)));
		assertFalse(ModConfig.isValidPrefix(null));

		assertTrue(ModConfig.isValidColor("aqua"));
		assertTrue(ModConfig.isValidColor("AQUA"));
		assertTrue(ModConfig.isValidColor("dark_purple"));
		assertFalse(ModConfig.isValidColor("bold"));
		assertFalse(ModConfig.isValidColor("rainbow"));
		assertFalse(ModConfig.isValidColor(null));
		assertEquals("aqua", ModConfig.normalizeColor("AQUA"));
	}
}
