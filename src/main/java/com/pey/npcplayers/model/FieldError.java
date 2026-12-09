package com.pey.npcplayers.model;

import java.util.List;

/** Error de validación de un campo de {@link NpcDefinition}. */
public record FieldError(String field, String key, List<Object> args) {
	public FieldError(String field, String key) {
		this(field, key, List.of());
	}
}
