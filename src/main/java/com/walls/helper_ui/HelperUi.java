package com.walls.helper_ui;

import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.*;
import java.awt.*;

public class HelperUi extends JFrame {
    public static void main(String[] args) {
        // 全局美化初始化，必须写在创建窗口之前
        // 全局禁用原生标题栏、原生窗口装饰，不再加载本地dll
        System.setProperty("flatlaf.useWindowDecorations", "false");
        FlatLightLaf.setup();

        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("B站工具箱");
            frame.setSize(760, 530);
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setLocationRelativeTo(null);
            frame.setLayout(new BorderLayout(12, 12));

            // 顶部标题
            JLabel title = new JLabel("大会员签到面板", SwingConstants.CENTER);
            title.setFont(new Font("微软雅黑", Font.BOLD, 18));
            frame.add(title, BorderLayout.NORTH);

            // 主体面板，内边距写在JPanel上，避开JFrame不能设置边框的问题
            JPanel mainPanel = new JPanel();
            mainPanel.setLayout(new BoxLayout(mainPanel, BoxLayout.Y_AXIS));
            mainPanel.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

            // Cookie输入区域
            JLabel labelCookie = new JLabel("B站 Cookie：");
            JTextArea areaCookie = new JTextArea(6, 40);
            areaCookie.setLineWrap(true);
            JScrollPane scrollCookie = new JScrollPane(areaCookie);

            // 按钮行
            JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 16, 4));
            JButton btnSaveCookie = new JButton("保存Cookie");
            JButton btnSign = new JButton("执行签到");
            btnPanel.add(btnSaveCookie);
            btnPanel.add(btnSign);

            // 日志区域
            JLabel labelLog = new JLabel("运行日志：");
            JTextArea areaLog = new JTextArea(8, 40);
            areaLog.setEditable(false);
            JScrollPane scrollLog = new JScrollPane();

            // 垂直排布所有组件 + 留白间距
            mainPanel.add(labelCookie);
            mainPanel.add(Box.createVerticalStrut(6));
            mainPanel.add(scrollCookie);
            mainPanel.add(Box.createVerticalStrut(12));
            mainPanel.add(btnPanel);
            mainPanel.add(Box.createVerticalStrut(12));
            mainPanel.add(labelLog);
            mainPanel.add(Box.createVerticalStrut(6));
            mainPanel.add(scrollLog);

            frame.add(mainPanel, BorderLayout.CENTER);
            frame.setVisible(true);
        });
    }
}
