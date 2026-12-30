package net.osmtracker.service.gps;

import android.location.Location;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 25)
public class TrackingStateTest {

	@Test
	public void idleStateHasExpectedDefaults() {
		TrackingState idle = TrackingState.IDLE;

		assertFalse(idle.isTracking());
		assertEquals(TrackingState.NO_TRACK_ID, idle.getTrackId());
		assertEquals(TrackingState.NO_SEGMENT_ID, idle.getSegmentId());
		assertFalse(idle.isGpsEnabled());
		assertFalse(idle.isStartAccuracySatisfied());
		assertNull(idle.getLastLocation());
	}

	@Test
	public void lastLocationIsDefensivelyCopied() {
		Location input = createLocation(10.0, 20.0, 5.0f, 1000L);
		TrackingState state = new TrackingState(true, 1L, 2L,
				true, true, input);

		// Mutating the original instance must not affect the stored snapshot
		input.setLatitude(99.0);
		assertEquals(10.0, state.getLastLocation().getLatitude(), 0.0);

		// Mutating the returned copy must not affect the stored snapshot
		Location returned = state.getLastLocation();
		returned.setLongitude(88.0);
		assertEquals(20.0, state.getLastLocation().getLongitude(), 0.0);
	}

	@Test
	public void equalsAndHashCodeCompareLocationByValue() {
		Location locA = createLocation(10.0, 20.0, 5.0f, 1000L);
		Location locB = createLocation(10.0, 20.0, 5.0f, 1000L);
		Location locDifferent = createLocation(10.0, 21.0, 5.0f, 1000L);

		TrackingState a = new TrackingState(true, 7L, 3L,
				true, true, locA);
		TrackingState b = new TrackingState(true, 7L, 3L,
				true, true, locB);
		TrackingState c = new TrackingState(true, 7L, 3L,
				true, true, locDifferent);

		assertEquals(a, b);
		assertEquals(a.hashCode(), b.hashCode());
		assertNotEquals(a, c);
	}

	@Test
	public void equalsReflectsNonLocationFields() {
		TrackingState base = new TrackingState(true, 7L, 3L,
				true, true, null);

		assertNotEquals(base, new TrackingState(false, 7L, 3L,
				true, true, null));
		assertNotEquals(base, new TrackingState(true, 8L, 3L,
				true, true, null));
		assertNotEquals(base, new TrackingState(true, 7L, 4L,
				true, true, null));
		assertNotEquals(base, new TrackingState(true, 7L, 3L,
				false, true, null));
		assertNotEquals(base, new TrackingState(true, 7L, 3L,
				true, false, null));
	}

	private Location createLocation(double lat, double lon, float accuracy, long time) {
		Location loc = new Location("test");
		loc.setLatitude(lat);
		loc.setLongitude(lon);
		loc.setAccuracy(accuracy);
		loc.setTime(time);
		return loc;
	}
}