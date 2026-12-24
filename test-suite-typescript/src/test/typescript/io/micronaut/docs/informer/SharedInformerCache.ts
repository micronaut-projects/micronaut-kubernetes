import { Indexer } from "java:io.kubernetes.client.informer.cache";
import { V1ConfigMap } from "java:io.kubernetes.client.openapi.models";
import { Requires } from "java:io.micronaut.context.annotation";
import { SharedIndexInformerFactory } from "java:io.micronaut.kubernetes.client.informer";
import { Singleton } from "java:jakarta.inject";
import type { JavaList } from "micronaut";

@Requires({ property: "spec.name", value: "ConfigMapInformerSpec" })
// tag::cache[]
@Singleton
export class SharedInformerCache {

    constructor(private readonly sharedIndexInformerFactory: SharedIndexInformerFactory) {
    }

    /**
     * Get all config maps from informer from namespace.
     */
    getConfigMaps(namespace: string): JavaList<V1ConfigMap> | null {
        const sharedIndexInformer = this.sharedIndexInformerFactory.getExistingSharedIndexInformer(namespace, V1ConfigMap);
        if (sharedIndexInformer) {
            const indexer: Indexer<V1ConfigMap> = sharedIndexInformer.getIndexer();
            return indexer.list();
        } else {
            return null;
        }
    }
}
// end::cache[]
