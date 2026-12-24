//tag::reconciler[]
package micronaut.operator

//end::reconciler[]
import io.micronaut.context.annotation.Requires
import io.micronaut.context.env.Environment
//tag::reconciler[]
import io.micronaut.kubernetes.client.openapi.informer.handler.Informer
import io.micronaut.kubernetes.client.openapi.model.V1ConfigMap
import io.micronaut.kubernetes.client.openapi.operator.controller.reconciler.{Request, ResourceReconciler, Result}
import io.micronaut.kubernetes.client.openapi.operator.{Operator, OperatorResourceLister}
//end::reconciler[]
import org.slf4j.LoggerFactory
//tag::reconciler[]

import scala.jdk.OptionConverters.*

//end::reconciler[]
@Requires(env = Array(Environment.KUBERNETES))
@Requires(property = "example.config-map-filters", notEquals = "true")
//tag::reconciler[]
@Operator(informer = new Informer(apiType = classOf[V1ConfigMap])) // <1>
class ConfigMapReconciler extends ResourceReconciler[V1ConfigMap]: // <2>
//end::reconciler[]

  private val log = LoggerFactory.getLogger(classOf[ConfigMapReconciler])
//tag::reconciler[]

  override def reconcile(request: Request, lister: OperatorResourceLister[V1ConfigMap]): Result = // <3>
    val configMap = lister.get(request).toScala // <4>
    // .. reconcile  <5>
    //end::reconciler[]
    log.info("Reconciling config map {}, which exists: {}", request, configMap.isDefined)
    //tag::reconciler[]
    Result(false) // <6>
//end::reconciler[]
