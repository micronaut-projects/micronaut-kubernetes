// tag::class[]
import { CoreV1ApiReactorClient } from "java:io.micronaut.kubernetes.client.reactor";
import { Singleton } from "java:jakarta.inject";

@Singleton
export class MyService {

    constructor(private readonly coreV1ApiReactorClient: CoreV1ApiReactorClient) {
    }

    async myMethod(namespace: string): Promise<void> {
        const v1PodList = await this.coreV1ApiReactorClient.listNamespacedPod(namespace).execute();
        // end::class[]
        console.log(`Found ${v1PodList?.getItems().size()} pods`);
        // tag::class[]
    }
}
// end::class[]
