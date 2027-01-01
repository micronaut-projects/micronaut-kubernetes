// tag::reconciler[]
import { V1ConfigMap } from "java:io.kubernetes.client.openapi.models";
import { Singleton } from "java:jakarta.inject";
import { BiPredicate } from "java:java.util.function";

@Singleton
export class OnUpdateFilter implements BiPredicate.Required<V1ConfigMap, V1ConfigMap> {

    test(oldConfigMap: V1ConfigMap, newConfigMap: V1ConfigMap): boolean {
        return newConfigMap.getMetadata()?.getAnnotations()?.containsKey("io.micronaut.operator") ?? false;
    }
}
// end::reconciler[]
