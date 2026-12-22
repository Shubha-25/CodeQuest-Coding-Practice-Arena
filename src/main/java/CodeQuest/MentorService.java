package CodeQuest;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The "brain" of the AI Coding Mentor.
 *
 * Everything is computed locally from the hand-written Java knowledge base (MentorKnowledge)
 * and the line-by-line analyzer (CodeAnalyzer), so the mentor works without any API key or
 * external service. It provides four learning tools:
 *   1. explainCode  - line-by-line explanation of a Java snippet
 *   2. explainError - explanation and fix for a compiler error or runtime exception
 *   3. hint         - a gentle nudge without revealing the answer
 *   4. ask          - a learning assistant that answers Java concept questions
 */
@Service
public class MentorService {

    private static final int MAX_CODE_LENGTH = 6000;

    private static final Pattern WORD = Pattern.compile("[a-z0-9_]+");

    private static final Pattern HINT_ARRAY_LEQ = Pattern.compile(
            "<=\\s*[\\w.\\[\\]]+\\s*\\.\\s*length\\s*(?!-)");
    private static final Pattern HINT_IF_CONDITION = Pattern.compile("\\bif\\s*\\(([^)]*)\\)");
    private static final Pattern HINT_STRING_EQ = Pattern.compile(
            "(?:\\b\\w+\\s*==\\s*\"|\"\\s*==\\s*\\w+)");
    private static final Pattern HINT_LIST_OF = Pattern.compile("(\\w+)\\s*=\\s*List\\.of\\s*\\(");
    private static final Pattern HINT_STREAM_ASSIGN = Pattern.compile(
            "(\\w+)\\s*=\\s*\\w+\\.stream\\s*\\(\\s*\\)");
    private static final Pattern HINT_DOUBLE_DIV = Pattern.compile("\\bdouble\\s+\\w+\\s*=\\s*([^;]+);");
    private static final Pattern HINT_CAST_OUTSIDE = Pattern.compile(
            "^\\(\\s*double\\s*\\)\\s*\\([^)]*/[^)]*\\)$");

    private final CodeAnalyzer codeAnalyzer;
    private final List<MentorTopic> topics;
    private final List<MentorErrorRule> errorRules;

    public MentorService(CodeAnalyzer codeAnalyzer) {
        this.codeAnalyzer = codeAnalyzer;
        this.topics = MentorKnowledge.topics();
        this.errorRules = MentorKnowledge.errorRules();
    }

    // ---------------------------------------------------------------------
    // 1. Explain code
    // ---------------------------------------------------------------------

    public CodeExplanationResponse explainCode(String code) {
        String safeCode = truncate(code);
        CodeAnalyzer.Analysis analysis = codeAnalyzer.analyze(safeCode);
        List<MentorTopic> matched = findTopics(safeCode, 3);

        List<String> concepts = new ArrayList<>();
        for (MentorTopic topic : matched) {
            if (!concepts.contains(topic.name())) {
                concepts.add(topic.name());
            }
        }
        for (String concept : analysis.concepts()) {
            if (!concepts.contains(concept)) {
                concepts.add(concept);
            }
        }

        List<String> tips = new ArrayList<>();
        for (MentorTopic topic : matched) {
            if (topic.tip() != null && !topic.tip().isBlank() && !tips.contains(topic.tip())) {
                tips.add(topic.tip());
            }
        }
        if (tips.isEmpty()) {
            tips.add("Read the summary first, then walk through the line explanations from top to bottom - "
                    + "the story of the code follows the lines.");
            tips.add("Change one thing at a time and re-run the code so you can see what each change does.");
        }

        return new CodeExplanationResponse(
                analysis.summary(),
                analysis.lines(),
                concepts.stream().limit(10).toList(),
                tips.stream().limit(4).toList()
        );
    }

    // ---------------------------------------------------------------------
    // 2. Explain an error
    // ---------------------------------------------------------------------

