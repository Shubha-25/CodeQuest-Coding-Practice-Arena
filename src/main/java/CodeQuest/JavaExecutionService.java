package CodeQuest;

import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Compiles and executes user-submitted Java programs in an isolated temporary
 * directory using the JDK's {@code javac}/{@code java} binaries.
 *
 * <p>Safety measures: source length limit, a keyword blocklist for dangerous APIs,
 * a restricted module set ({@code --limit-modules java.base}), a small heap
 * ({@code -Xmx128m}), a per-run timeout with forced termination, and capped output.
 * Every run measures wall-clock execution time and samples the peak resident
 * memory usage from {@code /proc/<pid>/status} (VmHWM).</p>
 */
@Service
public class JavaExecutionService {

    public static final int MAX_SOURCE_CHARS = 60_000;
    public static final long DEFAULT_TIMEOUT_MS = 5_000;
    public static final int MAX_OUTPUT_CHARS = 16_000;
    public static final long HEAP_LIMIT = 128L * 1024 * 1024;

    private static final Pattern PUBLIC_CLASS = Pattern.compile(
            "\\bpublic\\s+(?:final\\s+|abstract\\s+)?(?:class|record|interface|enum)\\s+([A-Za-z_$][A-Za-z0-9_$]*)");
    private static final Pattern ANY_CLASS = Pattern.compile(
            "\\b(?:class|record|interface|enum)\\s+([A-Za-z_$][A-Za-z0-9_$]*)");

    private static final List<String> BLOCKED_TOKENS = List.of(
            "Runtime.getRuntime", "ProcessBuilder", "System.exit", "System.setOut",
            "System.setIn", "System.setErr", "System.load", "System.console",
            "Class.forName", "java.io", "java.nio.file", "java.net", "java.lang.reflect",
            "MethodHandles", "sun.misc", "jdk.internal", "Unsafe", "Thread",
            "Executor", "Socket", "URL", "Files.", "FileInputStream", "FileOutputStream",
            "FileReader", "FileWriter", "RandomAccessFile", "ScriptEngine", "javax.script",
            "Desktop", "URLClassLoader", "ProcessHandle"
    );

    // ---------------------------------------------------------------------
    // Public API
    // ---------------------------------------------------------------------

    /** Compiles {@code source} and runs it with the given standard input. */
    public ExecutionResult execute(String source, String stdin, long timeoutMs) {
        Compilation compilation = compile(source);
        if (!compilation.ok()) {
            return new ExecutionResult(false, compilation.blocked(), compilation.errors(),
                    "", "", null, false, 0, 0);
        }
        try {
            RunOutcome outcome = runCompiled(compilation.directory(), compilation.className(),
                    stdin, timeoutMs);
            return new ExecutionResult(true, false, List.of(),
                    outcome.stdout(), outcome.stderr(), outcome.exitCode(),
                    outcome.timedOut(), outcome.timeMs(), outcome.memoryKb());
        } finally {
            deleteQuietly(compilation.directory());
        }
    }

    /** Compiles the source without executing it. Caller must delete {@code directory}. */
    public Compilation compile(String source) {
        if (source == null || source.isBlank()) {
            return Compilation.failed(List.of("Source code is required."), false);
        }
        if (source.length() > MAX_SOURCE_CHARS) {
            return Compilation.failed(List.of("Source is too long (limit " + MAX_SOURCE_CHARS + " characters)."), false);
        }

        String cleaned = stripComments(source);
        for (String token : BLOCKED_TOKENS) {
            if (cleaned.contains(token)) {
                return Compilation.failed(List.of(
                        "Blocked: \"" + token + "\" is not allowed in the CodeQuest sandbox. "
                                + "Use standard input/output only (Scanner and System.out)."), true);
            }
        }

        String className = detectClassName(source);
        if (className == null) {
            return Compilation.failed(List.of(
                    "No class found. Define a public class Main with a public static void main(String[] args) method."), false);
        }

        Path directory = null;
        try {
            directory = Files.createTempDirectory("codequest-run-");
            Path sourceFile = directory.resolve(className + ".java");
            Files.writeString(sourceFile, source, StandardCharsets.UTF_8);
            Path classesDir = Files.createDirectories(directory.resolve("classes"));

            Process process = new ProcessBuilder(
                    javacBinary(), "-d", classesDir.toString(), "-encoding", "UTF-8",
                    "-J-Xmx256m", "-proc:none", sourceFile.toString())
                    .redirectErrorStream(true)
                    .directory(directory.toFile())
                    .start();

            String raw = readCapped(process.getInputStream(), 8_000);
            boolean finished = process.waitFor(20, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                deleteQuietly(directory);
                return Compilation.failed(List.of("Compilation timed out."), false);
            }
            if (process.exitValue() != 0) {
                List<String> errors = sanitizeCompilerOutput(raw, sourceFile, className);
                deleteQuietly(directory);
                return Compilation.failed(errors, false);
            }
            return new Compilation(true, false, List.of(), directory, className);
        } catch (IOException exception) {
            deleteQuietly(directory);
            return Compilation.failed(List.of("Java compiler is unavailable in this environment."), false);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            deleteQuietly(directory);
            return Compilation.failed(List.of("Compilation was interrupted."), false);
        }
    }

