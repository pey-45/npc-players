package com.pey.npcplayers.model;

import com.google.gson.JsonObject;
import com.pey.npcplayers.action.ActionRegistry;
import com.pey.npcplayers.action.NpcAction;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.Identifier;

public final class NpcValidator {
	private NpcValidator() {
	}

	public static List<FieldError> validate(NpcDefinition def) {
		List<FieldError> errors = new ArrayList<>();

		if (!NpcNames.isValidFormat(def.name())) {
			errors.add(new FieldError("name", "npcplayers.error.name_format"));
		}

		SavedPosition position = def.position();
		if (position != null) {
			if (!Double.isFinite(position.x())) {
				errors.add(new FieldError("x", "npcplayers.error.not_number"));
			}
			if (!Double.isFinite(position.y())) {
				errors.add(new FieldError("y", "npcplayers.error.not_number"));
			}
			if (!Double.isFinite(position.z())) {
				errors.add(new FieldError("z", "npcplayers.error.not_number"));
			}
			if (!Float.isFinite(position.yaw()) || position.yaw() < -180.0F || position.yaw() > 180.0F) {
				errors.add(new FieldError("yaw", "npcplayers.error.yaw"));
			}
			if (!Float.isFinite(position.pitch()) || position.pitch() < -90.0F || position.pitch() > 90.0F) {
				errors.add(new FieldError("pitch", "npcplayers.error.pitch"));
			}
			if (position.dimension() == null || Identifier.tryParse(position.dimension()) == null) {
				errors.add(new FieldError("dimension", "npcplayers.error.dimension"));
			}
		}

		Sequence sequence = def.sequence();
		if (sequence != null) {
			if (sequence.repeat() == RepeatMode.TIMES && sequence.times() < 1) {
				errors.add(new FieldError("times", "npcplayers.error.times"));
			}

			List<Step> steps = sequence.steps();
			for (int i = 0; i < steps.size(); i++) {
				Step step = steps.get(i);
				String field = "step." + i;
				Identifier id = step.action();
				if (id == null) {
					errors.add(new FieldError(field, "npcplayers.error.unknown_action", List.of()));
				} else {
					// Una acción no registrada es un paso «no disponible» (R28): se conserva sin validar y el
					// runner se pausa al llegar a él.
					NpcAction action = ActionRegistry.get(id);
					if (action != null) {
						JsonObject params = step.params() == null ? new JsonObject() : step.params();
						String errorKey = action.validate(params);
						if (errorKey != null) {
							errors.add(new FieldError(field, errorKey));
						}
					}
				}
			}
		}

		return errors;
	}
}
