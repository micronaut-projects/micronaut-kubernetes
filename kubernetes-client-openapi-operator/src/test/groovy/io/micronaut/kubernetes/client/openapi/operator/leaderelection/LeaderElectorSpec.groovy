package io.micronaut.kubernetes.client.openapi.operator.leaderelection

import io.micronaut.context.ApplicationContext
import io.micronaut.core.annotation.Order
import io.micronaut.context.event.ApplicationEventPublisher
import io.micronaut.kubernetes.client.openapi.operator.configuration.LeaderElectionConfiguration
import io.micronaut.kubernetes.client.openapi.operator.leaderelection.resourcelock.Lock
import io.micronaut.kubernetes.client.openapi.util.ThreadFactoryUtil
import io.micronaut.context.ApplicationContextBuilder
import io.micronaut.context.annotation.Context
import io.micronaut.context.annotation.Primary
import io.micronaut.context.annotation.Requires
import io.micronaut.context.env.Environment
import io.micronaut.kubernetes.client.openapi.common.KubernetesObject
import io.micronaut.kubernetes.client.openapi.informer.SharedIndexInformer
import io.micronaut.kubernetes.client.openapi.informer.SharedIndexInformerFactory
import io.micronaut.kubernetes.client.openapi.informer.handler.Informer
import io.micronaut.kubernetes.client.openapi.model.V1Secret
import io.micronaut.kubernetes.client.openapi.operator.Operator
import io.micronaut.kubernetes.client.openapi.operator.OperatorResourceLister
import io.micronaut.kubernetes.client.openapi.operator.controller.Controller
import io.micronaut.kubernetes.client.openapi.operator.controller.ControllerFactory
import io.micronaut.kubernetes.client.openapi.operator.controller.reconciler.Request
import io.micronaut.kubernetes.client.openapi.operator.controller.reconciler.ResourceReconciler
import io.micronaut.kubernetes.client.openapi.operator.controller.reconciler.Result
import io.micronaut.kubernetes.client.openapi.operator.leaderelection.event.LeaseLostEvent
import io.micronaut.kubernetes.client.openapi.operator.leaderelection.event.LeaseAcquiredEvent
import io.micronaut.kubernetes.client.openapi.operator.leaderelection.event.LeaderChangedEvent
import io.micronaut.kubernetes.client.openapi.operator.workqueue.RateLimitingQueue
import io.micronaut.kubernetes.client.openapi.resolver.PodNameResolver
import io.micronaut.kubernetes.openapi.test.K3sContainerSpec
import io.micronaut.runtime.event.annotation.EventListener
import jakarta.inject.Singleton
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import spock.util.concurrent.PollingConditions

import java.time.Duration
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.atomic.AtomicBoolean
import java.util.function.BiPredicate
import java.util.function.Function
import java.util.function.Predicate

class LeaderElectorSpec extends K3sContainerSpec {
    private static final Logger LOG = LoggerFactory.getLogger(LeaderElectorSpec.class)

    private static final Map COMMON_PROPS = [
            'kubernetes.client.operator.leader-election.lock.resource-name' : 'test-lock',
            'kubernetes.client.operator.leader-election.lock.retry-period'  : '600ms',
            'kubernetes.client.operator.leader-election.lock.renew-deadline': '3s',
            'kubernetes.client.operator.leader-election.lock.lease-duration': '4s'
    ]

    @Override
    Logger getLogger() {
        return LOG
    }

