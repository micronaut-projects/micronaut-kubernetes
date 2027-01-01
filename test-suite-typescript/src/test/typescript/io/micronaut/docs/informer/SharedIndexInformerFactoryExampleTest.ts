import { Environment } from "java:io.micronaut.context.env";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { SharedIndexInformerFactoryExample } from "./SharedIndexInformerFactoryExample";

@MicronautTest({ environments: [Environment.KUBERNETES] })
export class SharedIndexInformerFactoryExampleTest {

    @Inject private readonly example!: SharedIndexInformerFactoryExample;

    @Test
    anInformerIsCreatedOnce(): void {
        Assertions.assertNull(this.example.getInformer());
        const informer = this.example.createInformer();
        Assertions.assertSame(informer, this.example.getInformer());
    }
}
