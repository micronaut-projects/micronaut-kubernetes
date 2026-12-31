package io.micronaut.docs.operator
//tag::reconciler[]

import io.kubernetes.client.extended.controller.reconciler.{Request, Result}
import io.kubernetes.client.openapi.models.{V1ConfigMap, V1ConfigMapList}
import io.micronaut.kubernetes.client.informer.Informer
import io.micronaut.kubernetes.client.operator.{Operator, OperatorResourceLister, ResourceReconciler}
//end::reconciler[]
import io.micronaut.context.annotation.Requires
import io.micronaut.kubernetes.client.operator.event.LeaseAcquiredEvent
import io.micronaut.runtime.event.annotation.EventListener

import java.util.concurrent.atomic.AtomicBoolean
import scala.collection.mutable.ListBuffer

@Requires(property = "spec.name", value = "ConfigMapResourceReconcilerWithFiltersSpec")
//tag::reconciler[]

@Operator(
  informer = new Informer(apiType = classOf[V1ConfigMap], apiListType = classOf[V1ConfigMapList]),
  onAddFilter = classOf[OnAddFilter], // <1>
  onUpdateFilter = classOf[OnUpdateFilter], // <2>
  onDeleteFilter = classOf[OnDeleteFilter] // <3>
)
class ConfigMapResourceReconcilerWithFilters extends ResourceReconciler[V1ConfigMap]:
//end::reconciler[]

  val requestList: ListBuffer[String] = ListBuffer.empty
  val leaseAcquired: AtomicBoolean = AtomicBoolean(false)

  @EventListener
  def onBecomingLeader(leaseAcquiredEvent: LeaseAcquiredEvent): Unit = leaseAcquired.set(true)
//tag::reconciler[]

  override def reconcile(request: Request, lister: OperatorResourceLister[V1ConfigMap]): Result =
    // .. reconcile
    //end::reconciler[]
    requestList += request.getName
    //tag::reconciler[]
    Result(false)
//end::reconciler[]
