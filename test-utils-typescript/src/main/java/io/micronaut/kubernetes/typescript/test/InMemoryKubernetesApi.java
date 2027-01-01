/*
 * Copyright 2017-2026 original authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.micronaut.kubernetes.typescript.test;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * The part of the Kubernetes API that the samples use: it stores objects in memory, lists and watches them.
 * It stands in for a cluster, so that informers and reconcilers of the samples can run in a unit test.
 */
public final class InMemoryKubernetesApi {

    /**
     * The namespace that the clients use.
     */
    public static final String NAMESPACE = "default";

    // as the real API does, a watch ends after some time, and its client opens another
    private static final long WATCH_NANOS = TimeUnit.SECONDS.toNanos(60);

    private static final ObjectMapper JSON = new ObjectMapper();

    private static final Map<String, String> KINDS = Map.of(
        "pods", "Pod",
        "configmaps", "ConfigMap",
        "secrets", "Secret",
        "leases", "Lease",
        "customobjects", "CustomObject"
    );

    private static final InMemoryKubernetesApi INSTANCE = new InMemoryKubernetesApi();

    private final HttpServer server;
    private final Path kubeConfig;
    private final Map<String, ObjectNode> objects = new TreeMap<>();
    private final List<Event> events = new ArrayList<>();
    private final List<String> requests = new ArrayList<>();
    private final Map<String, Integer> watches = new HashMap<>();
    private final Set<String> failing = new HashSet<>();
    private long version;

