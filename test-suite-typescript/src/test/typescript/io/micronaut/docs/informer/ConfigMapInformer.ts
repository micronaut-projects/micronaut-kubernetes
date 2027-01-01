import { ResourceEventHandler } from "java:io.kubernetes.client.informer";
import { V1ConfigMap, V1ConfigMapList } from "java:io.kubernetes.client.openapi.models";
import { Requires } from "java:io.micronaut.context.annotation";
import { OneObject } from "java:io.micronaut.context.typescript";
import { Informer } from "java:io.micronaut.kubernetes.client.informer";

// @OneObject, as the lists are filled by one call and read by another
@OneObject
@Requires({ property: "spec.name", value: "ConfigMapInformerSpec" })
// tag::handler[]
@Informer({ apiType: V1ConfigMap, apiListType: V1ConfigMapList }) // <1>
export class ConfigMapInformer implements ResourceEventHandler<V1ConfigMap> { // <2>

    // end::handler[]
    private readonly added: string[] = [];
    private readonly updated: string[] = [];
    private readonly deleted: string[] = [];

    getAdded(): string[] {
        return this.added;
    }

    getUpdated(): string[] {
        return this.updated;
    }

    getDeleted(): string[] {
        return this.deleted;
    }

    // tag::handler[]
    onAdd(obj: V1ConfigMap): void {
        // end::handler[]
        this.added.push(obj.getMetadata()!.getName()!);
        // tag::handler[]
    }

    onUpdate(oldObj: V1ConfigMap, newObj: V1ConfigMap): void {
        // end::handler[]
        this.updated.push(newObj.getMetadata()!.getName()!);
        // tag::handler[]
    }

    onDelete(obj: V1ConfigMap, deletedFinalStateUnknown: boolean): void {
        // end::handler[]
        this.deleted.push(obj.getMetadata()!.getName()!);
        // tag::handler[]
    }
}
// end::handler[]
