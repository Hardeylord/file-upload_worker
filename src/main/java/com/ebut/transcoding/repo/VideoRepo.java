package com.ebut.transcoding.repo;

import com.ebut.transcoding.model.Video;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface VideoRepo extends JpaRepository<Video, String> {

    @Modifying
    @Transactional
    @Query("UPDATE Video v SET v.status = 'PROCESSING' WHERE v.id = :videoId ")
    int markProcessing(@Param("videoId") String videoId);

    @Modifying
    @Transactional
    @Query("UPDATE Video v SET v.status = 'READY' WHERE v.id = :videoId ")
    void markReady(@Param("videoId") String videoId);

    @Modifying
    @Transactional
    @Query("UPDATE Video v SET v.status = 'FAILED' WHERE v.id = :videoId ")
    void markFailed(@Param("videoId") String videoId);
}
