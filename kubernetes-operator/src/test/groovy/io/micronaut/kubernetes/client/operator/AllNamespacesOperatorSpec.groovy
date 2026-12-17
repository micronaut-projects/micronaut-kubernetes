package io.micronaut.kubernetes.client.operator

import io.kubernetes.client.extended.controller.reconciler.Request
import io.kubernetes.client.extended.controller.reconciler.Result
import io.kubernetes.client.openapi.models.V1ConfigMap
import io.kubernetes.client.openapi.models.V1ConfigMapList
import io.micronaut.context.annotation.Property
import io.micronaut.context.annotation.Requires
import io.micronaut.context.env.Environment
import io.micronaut.kubernetes.client.informer.Informer
import io.micronaut.kubernetes.test.KubernetesSpecification
import io.micronaut.test.extensions.spock.annotation.MicronautTest
import jakarta.inject.Inject
import spock.util.concurrent.PollingConditions

import java.util.concurrent.ConcurrentHashMap

import static io.micronaut.kubernetes.test.KubernetesOperations.createConfigMap

@MicronautTest(environments = [Environment.KUBERNETES])
@Property(name = 'spec.name', value = 'AllNamespacesOperatorSpec')
@Property(name = 'micronaut.application.name', value = 'all-namespaces-operator')
@Property(name = 'kubernetes.client.namespace', value = 'all-namespaces-operator')
@Property(name = 'kubernetes.client.operator.leader-election.lock.resource-namespace', value = 'default')
@Property(name = 'kubernetes.client.operator.leader-election.lock.retry-period', value = '1s')
@Property(name = 'spec.reuseNamespace', value = 'false')
class AllNamespacesOperatorSpec extends KubernetesSpecification {

    @Inject
    AllNamespacesReconciler reconciler

    @Override
    def setupFixture(String namespace) {
        createNamespaceSafe(namespace)
    }

    def 'an operator watching all namespaces can reconcile a resource in a named namespace'() {
        when:
        createConfigMap('sample-config', namespace, [key: 'expected'], ['operator-spec': 'all-namespaces'])

        then:
        new PollingConditions(timeout: 20).eventually {
            assert reconciler.values["${namespace}/sample-config".toString()] == 'expected'
        }
    }

    @Requires(property = 'spec.name', value = 'AllNamespacesOperatorSpec')
    @Operator(name = 'all-namespaces-configmaps', informer = @Informer(
        apiType = V1ConfigMap,
        apiListType = V1ConfigMapList,
        namespace = Informer.ALL_NAMESPACES,
        labelSelector = 'operator-spec=all-namespaces'
    ))
    static class AllNamespacesReconciler implements ResourceReconciler<V1ConfigMap> {
        final Map<String, String> values = new ConcurrentHashMap<>()

        @Override
        Result reconcile(Request request, OperatorResourceLister<V1ConfigMap> lister) {
            lister.get(request).ifPresent { resource ->
                values.put(resource.metadata.namespace + '/' + resource.metadata.name, resource.data['key'])
            }
            new Result(false)
        }
    }
}
