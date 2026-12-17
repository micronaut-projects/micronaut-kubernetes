/*
 * Copyright 2017-2025 original authors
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
package io.micronaut.kubernetes.client.openapi.operator.controller;

import io.micronaut.kubernetes.client.openapi.common.KubernetesObject;
import io.micronaut.kubernetes.client.openapi.informer.cache.Store;
import io.micronaut.kubernetes.client.openapi.informer.handler.ResourceEventHandler;
import io.micronaut.kubernetes.client.openapi.model.V1ObjectMeta;
import io.micronaut.kubernetes.client.openapi.operator.controller.reconciler.Request;
import io.micronaut.kubernetes.client.openapi.operator.workqueue.WorkQueue;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/**
 * Resource event handler implementation which creates {@link Request} instances from informer events
 * and push it to the controller working queue.
 *
 * @param <ApiType> kubernetes api type
 */
final class ControllerResourceEventHandler<ApiType extends KubernetesObject> implements ResourceEventHandler<ApiType> {

    private static final Logger LOG = LoggerFactory.getLogger(ControllerResourceEventHandler.class);

    private final WorkQueue<Request> workQueue;
    @Nullable
    private final Predicate<ApiType> onAddFilterPredicate;
    @Nullable
    private final BiPredicate<ApiType, ApiType> onUpdateFilterPredicate;
    @Nullable
    private final BiPredicate<ApiType, Boolean> onDeleteFilterPredicate;
    // Replay and live callbacks share filters. Leadership changes must not wait for user code.
    private final Object filterLock = new Object();
    private int pendingWrites;
    private final AtomicReference<@Nullable Object> activeSession = new AtomicReference<>();

    ControllerResourceEventHandler(WorkQueue<Request> workQueue,
                                   @Nullable Predicate<ApiType> onAddFilterPredicate,
                                   @Nullable BiPredicate<ApiType, ApiType> onUpdateFilterPredicate,
                                   @Nullable BiPredicate<ApiType, Boolean> onDeleteFilterPredicate) {
        this.workQueue = workQueue;
        this.onAddFilterPredicate = onAddFilterPredicate;
        this.onUpdateFilterPredicate = onUpdateFilterPredicate;
        this.onDeleteFilterPredicate = onDeleteFilterPredicate;
    }

    void enable(Object session) {
        activeSession.set(session);
    }

    void disable() {
        activeSession.set(null);
    }

    /**
     * Wait for a write admitted by the previous leader before reopening the shared queue.
     * Shutdown can close the queue and interrupt its workers while that write is blocked.
     */
    synchronized void awaitPendingWrites() throws InterruptedException {
        while (pendingWrites > 0) {
            wait();
        }
    }

    /**
     * Delivers the cached resources as adds for this leadership session.
     * As with live events, a failing user filter only skips the resource it was evaluating.
     *
     * @param session the leadership session that started this controller
     * @param cache the informer's resource cache
     * @return retries for keys that changed during filtering, to run after all informers have had a first pass
     */
    List<BooleanSupplier> replay(Object session, Store<ApiType> cache) {
        List<BooleanSupplier> retries = new ArrayList<>();
        for (String key : cache.listKeys()) {
            if (session != activeSession.get()) {
                break;
            }
            if (!replayIfCurrent(session, cache, key)) {
                retries.add(() -> replayIfCurrent(session, cache, key));
            }
        }
        return retries;
    }

    private boolean replayIfCurrent(Object session, Store<ApiType> cache, String key) {
        try {
            synchronized (filterLock) {
                ApiType current = cache.getByKey(key);
                if (current == null || session != activeSession.get()) {
                    return true;
                }
                boolean accepted = acceptsAdd(current);
                if (!isCurrent(current, cache.getByKey(key))) {
                    return false;
                }
                if (accepted) {
                    add(current, session);
                }
                return true;
            }
        } catch (RuntimeException e) {
            LOG.error("Failed to handle cached resource {} on controller startup", key, e);
            return true;
        }
    }

    private boolean isCurrent(ApiType snapshot, @Nullable ApiType current) {
        if (snapshot == current) {
            return true;
        }
        // A relist can replace the cached instance with the same Kubernetes resource version.
        V1ObjectMeta metadata = snapshot.getMetadata();
        V1ObjectMeta latest = current == null ? null : current.getMetadata();
        return metadata != null && latest != null && metadata.getResourceVersion() != null
            && metadata.getResourceVersion().equals(latest.getResourceVersion())
            && Objects.equals(metadata.getUid(), latest.getUid());
    }

    @Override
    public void onAdd(ApiType object) {
        enqueueIfAccepted(object, activeSession.get(), () -> acceptsAdd(object));
    }

    private boolean acceptsAdd(ApiType object) {
        return onAddFilterPredicate == null || onAddFilterPredicate.test(object);
    }

    @Override
    public void onUpdate(ApiType oldObject, ApiType newObject) {
        enqueueIfAccepted(newObject, activeSession.get(),
            () -> onUpdateFilterPredicate == null || onUpdateFilterPredicate.test(oldObject, newObject));
    }

    @Override
    public void onDelete(ApiType object, boolean deletedFinalStateUnknown) {
        enqueueIfAccepted(object, activeSession.get(),
            () -> onDeleteFilterPredicate == null || onDeleteFilterPredicate.test(object, deletedFinalStateUnknown));
    }

    private void enqueueIfAccepted(ApiType object, @Nullable Object session, BooleanSupplier filter) {
        synchronized (filterLock) {
            if (session != null && session == activeSession.get() && filter.getAsBoolean()) {
                add(object, session);
            }
        }
    }

    private void add(ApiType object, Object session) {
        V1ObjectMeta metadata = object.getMetadata();
        if (metadata == null) {
            LOG.warn("Skipped processing of kubernetes object since there is no metadata: {}", object);
        } else if (beginWrite(session)) {
            try {
                workQueue.add(new Request(metadata.getName(), metadata.getNamespace()));
            } finally {
                endWrite();
            }
        }
    }

    private synchronized boolean beginWrite(Object session) {
        if (session != activeSession.get()) {
            return false;
        }
        pendingWrites++;
        return true;
    }

    private synchronized void endWrite() {
        pendingWrites--;
        notifyAll();
    }
}
