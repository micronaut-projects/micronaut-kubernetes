import { Controller, Get } from "java:io.micronaut.http.annotation";
import { CoreV1ApiWatcher } from "java:io.micronaut.kubernetes.client.openapi.watcher.api";
import { Inject } from "java:jakarta.inject";
import { NotNull } from "java:jakarta.validation.constraints";

@Controller("/secrets")
export class SecretController {

    @Inject private readonly coreV1ApiWatcher!: CoreV1ApiWatcher;

    @Get("/{namespace}")
    startWatchingSecrets(@NotNull namespace: string): void {
        this.watchSecrets(namespace)
            .catch(e => console.error("Failed to watch the secrets", e));
    }

    private async watchSecrets(namespace: string): Promise<void> {
        const events = this.coreV1ApiWatcher.listNamespacedSecret(namespace, null, null, null, null, null, null, null, null, null, null, null, true);
        for await (const event of events) {
            console.log(`${event.type()} ${event.object()?.getMetadata()?.getName()}`);
        }
    }
}
