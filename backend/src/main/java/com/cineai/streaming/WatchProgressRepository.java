package com.cineai.streaming;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WatchProgressRepository extends JpaRepository<WatchProgress, WatchProgressId> {

    /**
     * Thêm mới hoặc cập nhật trong 1 câu SQL (PostgreSQL ON CONFLICT).
     * Tránh lỗi trùng khoá khi player gửi 2 request cùng lúc, và không cần SELECT trước.
     * clearAutomatically: câu SQL native đi thẳng xuống DB, nên xoá cache JPA để lần đọc sau thấy giá trị mới.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            INSERT INTO watch_progress (user_id, episode_id, position_seconds, completed, updated_at)
            VALUES (:userId, :episodeId, :position, :completed, now())
            ON CONFLICT (user_id, episode_id) DO UPDATE
            SET position_seconds = EXCLUDED.position_seconds,
                completed = EXCLUDED.completed,
                updated_at = now()
            """, nativeQuery = true)
    void upsert(@Param("userId") Long userId, @Param("episodeId") Long episodeId,
                @Param("position") int position, @Param("completed") boolean completed);

    /** Các tập đang xem dở, mới nhất trước, nạp kèm tập và phim trong 1 query. */
    @Query("""
            SELECT wp FROM WatchProgress wp
            JOIN FETCH wp.episode e
            JOIN FETCH e.movie
            WHERE wp.id.userId = :userId AND wp.completed = false
            ORDER BY wp.updatedAt DESC
            """)
    List<WatchProgress> findInProgress(@Param("userId") Long userId, Pageable pageable);
}
