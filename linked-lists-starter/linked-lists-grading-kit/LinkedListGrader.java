import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Random;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * Automated grader for the Linked Lists assignment: 80 checks worth 1 point each
 * (Part A, SinglyLinkedList: 40; Part B, DoublyLinkedList: 40).
 *
 * <p>Put this file in a folder with a student's SinglyLinkedList.java and DoublyLinkedList.java, then:
 * <pre>
 *   javac *.java
 *   java LinkedListGrader                  every check, with PASS/FAIL lines
 *   java LinkedListGrader -q               only failures, warnings and the summary
 *   java LinkedListGrader A7 B10.2         only checks whose ids start with A7 or B10.2
 *   java -Dtimeout=6000 LinkedListGrader   per-check time limit in ms (default 3000)
 * </pre>
 *
 * <p>Every check builds its input lists directly from the provided Node class (through
 * reflection), so it exercises only the method under test: a bug in one method does not
 * cascade into the checks for other methods. Checks run in a separate JVM. When a check
 * exceeds the time limit (an infinite loop, a cycle, or an algorithm slower than required),
 * that JVM is killed and grading resumes in a fresh one, so a hung check cannot slow down or
 * break the checks after it.
 */
public class LinkedListGrader {

    // ===================================================================== framework

    private static final long TIMEOUT_MS = Long.getLong("timeout", 3000L);
    private static final long STARTUP_MS = 5000L;          // extra time for a fresh JVM to start
    private static final String MARK = "@@grader ";

    /** The body of a check. It fails by throwing Failure (through the expect helpers) or any other exception. */
    @FunctionalInterface
    interface Body {
        void run() throws Exception;
    }

    private static final class Check {
        final String part;
        final String title;
        final String id;
        final String description;
        final Body body;

        Check(String part, String title, String id, String description, Body body) {
            this.part = part;
            this.title = title;
            this.id = id;
            this.description = description;
            this.body = body;
        }
    }

    /** Thrown when an expectation inside a check is not met. */
    static final class Failure extends RuntimeException {
        private static final long serialVersionUID = 1L;

        Failure(String message) {
            super(message, null, false, false);
        }
    }

    private static final List<Check> CHECKS = new ArrayList<>();
    private static String currentPart = "";
    private static String currentTitle = "";

    private static void section(String part, String title) {
        currentPart = part;
        currentTitle = title;
    }

    private static void check(String id, String description, Body body) {
        CHECKS.add(new Check(currentPart, currentTitle, id, description, body));
    }

    public static void main(String[] args) throws Exception {
        registerPartA();
        registerPartB();
        if (args.length == 2 && args[0].equals("--child")) {
            runChild(args[1]);
            return;
        }
        boolean quiet = false;
        List<String> prefixes = new ArrayList<>();
        for (String arg : args) {
            if (arg.equals("-q") || arg.equals("--quiet")) {
                quiet = true;
            } else {
                prefixes.add(arg);
            }
        }
        List<Integer> selected = new ArrayList<>();
        for (int i = 0; i < CHECKS.size(); i++) {
            if (prefixes.isEmpty() || startsWithAny(CHECKS.get(i).id, prefixes)) {
                selected.add(i);
            }
        }
        System.out.println("Linked Lists assignment: automated grader (" + CHECKS.size() + " checks, 1 point each)");
        System.out.println("Time limit per check: " + TIMEOUT_MS + " ms (change it with -Dtimeout=...)");
        preflight();
        Map<String, int[]> scores = runInChildren(selected, quiet);
        summary(scores, selected.size() < CHECKS.size());
        System.exit(0);
    }

    private static boolean startsWithAny(String id, List<String> prefixes) {
        for (String p : prefixes) {
            if (id.startsWith(p)) {
                return true;
            }
        }
        return false;
    }

    /** Child mode: run the listed checks in order and report each result on standard output. */
    private static void runChild(String indexList) {
        PrintStream report = System.out;
        PrintStream sink = new PrintStream(new OutputStream() {
            @Override
            public void write(int b) {
            }

            @Override
            public void write(byte[] b, int off, int len) {
            }
        });
        System.setOut(sink);                     // student debug output must not mix with the report
        System.setErr(sink);
        for (String token : indexList.split(",")) {
            int index = Integer.parseInt(token);
            String problem = null;
            try {
                CHECKS.get(index).body.run();
            } catch (Failure f) {
                problem = f.getMessage();
            } catch (Throwable t) {
                problem = "unexpected " + describe(t);
            }
            report.println(MARK + index + (problem == null ? " PASS" : " FAIL " + oneLine(problem)));
            report.flush();
        }
    }

    /** Runs the selected checks in child JVMs, restarting a fresh JVM after any timeout or crash. */
    private static Map<String, int[]> runInChildren(List<Integer> selected, boolean quiet)
            throws IOException, InterruptedException {
        Map<String, int[]> scores = new LinkedHashMap<>();
        List<Integer> pending = new ArrayList<>(selected);
        String shownTitle = null;
        while (!pending.isEmpty()) {
            Child child = new Child(pending);
            long limit = TIMEOUT_MS + STARTUP_MS;
            boolean restart = false;
            while (!pending.isEmpty() && !restart) {
                int index = pending.remove(0);
                Check c = CHECKS.get(index);
                String line = child.next(limit);
                limit = TIMEOUT_MS;
                String problem;
                if (line == null) {
                    problem = "timed out after " + TIMEOUT_MS + " ms (an infinite loop, a cycle in the list,"
                            + " or slower than the required time bound)";
                    restart = true;
                } else if (line.equals(Child.EOF)) {
                    problem = "the test JVM stopped unexpectedly (System.exit was called, or the JVM crashed)";
                    restart = true;
                } else {
                    String rest = line.substring(MARK.length());           // "<index> PASS" or "<index> FAIL msg"
                    String status = rest.substring(rest.indexOf(' ') + 1);
                    problem = status.equals("PASS") ? null
                            : (status.length() > 5 ? status.substring(5) : "failed");
                }
                if ((problem != null || !quiet) && !c.title.equals(shownTitle)) {
                    System.out.println();
                    System.out.println(c.title);          // in quiet mode, only above a failure
                    shownTitle = c.title;
                }
                int[] score = scores.computeIfAbsent(c.part, k -> new int[2]);
                score[1]++;
                if (problem == null) {
                    score[0]++;
                    if (!quiet) {
                        System.out.printf("  PASS  %-6s %s%n", c.id, c.description);
                    }
                } else {
                    System.out.printf("  FAIL  %-6s %s%n                %s%n", c.id, c.description, problem);
                }
            }
            child.kill();
        }
        return scores;
    }

    /** A child JVM that runs checks and streams back one result line per check. */
    private static final class Child {
        static final String EOF = "<end of output>";
        private final Process process;
        private final BlockingQueue<String> results = new LinkedBlockingQueue<>();

