package CodeQuest;

import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A small, dependency-free Java code analyzer used by the AI Coding Mentor.
 *
 * It does NOT compile or execute the code. Instead it reads the code line by line
 * and produces a human-friendly explanation of each line plus a summary of the
 * features the snippet uses. It also detects a few classic bug patterns that are
 * used to give useful hints and error-explanation context.
 */
@Component
public class CodeAnalyzer {

    /** Structure returned by analyze(): summary, per-line explanations, concept tags and normalized code. */
    public record Analysis(
            String summary,
            List<LineExplanation> lines,
            List<String> concepts,
            String normalizedCode
    ) {
    }

    private static final Pattern TYPE_DECL = Pattern.compile(
            "^(?:(?:public|private|protected|abstract|final|static|sealed|non-sealed)\\s+)*"
                    + "(class|interface|enum|record)\\s+(\\w+).*");

    private static final Pattern METHOD_DECL = Pattern.compile(
            "^(?:(?:public|private|protected|static|final|abstract|synchronized|native|default)\\s+)*"
                    + "(?:(.+?)\\s+)?(\\w+)\\s*\\(([^()]*)\\)(?:\\s+throws\\s+[\\w,.\\s]+)?$");

    private static final Pattern ARRAY_DECL = Pattern.compile(
            "^(?:final\\s+)?([A-Za-z_][\\w.]*)\\s*\\[\\s*]\\s*(\\w+)\\s*(?:=\\s*([^;]+))?;$");

    private static final Pattern VAR_DECL = Pattern.compile(
            "^var\\s+(\\w+)\\s*=\\s*([^;]+);$");

    private static final Pattern PRIMITIVE_DECL = Pattern.compile(
            "^(?:final\\s+)?(int|long|double|float|boolean|char|byte|short|String)\\s+(\\w+)\\s*(?:=\\s*([^;]+))?;$");

    private static final Pattern OBJECT_DECL = Pattern.compile(
            "^(?:final\\s+)?([A-Z][\\w.]*(?:<[^;=]+>)?(?:\\[\\s*])?)\\s+(\\w+)\\s*(?:=\\s*([^;]+))?;$");

    private static final Pattern UPDATE_STMT = Pattern.compile(
            "^([\\w.\\[\\]]+)\\s*(\\+\\+|--|\\+=|-=|\\*=|/=|%=)\\s*([^;]*);$");

    private static final Pattern ASSIGN_STMT = Pattern.compile(
            "^([\\w.]+(?:\\[[^\\]]+])?)\\s*=(?!=)\\s*([^;]+);$");

    private static final Pattern METHOD_CALL_STMT = Pattern.compile(
            "^([\\w.$]+)\\.(\\w+)\\s*\\((.*)\\);$");

    private static final Pattern SIMPLE_CALL_STMT = Pattern.compile(
            "^(\\w+)\\s*\\((.*)\\);$");

    private static final Pattern METHOD_FOR_RECURSION = Pattern.compile(
            "^\\s*(?:(?:public|private|protected|static|final|synchronized|abstract|native)\\s+)*"
                    + "[A-Za-z_][\\w<>\\[\\],.?]*\\s+(\\w+)\\s*\\([^()]*\\)\\s*(?:throws\\s+[\\w,.\\s]+)?\\{",
            Pattern.MULTILINE);

    private static final Pattern ARRAY_USAGE = Pattern.compile("\\b\\w+\\s*\\[\\s*]\\s*\\w+");
    private static final Pattern COLLECTION_TOKEN = Pattern.compile(
            "\\b(List|Set|Map|Queue|Deque|Collection|ArrayList|LinkedList|HashSet|LinkedHashSet|TreeSet|"
                    + "HashMap|TreeMap|LinkedHashMap|Vector|Stack|PriorityQueue)\\b");
    private static final Pattern STREAM_USAGE = Pattern.compile("\\.stream\\s*\\(|\\bStream\\s*<");
    private static final Pattern STRING_LITERAL = Pattern.compile("\"");
    private static final Pattern EXCEPTION_USAGE = Pattern.compile("\\b(try|catch|throw|throws|finally)\\b");
    private static final Pattern CONCURRENCY_USAGE = Pattern.compile(
            "\\b(Thread|Runnable|ExecutorService|Executors|synchronized|AtomicInteger|AtomicLong|volatile|"
                    + "ReentrantLock|Callable|CompletableFuture)\\b");

