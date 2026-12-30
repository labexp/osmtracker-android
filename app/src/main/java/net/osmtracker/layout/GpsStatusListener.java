package net.osmtracker.layout;

/**
 * Callback interface decoupling {@link GpsStatusRecord} from {@code TrackLogger}
 * so any Activity can host the GPS status bar.
 */
public interface GpsStatusListener {

	void onGpsEnabled();

	void onGpsDisabled();

	boolean areActionButtonsEnabled();
}