    public ErrorExplanationResponse explainError(String error, String code) {
        String rawError = error == null ? "" : error.strip();
        String lower = rawError.toLowerCase(Locale.ROOT);
        String safeCode = truncate(code);
        MentorErrorRule rule = matchErrorRule(lower);
        List<String> patterns = safeCode.isBlank()
                ? List.of()
                : codeAnalyzer.findSuspiciousPatterns(safeCode);

        if (rule != null) {
            String howToFix = rule.howToFix();
            if (!patterns.isEmpty()) {
                howToFix = howToFix + " Looking at the code you pasted, there may also be an issue here: "
                        + String.join(" ", patterns);
            }
            return new ErrorExplanationResponse(rule.title(), rule.cause(), howToFix, rule.example(),
                    rule.concepts());
        }

        // Fallback: teach the student how to read ANY Java error.
        boolean runtime = lower.contains("exception");
        boolean compiler = lower.contains("error:") || lower.contains(".java:");
        String cause = "The mentor does not recognise this exact message yet, but here is how to read any Java "
                + "error: the first line names the error or exception type, the following line gives the message, "
                + "and each 'at ...' line shows a method call on the way to the failure. Read the first 'at ...' "
                + "line that mentions your own class and line number - that is where the problem is.";
        String howToFix = "Work through it in three steps: (1) open the line named in the stack trace; "
                + "(2) check every variable used on that line - is anything null, out of range, or the wrong type? "
                + "(3) change one thing, re-run, and compare the new result.";
        if (runtime) {
            howToFix = "This is a runtime exception: the code compiled, but something went wrong while running. "
                    + howToFix;
        }
        if (compiler) {
            howToFix = "This looks like a compiler error: javac could not translate the code. Read the text after "
                    + "'error:' - it names the problem and the line number. " + howToFix;
        }
        if (!patterns.isEmpty()) {
            howToFix = howToFix + " In the code you pasted, the mentor noticed: " + String.join(" ", patterns);
        }
        String example = "Example stack trace line:\n"
                + "at com.example.Main.main(Main.java:12)\n"
                + "-> the problem is in Main.java on line 12. Open that line first.";
        return new ErrorExplanationResponse(
                "Java error explained",
                cause,
                howToFix,
                example,
                List.of("Exceptions", "JVM, compilation & Java basics")
        );
    }

    private MentorErrorRule matchErrorRule(String lowerError) {
        if (lowerError.isEmpty()) {
            return null;
        }
        for (MentorErrorRule rule : errorRules) {
            for (String trigger : rule.triggers()) {
                if (lowerError.contains(trigger.toLowerCase(Locale.ROOT))) {
                    return rule;
                }
            }
        }
        return null;
    }

    // ---------------------------------------------------------------------
    // 3. Hints (never leak the answer)
    // ---------------------------------------------------------------------

    public MentorHintResponse hint(MentorHintRequest request) {
        String question = request == null || request.question() == null ? "" : request.question().strip();
        String code = request == null || request.code() == null ? "" : request.code();
        String mode = request == null || request.mode() == null
                ? ""
                : request.mode().strip().toLowerCase(Locale.ROOT);
        String lowerQuestion = question.toLowerCase(Locale.ROOT);

        // For debugging challenges (or when code is supplied), analyze the code first.
        if (!code.isBlank()) {
            MentorHintResponse codeHint = codeHint(code);
            if (codeHint != null) {
                return codeHint;
            }
        }

        if (!question.isBlank()) {
            List<MentorTopic> matched = findTopics(question, 1);
            if (!matched.isEmpty()) {
                return topicHint(matched.get(0));
            }
        }

        if (mode.equals("debugging") || lowerQuestion.contains("bug") || lowerQuestion.contains("fix")) {
            return new MentorHintResponse(
                    "Debugging strategy",
                    "Trace the code with a small example by hand: write down the value of each variable before the "
                            + "loop or if, then after each pass. The first time a value surprises you is the line to "
                            + "inspect.",
                    "Which variable holds an unexpected value when you trace the code by hand?"
            );
        }

        return new MentorHintResponse(
                "Think it through",
                "Underline the key Java term in the question and ask what that term guarantees or does. Then "
                        + "eliminate options that contradict that behavior.",
                "Which Java keyword or concept is this question really testing?"
        );
    }

