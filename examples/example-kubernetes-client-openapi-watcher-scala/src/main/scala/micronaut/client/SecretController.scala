package micronaut.client

import io.micronaut.http.annotation.{Controller, Get}
import io.micronaut.kubernetes.client.openapi.model.V1Secret
import io.micronaut.kubernetes.client.openapi.watcher.WatchEvent
import io.micronaut.kubernetes.client.openapi.watcher.api.CoreV1ApiWatcher
import jakarta.annotation.PreDestroy
import jakarta.validation.constraints.NotNull
import org.slf4j.LoggerFactory
import reactor.core.Disposable

import java.util.concurrent.ConcurrentHashMap

@Controller("/secrets")
class SecretController(coreV1ApiWatcher: CoreV1ApiWatcher):

  private val log = LoggerFactory.getLogger(classOf[SecretController])
  private val watches = ConcurrentHashMap[String, Disposable]()

  @Get("/{namespace}")
  def startWatchingSecrets(@NotNull namespace: String): Unit =
    watches.compute(
      namespace,
      (_, current) => if current != null && !current.isDisposed then current else coreV1ApiWatcher
        .listNamespacedSecret(namespace, null, null, null, null, null, null, null, null, null, null, null, true)
        .subscribe(logEvent)
    )

  private def logEvent(event: WatchEvent[V1Secret]): Unit =
    Option(event.`object`) match
      case Some(secret) => log.info("{} secret {}", event.`type`, secret.getMetadata.getName) // not the values of the secret
      case None => log.warn("{} {}", event.`type`, event.status)

  @PreDestroy
  def stopWatchingSecrets(): Unit =
    watches.values.forEach(_.dispose())
