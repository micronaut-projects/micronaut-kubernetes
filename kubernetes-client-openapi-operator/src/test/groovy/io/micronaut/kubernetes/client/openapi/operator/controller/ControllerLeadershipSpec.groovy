package io.micronaut.kubernetes.client.openapi.operator.controller

import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import io.micronaut.kubernetes.client.openapi.informer.SharedIndexInformer
import io.micronaut.kubernetes.client.openapi.informer.SharedIndexInformerFactory
import io.micronaut.kubernetes.client.openapi.informer.cache.Cache
import io.micronaut.kubernetes.client.openapi.informer.cache.Indexer
import io.micronaut.kubernetes.client.openapi.informer.handler.ResourceEventHandler
import io.micronaut.kubernetes.client.openapi.model.V1ObjectMeta
import io.micronaut.kubernetes.client.openapi.model.V1Pod
import io.micronaut.kubernetes.client.openapi.model.V1PodStatus
import io.micronaut.kubernetes.client.openapi.operator.configuration.OperatorConfiguration
import io.micronaut.kubernetes.client.openapi.operator.controller.reconciler.Request
import io.micronaut.kubernetes.client.openapi.operator.controller.reconciler.ResourceReconciler
import io.micronaut.kubernetes.client.openapi.operator.controller.reconciler.Result
import io.micronaut.kubernetes.client.openapi.operator.workqueue.DefaultRateLimitingQueue
import io.micronaut.kubernetes.client.openapi.operator.workqueue.RateLimitingQueue
import io.micronaut.kubernetes.client.openapi.util.ThreadFactoryUtil
import spock.lang.Specification
import spock.util.concurrent.PollingConditions

import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

import static java.util.concurrent.TimeUnit.SECONDS

class ControllerLeadershipSpec extends Specification {
    final cache = new Cache<V1Pod>()
    final registry = new SimpleMeterRegistry()
    final waitingWorker = Executors.newSingleThreadExecutor()
    ResourceEventHandler<V1Pod> handler
    DefaultControllerFactory factory
    DefaultController controller

    private void createFactory(Indexer<V1Pod> indexer, Closure<Boolean> synced = { true }, Duration readyTimeout = Duration.ofSeconds(5)) {
        def informer = Stub(SharedIndexInformer) {
            hasSynced() >> { synced() }
            getIndexer() >> indexer
            addEventHandler(_) >> { args -> handler = args[0] }
        }
        def informers = Stub(SharedIndexInformerFactory) {
            getExistingSharedIndexInformer(V1Pod, null) >> informer
        }
        def config = Stub(OperatorConfiguration) {
            getWorkerCount() >> 1
            getReadyTimeout() >> readyTimeout
            getReadyCheckInternal() >> Duration.ofMillis(1)
        }
        factory = new DefaultControllerFactory(informers, new ThreadFactoryUtil(Executors.defaultThreadFactory()), config, registry)
    }

    private void awaitStartup() {
        factory.@executorService.shutdown()
        assert factory.@executorService.awaitTermination(10, SECONDS)
    }

    def cleanup() {
        factory?.destroy()
        if (controller != null) {
            controller.@workerThreadPool.shutdownNow()
        }
        waitingWorker.shutdownNow()
        registry.close()
    }

    def 'controller startup when informer readiness #outcome'() {
        given:
        def checks = new AtomicInteger()
        createFactory(cache, {
            if (interrupt) {
                Thread.currentThread().interrupt()
            }
            checks.incrementAndGet() == 2
        }, timeout)
        def queue = Mock(RateLimitingQueue) {
            isShutdown() >> true
        }
        controller = factory.createController('test', V1Pod, null, Stub(ResourceReconciler), queue)

        when:
        factory.startControllers()
        awaitStartup()

        then:
        checks.get() == expectedChecks
        expectedStarts * queue.start()

        where:
        outcome                    | timeout               | interrupt | expectedChecks | expectedStarts
        'succeeds on retry'        | Duration.ofSeconds(5) | false     | 2              | 1
        'times out'                | Duration.ZERO         | false     | 1              | 0
        'is interrupted on retry'  | Duration.ofSeconds(5) | true      | 1              | 0
    }

