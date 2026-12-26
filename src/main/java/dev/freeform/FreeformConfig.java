package dev.freeform;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;

/** Limits for the whole world. The server sends them to everyone who plays on it. */
public class FreeformConfig {
	public static final ModConfigSpec SPEC;

	public static final IntValue MAX_DISTANCE;
	public static final IntValue MAX_POINTS;
	public static final DoubleValue MAX_SPEED;
	public static final DoubleValue MAX_EDGE_SPEED;

	static {
		ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
		MAX_DISTANCE = builder.comment("Most blocks between two points of a route.")
			.defineInRange("maxDistance", 64, 4, 256);
		MAX_POINTS = builder.comment("Most points on one route, the drive included.")
			.defineInRange("maxPoints", 256, 2, 1024);
		MAX_SPEED = builder.comment("Most blocks per tick a build may move, whatever its drive and modules say. 1 is 20 blocks per second.")
			.defineInRange("maxSpeed", 1.0, 0.05, 4.0);
		MAX_EDGE_SPEED = builder.comment("Most blocks per tick that turning may move the far end of a build. Large builds turn slower because of this.")
			.defineInRange("maxEdgeSpeed", 0.5, 0.05, 2.0);
		SPEC = builder.build();
	}

	private FreeformConfig() {}
}
