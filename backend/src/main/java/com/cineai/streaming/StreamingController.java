package com.cineai.streaming;

import java.security.Principal;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.cineai.streaming.dto.ContinueWatchingItem;
import com.cineai.streaming.dto.PlaybackResponse;
import com.cineai.streaming.dto.ProgressRequest;
import com.cineai.streaming.dto.ProgressResponse;

import jakarta.validation.Valid;

@RestController
public class StreamingController {

    private final PlaybackService playbackService;
    private final WatchProgressService watchProgressService;

    public StreamingController(PlaybackService playbackService, WatchProgressService watchProgressService) {
        this.playbackService = playbackService;
        this.watchProgressService = watchProgressService;
    }

    /** Công khai; nếu gửi kèm JWT thì có thêm resumePositionSeconds. Principal = null khi là khách. */
    @GetMapping("/api/v1/episodes/{episodeId}/playback")
    public PlaybackResponse playback(@PathVariable Long episodeId, Principal principal) {
        return playbackService.getPlayback(episodeId, principal == null ? null : principal.getName());
    }

    /** Player gọi định kỳ (vd 10 giây/lần) và khi tạm dừng / đóng trang. */
    @PutMapping("/api/v1/episodes/{episodeId}/progress")
    public ProgressResponse saveProgress(@PathVariable Long episodeId, @Valid @RequestBody ProgressRequest request,
                                         Principal principal) {
        return watchProgressService.save(principal.getName(), episodeId, request.positionSeconds());
    }

    @GetMapping("/api/v1/users/me/continue-watching")
    public List<ContinueWatchingItem> continueWatching(Principal principal) {
        return watchProgressService.continueWatching(principal.getName());
    }
}
