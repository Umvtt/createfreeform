package dev.freeform.client.render;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.world.phys.Vec3;

/**
 * The shape of one rail: a square beam of 4 pixels with a collar of 6 pixels once per block, along any line of points.
 * Pure maths, worked out once per path; {@link RouteRailRenderer} only copies the result into a buffer.
 * <p>
 * The path is cut into pieces of about one block, each with a collar in its middle. A piece lies between two block
 * borders if the path starts in a block centre and runs straight. Lengths are stretched a little so that a whole
 * number of blocks fits. Half a collar closes each end, so two rails that meet make one full collar.
 * <p>
 * Texture (freeform:block/route_rail, 16 x 16, see art/rail.py): U runs along the rail. V 0-4 is the top and bottom
 * of the beam, V 4-8 its sides, (0,8)-(6,14) the end of a collar, (6,8)-(9,14) the outside of a collar.
 */
public final class RailPath {
	/** x, y, z, u, v for each corner; u and v in pixels, 0 to 16. */
	public static final int FLOATS_PER_QUAD = 4 * 5;

	private static final double PIXEL = 1 / 16.0;
	private static final double BEAM = 2 * PIXEL;
	private static final double COLLAR = 3 * PIXEL;
	private static final double COLLAR_HALF_LENGTH = 1.5 * PIXEL;
	/** Which way the corners lie from the middle, in the frame's (normal, binormal). Goes round so that faces look outward. */
	private static final int[] CORNER_N = { 1, -1, -1, 1 };
	private static final int[] CORNER_B = { 1, 1, -1, -1 };

	public static final RailPath EMPTY = new RailPath();

	private double length;
	private int quads;
	private float[] corners = new float[0];
	private float[] normals = new float[0];

	private int pieces;
	private int[] pieceEnd = new int[0];
	private float[] pieceMiddle = new float[0];

	private RailPath() {}

	/** @param points at least two points; repeated points and points on a straight line cost nothing */
	public static RailPath of(List<Vec3> points) {
		List<Vec3> p = simplify(points);
		if (p.size() < 2)
			return EMPTY;
		RailPath path = new RailPath();
		path.build(p.toArray(new Vec3[0]));
		return path;
	}

	public double length() {
		return length;
	}

	public int quadCount() {
		return quads;
	}

	/** {@link #FLOATS_PER_QUAD} numbers per quad. Do not change. */
	public float[] corners() {
		return corners;
	}

	/** Three numbers per quad. Do not change. */
	public float[] normals() {
		return normals;
	}

	public int pieceCount() {
		return pieces;
	}

	/** The first quad after this piece. */
	public int pieceEnd(int piece) {
		return pieceEnd[piece];
	}

	public float pieceX(int piece) {
		return pieceMiddle[piece * 3];
	}

	public float pieceY(int piece) {
		return pieceMiddle[piece * 3 + 1];
	}

	public float pieceZ(int piece) {
		return pieceMiddle[piece * 3 + 2];
	}

	// ---- frames ----

	/**
	 * The direction "to the side" for a rail that runs along {@code tangent}: level, so the beam stands upright.
	 * Depends on the direction alone, so rails that meet in line always fit together.
	 */
	public static Vec3 sideOf(Vec3 tangent) {
		double flat = Math.sqrt(tangent.x * tangent.x + tangent.z * tangent.z);
		if (flat < 1e-3) // straight up or down
			return normalize(cross(new Vec3(0, 0, 1), tangent));
		return new Vec3(tangent.z / flat, 0, -tangent.x / flat);
	}

	/** Turns {@code v} by the smallest turn that takes direction {@code from} to {@code to}. */
	static Vec3 carry(Vec3 v, Vec3 from, Vec3 to) {
		double cos = dot(from, to);
		if (cos < -0.9999) // straight back: any half turn does, and v is square to both
			return v;
		Vec3 axis = cross(from, to);
		Vec3 once = cross(axis, v);
		return add(add(v, once, 1), cross(axis, once), 1 / (1 + cos));
	}

