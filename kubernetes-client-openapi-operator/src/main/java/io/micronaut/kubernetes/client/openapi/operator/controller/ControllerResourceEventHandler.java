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
import io.micronaut.kubernetes.client.openapi.informer.handler.ResourceEventHandler;
import io.micronaut.kubernetes.client.openapi.model.V1ObjectMeta;
import io.micronaut.kubernetes.client.openapi.operator.controller.reconciler.Request;
import io.micronaut.kubernetes.client.openapi.operator.workqueue.WorkQueue;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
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

    synchronized void enable(Object session) {
        activeSession.set(session);
    }

    synchronized void disable() {
        activeSession.set(null);
    }

    /**
     * Delivers the cached resources as adds for this leadership session.
     * As with live events, a failing user filter only skips the resource it was evaluating.
     *
     * @param session the leadership session that started this controller
     * @param resources the informer's cached resources
     */
    void replay(Object session, List<ApiType> resources) {
        for (ApiType resource : resources) {
            if (session != activeSession.get()) {
                return;
            }
            try {
                onAdd(resource, session);
            } catch (RuntimeException e) {
                LOG.error("Failed to handle a cached resource on controller startup", e);
            }
        }
    }

    @Override
    public void onAdd(ApiType object) {
        onAdd(object, activeSession.get());
    }

    private void onAdd(ApiType object, @Nullable Object session) {
        enqueueIfAccepted(object, session, () -> onAddFilterPredicate == null || onAddFilterPredicate.test(object));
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
        } else {
            // Leadership can change while the filter is running.
            synchronized (this) {
                if (session == activeSession.get()) {
                    workQueue.add(new Request(metadata.getName(), metadata.getNamespace()));
                }
            }
        }
    }
}
