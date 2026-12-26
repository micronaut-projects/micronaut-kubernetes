package micronaut.client.configmap

import io.micronaut.context.annotation.Requires
import io.micronaut.context.env.Environment
import io.micronaut.http.annotation.{Controller, Get}
import io.micronaut.kubernetes.client.openapi.informer.SharedIndexInformerFactory
import io.micronaut.kubernetes.client.openapi.model.V1ConfigMap
import io.micronaut.kubernetes.client.openapi.resolver.NamespaceResolver

import java.util
import java.util.Optional

@Requires(env = Array(Environment.KUBERNETES))
@Controller("config-maps")
class ConfigMapController(
  sharedIndexInformerFactory: SharedIndexInformerFactory,
  namespaceResolver: NamespaceResolver
):

  @Get
  //tag::getAll[]
  def all(): util.List[V1ConfigMap] =
    val namespace = namespaceResolver.resolveNamespace()
    val informer = sharedIndexInformerFactory.getExistingSharedIndexInformer(classOf[V1ConfigMap], namespace)
    val indexer = informer.getIndexer
    indexer.list()
  //end::getAll[]

  @Get("/{name}")
  def configMap(name: String): Optional[V1ConfigMap] =
    val namespace = namespaceResolver.resolveNamespace()
    //tag::get[]
    val informer = sharedIndexInformerFactory.getExistingSharedIndexInformer(classOf[V1ConfigMap], namespace)
    //end::get[]
    val indexer = informer.getIndexer
    Optional.ofNullable(indexer.getByKey(s"$namespace/$name"))