    private static final Pattern S_ARRAY_BOUND = Pattern.compile(
            "<=\\s*[\\w.\\[\\]]+\\s*\\.\\s*length\\s*(?!-)");
    private static final Pattern S_IF_CONDITION = Pattern.compile("\\bif\\s*\\(([^)]*)\\)");
    private static final Pattern S_STRING_EQUALITY = Pattern.compile(
            "(?:\\b\\w+\\s*==\\s*\"|\"\\s*==\\s*\\w+)");
    private static final Pattern S_DOUBLE_DIVISION = Pattern.compile(
            "\\bdouble\\s+\\w+\\s*=\\s*([^;]+);");
    private static final Pattern S_DOUBLE_AFTER_DIV = Pattern.compile(
            "^\\(\\s*double\\s*\\)\\s*\\([^)]*/[^)]*\\)$");
    private static final Pattern S_LIST_OF = Pattern.compile("(\\w+)\\s*=\\s*List\\.of\\s*\\(");
    private static final Pattern S_STREAM_ASSIGN = Pattern.compile(
            "(\\w+)\\s*=\\s*\\w+\\.stream\\s*\\(\\s*\\)");
    private static final Pattern S_DECL_NO_SEMI = Pattern.compile(
            "^(?:(?:final|static|private|public|protected)\\s+)*"
                    + "(?:int|double|boolean|char|long|float|byte|short|String)\\s+\\w+\\s*=\\s*[^;{}]+$");

    private static final Set<String> MODIFIERS = Set.of(
            "public", "private", "protected", "static", "final", "abstract", "synchronized", "native", "default");

    private static final Set<String> CONTROL_WORDS = Set.of(
            "if", "for", "while", "switch", "catch", "synchronized", "do", "try", "else");

    private static final Set<String> STREAM_TERMINAL = Set.of(
            "collect", "count", "reduce", "forEach", "findFirst", "findAny", "anyMatch", "allMatch",
            "noneMatch", "toList", "sum", "min", "max");

    // ---------------------------------------------------------------------
    // Public API
    // ---------------------------------------------------------------------

    /**
     * Explains a Java snippet line by line.
     */
    public Analysis analyze(String code) {
        String normalized = code == null ? "" : code.replace("\r\n", "\n").replace('\r', '\n');
        String[] rawLines = normalized.split("\n", -1);
        int lineCount = rawLines.length;
        while (lineCount > 1 && rawLines[lineCount - 1].isBlank()) {
            lineCount--;
        }

        Facts facts = new Facts();
        detectCodeWideFeatures(normalized, facts);

        List<LineExplanation> explanations = new ArrayList<>();
        for (int i = 0; i < lineCount; i++) {
            String raw = rawLines[i];
            explanations.add(new LineExplanation(i + 1, raw, explainLine(raw, facts)));
        }

        String summary = buildSummary(facts, lineCount);
        List<String> concepts = buildConcepts(facts);
        return new Analysis(summary, explanations, concepts, normalized);
    }

