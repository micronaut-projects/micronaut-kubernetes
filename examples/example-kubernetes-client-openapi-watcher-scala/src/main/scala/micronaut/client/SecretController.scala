package micronaut.client

import io.micronaut.http.annotation.{Controller, Get}
import io.micronaut.kubernetes.client.openapi.watcher.api.CoreV1ApiWatcher
import jakarta.validation.constraints.NotNull
import org.slf4j.LoggerFactory

@Controller("/secrets")
class SecretController(coreV1ApiWatcher: CoreV1ApiWatcher):

  private val log = LoggerFactory.getLogger(classOf[SecretController])

  @Get("/{namespace}")
  def startWatchingSecrets(@NotNull namespace: String): Unit =
    coreV1ApiWatcher
      .listNamespacedSecret(namespace, null, null, null, null, null, null, null, null, null, null, null, true)
      .subscribe(event => log.info(event.toString))
