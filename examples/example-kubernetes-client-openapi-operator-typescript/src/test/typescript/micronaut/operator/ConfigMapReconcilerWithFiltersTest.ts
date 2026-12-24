import { Property } from "java:io.micronaut.context.annotation";
import { Environment } from "java:io.micronaut.context.env";
import { InMemoryKubernetesApi, LoggedMessages } from "java:io.micronaut.kubernetes.typescript.test";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { eventually } from "./eventually";

const CONFIG_MAPS = "/api/v1/namespaces/default/configmaps";

@MicronautTest({ environments: [Environment.KUBERNETES] })
@Property({ name: "example.config-map-filters", value: "true" })
export class ConfigMapReconcilerWithFiltersTest {

    @Test
    async itReconcilesOnlyWhatTheFiltersLetThrough(): Promise<void> {
        const log = new LoggedMessages("micronaut.operator.ConfigMapReconcilerWithFilters");
        try {
            const reconciled = (name: string) => [...log.messages()].some(message => message.includes(name));
            InMemoryKubernetesApi.put(CONFIG_MAPS, JSON.stringify({ metadata: { name: "without-annotation" } }));
            InMemoryKubernetesApi.put(CONFIG_MAPS, JSON.stringify({ metadata: { name: "with-annotation", annotations: { "io.micronaut.operator": "true" } } }));
            await eventually(() => reconciled("with-annotation"));
            Assertions.assertFalse(reconciled("without-annotation"));
        } finally {
            log.close();
        }
    }
}
