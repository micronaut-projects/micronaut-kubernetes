//tag::class[]
package micronaut.operator

import io.micronaut.context.annotation.Context
//end::class[]
import io.micronaut.context.annotation.Requires
import io.micronaut.context.env.Environment
//tag::class[]
import io.micronaut.kubernetes.client.openapi.informer.SharedIndexInformerFactory
import io.micronaut.kubernetes.client.openapi.model.V1Secret
import io.micronaut.kubernetes.client.openapi.operator.OperatorResourceLister
import io.micronaut.kubernetes.client.openapi.operator.controller.ControllerFactory
import io.micronaut.kubernetes.client.openapi.operator.controller.reconciler.{Request, ResourceReconciler, Result}
import io.micronaut.kubernetes.client.openapi.resolver.NamespaceResolver
import org.slf4j.LoggerFactory

import java.util.Collections
import scala.jdk.OptionConverters.*

//end::class[]
@Requires(env = Array(Environment.KUBERNETES))
//tag::class[]
@Context
class SecretOperator(
  sharedIndexInformerFactory: SharedIndexInformerFactory,
  controllerFactory: ControllerFactory,
  namespaceResolver: NamespaceResolver
):

  private val log = LoggerFactory.getLogger(classOf[SecretOperator])
  private val namespace = namespaceResolver.resolveNamespace()

  sharedIndexInformerFactory.sharedIndexInformerFor(classOf[V1Secret], namespace)
  controllerFactory.createController(classOf[V1Secret], Collections.singleton(namespace), SecretReconciler())

  private class SecretReconciler extends ResourceReconciler[V1Secret]:

    override def reconcile(request: Request, lister: OperatorResourceLister[V1Secret]): Result =
      val secret = lister.get(request).toScala
      log.info("Reconciling secret: {}", request)
      // .. reconcile
      Result(false)
//end::class[]