    private InMemoryKubernetesApi() {
        try {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            // a watch keeps its thread while it is open
            server.setExecutor(Executors.newCachedThreadPool(task -> {
                Thread thread = new Thread(task, "in-memory-kubernetes-api");
                thread.setDaemon(true);
                return thread;
            }));
            server.createContext("/", this::handle);
            server.start();
            // Gradle runs the tests in the directory of the project
            Path directory = Files.createDirectories(Path.of("build", "tmp").toAbsolutePath());
            kubeConfig = Files.createTempFile(directory, "kube-config", ".yml");
            kubeConfig.toFile().deleteOnExit();
            Files.writeString(kubeConfig, """
                apiVersion: v1
                kind: Config
                clusters:
                  - name: in-memory
                    cluster:
                      server: http://localhost:%d
                users:
                  - name: test
                    user:
                      token: test
                contexts:
                  - name: in-memory
                    context:
                      cluster: in-memory
                      user: test
                current-context: in-memory
                """.formatted(server.getAddress().getPort()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * @return The URL of the API
     */
    public static String url() {
        return "http://localhost:" + INSTANCE.server.getAddress().getPort();
    }

    /**
     * @return The file that tells a client how to reach the API
     */
    public static Path kubeConfig() {
        return INSTANCE.kubeConfig;
    }

    /**
     * Creates or replaces an object.
     *
     * @param collection The path of the collection, for example {@code /api/v1/namespaces/default/configmaps}
     * @param json       The object, with its name in the metadata
     */
    public static void put(String collection, String json) {
        INSTANCE.store(collection, (ObjectNode) JSON.readTree(json));
    }

    /**
     * Reads an object.
     *
     * @param path The path of the object
     * @return The JSON of the object, or {@code null} if there is none
     */
    public static @Nullable String get(String path) {
        synchronized (INSTANCE) {
            ObjectNode object = INSTANCE.objects.get(path);
            return object == null ? null : object.toString();
        }
    }

    /**
     * Deletes an object.
     *
     * @param path The path of the object
     */
    public static void delete(String path) {
        INSTANCE.remove(path);
    }

    /**
     * @param path The path of a collection or an object
     * @return How many requests the API has received for the path
     */
    public static int requests(String path) {
        synchronized (INSTANCE) {
            return (int) INSTANCE.requests.stream().filter(path::equals).count();
        }
    }

    /**
     * @param collection The path of a collection
     * @return How many watches of the collection are open
     */
    public static int watches(String collection) {
        synchronized (INSTANCE) {
            return INSTANCE.watches.getOrDefault(collection, 0);
        }
    }

    /**
     * Refuses the next update of an object that a client sends.
     *
     * @param path The path of the object
     */
    public static void failNextUpdate(String path) {
        synchronized (INSTANCE) {
            INSTANCE.failing.add(path);
        }
    }

    private synchronized boolean fails(String path) {
        return failing.remove(path);
    }

    private synchronized ObjectNode store(String collection, ObjectNode object) {
        ObjectNode metadata = object.withObject("/metadata");
        String path = collection + "/" + metadata.path("name").asString();
        String[] segments = collection.split("/");
        String resource = segments[segments.length - 1];
        object.put("kind", KINDS.get(resource));
        object.put("apiVersion", apiVersion(collection));
        int namespaces = List.of(segments).indexOf("namespaces");
        if (namespaces >= 0) {
            metadata.put("namespace", segments[namespaces + 1]);
        }
        metadata.put("resourceVersion", Long.toString(++version));
        String type = objects.put(path, object.deepCopy()) == null ? "ADDED" : "MODIFIED";
        events.add(new Event(version, collection, type, object.deepCopy()));
        notifyAll();
        return object;
    }

    private synchronized @Nullable ObjectNode remove(String path) {
        ObjectNode object = objects.remove(path);
        if (object != null) {
            object.withObject("/metadata").put("resourceVersion", Long.toString(++version));
            events.add(new Event(version, path.substring(0, path.lastIndexOf('/')), "DELETED", object));
            notifyAll();
        }
        return object;
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            String path = exchange.getRequestURI().getPath();
            String query = exchange.getRequestURI().getQuery();
            String last = path.substring(path.lastIndexOf('/') + 1);
            synchronized (this) {
                requests.add(path);
            }
            byte[] body = exchange.getRequestBody().readAllBytes();
            if (path.equals("/api")) {
                ObjectNode versions = JSON.createObjectNode().put("kind", "APIVersions");
                versions.putArray("versions").add("v1");
                versions.putArray("serverAddressByClientCIDRs");
                respond(exchange, 200, versions);
            } else if (path.equals("/apis")) {
                ObjectNode groups = JSON.createObjectNode().put("kind", "APIGroupList").put("apiVersion", "v1");
                groups.putArray("groups");
                respond(exchange, 200, groups);
            } else if (path.equals("/api/v1")) {
                respond(exchange, 200, resources());
            } else if (query != null && query.contains("watch=true")) {
                watch(exchange, path, query);
            } else {
                switch (exchange.getRequestMethod()) {
                    case "GET" -> respond(exchange, KINDS.containsKey(last) ? list(path) : find(path));
                    case "POST" -> respond(exchange, 201, store(path, (ObjectNode) JSON.readTree(body)));
                    case "PUT" -> {
                        if (fails(path)) {
                            respond(exchange, 500, status("InternalError", 500));
                        } else {
                            respond(exchange, 200,
                                store(path.substring(0, path.lastIndexOf('/')), (ObjectNode) JSON.readTree(body)));
                        }
                    }
                    case "DELETE" -> respond(exchange, remove(path));
                    default -> respond(exchange, null);
                }
            }
        }
    }

    private synchronized ObjectNode list(String collection) {
        String resource = collection.substring(collection.lastIndexOf('/') + 1);
        ObjectNode list = JSON.createObjectNode()
            .put("kind", KINDS.get(resource) + "List")
            .put("apiVersion", apiVersion(collection));
        list.putObject("metadata").put("resourceVersion", Long.toString(version));
        ArrayNode items = list.putArray("items");
        objects.forEach((path, object) -> {
            if (path.startsWith(collection + "/")) {
                items.add(object.deepCopy());
            }
        });
        return list;
    }

    private synchronized @Nullable ObjectNode find(String path) {
        ObjectNode object = objects.get(path);
        return object == null ? null : object.deepCopy();
    }

    private void watch(HttpExchange exchange, String collection, String query) throws IOException {
        long seen = -1;
        for (String parameter : query.split("&")) {
            if (parameter.startsWith("resourceVersion=") && !parameter.endsWith("=")) {
                seen = Long.parseLong(parameter.substring(parameter.indexOf('=') + 1));
            }
        }
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, 0);
        OutputStream stream = exchange.getResponseBody();
        stream.flush();
        opened(collection, 1);
        try {
            if (seen < 0) {
                // without a version, a watch starts with the objects there are
                ObjectNode current = list(collection);
                seen = current.path("metadata").path("resourceVersion").asLong();
                for (JsonNode object : current.path("items")) {
                    write(stream, "ADDED", object);
                }
            }
            long end = System.nanoTime() + WATCH_NANOS;
            while (System.nanoTime() < end) {
                for (Event event : eventsAfter(seen, end)) {
                    seen = event.version();
                    if (event.collection().equals(collection)) {
                        write(stream, event.type(), event.object());
                    }
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            opened(collection, -1);
        }
    }

    private synchronized void opened(String collection, int change) {
        watches.merge(collection, change, Integer::sum);
    }

    private static void write(OutputStream stream, String type, JsonNode object) throws IOException {
        ObjectNode json = JSON.createObjectNode().put("type", type);
        json.set("object", object);
        stream.write((json + "\n").getBytes(StandardCharsets.UTF_8));
        stream.flush();
    }

    private synchronized List<Event> eventsAfter(long seen, long end) throws InterruptedException {
        while (version <= seen && System.nanoTime() < end) {
            TimeUnit.NANOSECONDS.timedWait(this, end - System.nanoTime());
        }
        return events.stream().filter(event -> event.version() > seen).toList();
    }

    private static ObjectNode resources() {
        ObjectNode resources = JSON.createObjectNode()
            .put("kind", "APIResourceList")
            .put("groupVersion", "v1");
        ArrayNode list = resources.putArray("resources");
        for (String resource : List.of("pods", "configmaps", "secrets")) {
            ObjectNode entry = list.addObject()
                .put("name", resource)
                .put("singularName", "")
                .put("namespaced", true)
                .put("kind", KINDS.get(resource));
            entry.putArray("verbs").add("get").add("list").add("watch");
        }
        return resources;
    }

    private static String apiVersion(String path) {
        String[] segments = path.split("/");
        return segments[1].equals("api") ? segments[2] : segments[2] + "/" + segments[3];
    }

    private static void respond(HttpExchange exchange, @Nullable ObjectNode object) throws IOException {
        if (object != null) {
            respond(exchange, 200, object);
        } else {
            respond(exchange, 404, status("NotFound", 404));
        }
    }

    private static ObjectNode status(String reason, int code) {
        return JSON.createObjectNode()
            .put("kind", "Status")
            .put("apiVersion", "v1")
            .put("status", "Failure")
            .put("reason", reason)
            .put("code", code);
    }

    private static void respond(HttpExchange exchange, int status, JsonNode json) throws IOException {
        byte[] bytes = json.toString().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    private record Event(long version, String collection, String type, ObjectNode object) {
    }
}
