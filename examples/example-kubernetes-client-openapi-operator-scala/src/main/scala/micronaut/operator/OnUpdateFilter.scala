//tag::class[]
package micronaut.operator

import io.micronaut.kubernetes.client.openapi.model.V1ConfigMap
import jakarta.inject.Singleton

import java.util.function.BiPredicate

@Singleton
class OnUpdateFilter extends BiPredicate[V1ConfigMap, V1ConfigMap]:

  override def test(oldConfigMap: V1ConfigMap, newConfigMap: V1ConfigMap): Boolean =
    Option(newConfigMap.getMetadata.getAnnotations).exists(_.containsKey("io.micronaut.operator"))
//end::class[]
