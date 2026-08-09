package com.walls;

import com.formdev.flatlaf.FlatLightLaf;
import com.walls.helper_ui.BiliHelper;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.geom.RoundRectangle2D;

/**
 * B站工具箱应用程序启动入口。
 * <p>负责初始化 FlatLaf 主题外观并在 EDT 线程中创建主窗口。
 * 主窗口采用无装饰窗体（{@code setUndecorated(true)}），由 {@link BiliHelper} 提供
 * 自定义窗口控制按钮和圆角裁剪。</p>
 */
public class App {

    /** 窗口默认宽度 */
    private static final int DEFAULT_WINDOW_WIDTH = 860;

    /** 窗口默认高度 */
    private static final int DEFAULT_WINDOW_HEIGHT = 550;

    /** 窗口最小宽度 */
    private static final int MINIMUM_WINDOW_WIDTH = 700;

    /** 窗口最小高度 */
    private static final int MINIMUM_WINDOW_HEIGHT = 450;

    /**
     * 应用程序主入口方法。
     * <p>执行以下初始化步骤：</p>
     * <ol>
     *   <li>开启字体抗锯齿（逐像素透明窗口会降级 Windows 文本渲染）</li>
     *   <li>设置 FlatLaf 浅色主题作为默认外观</li>
     *   <li>在 EDT 线程中构建并显示主窗口</li>
     * </ol>
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        // 开启字体抗锯齿（逐像素透明窗口会降级 Windows 文本渲染）
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");

        FlatLightLaf.setup();

        // 遵循 Swing 线程安全规范，在事件分发线程（EDT）中构建 UI
        SwingUtilities.invokeLater(() -> {
            // 创建无装饰主窗口（由 BiliHelper 提供自定义窗口控制）
            JFrame mainFrame = new JFrame("B站工具箱");
            mainFrame.setUndecorated(true);
            mainFrame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);

            // 创建 BiliHelper UI 实例并设置为主窗口的内容面板
            BiliHelper biliHelperUI = new BiliHelper(mainFrame);

            mainFrame.setSize(DEFAULT_WINDOW_WIDTH, DEFAULT_WINDOW_HEIGHT);
            mainFrame.setMinimumSize(new java.awt.Dimension(MINIMUM_WINDOW_WIDTH, MINIMUM_WINDOW_HEIGHT));
            mainFrame.setLocationRelativeTo(null); // 窗口居中显示
            mainFrame.setContentPane(biliHelperUI.$$$getRootComponent$$$());

            // 设置圆角窗口形状（通过 setShape 裁剪，Windows 11 DWM 自动处理圆角外透明区域）
            int cornerRadius = BiliHelper.CORNER_RADIUS;
            mainFrame.setShape(new RoundRectangle2D.Double(0, 0, mainFrame.getWidth(), mainFrame.getHeight(), cornerRadius, cornerRadius));

            // 监听窗口大小变化事件，非全屏状态下动态更新圆角形状
            mainFrame.addComponentListener(new ComponentAdapter() {
                @Override
                public void componentResized(ComponentEvent e) {
                    if (biliHelperUI.isFullScreen()) return; // 全屏时不设置圆角
                    mainFrame.setShape(new RoundRectangle2D.Double(
                            0, 0, mainFrame.getWidth(), mainFrame.getHeight(), cornerRadius, cornerRadius));
                }
            });

            mainFrame.setVisible(true);
        });
    }
}
