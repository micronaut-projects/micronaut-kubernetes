package io.micronaut.docs.openapi.informer.example2

import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@MicronautTest
class CustomTypeNameMapperTest @Inject() (mapper: CustomTypeNameMapper):

  @Test
  def testTheMapperIsRegistered(): Unit =
    assertEquals(
      java.util.Map.of(
        "io.micronaut.docs.openapi.informer.example2.CustomObjectCollection",
        "io.micronaut.docs.openapi.informer.example2.CustomObject"
      ),
      mapper.getMappings
    )
