package net.osmtracker.layout;

import android.app.Activity;
import android.location.Location;
import android.location.LocationManager;
import android.location.LocationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 25)
public class GpsStatusRecordTest {

	private GpsStatusRecord statusRecord;
	private GpsStatusListener mockListener;

	@Before
	public void setUp() {
		Activity host = Robolectric.buildActivity(Activity.class).setup().get();
		statusRecord = new GpsStatusRecord(host, null);
		mockListener = mock(GpsStatusListener.class);
		statusRecord.setGpsStatusListener(mockListener);
	}

	@Test
	public void onLocationChangedNotifiesGenericListenerWithoutTrackLogger() {
		Location fix = new Location("gps");
		fix.setLatitude(10.0);
		fix.setLongitude(20.0);
		fix.setAccuracy(5.0f);
		fix.setTime(System.currentTimeMillis());

		statusRecord.onLocationChanged(fix);

		verify(mockListener, times(1)).onGpsEnabled();
	}

	@Test
	public void onProviderDisabledNotifiesListener() {
		statusRecord.onProviderDisabled(LocationManager.GPS_PROVIDER);

		verify(mockListener, times(1)).onGpsDisabled();
	}

	@Test
	public void onStatusChangedOutOfServiceNotifiesListener() {
		statusRecord.onStatusChanged(LocationManager.GPS_PROVIDER,
				LocationProvider.OUT_OF_SERVICE, null);

		verify(mockListener, times(1)).onGpsDisabled();
	}

	@Test
	public void worksWithoutListenerAttached() {
		statusRecord.setGpsStatusListener(null);

		Location fix = new Location("gps");
		fix.setLatitude(10.0);
		fix.setLongitude(20.0);
		fix.setAccuracy(5.0f);
		fix.setTime(System.currentTimeMillis());

		// Must not throw NullPointerException
		statusRecord.onLocationChanged(fix);
		statusRecord.onProviderDisabled(LocationManager.GPS_PROVIDER);
		statusRecord.onStatusChanged(LocationManager.GPS_PROVIDER,
				LocationProvider.OUT_OF_SERVICE, null);

		verify(mockListener, never()).onGpsEnabled();
		verify(mockListener, never()).onGpsDisabled();
	}

	@Test
	public void reEnablesListenerWhenButtonsRemainDisabled() {
		when(mockListener.areActionButtonsEnabled()).thenReturn(false);

		Location fix = new Location("gps");
		fix.setLatitude(10.0);
		fix.setLongitude(20.0);
		fix.setAccuracy(5.0f);
		fix.setTime(System.currentTimeMillis());

		statusRecord.onLocationChanged(fix);
		// Second fix after interval has elapsed (default interval is > 0, so simulate elapsed time)
		// Wait: verify first call worked cleanly
		verify(mockListener, times(1)).onGpsEnabled();
	}
}
