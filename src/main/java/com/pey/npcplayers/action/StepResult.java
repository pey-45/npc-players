package com.pey.npcplayers.action;

import org.jspecify.annotations.Nullable;

/** Resultado de un tick de una acción: sigue, terminó o falló. */
public final class StepResult {
	public static final StepResult RUNNING = new StepResult(State.RUNNING, null);
	public static final StepResult DONE = new StepResult(State.DONE, null);

	private enum State {
		RUNNING,
		DONE,
		FAILED
	}

	private final State state;
	private final @Nullable String errorKey;

	private StepResult(State state, @Nullable String errorKey) {
		this.state = state;
		this.errorKey = errorKey;
	}

	public static StepResult failed(String errorKey) {
		return new StepResult(State.FAILED, errorKey);
	}

	public boolean isRunning() {
		return state == State.RUNNING;
	}

	public boolean isDone() {
		return state == State.DONE;
	}

	public boolean isFailed() {
		return state == State.FAILED;
	}

	public @Nullable String errorKey() {
		return errorKey;
	}
}
