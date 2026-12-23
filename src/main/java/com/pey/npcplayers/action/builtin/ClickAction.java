package com.pey.npcplayers.action.builtin;

import com.google.gson.JsonObject;
import com.pey.npcplayers.action.ActionContext;
import com.pey.npcplayers.action.NpcAction;
import com.pey.npcplayers.action.ParamField;
import com.pey.npcplayers.action.StepResult;
import com.pey.npcplayers.npc.NpcPlayer;
import com.pey.npcplayers.run.NpcInput;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class ClickAction implements NpcAction {
	private static final String COOLDOWN_KEY = "useCooldown";
	private static final String BREAK_POS_KEY = "breakPos";
	private static final List<String> BUTTONS = List.of("attack", "use");
	private static final List<String> FREQUENCIES = List.of("once", "continuous", "interval", "until_broken");

	@Override
	public Identifier id() {
		return Identifier.fromNamespaceAndPath("npcplayers", "click");
	}

	@Override
	public JsonObject defaultParams() {
		JsonObject params = new JsonObject();
		params.addProperty("button", "use");
		params.addProperty("frequency", "once");
		params.addProperty("interval", 20);
		params.addProperty("unlimited", false);
		params.addProperty("durationTicks", 200);
		return params;
	}

	@Override
	public List<ParamField> fields() {
		return List.of(
				ParamField.choice("button", "attack", "use"),
				ParamField.choice("frequency", "once", "continuous", "interval", "until_broken"),
				// Duración antes que intervalo: al pasar de «Continua» a «Cada N ticks» no se mueve
				ParamField.bool("unlimited").showIf("frequency", "continuous", "interval"),
				ParamField.integer("durationTicks").showIf("unlimited", "false"),
				ParamField.integer("interval").showIf("frequency", "interval")
		);
	}

	@Override
	public Component describe(JsonObject params) {
		String frequency = Params.getString(params, "frequency", "once");
		String button = Params.getString(params, "button", "use");
		boolean unlimited = (frequency.equals("continuous") || frequency.equals("interval"))
				&& Params.getBool(params, "unlimited", false);
		return Component.translatable("npcplayers.step.click." + frequency + (unlimited ? "_unlimited" : ""),
				Params.translated("npcplayers.button." + button),
				Params.getInt(params, "interval", 20),
				Params.getInt(params, "durationTicks", 200));
	}

	@Override
	public @Nullable String validate(JsonObject params) {
		String button = Params.getString(params, "button", "use");
		if (!Params.oneOf(button, BUTTONS)) {
			return "npcplayers.error.click.button";
		}
		String frequency = Params.getString(params, "frequency", "once");
		if (!Params.oneOf(frequency, FREQUENCIES)) {
			return "npcplayers.error.click.frequency";
		}
		if (frequency.equals("until_broken") && !button.equals("attack")) {
			return "npcplayers.error.click.until_broken";
		}
		if (Params.getInt(params, "interval", 20) < 1) {
			return "npcplayers.error.click.interval";
		}
		if ((frequency.equals("continuous") || frequency.equals("interval"))
				&& !Params.getBool(params, "unlimited", false)
				&& Params.getInt(params, "durationTicks", 200) < 1) {
			return "npcplayers.error.click.duration";
		}
		return null;
	}

	@Override
	public void start(ActionContext ctx, JsonObject params) {
	}

	@Override
	public StepResult tick(ActionContext ctx, JsonObject params) {
		String frequency = Params.getString(params, "frequency", "once");
		String button = Params.getString(params, "button", "use");
		if (frequency.equals("once")) {
			click(ctx, button);
			releaseUsing(ctx);
			// Un clic suelta el botón: si era un ataque a un bloque, no se sigue minando.
			ctx.input().abortMining();
			return StepResult.DONE;
		}
		if (frequency.equals("until_broken")) {
			return attackUntilBroken(ctx);
		}
		boolean unlimited = Params.getBool(params, "unlimited", false);
		int duration = Params.getInt(params, "durationTicks", 200);
		int tick = ctx.ticksInStep();
		int interval = frequency.equals("interval") ? Params.getInt(params, "interval", 20) : 1;
		if ((unlimited || tick <= duration) && tick % interval == 0) {
			click(ctx, button);
		}
		if (!unlimited && tick >= duration) {
			releaseUsing(ctx);
			ctx.input().abortMining();
			return StepResult.DONE;
		}
		return StepResult.RUNNING;
	}

	@Override
	public void stop(ActionContext ctx) {
		releaseUsing(ctx);
		ctx.input().abortMining();
	}

	/** Pica el bloque que mira al empezar el paso y acaba justo cuando se rompe. */
	private static StepResult attackUntilBroken(ActionContext ctx) {
		NpcPlayer npc = ctx.npc();
		HitResult hit = target(npc);
		BlockPos pos = ctx.state().get(BREAK_POS_KEY) instanceof BlockPos stored ? stored : null;
		if (pos == null) {
			if (hit.getType() != HitResult.Type.BLOCK) {
				return StepResult.failed("npcplayers.error.run.no_block");
			}
			pos = ((BlockHitResult) hit).getBlockPos();
			ctx.state().put(BREAK_POS_KEY, pos);
		}
		BlockState state = npc.level().getBlockState(pos);
		if (state.isAir()) {
			ctx.input().clearMining();
			return StepResult.DONE;
		}
		// Si ha dejado de apuntarlo (se ha movido o girado) o no se puede romper, se pausa con motivo
		if (hit.getType() != HitResult.Type.BLOCK || !((BlockHitResult) hit).getBlockPos().equals(pos)) {
			ctx.input().abortMining();
			return StepResult.failed("npcplayers.error.run.no_block");
		}
		if (state.getDestroyProgress(npc, npc.level(), pos) <= 0.0F) {
			ctx.input().abortMining();
			return StepResult.failed("npcplayers.error.run.unbreakable");
		}
		mineBlock(ctx, (BlockHitResult) hit);
		return npc.level().getBlockState(pos).isAir() ? StepResult.DONE : StepResult.RUNNING;
	}

	private static void click(ActionContext ctx, String button) {
		if (button.equals("attack")) {
			attack(ctx);
		} else {
			use(ctx);
		}
	}

	private static void attack(ActionContext ctx) {
		NpcPlayer npc = ctx.npc();
		HitResult hit = target(npc);
		if (hit.getType() == HitResult.Type.ENTITY) {
			Entity entity = ((EntityHitResult) hit).getEntity();
			npc.attack(entity);
			npc.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
			npc.resetAttackStrengthTicker();
			npc.resetLastActionTime();
		} else if (hit.getType() == HitResult.Type.BLOCK) {
			mineBlock(ctx, (BlockHitResult) hit);
		} else {
			npc.resetLastActionTime();
			npc.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
		}
	}

	/** Minado progresivo con handleBlockBreakAction, como EntityPlayerActionPack. */
	private static void mineBlock(ActionContext ctx, BlockHitResult hit) {
		NpcPlayer npc = ctx.npc();
		ServerLevel level = npc.level();
		BlockPos pos = hit.getBlockPos();
		BlockState state = level.getBlockState(pos);
		NpcInput input = ctx.input();
		if (state.isAir()) {
			input.clearMining();
			return;
		}
		if (npc.blockActionRestricted(level, pos, npc.gameMode.getGameModeForPlayer())) {
			return;
		}
		if (input.miningPos() != null && !input.miningPos().equals(pos)) {
			input.abortMining();
		}
		if (input.miningPos() == null) {
			npc.gameMode.handleBlockBreakAction(
					pos, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, hit.getDirection(), level.getMaxY(), -1);
			if (state.getDestroyProgress(npc, level, pos) < 1.0F) {
				input.startMining(pos);
			}
		} else {
			float progress = input.miningProgress() + state.getDestroyProgress(npc, level, pos);
			if (progress >= 1.0F) {
				npc.gameMode.handleBlockBreakAction(
						pos, ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK, hit.getDirection(), level.getMaxY(), -1);
				input.clearMining();
				level.destroyBlockProgress(-1, pos, -1);
			} else {
				input.setMiningProgress(progress);
				level.destroyBlockProgress(-1, pos, (int) (progress * 10.0F));
			}
		}
		npc.resetLastActionTime();
		npc.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
	}

	private static void use(ActionContext ctx) {
		NpcPlayer npc = ctx.npc();
		if (npc.isUsingItem()) {
			// Mantener el uso (comer, arco) como Carpet.
			return;
		}
		int cooldown = cooldown(ctx);
		if (cooldown > 0) {
			ctx.state().put(COOLDOWN_KEY, cooldown - 1);
			return;
		}
		HitResult hit = target(npc);
		for (InteractionHand hand : InteractionHand.values()) {
			if (hit.getType() == HitResult.Type.BLOCK) {
				BlockHitResult blockHit = (BlockHitResult) hit;
				BlockPos pos = blockHit.getBlockPos();
				if (npc.level().mayInteract(npc, pos)) {
					InteractionResult result = npc.gameMode.useItemOn(
							npc, npc.level(), npc.getItemInHand(hand), hand, blockHit);
					if (result instanceof InteractionResult.Success success) {
						if (success.swingSource() == InteractionResult.SwingSource.SERVER_ONLY) {
							npc.swing(hand, SwingAnimation.DEFAULT, true);
						}
						ctx.state().put(COOLDOWN_KEY, 3);
						return;
					}
				}
			} else if (hit.getType() == HitResult.Type.ENTITY) {
				EntityHitResult entityHit = (EntityHitResult) hit;
				Entity entity = entityHit.getEntity();
				Vec3 relative = entityHit.getLocation().subtract(entity.getX(), entity.getY(), entity.getZ());
				if (npc.interactOn(entity, hand, relative).consumesAction()) {
					ctx.state().put(COOLDOWN_KEY, 3);
					return;
				}
			}
			if (npc.gameMode.useItem(npc, npc.level(), npc.getItemInHand(hand), hand).consumesAction()) {
				ctx.state().put(COOLDOWN_KEY, 3);
				return;
			}
		}
	}

	private static int cooldown(ActionContext ctx) {
		return ctx.state().get(COOLDOWN_KEY) instanceof Integer value ? value : 0;
	}

	private static void releaseUsing(ActionContext ctx) {
		if (ctx.npc().isUsingItem()) {
			ctx.npc().releaseUsingItem();
		}
		ctx.state().remove(COOLDOWN_KEY);
	}

	/** Rayo desde los ojos: primero bloques y, si hay algo más cerca, entidades. */
	private static HitResult target(NpcPlayer npc) {
		double reach = npc.isCreative() ? 5.0 : 4.5;
		Vec3 from = npc.getEyePosition();
		Vec3 to = from.add(npc.getViewVector(1.0F).scale(reach));
		BlockHitResult blockHit = npc.level().clip(
				new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, npc));
		double maxDistanceSq = reach * reach;
		if (blockHit != null) {
			maxDistanceSq = blockHit.getLocation().distanceToSqr(from);
		}
		Entity best = null;
		Vec3 bestPos = null;
		double bestDistanceSq = maxDistanceSq;
		AABB box = npc.getBoundingBox().expandTowards(to.subtract(from)).inflate(1.0);
		for (Entity entity : npc.level().getEntities(npc, box, entity -> entity.isPickable() && !entity.isSpectator())) {
			AABB entityBox = entity.getBoundingBox().inflate(entity.getPickRadius());
			if (entityBox.contains(from)) {
				best = entity;
				bestPos = from;
				break;
			}
			Optional<Vec3> hit = entityBox.clip(from, to);
			if (hit.isPresent()) {
				double distance = from.distanceToSqr(hit.get());
				if (distance < bestDistanceSq) {
					bestDistanceSq = distance;
					best = entity;
					bestPos = hit.get();
				}
			}
		}
		if (best != null) {
			return new EntityHitResult(best, bestPos);
		}
		return blockHit != null ? blockHit : BlockHitResult.miss(to, Direction.fromYRot(npc.getYRot()), BlockPos.containing(to));
	}
}
