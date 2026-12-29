import { KubernetesObject } from "java:io.micronaut.kubernetes.client.openapi.common";
import { V1ObjectMeta } from "java:io.micronaut.kubernetes.client.openapi.model";
import { Serdeable } from "java:io.micronaut.serde.annotation";

// tag::get[]
@Serdeable
export class CustomObject implements KubernetesObject {
    apiVersion: string | null = null;
    kind: string | null = null;
    metadata: V1ObjectMeta | null = null;
    value: string | null = null;

    // getters omitted
    // end::get[]

    getApiVersion(): string | null {
        return this.apiVersion;
    }

    getKind(): string | null {
        return this.kind;
    }

    getMetadata(): V1ObjectMeta | null {
        return this.metadata;
    }
// tag::get[]
}
// end::get[]
