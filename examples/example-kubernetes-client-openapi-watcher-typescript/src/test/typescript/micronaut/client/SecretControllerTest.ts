import { HttpClient } from "java:io.micronaut.http.client";
import { Client } from "java:io.micronaut.http.client.annotation";
import { InMemoryKubernetesApi, LoggedMessages } from "java:io.micronaut.kubernetes.typescript.test";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { WatcherCalls } from "java:micronaut.client";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { eventually } from "./eventually";

const SECRETS = "/api/v1/namespaces/default/secrets";

@MicronautTest
export class SecretControllerTest {

    @Inject @Client("/") private readonly client!: HttpClient;

    @Inject private readonly watcherCalls!: WatcherCalls;

    @Test
    async itLogsTheEventsOfTheSecrets(): Promise<void> {
        const log = new LoggedMessages("micronaut.client.SecretController");
        try {
            await this.client.exchange("/secrets/default");
            await eventually(() => InMemoryKubernetesApi.watches(SECRETS) === 1);
            // the namespace is watched already
            await this.client.exchange("/secrets/default");
            Assertions.assertEquals(1, this.watcherCalls.secrets());

            InMemoryKubernetesApi.put(SECRETS, JSON.stringify({ metadata: { name: "watched" }, data: { key: "dmFsdWU=" } }));
            await eventually(() => log.messages().contains("ADDED watched"));

            InMemoryKubernetesApi.delete(`${SECRETS}/watched`);
            await eventually(() => log.messages().contains("DELETED watched"));
        } finally {
            log.close();
        }
    }
}
