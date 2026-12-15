package io.micronaut.kubernetes.client.openapi.operator.controller

import io.micronaut.kubernetes.client.openapi.model.V1ObjectMeta
import io.micronaut.kubernetes.client.openapi.model.V1Pod
import io.micronaut.kubernetes.client.openapi.operator.controller.reconciler.Request
import io.micronaut.kubernetes.client.openapi.operator.workqueue.DefaultWorkQueue
import spock.lang.Specification

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class ControllerResourceEventHandlerSpec extends Specification {

    def 'a failing add filter skips only that cached resource'() {
        given:
        def queue = new DefaultWorkQueue<Request>()
        def handler = new ControllerResourceEventHandler(queue, { pod ->
            if (pod.metadata.name == 'broken') {
                throw new IllegalArgumentException('Cannot handle this resource')
            }
            true
        }, null, null)
        def session = new Object()
        queue.start()
        handler.enable(session)

        when:
        handler.replay(session, [pod('broken'), pod('accepted')])

        then:
        queue.length() == 1
        queue.get() == new Request('accepted', 'ns')
    }

    def 'a cached resource passing a slow add filter cannot enqueue work for a later leader'() {
        given:
        def filterEntered = new CountDownLatch(1)
        def releaseFilter = new CountDownLatch(1)
        def executor = Executors.newSingleThreadExecutor()
        def queue = new DefaultWorkQueue<Request>()
        def cached = pod('cached')
        def handler = new ControllerResourceEventHandler(queue, {
            filterEntered.countDown()
            assert releaseFilter.await(5, TimeUnit.SECONDS)
            true
        }, null, null)
        def first = new Object()
        def second = new Object()
        queue.start()
        handler.enable(first)

        when:
        def replay = executor.submit { handler.replay(first, [cached]) }
        assert filterEntered.await(5, TimeUnit.SECONDS)
        handler.disable()
        queue.shutdown()
        queue.start()
        handler.enable(second)
        releaseFilter.countDown()
        replay.get(5, TimeUnit.SECONDS)

        then:
        queue.length() == 0

        when:
        handler.replay(second, [cached])

        then:
        queue.length() == 1
        queue.get() == new Request('cached', 'ns')

        cleanup:
        releaseFilter.countDown()
        executor.shutdownNow()
        queue.shutdown()
    }

    private static V1Pod pod(String name) {
        new V1Pod(metadata: new V1ObjectMeta(name: name, namespace: 'ns'))
    }
}
