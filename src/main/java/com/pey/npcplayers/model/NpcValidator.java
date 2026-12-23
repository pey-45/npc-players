package com.pey.npcplayers.model;

import com.google.gson.JsonObject;
import com.pey.npcplayers.action.ActionRegistry;
import com.pey.npcplayers.action.NpcAction;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

public final class NpcValidator {
	public static final int MAX_SEQUENCE_NAME = 32;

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

		List<Sequence> sequences = def.sequences();
		for (int i = 0; i < sequences.size(); i++) {
			Sequence sequence = sequences.get(i);
			String nameError = sequenceNameError(sequence.name(), sequences.subList(0, i));
			if (nameError != null) {
				errors.add(new FieldError("sequence", nameError));
			}
			errors.addAll(validateSequence(sequence));
		}

		return errors;
	}

	/** Errores de la repetición y de los pasos de una secuencia (el nombre se comprueba aparte). */
	public static List<FieldError> validateSequence(Sequence sequence) {
		List<FieldError> errors = new ArrayList<>();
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
		return errors;
	}

	/**
	 * Clave de error de un nombre de secuencia ya recortado, o null si vale: de 1 a 32 caracteres, sin caracteres de
	 * control ni §, y distinto de los de {@code others} sin distinguir mayúsculas.
	 */
	public static @Nullable String sequenceNameError(String name, List<Sequence> others) {
		if (name.isEmpty() || !name.equals(cleanSequenceName(name))) {
			return "npcplayers.error.sequence.name_format";
		}
		for (Sequence other : others) {
			if (other.name().equalsIgnoreCase(name)) {
				return "npcplayers.error.sequence.name_exists";
			}
		}
		return null;
	}

	/** Quita lo que un nombre de secuencia no admite y lo recorta al máximo; puede quedar vacío. */
	public static String cleanSequenceName(String name) {
		StringBuilder clean = new StringBuilder();
		name.codePoints()
				.filter(c -> !Character.isISOControl(c) && c != '§')
				.forEach(clean::appendCodePoint);
		return truncate(clean.toString().strip(), MAX_SEQUENCE_NAME);
	}

	/** {@code base} si está libre; si no, «base (2)», «base (3)»… sin pasar del máximo. */
	public static String freeSequenceName(String base, List<Sequence> taken) {
		String candidate = base;
		for (int n = 2; sequenceNameError(candidate, taken) != null; n++) {
			String suffix = " (" + n + ")";
			candidate = truncate(base, MAX_SEQUENCE_NAME - suffix.length()) + suffix;
		}
		return candidate;
	}

	private static String truncate(String text, int max) {
		if (text.length() <= max) {
			return text;
		}
		// Sin partir un par suplente por la mitad
		int end = Character.isHighSurrogate(text.charAt(max - 1)) ? max - 1 : max;
		return text.substring(0, end).strip();
	}
}
