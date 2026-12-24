package micronaut.operator

import io.micronaut.kubernetes.client.openapi.informer.cache.Indexer
import io.micronaut.kubernetes.client.openapi.informer.{SharedIndexInformer, SharedIndexInformerFactory}
import io.micronaut.kubernetes.client.openapi.model.{V1ConfigMap, V1ObjectMeta}
import io.micronaut.kubernetes.client.openapi.operator.OperatorResourceLister
import io.micronaut.kubernetes.client.openapi.operator.controller.reconciler.Request
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.mockito.Mockito.{mock, verify, when}

class ConfigMapReconcilerTest:

  @Test
  def testReconcileLooksUpTheConfigMap(): Unit =
    val indexer = mock(classOf[Indexer[V1ConfigMap]])
    when(indexer.getByKey("default/my-config")).thenReturn(V1ConfigMap().metadata(V1ObjectMeta().name("my-config")))
    val informer = mock(classOf[SharedIndexInformer[V1ConfigMap]])
    when(informer.getIndexer).thenReturn(indexer)
    val factory = mock(classOf[SharedIndexInformerFactory])
    when(factory.getExistingSharedIndexInformer(classOf[V1ConfigMap], "default")).thenReturn(informer)
    val lister = OperatorResourceLister(factory, classOf[V1ConfigMap], false)

    val reconciler = ConfigMapReconciler()

    assertFalse(reconciler.reconcile(Request("my-config", "default"), lister).requeue)
    verify(indexer).getByKey("default/my-config")
    assertFalse(reconciler.reconcile(Request("deleted", "default"), lister).requeue)
