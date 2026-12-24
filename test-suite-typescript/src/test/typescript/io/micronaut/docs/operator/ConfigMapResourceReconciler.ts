// tag::reconciler[]
import { Request, Result } from "java:io.kubernetes.client.extended.controller.reconciler";
import { V1ConfigMap, V1ConfigMapList } from "java:io.kubernetes.client.openapi.models";
import { Informer } from "java:io.micronaut.kubernetes.client.informer";
import { Operator, OperatorResourceLister, ResourceReconciler } from "java:io.micronaut.kubernetes.client.operator";
// end::reconciler[]
import { Requires } from "java:io.micronaut.context.annotation";
import { OneObject } from "java:io.micronaut.context.typescript";
import { LeaseAcquiredEvent } from "java:io.micronaut.kubernetes.client.operator.event";
import { EventListener } from "java:io.micronaut.runtime.event.annotation";

// @OneObject, as the fields are written by one call and read by another
@OneObject
@Requires({ property: "spec.name", value: "ConfigMapResourceReconcilerSpec" })
// tag::reconciler[]

@Operator({ informer: Informer({ apiType: V1ConfigMap, apiListType: V1ConfigMapList }) }) // <1>
export class ConfigMapResourceReconciler implements ResourceReconciler<V1ConfigMap> { // <2>

    // end::reconciler[]
    private readonly requests: string[] = [];
    private leaseAcquired = false;

    // tag::reconciler[]
    reconcile(request: Request, lister: OperatorResourceLister<V1ConfigMap>): Result { // <3>
        const resource = lister.get(request).orElse(null); // <4>
        // .. reconcile  <5>
        // end::reconciler[]
        if (resource) {
            this.requests.push(resource.getMetadata()!.getName()!);
        }
        // tag::reconciler[]
        return new Result(false); // <6>
    }
    // end::reconciler[]

    getRequests(): string[] {
        return this.requests;
    }

    isLeaseAcquired(): boolean {
        return this.leaseAcquired;
    }

    @EventListener
    onBecomingLeader(leaseAcquiredEvent: LeaseAcquiredEvent): void {
        this.leaseAcquired = true;
    }
// tag::reconciler[]
}
// end::reconciler[]
