package io.micronaut.kubernetes.client.operator

import io.kubernetes.client.extended.controller.reconciler.Request
import io.kubernetes.client.informer.SharedIndexInformer
import io.kubernetes.client.informer.cache.Indexer
import io.kubernetes.client.openapi.models.V1ConfigMap
import io.kubernetes.client.util.Namespaces
import io.micronaut.kubernetes.client.informer.SharedIndexInformerFactory
import spock.lang.Specification

class OperatorResourceListerSpec extends Specification {

    def 'selects the informer for #scope and uses the request namespace in the cache key'() {
        given:
        def configuration = Stub(ControllerConfiguration) {
            getNamespaces() >> ([informerNamespace] as Set)
            getApiType() >> V1ConfigMap
        }
        def resource = new V1ConfigMap()
        def indexer = Mock(Indexer) {
            getByKey(cacheKey) >> resource
        }
        def informer = Stub(SharedIndexInformer) {
            getIndexer() >> indexer
        }
        def factory = Mock(SharedIndexInformerFactory) {
            getExistingSharedIndexInformer(informerNamespace, V1ConfigMap) >> informer
        }
        def lister = new OperatorResourceLister<V1ConfigMap>(configuration, factory)

        expect:
        lister.get(new Request(requestNamespace, 'resource')).orElseThrow().is(resource)
        lister.get(new Request(requestNamespace, 'missing')).isEmpty()

        where:
        scope                 | informerNamespace        | requestNamespace | cacheKey
        'all namespaces'      | Namespaces.NAMESPACE_ALL | 'team-a'         | 'team-a/resource'
        'one namespace'       | 'team-a'                 | 'team-a'         | 'team-a/resource'
        'an empty namespace' | Namespaces.NAMESPACE_ALL | ''               | 'resource'
    }

    def 'a missing informer yields an empty result'() {
        given:
        def configuration = Stub(ControllerConfiguration) {
            getNamespaces() >> (['team-a'] as Set)
            getApiType() >> V1ConfigMap
        }
        def factory = Mock(SharedIndexInformerFactory)
        def lister = new OperatorResourceLister<V1ConfigMap>(configuration, factory)

        expect:
        lister.get(new Request('team-a', 'resource')).isEmpty()
    }
}
