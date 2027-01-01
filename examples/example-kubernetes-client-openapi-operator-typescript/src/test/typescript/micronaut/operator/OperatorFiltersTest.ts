import { Environment } from "java:io.micronaut.context.env";
import { V1ConfigMap, V1ObjectMeta } from "java:io.micronaut.kubernetes.client.openapi.model";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { HashMap } from "java:java.util";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { OnAddFilter } from "./OnAddFilter";
import { OnDeleteFilter } from "./OnDeleteFilter";
import { OnUpdateFilter } from "./OnUpdateFilter";

function configMap(annotation?: string): V1ConfigMap {
    const metadata = new V1ObjectMeta();
    metadata.setName("test");
    if (annotation) {
        const annotations = new HashMap<string, string>();
        annotations.put(annotation, "processed");
        metadata.setAnnotations(annotations);
    }
    const result = new V1ConfigMap();
    result.setMetadata(metadata);
    return result;
}

@MicronautTest({ environments: [Environment.KUBERNETES] })
export class OperatorFiltersTest {

    @Test
    onAdd(): void {
        const filter = new OnAddFilter();
        Assertions.assertTrue(filter.test(configMap("io.micronaut.operator")));
        Assertions.assertFalse(filter.test(configMap("other")));
        Assertions.assertFalse(filter.test(configMap()));
    }

    @Test
    onUpdate(): void {
        const filter = new OnUpdateFilter();
        Assertions.assertTrue(filter.test(configMap(), configMap("io.micronaut.operator")));
        Assertions.assertFalse(filter.test(configMap("io.micronaut.operator"), configMap()));
    }

    @Test
    onDelete(): void {
        const filter = new OnDeleteFilter();
        Assertions.assertTrue(filter.test(configMap("io.micronaut.operator"), false));
        Assertions.assertFalse(filter.test(configMap(), true));
    }
}
