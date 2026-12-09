package com.pey.npcplayers.model;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record NpcDefinition(String name, SavedPosition position, Sequence sequence, @Nullable UUID owner) {
	public NpcDefinition withName(String newName) {
		return new NpcDefinition(newName, position, sequence, owner);
	}

	public NpcDefinition withPosition(SavedPosition newPosition) {
		return new NpcDefinition(name, newPosition, sequence, owner);
	}

	public NpcDefinition withSequence(Sequence newSequence) {
		return new NpcDefinition(name, position, newSequence, owner);
	}
}
