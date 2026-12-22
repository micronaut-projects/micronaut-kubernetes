package io.micronaut.kubernetes.client.openapi.operator.controller

import io.micronaut.kubernetes.client.openapi.informer.cache.Cache
import io.micronaut.kubernetes.client.openapi.model.V1ObjectMeta
import io.micronaut.kubernetes.client.openapi.model.V1Pod
import io.micronaut.kubernetes.client.openapi.operator.controller.reconciler.Request
import io.micronaut.kubernetes.client.openapi.operator.workqueue.DefaultWorkQueue
import spock.lang.Specification
import spock.util.concurrent.PollingConditions

import java.lang.management.ManagementFactory
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class ControllerResourceEventHandlerSpec extends Specification {

    def 'a failing add filter skips only that cached resource'() {
        given:
        def queue = new DefaultWorkQueue<Request>()
        def cache = new Cache<V1Pod>()
        cache.replace([pod('first'), pod('second')])
        def (broken, accepted) = cache.list()
        def handler = new ControllerResourceEventHandler(queue, { pod ->
            if (pod.is(broken)) {
                throw new IllegalArgumentException('Cannot handle this resource')
            }
            true
        }, null, null)
        def session = new Object()
        queue.start()
        handler.enable(session)

        when:
        handler.replay(session, cache)

        then:
        queue.length() == 1
        queue.get() == new Request(accepted.metadata.name, 'ns')
    }

    def 'startup applies the add filter to a replacement cached while filtering'() {
        given:
        def cache = new Cache<V1Pod>()
        def first = pod('target')
        first.metadata.resourceVersion = '10'
        def second = pod('target')
        second.metadata.resourceVersion = '11'
        cache.add(first)
        def filtered = []
        def queue = new DefaultWorkQueue<Request>()
        def handler = new ControllerResourceEventHandler(queue, { resource ->
            filtered << resource.metadata.resourceVersion
            if (resource.is(first)) {
                cache.update(second)
                return !acceptReplacement
            }
            acceptReplacement
        }, null, null)
        def session = new Object()
        queue.start()
        handler.enable(session)

        when:
        def retries = handler.replay(session, cache)

        then:
        filtered == ['10']
        queue.length() == 0
        retries.size() == 1

        when:
        def complete = retries.first().getAsBoolean()

        then:
        complete
        filtered == ['10', '11']
        queue.length() == expectedRequests

        where:
        acceptReplacement | expectedRequests
        true              | 1
        false             | 0
    }

    def 'a delete with unknown final state is accepted by default and can be filtered out'() {
        given:
        def queue = new DefaultWorkQueue<Request>()
        def handler = new ControllerResourceEventHandler(queue, null, null, filter)
        handler.enable(new Object())

        when:
        handler.onDelete(pod('deleted'), true)

        then:
        queue.length() == expectedRequests

        where:
        expectedRequests | filter
        1                | null
        0                | { resource, unknown -> !unknown }
    }

    def 'a replay and a live #event waiting on its filter cannot enqueue work for a later leader'() {
        given:
        def filterEntered = new CountDownLatch(1)
        def releaseFilter = new CountDownLatch(1)
        def executor = Executors.newFixedThreadPool(2)
        def replayThread = new AtomicReference<Thread>()
        def callbackThread = new AtomicReference<Thread>()
        def queue = new DefaultWorkQueue<Request>()
        def cache = new Cache<V1Pod>()
        cache.replace([pod('first'), pod('second')])
        def cached = cache.list().first()
        def live = pod('live')
        def filtered = []
        def handler = new ControllerResourceEventHandler(queue, { resource ->
            filtered << resource.metadata.name
            if (resource.is(cached)) {
                replayThread.set(Thread.currentThread())
                filterEntered.countDown()
                assert releaseFilter.await(10, TimeUnit.SECONDS)
            }
            true
        }, { old, updated ->
            filtered << updated.metadata.name
            true
        }, { deleted, unknown ->
            filtered << deleted.metadata.name
            true
        })
        def first = new Object()
        def second = new Object()
        queue.start()
        handler.enable(first)

        when:
        def replay = executor.submit { handler.replay(first, cache) }
        assert filterEntered.await(5, TimeUnit.SECONDS)
        def callback = executor.submit {
            callbackThread.set(Thread.currentThread())
            deliver(handler, live)
        }
        new PollingConditions(timeout: 5).eventually {
            def thread = callbackThread.get()
            assert thread != null
            assert ManagementFactory.threadMXBean.getThreadInfo(thread.threadId())?.lockOwnerId == replayThread.get().threadId()
        }
        handler.disable()
        queue.shutdown()
        queue.start()
        handler.enable(second)
        releaseFilter.countDown()
        replay.get(5, TimeUnit.SECONDS)
        callback.get(5, TimeUnit.SECONDS)

        then:
        queue.length() == 0
        filtered == [cached.metadata.name]

        when:
        deliver(handler, live)

        then:
        filtered == [cached.metadata.name, 'live']
        queue.length() == 1
        queue.get() == new Request('live', 'ns')

        cleanup:
        releaseFilter.countDown()
        executor.shutdownNow()
        queue.shutdown()

        where:
        event    | deliver
        'add'    | { target, resource -> target.onAdd(resource) }
        'update' | { target, resource -> target.onUpdate(resource, resource) }
        'delete' | { target, resource -> target.onDelete(resource, false) }
    }

    private static V1Pod pod(String name) {
        new V1Pod(metadata: new V1ObjectMeta(name: name, namespace: 'ns'))
    }
}
