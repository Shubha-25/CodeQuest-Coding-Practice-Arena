package CodeQuest;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for the three CodeQuest features:
 * the original Java quiz, the new Debugging Arena and the new AI Coding Mentor.
 */
@SpringBootTest
@AutoConfigureMockMvc
class FeatureIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    // ---------------------------------------------------------------------
    // Quiz (original feature must keep working)
    // ---------------------------------------------------------------------

    @Test
    void quizLevelReturnsQuestions() throws Exception {
        mockMvc.perform(get("/api/quiz/level/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThan(0))))
                .andExpect(jsonPath("$[0].question", not(emptyString())));
    }

    // ---------------------------------------------------------------------
    // Debugging Arena
    // ---------------------------------------------------------------------

    @Test
    void debugChallengesHideAnswers() throws Exception {
        mockMvc.perform(get("/api/debug/challenges"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(7)))
                .andExpect(jsonPath("$[0].title").value("Loop out of bounds"))
                .andExpect(jsonPath("$[0].buggyLine").doesNotExist())
                .andExpect(jsonPath("$[0].correctFix").doesNotExist())
                .andExpect(jsonPath("$[0].fixOptions", hasSize(4)))
                .andExpect(jsonPath("$[0].buggyCode", hasSize(greaterThan(5))))
                .andExpect(jsonPath("$[0].hint", not(emptyString())));
    }

    @Test
    void debugAttemptValidatesLineAndFixThenScores() throws Exception {
        String player = "ScoreTester";

        // Wrong line: no points.
        mockMvc.perform(post("/api/debug/attempt").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeId\":1,\"buggyLine\":0,\"fixId\":1,\"hintsUsed\":0,\"attempts\":1,\"player\":\"" + player + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.solved").value(false))
                .andExpect(jsonPath("$.lineCorrect").value(false))
                .andExpect(jsonPath("$.pointsAwarded").value(0))
                .andExpect(jsonPath("$.totalPoints").value(0));

        // Right line, wrong fix: still no points.
        mockMvc.perform(post("/api/debug/attempt").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeId\":1,\"buggyLine\":4,\"fixId\":0,\"hintsUsed\":0,\"attempts\":1,\"player\":\"" + player + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.solved").value(false))
                .andExpect(jsonPath("$.lineCorrect").value(true))
                .andExpect(jsonPath("$.fixCorrect").value(false))
                .andExpect(jsonPath("$.pointsAwarded").value(0));

        // Correct fix with one hint and one earlier wrong try: 20 - 5 - 10 = 5.
        mockMvc.perform(post("/api/debug/attempt").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeId\":1,\"buggyLine\":4,\"fixId\":1,\"hintsUsed\":1,\"attempts\":2,\"player\":\"" + player + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.solved").value(true))
                .andExpect(jsonPath("$.firstSolve").value(true))
                .andExpect(jsonPath("$.pointsAwarded").value(5))
                .andExpect(jsonPath("$.totalPoints").value(5))
                .andExpect(jsonPath("$.explanation", not(emptyString())))
                .andExpect(jsonPath("$.correctFix", containsString("i < scores.length")));

        // Solving the same challenge again awards nothing.
        mockMvc.perform(post("/api/debug/attempt").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeId\":1,\"buggyLine\":4,\"fixId\":1,\"hintsUsed\":0,\"attempts\":1,\"player\":\"" + player + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.solved").value(true))
                .andExpect(jsonPath("$.firstSolve").value(false))
                .andExpect(jsonPath("$.pointsAwarded").value(0))
                .andExpect(jsonPath("$.totalPoints").value(5));

        // Profile, solved markers and leaderboard all agree with the server-side score.
        mockMvc.perform(get("/api/debug/profile").param("player", player))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.player").value(player))
                .andExpect(jsonPath("$.points").value(5))
                .andExpect(jsonPath("$.solvedCount").value(1));

        mockMvc.perform(get("/api/debug/challenges").param("player", player))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].solved").value(true))
                .andExpect(jsonPath("$[1].solved").value(false));

        mockMvc.perform(get("/api/debug/leaderboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.player == '" + player + "')].points", contains(5)))
                .andExpect(jsonPath("$[?(@.player == '" + player + "')].solved", contains(1)));
    }

    @Test
    void debugAttemptRejectsInvalidRequests() throws Exception {
        mockMvc.perform(post("/api/debug/attempt").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeId\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", not(emptyString())));

        mockMvc.perform(post("/api/debug/attempt").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeId\":999,\"buggyLine\":0,\"fixId\":0}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/debug/attempt").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeId\":1,\"buggyLine\":99,\"fixId\":0}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/debug/challenges/999"))
                .andExpect(status().isNotFound());
    }

    // ---------------------------------------------------------------------
    // AI Coding Mentor
    // ---------------------------------------------------------------------

    @Test
    void mentorListsItsKnowledgeTopics() throws Exception {
        mockMvc.perform(get("/api/mentor/topics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThan(0))))
                .andExpect(jsonPath("$[*].name", hasItem("Strings & equals")))
                .andExpect(jsonPath("$[0].keywords", hasSize(greaterThan(0))));
    }

    @Test
    void mentorExplainsCodeLineByLine() throws Exception {
        String code = "public class Main {\\n    public static void main(String[] args) {\\n        int[] nums = {1, 2, 3};\\n        for (int i = 0; i <= nums.length; i++) {\\n            System.out.println(nums[i]);\\n        }\\n    }\\n}";
        mockMvc.perform(post("/api/mentor/explain-code").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + code + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary", not(emptyString())))
                .andExpect(jsonPath("$.lines", hasSize(greaterThan(0))))
                .andExpect(jsonPath("$.lines[0].code", not(emptyString())))
                .andExpect(jsonPath("$.lines[0].explanation", not(emptyString())))
                .andExpect(jsonPath("$.concepts", hasSize(greaterThan(0))))
                .andExpect(jsonPath("$.tips").isArray());
    }

    @Test
    void mentorExplainsNullPointerException() throws Exception {
        String error = "Exception in thread \\\"main\\\" java.lang.NullPointerException: Cannot invoke \\\"String.length()\\\" because \\\"name\\\" is null";
        mockMvc.perform(post("/api/mentor/explain-error").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"error\":\"" + error + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title", containsString("NullPointerException")))
                .andExpect(jsonPath("$.cause", not(emptyString())))
                .andExpect(jsonPath("$.howToFix", not(emptyString())))
                .andExpect(jsonPath("$.relatedConcepts", hasSize(greaterThan(0))));
    }

    @Test
    void mentorGivesHintWithoutNeedingTheAnswer() throws Exception {
        mockMvc.perform(post("/api/mentor/hint").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"Which line is wrong?\",\"code\":\"for (int i = 0; i <= scores.length; i++) { total += scores[i]; }\",\"options\":[\"Line 1\",\"Line 2\"],\"mode\":\"quiz\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.concept", not(emptyString())))
                .andExpect(jsonPath("$.hint", not(emptyString())))
                .andExpect(jsonPath("$.followUpQuestion", not(emptyString())));
    }

    @Test
    void mentorAnswersJavaQuestion() throws Exception {
        mockMvc.perform(post("/api/mentor/ask").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"What is the difference between == and equals() for Strings in Java?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.topic", not(emptyString())))
                .andExpect(jsonPath("$.answer", not(emptyString())))
                .andExpect(jsonPath("$.tip", not(emptyString())));
    }

    @Test
    void mentorRejectsBlankInput() throws Exception {
        mockMvc.perform(post("/api/mentor/explain-code").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", not(emptyString())));

        mockMvc.perform(post("/api/mentor/explain-error").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"error\":\"\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/mentor/ask").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"\"}"))
                .andExpect(status().isBadRequest());
    }
}
