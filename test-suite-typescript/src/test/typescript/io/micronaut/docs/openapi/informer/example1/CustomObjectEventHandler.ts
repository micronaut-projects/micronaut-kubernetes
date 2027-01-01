import { Requires } from "java:io.micronaut.context.annotation";
import { OneObject } from "java:io.micronaut.context.typescript";
import { Informer, ResourceEventHandler } from "java:io.micronaut.kubernetes.client.openapi.informer.handler";
import { CustomObject } from "./CustomObject";

@OneObject
@Requires({ property: "spec.name", value: "CustomObjectInformer1Spec" })
@Informer({ apiType: CustomObject })
export class CustomObjectEventHandler implements ResourceEventHandler<CustomObject> {

    private readonly events: string[] = [];

    onAdd(obj: CustomObject): void {
        this.events.push(`added ${obj.metadata?.getName()} ${obj.value}`);
    }

    onUpdate(oldObj: CustomObject, newObj: CustomObject): void {
        this.events.push(`updated ${newObj.metadata?.getName()} ${newObj.value}`);
    }

    onDelete(obj: CustomObject, deletedFinalStateUnknown: boolean): void {
        this.events.push(`deleted ${obj.metadata?.getName()} ${obj.value}`);
    }

    getEvents(): string[] {
        return this.events;
    }
}
