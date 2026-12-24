import { Controller, Get } from "java:io.micronaut.http.annotation";
import { CoreV1Api } from "java:io.micronaut.kubernetes.client.openapi.api";
import { TaskExecutors } from "java:io.micronaut.scheduling";
import { ExecuteOn } from "java:io.micronaut.scheduling.annotation";
import { Inject } from "java:jakarta.inject";
import { NotNull } from "java:jakarta.validation.constraints";

@Controller("/pods")
@ExecuteOn(TaskExecutors.BLOCKING)
export class PodController {

    @Inject private readonly coreV1Api!: CoreV1Api;

    @Get("/{namespace}/{name}")
    getPod(@NotNull namespace: string, @NotNull name: string): string | undefined {
        const pod = this.coreV1Api.readNamespacedPod(name, namespace, null);
        return pod.getStatus()?.getPhase();
    }

    @Get("/{namespace}")
    getPods(@NotNull namespace: string): Record<string, string> {
        const podList = this.coreV1Api.listNamespacedPod(namespace, null, null, null, null, null, null, null, null, null, null, null, null);
        const phases: Record<string, string> = {};
        for (const pod of podList.getItems()) {
            const status = pod.getStatus();
            if (status) {
                phases[pod.getMetadata().getName()] = status.getPhase();
            }
        }
        return phases;
    }
}
