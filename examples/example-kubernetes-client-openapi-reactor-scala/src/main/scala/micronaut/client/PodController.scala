package micronaut.client

import io.micronaut.http.HttpStatus
import io.micronaut.http.annotation.{Controller, Get}
import io.micronaut.http.client.exceptions.HttpClientResponseException
import io.micronaut.kubernetes.client.openapi.model.V1Pod
import io.micronaut.kubernetes.client.openapi.reactor.api.CoreV1ApiReactor
import jakarta.validation.constraints.NotNull
import reactor.core.publisher.Mono

import scala.jdk.CollectionConverters.*

@Controller("/pods")
class PodController(coreV1ApiReactor: CoreV1ApiReactor):

  @Get("/{namespace}/{name}")
  def getPod(@NotNull namespace: String, @NotNull name: String): Mono[String] =
    coreV1ApiReactor.readNamespacedPod(name, namespace, null)
      .mapNotNull(phase(_).orNull)
      .onErrorResume(isNotFound, _ => Mono.empty()) // the pod does not exist

  @Get("/{namespace}")
  def getPods(@NotNull namespace: String): Mono[Map[String, String]] =
    coreV1ApiReactor
      .listNamespacedPod(namespace, null, null, null, null, null, null, null, null, null, null, null, null)
      .map(
        _.getItems.asScala
          .flatMap(pod => phase(pod).map(pod.getMetadata.getName -> _))
          .toMap
      )

  private def isNotFound(error: Throwable): Boolean = error match
    case e: HttpClientResponseException => e.getStatus == HttpStatus.NOT_FOUND
    case _ => false

  private def phase(pod: V1Pod): Option[String] =
    Option(pod.getStatus).flatMap(status => Option(status.getPhase))
