// tag::class[]
import { Context } from "java:io.micronaut.context.annotation";
import { OneObject } from "java:io.micronaut.context.typescript";
import { SharedIndexInformerFactory } from "java:io.micronaut.kubernetes.client.openapi.informer";
import { V1Secret } from "java:io.micronaut.kubernetes.client.openapi.model";
import { OperatorResourceLister } from "java:io.micronaut.kubernetes.client.openapi.operator";
import { ControllerFactory } from "java:io.micronaut.kubernetes.client.openapi.operator.controller";
import { Request, ResourceReconciler, Result } from "java:io.micronaut.kubernetes.client.openapi.operator.controller.reconciler";
import { NamespaceResolver } from "java:io.micronaut.kubernetes.client.openapi.resolver";
import { Collections } from "java:java.util";

@OneObject
@Context
export class SecretOperator {

    constructor(
        sharedIndexInformerFactory: SharedIndexInformerFactory,
        controllerFactory: ControllerFactory,
        namespaceResolver: NamespaceResolver
    ) {
        const namespace = namespaceResolver.resolveNamespace();
        sharedIndexInformerFactory.sharedIndexInformerFor(V1Secret, namespace);
        controllerFactory.createController(V1Secret, Collections.singleton(namespace), new SecretReconciler());
    }
}

export class SecretReconciler implements ResourceReconciler<V1Secret> {

    reconcile(request: Request, lister: OperatorResourceLister<V1Secret>): Result {
        const secret = lister.get(request).orElse(null);
        console.log(`Reconciling secret: ${request}`);
        // .. reconcile
        return new Result(false);
    }
}
// end::class[]
