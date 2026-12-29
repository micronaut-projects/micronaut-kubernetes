package io.micronaut.docs.informer

import io.kubernetes.client.openapi.models.V1ConfigMap
import io.micronaut.context.annotation.Requires
import io.micronaut.kubernetes.client.informer.SharedIndexInformerFactory
import jakarta.inject.Singleton

import scala.jdk.CollectionConverters.*

@Requires(property = "spec.name", value = "ConfigMapInformerSpec")
//tag::cache[]
@Singleton
class SharedInformerCache(sharedIndexInformerFactory: SharedIndexInformerFactory):

  /** Get all config maps from informer from namespace. */
  def getConfigMaps(namespace: String): Option[Seq[V1ConfigMap]] =
    Option(sharedIndexInformerFactory.getExistingSharedIndexInformer(namespace, classOf[V1ConfigMap]))
      .map(_.getIndexer.list().asScala.toSeq)
//end::cache[]
