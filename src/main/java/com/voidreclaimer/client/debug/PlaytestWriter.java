package com.voidreclaimer.client.debug;

import java.io.IOException;
import java.io.Writer;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * The play-test recorder's one writer thread ({@link PlaytestRecorder}; the owner, 2026-12-11: the recorder never touches the disk on the
 * render or client tick thread). The game threads only {@link #csv} or {@link #event} a finished line into a queue; this daemon thread,
 * "void_reclaimer-client-record", opens both files (through the suppliers given), writes every line, flushes every {@code flushMs} and at
 * each {@link #flushSoon}, and closes them on {@link #finish}, which waits at most its bound for the queue to drain. Pure of the game, so a
 * test drives it with string writers.
 */
public final class PlaytestWriter {
    /** Which file a queued line goes to, or a flush or the end. */
    private record Item(int kind, String line) {}

    private static final int CSV = 0;
    private static final int EVENT = 1;
    private static final int FLUSH = 2;
    private static final int END = 3;

    private final LinkedBlockingQueue<Item> queue = new LinkedBlockingQueue<>();
    private final Thread thread;
    private final long flushMs;
    private volatile String failure;

    /** Starts the thread, which opens {@code csv} and {@code events} first; a failure to open is kept ({@link #failure}) and ends it. */
    public PlaytestWriter(Supplier<Writer> csv, Supplier<Writer> events, long flushMs) {
        this.flushMs = flushMs;
        this.thread = new Thread(() -> run(csv, events), "void_reclaimer-client-record");
        this.thread.setDaemon(true);
        this.thread.start();
    }

    public void csv(String line) {
        queue.add(new Item(CSV, line));
    }

    public void event(String line) {
        queue.add(new Item(EVENT, line));
    }

    /** Has the thread flush what it has written so far, as soon as it gets here (a mark, so a crash right after keeps it). */
    public void flushSoon() {
        queue.add(new Item(FLUSH, null));
    }

    /** Why the files could not be opened or written, or null. */
    public String failure() {
        return failure;
    }

    /** Ends the thread after the lines queued so far, waiting at most {@code waitMs}; whether it ended in that time. */
    public boolean finish(long waitMs) {
        queue.add(new Item(END, null));
        try {
            thread.join(waitMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return !thread.isAlive();
    }

    private void run(Supplier<Writer> csvOpener, Supplier<Writer> eventsOpener) {
        Writer csv = null;
        Writer events = null;
        try {
            csv = csvOpener.get();
            events = eventsOpener.get();
            long lastFlush = System.currentTimeMillis();
            while (true) {
                Item item = queue.poll(flushMs, TimeUnit.MILLISECONDS);
                if (item != null && item.kind == END) {
                    break;
                }
                if (item != null && item.kind != FLUSH) {
                    Writer to = item.kind == CSV ? csv : events;
                    to.write(item.line);
                    to.write('\n');
                }
                long now = System.currentTimeMillis();
                if (item == null || item.kind == FLUSH || now - lastFlush >= flushMs) {
                    csv.flush();
                    events.flush();
                    lastFlush = now;
                }
            }
        } catch (RuntimeException | IOException e) {
            failure = String.valueOf(e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            close(csv);
            close(events);
            queue.clear();
        }
    }

    private void close(Writer writer) {
        if (writer == null) {
            return;
        }
        try {
            writer.close();
        } catch (IOException e) {
            if (failure == null) {
                failure = String.valueOf(e.getMessage());
            }
        }
    }
}