    def 'lease acquisition is delivered before a subsequent renewal failure'() {
        given:
        def context = ApplicationContext.run([
            'kubernetes.client.kube-config-path': 'file:' + kubeConfigFile,
            'kubernetes.client.operator.leader-election.lock.enabled': false,
            'spec.name': 'LeaderElectorSpec',
            'spec.part': 'context1',
            'kubernetes.client.operator.leader-election.lock.resource-name': 'event-order-lock',
            'kubernetes.client.operator.leader-election.lock.resource-kind': 'lease',
            'kubernetes.client.operator.leader-election.lock.resource-namespace': 'default'
        ], Environment.KUBERNETES)
        def lock = context.getBean(Lock)
        def configuration = Stub(LeaderElectionConfiguration) {
            getLeaseDuration() >> Duration.ofMinutes(1)
            getRenewDeadline() >> Duration.ofSeconds(2)
            getRetryPeriod() >> Duration.ofMillis(600)
        }
        def events = new CopyOnWriteArrayList<String>()
        def deferredAcquisitions = new CopyOnWriteArrayList<Object>()
        def lost = new CompletableFuture<LeaseLostEvent>()
        // Hand off the lease on the election thread before either publication path returns.
        def transferLease = {
            def now = new Date()
            assert lock.update(new LeaderElectionRecord('other-instance', 60, now, now, 1))
        }
        def acquiredPublisher = Stub(ApplicationEventPublisher) {
            publishEvent(_) >> { event ->
                events.add('acquired')
                transferLease()
            }
            publishEventAsync(_) >> { event ->
                deferredAcquisitions.add(event)
                transferLease()
                CompletableFuture.completedFuture(null)
            }
        }
        def lostPublisher = Stub(ApplicationEventPublisher) {
            publishEvent(_) >> { LeaseLostEvent event ->
                events.add('lost')
                lost.complete(event)
                // End the next acquisition attempt after observing one full session.
                Thread.currentThread().interrupt()
            }
        }
        def elector = new LeaderElector(configuration, lock, acquiredPublisher, lostPublisher,
            Stub(ApplicationEventPublisher), new ThreadFactoryUtil(Executors.defaultThreadFactory()))
        def thread = new Thread(elector::run)

        when:
        thread.start()
        def loss = lost.get(10, TimeUnit.SECONDS)
        thread.join(5000)

        then:
        loss.leaderElectionRecord().holderIdentity() == 'other-instance'
        events == ['acquired', 'lost']
        deferredAcquisitions.empty
        !thread.alive

        cleanup:
        thread?.interrupt()
        thread?.join(5000)
        elector?.stop()
        context?.close()
    }

    def 'a failing acquisition listener does not prevent lease renewal or report lease loss'() {
        given:
        def context = ApplicationContext.run([
            'kubernetes.client.kube-config-path': 'file:' + kubeConfigFile,
            'kubernetes.client.operator.leader-election.lock.enabled': false,
            'spec.name': 'LeaderElectorSpec',
            'spec.part': 'context1',
            'kubernetes.client.operator.leader-election.lock.resource-name': 'listener-failure-lock',
            'kubernetes.client.operator.leader-election.lock.resource-kind': 'lease',
            'kubernetes.client.operator.leader-election.lock.resource-namespace': 'default'
        ], Environment.KUBERNETES)
        def lock = context.getBean(Lock)
        def renewalStarted = new CountDownLatch(1)
        def electionThread = new AtomicReference<Thread>()
        def configuration = Stub(LeaderElectionConfiguration) {
            getLeaseDuration() >> Duration.ofSeconds(3)
            getRenewDeadline() >> {
                if (Thread.currentThread().is(electionThread.get())) {
                    renewalStarted.countDown()
                }
                Duration.ofMillis(300)
            }
            getRetryPeriod() >> Duration.ofMillis(50)
        }
        def acquisitions = new AtomicInteger()
        def losses = new AtomicInteger()
        def acquiredRecord = new AtomicReference<LeaderElectionRecord>()
        def acquiredPublisher = Stub(ApplicationEventPublisher) {
            publishEvent(_) >> { LeaseAcquiredEvent event ->
                acquisitions.incrementAndGet()
                acquiredRecord.set(event.leaderElectionRecord())
                throw new IllegalStateException('Acquisition listener failed')
            }
        }
        def lostPublisher = Stub(ApplicationEventPublisher) {
            publishEvent(_) >> { losses.incrementAndGet() }
        }
        def elector = new LeaderElector(configuration, lock, acquiredPublisher, lostPublisher,
            Stub(ApplicationEventPublisher), new ThreadFactoryUtil(Executors.defaultThreadFactory()))
        def thread = new Thread(elector::run)
        electionThread.set(thread)

        when:
        thread.start()

        then:
        assert renewalStarted.await(5, TimeUnit.SECONDS)
        new PollingConditions(timeout: 5).eventually {
            assert lock.get().renewTime().after(acquiredRecord.get().renewTime())
        }
        acquisitions.get() == 1
        losses.get() == 0
        thread.alive

        cleanup:
        thread?.interrupt()
        thread?.join(5000)
        elector?.stop()
        context?.close()
    }

