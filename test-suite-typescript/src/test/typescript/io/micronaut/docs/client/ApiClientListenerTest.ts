import { ApiClient } from "java:io.kubernetes.client.openapi";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";

@MicronautTest
export class ApiClientListenerTest {

    @Inject private readonly apiClient!: ApiClient;

    @Test
    theListenerCustomizesTheOkHttpClient(): void {
        Assertions.assertEquals(5345, this.apiClient.getHttpClient().readTimeoutMillis());
    }
}
