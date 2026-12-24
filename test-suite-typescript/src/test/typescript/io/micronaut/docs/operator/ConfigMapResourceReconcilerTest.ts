import { Property } from "java:io.micronaut.context.annotation";
import { Environment } from "java:io.micronaut.context.env";
import { InMemoryKubernetesApi } from "java:io.micronaut.kubernetes.typescript.test";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { eventually } from "../eventually";
import { ConfigMapResourceReconciler } from "./ConfigMapResourceReconciler";

const CONFIG_MAPS = "/api/v1/namespaces/default/configmaps";

@MicronautTest({ environments: [Environment.KUBERNETES] })
@Property({ name: "spec.name", value: "ConfigMapResourceReconcilerSpec" })
@Property({ name: "micronaut.application.name", value: "configmapresourcereconcilerspec" })
export class ConfigMapResourceReconcilerTest {

    @Inject private readonly reconciler!: ConfigMapResourceReconciler;

    @Test
    async itReconcilesAConfigMap(): Promise<void> {
        await eventually(() => this.reconciler.isLeaseAcquired());
        InMemoryKubernetesApi.put(CONFIG_MAPS, JSON.stringify({ metadata: { name: "reconciled" } }));
        await eventually(() => this.reconciler.getRequests().includes("reconciled"));
    }

    @Test
    async theLeaseHasTheIdentityOfTheProvider(): Promise<void> {
        await eventually(() => this.reconciler.isLeaseAcquired());
        const lease = InMemoryKubernetesApi.get("/apis/coordination.k8s.io/v1/namespaces/default/leases/configmapresourcereconcilerspec");
        Assertions.assertEquals("typescript-test", JSON.parse(lease!).spec.holderIdentity);
    }
}
