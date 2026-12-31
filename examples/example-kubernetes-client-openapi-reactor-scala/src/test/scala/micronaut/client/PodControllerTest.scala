package micronaut.client

import io.micronaut.http.{HttpResponse, HttpStatus}
import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.annotation.Client
import io.micronaut.http.client.exceptions.HttpClientResponseException
import io.micronaut.kubernetes.client.openapi.model.{V1ObjectMeta, V1Pod, V1PodList, V1PodStatus}
import io.micronaut.kubernetes.client.openapi.reactor.api.CoreV1ApiReactor
import io.micronaut.test.annotation.MockBean
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.{assertEquals, assertThrows}
import org.junit.jupiter.api.Test
import org.mockito.Mockito.{mock, when}
import reactor.core.publisher.Mono

import java.util

@MicronautTest
class PodControllerTest @Inject() (@Client("/") httpClient: HttpClient, podController: PodController):

  @MockBean(classOf[CoreV1ApiReactor])
  def coreV1ApiReactor(): CoreV1ApiReactor =
    val running = V1Pod().metadata(V1ObjectMeta().name("first")).status(V1PodStatus().phase("Running"))
    val withoutStatus = V1Pod().metadata(V1ObjectMeta().name("second"))
    val api = mock(classOf[CoreV1ApiReactor])
    when(api.readNamespacedPod("first", "default", null)).thenReturn(Mono.just(running))
    when(api.readNamespacedPod("second", "default", null)).thenReturn(Mono.just(withoutStatus))
    when(api.readNamespacedPod("missing", "default", null)).thenReturn(failure(HttpStatus.NOT_FOUND))
    when(api.readNamespacedPod("forbidden", "default", null)).thenReturn(failure(HttpStatus.FORBIDDEN))
    when(api.listNamespacedPod("default", null, null, null, null, null, null, null, null, null, null, null, null))
      .thenReturn(Mono.just(V1PodList(util.List.of(running, withoutStatus))))
    api

  @Test
  def testThePhaseOfAPod(): Unit =
    assertEquals("Running", httpClient.toBlocking.retrieve("/pods/default/first"))

  @Test
  def testAPodWithoutAStatusHasNoPhase(): Unit = assertNotFound("second")

  @Test
  def testAPodThatDoesNotExist(): Unit = assertNotFound("missing")

  @Test
  def testOtherErrorsArePropagated(): Unit =
    val e = assertThrows(
      classOf[HttpClientResponseException],
      () => podController.getPod("default", "forbidden").block()
    )
    assertEquals(HttpStatus.FORBIDDEN, e.getStatus)

  @Test
  def testThePhasesOfThePodsWithAStatus(): Unit =
    assertEquals("""{"first":"Running"}""", httpClient.toBlocking.retrieve("/pods/default"))

  private def assertNotFound(pod: String): Unit =
    val e = assertThrows(
      classOf[HttpClientResponseException],
      () => httpClient.toBlocking.retrieve(s"/pods/default/$pod")
    )
    assertEquals(HttpStatus.NOT_FOUND, e.getStatus)

  private def failure(status: HttpStatus): Mono[V1Pod] =
    Mono.error(HttpClientResponseException(status.getReason, HttpResponse.status(status)))
