package com.pey.npcplayers.action.builtin;

import com.google.gson.JsonObject;
import com.pey.npcplayers.action.ActionContext;
import com.pey.npcplayers.action.NpcAction;
import com.pey.npcplayers.action.ParamField;
import com.pey.npcplayers.action.StepResult;
import com.pey.npcplayers.npc.NpcPlayer;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class BlockAction implements NpcAction {
	private static final double REACH = 4.5;
	private static final int BREAK_TIMEOUT_TICKS = 600;
	private static final List<String> OPS = List.of("break", "place");

	@Override
	public Identifier id() {
		return Identifier.fromNamespaceAndPath("npcplayers", "block");
	}

	@Override
	public JsonObject defaultParams() {
		JsonObject params = new JsonObject();
		params.addProperty("op", "break");
		params.addProperty("x", 0);
		params.addProperty("y", 0);
		params.addProperty("z", 0);
		return params;
	}

	@Override
	public List<ParamField> fields() {
		return List.of(
				ParamField.choice("op", "break", "place"),
				ParamField.integer("x"),
				ParamField.integer("y"),
				ParamField.integer("z")
		);
	}

	@Override
	public Component describe(JsonObject params) {
		String op = Params.getString(params, "op", "break");
		return Component.translatable("npcplayers.step.block." + op,
				Params.getInt(params, "x", 0),
				Params.getInt(params, "y", 0),
				Params.getInt(params, "z", 0));
	}

	@Override
	public @Nullable String validate(JsonObject params) {
		String op = Params.getString(params, "op", "break");
		return Params.oneOf(op, OPS) ? null : "npcplayers.error.block.op";
	}

	@Override
	public void start(ActionContext ctx, JsonObject params) {
	}

	@Override
	public StepResult tick(ActionContext ctx, JsonObject params) {
		BlockPos pos = target(params);
		ctx.input().lookAt(Vec3.atCenterOf(pos));
		if (Params.getString(params, "op", "break").equals("place")) {
			return place(ctx, pos);
		}
		return breakBlock(ctx, pos);
	}

	@Override
	public void stop(ActionContext ctx) {
		ctx.input().abortMining();
	}

	private static StepResult breakBlock(ActionContext ctx, BlockPos pos) {
		NpcPlayer npc = ctx.npc();
		ServerLevel level = npc.level();
		if (ctx.ticksInStep() > BREAK_TIMEOUT_TICKS) {
			ctx.input().abortMining();
			return StepResult.failed("npcplayers.error.run.timeout");
		}
		BlockState state = level.getBlockState(pos);
		if (state.isAir()) {
			ctx.input().clearMining();
			return StepResult.DONE;
		}
		if (new AABB(pos).distanceToSqr(npc.getEyePosition()) > REACH * REACH) {
			ctx.input().abortMining();
			return StepResult.failed("npcplayers.error.run.out_of_reach");
		}
		if (ctx.input().miningPos() != null && !ctx.input().miningPos().equals(pos)) {
			ctx.input().abortMining();
		}
		if (ctx.input().miningPos() == null) {
			npc.gameMode.handleBlockBreakAction(
					pos, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, Direction.UP, level.getMaxY(), -1);
			if (state.getDestroyProgress(npc, level, pos) >= 1.0F) {
				level.destroyBlockProgress(-1, pos, -1);
				return level.getBlockState(pos).isAir() ? StepResult.DONE : StepResult.RUNNING;
			}
			ctx.input().startMining(pos);
		} else {
			float progress = ctx.input().miningProgress() + state.getDestroyProgress(npc, level, pos);
			if (progress >= 1.0F) {
				npc.gameMode.handleBlockBreakAction(
						pos, ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK, Direction.UP, level.getMaxY(), -1);
				ctx.input().clearMining();
				level.destroyBlockProgress(-1, pos, -1);
				return level.getBlockState(pos).isAir() ? StepResult.DONE : StepResult.RUNNING;
			}
			ctx.input().setMiningProgress(progress);
			level.destroyBlockProgress(-1, pos, (int) (progress * 10.0F));
		}
		npc.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
		npc.resetLastActionTime();
		return StepResult.RUNNING;
	}

	private static StepResult place(ActionContext ctx, BlockPos pos) {
		NpcPlayer npc = ctx.npc();
		ServerLevel level = npc.level();
		BlockState state = level.getBlockState(pos);
		if (!state.isAir() && !state.canBeReplaced()) {
			return StepResult.DONE;
		}
		if (new AABB(pos).distanceToSqr(npc.getEyePosition()) > REACH * REACH) {
			return StepResult.failed("npcplayers.error.run.out_of_reach");
		}
		if (npc.getMainHandItem().isEmpty()) {
			return StepResult.failed("npcplayers.error.run.cannot_place");
		}

		for (Direction face : Direction.values()) {
			BlockPos neighbour = pos.relative(face.getOpposite());
			BlockState neighbourState = level.getBlockState(neighbour);
			if (neighbourState.isAir() || !neighbourState.isFaceSturdy(level, neighbour, face)) {
				continue;
			}
			BlockHitResult hit = new BlockHitResult(
					Vec3.atCenterOf(neighbour).relative(face, 0.5), face, neighbour, false);
			InteractionResult result = npc.gameMode.useItemOn(
					npc, level, npc.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
			if (result.consumesAction()) {
				BlockState after = level.getBlockState(pos);
				return !after.isAir() && !after.canBeReplaced() ? StepResult.DONE : StepResult.failed("npcplayers.error.run.cannot_place");
			}
		}
		return StepResult.failed("npcplayers.error.run.cannot_place");
	}

	private static BlockPos target(JsonObject params) {
		return new BlockPos(
				Params.getInt(params, "x", 0),
				Params.getInt(params, "y", 0),
				Params.getInt(params, "z", 0));
	}
}
