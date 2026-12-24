package io.micronaut.docs.openapi.informer.example1

import io.micronaut.kubernetes.client.openapi.common.KubernetesObject
import io.micronaut.kubernetes.client.openapi.model.V1ObjectMeta
import io.micronaut.serde.annotation.Serdeable

//tag::get[]
@Serdeable
case class CustomObject(apiVersion: String, kind: String, metadata: V1ObjectMeta, value: String)
  extends KubernetesObject:

  override def getApiVersion: String = apiVersion

  override def getKind: String = kind

  override def getMetadata: V1ObjectMeta = metadata
//end::get[]
