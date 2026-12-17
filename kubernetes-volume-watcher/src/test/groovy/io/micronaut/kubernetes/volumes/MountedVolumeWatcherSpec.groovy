package io.micronaut.kubernetes.volumes

import io.micronaut.context.ApplicationContext
import io.micronaut.context.annotation.ConfigurationProperties
import io.micronaut.context.annotation.Value
import io.micronaut.context.env.Environment
import io.micronaut.context.event.ApplicationEventPublisher
import io.micronaut.runtime.context.scope.Refreshable
import io.micronaut.runtime.context.scope.refresh.RefreshEvent
import spock.lang.Specification
import spock.lang.TempDir
import spock.util.concurrent.PollingConditions

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

class MountedVolumeWatcherSpec extends Specification {

    @TempDir
    Path root

    void "file imports alone do not enable watching"() {
        given:
        project(root, ['app.properties': 'app.color=white'])
        def context = ApplicationContext.run([
                'micronaut.config.import[0]': root.resolve('app.properties').toUri().toString()
        ], Environment.KUBERNETES)

        expect:
        context.getRequiredProperty('app.color', String) == 'white'
        !context.containsBean(MountedVolumeWatcher)

        cleanup:
        context?.close()
    }

    void "a running application reloads mounted ConfigMap and Secret imports without an API client"() {
        given:
        Path config = Files.createDirectory(root.resolve('config'))
        Path secret = Files.createDirectory(root.resolve('secret'))
        project(config, ['app.properties': 'app.color=white\napp.old=true'])
        project(secret, ['app.token': 'first', 'app.removed': 'present'])
        def context = ApplicationContext.run([
                'micronaut.config.import[0]'       : config.resolve('app.properties').toUri().toString(),
                'micronaut.config.import[1]'       : 'configtree://' + secret,
                'kubernetes.volumes.watch.paths[0]': config.toString(),
                'kubernetes.volumes.watch.paths[1]': secret.toString(),
                'kubernetes.volumes.watch.interval': '50ms'
        ])
        def settings = context.getBean(Settings)
        def client = context.getBean(Client)
        def conditions = new PollingConditions(timeout: 5)
        assert settings.color == 'white'
        assert client.token == 'first'
        assert context.containsProperty('app.old')
        assert context.containsProperty('app.removed')

        when:
        project(config, ['app.properties': 'app.color=blue\napp.new=true'])

        then:
        conditions.eventually {
            assert settings.color == 'blue'
            assert context.containsProperty('app.new')
            assert !context.containsProperty('app.old')
        }

        when:
        project(secret, ['app.token': 'second', 'app.added': 'present'])

        then:
        conditions.eventually {
            assert client.token == 'second'
            assert context.getRequiredProperty('app.token', String) == 'second'
            assert context.containsProperty('app.added')
            assert !context.containsProperty('app.removed')
        }

        cleanup:
        context?.close()
    }

    void "an optional Secret can appear and lose its last key while the application is running"() {
        given:
        def context = ApplicationContext.run([
                'micronaut.config.import[0]'       : 'optional:configtree://' + root,
                'kubernetes.volumes.watch.paths'  : [root.toString()],
                'kubernetes.volumes.watch.interval': '50ms'
        ])
        def conditions = new PollingConditions(timeout: 5)
        assert !context.containsProperty('app.token')

        when:
        project(root, ['app.token': 'first'])

        then:
        conditions.eventually {
            assert context.getRequiredProperty('app.token', String) == 'first'
        }

        when:
        project(root, [:])

        then:
        conditions.eventually {
            assert !context.containsProperty('app.token')
        }

        cleanup:
        context?.close()
    }

