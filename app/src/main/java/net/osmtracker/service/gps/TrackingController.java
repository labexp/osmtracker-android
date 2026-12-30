package net.osmtracker.service.gps;

import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import net.osmtracker.OSMTracker;
import net.osmtracker.db.DataHelper;
import net.osmtracker.db.TrackContentProvider;

import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * Single facade for starting, stopping, querying, and observing GPS tracking
 * from any Activity or component without binding to {@link GPSLogger}.
 */
public class TrackingController {

	public static final String ACTION_START_TRACKING = OSMTracker.PACKAGE_NAME + ".action.START_TRACKING";
	public static final String ACTION_STOP_TRACKING = OSMTracker.PACKAGE_NAME + ".action.STOP_TRACKING";

	private static TrackingController instance;

	private final Context appContext;
	private final DataHelper dataHelper;
	private final Handler mainHandler = new Handler(Looper.getMainLooper());
	private final Set<TrackingStateListener> listeners = new CopyOnWriteArraySet<>();
	private final Object stateLock = new Object();

	@Nullable
	private volatile TrackingEngine engine;
	private volatile TrackingState state = TrackingState.IDLE;

	public static synchronized TrackingController getInstance(@NonNull Context context) {
		if (instance == null) {
			Context appCtx = context.getApplicationContext();
			instance = new TrackingController(appCtx, new DataHelper(appCtx));
		}
		return instance;
	}

	/**
	 * Package-private constructor for unit tests.
	 */
	TrackingController(@NonNull Context appContext, @NonNull DataHelper dataHelper) {
		this.appContext = appContext;
		this.dataHelper = dataHelper;
	}

	/**
	 * Package-private reset hook for isolating unit tests.
	 */
	public static synchronized void resetForTests() {
		instance = null;
	}

	/**
	 * Starts (or switches) tracking for the given track ID via {@link GPSLogger}.
	 */
	public void startTracking(long trackId) {
		if (trackId < 0) {
			return;
		}
		Intent intent = new Intent(appContext, GPSLogger.class);
		intent.setAction(ACTION_START_TRACKING);
		intent.putExtra(TrackContentProvider.Schema.COL_TRACK_ID, trackId);
		ContextCompat.startForegroundService(appContext, intent);
	}

	/**
	 * Stops the active track if one is running. Never calls {@code startForegroundService}.
	 * If the service is not alive in memory, deactivates any active track in the DB
	 * and resets state to {@link TrackingState#IDLE}.
	 */
	public void stopTracking() {
		TrackingEngine currentEngine = engine;
		if (currentEngine != null) {
			currentEngine.stopTracking();
			return;
		}

		long activeTrackId = dataHelper.getActiveTrackId();
		if (activeTrackId != TrackingState.NO_TRACK_ID) {
			dataHelper.stopTracking(activeTrackId);
		}
		updateState(TrackingState.IDLE);
	}

	@NonNull
	public TrackingState getState() {
		return state;
	}

	public boolean isTracking() {
		return state.isTracking();
	}

	public long getCurrentTrackId() {
		return state.getTrackId();
	}

	/**
	 * Registers a listener and immediately delivers the current {@link TrackingState}.
	 * Does not start tracking.
	 */
	public void addListener(@NonNull TrackingStateListener listener) {
		listeners.add(listener);
		deliverToListener(listener, state);
	}

	public void removeListener(@NonNull TrackingStateListener listener) {
		listeners.remove(listener);
	}

	/**
	 * Called by {@link GPSLogger#onCreate()}.
	 */
	void attachEngine(@NonNull TrackingEngine engine) {
		this.engine = engine;
	}

	/**
	 * Called by {@link GPSLogger#onDestroy()}. Uses identity check so an old
	 * instance cannot clear a newer service's reference.
	 */
	void detachEngine(@NonNull TrackingEngine engine) {
		if (this.engine == engine) {
			this.engine = null;
		}
	}

	/**
	 * Publishes a new tracking state snapshot if it differs from the current state.
	 */
	void updateState(@NonNull TrackingState newState) {
		synchronized (stateLock) {
			if (state.equals(newState)) {
				return;
			}
			state = newState;
		}
		notifyListeners(newState);
	}

	private void notifyListeners(@NonNull TrackingState newState) {
		if (Looper.myLooper() == Looper.getMainLooper()) {
			for (TrackingStateListener listener : listeners) {
				listener.onTrackingStateChanged(newState);
			}
		} else {
			mainHandler.post(() -> {
				for (TrackingStateListener listener : listeners) {
					listener.onTrackingStateChanged(newState);
				}
			});
		}
	}

	private void deliverToListener(@NonNull TrackingStateListener listener, @NonNull TrackingState snapshot) {
		if (Looper.myLooper() == Looper.getMainLooper()) {
			listener.onTrackingStateChanged(snapshot);
		} else {
			mainHandler.post(() -> listener.onTrackingStateChanged(snapshot));
		}
	}
}
