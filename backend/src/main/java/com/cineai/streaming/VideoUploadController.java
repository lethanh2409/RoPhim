package com.cineai.streaming;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.cineai.catalog.dto.EpisodeResponse;

@RestController
@RequestMapping("/api/v1/episodes/{episodeId}/video")
public class VideoUploadController {

    private final VideoUploadService videoUploadService;

    public VideoUploadController(VideoUploadService videoUploadService) {
        this.videoUploadService = videoUploadService;
    }

    /** Upload video gốc (multipart, field "file"). Trả 202: video sẽ được cắt HLS ở nền, xem videoStatus. */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public EpisodeResponse upload(@PathVariable Long episodeId, @RequestParam("file") MultipartFile file) {
        return videoUploadService.upload(episodeId, file);
    }

    /** Cắt lại HLS từ file gốc đã có, dùng khi lần trước bị lỗi. */
    @PostMapping("/retry")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public EpisodeResponse retry(@PathVariable Long episodeId) {
        return videoUploadService.retry(episodeId);
    }
}
