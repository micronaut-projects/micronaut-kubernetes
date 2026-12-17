package io.micronaut.kubernetes.client.operator.controller

import io.kubernetes.client.extended.controller.DefaultController
import io.kubernetes.client.extended.controller.reconciler.Request
import io.kubernetes.client.extended.workqueue.DefaultRateLimitingQueue
import io.kubernetes.client.extended.workqueue.RateLimitingQueue
import io.kubernetes.client.openapi.models.V1ConfigMap
import io.kubernetes.client.openapi.models.V1ConfigMapList
import io.micronaut.context.ApplicationContext
import io.micronaut.context.annotation.Primary
import io.micronaut.context.annotation.Requires
import io.micronaut.context.env.Environment
import io.micronaut.inject.qualifiers.Qualifiers
import io.micronaut.kubernetes.client.operator.ControllerConfiguration
import io.micronaut.kubernetes.client.operator.ResourceReconciler
import io.micronaut.kubernetes.client.operator.configuration.OperatorConfigurationProperties
import jakarta.inject.Singleton
import spock.lang.Specification

class DefaultControllerBuilderSpec extends Specification {

    def 'controllers get separate named queues when the queue implementation is #queueType.simpleName'() {
        given:
        def context = ApplicationContext.run([
                'kubernetes.client.api-discovery.enabled': false,
                'micronaut.application.name': 'controller-builder-test',
                'spec.custom-operator-queue': customQueue
        ], Environment.KUBERNETES)
        def builder = context.getBean(ControllerBuilder)
        def reconciler = Stub(ResourceReconciler)

        when:
        DefaultController first = builder.build(configuration('first'), reconciler)
        DefaultController second = builder.build(configuration('second'), reconciler)

        then:
        first.name == 'first'
        first.workerCount == OperatorConfigurationProperties.DEFAULT_WORKER_COUNT.toInteger()
        first.workQueue.class == queueType
        second.workQueue.class == queueType
        !first.workQueue.is(second.workQueue)
        context.getBean(RateLimitingQueue, Qualifiers.byName('first')).is(first.workQueue)
        context.getBean(RateLimitingQueue, Qualifiers.byName('second')).is(second.workQueue)

        cleanup:
        first?.shutdown()
        second?.shutdown()
        context?.close()

        where:
        customQueue | queueType
        false       | DefaultRateLimitingQueue
        true        | CustomQueue
    }

    private ControllerConfiguration configuration(String controllerName) {
        Stub(ControllerConfiguration) {
            getName() >> controllerName
            getApiType() >> V1ConfigMap
            getApiListType() >> V1ConfigMapList
            getResourcePlural() >> 'configmaps'
            getApiGroup() >> ''
            getNamespaces() >> ['default']
            getLabelSelector() >> ''
        }
    }

    @Requires(property = 'spec.custom-operator-queue', value = 'true')
    @Primary
    @Singleton
    static class CustomQueue extends DefaultRateLimitingQueue<Request> {
    }
}
