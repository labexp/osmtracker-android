package net.osmtracker.service.gps;

import androidx.annotation.NonNull;

/**
 * Listener notified whenever the global {@link TrackingState} changes.
 */
@FunctionalInterface
public interface TrackingStateListener {

	/**
	 * Called with the latest immutable tracking state snapshot.
	 */
	void onTrackingStateChanged(@NonNull TrackingState state);
}
