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
package io.micronaut.kubernetes.client.openapi.common;

import io.micronaut.kubernetes.client.openapi.model.V1ListMeta;

import java.util.List;

/**
 * Common accessors for kubernetes list objects. A class that models a list of custom resources implements this interface.
 *
 * <p>
 * The code has been copied from the official client and modified:
 * <a href="https://github.com/kubernetes-client/java/blob/v21.0.2/kubernetes/src/main/java/io/kubernetes/client/common/KubernetesListObject.java">KubernetesListObject</a>
 * </p>
 */
@SuppressWarnings("java:S1452")
public interface KubernetesListObject extends KubernetesType {

    /**
     * Gets list metadata.
     *
     * <p>ListMeta describes metadata that synthetic resources must have, including lists and various
     * status objects. A resource may have only one of {ObjectMeta, ListMeta}.
     *
     * @return the metadata
     */
    V1ListMeta getMetadata();

    /**
     * Gets the object items.
     *
     * @return the items
     */
    List<? extends KubernetesObject> getItems();
}
