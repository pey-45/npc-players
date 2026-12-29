package com.pey.npcplayers.command;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.pey.npcplayers.action.ActionRegistry;
import com.pey.npcplayers.action.NpcAction;
import com.pey.npcplayers.model.FieldError;
import com.pey.npcplayers.model.NpcDefinition;
import com.pey.npcplayers.model.NpcRunState;
import com.pey.npcplayers.model.RepeatMode;
import com.pey.npcplayers.model.SavedPosition;
import com.pey.npcplayers.model.Sequence;
import com.pey.npcplayers.model.Step;
import com.pey.npcplayers.npc.NpcManager;
import com.pey.npcplayers.npc.NpcPlayer;
import com.pey.npcplayers.npc.Permissions;
import com.pey.npcplayers.npc.SpawnResult;
import com.pey.npcplayers.run.SequenceRunner;
import com.pey.npcplayers.store.ModConfig;
import com.pey.npcplayers.store.TemplateCodec;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.fabricmc.fabric.api.permission.v1.PermissionContext;
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.BooleanArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Comandos completos de gestión de NPC (R22). */
public final class NpcCommand {
	private static final String NPC_ARG = "npc";
	private static final String SEQUENCE_ARG = "sequence";
	/** Las plantillas más largas no caben en un mensaje de chat. */
	private static final int MAX_CHAT_TEMPLATE = 30000;

