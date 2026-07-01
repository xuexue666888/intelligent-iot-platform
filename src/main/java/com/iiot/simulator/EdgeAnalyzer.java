package com.iiot.simulator;

/**
 * 边缘分析器 — 对传感器数据做本地智能判断，标记可疑数据。
 */
public class EdgeAnalyzer {

    /** 温度告警阈值（℃） */
    private static final double TEMP_THRESHOLD = 45.0;

    /** 电压告警阈值（V） */
    private static final double VOLTAGE_THRESHOLD = 3.5;

    /**
     * 判断一条传感器数据是否可疑。
     *
     * @return true  温度超过 45℃ 或电压低于 3.5V
     *         false 数据正常
     */
    public static boolean isSuspicious(SensorData data) {
        return data.getTemperature() > TEMP_THRESHOLD
                || data.getVoltage() < VOLTAGE_THRESHOLD;
    }
}
