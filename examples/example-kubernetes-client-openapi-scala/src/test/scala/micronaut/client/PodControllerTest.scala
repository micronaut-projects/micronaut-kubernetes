package micronaut.client

import io.micronaut.http.HttpStatus
import io.micronaut.http.client.HttpClient
import io.micronaut.http.client.annotation.Client
import io.micronaut.http.client.exceptions.HttpClientResponseException
import io.micronaut.kubernetes.client.openapi.api.CoreV1Api
import io.micronaut.kubernetes.client.openapi.model.{V1ObjectMeta, V1Pod, V1PodList, V1PodStatus}
import io.micronaut.test.annotation.MockBean
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.{assertEquals, assertThrows}
import org.junit.jupiter.api.Test
import org.mockito.Mockito.{mock, when}

import java.util

@MicronautTest
class PodControllerTest @Inject() (@Client("/") httpClient: HttpClient):

  @MockBean(classOf[CoreV1Api])
  def coreV1Api(): CoreV1Api =
    val running = V1Pod().metadata(V1ObjectMeta().name("first")).status(V1PodStatus().phase("Running"))
    val withoutStatus = V1Pod().metadata(V1ObjectMeta().name("second"))
    val api = mock(classOf[CoreV1Api])
    when(api.readNamespacedPod("first", "default", null)).thenReturn(running)
    when(api.readNamespacedPod("second", "default", null)).thenReturn(withoutStatus)
    when(api.readNamespacedPod("missing", "default", null)).thenReturn(null) // as the client does for a 404 response
    when(api.listNamespacedPod("default", null, null, null, null, null, null, null, null, null, null, null, null))
      .thenReturn(V1PodList(util.List.of(running, withoutStatus)))
    api

  @Test
  def testThePhaseOfAPod(): Unit =
    assertEquals("Running", httpClient.toBlocking.retrieve("/pods/default/first"))

  @Test
  def testAPodWithoutAStatusHasNoPhase(): Unit = assertNotFound("second")

  @Test
  def testAPodThatDoesNotExist(): Unit = assertNotFound("missing")

  @Test
  def testThePhasesOfThePodsWithAStatus(): Unit =
    assertEquals("""{"first":"Running"}""", httpClient.toBlocking.retrieve("/pods/default"))

  private def assertNotFound(pod: String): Unit =
    val e = assertThrows(
      classOf[HttpClientResponseException],
      () => httpClient.toBlocking.retrieve(s"/pods/default/$pod")
    )
    assertEquals(HttpStatus.NOT_FOUND, e.getStatus)
