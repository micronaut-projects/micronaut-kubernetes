import { Property } from "java:io.micronaut.context.annotation";
import { Environment } from "java:io.micronaut.context.env";
import { V1ObjectMeta } from "java:io.micronaut.kubernetes.client.openapi.model";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { eventually } from "../../../eventually";
import { CustomObject } from "./CustomObject";
import { CustomObjectApiReactor } from "./CustomObjectApiReactor";
import { CustomObjectApiWatcher } from "./CustomObjectApiWatcher";
import { CustomObjectEventHandler } from "./CustomObjectEventHandler";

@MicronautTest({ environments: [Environment.KUBERNETES] })
@Property({ name: "spec.name", value: "CustomObjectInformer1Spec" })
export class CustomObjectInformerTest {

    @Inject private readonly api!: CustomObjectApiReactor;
    @Inject private readonly watcher!: CustomObjectApiWatcher;
    @Inject private readonly handler!: CustomObjectEventHandler;

    private customObject(value: string): CustomObject {
        const metadata = new V1ObjectMeta();
        metadata.setName("custom");
        const object = new CustomObject();
        object.apiVersion = "custom.test.io/v1";
        object.kind = "CustomObject";
        object.metadata = metadata;
        object.value = value;
        return object;
    }

    @Test
    async theInformerFollowsTheCustomResource(): Promise<void> {
        await this.api.createNamespacedCustomObject("default", this.customObject("first"), null, null, null, null);
        await eventually(() => this.handler.getEvents().includes("added custom first"));

        const read = await this.api.readNamespacedCustomObject("custom", "default", null);
        Assertions.assertEquals("first", read!.value);
        const list = await this.api.listNamespacedCustomObject("default", null, null, null, null, null, null, null, null, null, null, null);
        Assertions.assertEquals("CustomObjectList", list!.kind);
        Assertions.assertEquals("first", list!.items.map(item => item.value).join());

        await this.api.replaceNamespacedCustomObject("custom", "default", this.customObject("second"), null, null, null, null);
        await eventually(() => this.handler.getEvents().includes("updated custom second"));

        for await (const event of this.watcher.listCustomObject("default", null, null, null, null, null, null, null, null, null, null, true)) {
            Assertions.assertEquals("custom", event.object()!.metadata!.getName());
            break;
        }

        await this.api.deleteNamespacedCustomObject("custom", "default", null, null, null, null, null, null, null);
        await eventually(() => this.handler.getEvents().includes("deleted custom second"));
    }
}
