package com.burgundy.messenger.core.tdlib;

import org.json.JSONObject;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/** Routes TDLib updates by their JSON constructor without coupling routing to Android UI. */
public final class TdLibUpdateDispatcher {
    public interface Handler {
        void handle(JSONObject update) throws Exception;
    }

    private final Map<String, Handler> handlers = new HashMap<>();
    private boolean frozen;

    public synchronized void register(Handler handler, String... updateTypes) {
        if (frozen) throw new IllegalStateException("Update dispatcher is already frozen");
        if (handler == null) throw new IllegalArgumentException("handler is required");
        if (updateTypes == null || updateTypes.length == 0) {
            throw new IllegalArgumentException("at least one update type is required");
        }
        for (String updateType : updateTypes) {
            if (updateType == null || updateType.trim().isEmpty()) {
                throw new IllegalArgumentException("update type must not be empty");
            }
            if (handlers.putIfAbsent(updateType, handler) != null) {
                throw new IllegalArgumentException("duplicate TDLib update handler: " + updateType);
            }
        }
    }

    /** Stops registration and makes the routing table immutable. */
    public synchronized void freeze() {
        frozen = true;
    }

    /** Returns true when a handler existed. Unknown future TDLib update types are safely ignored. */
    public boolean dispatch(JSONObject update) throws Exception {
        if (update == null) return false;
        Handler handler;
        synchronized (this) {
            frozen = true;
            handler = handlers.get(update.optString("@type"));
        }
        if (handler == null) return false;
        handler.handle(update);
        return true;
    }

    public synchronized int registeredTypeCount() {
        return handlers.size();
    }

    public synchronized Map<String, Handler> snapshotHandlers() {
        return Collections.unmodifiableMap(new HashMap<>(handlers));
    }
}
