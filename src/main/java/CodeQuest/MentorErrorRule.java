package CodeQuest;

import java.util.List;

/**
 * One entry of the mentor's Java error knowledge base.
 * A rule matches when the lowercased error text contains any of its triggers.
 */
public record MentorErrorRule(
        String title,
        List<String> triggers,
        String cause,
        String howToFix,
        String example,
        List<String> concepts
) {
}
