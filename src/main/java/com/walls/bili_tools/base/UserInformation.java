package com.walls.bili_tools.base;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 用户凭证信息管理类。
 * <p>封装 B站登录 Cookie 的存储与加载，采用 AES-256-GCM 对称加密后持久化到本地文件。
 * 加密密钥由本机用户信息派生，确保不同设备间的凭证数据互不兼容，提升安全性。</p>
 *
 * <p><b>存储格式：</b>{@code [12字节 IV][AES-GCM 密文（含认证标签）]} → Base64 编码 → 写入文本文件</p>
 *
 * <p><b>密钥派生：</b>使用 SHA-256 对 {@code user.name + "@" + user.home} 进行哈希，
 * 生成 256 位 AES 密钥，保证每台机器的密钥唯一且不可移植。</p>
 */
public class UserInformation {

    /** Cookie 存储目录 */
    private static final String COOKIE_DIRECTORY = System.getProperty("user.home") + "/.BiliBili_Helper";

    /** Cookie 加密文件完整路径（位于用户主目录下的隐藏配置目录） */
    private static final String COOKIE_FILE_PATH = COOKIE_DIRECTORY + "/cookie.dat";

    /** AES-GCM 加密算法变换标识（AES 算法 + GCM 模式 + 无填充） */
    private static final String AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding";

    /** GCM 模式初始化向量（IV）长度，单位：字节（NIST 推荐 96 位） */
    private static final int GCM_IV_BYTE_LENGTH = 12;

    /** GCM 认证标签长度，单位：比特（128 位为推荐安全级别） */
    private static final int GCM_TAG_BIT_LENGTH = 128;

    /** 缓存派生的 AES 密钥，避免每次加解密重复计算（双重检查锁定，线程安全） */
    private static volatile SecretKeySpec cachedDerivedKey;

    /** 用户登录凭证 Cookie 字符串 */
    private String cookie;

    /**
     * 默认构造，创建一个空的凭证信息实例。
     * 需要通过 {@link #setCookie(String)} 设置 Cookie 或调用 {@link #loadFromFile()} 从本地加载。
     */
    public UserInformation() {
    }

    /**
     * 带 Cookie 的构造方法。
     *
     * @param cookie 用户登录凭证 Cookie 字符串
     */
    public UserInformation(String cookie) {
        this.cookie = cookie;
    }

    /**
     * 获取当前存储的 Cookie。
     *
     * @return Cookie 字符串，未加载时返回 {@code null}
     */
    public String getCookie() {
        return cookie;
    }

    /**
     * 设置 Cookie 字符串。
     *
     * @param cookie 用户登录凭证 Cookie 字符串
     */
    public void setCookie(String cookie) {
        this.cookie = cookie;
    }

    /**
     * 将当前 Cookie 加密后持久化到本地文件。
     * <p>自动创建存储目录（如不存在），将 Cookie 经 AES-GCM 加密并 Base64 编码后写入文件。
     * 存储格式为：{@code Base64(IV + 密文)}。</p>
     *
     * @throws Exception 加密或文件写入失败时抛出
     */
    public void saveToFile() throws Exception {
        // 确保存储目录存在
        Path storageDirectory = Path.of(COOKIE_DIRECTORY);
        if (!Files.exists(storageDirectory)) {
            Files.createDirectories(storageDirectory);
        }

        // 加密 Cookie 并进行 Base64 编码后写入文件
        String plainText = cookie != null ? cookie : "";
        byte[] encryptedData = aesGcmEncrypt(plainText.getBytes(StandardCharsets.UTF_8));
        String base64Encoded = Base64.getEncoder().encodeToString(encryptedData);
        Files.writeString(Path.of(COOKIE_FILE_PATH), base64Encoded, StandardCharsets.UTF_8);
    }

    /**
     * 从本地加密文件中加载并解密 Cookie。
     * <p>读取本地存储的 Base64 编码密文文件，解密后恢复 Cookie 字符串。
     * 若文件不存在、为空、损坏或密钥不匹配，均视为无有效凭证。</p>
     *
     * @return 成功加载有效 Cookie 返回 {@code true}，否则返回 {@code false}
     */
    public boolean loadFromFile() {
        Path cookieFilePath = Path.of(COOKIE_FILE_PATH);
        if (!Files.exists(cookieFilePath)) {
            return false;
        }
        try {
            // 读取 Base64 编码的密文文件
            String base64Encoded = Files.readString(cookieFilePath, StandardCharsets.UTF_8).trim();
            if (base64Encoded.isEmpty()) {
                return false;
            }

            // 解码并解密，恢复 Cookie 明文
            byte[] decryptedData = aesGcmDecrypt(Base64.getDecoder().decode(base64Encoded));
            this.cookie = new String(decryptedData, StandardCharsets.UTF_8);
            return !this.cookie.isEmpty();
        } catch (Exception ignored) {
            // 文件损坏、密钥不匹配或解密失败时，视为无有效凭证
        }
        return false;
    }

    // ==================== AES-256-GCM 加解密 ====================

