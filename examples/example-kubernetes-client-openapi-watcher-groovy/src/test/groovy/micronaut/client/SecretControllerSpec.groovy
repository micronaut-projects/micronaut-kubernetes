package micronaut.client

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import io.micronaut.kubernetes.client.openapi.model.V1ObjectMeta
import io.micronaut.kubernetes.client.openapi.model.V1Secret
import io.micronaut.kubernetes.client.openapi.watcher.WatchEvent
import io.micronaut.kubernetes.client.openapi.watcher.api.CoreV1ApiWatcher
import io.micronaut.test.extensions.spock.annotation.MicronautTest
import jakarta.inject.Inject
import org.slf4j.LoggerFactory
import reactor.core.publisher.Flux
import spock.lang.Specification

@MicronautTest
class SecretControllerSpec extends Specification {

    @Inject
    SecretController controller

    void "the CoreV1ApiWatcher is injected"() {
        expect:
        controller.coreV1ApiWatcher != null
    }

    void "only the name of a secret is logged"() {
        given:
        V1Secret secret = new V1Secret(
            metadata: new V1ObjectMeta(name: "db", annotations: [config: "sensitive"]),
            stringData: [password: "sensitive"])
        CoreV1ApiWatcher watcher = Stub(CoreV1ApiWatcher) {
            listNamespacedSecret(*_) >> Flux.just(new WatchEvent<>("ADDED", secret, null), new WatchEvent<>("ERROR", null, null))
        }
        ListAppender<ILoggingEvent> appender = new ListAppender<>()
        appender.start()
        Logger logger = (Logger) LoggerFactory.getLogger(SecretController)
        logger.addAppender(appender)

        when:
        new SecretController(coreV1ApiWatcher: watcher).startWatchingSecrets("default")

        then:
        appender.list*.formattedMessage == ["ADDED secret db", "ERROR null"]

        cleanup:
        logger.detachAppender(appender)
    }
}
