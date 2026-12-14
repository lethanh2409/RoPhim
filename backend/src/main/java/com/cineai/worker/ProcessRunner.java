package com.cineai.worker;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.springframework.stereotype.Component;

/**
 * Chạy tiến trình ngoài (ffmpeg, ffprobe). Tách riêng để unit test có thể mock.
 * Output được ghi ra file tạm thay vì đọc qua pipe, tránh tiến trình bị treo khi buffer đầy.
 */
@Component
public class ProcessRunner {

    private static final int ERROR_TAIL_CHARS = 800;

    /** Chạy lệnh, trả về stdout + stderr. Ném {@link VideoProcessingException} nếu exit code khác 0 hoặc quá giờ. */
    public String run(List<String> command, Duration timeout) {
        Path log = null;
        try {
            log = Files.createTempFile("cineai-process-", ".log");
            Process process = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .redirectOutput(log.toFile())
                    .start();
            if (!process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
                process.destroyForcibly();
                throw new VideoProcessingException(command.get(0) + " chạy quá " + timeout);
            }
            String output = Files.readString(log, StandardCharsets.UTF_8);
            if (process.exitValue() != 0) {
                throw new VideoProcessingException(command.get(0) + " lỗi (exit " + process.exitValue() + "): "
                        + tail(output));
            }
            return output;
        } catch (IOException ex) {
            throw new UncheckedIOException("Không chạy được " + command.get(0), ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new VideoProcessingException(command.get(0) + " bị ngắt");
        } finally {
            deleteQuietly(log);
        }
    }

    private static String tail(String output) {
        String trimmed = output.strip();
        return trimmed.length() <= ERROR_TAIL_CHARS ? trimmed : "..." + trimmed.substring(trimmed.length() - ERROR_TAIL_CHARS);
    }

    private static void deleteQuietly(Path path) {
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // file log tạm, xoá không được cũng không sao
        }
    }
}
