package com.walls.bili_tools.base;

import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * HttpClientUtil是一个用于发送HTTP请求的工具类
 * 封装了常用的HTTP GET请求方法，并处理了Cookie和请求头
 */
public class HttpClientUtil {
    // 创建一个默认的HTTP客户端
    private static final CloseableHttpClient CLIENT = HttpClients.createDefault();
    // 获取Cookie管理器实例
    private static final CookieManager COOKIE = CookieManager.getInstance();

    /**
     * 发送HTTP GET请求
     * @param url 请求的URL地址
     * @param extraHeaders 额外的请求头信息
     * @return 返回服务器响应的字符串内容
     * @throws Exception 如果请求过程中发生异常
     */
    public static String get(String url, Map<String, String> extraHeaders) throws Exception {
        // 创建GET请求对象
        HttpGet get = new HttpGet(url);
        // 初始化请求头Map
        Map<String, String> headers = new HashMap<>();
        // 设置User-Agent和Referer请求头
        headers.put("User-Agent", Constant.UA);
        headers.put("Referer", "https://www.bilibili.com/");

        // 如果有额外的请求头，添加到headers中
        if (extraHeaders != null) headers.putAll(extraHeaders);
        // 如果有Cookie信息，添加到请求头中
        if (COOKIE.hasCookie()) headers.put("Cookie", COOKIE.getCookieHeader());

        // 遍历headers，将所有请求头添加到GET请求中
        headers.forEach(get::addHeader);

        // 执行请求并处理响应
        try (CloseableHttpResponse resp = CLIENT.execute(get)) {
            // 将响应实体转换为字符串并返回
            return EntityUtils.toString(resp.getEntity(), StandardCharsets.UTF_8);
        }
    }

    /**
     * 发送HTTP GET请求（不带额外请求头）
     * @param url 请求的URL地址
     * @return 返回服务器响应的字符串内容
     * @throws Exception 如果请求过程中发生异常
     */
    public static String get(String url) throws Exception {
        // 调用带额外请求头的get方法，传入null作为额外请求头
        return get(url, null);
    }
}