    def 'controller lifecycle handles #eventType before a failing user listener'() {
        given:
        def context = ApplicationContext.run([
            'kubernetes.client.kube-config-path': 'file:' + kubeConfigFile,
            'kubernetes.client.operator.leader-election.lock.enabled': false,
            'spec.name': 'LeaderElectorSpec',
            'spec.part': 'context1',
            'spec.throw-lease-listener': true,
            'kubernetes.client.operator.leader-election.lock.resource-name': 'listener-order-lock',
            'kubernetes.client.operator.leader-election.lock.resource-namespace': 'default'
        ], Environment.KUBERNETES)
        def factory = getFactory(context)
        def controller = factory.createController('listener-order-controller')
        def record = new LeaderElectionRecord()
        def event = eventType == 'acquisition' ? new LeaseAcquiredEvent(record) : new LeaseLostEvent(record)
        if (eventType == 'loss') {
            factory.startControllers()
        }

        when:
        context.publishEvent(event)

        then:
        def error = thrown(IllegalStateException)
        error.message == 'User lease listener failed'
        controller.isRunning() == (eventType == 'acquisition')

        cleanup:
        context?.close()

        where:
        eventType << ['acquisition', 'loss']
    }

    def 'test leader election when lease lock is used'() {
        given:
        ApplicationContextBuilder contextBuilder1 = ApplicationContext.builder([
                'kubernetes.client.kube-config-path'                            : 'file:' + kubeConfigFile.toString(),
                'spec.name'                                                     : 'LeaderElectorSpec',
                'spec.part'                                                     : 'context1',
                'kubernetes.client.operator.leader-election.lock.resource-kind' : 'lease'
        ] + COMMON_PROPS, Environment.KUBERNETES)
        ApplicationContext context1 = contextBuilder1.build()

        ApplicationContextBuilder contextBuilder2 = ApplicationContext.builder([
                'kubernetes.client.kube-config-path'                            : 'file:' + kubeConfigFile.toString(),
                'spec.name'                                                     : 'LeaderElectorSpec',
                'spec.part'                                                     : 'context2',
                'kubernetes.client.operator.leader-election.lock.resource-kind' : 'lease'
        ] + COMMON_PROPS, Environment.KUBERNETES)
        ApplicationContext context2 = contextBuilder2.build()

        PollingConditions conditions = new PollingConditions(timeout: 5)

        when: 'only context1 is started'
        context1.start()

        then: 'context1 is a leader and its controllers are running'
        conditions.eventually {
            getFactory(context1).isRunning()
            getLeader(context1) == 'test-pod-name-1'
        }

        when: 'context2 is started'
        context2.start()

        then: 'context2 is not a leader and its controllers are not running'
        conditions.eventually {
            !getFactory(context2).isRunning()
            getLeader(context2) == 'test-pod-name-1'
        }

        when: 'context1 is stopped'
        context1.stop()

        then: 'context2 is a leader and its controllers are running'
        conditions.eventually {
            getFactory(context2).isRunning()
            getLeader(context2) == 'test-pod-name-2'
        }

        cleanup:
        context1.close()
        context2.close()
    }

    def 'test leader election when config map lock is used'() {
        given:
        ApplicationContextBuilder contextBuilder1 = ApplicationContext.builder([
                'kubernetes.client.kube-config-path'                            : 'file:' + kubeConfigFile.toString(),
                'spec.name'                                                     : 'LeaderElectorSpec',
                'spec.part'                                                     : 'context1',
                'kubernetes.client.operator.leader-election.lock.resource-kind' : 'configmap'
        ] + COMMON_PROPS, Environment.KUBERNETES)
        ApplicationContext context1 = contextBuilder1.build()

        ApplicationContextBuilder contextBuilder2 = ApplicationContext.builder([
                'kubernetes.client.kube-config-path'                            : 'file:' + kubeConfigFile.toString(),
                'spec.name'                                                     : 'LeaderElectorSpec',
                'spec.part'                                                     : 'context2',
                'kubernetes.client.operator.leader-election.lock.resource-kind' : 'configmap'
        ] + COMMON_PROPS, Environment.KUBERNETES)
        ApplicationContext context2 = contextBuilder2.build()

        PollingConditions conditions = new PollingConditions(timeout: 5)

        when: 'only context1 is started'
        context1.start()

        then: 'context1 is a leader and its controllers are running'
        conditions.eventually {
            getFactory(context1).isRunning()
            getLeader(context1) == 'test-pod-name-1'
        }

        when: 'context2 is started'
        context2.start()

        then: 'context2 is not a leader and its controllers are not running'
        conditions.eventually {
            !getFactory(context2).isRunning()
            getLeader(context2) == 'test-pod-name-1'
        }

        when: 'context1 is stopped'
        context1.stop()

        then: 'context2 is a leader and its controllers are running'
        conditions.eventually {
            getFactory(context2).isRunning()
            getLeader(context2) == 'test-pod-name-2'
        }

        cleanup:
        context1.close()
        context2.close()
    }

