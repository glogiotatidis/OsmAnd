package net.osmand.plus.plugins.tpms;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks discovered sensors, selected sensor assignments, and latest readings.
 * Thread-safe: BLE callbacks arrive on arbitrary threads.
 */
public class TpmsSensorRegistry {

    /** All discovered sensors, keyed by sensor ID (MAC string). */
    private final ConcurrentHashMap<String, TpmsSensorReading> discovered = new ConcurrentHashMap<>();

    /** Selected sensor assignments: position -> sensor ID. */
    private final Map<TirePosition, String> assignments = Collections.synchronizedMap(new EnumMap<>(TirePosition.class));

    /** Latest readings for assigned sensors, keyed by position. */
    private final Map<TirePosition, TpmsSensorReading> latestByPosition = Collections.synchronizedMap(new EnumMap<>(TirePosition.class));

    /**
     * Called when a new advertisement is decoded.
     * Updates discovered map and, if the sensor is assigned, updates the position reading.
     */
    public void onReading(TpmsSensorReading reading) {
        discovered.put(reading.getSensorId(), reading);

        for (Map.Entry<TirePosition, String> entry : assignments.entrySet()) {
            if (entry.getValue().equals(reading.getSensorId())) {
                latestByPosition.put(entry.getKey(), reading);
            }
        }
    }

    /** Assign a sensor to a tire position. Removes any previous assignment for that position. */
    public void assign(TirePosition position, String sensorId) {
        unassignSensor(sensorId);
        assignments.put(position, sensorId);
        TpmsSensorReading current = discovered.get(sensorId);
        if (current != null) {
            latestByPosition.put(position, current);
        }
    }

    /** Remove any position assignment for the given sensor ID. */
    public void unassignSensor(String sensorId) {
        assignments.entrySet().removeIf(e -> e.getValue().equals(sensorId));
        latestByPosition.entrySet().removeIf(e -> e.getValue().getSensorId().equals(sensorId));
    }

    /** Remove the assignment for a position. */
    public void unassignPosition(TirePosition position) {
        assignments.remove(position);
        latestByPosition.remove(position);
    }

    /** Get the sensor ID assigned to a position, or null. */
    public String getAssignedSensorId(TirePosition position) {
        return assignments.get(position);
    }

    /** Get the latest reading for a position, or null. */
    public TpmsSensorReading getLatestReading(TirePosition position) {
        return latestByPosition.get(position);
    }

    /** Snapshot of all discovered sensors. */
    public Map<String, TpmsSensorReading> getDiscovered() {
        return Collections.unmodifiableMap(discovered);
    }

    /** Get the position assignments. */
    public Map<TirePosition, String> getAssignments() {
        return Collections.unmodifiableMap(assignments);
    }

    /**
     * Check if data for a position is stale.
     * @return true if no reading exists or the reading is older than the timeout
     */
    public boolean isStale(TirePosition position, long nowMs, long staleTimeoutMs) {
        TpmsSensorReading reading = latestByPosition.get(position);
        if (reading == null) {
            return assignments.containsKey(position);
        }
        return (nowMs - reading.getTimestampMs()) > staleTimeoutMs;
    }
}
