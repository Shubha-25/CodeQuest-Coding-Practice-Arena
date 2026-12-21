package CodeQuest;

/** Request body for the "Explain an error" endpoint. code is optional context. */
public record ErrorExplanationRequest(
        String error,
        String code
) {
}
