package net.osmtracker.gps;

import java.lang.reflect.Field;

import android.Manifest;
import android.app.Application;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.util.Log;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;

import androidx.preference.PreferenceManager;

import net.osmtracker.OSMTracker;
import net.osmtracker.db.DataHelper;
import net.osmtracker.db.TrackContentProvider;
import net.osmtracker.service.gps.GPSLogger;
import net.osmtracker.service.gps.TrackingController;
import net.osmtracker.service.gps.TrackingState;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 25)
public class GPSLoggerTest {

	private ServiceController<GPSLogger> serviceController;
	private GPSLogger gpsLogger;
	private DataHelper mockDataHelper;
	private TrackingController trackingController;
	private Application application;

	@Before
	public void setUp() throws NoSuchFieldException, IllegalAccessException {
		application = RuntimeEnvironment.getApplication();
		PreferenceManager.getDefaultSharedPreferences(application)
				.edit()
				.putString(OSMTracker.Preferences.KEY_GPS_LOGGING_INTERVAL, "0")
				.putString(OSMTracker.Preferences.KEY_GPS_LOGGING_MIN_DISTANCE, "0")
				.putString(OSMTracker.Preferences.KEY_GPS_START_ACCURACY, "0")
				.putBoolean(OSMTracker.Preferences.KEY_GPS_LOGGING_DIST_GT_ACCURACY, true)
				.putBoolean(OSMTracker.Preferences.KEY_OUTPUT_ACCURACY, true)
				.commit();

		Shadows.shadowOf(application).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION);

		trackingController = TrackingController.getInstance(application);
		serviceController = Robolectric.buildService(GPSLogger.class).create();
		gpsLogger = serviceController.get();

