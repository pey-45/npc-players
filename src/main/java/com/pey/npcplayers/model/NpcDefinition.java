package com.pey.npcplayers.model;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** {@code selected} es el nombre de la secuencia elegida: siempre una de la lista, o "" si no hay ninguna. */
public record NpcDefinition(String name, SavedPosition position, List<Sequence> sequences, String selected,
		@Nullable UUID owner) {
	public NpcDefinition {
		sequences = sequences == null ? List.of() : List.copyOf(sequences);
		int index = indexOf(sequences, selected);
		selected = index >= 0 ? sequences.get(index).name() : sequences.isEmpty() ? "" : sequences.getFirst().name();
	}

	/** NPC con una sola secuencia, que queda elegida. */
	public NpcDefinition(String name, SavedPosition position, Sequence sequence, @Nullable UUID owner) {
		this(name, position, List.of(sequence), sequence.name(), owner);
	}

	public NpcDefinition withName(String newName) {
		return new NpcDefinition(newName, position, sequences, selected, owner);
	}

	public NpcDefinition withPosition(SavedPosition newPosition) {
		return new NpcDefinition(name, newPosition, sequences, selected, owner);
	}

	public NpcDefinition withSequences(List<Sequence> newSequences, String newSelected) {
		return new NpcDefinition(name, position, newSequences, newSelected, owner);
	}

	/** Sustituye la secuencia del mismo nombre, o la añade al final si no existe. */
	public NpcDefinition withSequence(Sequence sequence) {
		List<Sequence> list = new ArrayList<>(sequences);
		int index = indexOf(list, sequence.name());
		if (index < 0) {
			list.add(sequence);
		} else {
			list.set(index, sequence);
		}
		return withSequences(list, selected);
	}

	/** Secuencia con ese nombre, sin distinguir mayúsculas. */
	public @Nullable Sequence find(@Nullable String sequenceName) {
		int index = indexOf(sequences, sequenceName);
		return index < 0 ? null : sequences.get(index);
	}

	public @Nullable Sequence selectedSequence() {
		return find(selected);
	}

	private static int indexOf(List<Sequence> list, @Nullable String sequenceName) {
		for (int i = 0; i < list.size(); i++) {
			if (list.get(i).name().equalsIgnoreCase(sequenceName)) {
				return i;
			}
		}
		return -1;
	}
}
