// tag::class[]
import { CoreV1Api } from "java:io.kubernetes.client.openapi.apis";
import { TaskExecutors } from "java:io.micronaut.scheduling";
import { ExecuteOn } from "java:io.micronaut.scheduling.annotation";
import { Singleton } from "java:jakarta.inject";

@Singleton
export class MyService {

    constructor(private readonly coreV1Api: CoreV1Api) {
    }

    @ExecuteOn(TaskExecutors.BLOCKING)
    myMethod(namespace: string): void {
        const v1PodList = this.coreV1Api.listNamespacedPod(namespace).execute();
        // end::class[]
        console.log(`Found ${v1PodList.getItems().size()} pods`);
        // tag::class[]
    }
}
// end::class[]
