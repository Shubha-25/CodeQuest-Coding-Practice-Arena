package CodeQuest;

import java.util.List;

/**
 * Request body for the hint endpoint. It intentionally carries no answer field,
 * so the mentor can never leak the correct option.
 */
public record MentorHintRequest(
        String question,
        String code,
        List<String> options,
        String mode
) {
}
