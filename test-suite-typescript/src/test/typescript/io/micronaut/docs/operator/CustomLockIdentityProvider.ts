// tag::lockprovider[]
import { Replaces } from "java:io.micronaut.context.annotation";
import { LockIdentityProvider } from "java:io.micronaut.kubernetes.client.operator.leaderelection";
import { Singleton } from "java:jakarta.inject";
// end::lockprovider[]
import { Requires } from "java:io.micronaut.context.annotation";

@Requires({ env: "k8s" })
// tag::lockprovider[]

@Singleton
@Replaces(LockIdentityProvider)
export class CustomLockIdentityProvider implements LockIdentityProvider {

    getIdentity(): string {
        // ...
        // end::lockprovider[]
        return "typescript-test";
        // tag::lockprovider[]
    }
}
// end::lockprovider[]
