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
 */
public class BiliVipExpReceiver {

    /**
     * 执行大会员经验领取操作。
     * <p>向 B站大会员经验接口发送 POST 请求，解析响应中的状态码和消息，
     * 返回人类可读的结果描述。</p>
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

            // 解析响应状态码和消息
            int responseCode = responseJson.getIntValue("code");
            String responseMessage = responseJson.getString("message");

            if (responseCode == 0) {
                return "签到成功：" + (responseMessage != null ? responseMessage : "经验已领取");
            } else {
                return "签到失败 [code=" + responseCode + "]：" + (responseMessage != null ? responseMessage : "未知错误");
            }
        } catch (IOException e) {
            return "签到异常：" + e.getMessage();
        }
    }
}
