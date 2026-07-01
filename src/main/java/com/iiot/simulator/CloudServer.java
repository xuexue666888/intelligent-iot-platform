package com.iiot.simulator;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

/**
 * 云端服务器 — 基于 ServerSocket 的纯 Java HTTP 服务器，接收传感器数据并调用 DeepSeek AI 诊断。
 *
 * <pre>
 * 启动：java com.iiot.simulator.CloudServer
 * 接口：POST /report   Content-Type: application/json
 * 请求体示例：
 *   {"deviceId":"DEV-001","temperature":72.5,"vibration":0.35,"voltage":3.2}
 * </pre>
 */
public class CloudServer {

    private static final int PORT = 8080;
    private static final String DEEPSEEK_URL = "https://api.deepseek.com/v1/chat/completions";
    private static final String DEEPSEEK_MODEL = "deepseek-chat";

    public static void main(String[] args) throws IOException {
        ServerSocket serverSocket = new ServerSocket(PORT);
        System.out.println("云端服务已启动，监听端口 " + PORT + "...");

        //noinspection InfiniteLoopStatement
        while (true) {
            Socket client = serverSocket.accept();
            new Thread(() -> handleClient(client)).start();
        }
    }

    /**
     * 处理单个客户端连接：解析 HTTP 请求 → 路由 → 返回响应
     */
    private static void handleClient(Socket client) {
        try (client;
             BufferedReader reader = new BufferedReader(
                     new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
             OutputStream out = client.getOutputStream()) {

            // ---- 解析请求行 ----
            String requestLine = reader.readLine();
            if (requestLine == null || requestLine.isBlank()) {
                return;
            }
            String[] parts = requestLine.split(" ");
            if (parts.length < 2) {
                return;
            }
            String method = parts[0];
            String path = parts[1];

            // ---- 读取请求头 ----
            int contentLength = 0;
            String line;
            while (!(line = reader.readLine()).isEmpty()) {
                if (line.toLowerCase().startsWith("content-length:")) {
                    contentLength = Integer.parseInt(line.substring("content-length:".length()).trim());
                }
            }

            // ---- 读取请求体 ----
            String body = "";
            if (contentLength > 0) {
                char[] buf = new char[contentLength];
                int read = reader.read(buf, 0, contentLength);
                if (read > 0) {
                    body = new String(buf, 0, read);
                }
            }

            // ---- 路由分发 ----
            if ("POST".equalsIgnoreCase(method) && "/report".equals(path)) {
                handleReport(body, out);
            } else {
                sendHttpResponse(out, 404, "{\"error\":\"未找到路径: " + path + "\"}");
            }

        } catch (Exception e) {
            // 客户端异常断开，静默关闭
        }
    }

    /**
     * 处理 POST /report 请求
     */
    private static void handleReport(String body, OutputStream out) throws IOException {
        // 解析传感器数据
        SensorData data;
        try {
            data = parseSensorData(body);
        } catch (Exception e) {
            sendHttpResponse(out, 400, "{\"error\":\"请求体格式错误，需要包含 temperature/voltage/vibration 字段\"}");
            return;
        }

        // 边缘判断 + AI 诊断
        String diagnosis = DiagnosisService.diagnose(data);

        // 构建响应 JSON
        String response = String.format(
                "{\"deviceId\":\"%s\",\"temperature\":%.2f,\"voltage\":%.2f,\"vibration\":%.2f," +
                        "\"suspicious\":%s,\"diagnosis\":\"%s\"}",
                data.getDeviceId(), data.getTemperature(), data.getVoltage(),
                data.getVibration(),
                EdgeAnalyzer.isSuspicious(data),
                escapeJson(diagnosis)
        );

        sendHttpResponse(out, 200, response);
    }

    // ==================== HTTP 响应构建 ====================

    private static void sendHttpResponse(OutputStream out, int statusCode, String body) throws IOException {
        String statusText = statusCode == 200 ? "OK" :
                statusCode == 400 ? "Bad Request" :
                        statusCode == 404 ? "Not Found" : "Error";
        byte[] bodyBytes = body.getBytes(StandardCharsets.UTF_8);

        String header = "HTTP/1.1 " + statusCode + " " + statusText + "\r\n" +
                "Content-Type: application/json; charset=utf-8\r\n" +
                "Content-Length: " + bodyBytes.length + "\r\n" +
                "Connection: close\r\n" +
                "\r\n";

        out.write(header.getBytes(StandardCharsets.UTF_8));
        out.write(bodyBytes);
        out.flush();
    }

    // ==================== JSON 解析 ====================

    private static SensorData parseSensorData(String json) {
        double temperature = extractDouble(json, "temperature");
        double voltage = extractDouble(json, "voltage");
        double vibration = extractDouble(json, "vibration");
        String deviceId = extractString(json, "deviceId");
        return new SensorData(deviceId, temperature, vibration, voltage, null, false);
    }

    private static double extractDouble(String json, String key) {
        String search = "\"" + key + "\"";
        int start = json.indexOf(search);
        if (start < 0) throw new IllegalArgumentException("missing key: " + key);
        start = json.indexOf(":", start) + 1;
        int end = start;
        while (end < json.length() && (Character.isDigit(json.charAt(end))
                || json.charAt(end) == '.' || json.charAt(end) == '-' || json.charAt(end) == 'e')) {
            end++;
        }
        return Double.parseDouble(json.substring(start, end).trim());
    }

    private static String extractString(String json, String key) {
        String search = "\"" + key + "\"";
        int start = json.indexOf(search);
        if (start < 0) return "unknown";
        start = json.indexOf("\"", json.indexOf(":", start) + 1) + 1;
        int end = json.indexOf("\"", start);
        return json.substring(start, end);
    }

    // ==================== 诊断服务 ====================

    static class DiagnosisService {

        private static final String API_KEY = System.getenv("DEEPSEEK_API_KEY");
        private static final HttpClient httpClient = HttpClient.newHttpClient();

        static String diagnose(SensorData data) {
            if (API_KEY == null || API_KEY.isBlank()) {
                return "AI 诊断服务暂时不可用：未设置 DEEPSEEK_API_KEY 环境变量";
            }

            String prompt = String.format(
                    "设备温度 %.2f 度，电压 %.2f 伏，振动 %.2f Hz，"
                            + "请判断设备是否存在异常并给出简要维护建议不超过50字",
                    data.getTemperature(), data.getVoltage(), data.getVibration()
            );

            String requestBody = String.format(
                    "{\"model\":\"%s\",\"messages\":[{\"role\":\"user\",\"content\":\"%s\"}]}",
                    DEEPSEEK_MODEL, escapeJson(prompt)
            );

            try {
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(DEEPSEEK_URL))
                        .header("Authorization", "Bearer " + API_KEY)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                        .build();

                HttpResponse<String> response = httpClient.send(request,
                        HttpResponse.BodyHandlers.ofString());

                if (response.statusCode() == 200) {
                    return extractContent(response.body());
                }
                return "AI 诊断服务暂时不可用：API 返回状态码 " + response.statusCode();
            } catch (Exception e) {
                return "AI 诊断服务暂时不可用：" + e.getMessage();
            }
        }

        private static String extractContent(String responseBody) {
            String key = "\"content\":\"";
            int start = responseBody.indexOf(key);
            if (start < 0) return "AI 诊断服务暂时不可用：响应格式异常";
            start += key.length();
            int end = responseBody.indexOf("\"", start);
            if (end < 0) return "AI 诊断服务暂时不可用：响应格式异常";
            return responseBody.substring(start, end)
                    .replace("\\n", "\n")
                    .replace("\\\"", "\"");
        }
    }

    // ==================== 工具方法 ====================

    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}
