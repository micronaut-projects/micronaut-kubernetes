// tag::reconciler[]
import { V1ConfigMap } from "java:io.kubernetes.client.openapi.models";
import { Singleton } from "java:jakarta.inject";
import { Predicate } from "java:java.util.function";

@Singleton
export class OnAddFilter implements Predicate.Required<V1ConfigMap> {

    test(configMap: V1ConfigMap): boolean {
        return configMap.getMetadata()?.getAnnotations()?.containsKey("io.micronaut.operator") ?? false;
    }
}
// end::reconciler[]
