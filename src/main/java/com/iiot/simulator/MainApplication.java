package com.iiot.simulator;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public class MainApplication {

    private static final String CLOUD_URL = "http://localhost:8080/report";

    public static void main(String[] args) {
        System.out.println("设备模拟器启动...");

        DataGenerator generator = new DataGenerator("STANDALONE-001");
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();

        while (true) {
            SensorData data = generator.generate();

            String line = data.toString();
            if (EdgeAnalyzer.isSuspicious(data)) {
                line += " 【告警】异常数据！";
                String diagnosis = reportToCloud(httpClient, data);
                if (diagnosis != null) {
                    System.out.println("【云端诊断】" + diagnosis);
                }
            }
            System.out.println(line);

            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    /**
     * 将可疑数据上报到云端 /report 接口，返回诊断结果。
     *
     * @return 诊断文本；失败返回 null
     */
    private static String reportToCloud(HttpClient client, SensorData data) {
        try {
            String json = String.format(
                    "{\"deviceId\":\"%s\",\"temperature\":%.2f,\"voltage\":%.2f,\"vibration\":%.2f}",
                    data.getDeviceId(), data.getTemperature(), data.getVoltage(), data.getVibration()
            );

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(CLOUD_URL))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(5))
                    .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = client.send(request,
                    HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                return extractJsonString(response.body(), "diagnosis");
            }
            return null;
        } catch (Exception e) {
            System.out.println("【上报失败】云端服务不可达");
            return null;
        }
    }

    /** 从简单 JSON 中提取字符串字段值 */
    private static String extractJsonString(String json, String key) {
        String search = "\"" + key + "\"";
        int start = json.indexOf(search);
        if (start < 0) return null;
        start = json.indexOf("\"", json.indexOf(":", start) + 1) + 1;
        int end = json.indexOf("\"", start);
        return json.substring(start, end)
                .replace("\\n", "\n")
                .replace("\\\"", "\"");
    }
}
