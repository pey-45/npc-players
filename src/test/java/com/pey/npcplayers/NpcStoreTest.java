package com.pey.npcplayers;

import com.pey.npcplayers.model.NpcDefinition;
import com.pey.npcplayers.model.RepeatMode;
import com.pey.npcplayers.model.SavedPosition;
import com.pey.npcplayers.model.Sequence;
import com.pey.npcplayers.store.NpcStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcStoreTest {
	@TempDir
	Path dir;

	private static NpcDefinition definition(String name) {
		return new NpcDefinition(
				name,
				new SavedPosition(1, 2, 3, 0, 0, "minecraft:overworld"),
				new Sequence("Secuencia 1", RepeatMode.ONCE, 1, List.of()),
				null);
	}

	@Test
	void savesAndLoads() throws Exception {
		Path file = dir.resolve("npcplayers").resolve("npcs.json");
		NpcStore store = new NpcStore();
		store.put(definition("Granjero"));
		store.put(definition("Minero"));
		store.save(file);
		assertTrue(Files.exists(file));

		NpcStore loaded = new NpcStore();
		loaded.load(file);
		assertEquals(2, loaded.all().size());
		assertEquals("Granjero", loaded.get("granjero").name());
		assertEquals("Minero", loaded.get("MINERO").name());
		// Orden alfabético.
		assertEquals(List.of("Granjero", "Minero"), loaded.all().stream().map(NpcDefinition::name).toList());
	}

	@Test
	void ignoresCaseButKeepsOriginalName() {
		NpcStore store = new NpcStore();
		store.put(definition("Granjero"));
		assertTrue(store.contains("GRANJERO"));
		assertEquals("Granjero", store.get("GrAnJeRo").name());

		store.put(definition("granjero"));
		assertEquals(1, store.all().size());
		assertEquals("granjero", store.get("Granjero").name());
	}

	@Test
	void renames() {
		NpcStore store = new NpcStore();
		store.put(definition("Minero"));
		store.put(definition("Pescador"));

		assertTrue(store.rename("minero", "Guardia"));
		assertFalse(store.contains("Minero"));
		assertEquals("Guardia", store.get("guardia").name());

		assertFalse(store.rename("Guardia", "PESCADOR"));
		assertEquals("Pescador", store.get("pescador").name());
	}

	@Test
	void missingFileIsEmpty() {
		NpcStore store = new NpcStore();
		store.put(definition("Granjero"));
		store.load(dir.resolve("no-existe.json"));
		assertTrue(store.all().isEmpty());
	}

	@Test
	void removeAndGetReturnNullWhenMissing() {
		NpcStore store = new NpcStore();
		store.put(definition("Granjero"));
		assertNotNull(store.remove("GRANJERO"));
		assertNull(store.get("granjero"));
		assertFalse(store.contains("granjero"));
	}
}
