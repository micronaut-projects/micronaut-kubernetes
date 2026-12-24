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

import io.micronaut.context.ApplicationContext;
import io.micronaut.context.ApplicationContextConfigurer;
import io.micronaut.context.annotation.ContextConfigurer;
import io.micronaut.context.env.PropertySource;

import java.util.Map;

/**
 * Points the Kubernetes clients of every test at {@link InMemoryKubernetesApi}.
 */
@ContextConfigurer
public final class InMemoryKubernetesApiConfigurer implements ApplicationContextConfigurer {

    @Override
    public void configure(ApplicationContext applicationContext) {
        applicationContext.getEnvironment().addPropertySource(PropertySource.of("in-memory-kubernetes-api", Map.of(
            // for the client of the Kubernetes Java SDK
            "kubernetes.client.base-path", InMemoryKubernetesApi.url(),
            // for the client of Micronaut
            "kubernetes.client.kube-config-path", "file:" + InMemoryKubernetesApi.kubeConfig(),
            "kubernetes.client.namespace", InMemoryKubernetesApi.NAMESPACE
        )));
    }
}
