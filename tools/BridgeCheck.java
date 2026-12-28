package uk.co.getkord;

import java.lang.reflect.Proxy;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/** Uses each distribution's own API and real Cumulus implementation, with a simulated session. */
public final class BridgeCheck {
    public static void main(String[] args) throws Exception {
        check(Bedrock.Source.GEYSER, Path.of(args[0]));
        check(Bedrock.Source.FLOODGATE, Path.of(args[1]));
    }

    static void check(Bedrock.Source source, Path path) throws Exception {
        var id = UUID.randomUUID();
        try (var loader = new URLClassLoader(new URL[]{path.toUri().toURL()}, BridgeCheck.class.getClassLoader())) {
            Class<?> api = loader.loadClass(source.api);
            api.getMethod(source.accessor);
            var sent = new AtomicReference<>();
            Object connection = Proxy.newProxyInstance(loader, new Class<?>[]{api}, (proxy, method, args) -> {
                if (method.getName().equals(source.query)) return id.equals(args[0]);
                if (method.getName().equals("sendForm") && id.equals(args[0])) {
                    sent.set(args[1]);
                    return true;
                }
                throw new AssertionError("Unexpected call " + method);
            });
            var bridge = new Bedrock.Hook(source, loader, api, connection,
                    message -> { throw new AssertionError(message); });
            if (!bridge.identifies(id) || bridge.identifies(UUID.randomUUID()))
                throw new AssertionError("Incorrect identity");
            var answer = new AtomicReference<String>();
            if (!bridge.show(id, "river", List.of("sand", "river", "moon"), answer::set))
                throw new AssertionError("Failed to present form");
            var formType = loader.loadClass("org.geysermc.cumulus.form.SimpleForm");
            if (((List<?>) formType.getMethod("buttons").invoke(sent.get())).size() != 3)
                throw new AssertionError("Missing form buttons");
            var responseType = loader.loadClass("org.geysermc.cumulus.response.SimpleFormResponse");
            Object click = Proxy.newProxyInstance(loader, new Class<?>[]{responseType},
                    (proxy, method, args) -> 1);
            var resultType = loader.loadClass("org.geysermc.cumulus.response.result.FormResponseResult");
            var result = resultType.getMethod("valid", loader.loadClass("org.geysermc.cumulus.response.FormResponse"))
                    .invoke(null, click);
            loader.loadClass("org.geysermc.cumulus.form.impl.FormImpl").getMethod("callResultHandler", resultType)
                    .invoke(sent.get(), result);
            if (!"river".equals(answer.get())) throw new AssertionError("Wrong form response");
            System.out.println(source.plugin + " UUID lookup, form creation and response OK");
        }
    }
}
