//tag::reconciler[]
package micronaut.operator

//end::reconciler[]
import io.micronaut.context.annotation.Requires
import io.micronaut.context.env.Environment
import io.micronaut.kubernetes.client.openapi.api.CoreV1Api
//tag::reconciler[]
import io.micronaut.kubernetes.client.openapi.informer.handler.Informer
import io.micronaut.kubernetes.client.openapi.model.V1ConfigMap
import io.micronaut.kubernetes.client.openapi.operator.controller.reconciler.{Request, ResourceReconciler, Result}
import io.micronaut.kubernetes.client.openapi.operator.{Operator, OperatorResourceLister}
//end::reconciler[]
import org.slf4j.LoggerFactory

import java.time.Duration
//tag::reconciler[]

import scala.jdk.OptionConverters.*
//end::reconciler[]
import scala.util.control.NonFatal
//tag::reconciler[]

//end::reconciler[]
@Requires(env = Array(Environment.KUBERNETES))
@Requires(property = "example.config-map-filters", notEquals = "true")
//tag::reconciler[]
@Operator(informer = new Informer(apiType = classOf[V1ConfigMap])) // <1>
class ConfigMapReconciler
  //end::reconciler[]
  (coreV1Api: CoreV1Api)
  //tag::reconciler[]
  extends ResourceReconciler[V1ConfigMap]: // <2>
//end::reconciler[]

  private val log = LoggerFactory.getLogger(classOf[ConfigMapReconciler])
//tag::reconciler[]

  override def reconcile(request: Request, lister: OperatorResourceLister[V1ConfigMap]): Result = // <3>
    val configMap = lister.get(request).toScala // <4>
    // .. reconcile  <5>
    //end::reconciler[]
    log.info("Reconciling config map {}, which exists: {}", request, configMap.isDefined)
    if configMap.exists(!markProcessed(_)) then return Result(true, Duration.ofSeconds(2))
    //tag::reconciler[]
    Result(false) // <6>
//end::reconciler[]

  /** Adds an annotation to a config map that does not have it yet, and returns whether that succeeded. */
  private def markProcessed(configMap: V1ConfigMap): Boolean =
    val metadata = configMap.getMetadata
    if metadata.getAnnotations == null then metadata.setAnnotations(java.util.HashMap())
    if metadata.getAnnotations.putIfAbsent("io.micronaut.operator", "processed") != null then true
    else
      try
        coreV1Api.replaceNamespacedConfigMap(metadata.getName, metadata.getNamespace, configMap, null, null, null, null)
        true
      catch
        case NonFatal(e) =>
          log.error("Failed to update config map", e)
          false
