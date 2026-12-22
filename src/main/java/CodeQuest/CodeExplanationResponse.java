package CodeQuest;

import java.util.List;

/** Result of a line-by-line code explanation. */
public record CodeExplanationResponse(
        String summary,
        List<LineExplanation> lines,
        List<String> concepts,
        List<String> tips
) {
}
