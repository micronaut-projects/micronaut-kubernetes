import { Replaces } from "java:io.micronaut.context.annotation";
import { LockIdentityProvider } from "java:io.micronaut.kubernetes.client.openapi.operator.leaderelection";
import { Singleton } from "java:jakarta.inject";

// The default one takes the name of the pod, which a test does not have
@Singleton
@Replaces(LockIdentityProvider)
export class TestLockIdentityProvider implements LockIdentityProvider {

    getIdentity(): string {
        return "typescript-test";
    }
}
