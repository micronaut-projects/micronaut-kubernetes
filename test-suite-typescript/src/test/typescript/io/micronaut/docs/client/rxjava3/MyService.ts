// tag::class[]
import { CoreV1ApiRxClient } from "java:io.micronaut.kubernetes.client.rxjava3";
import { Singleton } from "java:jakarta.inject";

@Singleton
export class MyService {

    constructor(private readonly coreV1ApiRxClient: CoreV1ApiRxClient) {
    }

    async myMethod(namespace: string): Promise<void> {
        const v1PodList = await this.coreV1ApiRxClient.listNamespacedPod(namespace).execute().toCompletionStage();
        // end::class[]
        console.log(`Found ${v1PodList?.getItems().size()} pods`);
        // tag::class[]
    }
}
// end::class[]
