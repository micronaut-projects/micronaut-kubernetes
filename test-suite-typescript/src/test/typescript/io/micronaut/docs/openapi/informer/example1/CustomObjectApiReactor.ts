import { BootstrapContextCompatible, Requires } from "java:io.micronaut.context.annotation";
import { Body, Consumes, Delete, Get, PathVariable, Post, Put, QueryValue } from "java:io.micronaut.http.annotation";
import { Client } from "java:io.micronaut.http.client.annotation";
import { V1DeleteOptions } from "java:io.micronaut.kubernetes.client.openapi.model";
import { KubernetesClientApiReactor } from "java:io.micronaut.kubernetes.client.openapi.reactor.annotation";
import { DeleteResponse } from "java:io.micronaut.kubernetes.client.openapi.response";
import { Mono } from "java:reactor.core.publisher";
import { provided, type int } from "micronaut";
import { CustomObject } from "./CustomObject";
import { CustomObjectList } from "./CustomObjectList";

@Requires({ property: "spec.name", value: "CustomObjectInformer1Spec" })
// tag::get[]
@KubernetesClientApiReactor
@BootstrapContextCompatible
@Client("kubernetes")
export abstract class CustomObjectApiReactor {

    @Post("/apis/custom.test.io/v1/namespaces/{namespace}/customobjects")
    @Consumes(["application/json", "application/yaml", "application/vnd.kubernetes.protobuf", "application/cbor"])
    createNamespacedCustomObject(
        @PathVariable("namespace") namespace: string,
        @Body body: CustomObject,
        @QueryValue("pretty") pretty: string | null,
        @QueryValue("dryRun") dryRun: string | null,
        @QueryValue("fieldManager") fieldManager: string | null,
        @QueryValue("fieldValidation") fieldValidation: string | null
    ): Mono<CustomObject> {
        return provided();
    }

    @Delete("/apis/custom.test.io/v1/namespaces/{namespace}/customobjects/{name}")
    @Consumes(["application/json", "application/yaml", "application/vnd.kubernetes.protobuf", "application/cbor"])
    deleteNamespacedCustomObject(
        @PathVariable("name") name: string,
        @PathVariable("namespace") namespace: string,
        @QueryValue("pretty") pretty: string | null,
        @QueryValue("dryRun") dryRun: string | null,
        @QueryValue("gracePeriodSeconds") gracePeriodSeconds: int | null,
        @QueryValue("ignoreStoreReadErrorWithClusterBreakingPotential") ignoreStoreReadErrorWithClusterBreakingPotential: boolean | null,
        @QueryValue("orphanDependents") orphanDependents: boolean | null,
        @QueryValue("propagationPolicy") propagationPolicy: string | null,
        @Body body: V1DeleteOptions | null
    ): Mono<DeleteResponse<CustomObject>> {
        return provided();
    }

    @Get("/apis/custom.test.io/v1/namespaces/{namespace}/customobjects")
    @Consumes(["application/json", "application/yaml", "application/vnd.kubernetes.protobuf", "application/cbor", "application/json;stream=watch", "application/vnd.kubernetes.protobuf;stream=watch", "application/cbor-seq"])
    listNamespacedCustomObject(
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
    ): Mono<CustomObjectList> {
        return provided();
    }

    @Get("/apis/custom.test.io/v1/namespaces/{namespace}/customobjects/{name}")
    @Consumes(["application/json", "application/yaml", "application/vnd.kubernetes.protobuf", "application/cbor"])
    readNamespacedCustomObject(
        @PathVariable("name") name: string,
        @PathVariable("namespace") namespace: string,
        @QueryValue("pretty") pretty: string | null
    ): Mono<CustomObject> {
        return provided();
    }

    @Put("/apis/custom.test.io/v1/namespaces/{namespace}/customobjects/{name}")
    @Consumes(["application/json", "application/yaml", "application/vnd.kubernetes.protobuf", "application/cbor"])
    replaceNamespacedCustomObject(
        @PathVariable("name") name: string,
        @PathVariable("namespace") namespace: string,
        @Body body: CustomObject,
        @QueryValue("pretty") pretty: string | null,
        @QueryValue("dryRun") dryRun: string | null,
        @QueryValue("fieldManager") fieldManager: string | null,
        @QueryValue("fieldValidation") fieldValidation: string | null
    ): Mono<CustomObject> {
        return provided();
    }
}
// end::get[]
