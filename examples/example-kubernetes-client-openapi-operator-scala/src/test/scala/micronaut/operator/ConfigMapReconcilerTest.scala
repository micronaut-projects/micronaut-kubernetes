package micronaut.operator

import io.micronaut.kubernetes.client.openapi.api.CoreV1Api
import io.micronaut.kubernetes.client.openapi.informer.cache.Indexer
import io.micronaut.kubernetes.client.openapi.informer.{SharedIndexInformer, SharedIndexInformerFactory}
import io.micronaut.kubernetes.client.openapi.model.{V1ConfigMap, V1ObjectMeta}
import io.micronaut.kubernetes.client.openapi.operator.OperatorResourceLister
import io.micronaut.kubernetes.client.openapi.operator.controller.reconciler.Request
import org.junit.jupiter.api.Assertions.{assertEquals, assertFalse, assertNull, assertTrue}
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.{any, isNull, eq as eqTo}
import org.mockito.Mockito.{mock, times, verify, verifyNoMoreInteractions, when}

class ConfigMapReconcilerTest:

  private val api = mock(classOf[CoreV1Api])
  private val reconciler = ConfigMapReconciler(api)

  private def listerOf(configMap: V1ConfigMap): OperatorResourceLister[V1ConfigMap] =
    val indexer = mock(classOf[Indexer[V1ConfigMap]])
    when(indexer.getByKey("default/my-config")).thenReturn(configMap)
    val informer = mock(classOf[SharedIndexInformer[V1ConfigMap]])
    when(informer.getIndexer).thenReturn(indexer)
    val factory = mock(classOf[SharedIndexInformerFactory])
    when(factory.getExistingSharedIndexInformer(classOf[V1ConfigMap], "default")).thenReturn(informer)
    OperatorResourceLister(factory, classOf[V1ConfigMap], false)

  private def newConfigMap(): V1ConfigMap =
    V1ConfigMap().metadata(V1ObjectMeta().name("my-config").namespace("default"))

  @Test
  def testReconcileUpdatesTheConfigMapOnce(): Unit =
    val cached = newConfigMap()
    val current = newConfigMap()
    when(api.readNamespacedConfigMap("my-config", "default", null)).thenReturn(current)

    assertFalse(reconciler.reconcile(Request("my-config", "default"), listerOf(cached)).requeue)
    assertEquals("processed", current.getMetadata.getAnnotations.get("io.micronaut.operator"))
    assertNull(cached.getMetadata.getAnnotations, "the cached config map is not changed")

    // The informer has received the update
    assertFalse(reconciler.reconcile(Request("my-config", "default"), listerOf(current)).requeue)
    verify(api, times(1)).replaceNamespacedConfigMap("my-config", "default", current, null, null, null, null)

  @Test
  def testReconcileKeepsAnAnnotationThatIsNotInTheCacheYet(): Unit =
    val current = newConfigMap()
    current.getMetadata.setAnnotations(java.util.HashMap(java.util.Map.of("io.micronaut.operator", "other")))
    when(api.readNamespacedConfigMap("my-config", "default", null)).thenReturn(current)

    assertFalse(reconciler.reconcile(Request("my-config", "default"), listerOf(newConfigMap())).requeue)

    assertEquals("other", current.getMetadata.getAnnotations.get("io.micronaut.operator"))
    verify(api).readNamespacedConfigMap("my-config", "default", null)
    verifyNoMoreInteractions(api)

  @Test
  def testReconcileIgnoresADeletedConfigMap(): Unit =
    assertFalse(reconciler.reconcile(Request("deleted", "default"), listerOf(newConfigMap())).requeue)
    verifyNoMoreInteractions(api)

  @Test
  def testReconcileIsRepeatedWhenTheUpdateFails(): Unit =
    val lister = listerOf(newConfigMap())
    val updated = newConfigMap()
    when(api.readNamespacedConfigMap("my-config", "default", null)).thenAnswer(_ => newConfigMap())
    when(api.replaceNamespacedConfigMap(eqTo("my-config"), eqTo("default"), any(), isNull(), isNull(), isNull(), isNull()))
      .thenThrow(IllegalStateException("conflict"))
      .thenReturn(updated)

    assertTrue(reconciler.reconcile(Request("my-config", "default"), lister).requeue)
    assertFalse(reconciler.reconcile(Request("my-config", "default"), lister).requeue)
    verify(api, times(2))
      .replaceNamespacedConfigMap(eqTo("my-config"), eqTo("default"), any(), isNull(), isNull(), isNull(), isNull())
