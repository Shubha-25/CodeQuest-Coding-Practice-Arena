package CodeQuest;

/** A nudge that guides the student without revealing the answer. */
public record MentorHintResponse(
        String concept,
        String hint,
        String followUpQuestion
) {
}
