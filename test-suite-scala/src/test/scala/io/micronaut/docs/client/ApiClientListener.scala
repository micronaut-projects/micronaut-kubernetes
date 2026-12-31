package io.micronaut.docs.client

import io.kubernetes.client.openapi.ApiClient
import io.micronaut.context.event.{BeanCreatedEvent, BeanCreatedEventListener}
import jakarta.inject.Singleton

import java.util.concurrent.TimeUnit

//tag::listener[]
@Singleton
class ApiClientListener extends BeanCreatedEventListener[ApiClient]:

  override def onCreated(event: BeanCreatedEvent[ApiClient]): ApiClient =
    val apiClient = event.getBean
    val okHttpClient = apiClient.getHttpClient.newBuilder()
      .readTimeout(5345, TimeUnit.MILLISECONDS)
      .build()
    apiClient.setHttpClient(okHttpClient)
    apiClient
//end::listener[]
