package io.micronaut.docs.openapi.informer.example1

import io.micronaut.kubernetes.client.openapi.common.KubernetesListObject
import io.micronaut.kubernetes.client.openapi.model.V1ListMeta
import io.micronaut.serde.annotation.Serdeable

//tag::get[]
import java.util

@Serdeable
case class CustomObjectList(apiVersion: String, kind: String, metadata: V1ListMeta, items: util.List[CustomObject])
  extends KubernetesListObject:

  override def getApiVersion: String = apiVersion

  override def getKind: String = kind

  override def getMetadata: V1ListMeta = metadata

  override def getItems: util.List[CustomObject] = items
//end::get[]
