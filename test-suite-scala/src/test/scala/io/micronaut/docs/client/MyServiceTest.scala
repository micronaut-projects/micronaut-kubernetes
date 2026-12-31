package io.micronaut.docs.client

import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test

/** The clients are injected; calling them needs a cluster. */
@MicronautTest
class MyServiceTest @Inject() (
  service: MyService,
  reactorService: reactor.MyService,
  rxService: rxjava3.MyService
):

  @Test
  def testTheClientsAreInjected(): Unit =
    assertNotNull(service)
    assertNotNull(reactorService)
    assertNotNull(rxService)
