import { InMemoryKubernetesApi } from "java:io.micronaut.kubernetes.typescript.test";
import { TaskExecutors } from "java:io.micronaut.scheduling";
import { ExecuteOn } from "java:io.micronaut.scheduling.annotation";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { MyService } from "./MyService";
import { MyService as ReactorService } from "./reactor/MyService";
import { MyService as RxJavaService } from "./rxjava3/MyService";

@MicronautTest
export class MyServiceTest {

    @Inject private readonly service!: MyService;
    @Inject private readonly reactorService!: ReactorService;
    @Inject private readonly rxJavaService!: RxJavaService;

    @Test
    @ExecuteOn(TaskExecutors.BLOCKING)
    theClientListsThePods(): void {
        this.service.myMethod("blocking");
        Assertions.assertEquals(1, InMemoryKubernetesApi.requests("/api/v1/namespaces/blocking/pods"));
    }

    @Test
    async theReactorClientListsThePods(): Promise<void> {
        await this.reactorService.myMethod("reactor");
        Assertions.assertEquals(1, InMemoryKubernetesApi.requests("/api/v1/namespaces/reactor/pods"));
    }

    @Test
    async theRxJavaClientListsThePods(): Promise<void> {
        await this.rxJavaService.myMethod("rxjava");
        Assertions.assertEquals(1, InMemoryKubernetesApi.requests("/api/v1/namespaces/rxjava/pods"));
    }
}