        Child(List<Integer> indexes) throws IOException {
            StringBuilder list = new StringBuilder();
            for (int i : indexes) {
                if (list.length() > 0) {
                    list.append(',');
                }
                list.append(i);
            }
            String java = Paths.get(System.getProperty("java.home"), "bin", "java").toString();
            process = new ProcessBuilder(java, "-Xss1m", "-cp", System.getProperty("java.class.path"),
                    LinkedListGrader.class.getName(), "--child", list.toString())
                    .redirectErrorStream(true)
                    .start();
            Thread reader = new Thread(() -> {
                try (BufferedReader in = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                    String line;
                    while ((line = in.readLine()) != null) {
                        int at = line.indexOf(MARK);
                        if (at >= 0) {
                            results.add(line.substring(at));
                        }
                    }
                } catch (IOException ignored) {
                    // the process was killed
                } finally {
                    results.add(EOF);
                }
            });
            reader.setDaemon(true);
            reader.start();
        }

        String next(long timeoutMs) throws InterruptedException {
            return results.poll(timeoutMs, TimeUnit.MILLISECONDS);
        }

        void kill() {
            process.destroyForcibly();
        }
    }

    private static void summary(Map<String, int[]> scores, boolean partial) {
        int[] a = scores.getOrDefault("A", new int[2]);
        int[] b = scores.getOrDefault("B", new int[2]);
        System.out.println();
        System.out.println(partial ? "Summary (partial run: selected checks only)" : "Summary");
        System.out.printf("  Part A  SinglyLinkedList   %2d / %d%n", a[0], a[1]);
        System.out.printf("  Part B  DoublyLinkedList   %2d / %d%n", b[0], b[1]);
        System.out.printf("  Automated total            %2d / %d%n", a[0] + b[0], a[1] + b[1]);
        System.out.println("  Graded by hand: Part C, written questions (10), and Part D, code quality (10).");
        System.out.printf("AUTOGRADE A=%d/%d B=%d/%d TOTAL=%d/%d%n",
                a[0], a[1], b[0], b[1], a[0] + b[0], a[1] + b[1]);
    }

    // ===================================================================== pre-flight

    private static final String[][] SCAN_RULES = {
        {"^\\s*package\\s", "package declaration (remove it before grading)"},
        {"^\\s*import\\s+java\\.util\\.(?!NoSuchElementException\\s*;|Objects\\s*;)",
            "java.util import other than NoSuchElementException or Objects"},
        {"\\b(ArrayList|LinkedList|ArrayDeque|Deque|Queue|Vector|Stack|HashMap|HashSet|TreeMap|TreeSet"
            + "|Arrays|Collections|List\\.of)\\b", "uses a Java collection or array utility"},
        {"\\bnew\\s+[A-Za-z_][\\w.]*\\s*(<[^>]*>)?\\s*\\[|[A-Za-z_>]\\s*\\[\\s*\\]\\s*[A-Za-z_]",
            "creates or declares an array"},
        {"System\\.(out|err)", "prints to the console (leftover debug output?)"},
    };

    /** Checks (not scored) that the provided code is intact, and scans the sources for rule violations. */
    private static void preflight() {
        System.out.println();
        System.out.println("Pre-flight checks (not scored)");
        int warnings = 0;
        warnings += sanity("SinglyLinkedList's provided code", LinkedListGrader::sanitySingly);
        warnings += sanity("DoublyLinkedList's provided code", LinkedListGrader::sanityDoubly);
        warnings += extraFields(SinglyLinkedList.class) + extraFields(DoublyLinkedList.class);
        warnings += scan("SinglyLinkedList.java") + scan("DoublyLinkedList.java");
        if (warnings == 0) {
            System.out.println("  OK    provided code, fields and imports are as distributed");
        }
    }

    private static int sanity(String what, Body body) {
        String[] problem = {null};
        Thread t = new Thread(() -> {
            try {
                body.run();
            } catch (Failure f) {
                problem[0] = f.getMessage();
            } catch (Throwable e) {
                problem[0] = "unexpected " + describe(e);
            }
        });
        t.setDaemon(true);
        t.start();
        try {
            t.join(TIMEOUT_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (t.isAlive()) {
            problem[0] = "timed out";
        }
        if (problem[0] == null) {
            return 0;
        }
        System.out.println("  WARN  " + what + " was changed or does not work: " + problem[0]);
        System.out.println("        Restore the provided code from the starter files, then grade again.");
        return 1;
    }

    private static void sanitySingly() throws Exception {
        SinglyLinkedList<String> list = new SinglyLinkedList<>();
        expect(wire(list, new Object[] {"x", "y", "z"}), "the Node class or the head/tail/size fields were changed");
        expectEquals("[x, y, z]", list.toString(), "toString()");
        expectEquals(3, list.size(), "size()");
        expect(!list.isEmpty(), "isEmpty() returned true for a non-empty list");
        list.checkInvariants();
        field(SinglyLinkedList.class, "size").setInt(list, 4);
        expectThrows(IllegalStateException.class, "checkInvariants() with a wrong size", list::checkInvariants);
        list.clear();
        expectEquals("[]", list.toString(), "toString() after clear()");
        expect(list.isEmpty(), "isEmpty() returned false after clear()");
        list.checkInvariants();
    }

    private static void sanityDoubly() throws Exception {
        DoublyLinkedList<String> list = new DoublyLinkedList<>();
        expect(wire(list, new Object[] {"x", "y", "z"}), "the Node class or the head/tail/size fields were changed");
        expectEquals("[x, y, z]", list.toString(), "toString()");
        expectEquals("[z, y, x]", list.toReverseString(), "toReverseString()");
        expectEquals(3, list.size(), "size()");
        list.checkInvariants();
        Class<?> nodeType = nodeClass(DoublyLinkedList.class);
        Object second = field(nodeType, "next").get(field(DoublyLinkedList.class, "head").get(list));
        field(nodeType, "prev").set(second, null);
        expectThrows(IllegalStateException.class, "checkInvariants() with a broken prev link", list::checkInvariants);
        list.clear();
        expectEquals("[]", list.toString(), "toString() after clear()");
        expectEquals("[]", list.toReverseString(), "toReverseString() after clear()");
        list.checkInvariants();
    }

    private static int extraFields(Class<?> type) {
        List<String> extra = new ArrayList<>();
        for (Field f : type.getDeclaredFields()) {
            if (!Modifier.isStatic(f.getModifiers()) && !f.isSynthetic()
                    && !Arrays.asList("head", "tail", "size").contains(f.getName())) {
                extra.add(f.getName());
            }
        }
        if (extra.isEmpty()) {
            return 0;
        }
        System.out.println("  WARN  " + type.getSimpleName() + " declares extra fields " + extra
                + " (not allowed: checks build lists through head, tail and size only)");
        return 1;
    }

    private static int scan(String fileName) {
        Path path = Paths.get(fileName);
        if (!Files.exists(path)) {
            System.out.println("  NOTE  " + fileName + " is not in the working folder, so its static scan was skipped");
            return 0;
        }
        int found = 0;
        try {
            List<String> lines = Files.readAllLines(path, StandardCharsets.ISO_8859_1);
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i);
                String trimmed = line.trim();
                if (trimmed.startsWith("//") || trimmed.startsWith("*") || trimmed.startsWith("/*")) {
                    continue;                                  // skip comment lines
                }
                for (String[] rule : SCAN_RULES) {
                    if (Pattern.compile(rule[0]).matcher(line).find()) {
                        System.out.printf("  WARN  %s:%d  %s: %s%n", fileName, i + 1, rule[1], trimmed);
                        found++;
                    }
                }
            }
        } catch (IOException e) {
            System.out.println("  NOTE  could not read " + fileName + ": " + e.getMessage());
        }
        return found;
    }

