package io.micronaut.kubernetes.discovery.config

import io.micronaut.context.env.PropertiesPropertySourceLoader
import io.micronaut.context.env.PropertySourceLoader
import spock.lang.Specification

class ConfigMapDataReaderSpec extends Specification {

    void "empty or missing data produces no properties"() {
        expect:
        ConfigMapDataReader.read(data, []).isEmpty()

        where:
        data << [null, [:]]
    }

    void "literal entries are preserved in a separate map"() {
        when:
        def properties = ConfigMapDataReader.read(data, [new PropertiesPropertySourceLoader()])

        then:
        properties == data
        !properties.is(data)

        where:
        data << [
            ['datasources.default.url': 'jdbc:postgresql://localhost/mydb'],
            [message: 'hello'],
            ['application.properties': 'message=hello', 'server.port': '8080']
        ]
    }

    void "the registered loaders determine which single entries are files"() {
        given:
        def data = ['application.custom': 'message=hello']
        def standard = new PropertiesPropertySourceLoader()
        def custom = Stub(PropertySourceLoader) {
            getExtensions() >> Set.of('custom')
            read('application.custom', _ as byte[]) >> Map.of('message', 'hello')
        }

        expect:
        ConfigMapDataReader.read(data, [standard]) == data

        when:
        def properties = ConfigMapDataReader.read(data, [standard, custom])
        properties.put('resource-version', '12')

        then:
        properties == [message: 'hello', 'resource-version': '12']
    }
}
