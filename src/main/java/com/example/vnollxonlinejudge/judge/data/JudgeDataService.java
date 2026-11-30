package com.example.vnollxonlinejudge.judge.data;

import com.example.vnollxonlinejudge.config.GoJudgeConfig;
import com.example.vnollxonlinejudge.judge.JudgeException;
import com.example.vnollxonlinejudge.judge.TestCase;
import io.minio.GetObjectArgs;
import io.minio.ListObjectsArgs;
import io.minio.MinioClient;
import io.minio.Result;
import io.minio.messages.Item;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 题目测试数据缓存：从 MinIO 拉取 {problemId}.zip，解压到本地目录。
 * 目录按 problemId + sha256(dataVersion) 隔离，版本变化即重新拉取。
 * 与 judge-agent/judge/minio_cache.py 的行为保持一致。
 */
@Service
public class JudgeDataService {
    private static final Logger logger = LoggerFactory.getLogger(JudgeDataService.class);
    private static final Pattern DIGITS = Pattern.compile("\\d+");

    private final MinioClient minioClient;
    private final GoJudgeConfig config;
    /** 同一题目版本的并发提交只允许一个线程下载解压，其余线程等待缓存就绪。 */
    private final ConcurrentHashMap<String, Object> downloadLocks = new ConcurrentHashMap<>();

    public JudgeDataService(MinioClient minioClient, GoJudgeConfig config) {
        this.minioClient = minioClient;
        this.config = config;
    }

    public Path dataDirFor(long problemId, String dataVersion) {
        String version = dataVersion == null || dataVersion.isBlank() ? "default" : dataVersion;
        String safeVersion = sha256Hex(version).substring(0, 16);
        Path root = Path.of(config.getDataRoot()).toAbsolutePath().normalize();
        return root.resolve(String.valueOf(problemId)).resolve(safeVersion);
    }

    /** 缓存命中直接返回；未命中则从 MinIO 下载、解压并写入 .ready 标记。 */
    public Path ensureDataCached(long problemId, String dataVersion) {
        Path dataDir = dataDirFor(problemId, dataVersion);
        Path marker = dataDir.resolve(".ready");
        if (Files.exists(marker)) {
            return dataDir;
        }
        Object lock = downloadLocks.computeIfAbsent(dataDir.toString(), key -> new Object());
        synchronized (lock) {
            if (Files.exists(marker)) {
                return dataDir;
            }
            return downloadAndExtract(problemId, dataVersion, dataDir, marker);
        }
    }

    private Path downloadAndExtract(long problemId, String dataVersion, Path dataDir, Path marker) {
        String objectName = config.getMinioPrefix() + problemId + ".zip";
        Path tempDir = null;
        try {
            Files.createDirectories(dataDir.getParent());
            // 临时目录必须与目标同卷：Windows 下 Files.move 不支持跨盘移动非空目录
            tempDir = Files.createTempDirectory(dataDir.getParent(), "judge-data-");
            Path zipPath = tempDir.resolve("data.zip");
            try (InputStream in = minioClient.getObject(GetObjectArgs.builder()
                    .bucket(config.getMinioBucket())
                    .object(objectName)
                    .build())) {
                Files.copy(in, zipPath, StandardCopyOption.REPLACE_EXISTING);
            }

            Path extractDir = tempDir.resolve("extract");
            Files.createDirectories(extractDir);
            safeExtractZip(zipPath, extractDir);

            deleteRecursively(dataDir);
            Files.move(extractDir, dataDir);
            Files.writeString(marker,
                    "{\"source\":\"minio\",\"bucket\":\"" + config.getMinioBucket()
                            + "\",\"objectName\":\"" + objectName + "\"}",
                    StandardCharsets.UTF_8);
            logger.info("测试数据缓存完成: problemId={}, dataVersion={}, path={}",
                    problemId, dataVersion, dataDir);
            return dataDir;
        } catch (Exception e) {
            throw new JudgeException("测试数据下载失败: problemId=" + problemId
                    + ", object=" + objectName + ", " + e.getMessage(), e);
        } finally {
            if (tempDir != null) {
                deleteRecursivelyQuietly(tempDir);
            }
        }
    }

