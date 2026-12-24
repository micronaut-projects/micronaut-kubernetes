package micronaut.operator

import io.micronaut.kubernetes.client.openapi.api.CoreV1Api
import io.micronaut.kubernetes.client.openapi.informer.cache.Indexer
import io.micronaut.kubernetes.client.openapi.informer.{SharedIndexInformer, SharedIndexInformerFactory}
import io.micronaut.kubernetes.client.openapi.model.{V1ConfigMap, V1ObjectMeta}
import io.micronaut.kubernetes.client.openapi.operator.OperatorResourceLister
import io.micronaut.kubernetes.client.openapi.operator.controller.reconciler.Request
import org.junit.jupiter.api.Assertions.{assertEquals, assertFalse, assertTrue}
import org.junit.jupiter.api.Test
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
    val configMap = newConfigMap()
    val lister = listerOf(configMap)

    assertFalse(reconciler.reconcile(Request("my-config", "default"), lister).requeue)
    assertFalse(reconciler.reconcile(Request("my-config", "default"), lister).requeue)

    assertEquals("processed", configMap.getMetadata.getAnnotations.get("io.micronaut.operator"))
    verify(api, times(1)).replaceNamespacedConfigMap("my-config", "default", configMap, null, null, null, null)

  @Test
  def testReconcileIgnoresADeletedConfigMap(): Unit =
    assertFalse(reconciler.reconcile(Request("deleted", "default"), listerOf(newConfigMap())).requeue)
    verifyNoMoreInteractions(api)

  @Test
  def testReconcileIsRepeatedWhenTheUpdateFails(): Unit =
    val configMap = newConfigMap()
    when(api.replaceNamespacedConfigMap("my-config", "default", configMap, null, null, null, null))
      .thenThrow(IllegalStateException("conflict"))

    assertTrue(reconciler.reconcile(Request("my-config", "default"), listerOf(configMap)).requeue)
