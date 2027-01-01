import { ApiClient } from "java:io.kubernetes.client.openapi";
import { BeanCreatedEvent, BeanCreatedEventListener } from "java:io.micronaut.context.event";
import { Singleton } from "java:jakarta.inject";
import { TimeUnit } from "java:java.util.concurrent";

// tag::listener[]
@Singleton
export class ApiClientListener implements BeanCreatedEventListener<ApiClient> {

    onCreated(event: BeanCreatedEvent<ApiClient>): ApiClient {
        const apiClient = event.getBean();
        const okHttpClient = apiClient.getHttpClient().newBuilder()
            .readTimeout(5345, TimeUnit.MILLISECONDS)
            .build();
        apiClient.setHttpClient(okHttpClient);
        return apiClient;
    }
}
// end::listener[]
