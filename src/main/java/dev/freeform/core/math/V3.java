package dev.freeform.core.math;

/** A point or direction. This package has no Minecraft in it, so it can be tested on its own. */
public record V3(double x, double y, double z) {
	public static final V3 ZERO = new V3(0, 0, 0);

	public V3 add(V3 o) {
		return new V3(x + o.x, y + o.y, z + o.z);
	}

	public V3 sub(V3 o) {
		return new V3(x - o.x, y - o.y, z - o.z);
	}

	public V3 scale(double s) {
		return new V3(x * s, y * s, z * s);
	}

	public double length() {
		return Math.sqrt(x * x + y * y + z * z);
	}

	public double distance(V3 o) {
		return sub(o).length();
	}

	public V3 lerp(V3 o, double t) {
		return new V3(x + (o.x - x) * t, y + (o.y - y) * t, z + (o.z - z) * t);
	}
}
