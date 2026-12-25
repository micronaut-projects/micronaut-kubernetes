import { Controller, Get } from "java:io.micronaut.http.annotation";
import { CoreV1ApiReactor } from "java:io.micronaut.kubernetes.client.openapi.reactor.api";
import { Inject } from "java:jakarta.inject";
import { NotNull } from "java:jakarta.validation.constraints";

@Controller("/pods")
export class PodController {

    @Inject private readonly coreV1ApiReactor!: CoreV1ApiReactor;

    @Get("/{namespace}/{name}")
    async getPod(@NotNull namespace: string, @NotNull name: string): Promise<string | undefined> {
        const pod = await this.coreV1ApiReactor.readNamespacedPod(name, namespace, null);
        return pod?.getStatus()?.getPhase();
    }

    @Get("/{namespace}")
    async getPods(@NotNull namespace: string): Promise<Record<string, string>> {
        const podList = await this.coreV1ApiReactor.listNamespacedPod(namespace, null, null, null, null, null, null, null, null, null, null, null, null);
        const phases: Record<string, string> = {};
        for (const pod of podList?.getItems() ?? []) {
            const status = pod.getStatus();
            if (status) {
                phases[pod.getMetadata().getName()] = status.getPhase();
            }
        }
        return phases;
    }
}
