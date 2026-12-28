package uk.co.getkord;

import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Function;

/** Keep each optional bridge's API and Cumulus forms in its own plugin class loader. */
final class Bedrock {
    enum Source {
        FLOODGATE("floodgate", "org.geysermc.floodgate.api.FloodgateApi", "getInstance", "isFloodgatePlayer"),
        GEYSER("Geyser-Spigot", "org.geysermc.geyser.api.GeyserApi", "api", "isBedrockPlayer");

        final String plugin, api, accessor, query;
        Source(String plugin, String api, String accessor, String query) {
            this.plugin = plugin;
            this.api = api;
            this.accessor = accessor;
            this.query = query;
        }
    }

    interface Bridge {
        String name();
        boolean identifies(UUID id);
        boolean show(UUID id, String requested, List<String> words, Consumer<String> answer);
    }

    private final List<Bridge> bridges;
    Bedrock(List<Bridge> bridges) { this.bridges = List.copyOf(bridges); }

    static Bedrock discover(Function<String, ClassLoader> resolver, Consumer<String> warn) {
        var loaded = new java.util.ArrayList<Bridge>();
        for (Source source : Source.values()) {
            ClassLoader loader = resolver.apply(source.plugin);
            if (loader == null) continue;
            try {
                Class<?> type = Class.forName(source.api, true, loader);
                Object instance = type.getMethod(source.accessor).invoke(null);
                if (instance == null) throw new IllegalStateException("API unavailable");
                loaded.add(new Hook(source, loader, type, instance, warn));
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                warn.accept("Cannot connect to " + source.plugin + " (" + e.getClass().getSimpleName() + ")");
            }
        }
        return new Bedrock(loaded);
    }

    Bridge identify(UUID id) {
        for (Bridge bridge : bridges) if (bridge.identifies(id)) return bridge;
        return null; // Never trust a name, UUID prefix or client brand as an exemption.
    }

    String status() {
        return bridges.isEmpty() ? "Java only • no local bridge detected"
                : "Crossplay • " + String.join(" + ", bridges.stream().map(Bridge::name).toList());
    }

    static final class Hook implements Bridge {
        private final Source source;
        private final ClassLoader loader;
        private final Class<?> api;
        private final Object instance;
        private final Method identify;
        private final Consumer<String> warning;
        private final AtomicBoolean warned = new AtomicBoolean();

        Hook(Source source, ClassLoader loader, Class<?> api, Object instance, Consumer<String> warning)
                throws NoSuchMethodException {
            this.source = source;
            this.loader = loader;
            this.api = api;
            this.instance = instance;
            this.warning = warning;
            identify = api.getMethod(source.query, UUID.class);
        }

        @Override public String name() { return source.plugin; }
        @Override public boolean identifies(UUID id) {
            try {
                return Boolean.TRUE.equals(identify.invoke(instance, id));
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                report("player lookup", e);
                return false;
            }
        }

        private void report(String feature, Throwable e) {
            if (warned.compareAndSet(false, true))
                warning.accept(name() + " " + feature + " unavailable (" + e.getClass().getSimpleName() + ")");
        }

        private Class<?> cumulus(String type) throws ClassNotFoundException {
            return Class.forName("org.geysermc.cumulus." + type, true, loader);
        }

        @Override public boolean show(UUID id, String requested, List<String> words, Consumer<String> answer) {
            try {
                Class<?> simple = cumulus("form.SimpleForm");
                Class<?> builderType = cumulus("form.SimpleForm$Builder");
                Object form = simple.getMethod("builder").invoke(null);
                builderType.getMethod("title", String.class).invoke(form, "Kord • Join check");
                builderType.getMethod("content", String.class).invoke(form, "Select the word " + requested + ".");
                Method add = builderType.getMethod("button", String.class);
                for (String word : words) add.invoke(form, word);
                Method clicked = cumulus("response.SimpleFormResponse").getMethod("clickedButtonId");
                Consumer<Object> callback = response -> {
                    try {
                        int index = (int) clicked.invoke(response);
                        if (index >= 0 && index < words.size()) answer.accept(words.get(index));
                    } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                        report("form response", e);
                    }
                };
                builderType.getMethod("validResultHandler", Consumer.class).invoke(form, callback);
                Object built = builderType.getMethod("build").invoke(form);
                return Boolean.TRUE.equals(api.getMethod("sendForm", UUID.class, cumulus("form.Form"))
                        .invoke(instance, id, built));
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                report("join form", e);
                return false; // The text command remains available.
            }
        }
    }
}