    /**
     * Detects classic student bug patterns in a snippet and explains each in plain language.
     * Used to add code context to error explanations and for debugging hints.
     */
    public List<String> findSuspiciousPatterns(String code) {
        List<String> patterns = new ArrayList<>();
        String normalized = code == null ? "" : code.replace("\r\n", "\n").replace('\r', '\n');

        // 1. Loop condition using <= with .length (off-by-one)
        if (S_ARRAY_BOUND.matcher(normalized).find()) {
            patterns.add("A loop or index compares with <= and .length. Arrays are zero-indexed, so the last valid "
                    + "index is length - 1; using <= can visit one element past the end and throw "
                    + "ArrayIndexOutOfBoundsException. Use < with .length (or <= with length - 1).");
        }

        // 2. Assignment (=) inside an if condition
        Matcher ifMatcher = S_IF_CONDITION.matcher(normalized);
        while (ifMatcher.find()) {
            if (hasSingleAssignment(ifMatcher.group(1))) {
                patterns.add("An if condition uses a single = (assignment) where == (comparison) is usually "
                        + "intended. In Java `if (x = 5)` is rejected for ints; write == to compare values.");
                break;
            }
        }

        // 3. String compared with ==
        if (S_STRING_EQUALITY.matcher(normalized).find()) {
            patterns.add("A String is compared with ==, which checks whether two references point to the same "
                    + "object. Use .equals(...) (or .equalsIgnoreCase) to compare the text itself.");
        }

        // 4. double assigned from int division
        Matcher doubleMatcher = S_DOUBLE_DIVISION.matcher(normalized);
        while (doubleMatcher.find()) {
            String right = doubleMatcher.group(1).strip();
            if (S_DOUBLE_AFTER_DIV.matcher(right).matches()) {
                patterns.add("The division is cast to double only after it runs: (double) (a / b) still divides as "
                        + "ints first. Cast one operand instead, e.g. (double) a / b.");
                break;
            }
            if (right.contains("/") && !right.contains("(double)") && !right.contains("(float)")
                    && !right.contains(".0") && !right.matches(".*\\bdouble\\b.*")) {
                patterns.add("A double is assigned from an integer division like `" + right + "` - both operands are "
                        + "ints, so the decimals are lost before the value reaches the double. Cast one operand to "
                        + "double first, e.g. (double) a / b.");
                break;
            }
        }

        // 5. Modifying a List.of(...) collection
        Matcher listOfMatcher = S_LIST_OF.matcher(normalized);
        while (listOfMatcher.find()) {
            String variable = listOfMatcher.group(1);
            Pattern modify = Pattern.compile("\\b" + Pattern.quote(variable)
                    + "\\s*\\.\\s*(?:add|remove|set|clear|addAll|removeAll|replaceAll|sort)\\s*\\(");
            if (modify.matcher(normalized).find()) {
                patterns.add("`" + variable + "` is created with List.of(...), which is unmodifiable - calls like "
                        + "add() or remove() throw UnsupportedOperationException. Wrap it first: new ArrayList<>("
                        + variable + ").");
                break;
            }
        }

        // 6. Reusing the same Stream variable
        Matcher streamMatcher = S_STREAM_ASSIGN.matcher(normalized);
        if (streamMatcher.find()) {
            String variable = streamMatcher.group(1);
            Pattern use = Pattern.compile("\\b" + Pattern.quote(variable) + "\\s*\\.");
            Matcher useMatcher = use.matcher(normalized);
            int uses = 0;
            while (useMatcher.find()) {
                uses++;
            }
            if (uses > 1) {
                patterns.add("The stream variable `" + variable + "` is used more than once. A Stream can be "
                        + "consumed only once; start a fresh stream with .stream() for the second operation, or "
                        + "store the first result in a variable.");
            }
        }

        // 7. Missing semicolon on a simple declaration
        String[] lines = normalized.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = stripLineComment(lines[i].strip());
            if (line.isEmpty() || line.startsWith("//")) {
                continue;
            }
            if (S_DECL_NO_SEMI.matcher(line).matches() && !endsWithContinuation(line)) {
                patterns.add("Line " + (i + 1) + " looks like it is missing a semicolon at the end: `" + line + "`.");
                break;
            }
        }