		mockDataHelper = mock(DataHelper.class);
		setInternalState(gpsLogger, "dataHelper", mockDataHelper);
		setInternalState(gpsLogger, "isTracking", true);
		setInternalState(gpsLogger, "gpsLoggingDistGtAccuracy", true);
		setInternalState(gpsLogger, "gpsAccuracyToStart", 0L);
		setInternalState(gpsLogger, "isStartAccuracySatisfied", true);
	}

	@After
	public void tearDown() {
		if (serviceController != null) {
			serviceController.destroy();
		}
		TrackingController.resetForTests();
	}

	@Test
	public void shouldLogWhenDistanceGreaterThanAccuracy() {
		Log.i("GPSLoggerTest", "shouldLogWhenDistanceGreaterThanAccuracy");
		gpsLogger.onLocationChanged(createLocation(0.0, 0.0, 5.0f));
		verify(mockDataHelper, times(1)).track(anyLong(), any(Location.class), anyFloat(), anyInt(), anyFloat(), anyLong());

		// Second location: distance (~10m) > accuracy (5m), should log
		gpsLogger.onLocationChanged(createLocation(0.00009, 0.0, 5.0f));
		verify(mockDataHelper, times(2)).track(anyLong(), any(Location.class), anyFloat(), anyInt(), anyFloat(), anyLong());
	}

	@Test
	public void shouldNotLogWhenDistanceLessThanAccuracy() {
		Log.i("GPSLoggerTest", "shouldNotLogWhenDistanceLessThanAccuracy");
		gpsLogger.onLocationChanged(createLocation(0.0, 0.0, 15.0f));
		verify(mockDataHelper, times(1)).track(anyLong(), any(Location.class), anyFloat(), anyInt(), anyFloat(), anyLong());

		// Second location: distance (~5m) < accuracy (15m), should NOT log
		gpsLogger.onLocationChanged(createLocation(0.000045, 0.0, 15.0f));
		verify(mockDataHelper, times(1)).track(anyLong(), any(Location.class), anyFloat(), anyInt(), anyFloat(), anyLong());
	}

	@Test
	public void startTrackingActivatesDbIncrementsSegmentAndPublishesState() throws Exception {
		long trackId = insertTrackWithSegment(3L);
		setInternalState(gpsLogger, "isTracking", false);
		setInternalState(gpsLogger, "currentTrackId", TrackingState.NO_TRACK_ID);

		gpsLogger.startTracking(trackId);

		verify(mockDataHelper).startTracking(trackId);
		assertTrue(gpsLogger.isTracking());
		assertEquals(trackId, gpsLogger.getCurrentTrackId());
		assertTrue(trackingController.isTracking());
		assertEquals(trackId, trackingController.getState().getTrackId());
		assertEquals(4L, trackingController.getState().getSegmentId());
	}

	@Test
	public void startTrackingSameTrackDoesNotIncrementSegment() throws Exception {
		long trackId = insertTrackWithSegment(2L);
		setInternalState(gpsLogger, "isTracking", false);
		setInternalState(gpsLogger, "currentTrackId", TrackingState.NO_TRACK_ID);

		gpsLogger.startTracking(trackId);
		long firstSegment = trackingController.getState().getSegmentId();

		gpsLogger.startTracking(trackId);
		assertEquals(firstSegment, trackingController.getState().getSegmentId());
		verify(mockDataHelper, times(1)).startTracking(trackId);
		verify(mockDataHelper, never()).stopTracking(anyLong());
	}

	@Test
	public void startTrackingDifferentTrackStopsPreviousFirst() throws Exception {
		long trackA = insertTrackWithSegment(1L);
		long trackB = insertTrackWithSegment(0L);
		setInternalState(gpsLogger, "isTracking", false);
		setInternalState(gpsLogger, "currentTrackId", TrackingState.NO_TRACK_ID);

		gpsLogger.startTracking(trackA);
		gpsLogger.startTracking(trackB);

		verify(mockDataHelper).stopTracking(trackA);
		verify(mockDataHelper).startTracking(trackB);
		assertEquals(trackB, trackingController.getCurrentTrackId());
	}

	@Test
	public void stopTrackingDeactivatesDbResetsStateAndStopsSelf() throws Exception {
		setInternalState(gpsLogger, "currentTrackId", 12L);
		setInternalState(gpsLogger, "currentSegmentId", 2L);

		gpsLogger.stopTracking();

		verify(mockDataHelper).stopTracking(12L);
		assertFalse(gpsLogger.isTracking());
		assertEquals(TrackingState.NO_TRACK_ID, gpsLogger.getCurrentTrackId());
		assertFalse(trackingController.isTracking());
		assertEquals(TrackingState.NO_TRACK_ID, trackingController.getCurrentTrackId());
		assertTrue(Shadows.shadowOf(gpsLogger).isStoppedBySelf());
	}

	@Test
	public void startAccuracyLatchDiscardsInaccurateFixesUntilSatisfied() throws Exception {
		setInternalState(gpsLogger, "gpsAccuracyToStart", 10L);
		setInternalState(gpsLogger, "isStartAccuracySatisfied", false);

		gpsLogger.onLocationChanged(createLocation(0.0, 0.0, 25.0f));
		assertFalse(gpsLogger.isStartAccuracySatisfied());
		assertTrue(trackingController.getState().isGpsEnabled());
		verify(mockDataHelper, never()).track(anyLong(), any(Location.class), anyFloat(), anyInt(), anyFloat(), anyLong());

		gpsLogger.onLocationChanged(createLocation(0.0, 0.0, 8.0f));
		assertTrue(gpsLogger.isStartAccuracySatisfied());
		assertTrue(trackingController.getState().isStartAccuracySatisfied());
		assertNotNull(trackingController.getState().getLastLocation());
		verify(mockDataHelper, times(1)).track(anyLong(), any(Location.class), anyFloat(), anyInt(), anyFloat(), anyLong());
	}

	@Test
	public void loggingIntervalGateDiscardsTooFrequentFixes() throws Exception {
		setInternalState(gpsLogger, "gpsLoggingInterval", 60_000L);
		setInternalState(gpsLogger, "gpsLoggingDistGtAccuracy", false);
		setInternalState(gpsLogger, "lastGPSTimestamp", 0L);

		gpsLogger.onLocationChanged(createLocation(0.0, 0.0, 5.0f));
		gpsLogger.onLocationChanged(createLocation(0.1, 0.1, 5.0f));

		verify(mockDataHelper, times(1)).track(anyLong(), any(Location.class), anyFloat(), anyInt(), anyFloat(), anyLong());
	}

	@Test
	public void providerCallbacksPublishGpsEnabledState() {
		gpsLogger.onProviderEnabled(LocationManager.GPS_PROVIDER);
		assertTrue(trackingController.getState().isGpsEnabled());

		gpsLogger.onProviderDisabled(LocationManager.GPS_PROVIDER);
		assertFalse(trackingController.getState().isGpsEnabled());
	}

	@Test
	public void onStartCommandHandlesStartStopAndNullIntentSafely() throws Exception {
		long trackId = insertTrackWithSegment(0L);
		setInternalState(gpsLogger, "isTracking", false);
		setInternalState(gpsLogger, "currentTrackId", TrackingState.NO_TRACK_ID);

		Intent startIntent = new Intent(application, GPSLogger.class);
		startIntent.setAction(TrackingController.ACTION_START_TRACKING);
		startIntent.putExtra(TrackContentProvider.Schema.COL_TRACK_ID, trackId);
		gpsLogger.onStartCommand(startIntent, 0, 1);
		assertTrue(gpsLogger.isTracking());
		assertEquals(trackId, gpsLogger.getCurrentTrackId());

		Intent stopIntent = new Intent(application, GPSLogger.class);
		stopIntent.setAction(TrackingController.ACTION_STOP_TRACKING);
		gpsLogger.onStartCommand(stopIntent, 0, 2);
		assertFalse(gpsLogger.isTracking());

		// Null intent with no active track stops cleanly without NPE
		when(mockDataHelper.getActiveTrackId()).thenReturn(TrackingState.NO_TRACK_ID);
		gpsLogger.onStartCommand(null, 0, 3);
		assertFalse(gpsLogger.isTracking());
	}

	@Test
	public void onDestroyStopsActiveTrackAndDetachesEngine() throws Exception {
		setInternalState(gpsLogger, "currentTrackId", 55L);
		setInternalState(gpsLogger, "isTracking", true);

		serviceController.destroy();
		serviceController = null;

		verify(mockDataHelper).stopTracking(55L);
		assertFalse(trackingController.isTracking());

		// Confirm engine was detached: stopTracking falls back to DB check instead of calling destroyed service
		when(mockDataHelper.getActiveTrackId()).thenReturn(TrackingState.NO_TRACK_ID);
		trackingController.stopTracking();
		verify(mockDataHelper, times(1)).stopTracking(55L);
	}

	@Test
	public void waypointAndNoteBroadcastsStillRouteToDataHelper() throws Exception {
		LocationManager lmgr = (LocationManager) application.getSystemService(Context.LOCATION_SERVICE);
		Location lastFix = createLocation(12.34, 56.78, 5.0f);
		Shadows.shadowOf(lmgr).setLastKnownLocation(LocationManager.GPS_PROVIDER, lastFix);
		setInternalState(gpsLogger, "currentTrackId", 7L);
		setInternalState(gpsLogger, "currentSegmentId", 1L);

		Intent trackWp = new Intent(OSMTracker.INTENT_TRACK_WP);
		trackWp.setPackage(application.getPackageName());
		trackWp.putExtra(TrackContentProvider.Schema.COL_TRACK_ID, 7L);
		trackWp.putExtra(OSMTracker.INTENT_KEY_UUID, "wp-1");
		trackWp.putExtra(OSMTracker.INTENT_KEY_NAME, "Bench");
		trackWp.putExtra(OSMTracker.INTENT_KEY_LINK, "photo.jpg");
		application.sendBroadcast(trackWp);

		Intent updateWp = new Intent(OSMTracker.INTENT_UPDATE_WP);
		updateWp.setPackage(application.getPackageName());
		updateWp.putExtra(TrackContentProvider.Schema.COL_TRACK_ID, 7L);
		updateWp.putExtra(OSMTracker.INTENT_KEY_UUID, "wp-1");
		updateWp.putExtra(OSMTracker.INTENT_KEY_NAME, "Park Bench");
		updateWp.putExtra(OSMTracker.INTENT_KEY_LINK, "photo.jpg");
		application.sendBroadcast(updateWp);

		Intent deleteWp = new Intent(OSMTracker.INTENT_DELETE_WP);
		deleteWp.setPackage(application.getPackageName());
		deleteWp.putExtra(TrackContentProvider.Schema.COL_TRACK_ID, 7L);
		deleteWp.putExtra(OSMTracker.INTENT_KEY_UUID, "wp-1");
		deleteWp.putExtra(OSMTracker.INTENT_KEY_LINK, "null");
		application.sendBroadcast(deleteWp);

		Intent trackNote = new Intent(OSMTracker.INTENT_TRACK_NOTE);
		trackNote.setPackage(application.getPackageName());
		trackNote.putExtra(TrackContentProvider.Schema.COL_TRACK_ID, 7L);
		trackNote.putExtra(OSMTracker.INTENT_KEY_UUID, "note-1");
		trackNote.putExtra(OSMTracker.INTENT_KEY_NAME, "Check sign");
		application.sendBroadcast(trackNote);

		Intent updateNote = new Intent(OSMTracker.INTENT_UPDATE_NOTE);
		updateNote.setPackage(application.getPackageName());
		updateNote.putExtra(TrackContentProvider.Schema.COL_TRACK_ID, 7L);
		updateNote.putExtra(OSMTracker.INTENT_KEY_UUID, "note-1");
		updateNote.putExtra(OSMTracker.INTENT_KEY_NAME, "Updated sign");
		application.sendBroadcast(updateNote);

		Shadows.shadowOf(application.getMainLooper()).idle();

		verify(mockDataHelper).wayPoint(eq(7L), any(Location.class), eq("Bench"), eq("photo.jpg"),
				eq("wp-1"), anyFloat(), anyInt(), anyFloat());
		verify(mockDataHelper).track(eq(7L), any(Location.class), anyFloat(), anyInt(), anyFloat(), eq(1L));
		verify(mockDataHelper).updateWayPoint(7L, "wp-1", "Park Bench", "photo.jpg");
		verify(mockDataHelper).deleteWayPoint("wp-1", null);
		verify(mockDataHelper).trackNote(eq(7L), any(Location.class), eq("Check sign"), eq("note-1"));
		verify(mockDataHelper).updateNote(7L, "note-1", "Updated sign");
	}

	private long insertTrackWithSegment(long maxSegmentId) {
		ContentResolver cr = application.getContentResolver();
		ContentValues trackValues = new ContentValues();
		trackValues.put(TrackContentProvider.Schema.COL_NAME, "track");
		trackValues.put(TrackContentProvider.Schema.COL_START_DATE, System.currentTimeMillis());
		trackValues.put(TrackContentProvider.Schema.COL_ACTIVE, TrackContentProvider.Schema.VAL_TRACK_INACTIVE);
		Uri trackUri = cr.insert(TrackContentProvider.CONTENT_URI_TRACK, trackValues);
		long trackId = ContentUris.parseId(trackUri);

		if (maxSegmentId > 0) {
			ContentValues tpValues = new ContentValues();
			tpValues.put(TrackContentProvider.Schema.COL_TRACK_ID, trackId);
			tpValues.put(TrackContentProvider.Schema.COL_LATITUDE, 1.0);
			tpValues.put(TrackContentProvider.Schema.COL_LONGITUDE, 2.0);
			tpValues.put(TrackContentProvider.Schema.COL_TIMESTAMP, System.currentTimeMillis());
			tpValues.put(TrackContentProvider.Schema.COL_SEG_ID, maxSegmentId);
			cr.insert(TrackContentProvider.trackPointsUri(trackId), tpValues);
		}
		return trackId;
	}

	private Location createLocation(double latitude, double longitude, float accuracy) {
		Location location = new Location("test");
		location.setLatitude(latitude);
		location.setLongitude(longitude);
		location.setAccuracy(accuracy);
		location.setTime(System.currentTimeMillis());
		return location;
	}

	private void setInternalState(Object target, String fieldName, Object value)
			throws NoSuchFieldException, IllegalAccessException {
		Field field;
		if (target instanceof Class) {
			field = ((Class<?>) target).getDeclaredField(fieldName);
		} else {
			field = target.getClass().getDeclaredField(fieldName);
		}
		field.setAccessible(true);
		field.set(target instanceof Class ? null : target, value);
	}
}