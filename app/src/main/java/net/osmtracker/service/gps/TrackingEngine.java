package net.osmtracker.service.gps;

/**
 * Internal bridge implemented by {@link GPSLogger} so {@link TrackingController}
 * can issue commands directly when the service is alive in this process.
 */
interface TrackingEngine {

	void startTracking(long trackId);

	void stopTracking();
}
