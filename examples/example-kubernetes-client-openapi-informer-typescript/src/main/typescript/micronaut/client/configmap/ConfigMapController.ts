import { Controller, Get } from "java:io.micronaut.http.annotation";
import { SharedIndexInformerFactory } from "java:io.micronaut.kubernetes.client.openapi.informer";
import { V1ConfigMap } from "java:io.micronaut.kubernetes.client.openapi.model";
import { NamespaceResolver } from "java:io.micronaut.kubernetes.client.openapi.resolver";
import type { JavaList } from "micronaut";

@Controller("config-maps")
export class ConfigMapController {

    constructor(
        private readonly sharedIndexInformerFactory: SharedIndexInformerFactory,
        private readonly namespaceResolver: NamespaceResolver
    ) {
    }

    @Get()
    // tag::getAll[]
    all(): JavaList<V1ConfigMap> | undefined {
        const namespace = this.namespaceResolver.resolveNamespace();
        const informer = this.sharedIndexInformerFactory.getExistingSharedIndexInformer(
            V1ConfigMap,
            namespace);
        const indexer = informer?.getIndexer();
        return indexer?.list();
    }
    // end::getAll[]

    @Get("/{name}")
    configMap(name: string): V1ConfigMap | null | undefined {
        const namespace = this.namespaceResolver.resolveNamespace();
        // tag::get[]
        const informer = this.sharedIndexInformerFactory.getExistingSharedIndexInformer(
            V1ConfigMap,
            namespace);
        // end::get[]
        const indexer = informer?.getIndexer();
        return indexer?.getByKey(`${namespace}/${name}`);
    }
}
