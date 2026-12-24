package io.micronaut.docs.operator
//tag::reconciler[]
import io.kubernetes.client.openapi.models.V1ConfigMap
import jakarta.inject.Singleton

import java.util.function.Predicate

@Singleton
class OnAddFilter extends Predicate[V1ConfigMap]:

  override def test(configMap: V1ConfigMap): Boolean =
    Option(configMap.getMetadata.getAnnotations).exists(_.containsKey("io.micronaut.operator"))
//end::reconciler[]
