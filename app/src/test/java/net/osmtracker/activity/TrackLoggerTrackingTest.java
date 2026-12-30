package net.osmtracker.activity;

import android.app.Application;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.view.KeyEvent;
import android.view.MenuItem;

import androidx.test.core.app.ApplicationProvider;

import net.osmtracker.R;
import net.osmtracker.db.TrackContentProvider;
import net.osmtracker.service.gps.GPSLogger;
import net.osmtracker.service.gps.TrackingController;
import net.osmtracker.service.gps.TrackingState;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 25)
public class TrackLoggerTrackingTest {

	private Application application;
	private ContentResolver contentResolver;
	private TrackingController trackingController;
	private ActivityController<TrackLogger> activityController;
	private long trackId;

	@Before
	public void setUp() {
		application = ApplicationProvider.getApplicationContext();
		contentResolver = application.getContentResolver();
		trackingController = TrackingController.getInstance(application);
		trackId = insertTrack();
	}

	@After
	public void tearDown() {
		if (activityController != null) {
			activityController.pause().stop().destroy();
			activityController = null;
		}
		TrackingController.resetForTests();
	}

	@Test
	public void onResumeStartsTrackingExplicitlyWithTrackId() {
		TrackLogger activity = launchTrackLogger(trackId);

		Intent started = Shadows.shadowOf(application).getNextStartedService();
		assertNotNull(started);
		assertEquals(GPSLogger.class.getName(), started.getComponent().getClassName());
		assertEquals(TrackingController.ACTION_START_TRACKING, started.getAction());
		assertEquals(trackId, started.getLongExtra(TrackContentProvider.Schema.COL_TRACK_ID, -1L));
		assertNotNull(activity);
	}

	@Test
	public void trackingStateDrivesActionButtonsAndStopsUpdatingAfterPause() {
		TrackLogger activity = launchTrackLogger(trackId);

		activity.onTrackingStateChanged(
				new TrackingState(true, trackId, 1L, true, true, null));
		assertTrue(activity.getButtonsEnabled());

		activity.onTrackingStateChanged(
				new TrackingState(true, trackId, 1L, true, false, null));
		assertFalse(activity.getButtonsEnabled());

		// After onPause, listener is removed so direct controller updates should not affect UI
		activityController.pause();
		// Confirm calling stop/key events while idle/paused does not throw
		activity.onKeyDown(KeyEvent.KEYCODE_CAMERA,
				new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_CAMERA));
		activity.onKeyDown(KeyEvent.KEYCODE_HEADSETHOOK,
				new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_HEADSETHOOK));
	}

	@Test
	public void stopMenuSavesTagsStopsTrackAndFinishes() {
		markTrackActive(trackId);
		TrackLogger activity = launchTrackLogger(trackId);
		activity.onTrackingStateChanged(
				new TrackingState(true, trackId, 1L, true, true, null));

		// Trigger via GPSLogger start/stop on the same controller if needed, or verify state when idle:
		MenuItem stopItem = mock(MenuItem.class);
		when(stopItem.getItemId()).thenReturn(R.id.tracklogger_menu_stoptracking);

		// When not tracking in controller, stop menu must be a safe no-op (no NPE)
		activity.onOptionsItemSelected(stopItem);
		assertFalse(activity.isFinishing());

		// Now attach a real GPSLogger so trackingController reports active tracking
		GPSLogger logger = Robolectric.buildService(GPSLogger.class).create().get();
		logger.startTracking(trackId);
		assertTrue(trackingController.isTracking());

		activity.onOptionsItemSelected(stopItem);

		assertFalse(trackingController.isTracking());
		assertTrue(activity.isFinishing());
		assertEquals(TrackContentProvider.Schema.VAL_TRACK_INACTIVE, getTrackActiveFlag(trackId));
		assertTrue(getTrackTags(trackId).contains("osmtracker"));
	}

	private TrackLogger launchTrackLogger(long id) {
		Intent intent = new Intent(application, TrackLogger.class);
		intent.putExtra(TrackContentProvider.Schema.COL_TRACK_ID, id);
		activityController = Robolectric.buildActivity(TrackLogger.class, intent).create().start().resume();
		return activityController.get();
	}

	private long insertTrack() {
		ContentValues values = new ContentValues();
		values.put(TrackContentProvider.Schema.COL_NAME, "test_track");
		values.put(TrackContentProvider.Schema.COL_START_DATE, System.currentTimeMillis());
		values.put(TrackContentProvider.Schema.COL_ACTIVE, TrackContentProvider.Schema.VAL_TRACK_INACTIVE);
		Uri uri = contentResolver.insert(TrackContentProvider.CONTENT_URI_TRACK, values);
		return ContentUris.parseId(uri);
	}

	private void markTrackActive(long id) {
		ContentValues values = new ContentValues();
		values.put(TrackContentProvider.Schema.COL_ACTIVE, TrackContentProvider.Schema.VAL_TRACK_ACTIVE);
		contentResolver.update(
				ContentUris.withAppendedId(TrackContentProvider.CONTENT_URI_TRACK, id),
				values, null, null);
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

	private String getTrackTags(long id) {
		Uri uri = ContentUris.withAppendedId(TrackContentProvider.CONTENT_URI_TRACK, id);
		Cursor c = contentResolver.query(uri, null, null, null, null);
		try {
			return (c != null && c.moveToFirst())
					? c.getString(c.getColumnIndexOrThrow(TrackContentProvider.Schema.COL_TAGS))
					: "";
		} finally {
			if (c != null) {
				c.close();
			}
		}
	}
}
