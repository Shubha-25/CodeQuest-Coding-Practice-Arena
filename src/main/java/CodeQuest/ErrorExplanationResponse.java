package CodeQuest;

import java.util.List;

/** Human-friendly explanation of a Java compiler error or runtime exception. */
public record ErrorExplanationResponse(
        String title,
        String cause,
        String howToFix,
        String example,
        List<String> relatedConcepts
) {
}
