package io.micronaut.docs.openapi.informer.example2

import io.micronaut.kubernetes.client.openapi.watcher.mapper.TypeNameMapper
import jakarta.inject.Singleton

import java.util

//tag::get[]
@Singleton
class CustomTypeNameMapper extends TypeNameMapper:

  override def getMappings: util.Map[String, String] =
    util.Map.of(
      "io.micronaut.docs.openapi.informer.example2.CustomObjectCollection",
      "io.micronaut.docs.openapi.informer.example2.CustomObject"
    )
//end::get[]
