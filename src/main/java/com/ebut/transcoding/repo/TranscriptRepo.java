package com.ebut.transcoding.repo;

import com.ebut.transcoding.model.VideoTranscript;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;


public interface TranscriptRepo extends JpaRepository<VideoTranscript, UUID> {
}
