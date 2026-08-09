package com.walls.bili_tools.bili_vip_exp_receiver;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.walls.bili_tools.base.BiliApis;
import com.walls.bili_tools.base.HttpClientUtil;

import java.io.IOException;

/**
 * B站大会员经验领取服务。
 * <p>调用 B站大会员经验领取接口（{@code /x/vip/experience/add}），
 * 为已登录的大会员用户领取每日成长值经验。
 * 该接口需要用户拥有有效的大会员身份才能成功领取。</p>
 *
 * <p><b>已知响应码：</b></p>
 * <ul>
 *   <li>{@code 0} — 签到成功，经验已领取</li>
 *   <li>{@code 69198} — 今日经验已领取（无需重复操作）</li>
 *   <li>{@code 235006} — 任务未完成（需先完成指定任务才能领取经验）</li>
 *   <li>{@code 235004} — 请求频繁，需稍后再试</li>
 *   <li>{@code 235007} — 当前非有效大会员，无法领取经验</li>
 * </ul>
 */
public class BiliVipExpReceiver {

    /** 签到成功，经验已领取 */
    private static final int CODE_SUCCESS = 0;

    /** 今日经验已领取，无需重复操作 */
    private static final int CODE_ALREADY_CLAIMED = 69198;

    /** 任务未完成，需先完成指定任务才能领取经验 */
    private static final int CODE_TASK_NOT_COMPLETED = 235006;

    /** 请求频繁，需稍后再试 */
    private static final int CODE_REQUEST_TOO_FREQUENT = 235004;

    /** 当前非有效大会员，无法领取经验 */
    private static final int CODE_NOT_VIP_MEMBER = 235007;

    /**
     * 执行大会员经验领取操作。
     * <p>向 B站大会员经验接口发送 POST 请求，根据响应码返回对应的中文结果描述：</p>
     * <ul>
     *   <li>{@code code=0}：签到成功，经验已领取</li>
     *   <li>{@code code=69198}：今日经验已领取，无需重复操作</li>
     *   <li>{@code code=235006}：任务未完成，需先完成指定任务</li>
     *   <li>{@code code=235004}：请求频繁，请稍后再试</li>
      *   <li>{@code code=235007}：当前非有效大会员，无法领取经验</li>
     *   <li>其他：通用失败信息</li>
     * </ul>
     *
     * @param cookieValue 用户登录凭证 Cookie（不能为空）
     * @return 领取结果描述文本，包含成功/失败状态和详细信息
     */
    public static String receive(String cookieValue) {
        if (cookieValue == null || cookieValue.isBlank()) {
            return "失败：Cookie 为空，请先填写有效的 Cookie";
        }

        try {
            // 发送 POST 请求领取经验
            String responseBody = HttpClientUtil.doPost(BiliApis.VIP_EXP_API_URL, cookieValue);
            JSONObject responseJson = JSON.parseObject(responseBody);

            // 解析响应状态码、消息及 data 字段
            int responseCode = responseJson.getIntValue("code");
            String responseMessage = responseJson.getString("message");
            JSONObject dataObject = responseJson.getJSONObject("data");
            boolean isGranted = dataObject != null && dataObject.getBooleanValue("is_grant");

            return formatReceiveResult(responseCode, responseMessage, isGranted);
        } catch (IOException e) {
            return "签到异常：" + e.getMessage();
        }
    }

    /**
     * 根据 API 响应码格式化签到结果描述。
     *
     * @param responseCode    API 响应状态码
     * @param responseMessage API 响应消息
     * @param isGranted       是否成功领取经验（{@code data.is_grant}）
     * @return 人类可读的签到结果文本
     */
    private static String formatReceiveResult(int responseCode, String responseMessage, boolean isGranted) {
        return switch (responseCode) {
            case CODE_SUCCESS ->
                // 签到成功，经验已发放（is_grant=true）
                    "签到成功：" + (responseMessage != null ? responseMessage : "经验已领取");
            case CODE_ALREADY_CLAIMED ->
                // 今日经验已领取，无需重复操作（is_grant=false）
                    "今日经验已领取，无需重复操作";
            case CODE_TASK_NOT_COMPLETED ->
                // 任务未完成，需先完成指定任务才能领取经验（is_grant=false）
                    "签到失败：任务未完成，请先完成指定任务后再领取经验";
            case CODE_REQUEST_TOO_FREQUENT ->
                // 请求过于频繁，需稍后再试（is_grant=false）
                    "签到失败：请求频繁，请稍后再试";
            case CODE_NOT_VIP_MEMBER ->
                // 当前账号非有效大会员，无法领取经验（is_grant=false）
                    "签到失败：当前账号非有效大会员，无法领取经验";
            default -> {
                // 其他未知错误码，附加 is_grant 状态供参考
                String detail = responseMessage != null ? responseMessage : "未知错误";
                yield "签到失败 [code=" + responseCode + "]：" + detail
                        + "（is_grant=" + isGranted + "）";
            }
        };
    }
}