    def 'test leader election when endpoints lock is used'() {
        given:
        ApplicationContextBuilder contextBuilder1 = ApplicationContext.builder([
                'kubernetes.client.kube-config-path'                            : 'file:' + kubeConfigFile.toString(),
                'spec.name'                                                     : 'LeaderElectorSpec',
                'spec.part'                                                     : 'context1',
                'kubernetes.client.operator.leader-election.lock.resource-kind' : 'endpoints'
        ] + COMMON_PROPS, Environment.KUBERNETES)
        ApplicationContext context1 = contextBuilder1.build()

        ApplicationContextBuilder contextBuilder2 = ApplicationContext.builder([
                'kubernetes.client.kube-config-path'                            : 'file:' + kubeConfigFile.toString(),
                'spec.name'                                                     : 'LeaderElectorSpec',
                'spec.part'                                                     : 'context2',
                'kubernetes.client.operator.leader-election.lock.resource-kind' : 'endpoints'
        ] + COMMON_PROPS, Environment.KUBERNETES)
        ApplicationContext context2 = contextBuilder2.build()

        PollingConditions conditions = new PollingConditions(timeout: 5)

        when: 'only context1 is started'
        context1.start()

        then: 'context1 is a leader and its controllers are running'
        conditions.eventually {
            getFactory(context1).isRunning()
            getLeader(context1) == 'test-pod-name-1'
        }

        when: 'context2 is started'
        context2.start()

        then: 'context2 is not a leader and its controllers are not running'
        conditions.eventually {
            !getFactory(context2).isRunning()
            getLeader(context2) == 'test-pod-name-1'
        }

        when: 'context1 is stopped'
        context1.stop()

        then: 'context2 is a leader and its controllers are running'
        conditions.eventually {
            getFactory(context2).isRunning()
            getLeader(context2) == 'test-pod-name-2'
        }

        cleanup:
        context1.close()
        context2.close()
    }

    private CustomControllerFactory getFactory(ApplicationContext context) {
        return ((CustomControllerFactory) context.getBean(ControllerFactory.class))
    }

    private String getLeader(ApplicationContext context) {
        return context.getBean(LeaderChangedListener.class).getLeader()
    }

    @Operator(informer = @Informer(apiType = V1Secret.class, namespace = Informer.ALL_NAMESPACES))
    @Requires(property = 'spec.name', value = 'LeaderElectorSpec')
    private static class SecretResourceReconciler implements ResourceReconciler<V1Secret> {
        @Override
        Result reconcile(Request request, OperatorResourceLister<V1Secret> lister) {
            return new Result(false)
        }
    }

    @Singleton
    @Primary
    @Requires(property = 'spec.name', value = 'LeaderElectorSpec')
    private static class CustomController implements Controller {
        private final AtomicBoolean running = new AtomicBoolean(false)

        private final String name

        CustomController(String name) {
            this.name = name
        }

        @Override
        String getName() {
            return name
        }

        @Override
        void shutdown() {
            running.set(false)
        }

        @Override
        void run() {
            running.set(true)
        }

        boolean isRunning() {
            return running.get()
        }
    }

    @Singleton
    @Primary
    @Requires(property = 'spec.name', value = 'LeaderElectorSpec')
    private static class CustomControllerFactory implements ControllerFactory {
        private final Map<String, CustomController> controllers = new ConcurrentHashMap<>()

        @Override
        <ApiType extends KubernetesObject> Controller createController(
                Class<ApiType> apiTypeClass, Set<String> namespaces, ResourceReconciler<ApiType> resourceReconciler) {
            return createController('test-name')
        }

        @Override
        <ApiType extends KubernetesObject> Controller createController(
                String name, Class<ApiType> apiTypeClass, Set<String> namespaces, ResourceReconciler<ApiType> resourceReconciler) {
            return createController(name)
        }

        @Override
        <ApiType extends KubernetesObject> Controller createController(
                String name, Class<ApiType> apiTypeClass, Set<String> namespaces,
                ResourceReconciler<ApiType> resourceReconciler, RateLimitingQueue<Request> workQueue) {
            return createController(name)
        }

        @Override
        <ApiType extends KubernetesObject> Controller createController(
                String name, Class<ApiType> apiTypeClass, Set<String> namespaces, ResourceReconciler<ApiType> resourceReconciler,
                RateLimitingQueue<Request> workQueue, Predicate<ApiType> onAddFilterPredicate, BiPredicate<ApiType, ApiType> onUpdateFilterPredicate,
                BiPredicate<ApiType, Boolean> onDeleteFilterPredicate) {
            return createController(name)
        }

