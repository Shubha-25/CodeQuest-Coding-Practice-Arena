package CodeQuest;

/**
 * Payload sent when a player submits a correction attempt.
 * buggyLine is the 0-based index of the code line the player thinks must change,
 * fixId is the 0-based index of the replacement line they picked.
 */
public record DebugAttemptRequest(
        Integer challengeId,
        Integer buggyLine,
        Integer fixId,
        Integer hintsUsed,
        Integer attempts,
        String player
) {
}
