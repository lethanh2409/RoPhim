package com.cineai.worker;

import java.util.List;

/** Tạo nội dung master.m3u8 liệt kê các mức chất lượng (RFC 8216). */
final class MasterPlaylist {

    private MasterPlaylist() {
    }

    record Variant(String uri, long bandwidth, int width, int height) {
    }

    static String build(List<Variant> variants) {
        StringBuilder sb = new StringBuilder("#EXTM3U\n#EXT-X-VERSION:3\n");
        for (Variant variant : variants) {
            sb.append("#EXT-X-STREAM-INF:BANDWIDTH=").append(variant.bandwidth())
                    .append(",RESOLUTION=").append(variant.width()).append('x').append(variant.height())
                    .append('\n')
                    .append(variant.uri()).append('\n');
        }
        return sb.toString();
    }
}
