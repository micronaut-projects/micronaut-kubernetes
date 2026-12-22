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
package io.micronaut.kubernetes.discovery.config;

import io.micronaut.context.env.PropertySourceLoader;
import io.micronaut.core.annotation.Internal;
import io.micronaut.core.naming.NameUtils;
import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Reads ConfigMap data returned by the Kubernetes API.
 */
@Internal
public final class ConfigMapDataReader {

    private ConfigMapDataReader() {
    }

    /**
     * Parses a single entry as a file only if a registered loader supports its extension.
     * All other entries are literal properties.
     *
     * @param data the ConfigMap data
     * @param loaders the registered property source loaders
     * @return a mutable map so clients can add the ConfigMap resource version
     */
    public static Map<String, Object> read(@Nullable Map<String, String> data, Collection<PropertySourceLoader> loaders) {
        if (data == null) {
            return new HashMap<>();
        }
        if (data.size() != 1) {
            return new HashMap<>(data);
        }

        var entry = data.entrySet().iterator().next();
        String extension = NameUtils.extension(entry.getKey());
        if (!extension.isEmpty()) {
            for (PropertySourceLoader loader : loaders) {
                if (loader.getExtensions().contains(extension)) {
                    return new LinkedHashMap<>(loader.read(entry.getKey(), entry.getValue().getBytes(StandardCharsets.UTF_8)));
                }
            }
        }
        return new HashMap<>(data);
    }
}
