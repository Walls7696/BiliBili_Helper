package com.walls.bili_tools.bili_search;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.walls.bili_tools.base.BiliApis;
import com.walls.bili_tools.base.HttpClientUtil;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * B站搜索服务。
 * <p>封装搜索参数构建、WBI 签名、API 调用及结果格式化逻辑。
 * 支持无 Cookie 的匿名搜索，但配置 Cookie 后可获取更完整的搜索结果。</p>
 *
 * <p><b>搜索流程：</b></p>
 * <ol>
 *   <li>构建搜索参数（关键词、分页、平台等）</li>
 *   <li>通过 WBI 签名生成带鉴权的查询字符串</li>
 *   <li>调用综合搜索 API 获取 JSON 响应</li>
 *   <li>解析并格式化为可读的文本结果</li>
 * </ol>
 */
public class BiliSearch {

    /** 搜索结果默认页码 */
    private static final String DEFAULT_PAGE = "1";

    /** 搜索结果每页条数 */
    private static final String DEFAULT_PAGE_SIZE = "20";

    /**
     * 根据关键词执行 B站综合搜索，返回格式化后的搜索结果文本。
     *
     * @param keyword      搜索关键词
     * @param cookieValue  用户 Cookie（可为 {@code null}，为空时以无登录态请求）
     * @return 格式化后的搜索结果文本
     * @throws Exception 签名、网络请求或解析失败时抛出
     */
    public static String search(String keyword, String cookieValue) throws Exception {
        // 构建搜索请求参数
        Map<String, String> searchParams = new LinkedHashMap<>();
        searchParams.put("keyword", keyword);
        searchParams.put("page", DEFAULT_PAGE);
        searchParams.put("page_size", DEFAULT_PAGE_SIZE);
        searchParams.put("platform", "web");
        searchParams.put("web_location", "1430654");

        // WBI 签名并拼接完整请求 URL
        String signedQueryString = BiliApis.signSearchParams(searchParams);
        String fullRequestUrl = BiliApis.SEARCH_API_URL + "?" + signedQueryString;

        // 发送 HTTP 请求（Cookie 可为空，空时以匿名身份搜索）
        String effectiveCookie = cookieValue != null ? cookieValue : "";
        String rawJsonResponse = HttpClientUtil.doGet(fullRequestUrl, effectiveCookie);

        return formatSearchResults(rawJsonResponse);
    }

    /**
     * 解析 B站综合搜索 API 的 JSON 响应，提取视频结果并格式化为可读文本。
     * <p>综合搜索 API 返回的 {@code data.result} 是一个数组，
     * 每个元素包含 {@code result_type} 字段标识结果类型（如 "video"、"media" 等），
     * 本方法仅提取视频类型的结果。</p>
     *
     * @param rawJsonResponse API 返回的原始 JSON 字符串
     * @return 格式化后的搜索结果文本
     */
    private static String formatSearchResults(String rawJsonResponse) {
        JSONObject responseJson = JSON.parseObject(rawJsonResponse);
        int responseCode = responseJson.getIntValue("code");
        if (responseCode != 0) {
            return "请求失败 [code=" + responseCode + "]：" + responseJson.getString("message");
        }

        JSONObject dataObject = responseJson.getJSONObject("data");
        int totalResults = dataObject.getIntValue("numResults");
        int currentPage = dataObject.getIntValue("page");

        StringBuilder resultBuilder = new StringBuilder();
        resultBuilder.append("===== 搜索结果 =====\n");
        resultBuilder.append("总结果数：").append(totalResults).append("  当前页：").append(currentPage).append("\n\n");

        // 遍历结果分组，每个分组对应一种结果类型（视频、番剧、用户等）
        JSONArray resultGroups = dataObject.getJSONArray("result");
        if (resultGroups == null || resultGroups.isEmpty()) {
            resultBuilder.append("未找到相关结果");
            return resultBuilder.toString();
        }

        for (int i = 0; i < resultGroups.size(); i++) {
            JSONObject resultGroup = resultGroups.getJSONObject(i);
            String resultType = resultGroup.getString("result_type");

            // 仅处理视频类型结果
            if ("video".equals(resultType)) {
                JSONArray videoList = resultGroup.getJSONArray("data");
                if (videoList == null || videoList.isEmpty()) continue;

                resultBuilder.append("▶ 视频结果（").append(videoList.size()).append(" 条）\n");
                resultBuilder.append("─".repeat(50)).append("\n");

                for (int j = 0; j < videoList.size(); j++) {
                    JSONObject videoItem = videoList.getJSONObject(j);
                    resultBuilder.append(formatVideoResultItem(videoItem, j + 1));
                }
            }
        }

        return resultBuilder.toString();
    }

