package com.ebut.transcoding.dto;

import java.util.ArrayList;
import java.util.List;

public class SubtitleGenerator {

    // Record using Double / double values to directly match JPA Entity fields
    public record SentenceCaption(String text, double startOffset, double endOffset) {}

    /**
     * Groups word timestamps into chunks based on fixed time intervals (e.g. 15.0 seconds).
     */
    public static List<SentenceCaption> groupWordsByInterval(
            List<TranscriptionResponse.WordInfo> words,
            double intervalSeconds
    ) {
        List<SentenceCaption> captions = new ArrayList<>();
        if (words == null || words.isEmpty()) {
            return captions;
        }

        StringBuilder currentChunk = new StringBuilder();
        double chunkStartTime = parseOffsetToSeconds(words.getFirst().startOffset());
        double chunkEndTime = chunkStartTime;

        for (int i = 0; i < words.size(); i++) {
            var wordInfo = words.get(i);
            double wordStart = parseOffsetToSeconds(wordInfo.startOffset());
            double wordEnd = parseOffsetToSeconds(wordInfo.endOffset());

            // Check if adding this word exceeds the interval window
            if (!currentChunk.isEmpty() && (wordEnd - chunkStartTime >= intervalSeconds)) {
                captions.add(new SentenceCaption(
                        currentChunk.toString().trim(),
                        chunkStartTime,
                        chunkEndTime
                ));

                // Reset for the next interval
                currentChunk.setLength(0);
                chunkStartTime = wordStart;
            }

            if (!currentChunk.isEmpty()) {
                currentChunk.append(" ");
            }
            currentChunk.append(wordInfo.word());
            chunkEndTime = wordEnd;

            // Flush remaining words on the last item
            if (i == words.size() - 1 && !currentChunk.isEmpty()) {
                captions.add(new SentenceCaption(
                        currentChunk.toString().trim(),
                        chunkStartTime,
                        chunkEndTime
                ));
            }
        }

        return captions;
    }

    /**
     * Safely converts Gemini timestamp strings like "7.700s" or "15s" into double seconds.
     */
    public static double parseOffsetToSeconds(String offset) {
        if (offset == null || offset.isBlank()) return 0.0;
        try {
            return Double.parseDouble(offset.replace("s", "").trim());
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }
}