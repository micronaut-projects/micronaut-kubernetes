import { Property } from "java:io.micronaut.context.annotation";
import { Environment } from "java:io.micronaut.context.env";
import { InMemoryKubernetesApi } from "java:io.micronaut.kubernetes.typescript.test";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { eventually } from "../eventually";
import { ConfigMapResourceReconcilerWithFilters } from "./ConfigMapResourceReconcilerWithFilters";

const CONFIG_MAPS = "/api/v1/namespaces/default/configmaps";

@MicronautTest({ environments: [Environment.KUBERNETES] })
@Property({ name: "spec.name", value: "ConfigMapResourceReconcilerWithFiltersSpec" })
@Property({ name: "micronaut.application.name", value: "configmapresourcereconcilerwithfiltersspec" })
export class ConfigMapResourceReconcilerWithFiltersTest {

    @Inject private readonly reconciler!: ConfigMapResourceReconcilerWithFilters;

    @Test
    async itReconcilesOnlyWhatTheFiltersLetThrough(): Promise<void> {
        await eventually(() => this.reconciler.isLeaseAcquired());
        const annotations = { "io.micronaut.operator": "true" };
        InMemoryKubernetesApi.put(CONFIG_MAPS, JSON.stringify({ metadata: { name: "plain" } }));
        InMemoryKubernetesApi.put(CONFIG_MAPS, JSON.stringify({ metadata: { name: "annotated", annotations } }));
        await eventually(() => this.reconciler.getRequests().includes("annotated"));
        Assertions.assertFalse(this.reconciler.getRequests().includes("plain"));

        InMemoryKubernetesApi.put(CONFIG_MAPS, JSON.stringify({ metadata: { name: "plain", annotations } }));
        await eventually(() => this.reconciler.getRequests().includes("plain"));
    }
}
