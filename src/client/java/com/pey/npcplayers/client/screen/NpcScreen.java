package com.pey.npcplayers.client.screen;

import com.pey.npcplayers.client.net.ClientNpcState;
import com.pey.npcplayers.client.net.ClientNpcState.ResultView;
import com.pey.npcplayers.client.screen.ui.UiColors;
import com.pey.npcplayers.client.screen.ui.UiDraw;
import com.pey.npcplayers.client.screen.ui.UiLayout;
import com.pey.npcplayers.model.FieldError;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Base de las pantallas del gestor: oyente de estado, errores y navegación al padre. */
public abstract class NpcScreen extends Screen {
	protected final @Nullable Screen parent;
	protected final Map<String, Component> fieldErrors = new LinkedHashMap<>();
	protected @Nullable Component generalError;
	private @Nullable String pendingRequestId;

	protected NpcScreen(Component title, @Nullable Screen parent) {
		super(title);
		this.parent = parent;
	}

	@Override
	protected final void init() {
		ClientNpcState.setListener(this::onStateChanged);
		this.build();
		this.afterBuild();
	}

	/** Las pantallas del mod no pausan la partida: la secuencia sigue mientras se gestiona. */
	@Override
	public boolean isPauseScreen() {
		return false;
	}

	protected abstract void build();

	protected void afterBuild() {
	}

	@Override
	public void removed() {
		ClientNpcState.setListener(null);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		graphics.fill(0, 0, this.width, this.height, this.backgroundColor());
	}

	/** Color de fondo; los diálogos usan el tono más oscuro del diseño. */
	protected int backgroundColor() {
		return UiColors.BACKGROUND;
	}

	protected UiLayout.Area content() {
		return UiLayout.content(this.width, this.height);
	}

	protected UiLayout.Area content(int maxWidth) {
		return UiLayout.content(this.width, this.height, maxWidth);
	}

	protected void drawHeader(GuiGraphicsExtractor graphics, Component title, @Nullable Component summary) {
		UiLayout.Area area = this.content();
		UiDraw.bigTitle(graphics, this.font, title, area.x(), 8, UiColors.TEXT);
		if (summary != null) {
			graphics.text(this.font, summary, area.right() - this.font.width(summary), 12, UiColors.TEXT_SECONDARY);
		}
	}

	/** Aviso de error en la cabecera, a la derecha del título y sin ocupar el formulario. */
	protected void drawHeaderError(GuiGraphicsExtractor graphics, Component title, @Nullable Component error,
			int maxWidth) {
		if (error == null) {
			return;
		}
		UiLayout.Area area = this.content(maxWidth);
		int titleWidth = Math.round(this.font.width(title) * 1.5F);
		int available = Math.max(0, area.width() - titleWidth - 10);
		if (available <= 0) {
			return;
		}
		Component message = UiDraw.ellipsize(this.font, error, available);
		graphics.text(this.font, message, area.right() - this.font.width(message), 12, NpcScreenText.COLOR_ERROR);
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(this.parent);
	}

	protected void goBack() {
		this.minecraft.gui.setScreen(this.parent);
	}

	protected void trackRequest(String requestId) {
		this.pendingRequestId = requestId;
	}

	protected @Nullable String pendingRequest() {
		return this.pendingRequestId;
	}

	protected @Nullable ResultView pollResult() {
		if (this.pendingRequestId == null) {
			return null;
		}
		ResultView result = ClientNpcState.result(this.pendingRequestId);
		if (result == null) {
			return null;
		}
		this.pendingRequestId = null;
		return result;
	}

	protected void handleResult(ClientNpcState.ResultView result, Runnable onSuccess) {
		if (result.ok()) {
			this.fieldErrors.clear();
			this.generalError = null;
			onSuccess.run();
		} else {
			this.showErrors(result.errors());
		}
	}

	protected void showErrors(List<FieldError> errors) {
		this.fieldErrors.clear();
		this.generalError = null;
		for (FieldError error : errors) {
			Component message = Component.translatable(error.key(), error.args().toArray());
			if (!error.field().isEmpty() && this.acceptsField(error.field())) {
				this.fieldErrors.putIfAbsent(error.field(), message);
			} else if (this.generalError == null) {
				this.generalError = message;
			}
		}
		if (this.generalError == null && this.fieldErrors.isEmpty() && !errors.isEmpty()) {
			this.generalError = Component.translatable("npcplayers.screen.error.general");
		}
	}

	protected boolean acceptsField(String field) {
		return false;
	}

	protected void refresh() {
	}

	protected void onStateChanged() {
		this.refresh();
	}

	protected void clearErrors() {
		this.fieldErrors.clear();
		this.generalError = null;
	}

	protected void drawError(GuiGraphicsExtractor graphics, String field, int x, int y) {
		Component message = this.fieldErrors.get(field);
		if (message != null) {
			graphics.text(this.font, message, x, y, NpcScreenText.COLOR_ERROR);
		}
	}

	protected void drawGeneralError(GuiGraphicsExtractor graphics, int x, int y, int width) {
		if (this.generalError != null) {
			graphics.textWithWordWrap(this.font, this.generalError, x, y, width, NpcScreenText.COLOR_ERROR);
		}
	}
}
