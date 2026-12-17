package com.pey.npcplayers.action;

import java.util.List;

/**
 * Descriptor de un parámetro para que el cliente dibuje un formulario genérico.
 * La etiqueta es npcplayers.param.&lt;accion&gt;.&lt;key&gt; y cada opción de un ENUM es
 * npcplayers.param.&lt;accion&gt;.&lt;key&gt;.&lt;opcion&gt;.
 */
public record ParamField(String key, Type type, List<String> options, String showIfKey, List<String> showIfValues) {
	public enum Type {
		TEXT,
		INT,
		DOUBLE,
		ENUM,
		BOOL
	}

	public ParamField {
		options = options == null ? List.of() : List.copyOf(options);
		showIfValues = showIfValues == null ? List.of() : List.copyOf(showIfValues);
	}

	public static ParamField text(String key) {
		return new ParamField(key, Type.TEXT, List.of(), null, List.of());
	}

	public static ParamField integer(String key) {
		return new ParamField(key, Type.INT, List.of(), null, List.of());
	}

	public static ParamField decimal(String key) {
		return new ParamField(key, Type.DOUBLE, List.of(), null, List.of());
	}

	public static ParamField choice(String key, String... options) {
		return new ParamField(key, Type.ENUM, List.of(options), null, List.of());
	}

	public static ParamField bool(String key) {
		return new ParamField(key, Type.BOOL, List.of(), null, List.of());
	}

	/** Visible solo si el campo key vale alguno de los valores. */
	public ParamField showIf(String key, String... values) {
		return new ParamField(this.key, this.type, this.options, key, List.of(values));
	}
}
