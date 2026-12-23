package com.pey.npcplayers.run;

import com.pey.npcplayers.action.ActionContext;
import com.pey.npcplayers.action.ActionRegistry;
import com.pey.npcplayers.action.NpcAction;
import com.pey.npcplayers.action.StepResult;
import com.pey.npcplayers.model.NpcRunState;
import com.pey.npcplayers.model.RepeatMode;
import com.pey.npcplayers.model.Sequence;
import com.pey.npcplayers.model.Step;
import com.pey.npcplayers.npc.NpcPlayer;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Ejecuta una secuencia de acciones para un NPC conectado, un tick cada vez. */
public final class SequenceRunner {
	private static final Logger LOGGER = LoggerFactory.getLogger("npcplayers");

	private final NpcPlayer npc;
	private final NpcInput input;
	private final ActionContext context;

	private Sequence sequence = Sequence.empty();
	private NpcRunState state = NpcRunState.STOPPED;
	private int stepIndex;
	private int loop;
	private int ticksInStep;
	private int lastTick = Integer.MIN_VALUE;
	private @Nullable String error;
	private @Nullable NpcAction action;

	public SequenceRunner(NpcPlayer npc) {
		this.npc = npc;
		this.input = npc.input();
		this.context = new ActionContext(npc, this.input, () -> this.ticksInStep);
	}

	public NpcPlayer npc() {
		return this.npc;
	}

	public NpcInput input() {
		return this.input;
	}

	/** Copia la secuencia y empieza por el primer paso. Null si va bien o clave de error. */
	public @Nullable String start(Sequence definition) {
		Sequence copy = definition.copy();
		if (copy.steps().isEmpty()) {
			return "npcplayers.error.run.empty";
		}
		this.sequence = copy;
		this.stepIndex = 0;
		this.loop = 0;
		this.error = null;
		this.state = NpcRunState.RUNNING;
		this.beginStep();
		return null;
	}

	public boolean pause() {
		if (this.state != NpcRunState.RUNNING) {
			return false;
		}
		this.stopAction();
		this.input.releaseAll();
		this.state = NpcRunState.PAUSED;
		return true;
	}

	public boolean resume() {
		if (this.state != NpcRunState.PAUSED) {
			return false;
		}
		this.error = null;
		this.state = NpcRunState.RUNNING;
		this.beginStep();
		return true;
	}

	/** Salta al siguiente paso, en marcha o en pausa (también con error); false si no hay secuencia activa. */
	public boolean skip() {
		if (this.state == NpcRunState.STOPPED) {
			return false;
		}
		// En pausa la acción ya está parada
		if (this.state == NpcRunState.RUNNING) {
			this.stopAction();
		}
		this.input.releaseAll();
		this.error = null;
		this.state = NpcRunState.RUNNING;
		this.advance();
		return true;
	}

	public void cancel() {
		this.stopAction();
		this.input.releaseAll();
		this.state = NpcRunState.STOPPED;
		this.stepIndex = 0;
		this.loop = 0;
		this.ticksInStep = 0;
		this.error = null;
		this.action = null;
	}

	public void tick() {
		if (this.state != NpcRunState.RUNNING) {
			return;
		}
		// Un runner avanza como mucho una vez por tick del servidor: dos rutas de tick no repiten un paso.
		int currentTick = this.npc.level().getServer().getTickCount();
		if (currentTick == this.lastTick) {
			return;
		}
		this.lastTick = currentTick;
		if (this.action == null) {
			this.pauseWith("npcplayers.error.unknown_action");
			return;
		}
		this.ticksInStep++;
		StepResult result;
		try {
			result = this.action.tick(this.context, this.sequence.steps().get(this.stepIndex).params());
		} catch (Exception e) {
			LOGGER.error("Excepción en la acción {} del NPC {}", this.sequence.steps().get(this.stepIndex).action(),
					this.npc.getPlainTextName(), e);
			this.pauseWith("npcplayers.error.run.exception");
			return;
		}
		if (result.isFailed()) {
			this.pauseWith(result.errorKey());
		} else if (result.isDone()) {
			this.advance();
		}
	}

	private void beginStep() {
		this.ticksInStep = 0;
		this.context.reset();
		Step step = this.sequence.steps().get(this.stepIndex);
		this.action = ActionRegistry.get(step.action());
		if (this.action == null) {
			this.pauseWith("npcplayers.error.unknown_action");
			return;
		}
		try {
			this.action.start(this.context, step.params());
		} catch (Exception e) {
			LOGGER.error("Excepción al empezar la acción {} del NPC {}", step.action(), this.npc.getPlainTextName(), e);
			this.pauseWith("npcplayers.error.run.exception");
		}
	}

	/** Pasa al siguiente paso; al acabar la lista aplica el modo de repetición. */
	private void advance() {
		List<Step> steps = this.sequence.steps();
		if (this.stepIndex + 1 < steps.size()) {
			this.stepIndex++;
			this.beginStep();
			return;
		}
		this.loop++;
		boolean finished = this.sequence.repeat() == RepeatMode.ONCE
				|| (this.sequence.repeat() == RepeatMode.TIMES && this.loop >= Math.max(1, this.sequence.times()));
		if (finished) {
			this.state = NpcRunState.STOPPED;
			this.stepIndex = 0;
			this.ticksInStep = 0;
			this.action = null;
			this.input.releaseAll();
			return;
		}
		this.stepIndex = 0;
		this.beginStep();
	}

	private void pauseWith(@Nullable String errorKey) {
		this.stopAction();
		this.input.releaseAll();
		this.error = errorKey;
		this.state = NpcRunState.PAUSED;
	}

	private void stopAction() {
		NpcAction current = this.action;
		if (current == null) {
			return;
		}
		try {
			current.stop(this.context);
		} catch (Exception e) {
			LOGGER.warn("Excepción al parar la acción del NPC {}", this.npc.getPlainTextName(), e);
		}
	}

	/** Copia de la secuencia que se ejecuta (o la última que se ejecutó). */
	public Sequence sequence() {
		return this.sequence;
	}

	/** Nombre de la secuencia en marcha o en pausa; "" si está parado. */
	public String sequenceName() {
		return this.state == NpcRunState.STOPPED ? "" : this.sequence.name();
	}

	public NpcRunState state() {
		return this.state;
	}

	public int stepIndex() {
		return this.stepIndex;
	}

	public int stepCount() {
		return this.sequence.steps().size();
	}

	public int loop() {
		return this.loop;
	}

	public @Nullable String error() {
		return this.error;
	}
}