    /**
     * 格式化单个视频搜索结果条目为可读文本。
     * <p>提取视频标题、UP主、时长、BV号、播放量、点赞数、收藏数、弹幕数、评论数、简介、标签及链接。</p>
     *
     * @param videoJson 视频结果 JSON 对象
     * @param index     结果序号（从 1 开始）
     * @return 格式化后的单条视频结果文本
     */
    private static String formatVideoResultItem(JSONObject videoJson, int index) {
        StringBuilder itemBuilder = new StringBuilder();

        // 提取视频基本信息
        String title = stripHtmlTags(videoJson.getString("title"));
        String authorName = videoJson.getString("author");
        String videoBvid = videoJson.getString("bvid");
        String duration = videoJson.getString("duration");

        // 提取视频统计数据
        long playCount = videoJson.getLongValue("play");
        long likeCount = videoJson.getLongValue("like");
        long favoriteCount = videoJson.getLongValue("favorites");
        long danmakuCount = videoJson.getLongValue("danmaku");
        long commentCount = videoJson.getLongValue("review");

        // 提取视频简介和标签
        String description = stripHtmlTags(videoJson.getString("description"));
        String tags = videoJson.getString("tag");

        // 组装格式化输出
        itemBuilder.append("[").append(index).append("] ").append(title).append("\n");
        itemBuilder.append("    UP主：").append(authorName);
        itemBuilder.append("  时长：").append(duration);
        itemBuilder.append("  BV号：").append(videoBvid).append("\n");
        itemBuilder.append("    播放：").append(formatHumanReadableCount(playCount));
        itemBuilder.append("  点赞：").append(formatHumanReadableCount(likeCount));
        itemBuilder.append("  收藏：").append(formatHumanReadableCount(favoriteCount));
        itemBuilder.append("  弹幕：").append(formatHumanReadableCount(danmakuCount));
        itemBuilder.append("  评论：").append(formatHumanReadableCount(commentCount)).append("\n");

        // 简介截断显示（超过 80 字符时截断并加省略号）
        if (description != null && !description.isEmpty()) {
            if (description.length() > MAX_DESCRIPTION_LENGTH) {
                description = description.substring(0, MAX_DESCRIPTION_LENGTH) + "...";
            }
            itemBuilder.append("    简介：").append(description).append("\n");
        }
        if (tags != null && !tags.isEmpty()) {
            itemBuilder.append("    标签：").append(tags).append("\n");
        }
        itemBuilder.append("    链接：https://www.bilibili.com/video/").append(videoBvid).append("\n");
        itemBuilder.append("\n");

        return itemBuilder.toString();
    }

    /** 视频简介最大显示长度（超过此长度将截断并加省略号） */
    private static final int MAX_DESCRIPTION_LENGTH = 80;

    /**
     * 去除 HTML 标签，返回纯文本内容。
     * <p>搜索结果标题中包含 {@code <em class="keyword">} 高亮标签，
     * 需要去除这些 HTML 标签以显示纯文本标题。</p>
     *
     * @param text 包含 HTML 标签的原始文本
     * @return 去除 HTML 标签后的纯文本；输入为 {@code null} 时返回空字符串
     */
    private static String stripHtmlTags(String text) {
        if (text == null) return "";
        return text.replaceAll("<[^>]+>", "");
    }

    /**
     * 将数值格式化为易读的中文缩写（如 784845 → 78.4万）。
     * <p>超过 10000 的数值以“万”为单位显示，保留一位小数；
     * 否则直接返回原始数值字符串。</p>
     *
     * @param count 原始数值
     * @return 格式化后的可读字符串
     */
    private static String formatHumanReadableCount(long count) {
        if (count >= 10000) {
            return String.format("%.1f万", count / 10000.0);
        }
        return String.valueOf(count);
    }
}
