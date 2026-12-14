package com.cineai.catalog;

import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.cineai.catalog.dto.EpisodeResponse;
import com.cineai.common.exception.ConflictException;
import com.cineai.common.exception.NotFoundException;
import com.cineai.storage.StorageCleanupEvent;

/**
 * Quản lý vòng đời video của một tập: NO_VIDEO -> QUEUED -> PROCESSING -> READY | FAILED.
 * Mỗi bước là một transaction ngắn, worker không giữ transaction trong lúc chạy FFmpeg (có thể mất nhiều phút).
 */
@Service
public class EpisodeVideoService {

    private static final Logger log = LoggerFactory.getLogger(EpisodeVideoService.class);

    private final EpisodeRepository episodeRepository;
    private final ApplicationEventPublisher eventPublisher;

    public EpisodeVideoService(EpisodeRepository episodeRepository, ApplicationEventPublisher eventPublisher) {
        this.episodeRepository = episodeRepository;
        this.eventPublisher = eventPublisher;
    }

    /** Kiểm tra trước khi nhận file upload (tránh upload vài GB rồi mới báo lỗi). */
    @Transactional(readOnly = true)
    public void ensureCanUpload(Long episodeId) {
        ensureNotProcessing(getEpisode(episodeId));
    }

    /** Gắn file gốc mới cho tập và yêu cầu cắt HLS. Job chỉ được gửi đi sau khi transaction commit. */
    @Transactional
    public EpisodeResponse attachSource(Long episodeId, String sourceKey) {
        Episode episode = getEpisode(episodeId);
        ensureNotProcessing(episode);

        String oldSourceKey = episode.getSourceKey();
        episode.markQueued(sourceKey);
        if (oldSourceKey != null && !oldSourceKey.equals(sourceKey)) {
            eventPublisher.publishEvent(new StorageCleanupEvent(oldSourceKey));
        }
        eventPublisher.publishEvent(new VideoUploadedEvent(episodeId, sourceKey));
        return EpisodeResponse.from(episode);
    }

    /** Admin bấm "Thử lại" sau khi cắt HLS lỗi. */
    @Transactional
    public EpisodeResponse retry(Long episodeId) {
        Episode episode = getEpisode(episodeId);
        if (episode.getVideoStatus() != VideoStatus.FAILED || episode.getSourceKey() == null) {
            throw new ConflictException("Chỉ thử lại được khi xử lý video bị lỗi");
        }
        episode.markQueued(episode.getSourceKey());
        eventPublisher.publishEvent(new VideoUploadedEvent(episodeId, episode.getSourceKey()));
        return EpisodeResponse.from(episode);
    }

    /**
     * Worker gọi khi nhận job. Trả về false nếu job đã cũ (tập bị xoá, đã có file mới hơn, hoặc đã xử lý rồi),
     * nhờ vậy nhận trùng message cũng không cắt video hai lần.
     */
    @Transactional
    public boolean startProcessing(long episodeId, String sourceKey) {
        Optional<Episode> found = episodeRepository.findById(episodeId);
        if (found.isEmpty()) {
            log.info("Bỏ qua job: tập {} không còn tồn tại", episodeId);
            return false;
        }
        Episode episode = found.get();
        if (episode.getVideoStatus() != VideoStatus.QUEUED || !sourceKey.equals(episode.getSourceKey())) {
            log.info("Bỏ qua job cũ của tập {} (trạng thái {}, source {})",
                    episodeId, episode.getVideoStatus(), episode.getSourceKey());
            return false;
        }
        episode.markProcessing();
        return true;
    }

    @Transactional
    public void completeProcessing(long episodeId, String hlsMasterKey, int durationSeconds) {
        episodeRepository.findById(episodeId)
                .ifPresent(episode -> episode.markReady(hlsMasterKey, durationSeconds));
    }

    /**
     * REQUIRES_NEW: hàm này cũng được gọi từ listener AFTER_COMMIT (khi gửi job thất bại).
     * Lúc đó transaction cũ đã commit, nếu chỉ "tham gia" vào nó thì thay đổi sẽ không được lưu.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void failProcessing(long episodeId, String error) {
        episodeRepository.findById(episodeId)
                .ifPresent(episode -> episode.markFailed(error));
    }

    private static void ensureNotProcessing(Episode episode) {
        if (episode.isProcessing()) {
            throw new ConflictException("Video của tập này đang được xử lý, vui lòng đợi");
        }
    }

    private Episode getEpisode(Long id) {
        return episodeRepository.findById(id)
                .orElseThrow(() -> NotFoundException.of("Tập phim", id));
    }
}
