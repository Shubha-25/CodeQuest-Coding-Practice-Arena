package CodeQuest;

/**
 * Server verdict for one debugging attempt.
 * pointsAwarded and totalPoints are computed on the server so players cannot fake their score.
 */
public record DebugAttemptResult(
        boolean solved,
        boolean lineCorrect,
        boolean fixCorrect,
        int pointsAwarded,
        boolean firstSolve,
        int totalPoints,
        String message,
        String explanation,
        String correctFix
) {
}
