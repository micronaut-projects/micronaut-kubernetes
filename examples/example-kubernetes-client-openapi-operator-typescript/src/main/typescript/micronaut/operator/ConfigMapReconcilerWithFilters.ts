import { Requires } from "java:io.micronaut.context.annotation";
import { Informer } from "java:io.micronaut.kubernetes.client.openapi.informer.handler";
import { V1ConfigMap } from "java:io.micronaut.kubernetes.client.openapi.model";
import { Operator, OperatorResourceLister } from "java:io.micronaut.kubernetes.client.openapi.operator";
import { Request, ResourceReconciler, Result } from "java:io.micronaut.kubernetes.client.openapi.operator.controller.reconciler";
import { OnAddFilter } from "./OnAddFilter";
import { OnDeleteFilter } from "./OnDeleteFilter";
import { OnUpdateFilter } from "./OnUpdateFilter";

// Only one informer per resource type and namespace can be registered, so this reconciler is
// enabled instead of ConfigMapReconciler by setting the example.config-map-filters property
@Requires({ property: "example.config-map-filters", value: "true" })
// tag::operator[]
@Operator({
    informer: Informer({ apiType: V1ConfigMap }),
    onAddFilter: OnAddFilter,
    onUpdateFilter: OnUpdateFilter,
    onDeleteFilter: OnDeleteFilter
})
export class ConfigMapReconcilerWithFilters implements ResourceReconciler<V1ConfigMap> {
    // end::operator[]

    reconcile(request: Request, lister: OperatorResourceLister<V1ConfigMap>): Result {
        console.log(`Reconciling annotated config map: ${request}`);
        // .. reconcile
        return new Result(false);
    }
    // tag::operator[]
}
// end::operator[]
