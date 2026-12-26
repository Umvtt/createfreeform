package dev.freeform.core.math;

import java.util.ArrayList;
import java.util.List;

/** A line through many points that can be walked by distance. */
public class Curve {
	private final List<V3> points = new ArrayList<>();
	private double[] lengths = new double[0];

	public Curve add(V3 point) {
		if (points.isEmpty() || points.get(points.size() - 1).distance(point) > 1e-9)
			points.add(point);
		return this;
	}

	public Curve finish() {
		lengths = new double[points.size()];
		for (int i = 1; i < lengths.length; i++)
			lengths[i] = lengths[i - 1] + points.get(i).distance(points.get(i - 1));
		return this;
	}

	public double length() {
		return lengths[lengths.length - 1];
	}

	public List<V3> points() {
		return points;
	}

	public V3 at(double distance) {
		if (distance <= 0 || points.size() == 1)
			return points.get(0);
		if (distance >= length())
			return points.get(points.size() - 1);
		int low = 0;
		int high = lengths.length - 1;
		while (high - low > 1) {
			int mid = (low + high) >>> 1;
			if (lengths[mid] <= distance)
				low = mid;
			else
				high = mid;
		}
		return points.get(low).lerp(points.get(high), (distance - lengths[low]) / (lengths[high] - lengths[low]));
	}
}
