package de.praxis.claim.adapter.out.messaging;

import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.propagation.TextMapGetter;
import io.opentelemetry.context.propagation.TextMapPropagator;

import java.util.HashMap;
import java.util.Map;

/**
 * Keeps the trace intact across the outbox (ADR-0007): the W3C traceparent of the writing request is stored
 * with the row and restored when the relay sends it. Without the OpenTelemetry agent this is a no-op.
 */
final class TraceContext {

    private static final String TRACEPARENT = "traceparent";
    private static final TextMapGetter<Map<String, String>> GETTER = new TextMapGetter<>() {
        @Override
        public Iterable<String> keys(Map<String, String> carrier) {
            return carrier.keySet();
        }

        @Override
        public String get(Map<String, String> carrier, String key) {
            return carrier == null ? null : carrier.get(key);
        }
    };

    private TraceContext() {
    }

    static String currentTraceparent() {
        Map<String, String> carrier = new HashMap<>();
        propagator().inject(Context.current(), carrier, Map::put);
        return carrier.get(TRACEPARENT);
    }

    static Context restore(String traceparent) {
        if (traceparent == null) {
            return Context.current();
        }
        return propagator().extract(Context.current(), Map.of(TRACEPARENT, traceparent), GETTER);
    }

    private static TextMapPropagator propagator() {
        return GlobalOpenTelemetry.getPropagators().getTextMapPropagator();
    }
}
