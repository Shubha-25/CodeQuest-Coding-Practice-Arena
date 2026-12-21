package CodeQuest;

/** Request body for the open "Ask the mentor" endpoint. code is optional context. */
public record MentorAskRequest(
        String question,
        String code
) {
}
