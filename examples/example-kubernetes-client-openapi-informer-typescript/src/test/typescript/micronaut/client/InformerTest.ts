import { Environment } from "java:io.micronaut.context.env";
import { HttpClient } from "java:io.micronaut.http.client";
import { Client } from "java:io.micronaut.http.client.annotation";
import { InMemoryKubernetesApi, LoggedMessages } from "java:io.micronaut.kubernetes.typescript.test";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { eventually } from "./eventually";

@MicronautTest({ environments: [Environment.KUBERNETES] })
export class InformerTest {

    @Inject @Client("/") private readonly client!: HttpClient;

    private async followsEvents(resource: string, name: string, logger: string, what: string): Promise<void> {
        const log = new LoggedMessages(logger);
        try {
            const collection = `/api/v1/namespaces/default/${resource}`;
            const object = JSON.stringify({ metadata: { name } });
            InMemoryKubernetesApi.put(collection, object);
            await eventually(() => log.messages().contains(`${name} ${what} added!`));
            InMemoryKubernetesApi.put(collection, object);
            await eventually(() => log.messages().contains(`${name} ${what} updated!`));
            InMemoryKubernetesApi.delete(`${collection}/${name}`);
            await eventually(() => log.messages().contains(`${name} ${what} deleted!`));
        } finally {
            log.close();
        }
    }

    @Test
    async theAnnotatedHandlerReceivesTheEventsOfSecrets(): Promise<void> {
        await this.followsEvents("secrets", "informed", "micronaut.client.secret.SecretResourceEventHandler", "secret");
    }

    @Test
    async theHandlerOfTheCreatedInformerReceivesTheEventsOfConfigMaps(): Promise<void> {
        await this.followsEvents("configmaps", "informed", "micronaut.client.configmap.ConfigMapInformer", "config map");
    }

    @Test
    async theControllerReadsTheCache(): Promise<void> {
        const log = new LoggedMessages("micronaut.client.configmap.ConfigMapInformer");
        try {
            InMemoryKubernetesApi.put("/api/v1/namespaces/default/configmaps", JSON.stringify({ metadata: { name: "cached" }, data: { key: "value" } }));
            await eventually(() => log.messages().contains("cached config map added!"));

            const all = JSON.parse((await this.client.retrieve("/config-maps"))!);
            Assertions.assertTrue(all.some((configMap: any) => configMap.metadata.name === "cached"));
            const one = JSON.parse((await this.client.retrieve("/config-maps/cached"))!);
            Assertions.assertEquals("value", one.data.key);
        } finally {
            log.close();
        }
    }
}
