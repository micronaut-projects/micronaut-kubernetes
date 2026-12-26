package micronaut.client.configmap

import io.micronaut.kubernetes.client.openapi.informer.cache.Indexer
import io.micronaut.kubernetes.client.openapi.informer.handler.ResourceEventHandler
import io.micronaut.kubernetes.client.openapi.informer.{SharedIndexInformer, SharedIndexInformerFactory}
import io.micronaut.kubernetes.client.openapi.model.{V1ConfigMap, V1ObjectMeta}
import io.micronaut.kubernetes.client.openapi.resolver.NamespaceResolver
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{mock, verify, when}

import java.util
import java.util.Optional

class ConfigMapControllerTest:

  private val configMap = V1ConfigMap().metadata(V1ObjectMeta().name("first").namespace("default"))
  private val indexer = mock(classOf[Indexer[V1ConfigMap]])
  private val informer = mock(classOf[SharedIndexInformer[V1ConfigMap]])
  private val factory = mock(classOf[SharedIndexInformerFactory])
  private val namespaceResolver = mock(classOf[NamespaceResolver])
  when(indexer.list()).thenReturn(util.List.of(configMap))
  when(indexer.getByKey("default/first")).thenReturn(configMap)
  when(informer.getIndexer).thenReturn(indexer)
  when(factory.getExistingSharedIndexInformer(classOf[V1ConfigMap], "default")).thenReturn(informer)
  when(factory.sharedIndexInformerFor(classOf[V1ConfigMap], "default")).thenReturn(informer)
  when(namespaceResolver.resolveNamespace()).thenReturn("default")

  @Test
  def testAllReturnsTheCachedConfigMaps(): Unit =
    assertEquals(util.List.of(configMap), ConfigMapController(factory, namespaceResolver).all())

  @Test
  def testConfigMapIsLookedUpByKey(): Unit =
    val controller = ConfigMapController(factory, namespaceResolver)

    assertEquals(Optional.of(configMap), controller.configMap("first"))
    assertEquals(Optional.empty, controller.configMap("missing"))

  @Test
  def testTheInformerRegistersAnEventHandler(): Unit =
    ConfigMapInformer(factory, namespaceResolver).initialize()

    verify(informer).addEventHandler(any[ResourceEventHandler[V1ConfigMap]]())