    private MentorHintResponse codeHint(String code) {
        String normalized = normalize(code);

        // Off-by-one loop condition with .length
        if (HINT_ARRAY_LEQ.matcher(normalized).find()) {
            return new MentorHintResponse(
                    "Loops & arrays",
                    "Look closely at the loop condition: arrays start at index 0. What is the last valid index "
                            + "compared to length, and what happens on the final pass with this operator?",
                    "Trace the loop by hand for the last iteration - which index does it use?"
            );
        }

        // Assignment inside an if condition
        Matcher ifMatcher = HINT_IF_CONDITION.matcher(normalized);
        while (ifMatcher.find()) {
            if (hasSingleAssignment(ifMatcher.group(1))) {
                return new MentorHintResponse(
                        "Operators & precedence",
                        "Look at how the if condition is written. Compare the operator in it with the comparison "
                                + "operator you would use in an exam.",
                        "What is the difference between assigning a value to a variable and comparing two values?"
                );
            }
        }

        // String compared with ==
        if (HINT_STRING_EQ.matcher(normalized).find()) {
            return new MentorHintResponse(
                    "Strings & equals",
                    "Look at how the two values are compared in the condition. What does == compare when both sides "
                            + "are Strings, and which method compares the actual text?",
                    "What is stored in a String variable - the text itself or a reference to it?"
            );
        }

        // Modifying a List.of(...) list
        Matcher listMatcher = HINT_LIST_OF.matcher(normalized);
        while (listMatcher.find()) {
            String variable = listMatcher.group(1);
            Pattern modify = Pattern.compile("\\b" + Pattern.quote(variable)
                    + "\\s*\\.\\s*(?:add|remove|set|clear|addAll|removeAll)\\s*\\(");
            if (modify.matcher(normalized).find()) {
                return new MentorHintResponse(
                        "Collections (List, Set, Map, Queue)",
                        "Look at how the list was created and then changed later. Is the collection returned by "
                                + "that factory method designed to be modified?",
                        "What kind of List does List.of(...) return, and which List type is mutable?"
                );
            }
        }

        // Reusing a stream variable
        Matcher streamMatcher = HINT_STREAM_ASSIGN.matcher(normalized);
        if (streamMatcher.find()) {
            String variable = streamMatcher.group(1);
            Pattern use = Pattern.compile("\\b" + Pattern.quote(variable) + "\\s*\\.");
            if (countMatches(use, normalized) > 1) {
                return new MentorHintResponse(
                        "Streams, lambdas & functional interfaces",
                        "Look at how many times the stream variable is used. A stream is a one-time pipeline - "
                                + "what could you do instead of reusing it?",
                        "How can you create a second stream from the original collection?"
                );
            }
        }

        // double assigned from integer division
        Matcher doubleMatcher = HINT_DOUBLE_DIV.matcher(normalized);
        while (doubleMatcher.find()) {
            String right = doubleMatcher.group(1).strip();
            boolean castingAfter = HINT_CAST_OUTSIDE.matcher(right).matches();
            boolean intDivision = right.contains("/") && !right.contains("(double)")
                    && !right.contains("(float)") && !right.contains(".0") && !right.contains("double");
            if (castingAfter || intDivision) {
                return new MentorHintResponse(
                        "Operators & precedence",
                        "Look at the division and where the cast to double is placed. When both operands are ints, "
                                + "which division happens first?",
                        "Which single operand should be cast to double so that the division itself produces a decimal?"
                );
            }
        }

        // Otherwise give the hint of the most relevant Java topic found in the code.
        List<MentorTopic> matched = findTopics(normalized, 1);
        if (!matched.isEmpty()) {
            return topicHint(matched.get(0));
        }
        return null;
    }

    private MentorHintResponse topicHint(MentorTopic topic) {
        String hint = topic.hint() != null && !topic.hint().isBlank()
                ? topic.hint()
                : "Re-read the definition of " + topic.name() + " and ask which part of the question matches it.";
        String followUp = topic.followUps() == null || topic.followUps().isEmpty()
                ? "Would you like the mentor to explain " + topic.name() + " with an example?"
                : topic.followUps().get(0);
        return new MentorHintResponse(topic.name(), hint, followUp);
    }

    // ---------------------------------------------------------------------
    // 4. Ask the mentor (learning assistant)
    // ---------------------------------------------------------------------

    public MentorAskResponse ask(MentorAskRequest request) {
        String question = request == null || request.question() == null ? "" : request.question().strip();
        String rawCode = request == null || request.code() == null ? "" : request.code();
        String code = truncate(rawCode);
        String lowerQuestion = question.toLowerCase(Locale.ROOT);

        List<MentorTopic> matched = findTopics(question, 1);
        List<String> patterns = code.isBlank() ? List.of() : codeAnalyzer.findSuspiciousPatterns(code);

        if (!matched.isEmpty()) {
            MentorTopic topic = matched.get(0);
            String answer = topic.explanation();
            if (!patterns.isEmpty()) {
                answer = answer + " Looking at the code you pasted, the mentor also noticed: " + patterns.get(0);
            }
            return new MentorAskResponse(topic.name(), true, answer, topic.tip(), topic.example(),
                    topic.followUps());
        }

        // No specific topic matched, but the student asked about code they pasted.
        if (!code.isBlank() && (lowerQuestion.contains("explain") || lowerQuestion.contains("what does")
                || lowerQuestion.contains("review") || lowerQuestion.contains("walk through"))) {
            CodeAnalyzer.Analysis analysis = codeAnalyzer.analyze(code);
            String answer = analysis.summary()
                    + " The Explain code tab shows every line with its own explanation.";
            if (!patterns.isEmpty()) {
                answer = answer + " Something to check in your code: " + patterns.get(0);
            }
            String example = analysis.lines().stream()
                    .filter(line -> line.code() != null && !line.code().isBlank())
                    .findFirst()
                    .map(line -> "Line " + line.lineNumber() + ": " + line.explanation())
                    .orElse("");
            return new MentorAskResponse("Code walkthrough", true, answer,
                    "Paste the snippet into the Explain code section for the complete line-by-line version.",
                    example,
                    List.of("What does the first line do?", "What is a for loop?"));
        }

        return new MentorAskResponse(
                "General study help",
                false,
                "I could not find a matching Java topic for that question yet. Try naming the concept directly - for "
                        + "example: variables, loops, arrays, String, methods, classes, collections, streams, "
                        + "exceptions, recursion, threads, HashMap or lambda. You can also paste code into Explain "
                        + "code for a line-by-line walkthrough, or paste an error message into Explain error.",
                "Short questions like \"what is a for loop?\" or \"why use equals?\" match the mentor's knowledge "
                        + "base best.",
                "Example question: \"What is the difference between == and equals?\"",
                List.of("What is a for loop?", "Why does == not compare Strings correctly?")
        );
    }

