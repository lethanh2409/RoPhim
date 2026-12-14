package com.cineai.common.web;

import java.text.Normalizer;
import java.util.Locale;

/** Tạo slug cho URL từ tiếng Việt có dấu, ví dụ "Đất Rừng Phương Nam" -> "dat-rung-phuong-nam". */
public final class SlugUtils {

    private SlugUtils() {
    }

    public static String toSlug(String input) {
        String noAccent = Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace('đ', 'd')
                .replace('Đ', 'D');
        return noAccent.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
    }
}
