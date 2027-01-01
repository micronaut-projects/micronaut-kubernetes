import { HttpClient } from "java:io.micronaut.http.client";
import { Client } from "java:io.micronaut.http.client.annotation";
import { InMemoryKubernetesApi } from "java:io.micronaut.kubernetes.typescript.test";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";

@MicronautTest
export class PodControllerTest {

    @Inject @Client("/") private readonly client!: HttpClient;

    @Test
    async itAnswersWithThePhaseOfThePods(): Promise<void> {
        InMemoryKubernetesApi.put("/api/v1/namespaces/default/pods", JSON.stringify({ metadata: { name: "one" }, status: { phase: "Running" } }));
        InMemoryKubernetesApi.put("/api/v1/namespaces/default/pods", JSON.stringify({ metadata: { name: "two" }, status: { phase: "Pending" } }));

        Assertions.assertEquals("Running", await this.client.retrieve("/pods/default/one"));

        const phases = JSON.parse((await this.client.retrieve("/pods/default"))!);
        Assertions.assertEquals("Running", phases.one);
        Assertions.assertEquals("Pending", phases.two);
    }
}
