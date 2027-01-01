import { Property } from "java:io.micronaut.context.annotation";
import { Environment } from "java:io.micronaut.context.env";
import { InMemoryKubernetesApi } from "java:io.micronaut.kubernetes.typescript.test";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { eventually } from "../eventually";
import { ConfigMapInformer } from "./ConfigMapInformer";
import { SharedInformerCache } from "./SharedInformerCache";

const CONFIG_MAPS = "/api/v1/namespaces/default/configmaps";

@MicronautTest({ environments: [Environment.KUBERNETES] })
@Property({ name: "spec.name", value: "ConfigMapInformerSpec" })
export class ConfigMapInformerTest {

    @Inject private readonly informer!: ConfigMapInformer;
    @Inject private readonly cache!: SharedInformerCache;

    @Test
    async theHandlerReceivesTheEvents(): Promise<void> {
        const configMap = JSON.stringify({ metadata: { name: "informed" } });

        InMemoryKubernetesApi.put(CONFIG_MAPS, configMap);
        await eventually(() => this.informer.getAdded().includes("informed"));
        const cached = this.cache.getConfigMaps("default")!;
        Assertions.assertTrue([...cached].some(cm => cm.getMetadata()!.getName() === "informed"));

        InMemoryKubernetesApi.put(CONFIG_MAPS, configMap);
        await eventually(() => this.informer.getUpdated().includes("informed"));

        InMemoryKubernetesApi.delete(`${CONFIG_MAPS}/informed`);
        await eventually(() => this.informer.getDeleted().includes("informed"));

        Assertions.assertNull(this.cache.getConfigMaps("other"));
    }
}