    // ===================================================================== helpers

    static void expect(boolean condition, String message) {
        if (!condition) {
            throw new Failure(message);
        }
    }

    static void expectEquals(Object expected, Object actual, String what) {
        if (!Objects.equals(expected, actual)) {
            throw new Failure(what + ": expected " + show(expected) + " but got " + show(actual));
        }
    }

    static void expectThrows(Class<? extends Throwable> type, String call, Body body) {
        try {
            body.run();
        } catch (Throwable t) {
            if (type.isInstance(t)) {
                return;
            }
            if (t instanceof Failure) {
                throw (Failure) t;
            }
            throw new Failure(call + ": expected " + type.getSimpleName() + " but got " + describe(t));
        }
        throw new Failure(call + ": expected " + type.getSimpleName() + " but no exception was thrown");
    }

    /** Expects the call to throw the given exception and to leave the list exactly as it was. */
    static void rejects(Object list, Class<? extends Throwable> type, String call, Body body) {
        String before = snapshot(list);
        expectThrows(type, call, body);
        String after = snapshot(list);
        if (!before.equals(after)) {
            throw new Failure(call + " threw " + type.getSimpleName() + " but changed the list: before "
                    + show(before) + ", after " + show(after));
        }
        invariants(list);
    }

    /** Expects the list to hold exactly the given elements, with consistent links and size. */
    static void expectList(Object list, Object... expected) {
        expectEquals(Arrays.toString(expected), list.toString(), "list");
        if (list instanceof DoublyLinkedList) {
            List<Object> backward = new ArrayList<>(Arrays.asList(expected));
            Collections.reverse(backward);
            expectEquals(backward.toString(), ((DoublyLinkedList<?>) list).toReverseString(),
                    "list walked backward through prev links");
        }
        expectEquals(expected.length, size(list), "size()");
        invariants(list);
    }

    static int size(Object list) {
        return list instanceof DoublyLinkedList ? ((DoublyLinkedList<?>) list).size()
                : ((SinglyLinkedList<?>) list).size();
    }

    static void invariants(Object list) {
        try {
            if (list instanceof DoublyLinkedList) {
                ((DoublyLinkedList<?>) list).checkInvariants();
            } else {
                ((SinglyLinkedList<?>) list).checkInvariants();
            }
        } catch (IllegalStateException e) {
            throw new Failure("broken list structure: " + e.getMessage());
        }
    }

    static String snapshot(Object list) {
        if (list instanceof DoublyLinkedList) {
            DoublyLinkedList<?> d = (DoublyLinkedList<?>) list;
            return d + " (backward " + d.toReverseString() + ", size " + d.size() + ")";
        }
        return list + " (size " + size(list) + ")";
    }

    /** Compares a list with a java.util model after one step of a randomized check. */
    static void agree(Object list, Collection<Integer> model, int step, String call) {
        String where = "after step " + step + " (" + call + ")";
        String actual = list.toString();
        if (!model.toString().equals(actual)) {
            throw new Failure(where + ": expected " + show(model) + " but got " + show(actual));
        }
        if (list instanceof DoublyLinkedList) {
            List<Integer> backward = new ArrayList<>(model);
            Collections.reverse(backward);
            String back = ((DoublyLinkedList<?>) list).toReverseString();
            if (!backward.toString().equals(back)) {
                throw new Failure(where + ": walking backward through prev links expected " + show(backward)
                        + " but got " + show(back));
            }
        }
        try {
            invariants(list);
        } catch (Failure f) {
            throw new Failure(where + ": " + f.getMessage());
        }
    }

    static boolean isPalindrome(List<Integer> model) {
        for (int i = 0, j = model.size() - 1; i < j; i++, j--) {
            if (!model.get(i).equals(model.get(j))) {
                return false;
            }
        }
        return true;
    }

    static String show(Object o) {
        String s = String.valueOf(o);
        return s.length() <= 120 ? s : s.substring(0, 117) + "...";
    }

    static String oneLine(String s) {
        String flat = s.replaceAll("[\\r\\n]+", " ");
        return flat.length() <= 400 ? flat : flat.substring(0, 397) + "...";
    }

    /** Exception class, message, and the first line of student code in its stack trace. */
    static String describe(Throwable t) {
        StringBuilder sb = new StringBuilder(t.getClass().getSimpleName());
        if (t.getMessage() != null) {
            sb.append(": ").append(show(t.getMessage()));
        }
        for (StackTraceElement frame : t.getStackTrace()) {
            String file = frame.getFileName();
            if ("SinglyLinkedList.java".equals(file) || "DoublyLinkedList.java".equals(file)) {
                sb.append(" [at ").append(file).append(':').append(frame.getLineNumber())
                        .append(" in ").append(frame.getMethodName()).append(']');
                break;
            }
        }
        return sb.toString();
    }

    // ----- building lists directly, without calling student code

    @SafeVarargs
    @SuppressWarnings("varargs")                    // wire() only reads the array
    static <E> SinglyLinkedList<E> sll(E... items) {
        SinglyLinkedList<E> list = new SinglyLinkedList<>();
        if (!wire(list, items)) {
            for (E x : items) {
                list.addLast(x);                   // fallback if the provided Node class was changed
            }
        }
        return list;
    }

    @SafeVarargs
    @SuppressWarnings("varargs")
    static <E> DoublyLinkedList<E> dll(E... items) {
        DoublyLinkedList<E> list = new DoublyLinkedList<>();
        if (!wire(list, items)) {
            for (E x : items) {
                list.addLast(x);
            }
        }
        return list;
    }

    static Integer[] range(int n) {
        Integer[] items = new Integer[n];
        for (int i = 0; i < n; i++) {
            items[i] = i;
        }
        return items;
    }

    static Integer[] descending(int n) {
        Integer[] items = new Integer[n];
        for (int i = 0; i < n; i++) {
            items[i] = n - 1 - i;
        }
        return items;
    }

