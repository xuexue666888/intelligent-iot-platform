package com.iiot.simulator;

import java.time.LocalDateTime;

public class SensorData {

    private String deviceId;
    private double temperature;
    private double vibration;
    private double voltage;
    private LocalDateTime timestamp;
    private boolean isAnomaly;

    public SensorData() {
    }

    public SensorData(String deviceId, double temperature, double vibration,
                      double voltage, LocalDateTime timestamp, boolean isAnomaly) {
        this.deviceId = deviceId;
        this.temperature = temperature;
        this.vibration = vibration;
        this.voltage = voltage;
        this.timestamp = timestamp;
        this.isAnomaly = isAnomaly;
    }

    public String getDeviceId() { return deviceId; }
    public void setDeviceId(String deviceId) { this.deviceId = deviceId; }

    public double getTemperature() { return temperature; }
    public void setTemperature(double temperature) { this.temperature = temperature; }

    public double getVibration() { return vibration; }
    public void setVibration(double vibration) { this.vibration = vibration; }

    public double getVoltage() { return voltage; }
    public void setVoltage(double voltage) { this.voltage = voltage; }

    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }

    public boolean isAnomaly() { return isAnomaly; }
    public void setAnomaly(boolean anomaly) { isAnomaly = anomaly; }

    @Override
    public String toString() {
        String flag = isAnomaly ? " [异常!]" : "";
        return String.format(
                "[%s] 设备: %s | 温度: %.2f ℃ | 振动: %.2f | 电压: %.2f V%s",
                timestamp, deviceId, temperature, vibration, voltage, flag
        );
    }
}
