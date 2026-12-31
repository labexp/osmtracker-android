package net.osmtracker.activity;

import android.app.Application;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.view.MenuItem;

import androidx.test.core.app.ApplicationProvider;

import net.osmtracker.R;
import net.osmtracker.db.DataHelper;
import net.osmtracker.db.TrackContentProvider;
import net.osmtracker.service.gps.GPSLogger;
import net.osmtracker.service.gps.TrackingController;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 25)
public class TrackManagerTrackingTest {

	private Application application;
	private ContentResolver contentResolver;
	private TrackingController trackingController;
	private ActivityController<TrackManager> activityController;
	private ServiceController<GPSLogger> loggerController;

	@Before
	public void setUp() {
		application = ApplicationProvider.getApplicationContext();
		contentResolver = application.getContentResolver();
		trackingController = TrackingController.getInstance(application);
	}

	@After
	public void tearDown() {
		if (activityController != null) {
			activityController.pause().stop().destroy();
			activityController = null;
		}
		if (loggerController != null) {
			loggerController.destroy();
			loggerController = null;
		}
		TrackingController.resetForTests();
	}

	@Test
	public void stopCurrentTrackMenuStopsLiveLoggerAndDeactivatesDb() {
		long trackId = insertTrack(TrackContentProvider.Schema.VAL_TRACK_INACTIVE);
		loggerController = Robolectric.buildService(GPSLogger.class).create();
		loggerController.get().startTracking(trackId);
		assertTrue(trackingController.isTracking());

		TrackManager activity = launchTrackManager();

		MenuItem stopItem = mock(MenuItem.class);
		when(stopItem.getItemId()).thenReturn(R.id.trackmgr_menu_stopcurrenttrack);
		activity.onOptionsItemSelected(stopItem);

		assertFalse(trackingController.isTracking());
		assertEquals(-1L, DataHelper.getActiveTrackId(contentResolver));
		assertEquals(TrackContentProvider.Schema.VAL_TRACK_INACTIVE, getTrackActiveFlag(trackId));
	}

	@Test
	public void stopCurrentTrackMenuRecoversOrphanedActiveTrackInDb() {
		// Simulate OS having killed GPSLogger while DB still has COL_ACTIVE = 1
		long trackId = insertTrack(TrackContentProvider.Schema.VAL_TRACK_ACTIVE);
		assertFalse(trackingController.isTracking());

		TrackManager activity = launchTrackManager();

		MenuItem stopItem = mock(MenuItem.class);
		when(stopItem.getItemId()).thenReturn(R.id.trackmgr_menu_stopcurrenttrack);
		activity.onOptionsItemSelected(stopItem);

		assertFalse(trackingController.isTracking());
		assertEquals(-1L, DataHelper.getActiveTrackId(contentResolver));
		assertEquals(TrackContentProvider.Schema.VAL_TRACK_INACTIVE, getTrackActiveFlag(trackId));
	}

	@Test
	public void switchingActiveTrackViaGpsLoggerLeavesOnlyOneActiveTrack() {
		long trackA = insertTrack(TrackContentProvider.Schema.VAL_TRACK_INACTIVE);
		long trackB = insertTrack(TrackContentProvider.Schema.VAL_TRACK_INACTIVE);

		loggerController = Robolectric.buildService(GPSLogger.class).create();
		GPSLogger logger = loggerController.get();
		logger.startTracking(trackA);
		assertEquals(trackA, DataHelper.getActiveTrackId(contentResolver));

		logger.startTracking(trackB);
		assertEquals(trackB, DataHelper.getActiveTrackId(contentResolver));
		assertEquals(TrackContentProvider.Schema.VAL_TRACK_INACTIVE, getTrackActiveFlag(trackA));
		assertEquals(TrackContentProvider.Schema.VAL_TRACK_ACTIVE, getTrackActiveFlag(trackB));
	}

	private TrackManager launchTrackManager() {
		activityController = Robolectric.buildActivity(TrackManager.class).create().start().resume();
		return activityController.get();
	}

	private long insertTrack(int activeFlag) {
		ContentValues values = new ContentValues();
		values.put(TrackContentProvider.Schema.COL_NAME, "test_track");
		values.put(TrackContentProvider.Schema.COL_START_DATE, System.currentTimeMillis());
		values.put(TrackContentProvider.Schema.COL_ACTIVE, activeFlag);
		Uri uri = contentResolver.insert(TrackContentProvider.CONTENT_URI_TRACK, values);
		return ContentUris.parseId(uri);
	}

	private int getTrackActiveFlag(long id) {
		Uri uri = ContentUris.withAppendedId(TrackContentProvider.CONTENT_URI_TRACK, id);
		Cursor c = contentResolver.query(uri, null, null, null, null);
		try {
			return (c != null && c.moveToFirst())
					? c.getInt(c.getColumnIndexOrThrow(TrackContentProvider.Schema.COL_ACTIVE))
					: -1;
		} finally {
			if (c != null) {
				c.close();
			}
		}
	}
}