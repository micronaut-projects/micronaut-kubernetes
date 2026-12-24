package io.micronaut.docs.openapi.informer.example1

import io.micronaut.context.annotation.{BootstrapContextCompatible, Requires}
import io.micronaut.core.annotation.Nullable
import io.micronaut.http.annotation.{Body, Consumes, Delete, Get, PathVariable, Post, Put, QueryValue}
import io.micronaut.http.client.annotation.Client
import io.micronaut.kubernetes.client.openapi.model.V1DeleteOptions
import io.micronaut.kubernetes.client.openapi.reactor.annotation.KubernetesClientApiReactor
import io.micronaut.kubernetes.client.openapi.response.DeleteResponse
import reactor.core.publisher.Mono

@Requires(property = "spec.name", value = "CustomObjectInformer1Spec")
//tag::get[]
@KubernetesClientApiReactor
@BootstrapContextCompatible
@Client("kubernetes")
trait CustomObjectApiReactor:

  @Post("/apis/custom.test.io/v1/namespaces/{namespace}/customobjects")
  @Consumes(Array("application/json", "application/yaml", "application/vnd.kubernetes.protobuf", "application/cbor"))
  def createNamespacedCustomObject(
    @PathVariable("namespace") namespace: String,
    @Body body: CustomObject,
    @QueryValue("pretty") @Nullable pretty: String,
    @QueryValue("dryRun") @Nullable dryRun: String,
    @QueryValue("fieldManager") @Nullable fieldManager: String,
    @QueryValue("fieldValidation") @Nullable fieldValidation: String
  ): Mono[CustomObject]

  @Delete("/apis/custom.test.io/v1/namespaces/{namespace}/customobjects/{name}")
  @Consumes(Array("application/json", "application/yaml", "application/vnd.kubernetes.protobuf", "application/cbor"))
  def deleteNamespacedCustomObject(
    @PathVariable("name") name: String,
    @PathVariable("namespace") namespace: String,
    @QueryValue("pretty") @Nullable pretty: String,
    @QueryValue("dryRun") @Nullable dryRun: String,
    @QueryValue("gracePeriodSeconds") @Nullable gracePeriodSeconds: Integer,
    @QueryValue("ignoreStoreReadErrorWithClusterBreakingPotential") @Nullable
    ignoreStoreReadErrorWithClusterBreakingPotential: java.lang.Boolean,
    @QueryValue("orphanDependents") @Nullable orphanDependents: java.lang.Boolean,
    @QueryValue("propagationPolicy") @Nullable propagationPolicy: String,
    @Body @Nullable body: V1DeleteOptions
  ): Mono[DeleteResponse[CustomObject]]

  @Get("/apis/custom.test.io/v1/namespaces/{namespace}/customobjects")
  @Consumes(Array("application/json", "application/yaml", "application/vnd.kubernetes.protobuf", "application/cbor", "application/json;stream=watch", "application/vnd.kubernetes.protobuf;stream=watch", "application/cbor-seq"))
  def listNamespacedCustomObject(
    @PathVariable("namespace") namespace: String,
    @QueryValue("pretty") @Nullable pretty: String,
    @QueryValue("allowWatchBookmarks") @Nullable allowWatchBookmarks: java.lang.Boolean,
    @QueryValue("continue") @Nullable _continue: String,
    @QueryValue("fieldSelector") @Nullable fieldSelector: String,
    @QueryValue("labelSelector") @Nullable labelSelector: String,
    @QueryValue("limit") @Nullable limit: Integer,
    @QueryValue("resourceVersion") @Nullable resourceVersion: String,
    @QueryValue("resourceVersionMatch") @Nullable resourceVersionMatch: String,
    @QueryValue("sendInitialEvents") @Nullable sendInitialEvents: java.lang.Boolean,
    @QueryValue("timeoutSeconds") @Nullable timeoutSeconds: Integer,
    @QueryValue("watch") @Nullable watch: java.lang.Boolean
  ): Mono[CustomObjectList]

  @Get("/apis/custom.test.io/v1/namespaces/{namespace}/customobjects/{name}")
  @Consumes(Array("application/json", "application/yaml", "application/vnd.kubernetes.protobuf", "application/cbor"))
  def readNamespacedCustomObject(
    @PathVariable("name") name: String,
    @PathVariable("namespace") namespace: String,
    @QueryValue("pretty") @Nullable pretty: String
  ): Mono[CustomObject]

  @Put("/apis/custom.test.io/v1/namespaces/{namespace}/customobjects/{name}")
  @Consumes(Array("application/json", "application/yaml", "application/vnd.kubernetes.protobuf", "application/cbor"))
  def replaceNamespacedCustomObject(
    @PathVariable("name") name: String,
    @PathVariable("namespace") namespace: String,
    @Body body: CustomObject,
    @QueryValue("pretty") @Nullable pretty: String,
    @QueryValue("dryRun") @Nullable dryRun: String,
    @QueryValue("fieldManager") @Nullable fieldManager: String,
    @QueryValue("fieldValidation") @Nullable fieldValidation: String
  ): Mono[CustomObject]
//end::get[]
