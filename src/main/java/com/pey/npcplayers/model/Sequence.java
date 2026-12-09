package com.pey.npcplayers.model;

import java.util.ArrayList;
import java.util.List;

public record Sequence(RepeatMode repeat, int times, List<Step> steps) {
	public Sequence {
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
		return new Sequence(RepeatMode.ONCE, 1, List.of());
	}

	public Sequence copy() {
		List<Step> copied = new ArrayList<>(steps.size());
		for (Step step : steps) {
			copied.add(step.copy());
		}
		return new Sequence(repeat, times, copied);
	}
}