	private NpcCommand() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
				register(dispatcher));
	}

	private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("npc")
				.requires(playerRequirement(Permissions::canUse))
				.then(Commands.literal("list").executes(NpcCommand::list))
				.then(Commands.literal("info")
						.then(npc(NameFilter.ALL).executes(ctx -> info(ctx, name(ctx)))))
				.then(Commands.literal("create")
						.then(Commands.argument("name", StringArgument.word())
								.executes(ctx -> create(ctx, StringArgument.getString(ctx, "name")))))
				.then(Commands.literal("delete")
						.then(npc(NameFilter.ALL).executes(ctx -> delete(ctx, name(ctx)))))
				.then(Commands.literal("spawn")
						.then(npc(NameFilter.DISCONNECTED)
								.executes(ctx -> spawn(ctx, name(ctx), false))
								.then(Commands.literal("here")
										.executes(ctx -> spawn(ctx, name(ctx), true)))
								.then(Commands.literal("saved")
										.executes(ctx -> spawn(ctx, name(ctx), false)))))
				.then(Commands.literal("despawn")
						.then(npc(NameFilter.CONNECTED).executes(ctx -> despawn(ctx, name(ctx)))))
				.then(Commands.literal("start")
						.then(npc(NameFilter.CONNECTED).executes(ctx -> start(ctx, name(ctx), null))
								.then(sequenceArg()
										.executes(ctx -> start(ctx, name(ctx), sequence(ctx))))))
				.then(Commands.literal("pause")
						.then(npc(NameFilter.RUNNING).executes(ctx -> control(ctx, "pause", name(ctx)))))
				.then(Commands.literal("resume")
						.then(npc(NameFilter.PAUSED).executes(ctx -> control(ctx, "resume", name(ctx)))))
				.then(Commands.literal("skip")
						.then(npc(NameFilter.ACTIVE).executes(ctx -> control(ctx, "skip", name(ctx)))))
				.then(Commands.literal("cancel")
						.then(npc(NameFilter.ACTIVE).executes(ctx -> control(ctx, "cancel", name(ctx)))))
				.then(Commands.literal("setpos")
						.then(npc(NameFilter.ALL).executes(ctx -> setpos(ctx, name(ctx)))))
				.then(Commands.literal("rename")
						.then(npc(NameFilter.ALL)
								.then(Commands.argument("new_name", StringArgument.word())
										.executes(ctx -> rename(ctx, name(ctx),
												StringArgument.getString(ctx, "new_name"))))))
				.then(Commands.literal("repeat")
						.then(npc(NameFilter.ALL)
								.then(Commands.literal("once")
										.executes(ctx -> repeat(ctx, name(ctx), RepeatMode.ONCE, 1)))
								.then(Commands.literal("forever")
										.executes(ctx -> repeat(ctx, name(ctx), RepeatMode.FOREVER, 1)))
								.then(Commands.literal("times")
										.then(Commands.argument("times", IntegerArgument.integer(1))
												.executes(ctx -> repeat(ctx, name(ctx), RepeatMode.TIMES,
														IntegerArgument.getInteger(ctx, "times")))))))
				.then(Commands.literal("sequence")
						.then(Commands.literal("list")
								.then(npc(NameFilter.ALL).executes(ctx -> sequenceList(ctx, name(ctx)))))
						.then(Commands.literal("create")
								.then(npc(NameFilter.ALL)
										.then(Commands.argument(SEQUENCE_ARG, StringArgument.string())
												.executes(ctx -> sequenceOp(ctx, "create", "")))))
						.then(Commands.literal("rename")
								.then(npc(NameFilter.ALL)
										.then(sequenceArg()
												.then(Commands.argument("new_name", StringArgument.string())
														.executes(ctx -> sequenceOp(ctx, "rename",
																StringArgument.getString(ctx, "new_name")))))))
						.then(Commands.literal("delete")
								.then(npc(NameFilter.ALL)
										.then(sequenceArg()
												.executes(ctx -> sequenceOp(ctx, "delete", "")))))
						.then(Commands.literal("select")
								.then(npc(NameFilter.ALL)
										.then(sequenceArg()
												.executes(ctx -> sequenceOp(ctx, "select", ""))))))
				.then(Commands.literal("step")
						.then(Commands.literal("list")
								.then(npc(NameFilter.ALL).executes(ctx -> stepList(ctx, name(ctx)))))
						.then(Commands.literal("add")
								.then(npc(NameFilter.ALL)
										.then(Commands.argument("json", StringArgument.greedyString())
												.executes(ctx -> stepAdd(ctx, name(ctx),
														StringArgument.getString(ctx, "json"))))))
						.then(Commands.literal("remove")
								.then(npc(NameFilter.ALL)
										.then(Commands.argument("index", IntegerArgument.integer(1))
												.executes(ctx -> stepRemove(ctx, name(ctx),
														IntegerArgument.getInteger(ctx, "index"))))))
						.then(Commands.literal("move")
								.then(npc(NameFilter.ALL)
										.then(Commands.argument("from", IntegerArgument.integer(1))
												.then(Commands.argument("to", IntegerArgument.integer(1))
														.executes(ctx -> stepMove(ctx, name(ctx),
																IntegerArgument.getInteger(ctx, "from"),
																IntegerArgument.getInteger(ctx, "to")))))))
						.then(Commands.literal("clear")
								.then(npc(NameFilter.ALL).executes(ctx -> stepClear(ctx, name(ctx))))))
				.then(Commands.literal("export")
						.then(npc(NameFilter.ALL).executes(ctx -> export(ctx, name(ctx)))))
				.then(Commands.literal("import")
						.then(Commands.argument("texto", StringArgument.greedyString())
								.executes(ctx -> importTemplate(ctx,
										StringArgument.getString(ctx, "texto")))))
				.then(Commands.literal("duplicate")
						.then(npc(NameFilter.ALL)
								.then(Commands.argument("new_name", StringArgument.word())
										.executes(ctx -> duplicate(ctx, name(ctx),
												StringArgument.getString(ctx, "new_name"))))))
				.then(Commands.literal("config")
						.requires(playerRequirement(Permissions::isOp))
						.executes(NpcCommand::config)
						.then(Commands.literal("nonops")
								.then(Commands.argument("value", BooleanArgument.bool())
										.executes(ctx -> configNonOps(ctx,
												BooleanArgument.getBool(ctx, "value")))))
						.then(Commands.literal("prefix")
								.then(Commands.argument("prefix", StringArgument.greedyString())
										.executes(ctx -> configPrefix(ctx,
												StringArgument.getString(ctx, "prefix")))))
						.then(Commands.literal("color")
								.then(Commands.argument("color", StringArgument.word())
										.executes(ctx -> configColor(ctx,
												StringArgument.getString(ctx, "color")))))));
	}

	private static RequiredArgumentBuilder<CommandSourceStack, String> npc(NameFilter filter) {
		return Commands.argument(NPC_ARG, StringArgument.word()).suggests(suggestNames(filter));
	}

	/** Nombre de secuencia del NPC ya escrito, con sugerencias entrecomilladas cuando hace falta. */
	private static RequiredArgumentBuilder<CommandSourceStack, String> sequenceArg() {
		return Commands.argument(SEQUENCE_ARG, StringArgument.string()).suggests(SuggestionProviders.serverOnly((server, ctx, builder) -> {
			NpcDefinition definition = NpcManager.get(server).store().get(StringArgument.getString(ctx, NPC_ARG));
			return SuggestionContext.suggest(definition == null ? Stream.<String>empty()
					: definition.sequences().stream().map(item -> StringArgumentType.escapeIfRequired(item.name())),
					builder);
		}));
	}

	private static String sequence(CommandContext<CommandSourceStack> ctx) {
		return StringArgument.getString(ctx, SEQUENCE_ARG);
	}

	private static String name(CommandContext<CommandSourceStack> ctx) {
		return StringArgument.getString(ctx, NPC_ARG);
	}

	private static NpcManager manager(CommandSourceStack source) {
		return NpcManager.get(source.getServer());
	}

	/** La consola y los bloques de comandos pueden siempre; un jugador, según la regla. */
	private static Predicate<CommandSourceStack> playerRequirement(Predicate<ServerPlayer> rule) {
		return PermissionPredicates.custom(
				context -> !(context.get(PermissionContext.ENTITY) instanceof ServerPlayer player) || rule.test(player),
				false);
	}

	// --- Comandos de definición -------------------------------------------------

	private static int list(CommandContext<CommandSourceStack> ctx) {
		CommandSourceStack source = ctx.getSource();
		NpcManager manager = manager(source);
		List<NpcDefinition> definitions = manager.store().all();
		if (definitions.isEmpty()) {
			source.sendSuccess(() -> Component.translatable("npcplayers.command.list.empty"), false);
			return 0;
		}
		source.sendSuccess(() -> Component.translatable("npcplayers.command.list.header", definitions.size()), false);
		for (NpcDefinition definition : definitions) {
			Component state = state(manager, definition);
			source.sendSuccess(() -> Component.translatable("npcplayers.command.list.entry", definition.name(), state),
					false);
		}
		return definitions.size();
	}

	private static Component state(NpcManager manager, NpcDefinition definition) {
		NpcPlayer npc = manager.online(definition.name());
		if (npc == null) {
			return Component.translatable("npcplayers.command.list.state.offline");
		}
		SequenceRunner runner = manager.runner(npc);
		if (runner == null || runner.state() == NpcRunState.STOPPED) {
			return Component.translatable("npcplayers.command.list.state.online");
		}
		if (runner.state() == NpcRunState.RUNNING) {
			return Component.translatable("npcplayers.command.list.state.running",
					runner.stepIndex() + 1, runner.stepCount());
		}
		String error = runner.error();
		return error == null
				? Component.translatable("npcplayers.command.list.state.paused")
				: Component.translatable("npcplayers.command.list.state.paused_error", Component.translatable(error));
	}

	private static int info(CommandContext<CommandSourceStack> ctx, String name) {
		CommandSourceStack source = ctx.getSource();
		NpcManager manager = manager(source);
		NpcDefinition definition = manager.store().get(name);
		if (definition == null) {
			return reportError(source, "npcplayers.error.npc_not_found");
		}
		source.sendSuccess(() -> Component.translatable("npcplayers.command.info.header", definition.name()), false);
		SavedPosition position = definition.position();
		if (position == null) {
			source.sendSuccess(() -> Component.translatable("npcplayers.command.info.no_position"), false);
		} else {
			source.sendSuccess(() -> Component.translatable("npcplayers.command.info.position",
					format(position.x()), format(position.y()), format(position.z()), position.dimension()), false);
		}
		sendSequenceLines(source, definition);
		Sequence sequence = definition.selectedSequence();
		if (sequence != null) {
			source.sendSuccess(() -> repeatLine(sequence), false);
			sendStepLines(source, sequence, "npcplayers.command.info.steps");
		}
		return 1;
	}

	private static int create(CommandContext<CommandSourceStack> ctx, String name) {
		CommandSourceStack source = ctx.getSource();
		ServerPlayer player = source.getPlayer();
		if (player == null) {
			return reportError(source, "npcplayers.error.player_only");
		}
		NpcManager manager = manager(source);
		NpcDefinition definition = new NpcDefinition(name, positionOf(source), List.of(), "", player.getUUID());
		List<FieldError> errors = manager.validateOnServer(null, definition);
		if (!errors.isEmpty()) {
			return reportFieldError(source, errors.get(0));
		}
		return report(source, manager.create(definition), "npcplayers.command.created", name);
	}

	private static int delete(CommandContext<CommandSourceStack> ctx, String name) {
		CommandSourceStack source = ctx.getSource();
		return report(source, manager(source).delete(name), "npcplayers.command.deleted", name);
	}

	private static int spawn(CommandContext<CommandSourceStack> ctx, String name, boolean here) {
		CommandSourceStack source = ctx.getSource();
		SavedPosition position = here ? positionOf(source) : null;
		SpawnResult result = manager(source).spawn(name, position);
		return report(source, result.errorKey(), "npcplayers.command.spawned", name);
	}

	private static int despawn(CommandContext<CommandSourceStack> ctx, String name) {
		CommandSourceStack source = ctx.getSource();
		return manager(source).despawn(name)
				? reportSuccess(source, "npcplayers.command.despawned", name)
				: reportError(source, "npcplayers.error.npc_not_online");
	}

	private static int start(CommandContext<CommandSourceStack> ctx, String name, @Nullable String sequence) {
		CommandSourceStack source = ctx.getSource();
		NpcManager manager = manager(source);
		NpcDefinition definition = manager.store().get(name);
		if (definition == null) {
			return reportError(source, "npcplayers.error.npc_not_found");
		}
		String invalid = manager.checkStart(definition.name(), sequence);
		if (invalid != null) {
			return reportError(source, invalid);
		}
		if (manager.online(definition.name()) == null) {
			SpawnResult result = manager.spawn(definition.name(), null);
			if (!result.success()) {
				return reportError(source, result.errorKey());
			}
		}
		return report(source, manager.startRun(definition.name(), sequence), "npcplayers.command.started",
				definition.name());
	}

	private static int control(CommandContext<CommandSourceStack> ctx, String op, String name) {
		CommandSourceStack source = ctx.getSource();
		NpcManager manager = manager(source);
		String error = switch (op) {
			case "pause" -> manager.pauseRun(name);
			case "resume" -> manager.resumeRun(name);
			case "skip" -> manager.skipRun(name);
			default -> manager.cancelRun(name);
		};
		String success = switch (op) {
			case "pause" -> "npcplayers.command.paused";
			case "resume" -> "npcplayers.command.resumed";
			case "skip" -> "npcplayers.command.skipped";
			default -> "npcplayers.command.cancelled";
		};
		return report(source, error, success, name);
	}

	private static int setpos(CommandContext<CommandSourceStack> ctx, String name) {
		CommandSourceStack source = ctx.getSource();
		ServerPlayer player = source.getPlayer();
		if (player == null) {
			return reportError(source, "npcplayers.error.player_only");
		}
		NpcManager manager = manager(source);
		NpcDefinition definition = manager.store().get(name);
		if (definition == null) {
			return reportError(source, "npcplayers.error.npc_not_found");
		}
		NpcDefinition moved = definition.withPosition(positionOf(source));
		List<FieldError> errors = manager.validateOnServer(definition.name(), moved);
		if (!errors.isEmpty()) {
			return reportFieldError(source, errors.get(0));
		}
		return report(source, manager.update(definition.name(), moved), "npcplayers.command.position_set",
				definition.name());
	}

	private static int rename(CommandContext<CommandSourceStack> ctx, String name, String newName) {
		CommandSourceStack source = ctx.getSource();
		NpcManager manager = manager(source);
		NpcDefinition definition = manager.store().get(name);
		if (definition == null) {
			return reportError(source, "npcplayers.error.npc_not_found");
		}
		if (manager.online(definition.name()) != null) {
			return reportError(source, "npcplayers.error.rename_online");
		}
		NpcDefinition renamed = definition.withName(newName);
		List<FieldError> errors = manager.validateOnServer(definition.name(), renamed);
		if (!errors.isEmpty()) {
			return reportFieldError(source, errors.get(0));
		}
		return report(source, manager.update(definition.name(), renamed), "npcplayers.command.renamed",
				definition.name(), newName);
	}

	private static int repeat(CommandContext<CommandSourceStack> ctx, String name, RepeatMode mode, int times) {
		CommandSourceStack source = ctx.getSource();
		NpcManager manager = manager(source);
		NpcDefinition definition = manager.store().get(name);
		if (definition == null) {
			return reportError(source, "npcplayers.error.npc_not_found");
		}
		Sequence current = selectedOrDefault(definition);
		List<FieldError> errors = saveSelected(manager, definition,
				new Sequence(current.name(), mode, times, current.steps()));
		return errors.isEmpty() ? reportSuccess(source, "npcplayers.command.repeat_set", name)
				: reportFieldError(source, errors.get(0));
	}

	// --- Secuencias -------------------------------------------------------------

	private static int sequenceList(CommandContext<CommandSourceStack> ctx, String name) {
		CommandSourceStack source = ctx.getSource();
		NpcDefinition definition = manager(source).store().get(name);
		if (definition == null) {
			return reportError(source, "npcplayers.error.npc_not_found");
		}
		sendSequenceLines(source, definition);
		return 1;
	}

	private static int sequenceOp(CommandContext<CommandSourceStack> ctx, String op, String newName) {
		CommandSourceStack source = ctx.getSource();
		NpcManager manager = manager(source);
		String npc = name(ctx);
		String sequence = sequence(ctx);
		return switch (op) {
			case "create" -> report(source, manager.createSequence(npc, sequence),
					"npcplayers.command.sequence.created", sequence, npc);
			case "rename" -> report(source, manager.renameSequence(npc, sequence, newName),
					"npcplayers.command.sequence.renamed", sequence, newName);
			case "delete" -> report(source, manager.deleteSequence(npc, sequence),
					"npcplayers.command.sequence.deleted", sequence, npc);
			default -> report(source, manager.selectSequence(npc, sequence),
					"npcplayers.command.sequence.selected", sequence, npc);
		};
	}

	private static void sendSequenceLines(CommandSourceStack source, NpcDefinition definition) {
		source.sendSuccess(() -> Component.translatable("npcplayers.command.sequence.header",
				definition.sequences().size()), false);
		if (definition.sequences().isEmpty()) {
			source.sendSuccess(() -> Component.translatable("npcplayers.command.sequence.empty"), false);
			return;
		}
		for (Sequence sequence : definition.sequences()) {
			String key = sequence.name().equals(definition.selected())
					? "npcplayers.command.sequence.entry_selected" : "npcplayers.command.sequence.entry";
			source.sendSuccess(() -> Component.translatable(key, sequence.name(), sequence.steps().size()), false);
		}
	}

	// --- Pasos ------------------------------------------------------------------

	private static int stepList(CommandContext<CommandSourceStack> ctx, String name) {
		CommandSourceStack source = ctx.getSource();
		NpcDefinition definition = manager(source).store().get(name);
		if (definition == null) {
			return reportError(source, "npcplayers.error.npc_not_found");
		}
		sendStepLines(source, selectedOrDefault(definition), "npcplayers.command.step.list.header");
		return 1;
	}

	private static int stepAdd(CommandContext<CommandSourceStack> ctx, String name, String json) {
		CommandSourceStack source = ctx.getSource();
		NpcManager manager = manager(source);
		NpcDefinition definition = manager.store().get(name);
		if (definition == null) {
			return reportError(source, "npcplayers.error.npc_not_found");
		}
		// Se avisa antes de mirar el JSON: en marcha no se puede editar
		if (manager.sequenceState(definition.name(), definition.selected()) == NpcRunState.RUNNING) {
			return reportError(source, "npcplayers.error.run.pause_first");
		}
		Step step;
		try {
			step = parseStep(json);
		} catch (RuntimeException e) {
			return reportError(source, "npcplayers.error.json");
		}
		NpcAction action = ActionRegistry.get(step.action());
		if (action == null) {
			return reportError(source, "npcplayers.error.unknown_action", step.action().toString());
		}
		String invalid = action.validate(step.params());
		if (invalid != null) {
			return reportError(source, invalid);
		}
		List<Step> steps = new ArrayList<>(selectedOrDefault(definition).steps());
		steps.add(step);
		return saveSteps(source, definition, steps, "npcplayers.command.step_added");
	}

	private static int stepRemove(CommandContext<CommandSourceStack> ctx, String name, int index) {
		CommandSourceStack source = ctx.getSource();
		NpcManager manager = manager(source);
		NpcDefinition definition = manager.store().get(name);
		if (definition == null) {
			return reportError(source, "npcplayers.error.npc_not_found");
		}
		List<Step> steps = new ArrayList<>(selectedOrDefault(definition).steps());
		if (index < 1 || index > steps.size()) {
			return reportError(source, "npcplayers.error.step_index");
		}
		steps.remove(index - 1);
		return saveSteps(source, definition, steps, "npcplayers.command.step_removed");
	}

	private static int stepMove(CommandContext<CommandSourceStack> ctx, String name, int from, int to) {
		CommandSourceStack source = ctx.getSource();
		NpcManager manager = manager(source);
		NpcDefinition definition = manager.store().get(name);
		if (definition == null) {
			return reportError(source, "npcplayers.error.npc_not_found");
		}
		List<Step> steps = new ArrayList<>(selectedOrDefault(definition).steps());
		if (from < 1 || from > steps.size() || to < 1 || to > steps.size()) {
			return reportError(source, "npcplayers.error.step_index");
		}
		Step moved = steps.remove(from - 1);
		steps.add(to - 1, moved);
		return saveSteps(source, definition, steps, "npcplayers.command.step_moved");
	}

	private static int stepClear(CommandContext<CommandSourceStack> ctx, String name) {
		CommandSourceStack source = ctx.getSource();
		NpcManager manager = manager(source);
		NpcDefinition definition = manager.store().get(name);
		if (definition == null) {
			return reportError(source, "npcplayers.error.npc_not_found");
		}
		if (definition.sequences().isEmpty()) {
			return reportError(source, "npcplayers.error.sequence.none");
		}
		return saveSteps(source, definition, List.of(), "npcplayers.command.step_cleared");
	}

	// --- Plantillas -------------------------------------------------------------

	private static int export(CommandContext<CommandSourceStack> ctx, String name) {
		CommandSourceStack source = ctx.getSource();
		NpcDefinition definition = manager(source).store().get(name);
		if (definition == null) {
			return reportError(source, "npcplayers.error.npc_not_found");
		}
		String template = TemplateCodec.encode(definition);
		if (template.length() > MAX_CHAT_TEMPLATE) {
			return reportError(source, "npcplayers.error.template.too_long_chat");
		}
		source.sendSuccess(() -> Component.translatable("npcplayers.command.export.template", template)
				.withStyle(ChatFormatting.GRAY), false);
		Component copy = Component.translatable("npcplayers.command.export.copy")
				.withStyle(style -> style.withClickEvent(new ClickEvent.CopyToClipboard(template)))
				.withStyle(ChatFormatting.GREEN);
		source.sendSuccess(() -> copy, false);
		return 1;
	}

	private static int importTemplate(CommandContext<CommandSourceStack> ctx, String input) {
		CommandSourceStack source = ctx.getSource();
		NpcManager manager = manager(source);
		String trimmed = input.trim();
		int space = firstWhitespace(trimmed);
		String templateText = space < 0 ? trimmed : trimmed.substring(0, space);
		String explicitName = space < 0 ? null : trimmed.substring(space + 1).trim();
		if (explicitName != null && explicitName.isEmpty()) {
			explicitName = null;
		}
		TemplateCodec.DecodeResult decoded = TemplateCodec.decode(templateText);
		if (!decoded.ok()) {
			return reportError(source, decoded.errorKey());
		}
		NpcDefinition decodedDefinition = decoded.def();
		if (explicitName == null && manager.store().contains(decodedDefinition.name())) {
			return reportError(source, "npcplayers.error.name_already_exists");
		}
		ServerPlayer player = source.getPlayer();
		String finalName = explicitName == null ? decodedDefinition.name() : explicitName;
		NpcDefinition definition = new NpcDefinition(finalName, decodedDefinition.position(),
				decodedDefinition.sequences(), decodedDefinition.selected(), player == null ? null : player.getUUID());
		List<FieldError> errors = manager.validateOnServer(null, definition);
		if (!errors.isEmpty()) {
			return reportFieldError(source, errors.get(0));
		}
		return report(source, manager.create(definition), "npcplayers.command.imported", finalName);
	}

	private static int duplicate(CommandContext<CommandSourceStack> ctx, String name, String newName) {
		CommandSourceStack source = ctx.getSource();
		NpcManager manager = manager(source);
		NpcDefinition definition = manager.store().get(name);
		if (definition == null) {
			return reportError(source, "npcplayers.error.npc_not_found");
		}
		NpcDefinition copy = new NpcDefinition(newName, definition.position(), definition.sequences(),
				definition.selected(), definition.owner());
		List<FieldError> errors = manager.validateOnServer(null, copy);
		if (!errors.isEmpty()) {
			return reportFieldError(source, errors.get(0));
		}
		return report(source, manager.create(copy), "npcplayers.command.duplicated", name, newName);
	}

	// --- Configuración ----------------------------------------------------------

	private static int config(CommandContext<CommandSourceStack> ctx) {
		CommandSourceStack source = ctx.getSource();
		ModConfig config = manager(source).config();
		source.sendSuccess(() -> Component.translatable("npcplayers.command.config.header"), false);
		source.sendSuccess(() -> Component.translatable("npcplayers.command.config.nonops", bool(config.nonOpsAllowed())),
				false);
		source.sendSuccess(() -> Component.translatable("npcplayers.command.config.prefix", config.prefix()), false);
		source.sendSuccess(() -> Component.translatable("npcplayers.command.config.color", config.color()), false);
		return 1;
	}

	private static int configNonOps(CommandContext<CommandSourceStack> ctx, boolean value) {
		CommandSourceStack source = ctx.getSource();
		NpcManager manager = manager(source);
		ModConfig current = manager.config();
		manager.setConfig(new ModConfig(value, current.prefix(), current.color()));
		return reportSuccess(source, "npcplayers.command.config.nonops_set", bool(value));
	}

	private static int configPrefix(CommandContext<CommandSourceStack> ctx, String prefix) {
		CommandSourceStack source = ctx.getSource();
		if (!ModConfig.isValidPrefix(prefix)) {
			return reportError(source, "npcplayers.error.config.prefix");
		}
		NpcManager manager = manager(source);
		ModConfig current = manager.config();
		manager.setConfig(new ModConfig(current.nonOpsAllowed(), prefix, current.color()));
		return reportSuccess(source, "npcplayers.command.config.prefix_set", prefix);
	}

	private static int configColor(CommandContext<CommandSourceStack> ctx, String color) {
		CommandSourceStack source = ctx.getSource();
		if (!ModConfig.isValidColor(color)) {
			return reportError(source, "npcplayers.error.config.color");
		}
		NpcManager manager = manager(source);
		ModConfig current = manager.config();
		manager.setConfig(new ModConfig(current.nonOpsAllowed(), current.prefix(), ModConfig.normalizeColor(color)));
		return reportSuccess(source, "npcplayers.command.config.color_set", ModConfig.normalizeColor(color));
	}

	// --- Utilidades -------------------------------------------------------------

	/** La elegida o, si el NPC no tiene ninguna, una «Secuencia 1» vacía todavía sin crear. */
	private static Sequence selectedOrDefault(NpcDefinition definition) {
		Sequence selected = definition.selectedSequence();
		return selected == null ? Sequence.empty() : selected;
	}

	/** Guarda la elegida con la misma regla que el gestor, creando antes «Secuencia 1» si no hay ninguna. */
	private static List<FieldError> saveSelected(NpcManager manager, NpcDefinition definition, Sequence sequence) {
		if (definition.sequences().isEmpty()) {
			String error = manager.createSequence(definition.name(), sequence.name());
			if (error != null) {
				return List.of(new FieldError("", error));
			}
		}
		return manager.saveSequence(definition.name(), sequence.name(), sequence);
	}

	private static int saveSteps(CommandSourceStack source, NpcDefinition definition, List<Step> steps,
			String successKey) {
		Sequence current = selectedOrDefault(definition);
		List<FieldError> errors = saveSelected(manager(source), definition,
				new Sequence(current.name(), current.repeat(), current.times(), steps));
		return errors.isEmpty() ? reportSuccess(source, successKey, definition.name())
				: reportFieldError(source, errors.get(0));
	}

	private static SavedPosition positionOf(CommandSourceStack source) {
		Vec3 position = source.getPosition();
		Vec2 rotation = source.getRotation();
		return SavedPosition.normalized(position.x, position.y, position.z, rotation.y, rotation.x,
				source.getLevel().dimension().identifier().toString());
	}

	private static Step parseStep(String json) {
		JsonElement root = JsonParser.parseString(json);
		if (!root.isJsonObject()) {
			throw new IllegalArgumentException("No es un objeto");
		}
		JsonObject object = root.getAsJsonObject();
		JsonElement actionElement = object.get("action");
		if (actionElement == null || !actionElement.isJsonPrimitive()) {
			throw new IllegalArgumentException("Falta action");
		}
		Identifier action = Identifier.tryParse(actionElement.getAsString());
		if (action == null) {
			throw new IllegalArgumentException("Action inválida");
		}
		JsonElement params = object.get("params");
		JsonObject paramsObject = params != null && params.isJsonObject()
				? params.getAsJsonObject().deepCopy() : new JsonObject();
		return new Step(action, paramsObject);
	}

	private static void sendStepLines(CommandSourceStack source, Sequence sequence, String headerKey) {
		List<Step> steps = sequence.steps();
		source.sendSuccess(() -> Component.translatable(headerKey, steps.size()), false);
		if (steps.isEmpty()) {
			source.sendSuccess(() -> Component.translatable("npcplayers.command.step.list.empty"), false);
			return;
		}
		for (int i = 0; i < steps.size(); i++) {
			int number = i + 1;
			Step step = steps.get(i);
			NpcAction action = ActionRegistry.get(step.action());
			if (action == null) {
				String id = String.valueOf(step.action());
				source.sendSuccess(() -> Component.translatable("npcplayers.command.step.list.unavailable", number, id)
						.withStyle(ChatFormatting.RED), false);
			} else {
				Component description = action.describe(step.params());
				source.sendSuccess(() -> Component.translatable("npcplayers.command.step.list.entry", number,
						description), false);
			}
		}
	}

	private static Component repeatLine(Sequence sequence) {
		return switch (sequence.repeat()) {
			case ONCE -> Component.translatable("npcplayers.command.info.repeat.once");
			case FOREVER -> Component.translatable("npcplayers.command.info.repeat.forever");
			case TIMES -> Component.translatable("npcplayers.command.info.repeat.times", sequence.times());
		};
	}

	private static Component bool(boolean value) {
		return Component.translatable(value ? "npcplayers.common.yes" : "npcplayers.common.no");
	}

	private static String format(double value) {
		return String.format(Locale.ROOT, "%.1f", value);
	}

	private static int firstWhitespace(String text) {
		for (int i = 0; i < text.length(); i++) {
			if (Character.isWhitespace(text.charAt(i))) {
				return i;
			}
		}
		return -1;
	}

	private static int reportFieldError(CommandSourceStack source, FieldError error) {
		return reportError(source, error.key(), error.args().toArray());
	}

	private static int reportError(CommandSourceStack source, @Nullable String errorKey, Object... args) {
		if (errorKey == null) {
			return 0;
		}
		source.sendFailure(Component.translatable(errorKey, args));
		return 0;
	}

	private static int reportSuccess(CommandSourceStack source, String successKey, Object... args) {
		source.sendSuccess(() -> Component.translatable(successKey, args).withStyle(ChatFormatting.GREEN), true);
		return 1;
	}

	private static int report(CommandSourceStack source, @Nullable String errorKey, String successKey, Object... args) {
		return errorKey != null ? reportError(source, errorKey) : reportSuccess(source, successKey, args);
	}

	// --- Autocompletado ---------------------------------------------------------

	private enum NameFilter {
		ALL,
		DISCONNECTED,
		CONNECTED,
		RUNNING,
		PAUSED,
		ACTIVE
	}

	private static SuggestionProvider<CommandSourceStack> suggestNames(NameFilter filter) {
		return SuggestionProviders.serverOnly((server, ctx, builder) -> {
			NpcManager manager = NpcManager.get(server);
			List<String> names = new ArrayList<>();
			for (NpcDefinition definition : manager.store().all()) {
				if (accepts(manager, definition, filter)) {
					names.add(definition.name());
				}
			}
			return SuggestionContext.suggest(names.stream(), builder);
		});
	}

	private static boolean accepts(NpcManager manager, NpcDefinition definition, NameFilter filter) {
		NpcPlayer npc = manager.online(definition.name());
		boolean online = npc != null;
		SequenceRunner runner = npc == null ? null : manager.runner(npc);
		boolean running = runner != null && runner.state() == NpcRunState.RUNNING;
		boolean paused = runner != null && runner.state() == NpcRunState.PAUSED;
		return switch (filter) {
			case ALL -> true;
			case DISCONNECTED -> !online;
			case CONNECTED -> online;
			case RUNNING -> running;
			case PAUSED -> paused;
			case ACTIVE -> running || paused;
		};
	}
}
