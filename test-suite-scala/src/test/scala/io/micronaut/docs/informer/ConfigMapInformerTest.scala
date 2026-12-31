package io.micronaut.docs.informer

import io.kubernetes.client.openapi.models.{V1ConfigMap, V1ObjectMeta}
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ConfigMapInformerTest:

  private def configMap(name: String): V1ConfigMap =
    V1ConfigMap().metadata(V1ObjectMeta().name(name).namespace("default"))

  @Test
  def testTheHandlerRecordsTheEvents(): Unit =
    val informer = ConfigMapInformer()

    informer.onAdd(configMap("added"))
    informer.onUpdate(configMap("added"), configMap("updated"))
    informer.onDelete(configMap("deleted"), false)

    assertEquals(Seq("added"), informer.added.map(_.getMetadata.getName).toSeq)
    assertEquals(Seq("updated"), informer.updated.map(_.getMetadata.getName).toSeq)
    assertEquals(Seq("deleted"), informer.deleted.map(_.getMetadata.getName).toSeq)