    // ---------------------------------------------------------------------
    // Topic matching
    // ---------------------------------------------------------------------

    private List<MentorTopic> findTopics(String text, int limit) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        String lower = text.toLowerCase(Locale.ROOT);
        List<ScoredTopic> scored = new ArrayList<>();
        for (MentorTopic topic : topics) {
            int score = scoreTopic(lower, topic);
            if (score > 0) {
                scored.add(new ScoredTopic(topic, score));
            }
        }
        scored.sort((a, b) -> Integer.compare(b.score, a.score));
        List<MentorTopic> result = new ArrayList<>();
        for (ScoredTopic entry : scored) {
            if (result.size() >= limit) {
                break;
            }
            result.add(entry.topic());
        }
        return result;
    }

    private int scoreTopic(String lowerText, MentorTopic topic) {
        List<String> words = tokenize(lowerText);
        int score = 0;

        String topicName = topic.name() == null ? "" : topic.name().toLowerCase(Locale.ROOT);
        if (!topicName.isEmpty() && lowerText.contains(topicName)) {
            score += 20;
        }
        for (String word : tokenize(topicName)) {
            if (word.length() >= 4 && words.contains(word)) {
                score += 6;
            }
        }

        if (topic.keywords() != null) {
            for (String rawKeyword : topic.keywords()) {
                if (rawKeyword == null) {
                    continue;
                }
                String keyword = rawKeyword.toLowerCase(Locale.ROOT);
                if (keyword.isBlank()) {
                    continue;
                }
                boolean plainWord = keyword.matches("[a-z0-9_]+");
                if (!plainWord) {
                    // Keywords that contain symbols (like "==", "+=", ".equals()") are matched as text.
                    if (lowerText.contains(keyword)) {
                        score += 9;
                    }
                    continue;
                }
                boolean present = words.contains(keyword) || words.contains(keyword + "s")
                        || words.contains(keyword + "es");
                if (!present) {
                    continue;
                }
                if (keyword.length() <= 2) {
                    score += 3;
                } else if (keyword.length() <= 4) {
                    score += 5;
                } else {
                    score += 6;
                }
            }
        }
        return score;
    }

    private static List<String> tokenize(String text) {
        List<String> words = new ArrayList<>();
        Matcher matcher = WORD.matcher(text == null ? "" : text.toLowerCase(Locale.ROOT));
        while (matcher.find()) {
            words.add(matcher.group());
        }
        return words;
    }

    // ---------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------

    private static String truncate(String code) {
        if (code == null) {
            return "";
        }
        if (code.length() <= MAX_CODE_LENGTH) {
            return code;
        }
        return code.substring(0, MAX_CODE_LENGTH) + "\n... (truncated)";
    }

    private static String normalize(String code) {
        return code == null ? "" : code.replace("\r\n", "\n").replace('\r', '\n');
    }

    private static int countMatches(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        int count = 0;
        while (matcher.find()) {
            count++;
        }
        return count;
    }

    private static boolean hasSingleAssignment(String condition) {
        for (int i = 0; i < condition.length(); i++) {
            char c = condition.charAt(i);
            if (c != '=') {
                continue;
            }
            char before = i > 0 ? condition.charAt(i - 1) : ' ';
            char after = i + 1 < condition.length() ? condition.charAt(i + 1) : ' ';
            boolean partOfComparison = before == '=' || before == '!' || before == '<' || before == '>'
                    || after == '=';
            if (!partOfComparison) {
                return true;
            }
        }
        return false;
    }

    private record ScoredTopic(MentorTopic topic, int score) {
    }
}
