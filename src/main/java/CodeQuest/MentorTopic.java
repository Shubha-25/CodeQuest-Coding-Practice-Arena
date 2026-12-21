package CodeQuest;

import java.util.List;

/**
 * One entry of the mentor's Java knowledge base.
 * keywords are lowercase words/phrases used to match student questions.
 */
public record MentorTopic(
        String name,
        List<String> keywords,
        String explanation,
        String example,
        String tip,
        String hint,
        List<String> followUps
) {
}
