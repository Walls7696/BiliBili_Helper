package com.walls.helper_ui;

import com.walls.bili_tools.base.UserInformation;
import com.walls.bili_tools.bili_search.BiliSearch;
import com.walls.bili_tools.bili_vip_exp_receiver.BiliVipExpReceiver;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseMotionAdapter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * B站工具箱主界面。
 * <p>采用左侧侧边栏导航 + 右侧 CardLayout 内容面板的经典布局，
 * 提供大会员签到、搜索爬虫等功能模块的可视化操作入口。</p>
 *
 * <p><b>功能模块：</b></p>
 * <ul>
 *   <li>主页 - 欢迎信息和使用引导</li>
 *   <li>大会员签到 - 一键领取大会员每日经验</li>
 *   <li>搜索爬虫 - B站综合搜索（支持无 Cookie 匿名搜索）</li>
 *   <li>设置 - Cookie 配置和主题切换</li>
 * </ul>
 *
 * <p><b>窗口特性：</b>支持自定义标题栏拖拽、全屏切换、主题切换（浅色/暗色）</p>
 */
public class BiliHelper {

    /** 日志时间戳格式（线程安全，DateTimeFormatter 为不可变对象） */
    private static final DateTimeFormatter LOG_TIMESTAMP_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");

    /** 侧边栏固定宽度 */
    private static final int SIDEBAR_WIDTH = 170;

    /** 窗口圆角半径 */
    public static final int CORNER_RADIUS = 12;

    /** 主题偏好存储路径 */
    private static final String THEME_FILE_PATH = System.getProperty("user.home")
            + "/.BiliBili_Helper/theme.dat";

    /** 当前是否为暗色主题 */
    private boolean isDarkTheme = false;

    /** 当前显示的功能面板标识（"home" / "sign" / "crawler" / "settings"） */
    private String activePanelId = "home";

    /** 宿主窗口引用（用于自定义窗口控制按钮和拖拽移动） */
    private JFrame hostFrame;

    /** 窗口拖拽起始位置（屏幕坐标） */
    private Point dragStartScreenPosition;

    /** 拖拽开始时的窗口位置 */
    private Point dragStartFrameLocation;

    /** 全屏前的窗口边界矩形（用于退出全屏时恢复原始位置和大小） */
    private Rectangle preFullScreenBounds;

    /** 当前是否处于全屏状态 */
    private boolean isFullScreen = false;

    // ---- 侧边栏颜色常量（浅色主题） ----
    private static final Color LIGHT_SIDEBAR_BG = new Color(240, 243, 248);
    private static final Color LIGHT_SIDEBAR_BORDER = new Color(200, 200, 200);
    private static final Color LIGHT_ACTIVE_BG = new Color(210, 225, 245);

    // ---- 侧边栏颜色常量（暗色主题） ----
    private static final Color DARK_SIDEBAR_BG = new Color(43, 43, 43);
    private static final Color DARK_SIDEBAR_BORDER = new Color(60, 60, 60);
    private static final Color DARK_ACTIVE_BG = new Color(55, 60, 70);

    // ---- 根面板 ----
    private JPanel rootPanel;

    // ---- 侧边栏 ----
    private JPanel sidebar;
    private JButton navHomeButton;
    private JButton navSignButton;
    private JButton navCrawlerButton;
    private JButton navSettingsButton;

    // ---- 内容切换区域（CardLayout，每个功能模块对应一张卡片） ----
    private JPanel cardContentPanel;

    // ---- 签到面板组件 ----
    private JTextArea signLogTextArea;
    private JButton executeSignButton;

    // ---- 设置面板组件 ----
    private JTextArea cookieInputArea;
    private JButton saveCookieButton;
    private JToggleButton themeToggleButton;

    // ---- 搜索爬虫面板组件 ----
    private JTextField searchKeywordField;
    private JButton searchButton;
    private JTextArea searchResultTextArea;

    /** 用户凭证信息实例（封装 Cookie 的加密存储与加载） */
    private final UserInformation userCredential = new UserInformation();

    /**
     * 构造 B站工具箱主界面。
     *
     * @param hostFrame 宿主窗口引用，用于自定义窗口控制（最小化、最大化、关闭、拖拽移动）
     */
    public BiliHelper(JFrame hostFrame) {
        this.hostFrame = hostFrame;
    }

