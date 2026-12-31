package micronaut.client

import io.micronaut.http.annotation.{Controller, Get}
import io.micronaut.kubernetes.client.openapi.api.CoreV1Api
import io.micronaut.kubernetes.client.openapi.model.V1Pod
import io.micronaut.scheduling.TaskExecutors
import io.micronaut.scheduling.annotation.ExecuteOn
import jakarta.validation.constraints.NotNull

import java.util.Optional
import scala.jdk.CollectionConverters.*
import scala.jdk.OptionConverters.*

@Controller("/pods")
@ExecuteOn(TaskExecutors.BLOCKING)
class PodController(coreV1Api: CoreV1Api):

  @Get("/{namespace}/{name}")
  def getPod(@NotNull namespace: String, @NotNull name: String): Optional[String] =
    // The client returns null for a pod that does not exist
    Option(coreV1Api.readNamespacedPod(name, namespace, null)).flatMap(phase).toJava

  @Get("/{namespace}")
  def getPods(@NotNull namespace: String): Map[String, String] =
    val v1PodList =
      coreV1Api.listNamespacedPod(namespace, null, null, null, null, null, null, null, null, null, null, null, null)
    v1PodList.getItems.asScala
      .flatMap(pod => phase(pod).map(pod.getMetadata.getName -> _))
      .toMap

  private def phase(pod: V1Pod): Option[String] =
    Option(pod.getStatus).flatMap(status => Option(status.getPhase))
