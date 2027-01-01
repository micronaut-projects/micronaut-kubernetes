// tag::class[]
import { V1ConfigMap } from "java:io.micronaut.kubernetes.client.openapi.model";
import { Singleton } from "java:jakarta.inject";
import { BiPredicate } from "java:java.util.function";

@Singleton
export class OnDeleteFilter implements BiPredicate.Required<V1ConfigMap, boolean> {

    test(configMap: V1ConfigMap, deletedFinalStateUnknown: boolean): boolean {
        return configMap.getMetadata()?.getAnnotations()?.containsKey("io.micronaut.operator") ?? false;
    }
}
// end::class[]
