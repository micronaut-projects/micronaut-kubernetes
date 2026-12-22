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
package io.micronaut.kubernetes.volumes;

import io.micronaut.context.annotation.Context;
import io.micronaut.context.annotation.Requires;
import io.micronaut.context.env.Environment;
import io.micronaut.context.event.ApplicationEventPublisher;
import io.micronaut.core.annotation.Internal;
import io.micronaut.runtime.context.scope.refresh.RefreshEvent;
import io.micronaut.scheduling.annotation.Scheduled;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.NotLinkException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Detects kubelet's atomic switch of the {@code ..data} symlink under each configured mount.
 * The application-visible file symlinks themselves usually do not change.
 */
@Internal
@Context
@Requires(property = MountedVolumeWatchConfiguration.PREFIX + ".paths")
final class MountedVolumeWatcher {
    private static final Logger LOG = LoggerFactory.getLogger(MountedVolumeWatcher.class);

    private final Environment environment;
    private final ApplicationEventPublisher<RefreshEvent> eventPublisher;
    private final List<Path> mounts;
    // Leave the initial versions unknown. Kubelet may rotate a mount between import and bean creation.
    private final Map<Path, Path> generations = new HashMap<>();
    private @Nullable RefreshEvent pendingEvent;

    MountedVolumeWatcher(Environment environment,
                         ApplicationEventPublisher<RefreshEvent> eventPublisher,
                         MountedVolumeWatchConfiguration configuration) {
        this.environment = environment;
        this.eventPublisher = eventPublisher;
        this.mounts = configuration.getPaths().stream()
            .filter(path -> !path.isBlank())
            .map(Path::of)
            .distinct()
            .toList();
    }

    @Scheduled(fixedDelay = "${" + MountedVolumeWatchConfiguration.PREFIX + ".interval:" + MountedVolumeWatchConfiguration.DEFAULT_INTERVAL + "}")
    void checkForChanges() {
        Map<Path, Path> changes = changedMounts();
        if (!changes.isEmpty()) {
            refresh(changes);
        }
        if (pendingEvent != null) {
            try {
                eventPublisher.publishEvent(pendingEvent);
                pendingEvent = null;
            } catch (RuntimeException e) {
                // A second refresh may return an empty diff. Retry the notification on the next poll.
                LOG.warn("Failed to publish mounted Kubernetes configuration changes ({})", e.getClass().getSimpleName());
            }
        }
    }

    private void refresh(Map<Path, Path> changes) {
        Map<String, Object> diff;
        try {
            diff = environment.refreshAndDiff();
        } catch (RuntimeException e) {
            // Conversion exceptions can contain the contents of a Secret.
            LOG.warn("Failed to refresh mounted Kubernetes configuration ({})", e.getClass().getSimpleName());
            return;
        }
        generations.putAll(changes);
        if (!diff.isEmpty()) {
            if (pendingEvent != null) {
                // Keep the earliest previous value for each key if a volume rotated again before delivery.
                diff = new HashMap<>(diff);
                diff.putAll(pendingEvent.getSource());
            }
            pendingEvent = new RefreshEvent(diff);
        }
    }

    private Map<Path, Path> changedMounts() {
        Map<Path, Path> changes = new HashMap<>();
        for (Path mount : mounts) {
            Path data = mount.resolve("..data");
            try {
                Path target = Files.readSymbolicLink(data);
                if (!target.equals(generations.get(mount)) && linksReady(mount, data)) {
                    changes.put(mount, target);
                }
            } catch (NoSuchFileException | NotLinkException ignored) {
                // An optional mount may be absent or in the process of being projected.
            } catch (IOException | UncheckedIOException e) {
                LOG.warn("Cannot inspect Kubernetes volume {} ({})", mount, e.getClass().getSimpleName());
            }
        }
        return changes;
    }

    private static boolean linksReady(Path mount, Path data) throws IOException {
        // Kubelet creates links for new keys after switching ..data. Wait for configtree imports to see them.
        try (var entries = Files.list(data)) {
            return entries.allMatch(entry -> Files.exists(mount.resolve(entry.getFileName())));
        }
    }
}
