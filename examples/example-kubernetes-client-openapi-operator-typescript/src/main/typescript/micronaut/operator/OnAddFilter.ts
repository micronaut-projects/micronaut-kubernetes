// tag::class[]
import { V1ConfigMap } from "java:io.micronaut.kubernetes.client.openapi.model";
import { Singleton } from "java:jakarta.inject";
import { Predicate } from "java:java.util.function";

@Singleton
export class OnAddFilter implements Predicate.Required<V1ConfigMap> {

    test(configMap: V1ConfigMap): boolean {
        return configMap.getMetadata()?.getAnnotations()?.containsKey("io.micronaut.operator") ?? false;
    }
}
// end::class[]
