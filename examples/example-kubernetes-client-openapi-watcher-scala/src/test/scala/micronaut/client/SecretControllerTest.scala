package micronaut.client

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import io.micronaut.http.HttpStatus
import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.annotation.Client
import io.micronaut.kubernetes.client.openapi.model.{V1ObjectMeta, V1Secret, V1Status}
import io.micronaut.kubernetes.client.openapi.watcher.WatchEvent
import io.micronaut.kubernetes.client.openapi.watcher.api.CoreV1ApiWatcher
import io.micronaut.test.annotation.MockBean
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.{assertEquals, assertTrue}
import org.junit.jupiter.api.Test
import org.mockito.Mockito.{mock, when}
import org.slf4j.LoggerFactory
import reactor.core.publisher.{Flux, Sinks}

import java.util.concurrent.atomic.AtomicInteger
import scala.jdk.CollectionConverters.*

@MicronautTest
class SecretControllerTest @Inject() (@Client("/") httpClient: HttpClient, secretController: SecretController):

  private val active = AtomicInteger()
  private var stream = Sinks.empty[WatchEvent[V1Secret]]()

  @MockBean(classOf[CoreV1ApiWatcher])
  def coreV1ApiWatcher(): CoreV1ApiWatcher =
    val events = Flux.defer(() => stream.asMono)
      .doOnSubscribe(_ => active.incrementAndGet())
      .doFinally(_ => active.decrementAndGet())
    val api = mock(classOf[CoreV1ApiWatcher])
    when(api.listNamespacedSecret("default", null, null, null, null, null, null, null, null, null, null, null, true))
      .thenReturn(events)
    api

  @Test
  def testTheSecretsOfANamespaceAreWatchedOnce(): Unit =
    assertEquals(HttpStatus.OK, httpClient.toBlocking.exchange[Any]("/secrets/default").getStatus)
    assertEquals(HttpStatus.OK, httpClient.toBlocking.exchange[Any]("/secrets/default").getStatus)
    assertEquals(1, active.get)

    stream.tryEmitEmpty() // Kubernetes ends the watch
    assertEquals(0, active.get)

    stream = Sinks.empty()
    assertEquals(HttpStatus.OK, httpClient.toBlocking.exchange[Any]("/secrets/default").getStatus)
    assertEquals(1, active.get)

    secretController.stopWatchingSecrets()

    assertEquals(0, active.get)

  @Test
  def testOnlyTheNameOfASecretIsLogged(): Unit =
    val metadata = V1ObjectMeta()
    metadata.setName("db")
    metadata.setAnnotations(java.util.Map.of("config", "sensitive"))
    val secret = V1Secret()
    secret.setMetadata(metadata)
    secret.setStringData(java.util.Map.of("password", "sensitive"))
    val status = V1Status()
    status.setReason("Expired")
    val api = mock(classOf[CoreV1ApiWatcher])
    when(api.listNamespacedSecret("default", null, null, null, null, null, null, null, null, null, null, null, true))
      .thenReturn(Flux.just(WatchEvent("ADDED", secret, null), WatchEvent[V1Secret]("ERROR", null, status)))
    val logger = LoggerFactory.getLogger(classOf[SecretController]).asInstanceOf[Logger]
    val appender = ListAppender[ILoggingEvent]()
    appender.start()
    logger.addAppender(appender)

    try SecretController(api).startWatchingSecrets("default")
    finally logger.detachAppender(appender)

    assertEquals(Seq("ADDED secret db", s"ERROR $status"), appender.list.asScala.map(_.getFormattedMessage).toSeq)
    assertTrue(status.toString.contains("Expired"))
