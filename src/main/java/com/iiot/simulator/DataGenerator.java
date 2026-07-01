package com.iiot.simulator;

import java.time.LocalDateTime;
import java.util.concurrent.ThreadLocalRandom;

public class DataGenerator {

    private static final double ANOMALY_RATE = 0.05;

    private static final double TEMP_NORMAL_MIN = 20.0;
    private static final double TEMP_NORMAL_MAX = 30.0;
    private static final double TEMP_ANOMALY_MIN = 50.0;
    private static final double TEMP_ANOMALY_MAX = 80.0;

    private static final double VOLTAGE_MIN = 4.8;
    private static final double VOLTAGE_MAX = 5.2;

    private static final double VIBRATION_MIN = 0.1;
    private static final double VIBRATION_MAX = 0.5;

    private final String deviceId;

    public DataGenerator(String deviceId) {
        this.deviceId = deviceId;
    }

    public SensorData generate() {
        ThreadLocalRandom r = ThreadLocalRandom.current();

        boolean isAnomaly = r.nextDouble() < ANOMALY_RATE;

        double temperature = isAnomaly
                ? round(r.nextDouble(TEMP_ANOMALY_MIN, TEMP_ANOMALY_MAX))
                : round(r.nextDouble(TEMP_NORMAL_MIN, TEMP_NORMAL_MAX));

        double vibration = round(r.nextDouble(VIBRATION_MIN, VIBRATION_MAX));
        double voltage = round(r.nextDouble(VOLTAGE_MIN, VOLTAGE_MAX));

        return new SensorData(deviceId, temperature, vibration, voltage,
                LocalDateTime.now(), isAnomaly);
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
