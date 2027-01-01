// tag::class[]
import { Context } from "java:io.micronaut.context.annotation";
import { OneObject } from "java:io.micronaut.context.typescript";
import { SharedIndexInformerFactory } from "java:io.micronaut.kubernetes.client.openapi.informer";
import { ResourceEventHandler } from "java:io.micronaut.kubernetes.client.openapi.informer.handler";
import { V1ConfigMap } from "java:io.micronaut.kubernetes.client.openapi.model";
import { NamespaceResolver } from "java:io.micronaut.kubernetes.client.openapi.resolver";
import { PostConstruct } from "java:jakarta.annotation";

@OneObject
@Context
export class ConfigMapInformer {

    constructor(
        private readonly sharedIndexInformerFactory: SharedIndexInformerFactory,
        private readonly namespaceResolver: NamespaceResolver
    ) {
    }

    @PostConstruct
    initialize(): void {
        const namespace = this.namespaceResolver.resolveNamespace();
        const sharedIndexInformer = this.sharedIndexInformerFactory.sharedIndexInformerFor(V1ConfigMap, namespace);
        sharedIndexInformer.addEventHandler(new ConfigMapEventHandler());
    }
}

export class ConfigMapEventHandler implements ResourceEventHandler<V1ConfigMap> {

    onAdd(obj: V1ConfigMap): void {
        console.log(`${obj.getMetadata()?.getName()} config map added!`);
    }

    onUpdate(oldObj: V1ConfigMap, newObj: V1ConfigMap): void {
        console.log(`${oldObj.getMetadata()?.getName()} config map updated!`);
    }

    onDelete(obj: V1ConfigMap, deletedFinalStateUnknown: boolean): void {
        console.log(`${obj.getMetadata()?.getName()} config map deleted!`);
    }
}
// end::class[]
