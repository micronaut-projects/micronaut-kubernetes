import { TypeNameMapper } from "java:io.micronaut.kubernetes.client.openapi.watcher.mapper";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";

@MicronautTest
export class CustomTypeNameMapperTest {

    @Inject private readonly mappers!: TypeNameMapper[];

    @Test
    theMapperIsRegistered(): void {
        const names = this.mappers.map(mapper => mapper.getMappings().get("io.micronaut.docs.openapi.informer.example2.CustomObjectCollection"));
        Assertions.assertTrue(names.includes("io.micronaut.docs.openapi.informer.example2.CustomObject"));
    }
}