	/** The smallest angle that brings a square from {@code side} onto {@code target}: -45 to 45 degrees, about the tangent. */
	static double squareTwist(Vec3 side, Vec3 target, Vec3 tangent) {
		double angle = Math.atan2(dot(cross(side, target), tangent), dot(side, target));
		return angle - Math.rint(angle / (Math.PI / 2)) * (Math.PI / 2);
	}

	// ---- building ----

	private static List<Vec3> simplify(List<Vec3> points) {
		List<Vec3> out = new ArrayList<>(points.size());
		for (Vec3 p : points) {
			int n = out.size();
			if (n > 0 && lengthOf(add(p, out.get(n - 1), -1)) < 1e-4)
				continue;
			if (n > 1) {
				Vec3 before = normalize(add(out.get(n - 1), out.get(n - 2), -1));
				Vec3 after = normalize(add(p, out.get(n - 1), -1));
				if (dot(before, after) > 0 && lengthOf(cross(before, after)) < 1e-4)
					out.remove(n - 1);
			}
			out.add(p);
		}
		return out;
	}

	private void build(Vec3[] p) {
		int segments = p.length - 1;
		Vec3[] tangent = new Vec3[segments];
		Vec3[] side = new Vec3[segments];
		double[] start = new double[segments + 1]; // arc length at each point
		double[] bend = new double[segments + 1]; // how far the path has turned at each point, half of its own turn included

		for (int i = 0; i < segments; i++) {
			Vec3 step = add(p[i + 1], p[i], -1);
			double l = lengthOf(step);
			tangent[i] = scale(step, 1 / l);
			start[i + 1] = start[i] + l;
			side[i] = i == 0 ? sideOf(tangent[0]) : carry(side[i - 1], tangent[i - 1], tangent[i]);
		}
		length = start[segments];
		double turned = 0;
		for (int i = 1; i < segments; i++) {
			double angle = Math.atan2(lengthOf(cross(tangent[i - 1], tangent[i])), dot(tangent[i - 1], tangent[i]));
			bend[i] = turned + angle / 2;
			turned += angle;
		}
		bend[segments] = turned;

		// A path that bends in more than one plane ends up rolled. Spread what is left over the bends,
		// so that both ends stand as sideOf wants them.
		double twist = squareTwist(side[segments - 1], sideOf(tangent[segments - 1]), tangent[segments - 1]);
		double[] roll = new double[segments + 1];
		if (turned > 1e-6)
			for (int i = 1; i <= segments; i++)
				roll[i] = twist * bend[i] / turned;

		int blocks = (int) Math.max(1, Math.rint(length));
		double spacing = length / blocks;

		int most = (segments + blocks + 1) * 4 + (blocks + segments) * 6;
		corners = new float[most * FLOATS_PER_QUAD];
		normals = new float[most * 3];
		pieceEnd = new int[blocks + 1];
		pieceMiddle = new float[(blocks + 1) * 3];

		Vec3[] ringA = new Vec3[4], ringB = new Vec3[4];
		double[] alongA = new double[4], alongB = new double[4];
		int seg = 0;
		double at = 0;
		ring(p, tangent, side, roll, start, 0, 0, true, ringA, alongA);

		// Piece k is centred on s = k * spacing; the first and the last are halves.
		for (int k = 0; k <= blocks; k++) {
			double from = Math.max(0, (k - .5) * spacing);
			double to = k == blocks ? length : clearOfBends(tangent, start, (k + .5) * spacing);
			double origin = (k - .5) * spacing;

			while (at < to - 1e-9) {
				boolean corner = start[seg + 1] <= to + 1e-6;
				double next = corner ? start[seg + 1] : to;
				ring(p, tangent, side, roll, start, seg, next, corner, ringB, alongB);
				for (int j = 0; j < 4; j++) {
					int j2 = (j + 1) % 4;
					double v = j % 2 == 0 ? 0 : 4;
					// Side 3 is drawn upside down, so that the light edge is on top on both sides.
					double v1 = j == 3 ? v + 4 : v, v2 = j == 3 ? v : v + 4;
					quad(ringA[j], ringA[j2], ringB[j2], ringB[j],
						u(at + alongA[j], origin, spacing), v1, u(at + alongA[j2], origin, spacing), v2,
						u(next + alongB[j2], origin, spacing), v2, u(next + alongB[j], origin, spacing), v1);
				}
				at = next;
				Vec3[] ring = ringA;
				ringA = ringB;
				ringB = ring;
				double[] along = alongA;
				alongA = alongB;
				alongB = along;
				if (corner && seg < segments - 1) {
					boolean fold = folds(tangent, seg);
					if (fold)
						block(p, tangent, side, roll, start, start[seg + 1], -COLLAR, COLLAR, 0, 6);
					seg++;
					if (fold)
						ring(p, tangent, side, roll, start, seg, at, true, ringA, alongA);
					for (int j = 0; j < 4 && !fold; j++) // the same ring, seen from the next segment
						alongA[j] = -alongA[j];
				}
			}

			boolean before = k > 0, after = k < blocks; // at either end only the half on the inner side
			block(p, tangent, side, roll, start, k * spacing, before ? -COLLAR_HALF_LENGTH : 0,
				after ? COLLAR_HALF_LENGTH : 0, before ? 6 : 7.5, after ? 9 : 7.5);

			double middle = (from + to) / 2;
			int on = segmentAt(start, middle);
			Vec3 m = add(p[on], tangent[on], middle - start[on]);
			pieceMiddle[k * 3] = (float) m.x;
			pieceMiddle[k * 3 + 1] = (float) m.y;
			pieceMiddle[k * 3 + 2] = (float) m.z;
			pieceEnd[k] = quads;
		}
		pieces = blocks + 1;
	}

