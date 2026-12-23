package com.pey.npcplayers.model;

import java.util.ArrayList;
import java.util.List;

public record Sequence(String name, RepeatMode repeat, int times, List<Step> steps) {
	/** Nombre de la secuencia heredada de los datos antiguos y de la que se crea sola desde los comandos. */
	public static final String DEFAULT_NAME = "Secuencia 1";

	public Sequence {
		if (name == null) {
			name = "";
		}
		if (repeat == null) {
			repeat = RepeatMode.ONCE;
		}
		if (steps == null) {
			steps = List.of();
		} else {
			steps = List.copyOf(steps);
		}
	}

	public static Sequence empty() {
		return empty(DEFAULT_NAME);
	}

	public static Sequence empty(String name) {
		return new Sequence(name, RepeatMode.ONCE, 1, List.of());
	}

	public Sequence withName(String newName) {
		return new Sequence(newName, repeat, times, steps);
	}

	public Sequence copy() {
		List<Step> copied = new ArrayList<>(steps.size());
		for (Step step : steps) {
			copied.add(step.copy());
		}
		return new Sequence(name, repeat, times, copied);
	}
}
