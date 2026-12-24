// tag::reconciler[]
// end::reconciler[]
import { Requires } from "java:io.micronaut.context.annotation";
import { JsonMapper } from "java:io.micronaut.json";
import { CoreV1Api } from "java:io.micronaut.kubernetes.client.openapi.api";
// tag::reconciler[]
import { Informer } from "java:io.micronaut.kubernetes.client.openapi.informer.handler";
import { V1ConfigMap } from "java:io.micronaut.kubernetes.client.openapi.model";
import { Operator, OperatorResourceLister } from "java:io.micronaut.kubernetes.client.openapi.operator";
import { Request, ResourceReconciler, Result } from "java:io.micronaut.kubernetes.client.openapi.operator.controller.reconciler";
import { TaskExecutors } from "java:io.micronaut.scheduling";
import { ExecuteOn } from "java:io.micronaut.scheduling.annotation";
// end::reconciler[]
import { Duration } from "java:java.time";
import { HashMap } from "java:java.util";
// tag::reconciler[]

// end::reconciler[]
@Requires({ property: "example.config-map-filters", notEquals: "true" })
// tag::reconciler[]
@Operator({ informer: Informer({ apiType: V1ConfigMap }) }) // <1>
export class ConfigMapReconciler implements ResourceReconciler<V1ConfigMap> { // <2>

    // end::reconciler[]
    constructor(private readonly coreV1Api: CoreV1Api, private readonly jsonMapper: JsonMapper) {
    }

    // tag::reconciler[]
    @ExecuteOn(TaskExecutors.BLOCKING)
    reconcile(request: Request, lister: OperatorResourceLister<V1ConfigMap>): Result { // <3>
        const configMap = lister.get(request).orElse(null); // <4>
        // .. reconcile  <5>
        // end::reconciler[]
        console.log(`Reconciling config map: ${request}`);
        if (configMap && !configMap.getMetadata()?.getAnnotations()?.containsKey("io.micronaut.operator")) {
            // a copy, as the lister returns the object of the cache, which only a successful update may change
            const changed = this.jsonMapper.readValue(this.jsonMapper.writeValueAsString(configMap), V1ConfigMap);
            const metadata = changed?.getMetadata();
            if (changed && metadata) {
                const annotations = metadata.getAnnotations() ?? new HashMap<string, string>();
                annotations.put("io.micronaut.operator", "processed");
                metadata.setAnnotations(annotations);
                try {
                    this.coreV1Api.replaceNamespacedConfigMap(metadata.getName(), metadata.getNamespace(), changed, null, null, null, null);
                } catch (e) {
                    console.error("Failed to update config map", e);
                    return new Result(true, Duration.ofSeconds(2));
                }
            }
        }
        // tag::reconciler[]
        return new Result(false); // <6>
    }
}
// end::reconciler[]
