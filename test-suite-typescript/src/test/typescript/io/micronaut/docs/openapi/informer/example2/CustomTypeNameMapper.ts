import { TypeNameMapper } from "java:io.micronaut.kubernetes.client.openapi.watcher.mapper";
import { Singleton } from "java:jakarta.inject";

// tag::get[]
@Singleton
export class CustomTypeNameMapper implements TypeNameMapper.Required {

    getMappings(): Map<string, string> {
        const mappings = new Map<string, string>();
        mappings.set("io.micronaut.docs.openapi.informer.example2.CustomObjectCollection", "io.micronaut.docs.openapi.informer.example2.CustomObject");
        return mappings;
    }
}
// end::get[]
