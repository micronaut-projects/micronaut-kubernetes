import { SharedIndexInformer } from "java:io.kubernetes.client.informer";
import { V1ConfigMap, V1ConfigMapList } from "java:io.kubernetes.client.openapi.models";
import { SharedIndexInformerFactory } from "java:io.micronaut.kubernetes.client.informer";
import { Singleton } from "java:jakarta.inject";

@Singleton
export class SharedIndexInformerFactoryExample {

    constructor(private readonly factory: SharedIndexInformerFactory) {
    }

    createInformer(): SharedIndexInformer<V1ConfigMap> {
        // tag::create[]
        const sharedIndexInformer = this.factory.sharedIndexInformerFor(
            V1ConfigMap, // <1>
            V1ConfigMapList, // <2>
            "configmaps", // <3>
            "", // <4>
            "default", // <5>
            null,
            null,
            true
        );
        // end::create[]
        return sharedIndexInformer;
    }

    getInformer(): SharedIndexInformer<V1ConfigMap> | null {
        // tag::get[]
        const sharedIndexInformer = this.factory.getExistingSharedIndexInformer(
            "default", // <1>
            V1ConfigMap); // <2>
        // end::get[]
        return sharedIndexInformer;
    }
}
