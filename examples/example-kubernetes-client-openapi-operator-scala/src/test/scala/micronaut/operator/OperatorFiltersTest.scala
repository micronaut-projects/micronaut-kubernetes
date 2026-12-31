package micronaut.operator

import io.micronaut.kubernetes.client.openapi.model.{V1ConfigMap, V1ObjectMeta}
import org.junit.jupiter.api.Assertions.{assertFalse, assertTrue}
import org.junit.jupiter.api.Test

import java.util

class OperatorFiltersTest:

  private val processed = configMap(util.Map.of("io.micronaut.operator", "processed"))
  private val other = configMap(util.Map.of("other", "value"))
  private val withoutAnnotations = configMap(null)

  private def configMap(annotations: util.Map[String, String]): V1ConfigMap =
    V1ConfigMap().metadata(V1ObjectMeta().name("test").namespace("default").annotations(annotations))

  @Test
  def testOnAddFilter(): Unit =
    assertTrue(OnAddFilter().test(processed))
    assertFalse(OnAddFilter().test(other))
    assertFalse(OnAddFilter().test(withoutAnnotations))

  @Test
  def testOnUpdateFilter(): Unit =
    assertTrue(OnUpdateFilter().test(withoutAnnotations, processed))
    assertFalse(OnUpdateFilter().test(processed, withoutAnnotations))

  @Test
  def testOnDeleteFilter(): Unit =
    assertTrue(OnDeleteFilter().test(processed, false))
    assertFalse(OnDeleteFilter().test(withoutAnnotations, true))