    void "only changes to configured mounts trigger a refresh and only changed properties produce an event"() {
        given:
        def environment = Mock(Environment)
        def events = Mock(ApplicationEventPublisher)
        Path other = Files.createDirectory(root.resolve('other'))
        project(root, ['token': 'first'])
        def watcher = new MountedVolumeWatcher(environment, events, [root.toString()])

        when: 'an unrelated volume changes'
        project(other, ['unrelated': 'value'])
        watcher.checkForChanges()

        then:
        0 * environment._
        0 * events._

        when: 'a projection is replaced with the same effective properties'
        project(root, ['token': 'first'])
        watcher.checkForChanges()
        watcher.checkForChanges()

        then:
        1 * environment.refreshAndDiff() >> [:]
        0 * events._

        when: 'the next projection changes a property'
        project(root, ['token': 'second'])
        watcher.checkForChanges()

        then:
        1 * environment.refreshAndDiff() >> [token: 'first']
        1 * events.publishEvent({ RefreshEvent event -> event.source.keySet() == ['token'] as Set })
    }

    void "a late mount waits for new user-visible links before refreshing"() {
        given:
        def environment = Mock(Environment)
        def watcher = new MountedVolumeWatcher(environment, Stub(ApplicationEventPublisher), [root.toString()])

        when: 'kubelet has switched ..data but has not linked the new key yet'
        Path generation = Files.createDirectory(root.resolve('..version'))
        Files.writeString(generation.resolve('token'), 'first')
        Files.createSymbolicLink(root.resolve('..data'), generation.fileName)
        watcher.checkForChanges()

        then:
        0 * environment._

        when:
        Files.createSymbolicLink(root.resolve('token'), Path.of('..data', 'token'))
        watcher.checkForChanges()

        then:
        1 * environment.refreshAndDiff() >> [:]
    }

    void "a broken mount does not prevent another volume from refreshing"() {
        given:
        def environment = Mock(Environment)
        Path broken = Files.createDirectory(root.resolve('broken'))
        Files.createSymbolicLink(broken.resolve('..data'), Path.of('..data'))
        Path config = Files.createDirectory(root.resolve('config'))
        def watcher = new MountedVolumeWatcher(environment, Stub(ApplicationEventPublisher),
                [broken.toString(), config.toString()])

        when:
        project(config, ['app.properties': 'app.color=blue'])
        watcher.checkForChanges()

        then:
        1 * environment.refreshAndDiff() >> [:]
    }

    void "two rotated mounts refresh together and a failed refresh is retried"() {
        given:
        def environment = Mock(Environment)
        def events = Mock(ApplicationEventPublisher)
        Path config = Files.createDirectory(root.resolve('config'))
        Path secret = Files.createDirectory(root.resolve('secret'))
        project(config, ['app.properties': 'app.color=white'])
        project(secret, ['token': 'first'])
        def watcher = new MountedVolumeWatcher(environment, events, [config.toString(), secret.toString()])

        when:
        project(config, ['app.properties': 'app.color=blue'])
        project(secret, ['token': 'second'])
        watcher.checkForChanges()

        then:
        1 * environment.refreshAndDiff() >> { throw new IllegalStateException('failed to load') }
        0 * events._

        when:
        watcher.checkForChanges()
        watcher.checkForChanges()

        then:
        1 * environment.refreshAndDiff() >> ['app.color': 'white', token: 'first']
        1 * events.publishEvent(_ as RefreshEvent)
    }

    // Kubelet replaces ..data atomically. The links visible to the application stay in place.
    private static void project(Path root, Map<String, String> files) {
        Path generation = Files.createTempDirectory(root, '..version')
        files.each { name, value ->
            Files.writeString(generation.resolve(name), value)
        }
        Path link = Files.createSymbolicLink(root.resolve('..data_tmp'), generation.fileName)
        Files.move(link, root.resolve('..data'), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        files.keySet().each { name ->
            if (!Files.isSymbolicLink(root.resolve(name))) {
                Files.createSymbolicLink(root.resolve(name), Path.of('..data', name))
            }
        }
    }

    @ConfigurationProperties('app')
    static class Settings {
        String color
    }

    @Refreshable('app.token')
    static class Client {
        @Value('${app.token}')
        String token
    }
}
