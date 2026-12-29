package micronaut.operator

import io.micronaut.context.annotation.Requires
import io.micronaut.context.env.Environment
import io.micronaut.kubernetes.client.openapi.informer.handler.Informer
import io.micronaut.kubernetes.client.openapi.model.V1ConfigMap
import io.micronaut.kubernetes.client.openapi.operator.controller.reconciler.{Request, ResourceReconciler, Result}
import io.micronaut.kubernetes.client.openapi.operator.{Operator, OperatorResourceLister}
import org.slf4j.LoggerFactory

// Only one informer per resource type and namespace can be registered, so this reconciler is
// enabled instead of ConfigMapReconciler by setting the example.config-map-filters property
@Requires(env = Array(Environment.KUBERNETES))
@Requires(property = "example.config-map-filters", value = "true")
//tag::operator[]
@Operator(
  informer = new Informer(apiType = classOf[V1ConfigMap]),
  onAddFilter = classOf[OnAddFilter],
  onUpdateFilter = classOf[OnUpdateFilter],
  onDeleteFilter = classOf[OnDeleteFilter]
)
class ConfigMapReconcilerWithFilters extends ResourceReconciler[V1ConfigMap]:
//end::operator[]

  private val log = LoggerFactory.getLogger(classOf[ConfigMapReconcilerWithFilters])
//tag::operator[]

  override def reconcile(request: Request, lister: OperatorResourceLister[V1ConfigMap]): Result =
    //end::operator[]
    log.info("Reconciling annotated config map: {}", request)
    //tag::operator[]
    // .. reconcile
    Result(false)
//end::operator[]
