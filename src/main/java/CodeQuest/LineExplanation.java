package CodeQuest;

/** Explanation of a single source line returned by the explain-code endpoint. */
public record LineExplanation(
        int lineNumber,
        String code,
        String explanation
) {
}