        return patterns;
    }

    // ---------------------------------------------------------------------
    // Code-wide feature detection
    // ---------------------------------------------------------------------

    private void detectCodeWideFeatures(String code, Facts facts) {
        if (ARRAY_USAGE.matcher(code).find()) {
            facts.usesArrays = true;
        }
        if (COLLECTION_TOKEN.matcher(code).find()) {
            facts.usesCollections = true;
        }
        if (STREAM_USAGE.matcher(code).find()) {
            facts.usesStreams = true;
        }
        if (STRING_LITERAL.matcher(code).find()) {
            facts.usesStrings = true;
        }
        if (EXCEPTION_USAGE.matcher(code).find()) {
            facts.usesExceptions = true;
        }
        if (CONCURRENCY_USAGE.matcher(code).find()) {
            facts.usesConcurrency = true;
        }
        Matcher recursionMatcher = METHOD_FOR_RECURSION.matcher(code);
        while (recursionMatcher.find()) {
            String name = recursionMatcher.group(1);
            if (name.equals("main")) {
                continue;
            }
            Pattern call = Pattern.compile("\\b" + Pattern.quote(name) + "\\s*\\(");
            Matcher callMatcher = call.matcher(code);
            int count = 0;
            while (callMatcher.find()) {
                count++;
            }
            if (count >= 2) {
                facts.usesRecursion = true;
                break;
            }
        }
    }

    // ---------------------------------------------------------------------
    // Line explanation
    // ---------------------------------------------------------------------

    private String explainLine(String rawLine, Facts facts) {
        String trimmed = rawLine.strip();
        if (trimmed.isEmpty()) {
            return "Blank line - separates parts of the code for readability.";
        }
        if (trimmed.startsWith("//")) {
            return "Comment: ignored by the compiler; it explains the code to the reader.";
        }
        if (trimmed.startsWith("/*") || trimmed.startsWith("*") || trimmed.startsWith("*/")) {
            return "Part of a block comment (/* ... */) - ignored by the compiler.";
        }

        String code = stripLineComment(trimmed);
        if (code.isEmpty()) {
            return "Comment: ignored by the compiler; it explains the code to the reader.";
        }

        // ---- Lines that start with a closing brace (may continue with else/catch/finally) ----
        if (code.startsWith("}")) {
            if (code.startsWith("} else if")) {
                pop(facts);
                String cond = conditionOf(code);
                facts.decisionCount++;
                push(facts, "else-if block");
                return "Checks another condition: `" + cond + "` - this block runs only when all earlier conditions "
                        + "were false and this condition is true.";
            }
            if (code.startsWith("} else")) {
                pop(facts);
                push(facts, "else block");
                return "Otherwise - runs when all earlier if conditions were false.";
            }
            if (code.startsWith("} catch")) {
                pop(facts);
                facts.usesExceptions = true;
                push(facts, "catch block");
                return "Catches matching exceptions so the program can handle the error instead of crashing.";
            }
            if (code.startsWith("} finally")) {
                pop(facts);
                facts.usesExceptions = true;
                push(facts, "finally block");
                return "Always runs after the try/catch - normally used for cleanup.";
            }
            if (code.startsWith("} while")) {
                pop(facts);
                String cond = conditionOf(code);
                return "Ends the do-while loop: the block repeats while `" + cond + "` is true.";
            }
            if (code.equals("}")) {
                if (!facts.blockStack.isEmpty()) {
                    return "Closes the " + facts.blockStack.pop() + " opened earlier.";
                }
                return "Closes the current code block.";
            }
            return "Closes the current code block.";
        }

        String word = firstWord(code);

        // ---- Control flow keywords ----
        if (word.equals("if")) {
            String cond = conditionOf(code);
            facts.decisionCount++;
            push(facts, "if block");
            return "Checks the condition `" + cond + "`; the next block runs only when the condition is true.";
        }
        if (word.equals("else")) {
            if (code.startsWith("else if")) {
                String cond = conditionOf(code);
                facts.decisionCount++;
                push(facts, "else-if block");
                return "Checks another condition (`" + cond + "`) only when the earlier conditions were false.";
            }
            push(facts, "else block");
            return "Otherwise - the next block runs when the earlier condition(s) were false.";
        }
        if (word.equals("for")) {
            String inner = conditionOf(code);
            facts.loopCount++;
            push(facts, "for loop");
            if (!inner.contains(";") && inner.contains(":")) {
                int colon = inner.indexOf(':');
                String item = inner.substring(0, colon).strip();
                String source = inner.substring(colon + 1).strip();
                return "Starts an enhanced for loop (for-each): visits each element of `" + source
                        + "`, storing it in `" + item + "` one at a time.";
            }
            String[] parts = inner.split(";", -1);
            if (parts.length == 3) {
                String init = parts[0].isBlank() ? "no initial setup" : "`" + parts[0].strip() + "`";
                String cond = parts[1].isBlank() ? "always true" : "`" + parts[1].strip() + "`";
                String update = parts[2].isBlank() ? "no update step" : "`" + parts[2].strip() + "`";
                return "Starts a for loop: setup " + init + ", repeats while " + cond + " is true, then runs "
                        + update + " after each pass.";
            }
            return "Starts a for loop that repeats its block.";
        }
        if (word.equals("while")) {
            String cond = conditionOf(code);
            facts.loopCount++;
            push(facts, "while loop");
            return "Starts a while loop: repeats the block as long as `" + cond + "` is true (checked before each pass).";
        }
        if (word.equals("do")) {
            facts.loopCount++;
            push(facts, "do-while loop");
            return "Starts a do-while loop: runs the block once, then repeats while the condition on its closing "
                    + "line is true.";
        }
        if (word.equals("switch")) {
            String expr = conditionOf(code);
            facts.decisionCount++;
            push(facts, "switch block");
            return "Starts a switch statement on `" + expr + "`: execution jumps to the matching case value.";
        }
        if (word.equals("case")) {
            String rest = code.substring(4).strip();
            int cut = indexOfAny(rest, ':', '-');
            String value = cut > 0 ? rest.substring(0, cut).strip() : rest;
            return "A case branch for value `" + value + "` - this code runs when the switch value matches it "
                    + "(use break to stop fall-through).";
        }
        if (word.equals("default")) {
            return "The default branch of a switch - runs when no case value matches.";
        }
        if (word.equals("try")) {
            facts.usesExceptions = true;
            push(facts, "try block");
            return "Starts a try block - exceptions thrown inside it are passed to the matching catch block.";
        }
        if (word.equals("catch")) {
            facts.usesExceptions = true;
            push(facts, "catch block");
            String header = conditionOf(code);
            return "Catches exceptions declared in `(" + header + ")` so the program can handle the error safely.";
        }
        if (word.equals("finally")) {
            facts.usesExceptions = true;
            push(facts, "finally block");
            return "A finally block - its code always runs after the try/catch, whether or not an exception happened.";
        }
        if (word.equals("synchronized")) {
            facts.usesConcurrency = true;
            push(facts, "synchronized block");
            return "Acquires the lock of `" + conditionOf(code)
                    + "` so only one thread can run this block at a time.";
        }
        if (word.equals("return")) {
            String rest = code.substring("return".length()).strip();
            if (rest.equals(";")) {
                return "Ends the method immediately and returns no value (void method).";
            }
            String expr = rest.endsWith(";") ? rest.substring(0, rest.length() - 1).strip() : rest;
            return "Sends the value of `" + expr + "` back to the caller and ends the method.";
        }
        if (word.equals("throw")) {
            facts.usesExceptions = true;
            String expr = code.substring("throw".length()).strip();
            if (expr.endsWith(";")) {
                expr = expr.substring(0, expr.length() - 1).strip();
            }
            return "Throws an exception (`" + expr + "`) to signal an error to the caller or a catch block.";
        }
        if (word.equals("break")) {
            return "Exits the nearest loop or switch immediately.";
        }
        if (word.equals("continue")) {
            return "Skips the rest of the current loop pass and jumps to the next iteration.";
        }
        if (word.equals("assert")) {
            return "Checks a condition in debug/testing mode and fails if it is false.";
        }

        // ---- Console output ----
        if (code.startsWith("System.out.println(")) {
            facts.printCount++;
            return "Prints `" + argumentOf(code) + "` to the console, then moves to a new line.";
        }
        if (code.startsWith("System.out.print(")) {
            facts.printCount++;
            return "Prints `" + argumentOf(code) + "` to the console without a new line.";
        }
        if (code.startsWith("System.out.printf(")) {
            facts.printCount++;
            return "Prints formatted text to the console using `" + argumentOf(code) + "` as the format string.";
        }
        if (code.startsWith("System.err.")) {
            return "Prints an error message to the console error stream (System.err).";
        }

        // ---- Package / imports ----
        if (code.startsWith("package ")) {
            String name = code.substring("package ".length()).replace(";", "").strip();
            return "Declares `" + name + "` as the package (namespace) that this class belongs to.";
        }
        if (code.startsWith("import ")) {
            String path = code.substring("import ".length()).replace(";", "").strip();
            if (path.endsWith(".*")) {
                return "Imports every class from `" + path.substring(0, path.length() - 2)
                        + "` so they can be used by their short names.";
            }
            return "Imports the class `" + path + "` so the code can use it by its short name.";
        }

        // ---- Type declarations ----
        Matcher typeMatcher = TYPE_DECL.matcher(code);
        if (typeMatcher.matches() && code.endsWith("{")) {
            String kind = typeMatcher.group(1);
            String name = typeMatcher.group(2);
            facts.typeKind = kind;
            facts.className = name;
            push(facts, kind + " `" + name + "`");
            if (kind.equals("record")) {
                return "Declares the record `" + name + "` - a compact class whose constructor and accessors are "
                        + "generated from the components in its header.";
            }
            if (kind.equals("interface")) {
                return "Declares the interface `" + name + "` - a contract that implementing classes must follow.";
            }
            if (kind.equals("enum")) {
                return "Declares the enum `" + name + "` - a fixed list of named constants.";
            }
            return "Declares the class `" + name + "` - a blueprint that groups data (fields) and behavior (methods) "
                    + "for creating objects.";
        }

        // ---- Main method ----
        if (code.contains("static void main(") && code.endsWith("{")) {
            facts.hasMain = true;
            push(facts, "main method");
            return "Declares the main method - `public static void main(String[] args)` is the entry point where the "
                    + "JVM starts running the program.";
        }

        // ---- Method / constructor declarations ----
        if (code.endsWith("{") && code.contains("(")) {
            String header = code.substring(0, code.length() - 1).strip();
            if (header.endsWith(")")) {
                Matcher methodMatcher = METHOD_DECL.matcher(header);
                if (methodMatcher.matches()) {
                    String modifiersAndType = methodMatcher.group(1) == null ? "" : methodMatcher.group(1).strip();
                    String name = methodMatcher.group(2);
                    String params = methodMatcher.group(3).strip();
                    String returnType = stripModifiers(modifiersAndType);
                    if (returnType.isEmpty() && facts.className != null && name.equals(facts.className)) {
                        push(facts, "constructor `" + name + "`");
                        String paramText = params.isEmpty() ? "no parameters" : "parameters `" + params + "`";
                        return "Declares the constructor `" + name + "` with " + paramText
                                + " - it initializes each new object created with new " + name + "(...).";
                    }
                    if (!returnType.isEmpty() && !returnType.equals("new")) {
                        facts.helperMethodCount++;
                        push(facts, "method `" + name + "`");
                        String paramText = params.isEmpty() ? "no parameters" : "parameters `" + params + "`";
                        String returnText = returnType.equals("void")
                                ? "returns no value"
                                : "returns a value of type `" + returnType + "`";
                        return "Declares the method `" + name + "` with " + paramText + "; it " + returnText + ".";
                    }
                }
            }
        }

        // ---- Static initializer ----
        if (code.startsWith("static") && code.endsWith("{")) {
            push(facts, "static initializer block");
            return "A static initializer block - it runs once when the class is first loaded.";
        }

        // ---- Declarations (after removing leading access modifiers such as private/static) ----
        String declCode = stripLeadingModifiers(code);

        Matcher arrayMatcher = ARRAY_DECL.matcher(declCode);
        if (arrayMatcher.matches()) {
            String type = arrayMatcher.group(1);
            String name = arrayMatcher.group(2);
            String init = arrayMatcher.group(3);
            facts.usesArrays = true;
            facts.variableCount++;
            if (init == null) {
                return "Declares the array `" + name + "` of type `" + type + "[]` (no values assigned yet).";
            }
            return "Declares the array `" + name + "` of type `" + type + "[]` and initializes it with `"
                    + init.strip() + "`.";
        }

        Matcher varMatcher = VAR_DECL.matcher(declCode);
        if (varMatcher.matches()) {
            facts.variableCount++;
            return "Uses local type inference: `var " + varMatcher.group(1)
                    + "` takes its type from the value `" + varMatcher.group(2).strip() + "`.";
        }

        Matcher primitiveMatcher = PRIMITIVE_DECL.matcher(declCode);
        if (primitiveMatcher.matches()) {
            String type = primitiveMatcher.group(1);
            String name = primitiveMatcher.group(2);
            String init = primitiveMatcher.group(3);
            facts.variableCount++;
            if (type.equals("String")) {
                facts.usesStrings = true;
            }
            if (init == null) {
                return "Declares a `" + type + "` variable named `" + name + "` (no value assigned yet).";
            }
            return "Declares a `" + type + "` variable named `" + name + "` and assigns it the value `"
                    + init.strip() + "`.";
        }

        Matcher objectMatcher = OBJECT_DECL.matcher(declCode);
        if (objectMatcher.matches()) {
            String type = objectMatcher.group(1);
            String name = objectMatcher.group(2);
            String init = objectMatcher.group(3);
            facts.variableCount++;
            if (type.contains("String")) {
                facts.usesStrings = true;
            }
            if (type.contains("Stream") || (init != null && (init.contains(".stream(")
                    || init.contains("Collectors.") || init.contains("Stream.")))) {
                facts.usesStreams = true;
            }
            if (type.contains("List") || type.contains("Set") || type.contains("Map") || type.contains("Queue")
                    || type.contains("Deque") || type.contains("Collection")
                    || (init != null && (init.contains("ArrayList") || init.contains("HashSet")
                    || init.contains("HashMap") || init.contains("TreeMap") || init.contains("TreeSet")
                    || init.contains("LinkedList") || init.contains("List.of") || init.contains("Set.of")
                    || init.contains("Map.of")))) {
                facts.usesCollections = true;
            }
            if (init != null && init.strip().startsWith("new ")) {
                facts.usesObjects = true;
            }
            if (init == null) {
                return "Declares the variable `" + name + "` of type `" + type + "` (no value assigned yet).";
            }
            if (init.strip().startsWith("new ")) {
                return "Creates a new `" + type + "` object with `" + init.strip() + "` and stores it in `" + name + "`.";
            }
            return "Declares `" + name + "` of type `" + type + "` and initializes it with `" + init.strip() + "`.";
        }

        // ---- Updates and assignments ----
        Matcher updateMatcher = UPDATE_STMT.matcher(declCode);
        if (updateMatcher.matches()) {
            String target = updateMatcher.group(1);
            String op = updateMatcher.group(2);
            String rest = updateMatcher.group(3) == null ? "" : updateMatcher.group(3).strip();
            if (op.equals("++")) {
                return "Increments `" + target + "` by 1.";
            }
            if (op.equals("--")) {
                return "Decrements `" + target + "` by 1.";
            }
            return "Updates `" + target + "` using `" + op + "` with `" + rest + "` (same as "
                    + target + " = " + target + " " + op.substring(0, op.length() - 1) + " " + rest + ").";
        }

        Matcher assignMatcher = ASSIGN_STMT.matcher(declCode);
        if (assignMatcher.matches()) {
            String target = assignMatcher.group(1);
            String value = assignMatcher.group(2).strip();
            if (value.startsWith("new ")) {
                facts.usesObjects = true;
                return "Creates a new object with `" + value + "` and assigns it to `" + target + "`.";
            }
            if (target.contains(".") || target.contains("[")) {
                return "Changes the value stored in `" + target + "` to `" + value + "`.";
            }
            return "Assigns the value `" + value + "` to the variable `" + target + "`.";
        }

        // ---- Stream pipeline continuation lines (start with a dot, e.g. .filter(...), .collect(...)) ----
        if (code.startsWith(".")) {
            String afterDot = code.substring(1).strip();
            String methodName = firstWord(afterDot);
            if (STREAM_TERMINAL.contains(methodName)) {
                return "Runs the terminal stream operation `" + methodName + "` - this executes the whole pipeline "
                        + "and consumes the stream.";
            }
            return "Adds the intermediate stream operation `" + methodName + "` to the pipeline. Intermediate "
                    + "operations are lazy: they run only when a terminal operation like collect() or count() is "
                    + "called.";
        }

        // ---- Method call statements ----
        Matcher callMatcher = METHOD_CALL_STMT.matcher(declCode);
        if (callMatcher.matches() && !declCode.startsWith(".")) {
            String receiver = callMatcher.group(1);
            String methodName = callMatcher.group(2);
            String args = callMatcher.group(3).strip();
            if (methodName.equals("println") || methodName.equals("print")) {
                return "Prints `" + args + "` to the console.";
            }
            String extra;
            if (args.contains("->")) {
                extra = " The `->` part is a lambda expression - a small function passed as a value.";
            } else if (args.isEmpty()) {
                extra = "";
            } else {
                extra = " The arguments are `" + args + "`.";
            }
            return "Calls the method `" + methodName + "` on `" + receiver + "`." + extra;
        }

        Matcher simpleCallMatcher = SIMPLE_CALL_STMT.matcher(declCode);
        if (simpleCallMatcher.matches()) {
            String methodName = simpleCallMatcher.group(1);
            String args = simpleCallMatcher.group(2).strip();
            String argsText = args.isEmpty() ? "with no arguments" : "with arguments `" + args + "`";
            return "Calls the method `" + methodName + "` " + argsText + ".";
        }

        // ---- Additional braces like "} else" handled above; here generic block openers and fallback ----
        if (code.endsWith("{")) {
            if (!word.isEmpty()) {
                push(facts, word + " block");
            }
            return "Opens the code block that follows the `{` on this line.";
        }

        if (code.contains(".stream(") && (code.contains(".filter(") || code.contains(".map(")
                || code.contains(".collect(") || code.contains(".count("))) {
            facts.usesStreams = true;
            return "A one-line stream pipeline: creates a stream from the collection and applies the steps in order. "
                    + "collect(...) or count() is the terminal operation that actually executes the pipeline.";
        }

        if (code.endsWith(";")) {
            return "A Java statement - it performs the action written in `" + code + "`.";
        }
        return "Part of the surrounding declaration or expression (for example a continuation of a method call).";
    }

    // ---------------------------------------------------------------------
    // Summary / concepts
    // ---------------------------------------------------------------------

    private String buildSummary(Facts facts, int lineCount) {
        List<String> sentences = new ArrayList<>();
        if (facts.className != null) {
            String kind = facts.typeKind == null ? "class" : facts.typeKind;
            sentences.add("The program defines " + kind + " `" + facts.className + "`.");
        }
        if (facts.hasMain) {
            sentences.add("Execution starts in the `main` method.");
        }
        if (facts.helperMethodCount > 0) {
            sentences.add("It defines " + facts.helperMethodCount + " helper method(s).");
        }
        if (facts.variableCount > 0) {
            sentences.add("It declares " + facts.variableCount + " variable(s).");
        }
        if (facts.loopCount > 0) {
            sentences.add("It repeats work with " + facts.loopCount + " loop(s).");
        }
        if (facts.decisionCount > 0) {
            sentences.add("It makes " + facts.decisionCount + " decision(s) with if/else or switch.");
        }
        if (facts.usesArrays) {
            sentences.add("It stores values in arrays.");
        }
        if (facts.usesStrings) {
            sentences.add("It works with String values.");
        }
        if (facts.usesCollections) {
            sentences.add("It stores data in Java collections such as List, Set or Map.");
        }
        if (facts.usesObjects) {
            sentences.add("It creates objects from classes.");
        }
        if (facts.usesStreams) {
            sentences.add("It processes data with the Stream API.");
        }
        if (facts.usesExceptions) {
            sentences.add("It handles errors with try/catch or throw.");
        }
        if (facts.usesConcurrency) {
            sentences.add("It uses concurrency features such as threads or synchronized blocks.");
        }
        if (facts.usesRecursion) {
            sentences.add("It uses recursion (a method that calls itself).");
        }
        if (facts.printCount > 0) {
            sentences.add("It prints results to the console.");
        }
        if (sentences.isEmpty()) {
            sentences.add("This snippet contains " + lineCount + " line(s) of Java code.");
        }
        return String.join(" ", sentences);
    }

    private List<String> buildConcepts(Facts facts) {
        List<String> concepts = new ArrayList<>();
        if (facts.usesArrays) {
            concepts.add("Arrays");
        }
        if (facts.usesStrings) {
            concepts.add("Strings & equals");
        }
        if (facts.hasMain || facts.helperMethodCount > 0) {
            concepts.add("Methods & parameters");
        }
        if (facts.className != null || facts.usesObjects) {
            concepts.add("Classes, objects & constructors");
        }
        if (facts.loopCount > 0) {
            concepts.add("Loops");
        }
        if (facts.decisionCount > 0) {
            concepts.add("Conditionals (if / switch)");
        }
        if (facts.usesCollections) {
            concepts.add("Collections (List, Set, Map, Queue)");
        }
        if (facts.usesStreams) {
            concepts.add("Streams, lambdas & functional interfaces");
        }
        if (facts.usesExceptions) {
            concepts.add("Exceptions");
        }
        if (facts.usesConcurrency) {
            concepts.add("Concurrency & threads");
        }
        if (facts.usesRecursion) {
            concepts.add("Recursion");
        }
        if (facts.variableCount > 0) {
            concepts.add("Variables & data types");
        }
        if (facts.printCount > 0) {
            concepts.add("Console output & input");
        }
        if (concepts.isEmpty()) {
            concepts.add("JVM, compilation & Java basics");
        }
        return concepts;
    }

    // ---------------------------------------------------------------------
    // Small helpers
    // ---------------------------------------------------------------------

    private static final class Facts {
        String className;
        String typeKind;
        boolean hasMain;
        int variableCount;
        int helperMethodCount;
        int loopCount;
        int decisionCount;
        int printCount;
        boolean usesArrays;
        boolean usesStrings;
        boolean usesObjects;
        boolean usesCollections;
        boolean usesStreams;
        boolean usesExceptions;
        boolean usesConcurrency;
        boolean usesRecursion;
        final Deque<String> blockStack = new ArrayDeque<>();
    }

    private static void push(Facts facts, String block) {
        facts.blockStack.push(block);
    }

    private static void pop(Facts facts) {
        if (!facts.blockStack.isEmpty()) {
            facts.blockStack.pop();
        }
    }

    /** Removes a // line comment while respecting string and char literals. */
    private static String stripLineComment(String line) {
        boolean inString = false;
        boolean inChar = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\\' && (inString || inChar)) {
                i++;
                continue;
            }
            if (c == '"' && !inChar) {
                inString = !inString;
            } else if (c == '\'' && !inString) {
                inChar = !inChar;
            } else if (!inString && !inChar && c == '/' && i + 1 < line.length()
                    && line.charAt(i + 1) == '/') {
                return line.substring(0, i).strip();
            }
        }
        return line.strip();
    }

    private static String firstWord(String code) {
        int i = 0;
        while (i < code.length() && Character.isJavaIdentifierPart(code.charAt(i))) {
            i++;
        }
        return code.substring(0, i);
    }

    private static String conditionOf(String code) {
        int open = code.indexOf('(');
        int close = code.lastIndexOf(')');
        if (open >= 0 && close > open) {
            return code.substring(open + 1, close).strip();
        }
        return "the condition";
    }

    private static String argumentOf(String call) {
        int open = call.indexOf('(');
        int close = call.lastIndexOf(')');
        if (open >= 0 && close > open) {
            return call.substring(open + 1, close).strip();
        }
        return call;
    }

    private static String stripModifiers(String text) {
        String result = text.strip();
        boolean changed = true;
        while (changed) {
            changed = false;
            for (String modifier : MODIFIERS) {
                if (result.startsWith(modifier + " ")) {
                    result = result.substring(modifier.length() + 1).strip();
                    changed = true;
                }
            }
        }
        return result;
    }

    private static String stripLeadingModifiers(String code) {
        // Reuse stripModifiers but keep the statement that follows (including its semicolon).
        String result = code.strip();
        boolean changed = true;
        while (changed) {
            changed = false;
            for (String modifier : MODIFIERS) {
                if (result.startsWith(modifier + " ")) {
                    result = result.substring(modifier.length() + 1).strip();
                    changed = true;
                }
            }
        }
        return result;
    }

    private static int indexOfAny(String text, char a, char b) {
        int first = text.indexOf(a);
        int second = text.indexOf(b);
        if (first < 0) {
            return second;
        }
        if (second < 0) {
            return first;
        }
        return Math.min(first, second);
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

    private static boolean endsWithContinuation(String line) {
        char last = line.charAt(line.length() - 1);
        return last == '+' || last == '-' || last == '*' || last == '/' || last == ',' || last == '.'
                || last == '(' || last == '=' || last == '&' || last == '|' || last == '?' || last == ':';
    }
}
