package net.osmtracker.service.gps;

import android.app.Application;
import android.content.Intent;

import androidx.test.core.app.ApplicationProvider;

import net.osmtracker.db.DataHelper;
import net.osmtracker.db.TrackContentProvider;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 25)
public class TrackingControllerTest {

	private Application application;
	private DataHelper mockDataHelper;
	private TrackingController controller;

	@Before
	public void setUp() {
		application = ApplicationProvider.getApplicationContext();
		mockDataHelper = mock(DataHelper.class);
		controller = new TrackingController(application, mockDataHelper);
	}

	@After
	public void tearDown() {
		TrackingController.resetForTests();
	}

	@Test
	public void startTrackingStartsGpsLoggerWithActionAndTrackId() {
		controller.startTracking(42L);

		Intent started = Shadows.shadowOf(application).getNextStartedService();
		assertNotNull(started);
		assertEquals(GPSLogger.class.getName(), started.getComponent().getClassName());
		assertEquals(TrackingController.ACTION_START_TRACKING, started.getAction());
		assertEquals(42L, started.getLongExtra(TrackContentProvider.Schema.COL_TRACK_ID,
				-1L));
	}

	@Test
	public void startTrackingIgnoresNegativeTrackId() {
		controller.startTracking(-1L);

		assertNull(Shadows.shadowOf(application).getNextStartedService());
	}

	@Test
	public void stopTrackingDelegatesToEngineWithoutStartingService() {
		TrackingEngine mockEngine = mock(TrackingEngine.class);
		controller.attachEngine(mockEngine);

		controller.stopTracking();

		verify(mockEngine).stopTracking();
		verify(mockDataHelper, never()).stopTracking(anyLong());
		assertNull(Shadows.shadowOf(application).getNextStartedService());
	}

	@Test
	public void stopTrackingFallsBackToDataHelperWhenEngineAbsent() {
		TrackingState active = new TrackingState(true, 17L, 1L,
				true, true, null);
		controller.updateState(active);
		when(mockDataHelper.getActiveTrackId()).thenReturn(17L);

		controller.stopTracking();

		verify(mockDataHelper).stopTracking(17L);
		assertEquals(TrackingState.IDLE, controller.getState());
		assertNull(Shadows.shadowOf(application).getNextStartedService());
	}

	@Test
	public void stopTrackingWhenEngineAbsentAndNoActiveTrackInDbResetsToIdle() {
		when(mockDataHelper.getActiveTrackId()).thenReturn(TrackingState.NO_TRACK_ID);

		controller.stopTracking();

		verify(mockDataHelper, never()).stopTracking(anyLong());
		assertEquals(TrackingState.IDLE, controller.getState());
		assertNull(Shadows.shadowOf(application).getNextStartedService());
	}

	@Test
	public void detachEngineIgnoresDifferentInstance() {
		TrackingEngine first = mock(TrackingEngine.class);
		TrackingEngine second = mock(TrackingEngine.class);

		controller.attachEngine(first);
		controller.attachEngine(second);
		controller.detachEngine(first);

		controller.stopTracking();

		verify(second).stopTracking();
		verify(first, never()).stopTracking();
	}

	@Test
	public void queryAndListenerRegistrationDoNotStartTracking() {
		List<TrackingState> received = new ArrayList<>();

		assertFalse(controller.isTracking());
		assertEquals(TrackingState.NO_TRACK_ID, controller.getCurrentTrackId());
		controller.addListener(received::add);

		assertEquals(1, received.size());
		assertEquals(TrackingState.IDLE, received.get(0));
		assertNull(Shadows.shadowOf(application).getNextStartedService());
	}

	@Test
	public void listenersReceiveDistinctUpdatesAndStopAfterRemoval() {
		List<TrackingState> listenerA = new ArrayList<>();
		List<TrackingState> listenerB = new ArrayList<>();
		TrackingStateListener refA = listenerA::add;
		TrackingStateListener refB = listenerB::add;

		controller.addListener(refA);
		controller.addListener(refB);

		TrackingState active = new TrackingState(true, 9L, 2L,
				true, true, null);
		TrackingState duplicate = new TrackingState(true, 9L, 2L,
				true, true, null);
		controller.updateState(active);
		controller.updateState(duplicate);

		assertEquals(2, listenerA.size());
		assertEquals(2, listenerB.size());
		assertTrue(controller.isTracking());
		assertEquals(9L, controller.getCurrentTrackId());

		controller.removeListener(refA);
		controller.updateState(TrackingState.IDLE);

		assertEquals(2, listenerA.size());
		assertEquals(3, listenerB.size());
		assertEquals(TrackingState.IDLE, listenerB.get(2));
	}
}