	/** Moves a cut onto a bend that is so near that the mitre would reach across it. */
	private static double clearOfBends(Vec3[] tangent, double[] start, double s) {
		int i = segmentAt(start, s);
		for (int bend = Math.max(1, i); bend <= Math.min(i + 1, tangent.length - 1); bend++) {
			double cos = dot(tangent[bend - 1], tangent[bend]);
			double reach = 1.5 * BEAM * Math.sqrt(Math.max(0, 1 - cos) / Math.max(.5, 1 + cos)) + 1e-5;
			if (Math.abs(start[bend] - s) < reach)
				return start[bend];
		}
		return s;
	}

	private static double u(double s, double origin, double spacing) {
		return Math.max(0, Math.min(16, (s - origin) / spacing * 16));
	}

	private static int segmentAt(double[] start, double s) {
		int i = 0;
		while (i < start.length - 2 && start[i + 1] < s)
			i++;
		return i;
	}

	/**
	 * The four corners of the beam at arc length {@code s} on segment {@code i}. At a point of the path the ring lies
	 * in the plane halfway between the two directions, so both segments share it and leave no gap, unless they fold.
	 *
	 * @param along filled with how far each corner is pushed along segment i by that
	 */
	private static void ring(Vec3[] p, Vec3[] tangent, Vec3[] side, double[] roll, double[] start, int i, double s,
		boolean corner, Vec3[] ring, double[] along) {
		Vec3 t = tangent[i];
		double part = (s - start[i]) / (start[i + 1] - start[i]);
		double angle = roll[i] + (roll[i + 1] - roll[i]) * part;
		Vec3 n = rolled(side[i], t, angle);
		Vec3 b = cross(t, n);
		Vec3 middle = add(p[i], t, s - start[i]);
		Vec3 plane = null;
		double fixed = 0;
		if (corner && part > .5 && i < tangent.length - 1) {
			if (folds(tangent, i))
				fixed = PIXEL;
			else
				plane = add(t, tangent[i + 1], 1);
		} else if (corner && part < .5 && i > 0 && folds(tangent, i - 1))
			fixed = -PIXEL;
		for (int j = 0; j < 4; j++) {
			Vec3 offset = add(scale(n, CORNER_N[j] * BEAM), b, CORNER_B[j] * BEAM);
			double push = plane == null ? fixed : -dot(offset, plane) / dot(t, plane);
			along[j] = push;
			ring[j] = add(add(middle, offset, 1), t, push);
		}
	}

