import logging
from typing import Annotated

from jakarta.inject import Inject
from jakarta.validation.constraints import NotNull
from micronaut.http.annotation import Controller, Get
from micronaut.kubernetes.client.openapi.watcher.api import CoreV1ApiWatcher

LOG = logging.getLogger(__name__)


@Controller("/secrets")
class SecretController:

    core_v1_api_watcher: Annotated[CoreV1ApiWatcher, Inject]

    @Get("/{namespace}")
    def start_watching_secrets(self, namespace: Annotated[str, NotNull]) -> None:
        self.core_v1_api_watcher.listNamespacedSecret(namespace, None, None, None, None, None, None, None, None, None, None, None, True) \
            .subscribe(self.log_event)

    def log_event(self, event) -> None:
        secret = event.object()
        if secret is not None:
            LOG.info("%s secret %s", event.type(), secret.getMetadata().getName())  # <1>
        else:
            LOG.warning("%s %s", event.type(), event.status())
