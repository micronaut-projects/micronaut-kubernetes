import { Requires } from "java:io.micronaut.context.annotation";
import { Consumes, Get, PathVariable, QueryValue } from "java:io.micronaut.http.annotation";
import { Client } from "java:io.micronaut.http.client.annotation";
import { WatchEvent } from "java:io.micronaut.kubernetes.client.openapi.watcher";
import { KubernetesClientApiWatcher } from "java:io.micronaut.kubernetes.client.openapi.watcher.annotation";
import { Flux } from "java:reactor.core.publisher";
import { provided, type int } from "micronaut";
import { CustomObject } from "./CustomObject";

@Requires({ property: "spec.name", value: "CustomObjectInformer1Spec" })
// tag::get[]
@KubernetesClientApiWatcher
@Client("kubernetes")
export abstract class CustomObjectApiWatcher {

    @Get("/apis/custom.test.io/v1/namespaces/{namespace}/customobjects")
    @Consumes(["application/json", "application/yaml", "application/vnd.kubernetes.protobuf", "application/cbor", "application/json;stream=watch", "application/vnd.kubernetes.protobuf;stream=watch", "application/cbor-seq"])
    listCustomObject(
        @PathVariable("namespace") namespace: string,
        @QueryValue("pretty") pretty: string | null,
        @QueryValue("allowWatchBookmarks") allowWatchBookmarks: boolean | null,
        @QueryValue("continue") _continue: string | null,
        @QueryValue("fieldSelector") fieldSelector: string | null,
        @QueryValue("labelSelector") labelSelector: string | null,
        @QueryValue("limit") limit: int | null,
        @QueryValue("resourceVersion") resourceVersion: string | null,
        @QueryValue("resourceVersionMatch") resourceVersionMatch: string | null,
        @QueryValue("sendInitialEvents") sendInitialEvents: boolean | null,
        @QueryValue("timeoutSeconds") timeoutSeconds: int | null,
        @QueryValue("watch") watch: boolean | null
    ): Flux<WatchEvent<CustomObject>> {
        return provided();
    }
}
// end::get[]
