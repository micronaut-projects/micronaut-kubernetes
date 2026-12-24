//tag::class[]
package micronaut.client.configmap

import io.micronaut.context.annotation.Context
//end::class[]
import io.micronaut.context.annotation.Requires
import io.micronaut.context.env.Environment
//tag::class[]
import io.micronaut.kubernetes.client.openapi.informer.SharedIndexInformerFactory
import io.micronaut.kubernetes.client.openapi.informer.handler.ResourceEventHandler
import io.micronaut.kubernetes.client.openapi.model.V1ConfigMap
import io.micronaut.kubernetes.client.openapi.resolver.NamespaceResolver
import jakarta.annotation.PostConstruct
import org.slf4j.LoggerFactory

//end::class[]
@Requires(env = Array(Environment.KUBERNETES))
//tag::class[]
@Context
class ConfigMapInformer(sharedIndexInformerFactory: SharedIndexInformerFactory, namespaceResolver: NamespaceResolver):

  private val log = LoggerFactory.getLogger(classOf[ConfigMapInformer])

  @PostConstruct
  def initialize(): Unit =
    val namespace = namespaceResolver.resolveNamespace()
    val sharedIndexInformer = sharedIndexInformerFactory.sharedIndexInformerFor(classOf[V1ConfigMap], namespace)
    sharedIndexInformer.addEventHandler(
      new ResourceEventHandler[V1ConfigMap]:
        override def onAdd(obj: V1ConfigMap): Unit =
          log.info("{} config map added!", obj.getMetadata.getName)

        override def onUpdate(oldObj: V1ConfigMap, newObj: V1ConfigMap): Unit =
          log.info("{} config map updated!", oldObj.getMetadata.getName)

        override def onDelete(obj: V1ConfigMap, deletedFinalStateUnknown: Boolean): Unit =
          log.info("{} config map deleted!", obj.getMetadata.getName)
    )
//end::class[]
