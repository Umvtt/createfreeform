package dev.freeform.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.contraptions.ContraptionCollider;
import com.simibubi.create.foundation.collision.CollisionList;
import com.simibubi.create.foundation.collision.ContinuousOBBCollider.CollisionResponse;
import com.simibubi.create.foundation.collision.OrientedBB;

import net.minecraft.world.phys.Vec3;

/**
 * Create 6.0.10 stops the game when the middle of an entity lies exactly on the middle of a block of a moving build
 * (its issue 10218), and does so again each time the world is opened. Only when that happens, look once more from a hair
 * further on. Not required, so that a Create version that changes this place still starts.
 */
@Mixin(ContraptionCollider.class)
public class ContraptionColliderMixin {
	@WrapOperation(method = "collideEntities", require = 0, at = @At(value = "INVOKE",
		target = "Lcom/simibubi/create/foundation/collision/ContinuousOBBCollider;collideMany(Lcom/simibubi/create/foundation/collision/CollisionList;Lcom/simibubi/create/foundation/collision/CollisionList;Lcom/simibubi/create/foundation/collision/OrientedBB;Lnet/minecraft/world/phys/Vec3;FZ)Lcom/simibubi/create/foundation/collision/ContinuousOBBCollider$CollisionResponse;"))
	private static CollisionResponse freeform$retryBesideTheExactMiddle(CollisionList colliders, CollisionList dense,
		OrientedBB box, Vec3 motion, float maxStep, boolean horizontalPass, Operation<CollisionResponse> original) {
		try {
			return original.call(colliders, dense, box, motion, maxStep, horizontalPass);
		} catch (NullPointerException first) {
			box.move(new Vec3(1.1E-5, 1.3E-5, 1.7E-5));
			try {
				return original.call(colliders, dense, box, motion, maxStep, horizontalPass);
			} catch (NullPointerException second) {
				CollisionResponse nothing = new CollisionResponse();
				nothing.collisionResponse = Vec3.ZERO;
				nothing.normal = Vec3.ZERO;
				nothing.location = Vec3.ZERO;
				nothing.temporalResponse = 1;
				return nothing;
			}
		}
	}
}
