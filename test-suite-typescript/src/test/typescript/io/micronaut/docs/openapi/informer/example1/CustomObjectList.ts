import { KubernetesListObject } from "java:io.micronaut.kubernetes.client.openapi.common";
import { V1ListMeta } from "java:io.micronaut.kubernetes.client.openapi.model";
import { Serdeable } from "java:io.micronaut.serde.annotation";
import { CustomObject } from "./CustomObject";

// tag::get[]
@Serdeable
export class CustomObjectList implements KubernetesListObject.Required {
    apiVersion: string | null = null;
    kind: string | null = null;
    metadata!: V1ListMeta;
    items: CustomObject[] = [];

    // getters omitted
    // end::get[]

    getApiVersion(): string | null {
        return this.apiVersion;
    }

    getKind(): string | null {
        return this.kind;
    }

    getMetadata(): V1ListMeta {
        return this.metadata;
    }

    getItems(): CustomObject[] {
        return this.items;
    }
// tag::get[]
}
// end::get[]