    public List<TestCase> listCases(Path dataDir, boolean requireOutput) {
        List<TestCase> cases = new ArrayList<>();
        for (int index = 1; ; index++) {
            Path input = dataDir.resolve(index + ".in");
            Path output = dataDir.resolve(index + ".out");
            if (!Files.exists(input)) {
                break;
            }
            if (requireOutput && !Files.exists(output)) {
                break;
            }
            cases.add(new TestCase(input, output));
        }
        return cases;
    }

    /** Checker 不缓存，每次 special judge 都从 MinIO 读取，确保管理员更新即时生效。 */
    public String loadCheckerSource(String checkerFile) {
        if (checkerFile == null || checkerFile.isBlank()) {
            throw new JudgeException("special judge requires checkerFile");
        }
        try (InputStream in = minioClient.getObject(GetObjectArgs.builder()
                .bucket(config.getMinioBucket())
                .object(checkerFile)
                .build())) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new JudgeException("Checker 读取失败: " + checkerFile + ", " + e.getMessage(), e);
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    public void preloadOnStartup() {
        if (!config.isPreloadAllOnStartup()) {
            return;
        }
        Thread.ofVirtual().name("judge-data-preload").start(() -> {
            try {
                preloadAllFromMinio();
            } catch (Exception e) {
                logger.error("测试数据预热失败: {}", e.getMessage(), e);
            }
        });
    }

    /** 扫描 MinIO bucket 下所有 .zip，按对象名推断 problemId 并预热。 */
    public void preloadAllFromMinio() {
        int count = 0;
        Iterable<Result<Item>> objects = minioClient.listObjects(ListObjectsArgs.builder()
                .bucket(config.getMinioBucket())
                .prefix(config.getMinioPrefix())
                .recursive(true)
                .build());
        for (Result<Item> result : objects) {
            try {
                Item item = result.get();
                String objectName = item.objectName();
                if (objectName.endsWith("/") || !objectName.toLowerCase().endsWith(".zip")) {
                    continue;
                }
                Long problemId = inferProblemId(objectName);
                if (problemId == null) {
                    continue;
                }
                ensureDataCached(problemId, "1");
                count++;
            } catch (Exception e) {
                logger.warn("单个题目数据预热失败: {}", e.getMessage());
            }
        }
        logger.info("测试数据预热完成: {} 个题目", count);
    }

    private static Long inferProblemId(String objectName) {
        String name = objectName.substring(objectName.lastIndexOf('/') + 1);
        if (name.toLowerCase().endsWith(".zip")) {
            name = name.substring(0, name.length() - 4);
        }
        if (name.matches("\\d+")) {
            return Long.parseLong(name);
        }
        String digits = DIGITS.matcher(name).results()
                .map(m -> m.group())
                .reduce("", String::concat);
        return digits.isEmpty() ? null : Long.parseLong(digits);
    }

    private static void safeExtractZip(Path zipPath, Path targetDir) throws IOException {
        Path normalizedTarget = targetDir.toAbsolutePath().normalize();
        try (ZipInputStream zis = new ZipInputStream(Files.newInputStream(zipPath))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                Path target = normalizedTarget.resolve(entry.getName()).normalize();
                if (!target.startsWith(normalizedTarget)) {
                    throw new IOException("unsafe zip entry: " + entry.getName());
                }
                if (entry.isDirectory()) {
                    Files.createDirectories(target);
                } else {
                    Files.createDirectories(target.getParent());
                    Files.copy(zis, target, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    private static void deleteRecursively(Path path) throws IOException {
        if (path == null || !Files.exists(path)) {
            return;
        }
        try (var walk = Files.walk(path)) {
            for (Path p : walk.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(p);
            }
        }
    }

    private static void deleteRecursivelyQuietly(Path path) {
        try {
            deleteRecursively(path);
        } catch (IOException ignored) {
            // 临时目录清理失败不影响评测
        }
    }
}