        CustomController createController(String name) {
            CustomController controller = new CustomController(name)
            controllers.put(controller.getName(), controller)
            return controller
        }

        @Override
        void startControllers() {
            controllers.values().forEach(controller -> controller.run())
        }

        @Override
        void stopControllers() {
            controllers.values().forEach(controller -> controller.shutdown())
        }

        boolean isRunning() {
            for (CustomController customController : controllers.values()) {
                if (!customController.isRunning()) {
                    return false
                }
            }
            return true
        }
    }

    @Singleton
    @Primary
    @Requires(property = 'spec.name', value = 'LeaderElectorSpec')
    private static class CustomSharedIndexInformerFactory implements SharedIndexInformerFactory {
        @Override
        <ApiType extends KubernetesObject> SharedIndexInformer<ApiType> sharedIndexInformerFor(
                Class<ApiType> apiTypeClass, String namespace) {
            return null
        }

        @Override
        <ApiType extends KubernetesObject> SharedIndexInformer<ApiType> sharedIndexInformerFor(
                Class<ApiType> apiTypeClass, String namespace, String labelSelector) {
            return null
        }

        @Override
        <ApiType extends KubernetesObject> SharedIndexInformer<ApiType> sharedIndexInformerFor(
                Class<ApiType> apiTypeClass, String namespace, String labelSelector, boolean waitForInitialSync) {
            return null
        }

        @Override
        <ApiType extends KubernetesObject> SharedIndexInformer<ApiType> sharedIndexInformerFor(
                Class<ApiType> apiTypeClass, String namespace, String labelSelector, boolean waitForInitialSync, long resyncPeriodMillis) {
            return null
        }

        @Override
        <ApiType extends KubernetesObject> SharedIndexInformer<ApiType> sharedIndexInformerFor(
                Class<ApiType> apiTypeClass, String namespace, String labelSelector, boolean waitForInitialSync,
                long resyncPeriodMillis, Function<ApiType, String> cacheKeyFunction, Map<String, Function<ApiType, List<String>>> cacheIndexFunctions) {
            return null
        }

        @Override
        <ApiType extends KubernetesObject> List<SharedIndexInformer<ApiType>> sharedIndexInformersFor(
                Class<ApiType> apiTypeClass, List<String> namespaces, String labelSelector, boolean waitForInitialSync, long resyncPeriodMillis) {
            return null
        }

        @Override
        <ApiType extends KubernetesObject> SharedIndexInformer<ApiType> getExistingSharedIndexInformer(
                Class<ApiType> apiTypeClass, String namespace) {
            return null
        }

        @Override
        void startAllRegisteredInformers() {}

        @Override
        void stopAllRegisteredInformers() {}
    }

    @Singleton
    @Requires(property = 'spec.throw-lease-listener', value = 'true')
    // Runs before default-order listeners, but after the controller lifecycle handlers.
    private static class ThrowingLeaseListener {
        @EventListener
        @Order(-1)
        void acquired(LeaseAcquiredEvent event) {
            throw new IllegalStateException('User lease listener failed')
        }

        @EventListener
        @Order(-1)
        void lost(LeaseLostEvent event) {
            throw new IllegalStateException('User lease listener failed')
        }
    }

    @Singleton
    @Requires(property = 'spec.name', value = 'LeaderElectorSpec')
    private static class LeaderChangedListener {

        private String leader

        String getLeader() {
            return leader
        }

        @EventListener
        void leaderChanged(LeaderChangedEvent leaderChangedEvent) {
            leader = leaderChangedEvent.leaderElectionRecord().holderIdentity()
        }
    }

    @Context
    @Primary
    @Requires(property = 'spec.name', value = 'LeaderElectorSpec')
    @Requires(property = 'spec.part', value = 'context1')
    private static class CustomPodNameResolver1 implements PodNameResolver {
        @Override
        Optional<String> getPodName() {
            return Optional.of('test-pod-name-1')
        }
    }

    @Context
    @Primary
    @Requires(property = 'spec.name', value = 'LeaderElectorSpec')
    @Requires(property = 'spec.part', value = 'context2')
    private static class CustomPodNameResolver2 implements PodNameResolver {
        @Override
        Optional<String> getPodName() {
            return Optional.of('test-pod-name-2')
        }
    }
}
