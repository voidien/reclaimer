import java.io.FileWriter;
import java.io.PrintWriter;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A read-only look inside a running test client (the owner's "Build it" of 2026-11-27, row n1127a-client-probe-tool; the hand-made agent
 * that found replay finding 69's storm, kept). tools/client-test/probe.sh loads this into the client's JVM, and it writes what it reads to a file.
 *
 * <p>A PATH is a root and steps, joined by dots. The root is {@code mc} (the Minecraft client) or {@code some.package.Class#member}, a
 * static field or a static method with no arguments. Each step is a field or a method with no arguments, looked for up the class's
 * parents: {@code mc.player.getDeltaMovement.x}. A method is CALLED, on the probe's own thread, while the game runs: use getters.
 *
 * <p>Modes: {@code read PATH...} prints each value; {@code watch PATH SECONDS} waits for the value to change and prints what the game's
 * main thread was doing just before and just after, for the first six changes, and a count of the frames seen across all of them;
 * {@code threads} lists the threads and their top frame. The class name carries a hash of this file (probe.sh puts it in), because a JVM
 * keeps an agent class it has loaded: an edited probe would otherwise run as the old one.
 */
public class ClientProbe {
    public static void agentmain(String args, Instrumentation inst) {
        String[] a = args.split("\t");
        try (PrintWriter out = new PrintWriter(new FileWriter(a[0], true))) {
            try {
                switch (a[1]) {
                    case "read" -> { for (int i = 2; i < a.length; i++) out.println(a[i] + " = " + show(a[i], inst)); }
                    case "watch" -> watch(a[2], Double.parseDouble(a[3]), a.length > 4 ? a[4] : "Render thread", inst, out);
                    case "threads" -> threads(out);
                    default -> out.println("probe: unknown mode " + a[1]);
                }
            } catch (Throwable t) {
                out.println("probe: " + t);
            }
            out.println("probe: done");
        } catch (Throwable t) {
            // No file to say it in.
        }
    }

    private static String show(String path, Instrumentation inst) {
        try {
            return String.valueOf(read(path, inst));
        } catch (Throwable t) {
            return "(could not be read: " + (t.getCause() != null ? t.getCause() : t) + ")";
        }
    }

    static Object read(String path, Instrumentation inst) throws Exception {
        Object at;
        String rest;
        if (path.equals("mc") || path.startsWith("mc.")) {
            Class<?> mc = find("net.minecraft.client.Minecraft", inst);
            at = mc.getMethod("getInstance").invoke(null);
            rest = path.length() > 2 ? path.substring(3) : "";
        } else {
            int hash = path.indexOf('#');
            if (hash < 0) {
                throw new IllegalArgumentException("a path starts with mc or with Class#member");
            }
            int dot = path.indexOf('.', hash);
            String member = dot < 0 ? path.substring(hash + 1) : path.substring(hash + 1, dot);
            at = step(find(path.substring(0, hash), inst), null, member);
            rest = dot < 0 ? "" : path.substring(dot + 1);
        }
        if (!rest.isEmpty()) {
            for (String name : rest.split("\\.")) {
                if (at == null) {
                    throw new IllegalStateException("null before ." + name);
                }
                at = step(at.getClass(), at, name);
            }
        }
        return at;
    }

    private static Class<?> find(String name, Instrumentation inst) throws ClassNotFoundException {
        for (Class<?> c : inst.getAllLoadedClasses()) {
            if (c.getName().equals(name)) {
                return c;
            }
        }
        throw new ClassNotFoundException(name + " is not loaded in that JVM");
    }

    /** A field or a no-argument method called {@code name}, on {@code type} or a parent; {@code on} null reads a static one. */
    private static Object step(Class<?> type, Object on, String name) throws Exception {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (f.getName().equals(name) && (on != null || Modifier.isStatic(f.getModifiers()))) {
                    f.setAccessible(true);
                    return f.get(on);
                }
            }
            for (Method m : c.getDeclaredMethods()) {
                if (m.getName().equals(name) && m.getParameterCount() == 0 && (on != null || Modifier.isStatic(m.getModifiers()))) {
                    m.setAccessible(true);
                    return m.invoke(on);
                }
            }
        }
        for (Method m : type.getMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == 0 && (on != null || Modifier.isStatic(m.getModifiers()))) {
                return m.invoke(on);
            }
        }
        throw new NoSuchFieldException(type.getName() + " has no field or no-argument method " + name);
    }

    private static void watch(String path, double seconds, String threadName, Instrumentation inst, PrintWriter out) throws Exception {
        Thread watched = null;
        for (Thread t : Thread.getAllStackTraces().keySet()) {
            if (t.getName().equals(threadName)) {
                watched = t;
            }
        }
        if (watched == null) {
            out.println("probe: no thread named " + threadName + " (probe.sh threads lists them)");
            return;
        }
        Map<String, Integer> tally = new LinkedHashMap<>();
        long end = System.nanoTime() + (long) (seconds * 1.0e9);
        int changes = 0;
        String value = String.valueOf(read(path, inst));
        StackTraceElement[] before = watched.getStackTrace();
        while (System.nanoTime() < end) {
            StackTraceElement[] now = watched.getStackTrace();
            String next = String.valueOf(read(path, inst));
            if (next.equals(value)) {
                before = now;
                continue;
            }
            changes++;
            if (changes <= 6) {
                out.println("--- change " + changes + ": " + value + " -> " + next + "; " + threadName + " just BEFORE");
                print(before, out);
                out.println("--- and just AFTER");
                print(now, out);
            }
            for (StackTraceElement[] stack : new StackTraceElement[][] {before, now}) {
                for (int i = 0; i < Math.min(12, stack.length); i++) {
                    tally.merge(stack[i].getClassName() + "." + stack[i].getMethodName(), 1, Integer::sum);
                }
            }
            value = next;
            before = now;
        }
        out.println(path + " changed " + changes + " times in " + seconds + " s; frames seen in the top 12 around a change, most often first:");
        tally.entrySet().stream().sorted((x, y) -> y.getValue() - x.getValue()).limit(40).forEach(e -> out.println(e.getValue() + " " + e.getKey()));
    }

    private static void print(StackTraceElement[] stack, PrintWriter out) {
        for (int i = 0; i < Math.min(22, stack.length); i++) {
            out.println("   " + stack[i]);
        }
    }

    private static void threads(PrintWriter out) {
        Thread.getAllStackTraces().entrySet().stream().sorted((x, y) -> x.getKey().getName().compareTo(y.getKey().getName()))
                .forEach(e -> out.println(e.getKey().getName() + ": " + (e.getValue().length == 0 ? "(no frames)" : e.getValue()[0])));
    }
}
