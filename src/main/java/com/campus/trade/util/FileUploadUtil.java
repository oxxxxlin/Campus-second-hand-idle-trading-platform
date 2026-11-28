package com.campus.trade.util;

import com.campus.trade.common.BusinessException;
import com.campus.trade.config.AppProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * 文件上传工具（第3章 文件上传考点）
 *
 * <p>按「业务目录 / 日期」分层存储，文件名使用 UUID 防止重名覆盖；
 * 同时校验扩展名，避免上传 jsp、sh 等可执行脚本被服务器解析。</p>
 */
@Slf4j
@Component
public class FileUploadUtil {

    /** 允许的图片扩展名 */
    private static final List<String> ALLOWED_EXT = Arrays.asList("jpg", "jpeg", "png", "gif", "webp", "bmp");

    /** 单文件大小上限 5MB（与 application.yml 中配置保持一致） */
    private static final long MAX_SIZE = 5 * 1024 * 1024L;

    private final AppProperties appProperties;

    public FileUploadUtil(AppProperties appProperties) {
        this.appProperties = appProperties;
    }

    /**
     * 上传单个文件
     *
     * @param file   上传的文件
     * @param subDir 业务子目录，如 item / avatar
     * @return 可直接访问的相对 URL，如 /uploads/item/20261116/xxx.jpg
     */
    public String upload(MultipartFile file, String subDir) {
        if (file == null || file.isEmpty()) {
            return null;
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BusinessException("图片大小不能超过 5MB");
        }
        String originalName = file.getOriginalFilename();
        String ext = "";
        if (originalName != null && originalName.contains(".")) {
            ext = originalName.substring(originalName.lastIndexOf('.') + 1).toLowerCase();
        }
        if (!ALLOWED_EXT.contains(ext)) {
            throw new BusinessException("仅支持 jpg、jpeg、png、gif、webp 格式的图片");
        }

        String dateDir = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String relativeDir = subDir + "/" + dateDir;
        File dir = new File(buildBasePath(), relativeDir);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new BusinessException("创建上传目录失败");
        }

        String fileName = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        Path target = Paths.get(dir.getAbsolutePath(), fileName);
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            log.info("文件上传成功：{}", target.toAbsolutePath());
        } catch (IOException e) {
            log.error("文件上传失败", e);
            throw new BusinessException("文件上传失败，请重试");
        }
        return appProperties.getUploadUrlPrefix() + relativeDir + "/" + fileName;
    }

    /**
     * 删除文件（删除失败不影响主流程）
     */
    public void delete(String url) {
        if (url == null || url.isEmpty() || url.startsWith("/images/")) {
            return;
        }
        String prefix = appProperties.getUploadUrlPrefix();
        if (!url.startsWith(prefix)) {
            return;
        }
        String relative = url.substring(prefix.length());
        try {
            Files.deleteIfExists(Paths.get(buildBasePath(), relative));
        } catch (IOException e) {
            log.warn("删除文件失败：{}", url, e);
        }
    }

    private String buildBasePath() {
        String path = appProperties.getUploadPath();
        if (!path.endsWith("/") && !path.endsWith("\\")) {
            path = path + "/";
        }
        return path;
    }
}
