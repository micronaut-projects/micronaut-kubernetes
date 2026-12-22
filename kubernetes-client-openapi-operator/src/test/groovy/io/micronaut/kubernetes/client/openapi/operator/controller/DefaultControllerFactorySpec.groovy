package io.micronaut.kubernetes.client.openapi.operator.controller

import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import io.micronaut.kubernetes.client.openapi.informer.SharedIndexInformer
import io.micronaut.kubernetes.client.openapi.informer.SharedIndexInformerFactory
import io.micronaut.kubernetes.client.openapi.informer.cache.Cache
import io.micronaut.kubernetes.client.openapi.informer.handler.ResourceEventHandler
import io.micronaut.kubernetes.client.openapi.model.V1ObjectMeta
import io.micronaut.kubernetes.client.openapi.model.V1Pod
import io.micronaut.kubernetes.client.openapi.operator.configuration.OperatorConfiguration
import io.micronaut.kubernetes.client.openapi.operator.controller.reconciler.Request
import io.micronaut.kubernetes.client.openapi.operator.controller.reconciler.ResourceReconciler
import io.micronaut.kubernetes.client.openapi.operator.workqueue.RateLimitingQueue
import io.micronaut.kubernetes.client.openapi.util.ThreadFactoryUtil
import spock.lang.Specification

import java.time.Duration
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class DefaultControllerFactorySpec extends Specification {

    def 'a new leader applies the add filter to cached resources and the update filter to subsequent changes'() {
        given:
        def accepted = new V1Pod(metadata: new V1ObjectMeta(namespace: 'ns', name: 'accepted', generation: 1L))
        def rejected = new V1Pod(metadata: new V1ObjectMeta(namespace: 'ns', name: 'rejected', generation: 1L))
        def cache = new Cache<V1Pod>()
        cache.replace([accepted, rejected])
        ResourceEventHandler handler
        def informer = Stub(SharedIndexInformer) {
            hasSynced() >> true
            getIndexer() >> cache
            addEventHandler(_) >> { args -> handler = args[0] }
            resyncListeners() >> { cache.list().each { handler.onUpdate(it, it) } }
        }
        def informerFactory = Stub(SharedIndexInformerFactory) {
            getExistingSharedIndexInformer(V1Pod, null) >> informer
        }
        def config = Stub(OperatorConfiguration) {
            getWorkerCount() >> 1
            getReadyTimeout() >> Duration.ofSeconds(5)
        }
        def requests = []
        def queue = Stub(RateLimitingQueue) {
            isShutdown() >> true
            add(_) >> { args -> requests << args[0] }
        }
        def registry = new SimpleMeterRegistry()
        def factory = new DefaultControllerFactory(informerFactory,
            new ThreadFactoryUtil(Executors.defaultThreadFactory()), config, registry)
        def controller = factory.createController('test', V1Pod, null, Stub(ResourceReconciler), queue,
            { it.metadata.name == 'accepted' }, { old, updated -> old.metadata.generation != updated.metadata.generation }, null)

        when: 'the initial list arrives before the operator wins leadership'
        cache.list().each { handler.onAdd(it) }

        then:
        requests.empty

        when: 'the controller activates with a populated informer cache'
        factory.startControllers()
        factory.@executorService.shutdown()
        assert factory.@executorService.awaitTermination(5, TimeUnit.SECONDS)

        then:
        requests == [new Request('accepted', 'ns')]

        when: 'the informer sends an unchanged resync followed by a real update'
        requests.clear()
        handler.onUpdate(accepted, accepted)
        handler.onUpdate(rejected, new V1Pod(metadata: new V1ObjectMeta(namespace: 'ns', name: 'rejected', generation: 2L)))

        then:
        requests == [new Request('rejected', 'ns')]

        cleanup:
        factory.destroy()
        controller.@workerThreadPool.shutdownNow()
        registry.close()
    }

    def 'pending startup is discarded after leadership loss even when leadership is reacquired'() {
        given:
        def syncCheckEntered = new CountDownLatch(1)
        def releaseSyncCheck = new CountDownLatch(1)
        def newSessionStarted = new CountDownLatch(1)
        def syncChecks = new AtomicInteger()
        def requests = new AtomicInteger()
        def starts = new AtomicInteger()
        def cache = new Cache<V1Pod>()
        cache.add(new V1Pod(metadata: new V1ObjectMeta(name: 'cached', namespace: 'ns')))
        def informer = Stub(SharedIndexInformer) {
            hasSynced() >> {
                if (syncChecks.getAndIncrement() == 0) {
                    syncCheckEntered.countDown()
                    assert releaseSyncCheck.await(5, TimeUnit.SECONDS)
                }
                true
            }
            getIndexer() >> cache
        }
        def informerFactory = Stub(SharedIndexInformerFactory) {
            getExistingSharedIndexInformer(V1Pod, null) >> informer
        }
        def configuration = Stub(OperatorConfiguration) {
            getWorkerCount() >> 1
            getReadyTimeout() >> Duration.ofSeconds(5)
            getReadyCheckInternal() >> Duration.ofMillis(10)
        }
        def queue = Stub(RateLimitingQueue) {
            start() >> { starts.incrementAndGet() }
            isShutdown() >> true
            add(_) >> {
                requests.incrementAndGet()
                newSessionStarted.countDown()
            }
        }
        def registry = new SimpleMeterRegistry()
        def factory = new DefaultControllerFactory(informerFactory,
            new ThreadFactoryUtil(Executors.defaultThreadFactory()), configuration, registry)
        def controller = factory.createController('test', V1Pod, null, Stub(ResourceReconciler), queue)

        when:
        factory.startControllers()
        assert syncCheckEntered.await(5, TimeUnit.SECONDS)
        factory.stopControllers()
        if (reacquire) {
            factory.startControllers()
            assert newSessionStarted.await(5, TimeUnit.SECONDS)
        }
        releaseSyncCheck.countDown()
        // Drain startup tasks without cancelling them, so late activation cannot escape the assertions.
        factory.@executorService.shutdown()
        assert factory.@executorService.awaitTermination(5, TimeUnit.SECONDS)

        then:
        starts.get() == expectedStarts
        requests.get() == expectedStarts

        cleanup:
        releaseSyncCheck.countDown()
        factory.destroy()
        controller.@workerThreadPool.shutdownNow()
        registry.close()

        where:
        reacquire | expectedStarts
        false     | 0
        true      | 1
    }
}
