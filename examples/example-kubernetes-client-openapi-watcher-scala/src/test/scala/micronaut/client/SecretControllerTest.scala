package micronaut.client

import io.micronaut.http.HttpStatus
import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.annotation.Client
import io.micronaut.kubernetes.client.openapi.model.V1Secret
import io.micronaut.kubernetes.client.openapi.watcher.WatchEvent
import io.micronaut.kubernetes.client.openapi.watcher.api.CoreV1ApiWatcher
import io.micronaut.test.annotation.MockBean
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.{assertEquals, assertTrue}
import org.junit.jupiter.api.Test
import org.mockito.Mockito.{mock, when}
import reactor.core.publisher.Flux

import java.util.concurrent.atomic.AtomicBoolean

@MicronautTest
class SecretControllerTest @Inject() (@Client("/") httpClient: HttpClient):

  private val subscribed = AtomicBoolean(false)

  @MockBean(classOf[CoreV1ApiWatcher])
  def coreV1ApiWatcher(): CoreV1ApiWatcher =
    val events = Flux.never[WatchEvent[V1Secret]]().doOnSubscribe(_ => subscribed.set(true))
    val api = mock(classOf[CoreV1ApiWatcher])
    when(api.listNamespacedSecret("default", null, null, null, null, null, null, null, null, null, null, null, true))
      .thenReturn(events)
    api

  @Test
  def testTheSecretsAreWatched(): Unit =
    assertEquals(HttpStatus.OK, httpClient.toBlocking.exchange[Any]("/secrets/default").getStatus)
    assertTrue(subscribed.get)
