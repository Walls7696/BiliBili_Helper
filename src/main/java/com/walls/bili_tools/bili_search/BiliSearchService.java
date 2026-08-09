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
 * <p>封装搜索参数构建、WBI 签名、API 调用及结果格式化逻辑。</p>
 */
public class BiliSearchService {

    /**
     * 根据关键词执行 B站综合搜索，返回格式化后的搜索结果文本。
     *
     * @param keyword      搜索关键词
     * @param cookieValue  用户 Cookie（可为空，为空时以无登录态请求）
     * @return 格式化后的搜索结果文本
     */
    public static String search(String keyword, String cookieValue) throws Exception {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("keyword", keyword);
        params.put("page", "1");
        params.put("page_size", "20");
        params.put("platform", "web");
        params.put("web_location", "1430654");

        String signedQuery = BiliApis.signSearchParams(params);
        String fullUrl = BiliApis.SEARCH_API_URL + "?" + signedQuery;

        String cookie = cookieValue != null ? cookieValue : "";
        String rawJson = HttpClientUtil.doGet(fullUrl, cookie);

        return formatSearchResult(rawJson);
    }

    /**
     * 解析 B站综合搜索 API 的 JSON 响应，提取视频结果并格式化为可读文本。
     */
    private static String formatSearchResult(String rawJson) {
        JSONObject json = JSON.parseObject(rawJson);
        int code = json.getIntValue("code");
        if (code != 0) {
            return "请求失败 [code=" + code + "]：" + json.getString("message");
        }

        JSONObject data = json.getJSONObject("data");
        int numResults = data.getIntValue("numResults");
        int page = data.getIntValue("page");

        StringBuilder sb = new StringBuilder();
        sb.append("===== 搜索结果 =====\n");
        sb.append("总结果数：").append(numResults).append("  当前页：").append(page).append("\n\n");

        JSONArray resultGroups = data.getJSONArray("result");
        if (resultGroups == null || resultGroups.isEmpty()) {
            sb.append("未找到相关结果");
            return sb.toString();
        }

        for (int i = 0; i < resultGroups.size(); i++) {
            JSONObject group = resultGroups.getJSONObject(i);
            String resultType = group.getString("result_type");

            if ("video".equals(resultType)) {
                JSONArray videos = group.getJSONArray("data");
                if (videos == null || videos.isEmpty()) continue;

                sb.append("▶ 视频结果（").append(videos.size()).append(" 条）\n");
                sb.append("─".repeat(50)).append("\n");

                for (int j = 0; j < videos.size(); j++) {
                    JSONObject video = videos.getJSONObject(j);
                    sb.append(formatVideoItem(video, j + 1));
                }
            }
        }

        return sb.toString();
    }

    /**
     * 格式化单个视频搜索结果条目。
     */
    private static String formatVideoItem(JSONObject video, int index) {
        StringBuilder sb = new StringBuilder();
        String title = stripHtmlTags(video.getString("title"));
        String author = video.getString("author");
        String bvid = video.getString("bvid");
        String duration = video.getString("duration");
        long play = video.getLongValue("play");
        long like = video.getLongValue("like");
        long favorites = video.getLongValue("favorites");
        long danmaku = video.getLongValue("danmaku");
        long review = video.getLongValue("review");
        String description = stripHtmlTags(video.getString("description"));
        String tag = video.getString("tag");

        sb.append("[").append(index).append("] ").append(title).append("\n");
        sb.append("    UP主：").append(author);
        sb.append("  时长：").append(duration);
        sb.append("  BV号：").append(bvid).append("\n");
        sb.append("    播放：").append(formatCount(play));
        sb.append("  点赞：").append(formatCount(like));
        sb.append("  收藏：").append(formatCount(favorites));
        sb.append("  弹幕：").append(formatCount(danmaku));
        sb.append("  评论：").append(formatCount(review)).append("\n");
        if (description != null && !description.isEmpty()) {
            if (description.length() > 80) {
                description = description.substring(0, 80) + "...";
            }
            sb.append("    简介：").append(description).append("\n");
        }
        if (tag != null && !tag.isEmpty()) {
            sb.append("    标签：").append(tag).append("\n");
        }
        sb.append("    链接：https://www.bilibili.com/video/").append(bvid).append("\n");
        sb.append("\n");

        return sb.toString();
    }

    /**
     * 去除 HTML 标签（搜索结果标题中包含 {@code <em class="keyword">} 高亮标签）。
     */
    private static String stripHtmlTags(String text) {
        if (text == null) return "";
        return text.replaceAll("<[^>]+>", "");
    }

    /**
     * 将数值格式化为易读的缩写（如 784845 → 78.4万）。
     */
    private static String formatCount(long count) {
        if (count >= 10000) {
            return String.format("%.1f万", count / 10000.0);
        }
        return String.valueOf(count);
    }
}
