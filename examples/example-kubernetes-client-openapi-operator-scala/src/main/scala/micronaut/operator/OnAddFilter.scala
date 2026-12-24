//tag::class[]
package micronaut.operator

import io.micronaut.kubernetes.client.openapi.model.V1ConfigMap
import jakarta.inject.Singleton

import java.util.function.Predicate

@Singleton
class OnAddFilter extends Predicate[V1ConfigMap]:

  override def test(configMap: V1ConfigMap): Boolean =
    Option(configMap.getMetadata.getAnnotations).exists(_.containsKey("io.micronaut.operator"))
//end::class[]
