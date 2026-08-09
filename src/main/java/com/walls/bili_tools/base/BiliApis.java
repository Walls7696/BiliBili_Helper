package com.walls.bili_tools.base;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.TreeMap;

/**
 * B站 API 地址常量集合。
 * <p>集中管理所有 B站接口的基础 URL 与请求头信息，便于统一维护。
 * 同时提供 WBI 签名鉴权工具方法，用于综合搜索等需要 WBI 鉴权的接口。</p>
 */
public final class BiliApis {

    /** B站 API 根地址 */
    public static final String API_BASE_URL = "https://api.bilibili.com";

    /** 综合搜索接口（WBI 签名鉴权） */
    public static final String SEARCH_API_URL = API_BASE_URL + "/x/web-interface/wbi/search/all/v2";

    /** 导航信息接口（用于获取 WBI 签名所需的 img_key 与 sub_key） */
    public static final String NAV_API_URL = API_BASE_URL + "/x/web-interface/nav";

    /** 大会员经验领取接口 */
    public static final String VIP_EXP_API_URL = API_BASE_URL + "/x/vip/experience/add";

    /** 模拟浏览器的 User-Agent 标识 */
    public static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/128.0.0.0 Safari/537.36";

    /** WBI 密钥混排表（固定 64 位索引置换） */
    private static final int[] MIXIN_KEY_TABLE = {
            46, 47, 18, 2, 53, 8, 23, 32, 15, 50, 10, 31, 58, 3, 45, 35,
            27, 43, 5, 49, 33, 9, 42, 19, 29, 28, 14, 39, 12, 38, 41, 13,
            37, 48, 7, 16, 24, 55, 40, 61, 26, 17, 0, 1, 60, 51, 30, 4,
            22, 25, 54, 21, 56, 59, 6, 63, 57, 62, 11, 36, 20, 34, 44, 52
    };

    /** 缓存的 WBI img_key，用于签名鉴权（懒加载，线程安全） */
    private static volatile String cachedWbiImgKey;

    /** 缓存的 WBI sub_key，用于签名鉴权（懒加载，线程安全） */
    private static volatile String cachedWbiSubKey;

    private BiliApis() {
        // 工具类禁止实例化
    }

    // ==================== WBI 签名鉴权 ====================

    /**
     * 从 B站导航接口获取 WBI 签名所需的 img_key 与 sub_key，并缓存到静态字段。
     * <p>WBI 签名需要两个密钥片段，分别从导航接口响应的
     * {@code data.wbi_img.img_url} 和 {@code data.wbi_img.sub_url} 中提取文件名部分。
     * 该方法为线程安全的同步方法，仅在首次调用时发起网络请求，后续调用直接返回缓存。</p>
     *
     * @throws Exception 请求或解析失败时抛出
     */
    public static synchronized void fetchWbiKeys() throws Exception {
        // 双重检查：若密钥已缓存则直接返回，避免重复请求
        if (cachedWbiImgKey != null && cachedWbiSubKey != null) {
            return;
        }

        // 请求导航接口获取 WBI 密钥信息
        String navResponse = HttpClientUtil.doGet(NAV_API_URL, "");
        com.alibaba.fastjson2.JSONObject responseJson = com.alibaba.fastjson2.JSON.parseObject(navResponse);
        com.alibaba.fastjson2.JSONObject wbiImageInfo = responseJson.getJSONObject("data")
                .getJSONObject("wbi_img");

        // 从 img_url / sub_url 中提取文件名（去掉路径前缀和扩展名）作为密钥
        String imageUrl = wbiImageInfo.getString("img_url");
        String subUrl = wbiImageInfo.getString("sub_url");
        cachedWbiImgKey = imageUrl.substring(imageUrl.lastIndexOf('/') + 1, imageUrl.lastIndexOf('.'));
        cachedWbiSubKey = subUrl.substring(subUrl.lastIndexOf('/') + 1, subUrl.lastIndexOf('.'));
    }

    /**
     * 对搜索参数进行 WBI 签名，返回包含 w_rid 与 wts 的完整查询字符串。
     * <p>WBI 签名流程：
     * <ol>
     *   <li>获取 img_key 和 sub_key，拼接后按混排表重排截取前 32 位生成 mixin_key</li>
     *   <li>在原始参数中追加 wts（当前秒级时间戳）</li>
     *   <li>将所有参数按 key 字典序排列，拼接为 query string</li>
     *   <li>计算 MD5(query_string + mixin_key) 作为 w_rid 追加到末尾</li>
     * </ol>
     * </p>
     *
     * @param searchParams 原始搜索参数（不含 w_rid / wts），方法会直接修改该 Map
     * @return URL 编码后的完整查询字符串（含 w_rid 和 wts）
     * @throws Exception 签名过程失败时抛出
     */
    public static String signSearchParams(Map<String, String> searchParams) throws Exception {
        fetchWbiKeys();

        // 第一步：将 img_key 和 sub_key 拼接后，按混排表索引重排，截取前 32 位生成 mixin_key
        String combinedRawKey = cachedWbiImgKey + cachedWbiSubKey;
        StringBuilder mixinKeyBuilder = new StringBuilder(32);
        for (int i = 0; i < 32; i++) {
            mixinKeyBuilder.append(combinedRawKey.charAt(MIXIN_KEY_TABLE[i]));
        }

        // 第二步：追加 wts 时间戳（秒级），防止签名重放攻击
        searchParams.put("wts", String.valueOf(System.currentTimeMillis() / 1000));

        // 第三步：按 key 字典序排列所有参数，拼接为标准 query string 格式
        TreeMap<String, String> sortedParams = new TreeMap<>(searchParams);
        StringBuilder queryStringBuilder = new StringBuilder();
        for (Map.Entry<String, String> entry : sortedParams.entrySet()) {
            if (!queryStringBuilder.isEmpty()) {
                queryStringBuilder.append('&');
            }
            queryStringBuilder.append(URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8));
            queryStringBuilder.append('=');
            queryStringBuilder.append(URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8));
        }

        // 第四步：计算 w_rid = MD5(query_string + mixin_key)，追加到查询字符串末尾
        String wbiRequestId = calculateMd5Hex(queryStringBuilder.toString() + mixinKeyBuilder);
        queryStringBuilder.append("&w_rid=").append(wbiRequestId);

        return queryStringBuilder.toString();
    }

    /**
     * 计算字符串的 MD5 十六进制摘要（32 位小写十六进制字符串）。
     *
     * @param input 待计算的原始字符串
     * @return 32 位小写十六进制 MD5 摘要
     * @throws Exception MD5 算法不可用时抛出
     */
    private static String calculateMd5Hex(String input) throws Exception {
        MessageDigest md5Digest = MessageDigest.getInstance("MD5");
        byte[] digestBytes = md5Digest.digest(input.getBytes(StandardCharsets.UTF_8));
        StringBuilder hexStringBuilder = new StringBuilder();
        for (byte b : digestBytes) {
            hexStringBuilder.append(String.format("%02x", b & 0xff));
        }
        return hexStringBuilder.toString();
    }
}
