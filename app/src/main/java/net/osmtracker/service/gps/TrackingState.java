package net.osmtracker.service.gps;

import android.location.Location;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Objects;

/**
 * Immutable snapshot of the current GPS tracking state.
 */
public final class TrackingState {

	public static final long NO_TRACK_ID = -1L;
	public static final long NO_SEGMENT_ID = -1L;

	public static final TrackingState IDLE =
			new TrackingState(false, NO_TRACK_ID, NO_SEGMENT_ID, false,
					false, null);

	private final boolean isTracking;
	private final long trackId;
	private final long segmentId;
	private final boolean isGpsEnabled;
	private final boolean isStartAccuracySatisfied;
	@Nullable
	private final Location lastLocation;

	public TrackingState(boolean isTracking, long trackId, long segmentId, boolean isGpsEnabled,
			boolean isStartAccuracySatisfied, @Nullable Location lastLocation) {
		this.isTracking = isTracking;
		this.trackId = trackId;
		this.segmentId = segmentId;
		this.isGpsEnabled = isGpsEnabled;
		this.isStartAccuracySatisfied = isStartAccuracySatisfied;
		this.lastLocation = (lastLocation != null) ? new Location(lastLocation) : null;
	}

	public boolean isTracking() {
		return isTracking;
	}

	public long getTrackId() {
		return trackId;
	}

	public long getSegmentId() {
		return segmentId;
	}

	public boolean isGpsEnabled() {
		return isGpsEnabled;
	}

	public boolean isStartAccuracySatisfied() {
		return isStartAccuracySatisfied;
	}

	@Nullable
	public Location getLastLocation() {
		return (lastLocation != null) ? new Location(lastLocation) : null;
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) return true;
		if (!(o instanceof TrackingState)) return false;
		TrackingState that = (TrackingState) o;
		return isTracking == that.isTracking
				&& trackId == that.trackId
				&& segmentId == that.segmentId
				&& isGpsEnabled == that.isGpsEnabled
				&& isStartAccuracySatisfied == that.isStartAccuracySatisfied
				&& sameLocation(lastLocation, that.lastLocation);
	}

	@Override
	public int hashCode() {
		return Objects.hash(
				isTracking,
				trackId,
				segmentId,
				isGpsEnabled,
				isStartAccuracySatisfied,
				locationHash(lastLocation));
	}

	@NonNull
	@Override
	public String toString() {
		return "TrackingState{"
				+ "isTracking=" + isTracking
				+ ", trackId=" + trackId
				+ ", segmentId=" + segmentId
				+ ", isGpsEnabled=" + isGpsEnabled
				+ ", isStartAccuracySatisfied=" + isStartAccuracySatisfied
				+ ", hasLastLocation=" + (lastLocation != null)
				+ '}';
	}

	private static boolean sameLocation(@Nullable Location a, @Nullable Location b) {
		if (a == b) return true;
		if (a == null || b == null) return false;
		return Double.compare(a.getLatitude(), b.getLatitude()) == 0
				&& Double.compare(a.getLongitude(), b.getLongitude()) == 0
				&& a.getTime() == b.getTime()
				&& a.hasAccuracy() == b.hasAccuracy()
				&& (!a.hasAccuracy() || Float.compare(a.getAccuracy(), b.getAccuracy()) == 0)
				&& a.hasAltitude() == b.hasAltitude()
				&& (!a.hasAltitude() || Double.compare(a.getAltitude(), b.getAltitude()) == 0)
				&& a.hasSpeed() == b.hasSpeed()
				&& (!a.hasSpeed() || Float.compare(a.getSpeed(), b.getSpeed()) == 0);
	}

	private static int locationHash(@Nullable Location loc) {
		if (loc == null) return 0;
		return Objects.hash(
				loc.getLatitude(),
				loc.getLongitude(),
				loc.getTime(),
				loc.hasAccuracy() ? loc.getAccuracy() : null,
				loc.hasAltitude() ? loc.getAltitude() : null,
				loc.hasSpeed() ? loc.getSpeed() : null);
	}
}