package com.pey.npcplayers.action;

import java.util.List;

/**
 * Descriptor de un parámetro para que el cliente dibuje un formulario genérico.
 * La etiqueta es npcplayers.param.&lt;accion&gt;.&lt;key&gt; y cada opción de un ENUM es
 * npcplayers.param.&lt;accion&gt;.&lt;key&gt;.&lt;opcion&gt;.
 */
public record ParamField(String key, Type type, List<String> options, String showIfKey, String showIfValue) {
	public enum Type {
		TEXT,
		INT,
		DOUBLE,
		ENUM,
		BOOL
	}

	public ParamField {
		options = options == null ? List.of() : List.copyOf(options);
	}

	public static ParamField text(String key) {
		return new ParamField(key, Type.TEXT, List.of(), null, null);
	}

	public static ParamField integer(String key) {
		return new ParamField(key, Type.INT, List.of(), null, null);
	}

	public static ParamField decimal(String key) {
		return new ParamField(key, Type.DOUBLE, List.of(), null, null);
	}

	public static ParamField choice(String key, String... options) {
		return new ParamField(key, Type.ENUM, List.of(options), null, null);
	}

	public static ParamField bool(String key) {
		return new ParamField(key, Type.BOOL, List.of(), null, null);
	}

	public ParamField showIf(String key, String value) {
		return new ParamField(this.key, this.type, this.options, key, value);
	}
}
