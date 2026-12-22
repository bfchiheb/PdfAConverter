package tn.technes.pdfaconverter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

final class ProcessRunner {
    static final int DEFAULT_MAX_CAPTURED_BYTES = 1024 * 1024;
    private static final Duration DRAIN_GRACE = Duration.ofSeconds(5);

    private ProcessRunner() {
    }

    static final class Result {
        final int exitCode;
        final String stdout;
        final String stderr;
        final boolean timedOut;

        Result(int exitCode, String stdout, String stderr, boolean timedOut) {
            this.exitCode = exitCode;
            this.stdout = stdout;
            this.stderr = stderr;
            this.timedOut = timedOut;
        }

        boolean succeeded() {
            return !timedOut && exitCode == 0;
        }
    }

    static Result run(List<String> command, Duration timeout) {
        return run(command, timeout, DEFAULT_MAX_CAPTURED_BYTES);
    }

    static Result run(List<String> command, Duration timeout, int maxCapturedBytes) {
        Process process;
        try {
            process = new ProcessBuilder(command).start();
        } catch (IOException e) {
            throw new PdfAException(PdfAErrorCode.GHOSTSCRIPT_FAILED,
                "Failed to launch Ghostscript (" + command.get(0) + "): " + e.getMessage(), e);
        }

        ExecutorService executor = Executors.newFixedThreadPool(2, daemonThreadFactory());
        Future<byte[]> stdout = executor.submit(
            new StreamDrainer(process.getInputStream(), maxCapturedBytes));
        Future<byte[]> stderr = executor.submit(
            new StreamDrainer(process.getErrorStream(), maxCapturedBytes));
        try {
            boolean finished;
            try {
                finished = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                destroyTree(process, true);
                Thread.currentThread().interrupt();
                throw new PdfAException(PdfAErrorCode.GHOSTSCRIPT_FAILED,
                    "Interrupted while waiting for Ghostscript", e);
            }

            if (!finished) {
                destroyTree(process, false);
                try {
                    if (!process.waitFor(2, TimeUnit.SECONDS)) {
                        destroyTree(process, true);
                        process.waitFor(2, TimeUnit.SECONDS);
                    }
                } catch (InterruptedException e) {
                    destroyTree(process, true);
                    Thread.currentThread().interrupt();
                    throw new PdfAException(PdfAErrorCode.GHOSTSCRIPT_FAILED,
                        "Interrupted while stopping Ghostscript", e);
                }
                awaitDrain(stdout);
                awaitDrain(stderr);
                return new Result(-1, "", "Ghostscript timed out after " + timeout, true);
            }

            byte[] outBytes = awaitDrain(stdout);
            byte[] errBytes = awaitDrain(stderr);
            return new Result(process.exitValue(), decode(outBytes), decode(errBytes), false);
        } finally {
            executor.shutdownNow();
        }
    }

    private static void destroyTree(Process process, boolean forcibly) {
        process.descendants().forEach(handle -> {
            if (forcibly) {
                handle.destroyForcibly();
            } else {
                handle.destroy();
            }
        });
        if (forcibly) {
            process.destroyForcibly();
        } else {
            process.destroy();
        }
    }

    private static byte[] awaitDrain(Future<byte[]> future) {
        try {
            return future.get(DRAIN_GRACE.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new byte[0];
        } catch (ExecutionException | TimeoutException e) {
            future.cancel(true);
            return new byte[0];
        }
    }

    private static String decode(byte[] bytes) {
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static ThreadFactory daemonThreadFactory() {
        return runnable -> {
            Thread thread = new Thread(runnable, "pdfa-process-output");
            thread.setDaemon(true);
            return thread;
        };
    }

    private static final class StreamDrainer implements Callable<byte[]> {
        private final InputStream input;
        private final int maxBytes;

        StreamDrainer(InputStream input, int maxBytes) {
            this.input = input;
            this.maxBytes = maxBytes;
        }

        @Override
        public byte[] call() throws IOException {
            ByteArrayOutputStream captured = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            boolean truncated = false;
            try (InputStream stream = input) {
                int read;
                while ((read = stream.read(buffer)) != -1) {
                    int remaining = maxBytes - captured.size();
                    if (remaining > 0) {
                        int toWrite = Math.min(read, remaining);
                        captured.write(buffer, 0, toWrite);
                        if (toWrite < read) {
                            truncated = true;
                        }
                    } else {
                        truncated = true;
                    }
                }
            }
            if (truncated) {
                captured.write("... (output truncated)".getBytes(StandardCharsets.UTF_8));
            }
            return captured.toByteArray();
        }
    }
}
