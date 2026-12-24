import logging
from typing import Annotated

from jakarta.inject import Inject
from micronaut.context import ApplicationContext
from micronaut.kubernetes.client.openapi.model import V1ObjectMeta, V1Secret
from micronaut.kubernetes.client.openapi.watcher import WatchEvent
from micronaut.test.extensions.junit5.annotation import MicronautTest
from org.junit.jupiter.api import Test

from micronaut.client.SecretController import LOG, SecretController


class RecordingHandler(logging.Handler):

    def __init__(self):
        super().__init__()
        self.messages = []

    def emit(self, record):
        self.messages.append(record.getMessage())


@MicronautTest
class SecretControllerTest:
    context: Annotated[ApplicationContext, Inject] = None

    @Test
    def test_core_v1_api_watcher_is_injected(self):
        controller = self.context.getBean(SecretController).asPolyglotValue()
        assert controller.core_v1_api_watcher is not None

    @Test
    def test_only_the_name_of_a_secret_is_logged(self):
        metadata = V1ObjectMeta()
        metadata.setName("db")
        secret = V1Secret()
        secret.setMetadata(metadata)
        secret.putStringDataItem("password", "sensitive")
        handler = RecordingHandler()
        LOG.addHandler(handler)
        LOG.setLevel(logging.INFO)
        try:
            SecretController().log_event(WatchEvent("ADDED", secret, None))
            SecretController().log_event(WatchEvent("ERROR", None, None))
        finally:
            LOG.removeHandler(handler)
        assert handler.messages == ["ADDED secret db", "ERROR None"]
