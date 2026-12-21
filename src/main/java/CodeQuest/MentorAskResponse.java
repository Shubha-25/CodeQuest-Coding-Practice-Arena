package CodeQuest;

import java.util.List;

/** Answer returned by the learning assistant. */
public record MentorAskResponse(
        String topic,
        boolean matched,
        String answer,
        String tip,
        String example,
        List<String> followUpQuestions
) {
}
