package io.micronaut.docs.informer

import io.kubernetes.client.informer.ResourceEventHandler
import io.kubernetes.client.openapi.models.{V1ConfigMap, V1ConfigMapList}
import io.micronaut.context.annotation.Requires
import io.micronaut.kubernetes.client.informer.Informer
import org.slf4j.LoggerFactory

import scala.collection.mutable.ListBuffer

@Requires(property = "spec.name", value = "ConfigMapInformerSpec")
//tag::handler[]
@Informer(apiType = classOf[V1ConfigMap], apiListType = classOf[V1ConfigMapList]) // <1>
class ConfigMapInformer extends ResourceEventHandler[V1ConfigMap]: // <2>
//end::handler[]

  private val log = LoggerFactory.getLogger(classOf[ConfigMapInformer])

  val added: ListBuffer[V1ConfigMap] = ListBuffer.empty
  val updated: ListBuffer[V1ConfigMap] = ListBuffer.empty
  val deleted: ListBuffer[V1ConfigMap] = ListBuffer.empty
//tag::handler[]

  override def onAdd(obj: V1ConfigMap): Unit = {
    //end::handler[]
    log.info("ADDED CONFIG MAP: {}", obj)
    added += obj
    //tag::handler[]
  }

  override def onUpdate(oldObj: V1ConfigMap, newObj: V1ConfigMap): Unit = {
    //end::handler[]
    log.info("UPDATED CONFIG MAP: {}", newObj)
    updated += newObj
    //tag::handler[]
  }

  override def onDelete(obj: V1ConfigMap, deletedFinalStateUnknown: Boolean): Unit = {
    //end::handler[]
    log.info("DELETED CONFIG MAP: {}", obj)
    deleted += obj
    //tag::handler[]
  }
//end::handler[]
