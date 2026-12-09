package com.pey.npcplayers.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.pey.npcplayers.model.NpcDefinition;
import com.pey.npcplayers.model.SavedPosition;
import com.pey.npcplayers.model.Sequence;
import com.pey.npcplayers.npc.NpcManager;
import com.pey.npcplayers.npc.SpawnResult;
import java.util.List;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Comandos mínimos de la fase 2 (se completan en la fase 4). */
public final class NpcCommand {
	private NpcCommand() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
				register(dispatcher));
	}

	private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("npc")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("create")
						.then(Commands.argument("name", StringArgumentType.word())
								.executes(ctx -> create(ctx, StringArgumentType.getString(ctx, "name")))))
				.then(Commands.literal("spawn")
						.then(Commands.argument("name", StringArgumentType.word())
								.executes(ctx -> spawn(ctx, StringArgumentType.getString(ctx, "name"), false))
								.then(Commands.literal("here")
										.executes(ctx -> spawn(ctx, StringArgumentType.getString(ctx, "name"), true)))
								.then(Commands.literal("saved")
										.executes(ctx -> spawn(ctx, StringArgumentType.getString(ctx, "name"), false)))))
				.then(Commands.literal("despawn")
						.then(Commands.argument("name", StringArgumentType.word())
								.executes(ctx -> despawn(ctx, StringArgumentType.getString(ctx, "name")))))
				.then(Commands.literal("delete")
						.then(Commands.argument("name", StringArgumentType.word())
								.executes(ctx -> delete(ctx, StringArgumentType.getString(ctx, "name")))))
				.then(Commands.literal("list").executes(NpcCommand::list)));
	}

	private static int create(CommandContext<CommandSourceStack> ctx, String name) throws CommandSyntaxException {
		CommandSourceStack source = ctx.getSource();
		ServerPlayer player = source.getPlayerOrException();
		NpcManager manager = NpcManager.get(source.getServer());
		SavedPosition position = new SavedPosition(
				player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot(),
				source.getLevel().dimension().identifier().toString());
		String error = manager.create(new NpcDefinition(name, position, Sequence.empty(), player.getUUID()));
		return report(source, error, "npcplayers.command.created", name);
	}

	private static int spawn(CommandContext<CommandSourceStack> ctx, String name, boolean here) {
		CommandSourceStack source = ctx.getSource();
		NpcManager manager = NpcManager.get(source.getServer());
		SavedPosition position = null;
		if (here) {
			Vec3 pos = source.getPosition();
			Vec2 rotation = source.getRotation();
			position = new SavedPosition(pos.x, pos.y, pos.z, rotation.y, rotation.x,
					source.getLevel().dimension().identifier().toString());
		}
		SpawnResult result = manager.spawn(name, position);
		return report(source, result.errorKey(), "npcplayers.command.spawned", name);
	}

	private static int despawn(CommandContext<CommandSourceStack> ctx, String name) {
		CommandSourceStack source = ctx.getSource();
		NpcManager manager = NpcManager.get(source.getServer());
		return manager.despawn(name)
				? report(source, null, "npcplayers.command.despawned", name)
				: report(source, "npcplayers.error.npc_not_online", "npcplayers.command.despawned", name);
	}

	private static int delete(CommandContext<CommandSourceStack> ctx, String name) {
		CommandSourceStack source = ctx.getSource();
		NpcManager manager = NpcManager.get(source.getServer());
		return report(source, manager.delete(name), "npcplayers.command.deleted", name);
	}

	private static int list(CommandContext<CommandSourceStack> ctx) {
		CommandSourceStack source = ctx.getSource();
		NpcManager manager = NpcManager.get(source.getServer());
		List<NpcDefinition> definitions = manager.store().all();
		if (definitions.isEmpty()) {
			source.sendSuccess(() -> Component.translatable("npcplayers.command.list.empty"), false);
			return 0;
		}
		source.sendSuccess(() -> Component.translatable("npcplayers.command.list.header", definitions.size()), false);
		for (NpcDefinition definition : definitions) {
			boolean online = manager.online(definition.name()) != null;
			source.sendSuccess(() -> Component.translatable("npcplayers.command.list.entry", definition.name(),
					Component.translatable(online ? "npcplayers.command.online" : "npcplayers.command.offline")), false);
		}
		return definitions.size();
	}

	private static int report(CommandSourceStack source, @Nullable String errorKey, String successKey, Object... args) {
		if (errorKey != null) {
			source.sendFailure(Component.translatable(errorKey));
			return 0;
		}
		source.sendSuccess(() -> Component.translatable(successKey, args), true);
		return 1;
	}
}
