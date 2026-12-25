import { Environment } from "java:io.micronaut.context.env";
import { InMemoryKubernetesApi, LoggedMessages } from "java:io.micronaut.kubernetes.typescript.test";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { eventually } from "./eventually";

const CONFIG_MAPS = "/api/v1/namespaces/default/configmaps";
const SECRETS = "/api/v1/namespaces/default/secrets";

@MicronautTest({ environments: [Environment.KUBERNETES] })
export class ConfigMapReconcilerTest {

    @Test
    async itAnnotatesTheConfigMap(): Promise<void> {
        InMemoryKubernetesApi.put(CONFIG_MAPS, JSON.stringify({ metadata: { name: "reconciled" }, data: { key: "value" } }));
        await eventually(() => JSON.parse(InMemoryKubernetesApi.get(`${CONFIG_MAPS}/reconciled`)!).metadata.annotations?.["io.micronaut.operator"] === "processed");
        Assertions.assertEquals("value", JSON.parse(InMemoryKubernetesApi.get(`${CONFIG_MAPS}/reconciled`)!).data.key);
    }

    @Test
    async itTriesAgainAfterAFailedUpdate(): Promise<void> {
        InMemoryKubernetesApi.failNextUpdate(`${CONFIG_MAPS}/retried`);
        InMemoryKubernetesApi.put(CONFIG_MAPS, JSON.stringify({ metadata: { name: "retried" } }));
        await eventually(() => JSON.parse(InMemoryKubernetesApi.get(`${CONFIG_MAPS}/retried`)!).metadata.annotations?.["io.micronaut.operator"] === "processed");
        Assertions.assertEquals(2, InMemoryKubernetesApi.requests(`${CONFIG_MAPS}/retried`));
    }

    @Test
    async theCreatedControllerReconcilesSecrets(): Promise<void> {
        const log = new LoggedMessages("micronaut.operator.SecretOperator");
        try {
            InMemoryKubernetesApi.put(SECRETS, JSON.stringify({ metadata: { name: "reconciled" } }));
            await eventually(() => [...log.messages()].some(message => message.startsWith("Reconciling secret") && message.includes("reconciled")));
        } finally {
            log.close();
        }
    }
}