    /**
     * 基于本机用户信息派生 AES-256 密钥。
     * <p>使用 SHA-256 对操作系统用户名与主目录的组合进行哈希，生成 256 位密钥。
     * 采用双重检查锁定（Double-Checked Locking）模式确保线程安全，
     * 首次调用后缓存结果，后续调用直接返回缓存密钥。</p>
     *
     * @return AES-256 密钥规格
     * @throws Exception 密钥派生失败时抛出
     */
    private static SecretKeySpec deriveSecretKey() throws Exception {
        // 第一次检查（无锁，快速路径）
        if (cachedDerivedKey != null) {
            return cachedDerivedKey;
        }
        synchronized (UserInformation.class) {
            // 第二次检查（持锁，防止多线程重复派生）
            if (cachedDerivedKey != null) {
                return cachedDerivedKey;
            }
            // 使用操作系统用户名和主目录组合作为机器指纹
            String machineFingerprint = System.getProperty("user.name", "")
                    + "@" + System.getProperty("user.home", "");
            MessageDigest sha256Digest = MessageDigest.getInstance("SHA-256");
            byte[] keyBytes = sha256Digest.digest(machineFingerprint.getBytes(StandardCharsets.UTF_8));
            cachedDerivedKey = new SecretKeySpec(keyBytes, "AES");
            return cachedDerivedKey;
        }
    }

    /**
     * AES-GCM 加密，输出格式为 IV 拼接密文。
     * <p>随机生成 12 字节 IV，加密后将 IV 拼接在密文前方，
     * 输出格式：{@code [12字节 IV][密文 + 认证标签]}。</p>
     *
     * @param plainData 明文字节数组
     * @return IV + 密文的拼接结果
     * @throws Exception 加密失败时抛出
     */
    private static byte[] aesGcmEncrypt(byte[] plainData) throws Exception {
        SecretKeySpec secretKey = deriveSecretKey();

        // 随机生成 12 字节的初始化向量（IV），GCM 模式要求每次加密使用不同的 IV
        byte[] initializationVector = new byte[GCM_IV_BYTE_LENGTH];
        new SecureRandom().nextBytes(initializationVector);

        // 初始化 AES-GCM 加密器
        Cipher cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION);
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, new GCMParameterSpec(GCM_TAG_BIT_LENGTH, initializationVector));
        byte[] cipherData = cipher.doFinal(plainData);

        // 将 IV 拼接在密文前方，以便解密时提取
        byte[] combinedOutput = new byte[initializationVector.length + cipherData.length];
        System.arraycopy(initializationVector, 0, combinedOutput, 0, initializationVector.length);
        System.arraycopy(cipherData, 0, combinedOutput, initializationVector.length, cipherData.length);
        return combinedOutput;
    }

    /**
     * AES-GCM 解密，输入格式为 IV 拼接密文。
     * <p>从输入数据的前 12 字节提取 IV，其余部分作为密文进行解密，
     * 同时验证 GCM 认证标签以确保数据完整性。</p>
     *
     * @param ivAndCipherData IV + 密文的拼接字节数组
     * @return 解密后的明文字节数组
     * @throws Exception 解密失败或认证标签校验不通过时抛出
     */
    private static byte[] aesGcmDecrypt(byte[] ivAndCipherData) throws Exception {
        SecretKeySpec secretKey = deriveSecretKey();

        // 从输入数据中分离 IV（前 12 字节）和密文（剩余部分）
        byte[] initializationVector = new byte[GCM_IV_BYTE_LENGTH];
        byte[] cipherData = new byte[ivAndCipherData.length - GCM_IV_BYTE_LENGTH];
        System.arraycopy(ivAndCipherData, 0, initializationVector, 0, GCM_IV_BYTE_LENGTH);
        System.arraycopy(ivAndCipherData, GCM_IV_BYTE_LENGTH, cipherData, 0, cipherData.length);

        // 初始化 AES-GCM 解密器并执行解密
        Cipher cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION);
        cipher.init(Cipher.DECRYPT_MODE, secretKey, new GCMParameterSpec(GCM_TAG_BIT_LENGTH, initializationVector));
        return cipher.doFinal(cipherData);
    }

    /**
     * 解析多行 Cookie 文本，将各非空行以 {@code "; "} 分隔符合并为单行字符串。
     * <p>支持处理用户从浏览器开发者工具复制的多行 Cookie 文本，
     * 自动去除每行首尾空白并过滤空行。</p>
     *
     * @param rawCookieText 用户输入的原始 Cookie 文本（支持多行格式）
     * @return 合并后的标准单行 Cookie 字符串；输入为空时返回空字符串
     */
    public static String parseCookie(String rawCookieText) {
        if (rawCookieText == null || rawCookieText.isBlank()) {
            return "";
        }
        StringBuilder cookieBuilder = new StringBuilder();
        for (String line : rawCookieText.split("\\r?\\n")) {
            String trimmedLine = line.trim();
            if (!trimmedLine.isEmpty()) {
                if (!cookieBuilder.isEmpty()) {
                    cookieBuilder.append("; ");
                }
                cookieBuilder.append(trimmedLine);
            }
        }
        return cookieBuilder.toString();
    }
}
