package com.burgundy.messenger.core.tdlib;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Owns TDLib request correlation and callback lifetime.
 *
 * <p>The class deliberately knows nothing about Android UI classes or TDLib's JNI client. The
 * transport is injected, which keeps request bookkeeping deterministic and unit-testable.</p>
 */
public final class TdLibRequestManager implements AutoCloseable {
    public interface Callback {
        void onResult(JSONObject response);
    }

    public interface Transport {
        void send(int clientId, String jsonRequest) throws Exception;
    }

    public interface ErrorListener {
        void onRequestError(String function, String message, Throwable cause);
    }

    private static final long DEFAULT_TIMEOUT_SECONDS = 60;

    private final AtomicLong nextExtra = new AtomicLong(1);
    private final Map<String, PendingRequest> pending = new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduler;
    private final Transport transport;
    private final ErrorListener errorListener;
    private final long timeoutSeconds;
    private volatile boolean closed;

    private static final class PendingRequest {
        final String function;
        final Callback callback;
        volatile ScheduledFuture<?> timeout;

        PendingRequest(String function, Callback callback) {
            this.function = function;
            this.callback = callback;
        }
    }

    public TdLibRequestManager(Transport transport, ErrorListener errorListener) {
        this(transport, errorListener, DEFAULT_TIMEOUT_SECONDS);
    }

    /** Constructor with a configurable timeout, primarily for deterministic tests. */
    public TdLibRequestManager(Transport transport, ErrorListener errorListener, long timeoutSeconds) {
        if (transport == null) throw new IllegalArgumentException("transport is required");
        if (timeoutSeconds < 1) throw new IllegalArgumentException("timeoutSeconds must be positive");
        this.transport = transport;
        this.errorListener = errorListener;
        this.timeoutSeconds = timeoutSeconds;
        ThreadFactory factory = runnable -> {
            Thread thread = new Thread(runnable, "Burgundy-TDLib-RequestTimeouts");
            thread.setDaemon(true);
            return thread;
        };
        this.scheduler = Executors.newSingleThreadScheduledExecutor(factory);
    }

    /**
     * Sends one TDLib function. The returned @extra can be used for diagnostics; a null return
     * means the request was rejected before transport submission.
     */
    public String send(int clientId, String function, JSONObject parameters, Callback callback) {
        if (closed) {
            failCallback(callback, error(503, "TDLib request manager is closed"));
            notifyError(function, "TDLib request manager is closed", null);
            return null;
        }
        if (clientId < 0) {
            failCallback(callback, error(503, "TDLib client is not ready"));
            notifyError(function, "TDLib client is not ready", null);
            return null;
        }

        final String extra = Long.toString(nextExtra.getAndIncrement());
        final JSONObject request = new JSONObject();
        try {
            request.put("@type", function);
            if (parameters != null) {
                JSONArray names = parameters.names();
                if (names != null) {
                    for (int i = 0; i < names.length(); i++) {
                        String name = names.getString(i);
                        request.put(name, parameters.get(name));
                    }
                }
            }
            request.put("@extra", extra);

            if (callback != null) {
                PendingRequest entry = new PendingRequest(function, callback);
                pending.put(extra, entry);
                entry.timeout = scheduler.schedule(() -> expire(extra), timeoutSeconds,
                        TimeUnit.SECONDS);
            }

            transport.send(clientId, request.toString());
            return extra;
        } catch (Exception | LinkageError failure) {
            PendingRequest removed = pending.remove(extra);
            cancelTimeout(removed);
            Callback failedCallback = removed == null ? callback : removed.callback;
            failCallback(failedCallback, error(500, "Request could not be sent"));
            notifyError(function, "Request could not be sent", failure);
            return null;
        }
    }

    /** Delivers a response to the callback registered for its @extra, if any. */
    public boolean onResponse(JSONObject response) {
        if (response == null || !response.has("@extra")) return false;
        String extra = String.valueOf(response.opt("@extra"));
        PendingRequest entry = pending.remove(extra);
        if (entry == null) return false;
        cancelTimeout(entry);
        try {
            entry.callback.onResult(response);
        } catch (RuntimeException callbackFailure) {
            notifyError(entry.function, "TDLib response callback failed", callbackFailure);
        }
        return true;
    }

    public int pendingCount() {
        return pending.size();
    }

    private void expire(String extra) {
        PendingRequest entry = pending.remove(extra);
        if (entry == null) return;
        entry.timeout = null;
        failCallback(entry.callback, error(408, "Request timed out"));
        notifyError(entry.function, "Request timed out", null);
    }

    private void cancelTimeout(PendingRequest entry) {
        if (entry == null) return;
        ScheduledFuture<?> timeout = entry.timeout;
        entry.timeout = null;
        if (timeout != null) timeout.cancel(false);
    }

    private void failCallback(Callback callback, JSONObject failure) {
        if (callback == null) return;
        try {
            callback.onResult(failure);
        } catch (RuntimeException callbackFailure) {
            notifyError("callback", "TDLib failure callback failed", callbackFailure);
        }
    }

    private void notifyError(String function, String message, Throwable cause) {
        if (errorListener == null) return;
        try {
            errorListener.onRequestError(function == null ? "unknown" : function,
                    message == null ? "Request failed" : message, cause);
        } catch (RuntimeException ignored) {
            // Error reporting must never terminate the TDLib receive loop or timeout thread.
        }
    }

    private static JSONObject error(int code, String message) {
        JSONObject result = new JSONObject();
        try {
            result.put("@type", "error");
            result.put("code", code);
            result.put("message", message);
        } catch (Exception ignored) {
            // These fixed, valid JSON fields cannot normally fail to serialize.
        }
        return result;
    }

    @Override public void close() {
        if (closed) return;
        closed = true;
        for (PendingRequest entry : pending.values()) cancelTimeout(entry);
        pending.clear();
        scheduler.shutdownNow();
    }
}
