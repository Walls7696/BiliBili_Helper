package com.walls.bili_tools.base;

import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * HTTP 请求工具类。
 * <p>基于 Apache HttpClient 封装了 GET / POST 请求方法，
 * 使用单例连接池复用 {@link CloseableHttpClient}，避免频繁创建连接带来的性能开销。
 * 所有请求自动携带 Cookie 与 User-Agent 请求头，模拟浏览器访问。</p>
 *
 * <p><b>线程安全性：</b>底层 {@link CloseableHttpClient} 为线程安全实例，可在多线程环境中共享使用。</p>
 */
public final class HttpClientUtil {

    /** 全局共享的 HttpClient 实例（线程安全，支持连接池复用，应用生命周期内无需关闭） */
    private static final CloseableHttpClient SHARED_HTTP_CLIENT = HttpClients.createDefault();

    private HttpClientUtil() {
        // 工具类禁止实例化
    }

    /**
     * 发送带 Cookie 的 GET 请求。
     *
     * @param targetUrl   请求目标地址
     * @param cookieValue Cookie 鉴权字符串（为空时以无登录态请求）
     * @return 响应体文本（UTF-8 编码）
     * @throws IOException 网络请求失败或响应异常时抛出
     */
    public static String doGet(String targetUrl, String cookieValue) throws IOException {
        HttpGet httpGet = new HttpGet(targetUrl);
        httpGet.setHeader("Cookie", cookieValue);
        httpGet.setHeader("User-Agent", BiliApis.USER_AGENT);

        try (CloseableHttpResponse httpResponse = SHARED_HTTP_CLIENT.execute(httpGet)) {
            return EntityUtils.toString(httpResponse.getEntity(), StandardCharsets.UTF_8);
        }
    }

    /**
     * 发送带 Cookie 的 POST 请求。
     *
     * @param targetUrl   请求目标地址
     * @param cookieValue Cookie 鉴权字符串（为空时以无登录态请求）
     * @return 响应体文本（UTF-8 编码）
     * @throws IOException 网络请求失败或响应异常时抛出
     */
    public static String doPost(String targetUrl, String cookieValue) throws IOException {
        HttpPost httpPost = new HttpPost(targetUrl);
        httpPost.setHeader("Cookie", cookieValue);
        httpPost.setHeader("User-Agent", BiliApis.USER_AGENT);

        try (CloseableHttpResponse httpResponse = SHARED_HTTP_CLIENT.execute(httpPost)) {
            return EntityUtils.toString(httpResponse.getEntity(), StandardCharsets.UTF_8);
        }
    }
}
