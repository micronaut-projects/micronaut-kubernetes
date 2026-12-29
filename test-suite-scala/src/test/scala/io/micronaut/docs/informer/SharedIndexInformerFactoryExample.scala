package io.micronaut.docs.informer

import io.kubernetes.client.informer.SharedIndexInformer
import io.kubernetes.client.openapi.models.{V1ConfigMap, V1ConfigMapList}
import io.micronaut.kubernetes.client.informer.SharedIndexInformerFactory

class SharedIndexInformerFactoryExample(factory: SharedIndexInformerFactory):

  def createInformer(): SharedIndexInformer[V1ConfigMap] =
    //tag::create[]
    val sharedIndexInformer = factory.sharedIndexInformerFor(
      classOf[V1ConfigMap], // <1>
      classOf[V1ConfigMapList], // <2>
      "configmaps", // <3>
      "", // <4>
      "default", // <5>
      null,
      null,
      true
    )
    //end::create[]
    sharedIndexInformer

  def getInformer: SharedIndexInformer[V1ConfigMap] =
    //tag::get[]
    val sharedIndexInformer = factory.getExistingSharedIndexInformer(
      "default", // <1>
      classOf[V1ConfigMap] // <2>
    )
    //end::get[]
    sharedIndexInformer