    // ---------------------------------------------------------------------
    // Execution internals
    // ---------------------------------------------------------------------

    private RunOutcome runCompiled(Path directory, String className, String stdin, long timeoutMs) {
        long budget = timeoutMs > 0 ? Math.min(timeoutMs, 30_000) : DEFAULT_TIMEOUT_MS;
        Path classesDir = directory.resolve("classes");
        long startNanos = System.nanoTime();
        try {
            Process process = new ProcessBuilder(
                    javaBinary(),
                    "-Xmx128m", "-Xss512k", "-XX:+UseSerialGC",
                    "--limit-modules", "java.base",
                    "-cp", classesDir.toString(), className)
                    .directory(directory.toFile())
                    .start();

            ByteArrayOutputStream stdout = new ByteArrayOutputStream();
            ByteArrayOutputStream stderr = new ByteArrayOutputStream();
            Thread outReader = Thread.ofVirtual().start(() -> drain(process.getInputStream(), stdout));
            Thread errReader = Thread.ofVirtual().start(() -> drain(process.getErrorStream(), stderr));

            try (OutputStream os = process.getOutputStream()) {
                if (stdin != null && !stdin.isEmpty()) {
                    os.write(stdin.getBytes(StandardCharsets.UTF_8));
                }
            } catch (IOException ignored) {
                // Process may finish before consuming all input; that is fine.
            }

            long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(budget);
            long peakKb = 0;
            while (process.isAlive() && System.nanoTime() < deadline) {
                long observed = readPeakMemoryKb(process.pid());
                if (observed > peakKb) {
                    peakKb = observed;
                }
                try {
                    Thread.sleep(10);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            boolean timedOut = false;
            if (process.isAlive()) {
                timedOut = true;
                process.destroyForcibly();
            }
            long finalObserved = readPeakMemoryKb(process.pid());
            if (finalObserved > peakKb) {
                peakKb = finalObserved;
            }
            process.waitFor(2, TimeUnit.SECONDS);
            long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
            outReader.join(1000);
            errReader.join(1000);

            Integer exitCode = timedOut ? null : process.exitValue();
            String out = limitOutput(stdout.toString(StandardCharsets.UTF_8));
            String err = limitOutput(stderr.toString(StandardCharsets.UTF_8));
            if (timedOut) {
                err = (err.isBlank() ? "" : err + "\n")
                        + "Time limit exceeded (" + budget + " ms). The program was stopped.";
            }
            return new RunOutcome(out, err, exitCode, timedOut, elapsedMs, peakKb);
        } catch (IOException exception) {
            return new RunOutcome("", "Java runtime is unavailable in this environment.", null, false, 0, 0);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return new RunOutcome("", "Execution was interrupted.", null, false, 0, 0);
        }
    }

    private static void drain(InputStream input, ByteArrayOutputStream sink) {
        byte[] buffer = new byte[4096];
        int total = 0;
        try {
            int read;
            while ((read = input.read(buffer)) != -1) {
                if (total < MAX_OUTPUT_CHARS * 2) {
                    int keep = Math.min(read, MAX_OUTPUT_CHARS * 2 - total);
                    sink.write(buffer, 0, keep);
                    total += keep;
                }
                // Keep draining beyond the cap so the child process never blocks on a full pipe.
            }
        } catch (IOException ignored) {
            // Stream closed when the process was killed; nothing left to read.
        }
    }

    private static String readCapped(InputStream input, int cap) {
        ByteArrayOutputStream sink = new ByteArrayOutputStream();
        drain(input, sink);
        String value = sink.toString(StandardCharsets.UTF_8);
        return value.length() > cap ? value.substring(0, cap) + "\n...[truncated]" : value;
    }

    private static String limitOutput(String value) {
        if (value.length() <= MAX_OUTPUT_CHARS) {
            return value;
        }
        return value.substring(0, MAX_OUTPUT_CHARS) + "\n...[output truncated]";
    }

    /** Reads peak resident set size (VmHWM) in kB from /proc, falling back to VmRSS. */
    private static long readPeakMemoryKb(long pid) {
        if (pid <= 0) {
            return 0;
        }
        Path status = Path.of("/proc", Long.toString(pid), "status");
        try {
            String hwm = null;
            String rss = null;
            for (String line : Files.readAllLines(status, StandardCharsets.UTF_8)) {
                if (line.startsWith("VmHWM:")) {
                    hwm = line;
                } else if (line.startsWith("VmRSS:")) {
                    rss = line;
                }
            }
            return parseKb(hwm != null ? hwm : rss);
        } catch (IOException exception) {
            return 0;
        }
    }

    private static long parseKb(String line) {
        if (line == null) {
            return 0;
        }
        Matcher matcher = Pattern.compile("(\\d+)\\s*kB").matcher(line);
        return matcher.find() ? Long.parseLong(matcher.group(1)) : 0;
    }

    private static List<String> sanitizeCompilerOutput(String raw, Path sourceFile, String className) {
        List<String> errors = new ArrayList<>();
        String sourceName = sourceFile.toString();
        for (String line : raw.split("\\R")) {
            String cleaned = line.replace(sourceName, className + ".java")
                    .replace(sourceFile.getParent().toString() + "/", "")
                    .replace(sourceFile.getParent().toString() + "\\", "")
                    .trim();
            if (cleaned.isEmpty() || cleaned.equals("^")) {
                continue;
            }
            errors.add(cleaned);
            if (errors.size() >= 20) {
                errors.add("...[more compiler messages omitted]");
                break;
            }
        }
        if (errors.isEmpty()) {
            errors.add("Compilation failed.");
        }
        return errors;
    }

    /** Removes comments so a harmless comment does not trigger the blocklist. */
    private static String stripComments(String source) {
        String withoutBlocks = source.replaceAll("(?s)/\\*.*?\\*/", " ");
        return withoutBlocks.replaceAll("(?m)//[^\\r\\n]*", " ");
    }

    static String detectClassName(String source) {
        String cleaned = stripComments(source);
        Matcher publicClass = PUBLIC_CLASS.matcher(cleaned);
        if (publicClass.find()) {
            return publicClass.group(1);
        }
        Matcher anyClass = ANY_CLASS.matcher(cleaned);
        if (anyClass.find()) {
            return anyClass.group(1);
        }
        return null;
    }

    private static String javacBinary() {
        Path candidate = Path.of(System.getProperty("java.home"), "bin", "javac");
        return Files.isExecutable(candidate) ? candidate.toString() : "javac";
    }

    private static String javaBinary() {
        Path candidate = Path.of(System.getProperty("java.home"), "bin", "java");
        return Files.isExecutable(candidate) ? candidate.toString() : "java";
    }

    private static void deleteQuietly(Path directory) {
        if (directory == null || !Files.exists(directory)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(directory)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                    // Best-effort cleanup of the temporary directory.
                }
            });
        } catch (IOException ignored) {
            // Best-effort cleanup of the temporary directory.
        }
    }

    // ---------------------------------------------------------------------
    // Result records
    // ---------------------------------------------------------------------

    public record Compilation(boolean ok, boolean blocked, List<String> errors, Path directory, String className) {
        static Compilation failed(List<String> errors, boolean blocked) {
            return new Compilation(false, blocked, errors, null, null);
        }
    }

    private record RunOutcome(String stdout, String stderr, Integer exitCode,
                              boolean timedOut, long timeMs, long memoryKb) {
    }

    public record ExecutionResult(
            boolean compiled,
            boolean blocked,
            List<String> compileErrors,
            String stdout,
            String stderr,
            Integer exitCode,
            boolean timedOut,
            long timeMs,
            long memoryKb
    ) {
    }
}
