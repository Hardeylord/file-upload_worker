package com.ebut.transcoding.repo;

import com.ebut.transcoding.enums.STATUS;
import com.ebut.transcoding.model.Uploads;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;
import java.util.List;
import java.util.Optional;

public interface UploadsRepo extends JpaRepository<Uploads, String> {
    Uploads findByFileNameAndFileSize(String filename, BigInteger filesize);

    @Modifying
    @Transactional
    @Query("UPDATE Uploads u SET u.status= 'PROCESSING' WHERE u.uploadId = :uploadId AND u.status = 'QUEUED' ")
    int markProcessing(@Param("uploadId") String uploadId);

    @Modifying
    @Transactional
    @Query("UPDATE Uploads u SET u.status= 'FAILED' WHERE u.uploadId = :uploadId")
    void marFailed(@Param("uploadId") String uploadId);

    @Modifying
    @Transactional
    @Query("UPDATE Uploads u SET u.status= 'READY' WHERE u.uploadId = :uploadId")
    void markCompleted(@Param("uploadId") String uploadId);
}
