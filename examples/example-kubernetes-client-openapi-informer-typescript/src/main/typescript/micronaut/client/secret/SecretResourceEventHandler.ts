// tag::class[]
import { Informer, ResourceEventHandler } from "java:io.micronaut.kubernetes.client.openapi.informer.handler";
import { V1Secret } from "java:io.micronaut.kubernetes.client.openapi.model";

@Informer({ apiType: V1Secret }) // <1>
export class SecretResourceEventHandler implements ResourceEventHandler<V1Secret> { // <2>

    onAdd(obj: V1Secret): void {
        console.log(`${obj.getMetadata()?.getName()} secret added!`);
    }

    onUpdate(oldObj: V1Secret, newObj: V1Secret): void {
        console.log(`${oldObj.getMetadata()?.getName()} secret updated!`);
    }

    onDelete(obj: V1Secret, deletedFinalStateUnknown: boolean): void {
        console.log(`${obj.getMetadata()?.getName()} secret deleted!`);
    }
}
// end::class[]
