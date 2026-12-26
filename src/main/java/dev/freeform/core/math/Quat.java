package dev.freeform.core.math;

/** A rotation. Right-handed, like Create's angles. */
public record Quat(double x, double y, double z, double w) {
	public static final Quat IDENTITY = new Quat(0, 0, 0, 1);

	/** @param axis 0 = x, 1 = y, 2 = z */
	public static Quat about(int axis, double degrees) {
		double half = Math.toRadians(degrees) / 2;
		double s = Math.sin(half);
		return new Quat(axis == 0 ? s : 0, axis == 1 ? s : 0, axis == 2 ? s : 0, Math.cos(half));
	}

	/** This rotation applied after {@code o}. */
	public Quat mul(Quat o) {
		return new Quat(
			w * o.x + x * o.w + y * o.z - z * o.y,
			w * o.y - x * o.z + y * o.w + z * o.x,
			w * o.z + x * o.y - y * o.x + z * o.w,
			w * o.w - x * o.x - y * o.y - z * o.z).normalized();
	}

	public Quat inverse() {
		return new Quat(-x, -y, -z, w);
	}

	public Quat normalized() {
		double l = Math.sqrt(x * x + y * y + z * z + w * w);
		return l < 1e-12 ? IDENTITY : new Quat(x / l, y / l, z / l, w / l);
	}

	public V3 rotate(V3 v) {
		double tx = 2 * (y * v.z() - z * v.y());
		double ty = 2 * (z * v.x() - x * v.z());
		double tz = 2 * (x * v.y() - y * v.x());
		return new V3(
			v.x() + w * tx + y * tz - z * ty,
			v.y() + w * ty + z * tx - x * tz,
			v.z() + w * tz + x * ty - y * tx);
	}

	/** Shortest way from this to {@code o}. */
	public Quat slerp(Quat o, double t) {
		double dot = x * o.x + y * o.y + z * o.z + w * o.w;
		double sign = dot < 0 ? -1 : 1;
		dot = Math.abs(dot);
		double a = 1 - t;
		double b = t;
		if (dot < 0.9995) {
			double theta = Math.acos(dot);
			double sin = Math.sin(theta);
			a = Math.sin((1 - t) * theta) / sin;
			b = Math.sin(t * theta) / sin;
		}
		b *= sign;
		return new Quat(x * a + o.x * b, y * a + o.y * b, z * a + o.z * b, w * a + o.w * b).normalized();
	}

	/** Degrees between the two orientations. */
	public double angleTo(Quat o) {
		double dot = Math.min(1, Math.abs(x * o.x + y * o.y + z * o.z + w * o.w));
		return Math.toDegrees(2 * Math.acos(dot));
	}

	public boolean near(Quat o) {
		return angleTo(o) < 0.05;
	}

	/**
	 * Degrees about x, then y, then z, so that Create's collision matrix describes this same rotation.
	 * A build that only turns on the spot like a carousel gives 0 for x and z.
	 */
	public float[] toEulerXYZ() {
		double r02 = 2 * (x * z + w * y);
		double r00 = 1 - 2 * (y * y + z * z);
		double r11 = 1 - 2 * (x * x + z * z);
		if (r11 > 1 - 1e-8)
			return new float[] { 0, (float) Math.toDegrees(Math.atan2(r02, r00)), 0 };

		double r20 = 2 * (x * z - w * y);
		if (Math.abs(r20) > 1 - 1e-9) {
			double r01 = 2 * (x * y - w * z);
			return new float[] { 0, r20 < 0 ? 90 : -90, (float) Math.toDegrees(Math.atan2(-r01, r11)) };
		}
		double r10 = 2 * (x * y + w * z);
		double r21 = 2 * (y * z + w * x);
		double r22 = 1 - 2 * (x * x + y * y);
		double ex = Math.toDegrees(Math.atan2(r21, r22));
		double ey = Math.toDegrees(Math.asin(-r20));
		double ez = Math.toDegrees(Math.atan2(r10, r00));
		// Each rotation has two descriptions. Take the one that tilts less, so a slightly tilted build that turned
		// 180 degrees doesn't read as one lying on its roof.
		if (Math.abs(ex) + Math.abs(ez) > 180) {
			ex += ex > 0 ? -180 : 180;
			ez += ez > 0 ? -180 : 180;
			ey = 180 - ey;
		}
		return new float[] { (float) ex, (float) ey, (float) ez };
	}

	public static Quat fromEulerXYZ(double ex, double ey, double ez) {
		return about(2, ez).mul(about(1, ey)).mul(about(0, ex));
	}
}
