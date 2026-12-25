import { OneObject } from "java:io.micronaut.context.typescript";
import { Controller, Get } from "java:io.micronaut.http.annotation";
import { CoreV1ApiWatcher } from "java:io.micronaut.kubernetes.client.openapi.watcher.api";
import { Inject } from "java:jakarta.inject";
import { NotNull } from "java:jakarta.validation.constraints";

@OneObject
@Controller("/secrets")
export class SecretController {

    @Inject private readonly coreV1ApiWatcher!: CoreV1ApiWatcher;

    private readonly watched = new Set<string>();

    @Get("/{namespace}")
    startWatchingSecrets(@NotNull namespace: string): void {
        if (this.watched.has(namespace)) {
            return;
        }
        this.watched.add(namespace);
        this.watchSecrets(namespace)
            .catch(e => console.error("Failed to watch the secrets", e))
            .finally(() => this.watched.delete(namespace));
    }

    private async watchSecrets(namespace: string): Promise<void> {
        const events = this.coreV1ApiWatcher.listNamespacedSecret(namespace, null, null, null, null, null, null, null, null, null, null, null, true);
        for await (const event of events) {
            console.log(`${event.type()} ${event.object()?.getMetadata()?.getName()}`);
        }
    }
}
