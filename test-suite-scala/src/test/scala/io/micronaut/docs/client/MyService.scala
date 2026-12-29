package io.micronaut.docs.client

//tag::class[]
import io.kubernetes.client.openapi.apis.CoreV1Api
import jakarta.inject.Singleton

@Singleton
class MyService(coreV1Api: CoreV1Api):

  def myMethod(namespace: String): Unit =
    val v1PodList = coreV1Api.listNamespacedPod(namespace).execute()
//end::class[]
