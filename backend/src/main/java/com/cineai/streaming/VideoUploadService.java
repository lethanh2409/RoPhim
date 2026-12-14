package com.cineai.streaming;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Locale;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.cineai.catalog.EpisodeVideoService;
import com.cineai.catalog.dto.EpisodeResponse;
import com.cineai.common.exception.BadRequestException;
import com.cineai.storage.StorageKeys;
import com.cineai.storage.StorageProvider;

/**
 * Nhận file video gốc từ admin, lưu vào storage rồi xếp hàng cắt HLS.
 * Request trả về ngay (202 Accepted), việc cắt video chạy nền ở worker.
 */
@Service
public class VideoUploadService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("mp4", "mkv", "mov", "webm", "avi", "m4v");

    private final EpisodeVideoService episodeVideoService;
    private final StorageProvider storage;

    public VideoUploadService(EpisodeVideoService episodeVideoService, StorageProvider storage) {
        this.episodeVideoService = episodeVideoService;
        this.storage = storage;
    }

    public EpisodeResponse upload(Long episodeId, MultipartFile file) {
        validate(file);
        episodeVideoService.ensureCanUpload(episodeId);

        String key = StorageKeys.episodeSource(episodeId, file.getOriginalFilename());
        try (InputStream in = file.getInputStream()) {
            storage.upload(key, in, file.getSize(), file.getContentType());
        } catch (IOException ex) {
            throw new UncheckedIOException("Không đọc được file upload", ex);
        }

        try {
            return episodeVideoService.attachSource(episodeId, key);
        } catch (RuntimeException ex) {
            // Không lưu được vào DB thì xoá file vừa upload để không để rác trong storage
            storage.delete(key);
            throw ex;
        }
    }

    public EpisodeResponse retry(Long episodeId) {
        return episodeVideoService.retry(episodeId);
    }

    private static void validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Chưa chọn file video");
        }
        String contentType = file.getContentType();
        boolean videoMime = contentType != null && contentType.toLowerCase(Locale.ROOT).startsWith("video/");
        if (!videoMime && !ALLOWED_EXTENSIONS.contains(extensionOf(file.getOriginalFilename()))) {
            throw new BadRequestException("Chỉ nhận file video (" + String.join(", ", ALLOWED_EXTENSIONS) + ")");
        }
    }

    private static String extensionOf(String filename) {
        if (filename == null || filename.lastIndexOf('.') < 0) {
            return "";
        }
        return filename.substring(filename.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }
}
