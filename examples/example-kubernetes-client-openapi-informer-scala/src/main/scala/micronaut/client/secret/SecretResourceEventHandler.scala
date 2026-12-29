//tag::class[]
package micronaut.client.secret

//end::class[]
import io.micronaut.context.annotation.Requires
import io.micronaut.context.env.Environment
//tag::class[]
import io.micronaut.kubernetes.client.openapi.informer.handler.{Informer, ResourceEventHandler}
import io.micronaut.kubernetes.client.openapi.model.V1Secret
import org.slf4j.LoggerFactory

//end::class[]
@Requires(env = Array(Environment.KUBERNETES))
//tag::class[]
@Informer(apiType = classOf[V1Secret]) // <1>
class SecretResourceEventHandler extends ResourceEventHandler[V1Secret]: // <2>

  private val log = LoggerFactory.getLogger(classOf[SecretResourceEventHandler])

  override def onAdd(obj: V1Secret): Unit =
    log.info("{} secret added!", obj.getMetadata.getName)

  override def onUpdate(oldObj: V1Secret, newObj: V1Secret): Unit =
    log.info("{} secret updated!", oldObj.getMetadata.getName)

  override def onDelete(obj: V1Secret, deletedFinalStateUnknown: Boolean): Unit =
    log.info("{} secret deleted!", obj.getMetadata.getName)
//end::class[]
