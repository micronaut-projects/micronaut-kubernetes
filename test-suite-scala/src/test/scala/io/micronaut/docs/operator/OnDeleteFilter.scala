package io.micronaut.docs.operator
//tag::reconciler[]
import io.kubernetes.client.openapi.models.V1ConfigMap
import jakarta.inject.Singleton

import java.util.function.BiPredicate

@Singleton
class OnDeleteFilter extends BiPredicate[V1ConfigMap, java.lang.Boolean]:

  override def test(configMap: V1ConfigMap, deletedFinalStateUnknown: java.lang.Boolean): Boolean =
    Option(configMap.getMetadata.getAnnotations).exists(_.containsKey("io.micronaut.operator"))
//end::reconciler[]
