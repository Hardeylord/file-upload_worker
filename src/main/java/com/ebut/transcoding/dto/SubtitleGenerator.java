package com.ebut.transcoding.dto;
import java.util.ArrayList;
import java.util.List;

public class SubtitleGenerator {

    public record SentenceCaption(String text, String startOffset, String endOffset) {}

    /**
     * Groups word timestamps into chunks based on fixed time intervals (e.g. 15 seconds).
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
        double chunkStartTime = parseOffsetToSeconds(words.get(0).startOffset());
        double chunkEndTime = chunkStartTime;

        for (int i = 0; i < words.size(); i++) {
            var wordInfo = words.get(i);
            double wordStart = parseOffsetToSeconds(wordInfo.startOffset());
            double wordEnd = parseOffsetToSeconds(wordInfo.endOffset());

            // Check if adding this word exceeds the 15-second window
            if (!currentChunk.isEmpty() && (wordEnd - chunkStartTime >= intervalSeconds)) {
                // Save current accumulated interval
                captions.add(new SentenceCaption(
                        currentChunk.toString().trim(),
                        formatSecondsToTimestamp(chunkStartTime),
                        formatSecondsToTimestamp(chunkEndTime)
                ));

                // Reset for the next 15-second interval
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
                        formatSecondsToTimestamp(chunkStartTime),
                        formatSecondsToTimestamp(chunkEndTime)
                ));
            }
        }

        return captions;
    }

    /**
     * Converts Gemini timestamp strings like "7.700s" or "15s" to double values (e.g. 7.7).
     */
    private static double parseOffsetToSeconds(String offset) {
        if (offset == null || offset.isBlank()) return 0.0;
        try {
            return Double.parseDouble(offset.replace("s", "").trim());
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    /**
     * Formats seconds into clean YouTube-style timestamps (HH:mm:ss.SSS).
     */
    private static String formatSecondsToTimestamp(double totalSeconds) {
        long millis = Math.round(totalSeconds * 1000);
        long hours = millis / 3600000;
        long minutes = (millis % 3600000) / 60000;
        long seconds = (millis % 60000) / 1000;
        long ms = millis % 1000;

        if (hours > 0) {
            return String.format("%02d:%02d:%02d.%03d", hours, minutes, seconds, ms);
        }
        return String.format("%02d:%02d.%03d", minutes, seconds, ms);
    }
}