    def 'startup replay when the live event after the cache snapshot is #event'() {
        given:
        def initial = pod('target', true)
        initial.metadata.generation = 1L
        initial.status = new V1PodStatus(phase: 'Pending')
        initial.metadata.resourceVersion = '10'
        initial.metadata.uid = 'target-uid'
        cache.add(initial)
        def snapshotTaken = new CountDownLatch(1)
        def returnSnapshot = new CountDownLatch(1)
        def readBarrier = new CountDownLatch(1)
        def observations = new CopyOnWriteArrayList<String>()
        def pausedIndexer = Stub(Indexer) {
            listKeys() >> {
                def snapshot = cache.listKeys()
                snapshotTaken.countDown()
                assert returnSnapshot.await(10, SECONDS)
                snapshot
            }
            getByKey(_) >> { args -> cache.getByKey(args[0]) }
        }
        createFactory(pausedIndexer)
        ResourceReconciler<V1Pod> reconciler = { request, lister ->
            if (request.name() == 'barrier') {
                readBarrier.countDown()
            } else {
                def current = lister.get(request)
                observations.add(current.present ? current.get().status.phase : 'absent')
            }
            new Result(false)
        }
        def queue = new DefaultRateLimitingQueue<Request>(waitingWorker)
        controller = factory.createController('test', V1Pod, null, reconciler, queue,
            { obj -> obj.metadata.labels.selected == 'yes' },
            { old, updated -> old.metadata.generation != updated.metadata.generation && updated.metadata.labels.selected == 'yes' },
            { obj, unknown -> false })

        when:
        factory.startControllers()
        assert snapshotTaken.await(10, SECONDS)
        if (event in ['filtered update', 'status update']) {
            def statusOnly = event == 'status update'
            def updated = pod('target', statusOnly)
            updated.metadata.generation = statusOnly ? initial.metadata.generation : 2L
            updated.status = new V1PodStatus(phase: 'Running')
            updated.metadata.uid = initial.metadata.uid
            updated.metadata.resourceVersion = '11'
            cache.update(updated)
            handler.onUpdate(initial, updated)
        } else if (event == 'resync') {
            def relisted = pod('target', true)
            relisted.metadata.generation = initial.metadata.generation
            relisted.status = initial.status
            relisted.metadata.uid = initial.metadata.uid
            relisted.metadata.resourceVersion = initial.metadata.resourceVersion
            cache.update(relisted)
            handler.onUpdate(initial, relisted)
        } else if (event == 'delete') {
            cache.delete(initial)
            handler.onDelete(initial, false)
        }
        assert observations.empty
        returnSnapshot.countDown()
        awaitStartup()
        // The single FIFO worker processes all earlier requests before this marker.
        handler.onAdd(pod('barrier', true))
        assert readBarrier.await(10, SECONDS)

        then:
        observations == expected

        cleanup:
        returnSnapshot.countDown()

        where:
        event             | expected
        'none'            | ['Pending']
        'resync'          | ['Pending']
        'status update'   | ['Running']
        'filtered update' | []
        'delete'          | []
    }

    def 'a changing key in the first informer does not delay reconciliation in the second namespace'() {
        given:
        def namespaces = ['east', 'west'] as Set
        def caches = namespaces.collectEntries { namespace ->
            def store = new Cache<V1Pod>()
            store.add(new V1Pod(metadata: new V1ObjectMeta(name: 'target', namespace: namespace, resourceVersion: '1')))
            [(namespace): store]
        }
        def informers = caches.collectEntries { namespace, store ->
            [(namespace): Stub(SharedIndexInformer) {
                hasSynced() >> true
                getIndexer() >> store
            }]
        }
        def informerFactory = Stub(SharedIndexInformerFactory) {
            getExistingSharedIndexInformer(V1Pod, _) >> { args -> informers[args[1]] }
        }
        def config = Stub(OperatorConfiguration) {
            getWorkerCount() >> 1
            getReadyTimeout() >> Duration.ofSeconds(5)
        }
        factory = new DefaultControllerFactory(informerFactory, new ThreadFactoryUtil(Executors.defaultThreadFactory()), config, registry)
        def firstNamespace = new AtomicReference<String>()
        def firstFilterCalls = new AtomicInteger()
        def retryReached = new CountDownLatch(1)
        def stopChanges = new CountDownLatch(1)
        def stableReconciled = new CountDownLatch(1)
        def changingReconciled = new CountDownLatch(1)
        ResourceReconciler<V1Pod> reconciler = { request, lister ->
            (request.namespace() == firstNamespace.get() ? changingReconciled : stableReconciled).countDown()
            new Result(false)
        }
        controller = factory.createController('test', V1Pod, namespaces, reconciler, new DefaultRateLimitingQueue<Request>(waitingWorker), { resource ->
            String namespace = resource.metadata.namespace
            firstNamespace.compareAndSet(null, namespace)
            if (namespace == firstNamespace.get()) {
                int attempt = firstFilterCalls.incrementAndGet()
                if (attempt == 3) {
                    retryReached.countDown()
                    assert stopChanges.await(10, SECONDS)
                }
                if (stopChanges.count) {
                    caches[namespace].update(new V1Pod(metadata: new V1ObjectMeta(name: 'target', namespace: namespace, resourceVersion: (attempt + 1).toString())))
                }
            }
            true
        }, null, null)

        when:
        factory.startControllers()

        then:
        retryReached.await(5, SECONDS)
        stableReconciled.await(3, SECONDS)
        changingReconciled.count == 1

        when:
        stopChanges.countDown()
        awaitStartup()

        then:
        changingReconciled.await(5, SECONDS)

        cleanup:
        stopChanges.countDown()
    }

