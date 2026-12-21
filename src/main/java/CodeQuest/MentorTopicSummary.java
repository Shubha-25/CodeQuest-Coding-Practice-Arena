package CodeQuest;

import java.util.List;

/**
 * Read-only summary of one mentor knowledge topic, returned by GET /api/mentor/topics
 * so students can see what the AI Coding Mentor can help with.
 */
public record MentorTopicSummary(
        String name,
        List<String> keywords,
        List<String> followUps
) {
    public static MentorTopicSummary from(MentorTopic topic) {
        return new MentorTopicSummary(topic.name(), topic.keywords(), topic.followUps());
    }
}
