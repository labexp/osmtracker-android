package net.osmtracker.db;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.database.Cursor;
import android.location.Location;
import android.net.Uri;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 25)
public class DataHelperTrackingTest {

	private ContentResolver contentResolver;
	private DataHelper dataHelper;

	@Before
	public void setup() {
		contentResolver = ApplicationProvider.getApplicationContext().getContentResolver();
		dataHelper = new DataHelper(ApplicationProvider.getApplicationContext());
	}

	@Test
	public void startTrackingActivatesTargetAndDeactivatesPrevious() {
		long trackA = insertTrack(TrackContentProvider.Schema.VAL_TRACK_INACTIVE);
		long trackB = insertTrack(TrackContentProvider.Schema.VAL_TRACK_INACTIVE);

		dataHelper.startTracking(trackA);
		assertEquals(trackA, dataHelper.getActiveTrackId());
		assertEquals(1, countActiveTracks());

		dataHelper.startTracking(trackB);
		assertEquals(trackB, dataHelper.getActiveTrackId());
		assertEquals(1, countActiveTracks());
		assertEquals(TrackContentProvider.Schema.VAL_TRACK_INACTIVE, getTrackActiveFlag(trackA));
		assertEquals(TrackContentProvider.Schema.VAL_TRACK_ACTIVE, getTrackActiveFlag(trackB));
	}

	@Test
	public void stopTrackingDeactivatesActiveTrack() {
		long trackId = insertTrack(TrackContentProvider.Schema.VAL_TRACK_INACTIVE);

		dataHelper.startTracking(trackId);
		assertEquals(trackId, dataHelper.getActiveTrackId());

		dataHelper.stopTracking(trackId);
		assertEquals(-1L, dataHelper.getActiveTrackId());
		assertEquals(TrackContentProvider.Schema.VAL_TRACK_INACTIVE, getTrackActiveFlag(trackId));
	}

	@Test
	public void stopTrackingIgnoresNegativeTrackId() {
		long trackId = insertTrack(TrackContentProvider.Schema.VAL_TRACK_INACTIVE);
		dataHelper.startTracking(trackId);

		dataHelper.stopTracking(-1L);
		assertEquals(trackId, dataHelper.getActiveTrackId());
	}

	@Test
	public void getSegmentIdForReturnsZeroForNewTrackThenTracksMaxSegment() {
		long trackId = insertTrack(TrackContentProvider.Schema.VAL_TRACK_INACTIVE);
		assertEquals(0L, DataHelper.getSegmentIdFor(trackId, contentResolver));

		dataHelper.track(trackId, createLocation(1.0, 2.0), DataHelper.AZIMUTH_INVALID,
				0, 0f, 1L);
		assertEquals(1L, DataHelper.getSegmentIdFor(trackId, contentResolver));

		dataHelper.track(trackId, createLocation(1.1, 2.1), DataHelper.AZIMUTH_INVALID,
				0, 0f, 3L);
		assertEquals(3L, DataHelper.getSegmentIdFor(trackId, contentResolver));
	}

	private long insertTrack(int activeFlag) {
		ContentValues values = new ContentValues();
		values.put(TrackContentProvider.Schema.COL_NAME, "test_track");
		values.put(TrackContentProvider.Schema.COL_START_DATE, System.currentTimeMillis());
		values.put(TrackContentProvider.Schema.COL_ACTIVE, activeFlag);
		Uri uri = contentResolver.insert(TrackContentProvider.CONTENT_URI_TRACK, values);
		return ContentUris.parseId(uri);
	}

	private int countActiveTracks() {
		Cursor c = contentResolver.query(TrackContentProvider.CONTENT_URI_TRACK_ACTIVE,
				null, null, null, null);
		try {
			return (c != null) ? c.getCount() : 0;
		} finally {
			if (c != null) {
				c.close();
			}
		}
	}

	private int getTrackActiveFlag(long trackId) {
		Uri uri = ContentUris.withAppendedId(TrackContentProvider.CONTENT_URI_TRACK, trackId);
		Cursor c = contentResolver.query(uri, null, null, null,
				null);
		try {
			if (c != null && c.moveToFirst()) {
				return c.getInt(c.getColumnIndexOrThrow(TrackContentProvider.Schema.COL_ACTIVE));
			}
			return -1;
		} finally {
			if (c != null) {
				c.close();
			}
		}
	}

	private Location createLocation(double lat, double lon) {
		Location loc = new Location("test");
		loc.setLatitude(lat);
		loc.setLongitude(lon);
		loc.setTime(System.currentTimeMillis());
		return loc;
	}
}