    def 'leadership loss reaches queue shutdown with a blocked producer'() {
        given:
        createFactory(cache)
        def queue = new OneSlotQueue(waitingWorker)
        def workerBusy = new CountDownLatch(1)
        def releaseWorker = new CountDownLatch(1)
        def interrupted = new CountDownLatch(1)
        def pool = Executors.newFixedThreadPool(2)
        ResourceReconciler<V1Pod> reconciler = { request, lister ->
            if (request.name() == 'running') {
                workerBusy.countDown()
                try {
                    releaseWorker.await()
                } catch (InterruptedException ignored) {
                    interrupted.countDown()
                }
            }
            new Result(false)
        }
        controller = factory.createController('test', V1Pod, null, reconciler, queue)

        when:
        factory.startControllers()
        awaitStartup()
        handler.onAdd(pod('running', true))
        assert workerBusy.await(10, SECONDS)
        handler.onAdd(pod('buffered', true))
        def writing = pool.submit {
            handler.onAdd(pod('waiting', true))
        }
        assert queue.producerWaiting.await(10, SECONDS)
        def stopping = pool.submit { factory.stopControllers() }

        then:
        queue.shutdownEntered.await(5, SECONDS)
        interrupted.await(5, SECONDS)
        stopping.get(5, SECONDS) == null
        writing.get(5, SECONDS) == null

        cleanup:
        releaseWorker.countDown()
        pool.shutdown()
        assert pool.awaitTermination(10, SECONDS)
    }

    def 'a restarted controller waits for a write admitted by the previous leader'() {
        given:
        def startupThread = new AtomicReference<Thread>()
        def activated = new CountDownLatch(1)
        def emptyCache = Stub(Indexer) {
            listKeys() >> {
                activated.countDown()
                []
            }
        }
        createFactory(emptyCache, {
            startupThread.set(Thread.currentThread())
            true
        })
        def events = new CopyOnWriteArrayList<String>()
        def writeEntered = new CountDownLatch(1)
        def releaseWrite = new CountDownLatch(1)
        def queue = Stub(RateLimitingQueue) {
            start() >> { events.add('start') }
            isShutdown() >> true
            add(_) >> {
                writeEntered.countDown()
                assert releaseWrite.await(10, SECONDS)
                events.add('write finished')
            }
            shutdown() >> { events.add('shutdown') }
        }
        def producer = Executors.newSingleThreadExecutor()
        controller = factory.createController('test', V1Pod, null, Stub(ResourceReconciler), queue)

        when:
        factory.startControllers()
        assert activated.await(5, SECONDS)
        def writing = producer.submit { handler.onAdd(pod('old', true)) }
        assert writeEntered.await(5, SECONDS)
        factory.stopControllers()
        startupThread.set(null)
        factory.startControllers()
        new PollingConditions(timeout: 5).eventually {
            assert events.count('start') == 2 || startupThread.get()?.stackTrace?.any {
                it.methodName == 'awaitPendingWrites'
            }
        }
        releaseWrite.countDown()
        writing.get(5, SECONDS)
        awaitStartup()

        then:
        events == ['start', 'shutdown', 'write finished', 'start']

        cleanup:
        releaseWrite.countDown()
        producer.shutdownNow()
    }

    private static V1Pod pod(String name, boolean selected) {
        new V1Pod(metadata: new V1ObjectMeta(name: name, namespace: 'ns', labels: [selected: selected ? 'yes' : 'no']))
    }

    private static class OneSlotQueue extends DefaultRateLimitingQueue<Request> {
        final producerWaiting = new CountDownLatch(1)
        final shutdownEntered = new CountDownLatch(1)

        OneSlotQueue(ExecutorService worker) {
            super(worker)
        }

        @Override
        synchronized void add(Request item) {
            while (length() == 1 && !isShutdown()) {
                producerWaiting.countDown()
                wait()
            }
            super.add(item)
        }

        @Override
        synchronized Request get() throws InterruptedException {
            Request result = super.get()
            notifyAll()
            result
        }

        @Override
        synchronized void shutdown() {
            shutdownEntered.countDown()
            super.shutdown()
        }
    }
}
