package micronaut.client;

import io.micronaut.context.event.BeanCreatedEvent;
import io.micronaut.context.event.BeanCreatedEventListener;
import io.micronaut.kubernetes.client.openapi.watcher.api.CoreV1ApiWatcher;
import jakarta.inject.Singleton;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Counts how often the watcher is asked to watch the secrets, whether or not the watch has connected yet.
 */
@Singleton
public class WatcherCalls implements BeanCreatedEventListener<CoreV1ApiWatcher> {

    private final AtomicInteger secrets = new AtomicInteger();

    /**
     * @return How often the secrets of a namespace were asked for
     */
    public int secrets() {
        return secrets.get();
    }

    @Override
    public CoreV1ApiWatcher onCreated(BeanCreatedEvent<CoreV1ApiWatcher> event) {
        CoreV1ApiWatcher watcher = event.getBean();
        return (CoreV1ApiWatcher) Proxy.newProxyInstance(CoreV1ApiWatcher.class.getClassLoader(), new Class<?>[] {CoreV1ApiWatcher.class}, (proxy, method, arguments) -> {
            if (method.getName().equals("listNamespacedSecret")) {
                secrets.incrementAndGet();
            }
            try {
                return method.invoke(watcher, arguments);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        });
    }
}
