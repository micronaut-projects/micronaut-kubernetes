package io.micronaut.docs.informer

import io.kubernetes.client.informer.SharedIndexInformer
import io.kubernetes.client.informer.cache.Indexer
import io.kubernetes.client.openapi.models.{V1ConfigMap, V1ConfigMapList}
import io.micronaut.kubernetes.client.informer.SharedIndexInformerFactory
import org.junit.jupiter.api.Assertions.{assertEquals, assertSame}
import org.junit.jupiter.api.Test
import org.mockito.Mockito.{mock, when}

class SharedInformerCacheTest:

  private val configMap = V1ConfigMap()
  private val indexer = mock(classOf[Indexer[V1ConfigMap]])
  private val informer = mock(classOf[SharedIndexInformer[V1ConfigMap]])
  private val factory = mock(classOf[SharedIndexInformerFactory])
  when(indexer.list()).thenReturn(java.util.List.of(configMap))
  when(informer.getIndexer).thenReturn(indexer)
  when(factory.getExistingSharedIndexInformer("default", classOf[V1ConfigMap])).thenReturn(informer)

  @Test
  def testTheCacheReturnsTheConfigMapsOfAWatchedNamespace(): Unit =
    val cache = SharedInformerCache(factory)

    assertEquals(Some(Seq(configMap)), cache.getConfigMaps("default"))
    assertEquals(None, cache.getConfigMaps("other"))

  @Test
  def testTheFactoryCreatesAndFindsInformers(): Unit =
    when(
      factory.sharedIndexInformerFor(
        classOf[V1ConfigMap], classOf[V1ConfigMapList], "configmaps", "", "default", null, null, true
      )
    ).thenReturn(informer)
    val example = SharedIndexInformerFactoryExample(factory)

    assertSame(informer, example.createInformer())
    assertSame(informer, example.getInformer)
