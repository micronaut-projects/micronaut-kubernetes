package io.micronaut.kubernetes.client.operator

import io.kubernetes.client.common.KubernetesObject
import io.kubernetes.client.extended.controller.DefaultController
import io.kubernetes.client.extended.controller.reconciler.Request
import io.kubernetes.client.extended.controller.reconciler.Result
import io.kubernetes.client.extended.workqueue.DefaultRateLimitingQueue
import io.kubernetes.client.extended.workqueue.RateLimitingQueue
import io.kubernetes.client.openapi.models.V1ConfigMap
import io.kubernetes.client.openapi.models.V1ConfigMapList
import io.kubernetes.client.openapi.models.V1Secret
import io.kubernetes.client.openapi.models.V1SecretList
import io.micronaut.context.BeanContext
import io.micronaut.context.annotation.Property
import io.micronaut.context.annotation.Replaces
import io.micronaut.context.annotation.Requires
import io.micronaut.context.env.Environment
import io.micronaut.core.annotation.Order
import io.micronaut.inject.qualifiers.Qualifiers
import io.micronaut.kubernetes.client.informer.Informer
import io.micronaut.kubernetes.client.operator.queue.RateLimitingQueueFactory
import io.micronaut.kubernetes.test.KubernetesSpecification
import io.micronaut.test.extensions.spock.annotation.MicronautTest
import jakarta.inject.Inject
import jakarta.inject.Named
import jakarta.inject.Singleton
import spock.util.concurrent.PollingConditions

import java.util.concurrent.ConcurrentHashMap

import static io.micronaut.kubernetes.test.KubernetesOperations.createConfigMap
import static io.micronaut.kubernetes.test.KubernetesOperations.createSecret

@MicronautTest(environments = [Environment.KUBERNETES], rebuildContext = true)
@Property(name = 'spec.name', value = 'MultipleOperatorsSpec')
@Property(name = 'micronaut.application.name', value = 'multiple-operators')
@Property(name = 'kubernetes.client.namespace', value = 'multiple-operators')
@Property(name = 'kubernetes.client.operator.leader-election.lock.retry-period', value = '1s')
@Property(name = 'spec.reuseNamespace', value = 'false')
class MultipleOperatorsSpec extends KubernetesSpecification {

    @Inject
    BeanContext beanContext

    @Inject
    ConfigMapOperator configMapOperator

    @Inject
    SecretOperator secretOperator

    @Override
    def setupFixture(String namespace) {
        createNamespaceSafe(namespace)
    }

    def 'two named operators in one application reconcile their own resources'() {
        when:
        createConfigMap('sample-config', namespace)
        createSecret('sample-secret', namespace, [:])

        then:
        new PollingConditions(timeout: 20).eventually {
            assert configMapOperator.reconciled.contains('sample-config')
            assert secretOperator.reconciled.contains('sample-secret')
        }
    }

    @Property(name = 'spec.named-operator-queue', value = 'true')
    def 'a replacement queue named after the first operator still creates distinct controller queues at startup'() {
        given:
        def first = beanContext.getBean(DefaultController, Qualifiers.byName('configmaps'))
        def second = beanContext.getBean(DefaultController, Qualifiers.byName('secrets'))

        expect:
        first.workQueue instanceof NamedQueue
        second.workQueue instanceof NamedQueue
        !first.workQueue.is(second.workQueue)
        beanContext.getBean(RateLimitingQueue, Qualifiers.byName('configmaps')).is(first.workQueue)
        beanContext.getBean(RateLimitingQueue, Qualifiers.byName('secrets')).is(second.workQueue)
    }

    @Requires(property = 'spec.named-operator-queue', value = 'true')
    @Replaces(bean = RateLimitingQueue, factory = RateLimitingQueueFactory)
    @Named('configmaps')
    @Singleton
    static class NamedQueue extends DefaultRateLimitingQueue<Request> {
    }

    // Exercise the name collision before the second operator creates its queue.
    @Order(-1)
    @Requires(property = 'spec.name', value = 'MultipleOperatorsSpec')
    @Operator(name = 'configmaps', informer = @Informer(apiType = V1ConfigMap, apiListType = V1ConfigMapList))
    static class ConfigMapOperator extends RecordingReconciler<V1ConfigMap> {
    }

    @Requires(property = 'spec.name', value = 'MultipleOperatorsSpec')
    @Operator(name = 'secrets', informer = @Informer(apiType = V1Secret, apiListType = V1SecretList))
    static class SecretOperator extends RecordingReconciler<V1Secret> {
    }

    static abstract class RecordingReconciler<T extends KubernetesObject> implements ResourceReconciler<T> {
        final Set<String> reconciled = ConcurrentHashMap.newKeySet()

        @Override
        Result reconcile(Request request, OperatorResourceLister<T> lister) {
            lister.get(request).ifPresent { resource -> reconciled.add(resource.metadata.name) }
            new Result(false)
        }
    }
}