    /**
     * 返回当前是否处于全屏状态。
     */
    public boolean isFullScreen() {
        return isFullScreen;
    }

    {
        // 加载启动时保存的主题偏好
        loadSavedTheme();

        // 构建 UI 布局
        $$$setupUI$$$();

        // 同步主题按钮状态与侧边栏配色
        if (isDarkTheme) {
            themeToggleButton.setSelected(true);
            themeToggleButton.setText("暗色模式");
            applySidebarTheme();
        }

        // 加载已保存的 Cookie
        loadSavedCookie();

        // 默认显示主页
        switchPanel("home");
    }

    /**
     * 构建完整 UI 布局（纯代码方式，不依赖 .form 可视化编辑器）。
     *
     * @noinspection ALL
     */
    private void $$$setupUI$$$() {
        rootPanel = new JPanel();
        rootPanel.setLayout(new BorderLayout(0, 0));

        // ==================== 左侧侧边栏 ====================
        sidebar = new JPanel();
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setPreferredSize(new Dimension(SIDEBAR_WIDTH, 0));
        sidebar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, LIGHT_SIDEBAR_BORDER),
                BorderFactory.createEmptyBorder(16, 12, 16, 12)
        ));
        sidebar.setBackground(LIGHT_SIDEBAR_BG);

        // 应用标题栏 + 自定义窗口控制按钮
        JPanel titleBarPanel = new JPanel(new BorderLayout()) {
            @Override
            public Dimension getMaximumSize() {
                return new Dimension(Integer.MAX_VALUE, 40);
            }
        };
        titleBarPanel.setOpaque(false);
        titleBarPanel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel appTitleLabel = new JLabel("◈ B站工具箱");
        appTitleLabel.setFont(new Font("微软雅黑", Font.BOLD, 18));
        appTitleLabel.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 0));
        titleBarPanel.add(appTitleLabel, BorderLayout.WEST);

        // 标题区域拖拽移动窗口（全屏时禁用拖拽）
        titleBarPanel.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (hostFrame == null || isFullScreen) return;
                dragStartScreenPosition = e.getLocationOnScreen();
                dragStartFrameLocation = hostFrame.getLocation();
            }
        });
        titleBarPanel.addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseDragged(MouseEvent e) {
                if (hostFrame == null || dragStartScreenPosition == null || isFullScreen) return;
                Point currentScreenPosition = e.getLocationOnScreen();
                int deltaX = currentScreenPosition.x - dragStartScreenPosition.x;
                int deltaY = currentScreenPosition.y - dragStartScreenPosition.y;
                hostFrame.setLocation(dragStartFrameLocation.x + deltaX, dragStartFrameLocation.y + deltaY);
            }
        });
        titleBarPanel.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent e) {
                dragStartScreenPosition = null;
            }
        });

        sidebar.add(titleBarPanel);
        sidebar.add(Box.createVerticalStrut(8));

        sidebar.add(createSeparator());
        sidebar.add(Box.createVerticalStrut(6));

        // 导航按钮组（每个按钮对应一个功能面板）
        navHomeButton = createNavButton("◆  主页", "home");
        navSignButton = createNavButton("◆  大会员签到", "sign");
        navCrawlerButton = createNavButton("◆  搜索爬虫", "crawler");
        navSettingsButton = createNavButton("◆  设置", "settings");

        sidebar.add(navHomeButton);
        sidebar.add(Box.createVerticalStrut(4));
        sidebar.add(navSignButton);
        sidebar.add(Box.createVerticalStrut(4));
        sidebar.add(navCrawlerButton);
        sidebar.add(Box.createVerticalStrut(4));
        sidebar.add(createSeparator());
        sidebar.add(Box.createVerticalStrut(4));
        sidebar.add(navSettingsButton);

        // 底部窗口控制按钮（最小化、最大化/还原、关闭）
        sidebar.add(Box.createVerticalStrut(8));
        sidebar.add(createSeparator());
        sidebar.add(Box.createVerticalStrut(4));
        sidebar.add(buildWindowControls());

        rootPanel.add(sidebar, BorderLayout.WEST);

        // ==================== 右侧内容区域（CardLayout 卡片切换） ====================
        cardContentPanel = new JPanel(new CardLayout());
        cardContentPanel.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));

        cardContentPanel.add(buildHomePanel(), "home");
        cardContentPanel.add(buildSignPanel(), "sign");
        cardContentPanel.add(buildCrawlerPanel(), "crawler");
        cardContentPanel.add(buildSettingsPanel(), "settings");

        rootPanel.add(cardContentPanel, BorderLayout.CENTER);
    }

    // ==================== 面板构建方法 ====================

    /**
     * 构建主页欢迎面板。
     * <p>显示欢迎信息和使用引导，提示用户从左侧导航栏选择功能模块。</p>
     */
    private JPanel buildHomePanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setOpaque(false);

        JLabel centerLabel = new JLabel(
                "<html><center>"
                        + "<span style='font-size:22px;font-weight:bold;font-family:微软雅黑;'>"
                        + "欢迎使用 B站工具箱"
                        + "</span>"
                        + "<br><br>"
                        + "<span style='font-size:12px;font-family:微软雅黑;color:#999999;'>"
                        + "本工具提供 B站大会员签到、搜索爬虫等实用功能。<br>"
                        + "请从左侧导航栏选择对应功能模块。"
                        + "</span>"
                        + "</center></html>",
                SwingConstants.CENTER);
        panel.add(centerLabel, BorderLayout.CENTER);

        return panel;
    }

    /**
     * 构建大会员签到面板，仅保留签到按钮与运行日志区域。
     */
    private JPanel buildSignPanel() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);

        JLabel titleLabel = new JLabel("大会员签到");
        titleLabel.setFont(new Font("微软雅黑", Font.BOLD, 18));
        titleLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(titleLabel);
        panel.add(Box.createVerticalStrut(12));

        JLabel hintLabel = new JLabel("请在「设置」中配置 Cookie 后执行签到");
        hintLabel.setFont(new Font("微软雅黑", Font.PLAIN, 12));
        hintLabel.setForeground(Color.GRAY);
        hintLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(hintLabel);
        panel.add(Box.createVerticalStrut(12));

        executeSignButton = new JButton("执行签到");
        executeSignButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(executeSignButton);
        panel.add(Box.createVerticalStrut(12));

        JLabel logPromptLabel = new JLabel("运行日志：");
        logPromptLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(logPromptLabel);
        panel.add(Box.createVerticalStrut(4));

        signLogTextArea = new JTextArea(8, 40);
        signLogTextArea.setEditable(false);
        JScrollPane logScrollPane = new JScrollPane(signLogTextArea);
        logScrollPane.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(logScrollPane);

        executeSignButton.addActionListener(e -> handleSignAction());

        return panel;
    }

    /**
     * 构建搜索爬虫面板。
     * <p>包含关键词输入框、搜索按钮和搜索结果展示区域。
     * 支持无 Cookie 匿名搜索，配置 Cookie 后可获取更完整的结果。</p>
     */
    private JPanel buildCrawlerPanel() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);

        JLabel titleLabel = new JLabel("B站搜索爬虫");
        titleLabel.setFont(new Font("微软雅黑", Font.BOLD, 18));
        titleLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(titleLabel);
        panel.add(Box.createVerticalStrut(12));

        JLabel hintLabel = new JLabel("无需配置 Cookie 即可使用，配置后可获取更完整的结果");
        hintLabel.setFont(new Font("微软雅黑", Font.PLAIN, 12));
        hintLabel.setForeground(Color.GRAY);
        hintLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(hintLabel);
        panel.add(Box.createVerticalStrut(12));

        JPanel searchRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        searchRow.setOpaque(false);
        searchRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel keywordLabel = new JLabel("关键词：");
        searchRow.add(keywordLabel);

        searchKeywordField = new JTextField(25);
        searchRow.add(searchKeywordField);

        searchButton = new JButton("搜索");
        searchRow.add(searchButton);

        panel.add(searchRow);
        panel.add(Box.createVerticalStrut(12));

        JLabel resultLabel = new JLabel("搜索结果：");
        resultLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(resultLabel);
        panel.add(Box.createVerticalStrut(4));

        searchResultTextArea = new JTextArea(18, 40);
        searchResultTextArea.setEditable(false);
        JScrollPane resultScrollPane = new JScrollPane(searchResultTextArea);
        resultScrollPane.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(resultScrollPane);

        searchButton.addActionListener(e -> handleSearchAction());
        searchKeywordField.addActionListener(e -> handleSearchAction());

        return panel;
    }

    /**
     * 构建设置面板，包含 Cookie 配置与主题切换。
     * <p>采用 GridBagLayout 实现整齐的标签-控件对齐。
     * Cookie 配置支持多行输入，保存时自动解析并加密存储到本地。
     * 主题切换支持在浅色/暗色之间实时切换，并持久化主题偏好。</p>
     */
    private JPanel buildSettingsPanel() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);

        // ---- 标题 ----
        JLabel titleLabel = new JLabel("设置");
        titleLabel.setFont(new Font("微软雅黑", Font.BOLD, 18));
        titleLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(titleLabel);
        panel.add(Box.createVerticalStrut(16));

        // ==================== Cookie 配置区 ====================
        JLabel cookieSectionTitle = new JLabel("Cookie 配置");
        cookieSectionTitle.setFont(new Font("微软雅黑", Font.BOLD, 13));
        cookieSectionTitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(cookieSectionTitle);
        panel.add(Box.createVerticalStrut(8));

        // Cookie 输入区：使用 BorderLayout 的子面板，输入框占满宽度，按钮靠右
        JPanel cookieInputPanel = new JPanel(new BorderLayout(0, 4));
        cookieInputPanel.setOpaque(false);
        cookieInputPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        cookieInputPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 80));

        cookieInputArea = new JTextArea(1, 40);
        cookieInputArea.setLineWrap(true);
        cookieInputArea.setWrapStyleWord(false);
        cookieInputArea.setFont(new Font("微软雅黑", Font.PLAIN, 12));
        JScrollPane cookieScrollPane = new JScrollPane(cookieInputArea);
        cookieScrollPane.setPreferredSize(new Dimension(0, 32));
        cookieInputPanel.add(cookieScrollPane, BorderLayout.CENTER);

        saveCookieButton = new JButton("保存 Cookie");
        saveCookieButton.setFont(new Font("微软雅黑", Font.PLAIN, 12));
        saveCookieButton.setFocusPainted(false);
        cookieInputPanel.add(saveCookieButton, BorderLayout.EAST);

        panel.add(cookieInputPanel);
        panel.add(Box.createVerticalStrut(12));

        // ==================== 分割线 ====================
        panel.add(createSeparator());
        panel.add(Box.createVerticalStrut(12));

        // ==================== 外观设置区 ====================
        JLabel appearanceTitle = new JLabel("外观设置");
        appearanceTitle.setFont(new Font("微软雅黑", Font.BOLD, 13));
        appearanceTitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(appearanceTitle);
        panel.add(Box.createVerticalStrut(8));

        JPanel themeRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        themeRow.setOpaque(false);
        themeRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel themeLabel = new JLabel("界面主题：");
        themeLabel.setFont(new Font("微软雅黑", Font.PLAIN, 13));
        themeRow.add(themeLabel);

        themeToggleButton = new JToggleButton("浅色模式");
        themeToggleButton.setFont(new Font("微软雅黑", Font.PLAIN, 12));
        themeToggleButton.setFocusPainted(false);
        themeToggleButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        themeToggleButton.setMargin(new Insets(4, 10, 4, 10));
        themeRow.add(themeToggleButton);

        panel.add(themeRow);

        // ==================== 底部弹性占位 ====================
        panel.add(Box.createVerticalGlue());

        // 绑定事件监听器
        saveCookieButton.addActionListener(e -> handleSaveCookie());
        themeToggleButton.addActionListener(e -> handleThemeToggle());

        return panel;
    }

    // ==================== 侧边栏辅助方法 ====================

    /**
     * 创建导航按钮并绑定面板切换事件。
     *
     * @param text           按钮显示文本
     * @param targetPanelId  点击后切换的目标面板标识
     * @return 配置好的导航按钮实例
     */
    private JButton createNavButton(String text, String targetPanelId) {
        JButton button = new JButton(text);
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
        button.setMaximumSize(new Dimension(SIDEBAR_WIDTH - 24, 40));
        button.setPreferredSize(new Dimension(SIDEBAR_WIDTH - 24, 40));
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.addActionListener(e -> switchPanel(targetPanelId));
        return button;
    }

    /**
     * 切换至指定功能面板，并同步更新导航按钮的高亮状态。
     *
     * @param panelId 目标面板标识（"home" / "sign" / "crawler" / "settings"）
     */
    private void switchPanel(String panelId) {
        activePanelId = panelId;
        CardLayout cardLayout = (CardLayout) cardContentPanel.getLayout();
        cardLayout.show(cardContentPanel, panelId);
        refreshNavHighlight();
    }

    /**
     * 刷新导航按钮高亮状态。
     */
    private void refreshNavHighlight() {
        resetNavButton(navHomeButton);
        resetNavButton(navSignButton);
        resetNavButton(navCrawlerButton);
        resetNavButton(navSettingsButton);

        JButton activeButton = switch (activePanelId) {
            case "home" -> navHomeButton;
            case "sign" -> navSignButton;
            case "crawler" -> navCrawlerButton;
            case "settings" -> navSettingsButton;
            default -> navHomeButton;
        };
        activeButton.setBackground(isDarkTheme ? DARK_ACTIVE_BG : LIGHT_ACTIVE_BG);
        activeButton.setFont(new Font("微软雅黑", Font.BOLD, 13));
    }

    /**
     * 将导航按钮恢复为默认样式。
     */
    private void resetNavButton(JButton button) {
        button.setBackground(sidebar.getBackground());
        button.setFont(new Font("微软雅黑", Font.PLAIN, 13));
    }

    /**
     * 创建水平分隔线组件。
     */
    private JSeparator createSeparator() {
        JSeparator separator = new JSeparator(JSeparator.HORIZONTAL);
        separator.setMaximumSize(new Dimension(SIDEBAR_WIDTH, 1));
        separator.setAlignmentX(Component.LEFT_ALIGNMENT);
        return separator;
    }

    /**
     * @noinspection ALL
     */
    public JComponent $$$getRootComponent$$$() {
        return rootPanel;
    }

    // ==================== 业务逻辑处理 ====================

    /**
     * 启动时从本地文件加载已保存的主题偏好，并应用到 FlatLaf。
     */
    private void loadSavedTheme() {
        Path filePath = Path.of(THEME_FILE_PATH);
        if (!Files.exists(filePath)) {
            return;
        }
        try {
            String themeValue = Files.readString(filePath, StandardCharsets.UTF_8).trim();
            if ("dark".equals(themeValue)) {
                isDarkTheme = true;
                UIManager.setLookAndFeel("com.formdev.flatlaf.FlatDarkLaf");
            }
        } catch (Exception ignored) {
            // 文件损坏或读取失败时保持默认浅色主题
        }
    }

    /**
     * 将当前主题偏好保存到本地文件。
     */
    private void saveThemePreference() {
        try {
            Path directory = Path.of(System.getProperty("user.home") + "/.BiliBili_Helper");
            if (!Files.exists(directory)) {
                Files.createDirectories(directory);
            }
            Files.writeString(Path.of(THEME_FILE_PATH),
                    isDarkTheme ? "dark" : "light", StandardCharsets.UTF_8);
        } catch (Exception e) {
            appendSignLog("主题偏好保存失败：" + e.getMessage());
        }
    }

    /**
     * 启动时从本地加密文件加载已保存的 Cookie，并填充到设置面板的输入框中。
     */
    private void loadSavedCookie() {
        if (userCredential.loadFromFile()) {
            cookieInputArea.setText(userCredential.getCookie());
            appendSignLog("已从本地加载已保存的 Cookie");
        }
    }

    /**
     * 处理保存 Cookie 操作：解析输入文本 → 加密持久化到本地文件。
     * <p>支持多行 Cookie 文本输入，自动合并为单行后加密存储。</p>
     */
    private void handleSaveCookie() {
        String rawInput = cookieInputArea.getText();
        String parsedCookie = UserInformation.parseCookie(rawInput);
        if (parsedCookie.isEmpty()) {
            appendSignLog("Cookie 为空，请输入有效的 Cookie");
            return;
        }
        userCredential.setCookie(parsedCookie);
        try {
            userCredential.saveToFile();
            appendSignLog("Cookie 已保存到本地");
        } catch (Exception e) {
            appendSignLog("Cookie 保存失败：" + e.getMessage());
        }
    }

    /**
     * 处理主题切换：在 FlatLightLaf 与 FlatDarkLaf 之间切换，
     * 同时同步更新侧边栏配色，并持久化主题偏好到本地文件。
     */
    private void handleThemeToggle() {
        isDarkTheme = themeToggleButton.isSelected();
        String lafClassName = isDarkTheme
                ? "com.formdev.flatlaf.FlatDarkLaf"
                : "com.formdev.flatlaf.FlatLightLaf";
        try {
            UIManager.setLookAndFeel(lafClassName);
            SwingUtilities.updateComponentTreeUI(
                    SwingUtilities.getWindowAncestor(rootPanel));

            // 同步更新侧边栏颜色
            applySidebarTheme();

            themeToggleButton.setText(isDarkTheme ? "暗色模式" : "浅色模式");
            appendSignLog("已切换为" + (isDarkTheme ? "暗色" : "浅色") + "主题");
            saveThemePreference();
        } catch (Exception e) {
            appendSignLog("主题切换失败：" + e.getMessage());
        }
    }

    /**
     * 根据当前主题刷新侧边栏的背景、边框及导航按钮颜色。
     */
    private void applySidebarTheme() {
        Color bg = isDarkTheme ? DARK_SIDEBAR_BG : LIGHT_SIDEBAR_BG;
        Color border = isDarkTheme ? DARK_SIDEBAR_BORDER : LIGHT_SIDEBAR_BORDER;

        sidebar.setBackground(bg);
        sidebar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, border),
                BorderFactory.createEmptyBorder(16, 12, 16, 12)
        ));

        // 刷新导航按钮高亮
        refreshNavHighlight();

        sidebar.revalidate();
        sidebar.repaint();
    }

    /**
     * 处理签到操作：校验 Cookie 有效性后异步调用签到接口。
     * <p>使用 SwingWorker 在后台线程执行网络请求，避免阻塞 EDT。
     * 签到结果通过回调在 EDT 线程中追加到签到日志区域。</p>
     */
    private void handleSignAction() {
        String currentCookie = userCredential.getCookie();
        if (currentCookie == null || currentCookie.isBlank()) {
            appendSignLog("请先在设置中保存 Cookie 再执行签到");
            return;
        }

        appendSignLog("正在执行签到...");
        SwingWorker<String, Void> signWorker = new SwingWorker<>() {
            @Override
            protected String doInBackground() {
                return BiliVipExpReceiver.receive(currentCookie);
            }

            @Override
            protected void done() {
                try {
                    appendSignLog(get());
                } catch (Exception e) {
                    appendSignLog("签到异常：" + e.getMessage());
                }
            }
        };
        signWorker.execute();
    }

    /**
     * 处理搜索操作：调用搜索服务并将结果展示在搜索结果区域。
     * <p>使用 SwingWorker 在后台线程执行搜索请求，避免阻塞 EDT。
     * 搜索完成后自动滚动结果区域到顶部。</p>
     */
    private void handleSearchAction() {
        String keyword = searchKeywordField.getText().trim();
        if (keyword.isEmpty()) {
            appendSearchResultLog("请输入搜索关键词");
            return;
        }

        appendSearchResultLog("正在搜索：" + keyword + " ...");

        SwingWorker<String, Void> searchWorker = new SwingWorker<>() {
            @Override
            protected String doInBackground() throws Exception {
                String cookie = userCredential.getCookie() != null ? userCredential.getCookie() : "";
                return BiliSearch.search(keyword, cookie);
            }

            @Override
            protected void done() {
                try {
                    String formattedResult = get();
                    searchResultTextArea.setText(formattedResult);
                    searchResultTextArea.setCaretPosition(0);
                    appendSearchResultLog("搜索完成");
                } catch (Exception e) {
                    appendSearchResultLog("搜索失败：" + e.getMessage());
                }
            }
        };
        searchWorker.execute();
    }

    // ==================== 日志工具方法 ====================

    /**
     * 向签到日志区域追加一条带时间戳的日志。
     */
    private void appendSignLog(String message) {
        appendLogToTextArea(signLogTextArea, message);
    }

    /**
     * 向搜索爬虫结果区域追加一条带时间戳的日志。
     */
    private void appendSearchResultLog(String message) {
        appendLogToTextArea(searchResultTextArea, message);
    }

    /**
     * 向指定日志文本区域追加一条带时间戳的日志，并自动滚动到末尾。
     */
    private void appendLogToTextArea(JTextArea textArea, String message) {
        String timestamp = LocalDateTime.now().format(LOG_TIMESTAMP_FORMATTER);
        textArea.append("[" + timestamp + "] " + message + "\n");
        textArea.setCaretPosition(textArea.getDocument().getLength());
    }

    // ==================== 自定义窗口控制 ====================

    /**
     * 构建自定义窗口控制按钮（最小化、最大化/还原、关闭）。
     * <p>按钮排列顺序：最小化 | 最大化/还原 | 关闭。
     * 关闭按钮悬停时显示红色背景，最大化按钮在全屏/窗口模式间切换图标。</p>
     *
     * @return 包含三个窗口控制按钮的面板
     */
    private JPanel buildWindowControls() {
        JPanel controlPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        controlPanel.setOpaque(false);
        controlPanel.setAlignmentX(Component.LEFT_ALIGNMENT);

        // 创建三个窗口控制按钮（Unicode 字符：— 最小化、□ 最大化、× 关闭）
        JButton minimizeButton = createWindowControlButton("\u2014");
        JButton maximizeButton = createWindowControlButton("\u25A1");
        JButton closeButton = createWindowControlButton("\u00D7");
        closeButton.setFont(new Font("微软雅黑", Font.BOLD, 14));

        // 关闭按钮悬停时显示红色背景，离开时恢复默认颜色
        closeButton.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                closeButton.setBackground(new Color(232, 17, 35));
                closeButton.setForeground(Color.WHITE);
            }
            @Override
            public void mouseExited(MouseEvent e) {
                closeButton.setBackground(UIManager.getColor("Panel.background"));
                closeButton.setForeground(UIManager.getColor("Label.foreground"));
            }
        });

        // 最小化：将窗口状态设置为图标化
        minimizeButton.addActionListener(e -> {
            if (hostFrame != null) hostFrame.setState(Frame.ICONIFIED);
        });

        // 最大化/还原：在全屏和普通窗口之间切换
        maximizeButton.addActionListener(e -> {
            if (hostFrame == null) return;
            if (isFullScreen) {
                // 退出全屏：恢复普通窗口（还原圆角、位置和大小）
                if (preFullScreenBounds != null) {
                    hostFrame.setBounds(preFullScreenBounds);
                }
                hostFrame.setAlwaysOnTop(false);
                int cornerRadius = CORNER_RADIUS;
                hostFrame.setShape(new java.awt.geom.RoundRectangle2D.Double(
                        0, 0, hostFrame.getWidth(), hostFrame.getHeight(), cornerRadius, cornerRadius));
                isFullScreen = false;
                maximizeButton.setText("\u25A1");
            } else {
                // 进入全屏：保存当前窗口状态，设置窗口覆盖整个屏幕
                preFullScreenBounds = hostFrame.getBounds();
                hostFrame.setShape(null); // 全屏时移除圆角
                Rectangle screenBounds = GraphicsEnvironment.getLocalGraphicsEnvironment()
                        .getDefaultScreenDevice().getDefaultConfiguration().getBounds();
                hostFrame.setBounds(screenBounds);
                hostFrame.setAlwaysOnTop(true);
                hostFrame.toFront();
                isFullScreen = true;
                maximizeButton.setText("\u29C9"); // 切换为还原图标
            }
        });

        // 关闭：销毁窗口
        closeButton.addActionListener(e -> {
            if (hostFrame != null) hostFrame.dispose();
        });

        controlPanel.add(minimizeButton);
        controlPanel.add(maximizeButton);
        controlPanel.add(closeButton);

        return controlPanel;
    }

    /**
     * 创建单个窗口控制按钮（统一样式）。
     * <p>按钮默认透明背景，悬停时显示半透明灰色背景。
     * 使用指定的 Unicode 字符作为按钮图标。</p>
     *
     * @param iconText 按钮图标文本（Unicode 字符）
     * @return 配置好的窗口控制按钮
     */
    private JButton createWindowControlButton(String iconText) {
        JButton button = new JButton(iconText);
        button.setPreferredSize(new Dimension(32, 24));
        button.setFont(new Font("微软雅黑", Font.PLAIN, 12));
        button.setFocusPainted(false);
        button.setBorderPainted(false);
        button.setContentAreaFilled(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setMargin(new Insets(0, 0, 0, 0));

        // 悬停效果：显示半透明灰色背景
        button.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                button.setBackground(new Color(200, 200, 200, 100));
                button.setContentAreaFilled(true);
            }
            @Override
            public void mouseExited(MouseEvent e) {
                button.setContentAreaFilled(false);
            }
        });

        return button;
    }
}
