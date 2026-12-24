package micronaut.client

import io.micronaut.http.annotation.{Controller, Get}
import io.micronaut.kubernetes.client.openapi.reactor.api.CoreV1ApiReactor
import jakarta.validation.constraints.NotNull
import reactor.core.publisher.Mono

import scala.jdk.CollectionConverters.*

@Controller("/pods")
class PodController(coreV1ApiReactor: CoreV1ApiReactor):

  @Get("/{namespace}/{name}")
  def getPod(@NotNull namespace: String, @NotNull name: String): Mono[String] =
    coreV1ApiReactor.readNamespacedPod(name, namespace, null)
      .map(_.getStatus.getPhase)

  @Get("/{namespace}")
  def getPods(@NotNull namespace: String): Mono[Map[String, String]] =
    coreV1ApiReactor
      .listNamespacedPod(namespace, null, null, null, null, null, null, null, null, null, null, null, null)
      .map(
        _.getItems.asScala
          .filter(_.getStatus != null)
          .map(pod => pod.getMetadata.getName -> pod.getStatus.getPhase)
          .toMap
      )
