package io.micronaut.docs.openapi.informer.example1

import io.micronaut.kubernetes.client.openapi.model.{V1ListMeta, V1ObjectMeta}
import io.micronaut.serde.ObjectMapper
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

import java.util

@MicronautTest
class CustomObjectTest @Inject() (objectMapper: ObjectMapper):

  @Test
  def testTheCustomResourceIsReadAndWritten(): Unit =
    val customObject =
      CustomObject("custom.test.io/v1", "CustomObject", V1ObjectMeta().name("first").namespace("default"), "text")
    val list =
      CustomObjectList("custom.test.io/v1", "CustomObjectList", V1ListMeta().resourceVersion("1"), util.List.of(customObject))

    val json = objectMapper.writeValueAsString(list)

    assertEquals(
      """{"apiVersion":"custom.test.io/v1","kind":"CustomObjectList","metadata":{"resourceVersion":"1"},"items":[""" +
        """{"apiVersion":"custom.test.io/v1","kind":"CustomObject",""" +
        """"metadata":{"name":"first","namespace":"default"},"value":"text"}]}""",
      json
    )
    assertEquals(list, objectMapper.readValue(json, classOf[CustomObjectList]))