    /** Links nodes holding the items into the list through reflection. Returns false if that fails. */
    static boolean wire(Object list, Object[] items) {
        try {
            Class<?> type = list.getClass();
            Class<?> nodeType = nodeClass(type);
            Constructor<?> constructor = nodeType.getDeclaredConstructors()[0];
            constructor.setAccessible(true);
            Field element = field(nodeType, "element");
            Field next = field(nodeType, "next");
            Field prev = type == DoublyLinkedList.class ? field(nodeType, "prev") : null;
            Object[] nulls = new Object[constructor.getParameterCount()];
            Object first = null;
            Object last = null;
            for (Object item : items) {
                Object node = constructor.newInstance(nulls);
                element.set(node, item);
                if (last == null) {
                    first = node;
                } else {
                    next.set(last, node);
                    if (prev != null) {
                        prev.set(node, last);
                    }
                }
                last = node;
            }
            field(type, "head").set(list, first);
            field(type, "tail").set(list, last);
            field(type, "size").setInt(list, items.length);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    /** The node objects of the list from head to tail (at most size + 1 of them). */
    static List<Object> nodes(Object list) throws ReflectiveOperationException {
        Class<?> type = list.getClass();
        Field next = field(nodeClass(type), "next");
        int limit = field(type, "size").getInt(list) + 1;
        List<Object> result = new ArrayList<>();
        for (Object node = field(type, "head").get(list); node != null && result.size() < limit;
                node = next.get(node)) {
            result.add(node);
        }
        return result;
    }

    static boolean sameObjects(List<Object> expected, List<Object> actual) {
        if (expected.size() != actual.size()) {
            return false;
        }
        for (int i = 0; i < expected.size(); i++) {
            if (expected.get(i) != actual.get(i)) {
                return false;
            }
        }
        return true;
    }

    static Class<?> nodeClass(Class<?> listType) throws ClassNotFoundException {
        for (Class<?> c : listType.getDeclaredClasses()) {
            if (c.getSimpleName().equals("Node")) {
                return c;
            }
        }
        throw new ClassNotFoundException(listType.getSimpleName() + ".Node");
    }

    static Field field(Class<?> type, String name) throws NoSuchFieldException {
        Field f = type.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    // ===================================================================== Part A

    private static void registerPartA() {
        section("A", "Part A: SinglyLinkedList");

        // A1 addFirst
        check("A1.1", "addFirst into an empty list", () -> {
            SinglyLinkedList<String> list = sll();
            list.addFirst("a");
            expectList(list, "a");
        });
        check("A1.2", "addFirst onto a non-empty list (tail stays on the last node)", () -> {
            SinglyLinkedList<String> list = sll("c");
            list.addFirst("b");
            list.addFirst("a");
            expectList(list, "a", "b", "c");
        });
        check("A1.3", "addFirst(null) throws IllegalArgumentException, list unchanged", () -> {
            SinglyLinkedList<String> list = sll("a", "b");
            rejects(list, IllegalArgumentException.class, "addFirst(null)", () -> list.addFirst(null));
        });

        // A2 addLast
        check("A2.1", "addLast into an empty list", () -> {
            SinglyLinkedList<String> list = sll();
            list.addLast("a");
            expectList(list, "a");
        });
        check("A2.2", "addLast onto a non-empty list updates tail", () -> {
            SinglyLinkedList<String> list = sll("a", "b");
            list.addLast("c");
            list.addLast("d");
            expectList(list, "a", "b", "c", "d");
        });
        check("A2.3", "addLast(null) throws IllegalArgumentException, list unchanged", () -> {
            SinglyLinkedList<String> list = sll("a", "b");
            rejects(list, IllegalArgumentException.class, "addLast(null)", () -> list.addLast(null));
        });

        // A3 add(int, E)
        check("A3.1", "add(0, e) inserts at the front of empty and non-empty lists", () -> {
            SinglyLinkedList<String> list = sll();
            list.add(0, "b");
            expectList(list, "b");
            list.add(0, "a");
            expectList(list, "a", "b");
        });
        check("A3.2", "add(i, e) inserts in the middle", () -> {
            SinglyLinkedList<String> list = sll("a", "b", "d", "e");
            list.add(2, "c");
            expectList(list, "a", "b", "c", "d", "e");
            list.add(1, "x");
            expectList(list, "a", "x", "b", "c", "d", "e");
        });
        check("A3.3", "add(size(), e) appends and updates tail", () -> {
            SinglyLinkedList<String> list = sll("a", "b");
            list.add(2, "c");
            expectList(list, "a", "b", "c");
        });
        check("A3.4", "add rejects a bad index or a null element, list unchanged", () -> {
            SinglyLinkedList<String> list = sll("a", "b");
            rejects(list, IndexOutOfBoundsException.class, "add(-1, \"x\")", () -> list.add(-1, "x"));
            rejects(list, IndexOutOfBoundsException.class, "add(3, \"x\") on a list of size 2", () -> list.add(3, "x"));
            rejects(list, IllegalArgumentException.class, "add(1, null)", () -> list.add(1, null));
        });

        // A4 get
        check("A4.1", "get returns the first and last elements", () -> {
            SinglyLinkedList<String> list = sll("a", "b", "c", "d");
            expectEquals("a", list.get(0), "get(0)");
            expectEquals("d", list.get(3), "get(3)");
        });
        check("A4.2", "get(i) is correct at every index and does not modify the list", () -> {
            SinglyLinkedList<Integer> list = sll(10, 11, 12, 13, 14, 15, 16);
            for (int i = 0; i < 7; i++) {
                expectEquals(10 + i, list.get(i), "get(" + i + ")");
            }
            expectList(list, 10, 11, 12, 13, 14, 15, 16);
        });
        check("A4.3", "get rejects out-of-range indexes", () -> {
            SinglyLinkedList<String> list = sll("a", "b", "c");
            rejects(list, IndexOutOfBoundsException.class, "get(-1)", () -> list.get(-1));
            rejects(list, IndexOutOfBoundsException.class, "get(3) on a list of size 3", () -> list.get(3));
            SinglyLinkedList<String> empty = sll();
            rejects(empty, IndexOutOfBoundsException.class, "get(0) on an empty list", () -> empty.get(0));
        });

        // A5 indexOf
        check("A5.1", "indexOf returns the index of the first occurrence", () -> {
            SinglyLinkedList<String> list = sll("a", "b", "c", "b", "a");
            expectEquals(0, list.indexOf("a"), "indexOf(\"a\")");
            expectEquals(1, list.indexOf("b"), "indexOf(\"b\")");
            expectEquals(2, list.indexOf("c"), "indexOf(\"c\")");
            expectList(list, "a", "b", "c", "b", "a");
        });
        check("A5.2", "indexOf returns -1 for a missing value, an empty list, and null", () -> {
            SinglyLinkedList<String> list = sll("a", "b");
            expectEquals(-1, list.indexOf("z"), "indexOf(\"z\")");
            expectEquals(-1, list.indexOf(null), "indexOf(null)");
            expectEquals(-1, LinkedListGrader.<String>sll().indexOf("a"), "indexOf(\"a\") on an empty list");
            expect(list.contains("b") && !list.contains("z"), "contains(), which calls indexOf, gave a wrong answer");
        });
        check("A5.3", "indexOf compares with equals(), not ==", () -> {
            SinglyLinkedList<String> list = sll(new String("x"), new String("y"));
            expectEquals(1, list.indexOf(new String("y")), "indexOf(new String(\"y\"))");
        });

        // A6 removeFirst
        check("A6.1", "removeFirst returns and removes the first element", () -> {
            SinglyLinkedList<String> list = sll("a", "b", "c");
            expectEquals("a", list.removeFirst(), "removeFirst()");
            expectList(list, "b", "c");
        });
        check("A6.2", "removeFirst on a one-element list leaves head and tail null", () -> {
            SinglyLinkedList<String> list = sll("a");
            expectEquals("a", list.removeFirst(), "removeFirst()");
            expectList(list);
        });
        check("A6.3", "removeFirst on an empty list throws NoSuchElementException", () -> {
            SinglyLinkedList<String> list = sll();
            rejects(list, NoSuchElementException.class, "removeFirst() on an empty list", list::removeFirst);
        });

        // A7 removeLast
        check("A7.1", "removeLast returns the last element and updates tail", () -> {
            SinglyLinkedList<String> list = sll("a", "b", "c");
            expectEquals("c", list.removeLast(), "removeLast()");
            expectList(list, "a", "b");
        });
        check("A7.2", "removeLast on a one-element list leaves head and tail null", () -> {
            SinglyLinkedList<String> list = sll("a");
            expectEquals("a", list.removeLast(), "removeLast()");
            expectList(list);
        });
        check("A7.3", "removeLast repeatedly drains a list from the back", () -> {
            SinglyLinkedList<Integer> list = sll(1, 2, 3, 4, 5);
            for (int k = 5; k >= 1; k--) {
                expectEquals(k, list.removeLast(), "removeLast() call #" + (6 - k));
                invariants(list);
            }
            expectList(list);
        });
        check("A7.4", "removeLast on an empty list throws NoSuchElementException", () -> {
            SinglyLinkedList<String> list = sll();
            rejects(list, NoSuchElementException.class, "removeLast() on an empty list", list::removeLast);
        });

        // A8 remove(int)
        check("A8.1", "remove(0) removes the first element", () -> {
            SinglyLinkedList<String> list = sll("a", "b", "c");
            expectEquals("a", list.remove(0), "remove(0)");
            expectList(list, "b", "c");
        });
        check("A8.2", "remove(i) removes from the middle", () -> {
            SinglyLinkedList<String> list = sll("a", "b", "c", "d", "e");
            expectEquals("c", list.remove(2), "remove(2)");
            expectList(list, "a", "b", "d", "e");
        });
        check("A8.3", "remove(size() - 1) removes the last element and updates tail", () -> {
            SinglyLinkedList<String> list = sll("a", "b", "c");
            expectEquals("c", list.remove(2), "remove(2)");
            expectList(list, "a", "b");
            expectEquals("b", list.remove(1), "remove(1)");
            expectList(list, "a");
        });
        check("A8.4", "remove rejects out-of-range indexes, list unchanged", () -> {
            SinglyLinkedList<String> list = sll("a", "b", "c");
            rejects(list, IndexOutOfBoundsException.class, "remove(-1)", () -> list.remove(-1));
            rejects(list, IndexOutOfBoundsException.class, "remove(3) on a list of size 3", () -> list.remove(3));
            SinglyLinkedList<String> empty = sll();
            rejects(empty, IndexOutOfBoundsException.class, "remove(0) on an empty list", () -> empty.remove(0));
        });

        // A9 removeFirstOccurrence
        check("A9.1", "removeFirstOccurrence removes only the first match", () -> {
            SinglyLinkedList<String> list = sll("a", "b", "c", "b", "d");
            expect(list.removeFirstOccurrence("b"), "removeFirstOccurrence(\"b\") returned false");
            expectList(list, "a", "c", "b", "d");
        });
        check("A9.2", "removeFirstOccurrence at the head, at the tail, and of the only element", () -> {
            SinglyLinkedList<String> list = sll("a", "b", "c");
            expect(list.removeFirstOccurrence("a"), "removeFirstOccurrence(\"a\") returned false");
            expectList(list, "b", "c");
            expect(list.removeFirstOccurrence("c"), "removeFirstOccurrence(\"c\") returned false");
            expectList(list, "b");
            expect(list.removeFirstOccurrence("b"), "removeFirstOccurrence(\"b\") returned false");
            expectList(list);
        });
        check("A9.3", "removeFirstOccurrence returns false and changes nothing without a match", () -> {
            SinglyLinkedList<String> list = sll("a", "b");
            expect(!list.removeFirstOccurrence("z"), "removeFirstOccurrence(\"z\") returned true");
            expect(!list.removeFirstOccurrence(null), "removeFirstOccurrence(null) returned true");
            expectList(list, "a", "b");
            SinglyLinkedList<String> empty = sll();
            expect(!empty.removeFirstOccurrence("a"), "removeFirstOccurrence(\"a\") on an empty list returned true");
            expectList(empty);
        });
        check("A9.4", "removeFirstOccurrence compares with equals(), not ==", () -> {
            SinglyLinkedList<String> list = sll(new String("x"), new String("y"));
            expect(list.removeFirstOccurrence(new String("y")),
                    "removeFirstOccurrence(new String(\"y\")) returned false");
            expectList(list, "x");
        });

        // A10 reverse
        check("A10.1", "reverse an empty list and a one-element list", () -> {
            SinglyLinkedList<String> empty = sll();
            empty.reverse();
            expectList(empty);
            SinglyLinkedList<String> one = sll("a");
            one.reverse();
            expectList(one, "a");
        });
        check("A10.2", "reverse a two-element list", () -> {
            SinglyLinkedList<String> list = sll("a", "b");
            list.reverse();
            expectList(list, "b", "a");
        });
        check("A10.3", "reverse a longer list; reversing twice restores it", () -> {
            SinglyLinkedList<Integer> list = sll(1, 2, 3, 4, 5, 6, 7);
            list.reverse();
            expectList(list, 7, 6, 5, 4, 3, 2, 1);
            list.reverse();
            expectList(list, 1, 2, 3, 4, 5, 6, 7);
        });
        check("A10.4", "reverse re-links the original nodes (no new nodes, no swapped elements)", () -> {
            SinglyLinkedList<String> list = sll("a", "b", "c", "d", "e");
            List<Object> expected = nodes(list);
            Collections.reverse(expected);
            list.reverse();
            expect(sameObjects(expected, nodes(list)), "the reversed list is not made of the original nodes in"
                    + " reverse order (new nodes were created, or elements were moved between nodes)");
            expectList(list, "e", "d", "c", "b", "a");
        });

        // A11 randomized
        check("A11.1", "10,000 random operations at both ends match java.util.ArrayDeque", () -> {
            Random rnd = new Random(2251);
            SinglyLinkedList<Integer> list = sll();
            ArrayDeque<Integer> model = new ArrayDeque<>();
            for (int step = 1; step <= 10_000; step++) {
                int value = rnd.nextInt(10);
                int op = rnd.nextInt(4);
                String call;
                if (op == 0) {
                    call = "addFirst(" + value + ")";
                    list.addFirst(value);
                    model.addFirst(value);
                } else if (op == 1) {
                    call = "addLast(" + value + ")";
                    list.addLast(value);
                    model.addLast(value);
                } else if (model.isEmpty()) {
                    continue;
                } else if (op == 2) {
                    call = "removeFirst()";
                    expectEquals(model.removeFirst(), list.removeFirst(), "step " + step + ", " + call);
                } else {
                    call = "removeLast()";
                    expectEquals(model.removeLast(), list.removeLast(), "step " + step + ", " + call);
                }
                agree(list, model, step, call);
            }
        });
        check("A11.2", "5,000 random index, search and reverse operations match java.util.ArrayList", () -> {
            Random rnd = new Random(2252);
            SinglyLinkedList<Integer> list = sll();
            List<Integer> model = new ArrayList<>();
            for (int step = 1; step <= 5_000; step++) {
                int value = rnd.nextInt(10);
                int n = model.size();
                String call;
                switch (rnd.nextInt(8)) {
                    case 0:
                    case 1: {
                        int i = rnd.nextInt(n + 1);
                        call = "add(" + i + ", " + value + ")";
                        list.add(i, value);
                        model.add(i, value);
                        break;
                    }
                    case 2: {
                        if (n == 0) {
                            continue;
                        }
                        int i = rnd.nextInt(n);
                        call = "remove(" + i + ")";
                        expectEquals(model.remove(i), list.remove(i), "step " + step + ", " + call);
                        break;
                    }
                    case 3: {
                        if (n == 0) {
                            continue;
                        }
                        int i = rnd.nextInt(n);
                        call = "get(" + i + ")";
                        expectEquals(model.get(i), list.get(i), "step " + step + ", " + call);
                        break;
                    }
                    case 4:
                        call = "indexOf(" + value + ")";
                        expectEquals(model.indexOf(value), list.indexOf(value), "step " + step + ", " + call);
                        break;
                    case 5:
                        call = "removeFirstOccurrence(" + value + ")";
                        expectEquals(model.remove((Integer) value), list.removeFirstOccurrence(value),
                                "step " + step + ", " + call);
                        break;
                    case 6:
                        call = "reverse()";
                        list.reverse();
                        Collections.reverse(model);
                        break;
                    default:
                        call = "addLast(" + value + ")";
                        list.addLast(value);
                        model.add(value);
                        break;
                }
                agree(list, model, step, call);
            }
        });

        // A12 performance
        check("A12.1", "addLast is O(1): 200,000 appends", () -> {
            SinglyLinkedList<Integer> list = sll();
            for (int i = 0; i < 200_000; i++) {
                list.addLast(i);
            }
            expectEquals(200_000, list.size(), "size()");
            invariants(list);
        });
        check("A12.2", "indexOf and removeFirstOccurrence make one pass (100,000 elements)", () -> {
            Integer[] items = range(100_000);
            SinglyLinkedList<Integer> list = sll(items);
            for (int k = 1; k <= 10; k++) {
                int i = 100_000 - k;
                expectEquals(i, list.indexOf(items[i]), "indexOf(" + i + ")");
            }
            expect(list.removeFirstOccurrence(items[99_998]), "removeFirstOccurrence(99998) returned false");
            expectEquals(99_999, list.size(), "size()");
            invariants(list);
        });
        check("A12.3", "reverse is iterative and O(n): 300,000 elements", () -> {
            SinglyLinkedList<Integer> list = sll(range(300_000));
            list.reverse();
            expectList(list, (Object[]) descending(300_000));
        });
    }

    // ===================================================================== Part B

    private static void registerPartB() {
        section("B", "Part B: DoublyLinkedList");

        // B1 addFirst / addLast
        check("B1.1", "addFirst into empty and non-empty lists, with prev links", () -> {
            DoublyLinkedList<String> list = dll();
            list.addFirst("c");
            expectList(list, "c");
            list.addFirst("b");
            list.addFirst("a");
            expectList(list, "a", "b", "c");
        });
        check("B1.2", "addLast into empty and non-empty lists, with prev links", () -> {
            DoublyLinkedList<String> list = dll();
            list.addLast("a");
            expectList(list, "a");
            list.addLast("b");
            list.addLast("c");
            expectList(list, "a", "b", "c");
        });
        check("B1.3", "addFirst and addLast interleaved", () -> {
            DoublyLinkedList<String> list = dll("c");
            list.addFirst("b");
            list.addLast("d");
            list.addFirst("a");
            list.addLast("e");
            expectList(list, "a", "b", "c", "d", "e");
        });
        check("B1.4", "addFirst(null) and addLast(null) throw IllegalArgumentException", () -> {
            DoublyLinkedList<String> list = dll("a", "b");
            rejects(list, IllegalArgumentException.class, "addFirst(null)", () -> list.addFirst(null));
            rejects(list, IllegalArgumentException.class, "addLast(null)", () -> list.addLast(null));
        });

        // B2 add(int, E)
        check("B2.1", "add at index 0 and at index size(), including into an empty list", () -> {
            DoublyLinkedList<String> list = dll();
            list.add(0, "b");
            expectList(list, "b");
            list.add(0, "a");
            list.add(2, "c");
            expectList(list, "a", "b", "c");
        });
        check("B2.2", "add in the front half of the list", () -> {
            DoublyLinkedList<String> list = dll("a", "c", "d", "e", "f", "g");
            list.add(1, "b");
            expectList(list, "a", "b", "c", "d", "e", "f", "g");
        });
        check("B2.3", "add in the back half of the list", () -> {
            DoublyLinkedList<String> list = dll("a", "b", "c", "d", "e", "g");
            list.add(5, "f");
            expectList(list, "a", "b", "c", "d", "e", "f", "g");
        });
        check("B2.4", "add rejects a bad index or a null element, list unchanged", () -> {
            DoublyLinkedList<String> list = dll("a", "b");
            rejects(list, IndexOutOfBoundsException.class, "add(-1, \"x\")", () -> list.add(-1, "x"));
            rejects(list, IndexOutOfBoundsException.class, "add(3, \"x\") on a list of size 2", () -> list.add(3, "x"));
            rejects(list, IllegalArgumentException.class, "add(1, null)", () -> list.add(1, null));
        });

        // B3 get
        check("B3.1", "get returns the first and last elements", () -> {
            DoublyLinkedList<String> list = dll("a", "b", "c", "d");
            expectEquals("a", list.get(0), "get(0)");
            expectEquals("d", list.get(3), "get(3)");
        });
        check("B3.2", "get(i) is correct at every index of odd- and even-length lists", () -> {
            for (int n = 7; n <= 8; n++) {
                DoublyLinkedList<Integer> list = dll(range(n));
                for (int i = 0; i < n; i++) {
                    expectEquals(i, list.get(i), "get(" + i + ") on a list of size " + n);
                }
                expectList(list, (Object[]) range(n));
            }
        });
        check("B3.3", "get rejects out-of-range indexes", () -> {
            DoublyLinkedList<String> list = dll("a", "b", "c");
            rejects(list, IndexOutOfBoundsException.class, "get(-1)", () -> list.get(-1));
            rejects(list, IndexOutOfBoundsException.class, "get(3) on a list of size 3", () -> list.get(3));
            DoublyLinkedList<String> empty = dll();
            rejects(empty, IndexOutOfBoundsException.class, "get(0) on an empty list", () -> empty.get(0));
        });

        // B4 indexOf
        check("B4.1", "indexOf finds the first occurrence; -1 when absent, empty, or null", () -> {
            DoublyLinkedList<String> list = dll("a", "b", "c", "b");
            expectEquals(1, list.indexOf("b"), "indexOf(\"b\")");
            expectEquals(2, list.indexOf("c"), "indexOf(\"c\")");
            expectEquals(-1, list.indexOf("z"), "indexOf(\"z\")");
            expectEquals(-1, list.indexOf(null), "indexOf(null)");
            expectEquals(-1, LinkedListGrader.<String>dll().indexOf("a"), "indexOf(\"a\") on an empty list");
        });
        check("B4.2", "indexOf compares with equals(), not ==", () -> {
            DoublyLinkedList<String> list = dll(new String("x"), new String("y"));
            expectEquals(1, list.indexOf(new String("y")), "indexOf(new String(\"y\"))");
        });

        // B5 removeFirst / removeLast
        check("B5.1", "removeFirst returns the first element; new head.prev is null", () -> {
            DoublyLinkedList<String> list = dll("a", "b", "c");
            expectEquals("a", list.removeFirst(), "removeFirst()");
            expectList(list, "b", "c");
        });
        check("B5.2", "removeLast returns the last element; new tail.next is null", () -> {
            DoublyLinkedList<String> list = dll("a", "b", "c");
            expectEquals("c", list.removeLast(), "removeLast()");
            expectList(list, "a", "b");
        });
        check("B5.3", "removing the only element from either end leaves an empty list", () -> {
            DoublyLinkedList<String> list = dll("a");
            expectEquals("a", list.removeFirst(), "removeFirst()");
            expectList(list);
            DoublyLinkedList<String> other = dll("b");
            expectEquals("b", other.removeLast(), "removeLast()");
            expectList(other);
        });
        check("B5.4", "draining from alternating ends returns the right elements", () -> {
            DoublyLinkedList<Integer> list = dll(1, 2, 3, 4, 5, 6);
            int[] expected = {1, 6, 2, 5, 3, 4};
            for (int k = 0; k < 6; k++) {
                boolean front = k % 2 == 0;
                Integer got = front ? list.removeFirst() : list.removeLast();
                expectEquals(expected[k], got, (front ? "removeFirst()" : "removeLast()") + ", call #" + (k + 1));
                invariants(list);
            }
            expectList(list);
        });
        check("B5.5", "removeFirst and removeLast on an empty list throw NoSuchElementException", () -> {
            DoublyLinkedList<String> list = dll();
            rejects(list, NoSuchElementException.class, "removeFirst() on an empty list", list::removeFirst);
            rejects(list, NoSuchElementException.class, "removeLast() on an empty list", list::removeLast);
        });

        // B6 remove(int)
        check("B6.1", "remove(0) and remove(size() - 1)", () -> {
            DoublyLinkedList<String> list = dll("a", "b", "c", "d");
            expectEquals("a", list.remove(0), "remove(0)");
            expectList(list, "b", "c", "d");
            expectEquals("d", list.remove(2), "remove(2)");
            expectList(list, "b", "c");
        });
        check("B6.2", "remove from the front half of the list", () -> {
            DoublyLinkedList<String> list = dll("a", "b", "c", "d", "e", "f");
            expectEquals("b", list.remove(1), "remove(1)");
            expectList(list, "a", "c", "d", "e", "f");
        });
        check("B6.3", "remove from the back half of the list", () -> {
            DoublyLinkedList<String> list = dll("a", "b", "c", "d", "e", "f");
            expectEquals("e", list.remove(4), "remove(4)");
            expectList(list, "a", "b", "c", "d", "f");
        });
        check("B6.4", "remove rejects out-of-range indexes, list unchanged", () -> {
            DoublyLinkedList<String> list = dll("a", "b", "c");
            rejects(list, IndexOutOfBoundsException.class, "remove(-1)", () -> list.remove(-1));
            rejects(list, IndexOutOfBoundsException.class, "remove(3) on a list of size 3", () -> list.remove(3));
            DoublyLinkedList<String> empty = dll();
            rejects(empty, IndexOutOfBoundsException.class, "remove(0) on an empty list", () -> empty.remove(0));
        });

        // B7 removeFirstOccurrence
        check("B7.1", "removeFirstOccurrence removes only the first match", () -> {
            DoublyLinkedList<String> list = dll("a", "b", "c", "b", "d");
            expect(list.removeFirstOccurrence("b"), "removeFirstOccurrence(\"b\") returned false");
            expectList(list, "a", "c", "b", "d");
        });
        check("B7.2", "removeFirstOccurrence at the head, at the tail, and of the only element", () -> {
            DoublyLinkedList<String> list = dll("a", "b", "c");
            expect(list.removeFirstOccurrence("a"), "removeFirstOccurrence(\"a\") returned false");
            expectList(list, "b", "c");
            expect(list.removeFirstOccurrence("c"), "removeFirstOccurrence(\"c\") returned false");
            expectList(list, "b");
            expect(list.removeFirstOccurrence("b"), "removeFirstOccurrence(\"b\") returned false");
            expectList(list);
        });
        check("B7.3", "removeFirstOccurrence returns false and changes nothing without a match", () -> {
            DoublyLinkedList<String> list = dll("a", "b");
            expect(!list.removeFirstOccurrence("z"), "removeFirstOccurrence(\"z\") returned true");
            expect(!list.removeFirstOccurrence(null), "removeFirstOccurrence(null) returned true");
            expectList(list, "a", "b");
            DoublyLinkedList<String> empty = dll();
            expect(!empty.removeFirstOccurrence("a"), "removeFirstOccurrence(\"a\") on an empty list returned true");
            expectList(empty);
        });
        check("B7.4", "removeFirstOccurrence compares with equals(), not ==", () -> {
            DoublyLinkedList<String> list = dll(new String("x"), new String("y"));
            expect(list.removeFirstOccurrence(new String("y")),
                    "removeFirstOccurrence(new String(\"y\")) returned false");
            expectList(list, "x");
        });

        // B8 reverse
        check("B8.1", "reverse an empty list and a one-element list", () -> {
            DoublyLinkedList<String> empty = dll();
            empty.reverse();
            expectList(empty);
            DoublyLinkedList<String> one = dll("a");
            one.reverse();
            expectList(one, "a");
        });
        check("B8.2", "reverse a two-element list", () -> {
            DoublyLinkedList<String> list = dll("a", "b");
            list.reverse();
            expectList(list, "b", "a");
        });
        check("B8.3", "reverse a longer list; reversing twice restores it", () -> {
            DoublyLinkedList<Integer> list = dll(1, 2, 3, 4, 5, 6, 7);
            list.reverse();
            expectList(list, 7, 6, 5, 4, 3, 2, 1);
            list.reverse();
            expectList(list, 1, 2, 3, 4, 5, 6, 7);
        });
        check("B8.4", "reverse re-links the original nodes (no new nodes, no swapped elements)", () -> {
            DoublyLinkedList<String> list = dll("a", "b", "c", "d", "e");
            List<Object> expected = nodes(list);
            Collections.reverse(expected);
            list.reverse();
            expect(sameObjects(expected, nodes(list)), "the reversed list is not made of the original nodes in"
                    + " reverse order (new nodes were created, or elements were moved between nodes)");
            expectList(list, "e", "d", "c", "b", "a");
        });

        // B9 isPalindrome
        check("B9.1", "isPalindrome is true for an empty list and a one-element list", () -> {
            expect(LinkedListGrader.<String>dll().isPalindrome(), "[]: expected true");
            expect(dll("a").isPalindrome(), "[a]: expected true");
        });
        check("B9.2", "isPalindrome is true for even- and odd-length palindromes", () -> {
            String[][] cases = {{"a", "a"}, {"a", "b", "b", "a"}, {"x", "y", "x"}, {"r", "a", "c", "e", "c", "a", "r"}};
            for (String[] items : cases) {
                expect(dll(items).isPalindrome(), Arrays.toString(items) + ": expected true");
            }
        });
        check("B9.3", "isPalindrome is false for lists that are not palindromes", () -> {
            String[][] cases = {{"a", "b"}, {"a", "b", "c", "a"}, {"a", "b", "a", "a"}, {"a", "b", "c", "d", "b", "a"}};
            for (String[] items : cases) {
                expect(!dll(items).isPalindrome(), Arrays.toString(items) + ": expected false");
            }
        });
        check("B9.4", "isPalindrome compares with equals() and does not modify the list", () -> {
            DoublyLinkedList<String> list = dll(new String("a"), new String("b"), new String("a"));
            expect(list.isPalindrome(), "[a, b, a] made of distinct String objects: expected true");
            expectList(list, "a", "b", "a");
        });

        // B10 randomized
        check("B10.1", "10,000 random operations at both ends match java.util.ArrayDeque", () -> {
            Random rnd = new Random(2253);
            DoublyLinkedList<Integer> list = dll();
            ArrayDeque<Integer> model = new ArrayDeque<>();
            for (int step = 1; step <= 10_000; step++) {
                int value = rnd.nextInt(10);
                int op = rnd.nextInt(4);
                String call;
                if (op == 0) {
                    call = "addFirst(" + value + ")";
                    list.addFirst(value);
                    model.addFirst(value);
                } else if (op == 1) {
                    call = "addLast(" + value + ")";
                    list.addLast(value);
                    model.addLast(value);
                } else if (model.isEmpty()) {
                    continue;
                } else if (op == 2) {
                    call = "removeFirst()";
                    expectEquals(model.removeFirst(), list.removeFirst(), "step " + step + ", " + call);
                } else {
                    call = "removeLast()";
                    expectEquals(model.removeLast(), list.removeLast(), "step " + step + ", " + call);
                }
                agree(list, model, step, call);
            }
        });
        check("B10.2", "5,000 random index and search operations match java.util.ArrayList", () -> {
            Random rnd = new Random(2254);
            DoublyLinkedList<Integer> list = dll();
            List<Integer> model = new ArrayList<>();
            for (int step = 1; step <= 5_000; step++) {
                int value = rnd.nextInt(10);
                int n = model.size();
                String call;
                switch (rnd.nextInt(6)) {
                    case 0:
                    case 1: {
                        int i = rnd.nextInt(n + 1);
                        call = "add(" + i + ", " + value + ")";
                        list.add(i, value);
                        model.add(i, value);
                        break;
                    }
                    case 2: {
                        if (n == 0) {
                            continue;
                        }
                        int i = rnd.nextInt(n);
                        call = "remove(" + i + ")";
                        expectEquals(model.remove(i), list.remove(i), "step " + step + ", " + call);
                        break;
                    }
                    case 3: {
                        if (n == 0) {
                            continue;
                        }
                        int i = rnd.nextInt(n);
                        call = "get(" + i + ")";
                        expectEquals(model.get(i), list.get(i), "step " + step + ", " + call);
                        break;
                    }
                    case 4:
                        call = "indexOf(" + value + ")";
                        expectEquals(model.indexOf(value), list.indexOf(value), "step " + step + ", " + call);
                        break;
                    default:
                        call = "removeFirstOccurrence(" + value + ")";
                        expectEquals(model.remove((Integer) value), list.removeFirstOccurrence(value),
                                "step " + step + ", " + call);
                        break;
                }
                agree(list, model, step, call);
            }
        });
        check("B10.3", "5,000 random operations with reverse and isPalindrome match java.util.ArrayList", () -> {
            Random rnd = new Random(2255);
            DoublyLinkedList<Integer> list = dll();
            List<Integer> model = new ArrayList<>();
            for (int step = 1; step <= 5_000; step++) {
                int value = rnd.nextInt(3);
                int n = model.size();
                String call;
                switch (rnd.nextInt(6)) {
                    case 0:
                        call = "addFirst(" + value + ")";
                        list.addFirst(value);
                        model.add(0, value);
                        break;
                    case 1:
                        call = "addLast(" + value + ")";
                        list.addLast(value);
                        model.add(value);
                        break;
                    case 2: {
                        if (n == 0) {
                            continue;
                        }
                        int i = rnd.nextInt(n);
                        call = "remove(" + i + ")";
                        expectEquals(model.remove(i), list.remove(i), "step " + step + ", " + call);
                        break;
                    }
                    case 3:
                        call = "reverse()";
                        list.reverse();
                        Collections.reverse(model);
                        break;
                    default:
                        call = "isPalindrome() on " + show(model);
                        expectEquals(isPalindrome(model), list.isPalindrome(), "step " + step + ", " + call);
                        break;
                }
                agree(list, model, step, call);
            }
        });

        // B11 performance
        check("B11.1", "removeFirst and removeLast are O(1): drain 200,000 elements", () -> {
            DoublyLinkedList<Integer> list = dll(range(200_000));
            for (int k = 0; k < 100_000; k++) {
                Integer first = list.removeFirst();
                Integer last = list.removeLast();
                if (first == null || first != k || last == null || last != 199_999 - k) {
                    throw new Failure("removal #" + (k + 1) + " from each end: expected " + k + " and "
                            + (199_999 - k) + " but got " + first + " and " + last);
                }
            }
            expectList(list);
        });
        check("B11.2", "get walks from the closer end: 100,000 calls near the tail", () -> {
            DoublyLinkedList<Integer> list = dll(range(100_000));
            for (int k = 0; k < 100_000; k++) {
                int i = 99_999 - (k % 10);
                Integer got = list.get(i);
                if (got == null || got != i) {
                    throw new Failure("get(" + i + "): expected " + i + " but got " + got);
                }
            }
        });
        check("B11.3", "add and remove walk from the closer end: 50,000 of each near the tail", () -> {
            DoublyLinkedList<Integer> list = dll(range(100_000));
            for (int k = 0; k < 50_000; k++) {
                list.add(list.size() - 1, -1);                   // insert just before the last element
                Integer got = list.remove(list.size() - 2);      // and remove it again
                if (got == null || got != -1) {
                    throw new Failure("remove(size() - 2) right after add(size() - 1, -1): expected -1 but got " + got);
                }
            }
            expectList(list, (Object[]) range(100_000));
        });
    }
}