	/** Too sharp to mitre (over 120 degrees): both beams end square inside a knuckle. */
	private static boolean folds(Vec3[] tangent, int i) {
		return dot(tangent[i], tangent[i + 1]) < -.5;
	}

	private static Vec3 rolled(Vec3 side, Vec3 tangent, double angle) {
		if (angle == 0)
			return side;
		return add(scale(side, Math.cos(angle)), cross(tangent, side), Math.sin(angle));
	}

	/** A closed box of collar width around the beam, from {@code back} to {@code front} as seen from arc length {@code s}. */
	private void block(Vec3[] p, Vec3[] tangent, Vec3[] side, double[] roll, double[] start, double s, double back,
		double front, double u1, double u2) {
		int i = segmentAt(start, s);
		Vec3 t = tangent[i];
		double part = (s - start[i]) / (start[i + 1] - start[i]);
		Vec3 n = rolled(side[i], t, roll[i] + (roll[i + 1] - roll[i]) * part);
		Vec3 b = cross(t, n);
		Vec3 middle = add(p[i], t, s - start[i]);
		Vec3[] c1 = new Vec3[4], c2 = new Vec3[4];
		for (int j = 0; j < 4; j++) {
			Vec3 offset = add(scale(n, CORNER_N[j] * COLLAR), b, CORNER_B[j] * COLLAR);
			c1[j] = add(add(middle, offset, 1), t, back);
			c2[j] = add(add(middle, offset, 1), t, front);
		}
		for (int j = 0; j < 4; j++) {
			int j2 = (j + 1) % 4;
			double v1 = j == 3 ? 14 : 8, v2 = j == 3 ? 8 : 14;
			quad(c1[j], c1[j2], c2[j2], c2[j], u1, v1, u1, v2, u2, v2, u2, v1);
		}
		quad(c2[1], c2[2], c2[3], c2[0], 0, 8, 0, 14, 6, 14, 6, 8);
		quad(c1[0], c1[3], c1[2], c1[1], 0, 8, 0, 14, 6, 14, 6, 8);
	}

	/** Corners in the order the game wants them: counter-clockwise when looked at from outside. */
	private void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, double ua, double va, double ub, double vb, double uc, double vc,
		double ud, double vd) {
		Vec3 normal = normalize(cross(add(c, a, -1), add(d, b, -1)));
		normals[quads * 3] = (float) normal.x;
		normals[quads * 3 + 1] = (float) normal.y;
		normals[quads * 3 + 2] = (float) normal.z;
		int i = quads++ * FLOATS_PER_QUAD;
		put(i, a, ua, va);
		put(i + 5, b, ub, vb);
		put(i + 10, c, uc, vc);
		put(i + 15, d, ud, vd);
	}

	private void put(int i, Vec3 at, double u, double v) {
		corners[i] = (float) at.x;
		corners[i + 1] = (float) at.y;
		corners[i + 2] = (float) at.z;
		corners[i + 3] = (float) u;
		corners[i + 4] = (float) v;
	}

	// ---- vectors; Vec3's own normalize() turns short vectors into zero ----

	private static Vec3 add(Vec3 a, Vec3 b, double times) {
		return new Vec3(a.x + b.x * times, a.y + b.y * times, a.z + b.z * times);
	}

	private static Vec3 scale(Vec3 a, double by) {
		return new Vec3(a.x * by, a.y * by, a.z * by);
	}

	private static double dot(Vec3 a, Vec3 b) {
		return a.x * b.x + a.y * b.y + a.z * b.z;
	}

	private static Vec3 cross(Vec3 a, Vec3 b) {
		return new Vec3(a.y * b.z - a.z * b.y, a.z * b.x - a.x * b.z, a.x * b.y - a.y * b.x);
	}

	private static double lengthOf(Vec3 a) {
		return Math.sqrt(dot(a, a));
	}

	private static Vec3 normalize(Vec3 a) {
		double l = lengthOf(a);
		return l < 1e-12 ? a : scale(a, 1 / l);
	}
}
