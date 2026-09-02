package com.ebut.transcoding.consumerService.transcoding;

import com.ebut.transcoding.model.VideoVariant;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class QualityLadderService {

    public List<VideoVariant> create(int height) {

        List<VideoVariant> variants = new ArrayList<>();

        if (height >= 1080) {

            variants.add(
                    new VideoVariant(
                            "1080p",
                            1920,
                            1080,
                            "5000k"
                    )
            );

            variants.add(
                    new VideoVariant(
                            "720p",
                            1280,
                            720,
                            "2800k"
                    )
            );

            variants.add(
                    new VideoVariant(
                            "480p",
                            854,
                            480,
                            "1400k"
                    )
            );

        } else if (height >= 720) {

            variants.add(
                    new VideoVariant(
                            "720p",
                            1280,
                            720,
                            "2800k"
                    )
            );

            variants.add(
                    new VideoVariant(
                            "480p",
                            854,
                            480,
                            "1400k"
                    )
            );

        } else if (height >= 480) {

            variants.add(
                    new VideoVariant(
                            "480p",
                            854,
                            480,
                            "1400k"
                    )
            );

            variants.add(
                    new VideoVariant(
                            "360p",
                            640,
                            360,
                            "800k"
                    )
            );

        } else {

            variants.add(
                    new VideoVariant(
                            "360p",
                            640,
                            360,
                            "800k"
                    )
            );
        }

        return variants;
    }
}
