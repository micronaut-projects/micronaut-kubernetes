package io.micronaut.docs.operator
//tag::reconciler[]
import io.kubernetes.client.openapi.models.V1ConfigMap
import jakarta.inject.Singleton

import java.util.function.BiPredicate

@Singleton
class OnUpdateFilter extends BiPredicate[V1ConfigMap, V1ConfigMap]:

  override def test(oldObj: V1ConfigMap, newObj: V1ConfigMap): Boolean =
    Option(newObj.getMetadata.getAnnotations).exists(_.containsKey("io.micronaut.operator"))
//end::reconciler[]
